package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SocialRepository
import com.example.firebase.UiState
import com.example.firebase.unwrapFirestoreMessage
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.ReelItem
import com.example.model.RepostItem
import com.example.model.StoryItem
import com.example.model.UserProfile
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeedbackEvent(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialRepository,
    val currentUserId: String
) : ViewModel() {

    private val _feedback = MutableSharedFlow<FeedbackEvent>(extraBufferCapacity = 8)
    val feedback: SharedFlow<FeedbackEvent> = _feedback.asSharedFlow()

    private val _postsLimit = MutableStateFlow(25L)

    private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(tag, fallbackError, root)
                emit(UiState.Error(root.unwrapFirestoreMessage(fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val currentUserProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState(TAG, "Failed to load your profile")

    val publicUsers: StateFlow<UiState<List<UserProfile>>> =
        repository.observePublicUsers()
            .toUiState(TAG, "Failed to load creators")

    val posts: StateFlow<UiState<List<PostItem>>> =
        _postsLimit.flatMapLatest { limit -> repository.observePosts(limit) }
            .toUiState(TAG, "Failed to load posts")

    val reels: StateFlow<UiState<List<ReelItem>>> =
        repository.observeReels(30L)
            .toUiState(TAG, "Failed to load reels")

    val stories: StateFlow<UiState<List<StoryItem>>> =
        repository.observeStories()
            .toUiState(TAG, "Failed to load stories")

    val chatThreads: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChatThreads()
            .toUiState(TAG, "Failed to load chats")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun ensureProfile(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user).onFailure { err ->
                emitFeedback(err.unwrapFirestoreMessage("Could not initialize profile."), isError = true)
            }
        }
    }

    fun observeTargetProfile(targetUserId: String): Flow<UiState<UserProfile?>> =
        repository.observeUserProfile(targetUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load profile")))
            }

    fun observeUserReposts(targetUserId: String): Flow<UiState<List<RepostItem>>> =
        repository.observeReposts(targetUserId)
            .map<List<RepostItem>, UiState<List<RepostItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load reposts")))
            }

    fun observeMessages(chatId: String): Flow<UiState<List<ChatMessage>>> =
        repository.observeMessages(chatId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load messages")))
            }

    fun loadMorePosts() {
        _postsLimit.value += 15L
    }

    fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, currentlyFollowing).onFailure { err ->
                emitFeedback(err.unwrapFirestoreMessage("Could not update follow status."), isError = true)
            }
        }
    }

    fun toggleLike(
        type: EngagementItemType,
        itemId: String,
        currentLikes: List<String>,
        category: String? = null
    ) {
        viewModelScope.launch {
            repository.toggleLike(type, itemId, currentLikes, category).onFailure { err ->
                emitFeedback(err.unwrapFirestoreMessage("Could not update like."), isError = true)
            }
        }
    }

    fun toggleRepost(reel: ReelItem) {
        viewModelScope.launch {
            repository.toggleRepost(reel).onSuccess {
                val msg = if (currentUserId in reel.reposts) "Removed repost" else "Reposted to your profile"
                emitFeedback(msg, isError = false)
            }.onFailure { err ->
                emitFeedback(err.unwrapFirestoreMessage("Could not update repost."), isError = true)
            }
        }
    }

    suspend fun publishPost(imageDataUri: String, caption: String): Boolean {
        _isBusy.value = true
        return try {
            val profile = (currentUserProfile.value as? UiState.Success)?.data
            val res = repository.publishPost(imageDataUri, caption, profile)
            res.fold(
                onSuccess = {
                    emitFeedback("Post published!", isError = false)
                    true
                },
                onFailure = { err ->
                    emitFeedback(err.unwrapFirestoreMessage("Failed to publish post."), isError = true)
                    false
                }
            )
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun publishReel(
        videoUrl: String,
        thumbnailDataUri: String,
        caption: String,
        category: String
    ): Boolean {
        _isBusy.value = true
        return try {
            val profile = (currentUserProfile.value as? UiState.Success)?.data
            val res = repository.publishReel(videoUrl, thumbnailDataUri, caption, category, profile)
            res.fold(
                onSuccess = {
                    emitFeedback("Reel published!", isError = false)
                    true
                },
                onFailure = { err ->
                    emitFeedback(err.unwrapFirestoreMessage("Failed to publish reel."), isError = true)
                    false
                }
            )
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun publishStory(imageDataUri: String, caption: String): Boolean {
        _isBusy.value = true
        return try {
            val profile = (currentUserProfile.value as? UiState.Success)?.data
            val res = repository.publishStory(imageDataUri, caption, profile)
            res.fold(
                onSuccess = {
                    emitFeedback("Story shared for 24h!", isError = false)
                    true
                },
                onFailure = { err ->
                    emitFeedback(err.unwrapFirestoreMessage("Failed to publish story."), isError = true)
                    false
                }
            )
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun updateProfile(username: String, bio: String, photoUrl: String): Boolean {
        _isBusy.value = true
        return try {
            val res = repository.updateProfile(username, bio, photoUrl)
            res.fold(
                onSuccess = {
                    emitFeedback("Profile updated!", isError = false)
                    true
                },
                onFailure = { err ->
                    emitFeedback(err.unwrapFirestoreMessage("Failed to update profile."), isError = true)
                    false
                }
            )
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun sendMessage(chatId: String, peerUserId: String, text: String): Boolean {
        val res = repository.sendMessage(chatId, peerUserId, text)
        return res.fold(
            onSuccess = { true },
            onFailure = { err ->
                emitFeedback(err.unwrapFirestoreMessage("Failed to send message."), isError = true)
                false
            }
        )
    }

    fun emitFeedback(message: String, isError: Boolean = false) {
        _feedback.tryEmit(FeedbackEvent(message, isError))
    }

    private companion object {
        const val TAG = "SocialViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
