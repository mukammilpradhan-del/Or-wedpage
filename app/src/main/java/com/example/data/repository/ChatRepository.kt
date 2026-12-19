package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.VideoRecommendation
import com.example.data.model.WebSource
import com.example.data.model.isSafeHttpUrl
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ChatRepository(
    private val dbProvider: () -> FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { dbProvider() }

    constructor(
        db: FirebaseFirestore,
        auth: FirebaseAuth = Firebase.auth
    ) : this({ db }, auth)

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    private fun requireValidId(id: String, label: String): String {
        require(validIdRegex.matches(id)) { "Invalid $label format." }
        return id
    }

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId(userId)
        val safeConvId = requireValidId(conversationId, "conversation ID")
        val path = "users/$uid/conversations/$safeConvId/messages"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("conversations")
                .document(safeConvId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.Default)

    /**
     * Atomically creates a new conversation and writes the first user message in a single batch
     * (1 network round-trip instead of 3).
     */
    suspend fun createConversationWithFirstMessage(
        userId: String,
        firstPrompt: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        var docPath = "users/$userId/conversations"
        try {
            val uid = requireUserId(userId)
            val safeTitle = firstPrompt.trim().replace("\n", " ").take(120).ifBlank { "New Chat" }
            val safeContent = firstPrompt.trim().take(32000).ifBlank { "…" }
            val safePreview = safeContent.replace("\n", " ").take(240)

            val convRef = db.collection("users").document(uid)
                .collection("conversations").document()
            val msgRef = convRef.collection("messages").document()
            docPath = convRef.path

            val convPayload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "lastMessagePreview" to safePreview,
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val msgPayload = mapOf(
                "userId" to uid,
                "conversationId" to convRef.id,
                "role" to ChatMessage.ROLE_USER,
                "content" to safeContent,
                "videos" to emptyList<Map<String, Any>>(),
                "sources" to emptyList<Map<String, Any>>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.batch()
                .set(convRef, convPayload)
                .set(msgRef, msgPayload)
                .commit()
                .await()

            Result.success(convRef.id to msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        userId: String,
        conversationId: String,
        role: String,
        content: String,
        videos: List<VideoRecommendation>,
        sources: List<WebSource> = emptyList(),
        newMessageCount: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        var docPath = "users/$userId/conversations/$conversationId/messages"
        try {
            val uid = requireUserId(userId)
            val safeConvId = requireValidId(conversationId, "conversation ID")
            require(role == ChatMessage.ROLE_USER || role == ChatMessage.ROLE_ASSISTANT) {
                "Invalid message role."
            }
            val safeContent = content.trim().take(32000).ifBlank { "…" }
            val safeVideos = videos.take(5).map { it.toFirestoreMap() }
            val safeSources = sources
                .filter { isSafeHttpUrl(it.url) && it.title.isNotBlank() }
                .take(5)
                .map { it.toFirestoreMap() }

            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val msgPayload = mapOf(
                "userId" to uid,
                "conversationId" to safeConvId,
                "role" to role,
                "content" to safeContent,
                "videos" to safeVideos,
                "sources" to safeSources,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val preview = safeContent.replace("\n", " ").take(240)
            val convUpdates = mapOf(
                "lastMessagePreview" to preview,
                "messageCount" to newMessageCount.coerceIn(0L, 10000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.batch()
                .set(msgRef, msgPayload)
                .update(convRef, convUpdates)
                .commit()
                .await()

            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAssistantMessage(
        userId: String,
        conversationId: String,
        messageId: String,
        content: String,
        videos: List<VideoRecommendation>,
        sources: List<WebSource> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var docPath = "users/$userId/conversations/$conversationId/messages/$messageId"
        try {
            val uid = requireUserId(userId)
            val safeConvId = requireValidId(conversationId, "conversation ID")
            val safeMsgId = requireValidId(messageId, "message ID")
            val safeContent = content.trim().take(32000).ifBlank { "…" }
            val safeVideos = videos.take(5).map { it.toFirestoreMap() }
            val safeSources = sources
                .filter { isSafeHttpUrl(it.url) && it.title.isNotBlank() }
                .take(5)
                .map { it.toFirestoreMap() }

            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
            val msgRef = convRef.collection("messages").document(safeMsgId)
            docPath = msgRef.path

            db.batch()
                .update(
                    msgRef,
                    mapOf(
                        "content" to safeContent,
                        "videos" to safeVideos,
                        "sources" to safeSources,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .update(
                    convRef,
                    mapOf(
                        "lastMessagePreview" to safeContent.replace("\n", " ").take(240),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .commit()
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        var docPath = "users/$userId/conversations/$conversationId"
        try {
            val uid = requireUserId(userId)
            val safeConvId = requireValidId(conversationId, "conversation ID")
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
            docPath = convRef.path

            val messagesSnap = convRef.collection("messages").get().await()
            val chunks = messagesSnap.documents.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (doc in chunk) {
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }

            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        var docPath = "users/$userId/conversations"
        try {
            val uid = requireUserId(userId)
            val conversationsRef = db.collection("users").document(uid).collection("conversations")
            val conversationsSnap = conversationsRef.get().await()

            for (convDoc in conversationsSnap.documents) {
                docPath = convDoc.reference.path
                val messagesSnap = convDoc.reference.collection("messages").get().await()
                val chunks = messagesSnap.documents.chunked(400)
                for (chunk in chunks) {
                    val batch = db.batch()
                    for (msgDoc in chunk) {
                        batch.delete(msgDoc.reference)
                    }
                    batch.commit().await()
                }
                convDoc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
