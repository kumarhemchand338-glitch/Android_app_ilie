package com.example.ui.screens.feed

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChatRepository
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.PostRepository
import com.example.data.repository.UserRepository
import com.example.model.Comment
import com.example.model.Post
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.util.unwrapFirestoreError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    TRENDING("Trending")
}

class HomeFeedViewModel(
    private val currentUserId: String,
    private val userRepository: UserRepository,
    private val postRepository: PostRepository,
    private val opportunityRepository: OpportunityRepository,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FeedTab.FOR_YOU)
    val selectedTab: StateFlow<FeedTab> = _selectedTab.asStateFlow()

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _extraLoadedPosts = MutableStateFlow<List<Post>>(emptyList())

    val postsState: StateFlow<UiState<List<Post>>> = postRepository.observePublicPosts(limitCount = 40L)
        .map<List<Post>, UiState<List<Post>>> { posts ->
            val merged = (posts + _extraLoadedPosts.value).distinctBy { it.id }
            checkLikedStates(merged.take(25))
            UiState.Success(merged)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w("HomeFeedVM", "Failed observing posts", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val professionals: StateFlow<List<UserProfile>> = userRepository.observePublicProfessionals(limitCount = 30L)
        .map { list -> list.filter { it.uid != currentUserId } }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingIds: StateFlow<Set<String>> = userRepository.observeFollowingIds(currentUserId)
        .catch { error -> unwrapFirestoreError(error); emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val savedPostIds: StateFlow<Set<String>> = postRepository.observeSavedPostIds(currentUserId)
        .catch { error -> unwrapFirestoreError(error); emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val unreadNotificationsCount: StateFlow<Int> = opportunityRepository.observeNotifications(currentUserId)
        .map { list -> list.count { it.unread } }
        .catch { error -> unwrapFirestoreError(error); emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    fun selectTab(tab: FeedTab) {
        _selectedTab.value = tab
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    private fun checkLikedStates(posts: List<Post>) {
        viewModelScope.launch {
            val liked = mutableSetOf<String>()
            posts.forEach { post ->
                if (postRepository.isPostLikedByMe(post.id)) liked.add(post.id)
            }
            _likedPostIds.value = liked
        }
    }

    fun loadMorePosts() {
        viewModelScope.launch {
            val res = postRepository.loadMorePublicPosts(pageLimit = 80L)
            res.onSuccess { more ->
                _extraLoadedPosts.value = more
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Unable to load more posts"
            }
        }
    }

    fun toggleFollow(targetUserId: String, currentUser: UserProfile) {
        viewModelScope.launch {
            userRepository.toggleFollow(targetUserId, currentUser.fullName, currentUser.avatarData)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to update follow status" }
        }
    }

    fun toggleLike(post: Post, currentUser: UserProfile) {
        val wasLiked = post.id in _likedPostIds.value
        _likedPostIds.value = if (wasLiked) _likedPostIds.value - post.id else _likedPostIds.value + post.id
        viewModelScope.launch {
            postRepository.toggleLike(post, currentUser.fullName, currentUser.avatarData)
                .onFailure {
                    _likedPostIds.value = if (wasLiked) _likedPostIds.value + post.id else _likedPostIds.value - post.id
                    _actionMessage.value = it.localizedMessage ?: "Unable to update like"
                }
        }
    }

    fun toggleSave(postId: String) {
        viewModelScope.launch {
            postRepository.toggleSavePost(postId)
                .onSuccess { saved -> _actionMessage.value = if (saved) "Saved to bookmarks" else "Removed from bookmarks" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to save post" }
        }
    }

    fun recordShare(postId: String) {
        viewModelScope.launch {
            postRepository.incrementShareCount(postId)
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            postRepository.deletePost(postId)
                .onSuccess { _actionMessage.value = "Post deleted" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to delete post" }
        }
    }

    fun reportPost(postId: String) {
        viewModelScope.launch {
            chatRepository.submitReport("POST", postId, "Reported from Home Feed")
                .onSuccess { _actionMessage.value = "Thank you. Post reported for review." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unable to report post" }
        }
    }

    fun observeComments(postId: String) = postRepository.observeComments(postId)

    fun addComment(post: Post, author: UserProfile, text: String, parentCommentId: String = "") {
        viewModelScope.launch {
            postRepository.addComment(post, author, text, parentCommentId)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to add comment" }
        }
    }
}
