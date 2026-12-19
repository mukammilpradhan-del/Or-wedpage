package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.MakerFeaturedVideo
import com.example.data.model.VideoRecommendation
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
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

class MakerVideoRepository(
    private val dbProvider: () -> FirebaseFirestore
) {
    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { dbProvider() }

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    fun observeMakerVideos(): Flow<List<MakerFeaturedVideo>> = flow {
        emitAll(
            db.collection("maker_featured_videos")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MakerFeaturedVideo::class.java)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }.flowOn(Dispatchers.Default)

    suspend fun publishMakerVideo(
        title: String,
        channelName: String,
        videoUrl: String,
        duration: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = videoUrl.trim()
            val videoId = extractYouTubeVideoId(cleanUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Please enter a valid YouTube video URL."))

            val docRef = db.collection("maker_featured_videos").document()
            val payload = MakerFeaturedVideo(
                id = docRef.id,
                title = title.trim().ifBlank { "Featured Islamic Lecture" },
                channelName = channelName.trim().ifBlank { "Deen Sathi Creator" },
                videoId = videoId,
                videoUrl = "https://www.youtube.com/watch?v=$videoId",
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                duration = duration.trim().ifBlank { "5:00" }
            ).toFirestoreMap()

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "maker_featured_videos")
            Result.failure(e)
        }
    }

    suspend fun deleteMakerVideo(videoId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            db.collection("maker_featured_videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val reg = Regex("(?:https?://)?(?:www\\.)?(?:youtube\\.com/(?:[^/\\n]+/.+/|(?:v|e(?:mbed)?)/|.*[?&]v=)|youtu\\.be/)([a-zA-Z0-9_-]{11})")
        val match = reg.find(url)
        return match?.groupValues?.getOrNull(1) ?: if (url.length == 11 && url.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) url else null
    }

    companion object {
        // Only your email is authorized as the maker/admin
        const val MAKER_EMAIL = "mukammilpradhan@gmail.com"
        
        fun isMaker(email: String?): Boolean {
            return !email.isNullOrBlank() && email.lowercase().trim() == MAKER_EMAIL
        }
    }
}
