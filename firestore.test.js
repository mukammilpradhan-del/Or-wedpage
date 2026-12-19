const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write conversations or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .set({
        userId: ALICE_UID,
        title: "How to perform Namaz?",
        lastMessagePreview: "How to perform Namaz?",
        messageCount: 1,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );
});

test("Authenticated owner can create, list, update, and delete conversations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "How to perform Namaz?",
      lastMessagePreview: "Step by step prayer guide",
      messageCount: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List user-scoped subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    convRef.update({
      title: "Namaz Step by Step",
      lastMessagePreview: "Updated preview",
      messageCount: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    convRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    convRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject writing @DocumentId 'id' inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_2")
      .set({
        id: "conv_2",
        userId: ALICE_UID,
        title: "Invalid ID field",
        lastMessagePreview: "",
        messageCount: 1,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_future")
      .set({
        userId: ALICE_UID,
        title: "Future time",
        lastMessagePreview: "",
        messageCount: 1,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  await assertSucceeds(convRef.delete());
});

test("Authenticated owner can create, update (regenerate), list, and delete messages with videos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "What is Zakat?",
      lastMessagePreview: "What is Zakat?",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  const userMsgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    userMsgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "user",
      content: "What is Zakat and who is eligible?",
      videos: [],
      sources: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  const aiMsgRef = convRef.collection("messages").doc("msg_2");
  await assertSucceeds(
    aiMsgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "assistant",
      content: "Zakat is the third pillar of Islam...",
      videos: [
        {
          videoId: "dQw4w9WgXcQ",
          title: "Zakat Explained Clearly",
          channelName: "Yaqeen Institute",
          duration: "08:42",
          thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
          videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        },
      ],
      sources: [
        {
          title: "Quran Surah At-Tawbah 9:60 - Zakat Recipients",
          url: "https://quran.com/9/60",
          domain: "quran.com",
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Regenerate assistant message content, videos, & sources
  await assertSucceeds(
    aiMsgRef.update({
      content: "Regenerated explanation of Zakat with Surah At-Tawbah 9:60.",
      videos: [],
      sources: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unsafe non-http(s) source URL
  await assertFails(
    convRef.collection("messages").doc("msg_bad_url").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "assistant",
      content: "Test",
      videos: [],
      sources: [
        {
          title: "Unsafe",
          url: "javascript:alert(1)",
          domain: "bad",
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // List messages
  await assertSucceeds(convRef.collection("messages").get());

  // Reject mismatched conversationId
  await assertFails(
    convRef.collection("messages").doc("msg_bad").set({
      userId: ALICE_UID,
      conversationId: "other_conv",
      role: "user",
      content: "Spoofed conv ID",
      videos: [],
      sources: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid role
  await assertFails(
    convRef.collection("messages").doc("msg_bad_role").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "system",
      content: "Invalid role",
      videos: [],
      sources: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(userMsgRef.delete());
  await assertSucceeds(aiMsgRef.delete());
});

test("Cross-user access is denied for conversations and messages", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .set({
        userId: BOB_UID,
        title: "Bob Private Chat",
        lastMessagePreview: "Private",
        messageCount: 1,
        createdAt: past,
        updatedAt: past,
      });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .collection("messages")
      .doc("bob_msg")
      .set({
        userId: BOB_UID,
        conversationId: "bob_conv",
        role: "user",
        content: "Private question",
        videos: [],
        createdAt: past,
        updatedAt: past,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("conversations").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .delete()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("bob_conv")
      .collection("messages")
      .get()
  );
});

test("Rejects plain HTTP sources, unvalidated 2nd video entry, orphaned messages, and admin/privilege escalation writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_sec");

  // 1. Reject orphaned message when parent conversation does not exist
  await assertFails(
    convRef.collection("messages").doc("orphan_msg").set({
      userId: ALICE_UID,
      conversationId: "conv_sec",
      role: "user",
      content: "Orphan message",
      videos: [],
      sources: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Security Checks",
      lastMessagePreview: "Security Checks",
      messageCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Reject plain HTTP (non-HTTPS) source URL
  await assertFails(
    convRef.collection("messages").doc("msg_http_source").set({
      userId: ALICE_UID,
      conversationId: "conv_sec",
      role: "assistant",
      content: "Answer with insecure source",
      videos: [],
      sources: [
        {
          title: "Insecure HTTP link",
          url: "http://quran.com/1",
          domain: "quran.com",
        },
      ],
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Reject malicious URL hidden in the 2nd video array slot (videos[1])
  await assertFails(
    convRef.collection("messages").doc("msg_bad_second_video").set({
      userId: ALICE_UID,
      conversationId: "conv_sec",
      role: "assistant",
      content: "Answer with malicious 2nd video",
      videos: [
        {
          videoId: "dQw4w9WgXcQ",
          title: "Valid Video 1",
          channelName: "Yaqeen Institute",
          duration: "05:00",
          thumbnailUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
          videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        },
        {
          videoId: "abc12345678",
          title: "Spoofed Video 2",
          channelName: "Attacker",
          duration: "01:00",
          thumbnailUrl: "https://evil.example/track.png",
          videoUrl: "https://evil.example/phish",
        },
      ],
      sources: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // 4. Reject client-side role/admin/audit tampering (privilege escalation protection)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      role: "admin",
      isAdmin: true,
    })
  );
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      enabled: true,
    })
  );
  await assertFails(
    aliceDb.collection("admin").doc("settings").set({
      maintenance: false,
    })
  );
  await assertFails(aliceDb.collection("auditLogs").get());
  await assertFails(
    aliceDb.collection("audit_logs").doc("log_1").set({
      action: "tamper",
    })
  );
});

