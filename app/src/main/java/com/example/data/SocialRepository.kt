package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.CommentItem
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.ReelItem
import com.example.model.RepostItem
import com.example.model.StoryItem
import com.example.model.UserProfile
import com.example.service.ModerationService
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleSnapshotErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(uid = uid, username = sanitizeUsername(user))
                return Result.success(existing)
            }

            val baseUsername = sanitizeUsername(user)
            val uniqueUsername = pickAvailableUsername(baseUsername)
            val payload = mapOf(
                "uid" to uid,
                "username" to uniqueUsername,
                "usernameLower" to uniqueUsername.lowercase(),
                "bio" to "",
                "photoUrl" to (user.photoUrl?.toString()?.take(500) ?: ""),
                "followers" to emptyList<String>(),
                "following" to emptyList<String>(),
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "likedCategories" to emptyList<String>(),
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val privateRef = userRef.collection("private").document("account")
            val privatePayload = mapOf(
                "userId" to uid,
                "email" to (user.email?.take(254) ?: ""),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(userRef, payload)
            batch.set(privateRef, privatePayload)
            batch.commit().await()

            val created = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(uid = uid, username = uniqueUsername, usernameLower = uniqueUsername.lowercase())
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeUsername(user: FirebaseUser): String {
        val raw = user.email?.substringBefore('@')
            ?: user.displayName
            ?: "creator"
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._]"), "")
            .take(11)
            .ifBlank { "creator" }
        return cleaned
    }

    private suspend fun pickAvailableUsername(base: String): String {
        val candidate = base.take(14)
        val snap = db.collection("users")
            .whereEqualTo("visibility", "public")
            .limit(100)
            .get()
            .await()
        val taken = snap.documents.mapNotNull { it.getString("usernameLower") }.toSet()
        if (candidate.lowercase() !in taken) return candidate
        for (i in 1..99) {
            val suffix = i.toString()
            val next = "${base.take(14 - suffix.length)}$suffix"
            if (next.lowercase() !in taken) return next
        }
        return "user_${System.currentTimeMillis() % 100000}".take(14)
    }

    fun observeUserProfile(targetUid: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(targetUid.isNotBlank()) { "Target user ID cannot be blank" }
        val path = "users/$targetUid"
        emitAll(
            db.collection("users").document(targetUid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(uid, OperationType.GET, path)
        )
    }

    fun observePublicUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePosts(limit: Long = 30L): Flow<List<PostItem>> = flow {
        val uid = requireUserId()
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(limit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeReels(limit: Long = 30L): Flow<List<ReelItem>> = flow {
        val uid = requireUserId()
        val path = "reels"
        emitAll(
            db.collection("reels")
                .whereEqualTo("visibility", "public")
                .limit(limit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReelItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStories(): Flow<List<StoryItem>> = flow {
        val uid = requireUserId()
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "public")
                .limit(60)
                .snapshots()
                .map { snap ->
                    val cutoffMillis = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                    snap.toObjects(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { story ->
                            val tsMillis = story.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            tsMillis >= cutoffMillis
                        }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeReposts(userId: String): Flow<List<RepostItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/reposts"
        emitAll(
            db.collection("users").document(userId).collection("reposts")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RepostItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.repostedAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeComments(type: EngagementItemType, itemId: String): Flow<List<CommentItem>> = flow {
        val uid = requireUserId()
        val col = if (type == EngagementItemType.REEL) "reels" else "posts"
        val path = "$col/$itemId/comments"
        emitAll(
            db.collection(col).document(itemId).collection("comments")
                .whereEqualTo("visibility", "public")
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChatThreads(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantIds", uid)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Date()) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleFollow(
        targetUserId: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        var path = "users/$targetUserId"
        return try {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Invalid follow target." }
            val currentRef = db.collection("users").document(uid)
            val targetRef = db.collection("users").document(targetUserId)
            path = targetRef.path

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.update(
                    currentRef,
                    mapOf(
                        "following" to FieldValue.arrayRemove(targetUserId),
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetRef,
                    mapOf(
                        "followers" to FieldValue.arrayRemove(uid),
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    currentRef,
                    mapOf(
                        "following" to FieldValue.arrayUnion(targetUserId),
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetRef,
                    mapOf(
                        "followers" to FieldValue.arrayUnion(uid),
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(
        type: EngagementItemType,
        itemId: String,
        currentLikes: List<String>,
        category: String? = null
    ): Result<Unit> {
        val col = if (type == EngagementItemType.REEL) "reels" else "posts"
        val path = "$col/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID cannot be blank." }
            val alreadyLiked = uid in currentLikes
            val itemRef = db.collection(col).document(itemId)
            val batch = db.batch()
            batch.update(
                itemRef,
                mapOf(
                    "likes" to if (alreadyLiked) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (!alreadyLiked && type == EngagementItemType.REEL && !category.isNullOrBlank()) {
                val userRef = db.collection("users").document(uid)
                batch.update(
                    userRef,
                    mapOf(
                        "likedCategories" to FieldValue.arrayUnion(category.trim().take(40)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRepost(reel: ReelItem): Result<Unit> {
        val path = "reels/${reel.id}"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank." }
            val alreadyReposted = uid in reel.reposts
            val reelRef = db.collection("reels").document(reel.id)
            val userRepostRef = db.collection("users").document(uid).collection("reposts").document(reel.id)
            val batch = db.batch()
            if (alreadyReposted) {
                batch.update(
                    reelRef,
                    mapOf(
                        "reposts" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(userRepostRef)
            } else {
                batch.update(
                    reelRef,
                    mapOf(
                        "reposts" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    userRepostRef,
                    mapOf(
                        "reelId" to reel.id,
                        "videoUrl" to reel.videoUrl.take(2000),
                        "thumbnailUrl" to reel.thumbnailUrl.take(400_000),
                        "caption" to reel.caption.take(220),
                        "category" to reel.category.ifBlank { "General" }.take(40),
                        "creatorId" to reel.creatorId,
                        "creatorUsername" to reel.creatorUsername.ifBlank { "creator" }.take(14),
                        "repostedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        type: EngagementItemType,
        itemId: String,
        rawText: String,
        profile: UserProfile?
    ): Result<Unit> {
        val col = if (type == EngagementItemType.REEL) "reels" else "posts"
        val path = "$col/$itemId/comments"
        return try {
            val uid = requireUserId()
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Write a comment before posting."))
            ModerationService.validateText(trimmed, maxLength = 300, fieldName = "comments")?.let {
                return Result.failure(IllegalArgumentException(it))
            }

            val username = (profile?.username?.takeIf { it.isNotBlank() } ?: uid).take(14)
            val photoUrl = profile?.photoUrl?.take(400_000) ?: ""

            val parentRef = db.collection(col).document(itemId)
            val commentRef = parentRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "userId" to uid,
                    "username" to username,
                    "photoUrl" to photoUrl,
                    "text" to trimmed,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                parentRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishPost(
        imageDataUri: String,
        caption: String,
        profile: UserProfile?
    ): Result<Unit> {
        val path = "posts"
        return try {
            val uid = requireUserId()
            val trimmedCaption = caption.trim()
            ModerationService.validateText(trimmedCaption, maxLength = 220, fieldName = "caption")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(imageDataUri.isNotBlank() && imageDataUri.length <= 400_000) {
                "Image payload is invalid or too large."
            }

            val username = (profile?.username?.takeIf { it.isNotBlank() } ?: uid).take(14)
            val creatorPhoto = profile?.photoUrl?.take(400_000) ?: ""
            val postRef = db.collection("posts").document()
            val userRef = db.collection("users").document(uid)

            val batch = db.batch()
            batch.set(
                postRef,
                mapOf(
                    "creatorId" to uid,
                    "creatorUsername" to username,
                    "creatorPhotoUrl" to creatorPhoto,
                    "imageUrl" to imageDataUri,
                    "caption" to trimmedCaption,
                    "likes" to emptyList<String>(),
                    "commentsCount" to 0L,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishReel(
        videoUrl: String,
        thumbnailDataUri: String,
        caption: String,
        category: String,
        profile: UserProfile?
    ): Result<Unit> {
        val path = "reels"
        return try {
            val uid = requireUserId()
            val trimmedCaption = caption.trim()
            val trimmedCategory = category.trim().ifBlank { "General" }.take(40)
            ModerationService.validateText(trimmedCaption, maxLength = 220, fieldName = "caption")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(videoUrl.isNotBlank() || thumbnailDataUri.isNotBlank()) {
                "Select a video or cover media first."
            }

            val username = (profile?.username?.takeIf { it.isNotBlank() } ?: uid).take(14)
            val creatorPhoto = profile?.photoUrl?.take(400_000) ?: ""
            val reelRef = db.collection("reels").document()
            reelRef.set(
                mapOf(
                    "creatorId" to uid,
                    "creatorUsername" to username,
                    "creatorPhotoUrl" to creatorPhoto,
                    "videoUrl" to videoUrl.take(2000),
                    "thumbnailUrl" to thumbnailDataUri.take(400_000),
                    "caption" to trimmedCaption,
                    "category" to trimmedCategory,
                    "likes" to emptyList<String>(),
                    "reposts" to emptyList<String>(),
                    "commentsCount" to 0L,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishStory(
        imageDataUri: String,
        caption: String,
        profile: UserProfile?
    ): Result<Unit> {
        val path = "stories"
        return try {
            val uid = requireUserId()
            val trimmedCaption = caption.trim()
            ModerationService.validateText(trimmedCaption, maxLength = 220, fieldName = "caption")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            require(imageDataUri.isNotBlank() && imageDataUri.length <= 400_000) {
                "Story image payload is invalid or too large."
            }

            val username = (profile?.username?.takeIf { it.isNotBlank() } ?: uid).take(14)
            val userPhoto = profile?.photoUrl?.take(400_000) ?: ""
            db.collection("stories").document().set(
                mapOf(
                    "userId" to uid,
                    "username" to username,
                    "userPhotoUrl" to userPhoto,
                    "imageUrl" to imageDataUri,
                    "caption" to trimmedCaption,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        username: String,
        bio: String,
        photoUrl: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val trimmedUsername = username.trim()
            ModerationService.validateUsername(trimmedUsername)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            val trimmedBio = bio.trim()
            ModerationService.validateText(trimmedBio, maxLength = 150, fieldName = "bio")?.let {
                return Result.failure(IllegalArgumentException(it))
            }

            val existingUsers = db.collection("users")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .get()
                .await()
            val conflict = existingUsers.documents.any {
                it.id != uid && it.getString("usernameLower") == trimmedUsername.lowercase()
            }
            if (conflict) {
                return Result.failure(IllegalArgumentException("Username @$trimmedUsername is already taken."))
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "username" to trimmedUsername,
                    "usernameLower" to trimmedUsername.lowercase(),
                    "bio" to trimmedBio,
                    "photoUrl" to photoUrl.take(400_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        peerUserId: String,
        rawText: String
    ): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            require(peerUserId.isNotBlank() && peerUserId != uid) { "Invalid chat peer." }
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
            ModerationService.validateText(trimmed, maxLength = 500, fieldName = "messages")?.let {
                return Result.failure(IllegalArgumentException(it))
            }

            val participants = listOf(uid, peerUserId).sorted()
            val threadRef = db.collection("chats").document(chatId)
            val threadSnap = threadRef.get().await()
            val msgRef = threadRef.collection("messages").document()
            val batch = db.batch()
            if (!threadSnap.exists()) {
                batch.set(
                    threadRef,
                    mapOf(
                        "participantIds" to participants,
                        "lastMessage" to trimmed,
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    threadRef,
                    mapOf(
                        "lastMessage" to trimmed,
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                msgRef,
                mapOf(
                    "participantIds" to participants,
                    "senderId" to uid,
                    "text" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun chatIdFor(uidA: String, uidB: String): String {
            val pair = listOf(uidA, uidB).sorted()
            return "${pair[0]}_${pair[1]}"
        }
    }
}
