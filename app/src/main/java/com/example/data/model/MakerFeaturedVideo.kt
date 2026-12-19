package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@androidx.annotation.Keep
@IgnoreExtraProperties
data class MakerFeaturedVideo(
    @DocumentId val id: String = "",
    val title: String = "",
    val channelName: String = "",
    val videoId: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val duration: String = "5:00",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "title" to title.take(300),
        "channelName" to channelName.take(200),
        "videoId" to videoId.take(32),
        "videoUrl" to videoUrl.take(500),
        "thumbnailUrl" to thumbnailUrl.take(500),
        "duration" to duration.take(40),
        "createdAt" to FieldValue.serverTimestamp()
    )
}
