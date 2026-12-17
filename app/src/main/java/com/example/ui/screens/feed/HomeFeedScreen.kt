package com.example.ui.screens.feed

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Comment
import com.example.model.Post
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.OfficialILieLogo
import com.example.ui.components.PostCard
import com.example.ui.components.UserAvatar
import com.example.util.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    viewModel: HomeFeedViewModel,
    currentUser: UserProfile,
    blockedUserIds: Set<String>,
    snackbarHostState: SnackbarHostState,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenCreatePost: () -> Unit,
    onEditPost: (Post) -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val context = LocalContext.current
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val professionals by viewModel.professionals.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val savedPostIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var activeCommentPost by remember { mutableStateOf<Post?>(null) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Brand Header (Official iL logo + i Lie ONLY on Home Feed as specified)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OfficialILieLogo(size = 34.dp, cornerRadius = 9.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "i Lie",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_button")) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search i Lie")
                }
                IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("home_notifications_button")) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge { Text(unreadNotifications.coerceAtMost(99).toString()) }
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                }
                IconButton(onClick = onOpenMessages, modifier = Modifier.testTag("home_messages_button")) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Messages")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Stories / Active Professionals Strip
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable(onClick = onOpenCreatePost)
                                .testTag("story_add_post")
                        ) {
                            Box(modifier = Modifier.size(56.dp)) {
                                UserAvatar(
                                    name = currentUser.fullName,
                                    avatarData = currentUser.avatarData,
                                    size = 56.dp
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Add update",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Add Work",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    items(professionals.take(12), key = { it.uid }) { pro ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable { onOpenUserProfile(pro.uid) }
                        ) {
                            UserAvatar(
                                name = pro.fullName,
                                avatarData = pro.avatarData,
                                size = 56.dp,
                                ringColor = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = pro.fullName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Create Post Shortcut Card
            item {
                FloatingCard(
                    onClick = onOpenCreatePost,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.testTag("feed_create_shortcut")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            name = currentUser.fullName,
                            avatarData = currentUser.avatarData,
                            size = 40.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Share your work, skills, or update...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Attach photo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Feed Tabs: For You | Following | Trending
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FeedTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { viewModel.selectTab(tab) }
                                    .testTag("feed_tab_${tab.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Posts State
            when (val state = postsState) {
                is UiState.Loading -> {
                    item { LoadingSkeletonList(count = 2) }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.DynamicFeed,
                            title = "Could not load feed",
                            subtitle = state.message,
                            actionLabel = "Retry",
                            onAction = { viewModel.loadMorePosts() }
                        )
                    }
                }
                is UiState.Success -> {
                    val visiblePosts = state.data
                        .filter { it.authorId !in blockedUserIds }
                        .let { list ->
                            when (selectedTab) {
                                FeedTab.FOR_YOU -> list
                                FeedTab.FOLLOWING -> list.filter { it.authorId in followingIds || it.authorId == currentUser.uid }
                                FeedTab.TRENDING -> list.sortedByDescending { it.likesCount * 2 + it.commentsCount * 3 + it.sharesCount }
                            }
                        }

                    if (visiblePosts.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.DynamicFeed,
                                title = if (selectedTab == FeedTab.FOLLOWING) "Follow professionals to build your feed" else "No posts yet",
                                subtitle = "Share a project photo, trade tip, or career milestone to inspire the community.",
                                actionLabel = "Create First Post",
                                onAction = onOpenCreatePost
                            )
                        }
                    } else {
                        items(visiblePosts, key = { it.id }) { post ->
                            PostCard(
                                post = post,
                                isOwnPost = post.authorId == currentUser.uid,
                                isFollowingAuthor = post.authorId in followingIds,
                                isLiked = post.id in likedPostIds,
                                isSaved = post.id in savedPostIds,
                                onAuthorClick = { onOpenUserProfile(post.authorId) },
                                onFollowClick = { viewModel.toggleFollow(post.authorId, currentUser) },
                                onLikeClick = { viewModel.toggleLike(post, currentUser) },
                                onCommentClick = { activeCommentPost = post },
                                onShareClick = {
                                    viewModel.recordShare(post.id)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${post.authorName} on i Lie:\n${post.caption}")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share post"))
                                },
                                onSaveClick = { viewModel.toggleSave(post.id) },
                                onEditClick = { onEditPost(post) },
                                onDeleteClick = { viewModel.deletePost(post.id) },
                                onReportClick = { viewModel.reportPost(post.id) }
                            )
                        }

                        // Suggested Professionals Block
                        if (professionals.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Suggested Professionals",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(professionals.take(6), key = { "sug_${it.uid}" }) { pro ->
                                            val isFol = pro.uid in followingIds
                                            FloatingCard(
                                                onClick = { onOpenUserProfile(pro.uid) },
                                                modifier = Modifier.width(165.dp),
                                                contentPadding = PaddingValues(12.dp)
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    UserAvatar(
                                                        name = pro.fullName,
                                                        avatarData = pro.avatarData,
                                                        size = 52.dp
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = pro.fullName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = pro.profession.ifBlank { "Professional" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(Modifier.height(10.dp))
                                                    OutlinedButton(
                                                        onClick = { viewModel.toggleFollow(pro.uid, currentUser) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                    ) {
                                                        Text(if (isFol) "Following" else "Follow")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = { viewModel.loadMorePosts() }) {
                                    Text("Load more posts")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Comments & Replies Bottom Sheet
    val commentPost = activeCommentPost
    if (commentPost != null) {
        CommentsBottomSheet(
            post = commentPost,
            viewModel = viewModel,
            currentUser = currentUser,
            onDismiss = { activeCommentPost = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsBottomSheet(
    post: Post,
    viewModel: HomeFeedViewModel,
    currentUser: UserProfile,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val comments by viewModel.observeComments(post.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Comments (${comments.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                if (comments.isEmpty()) {
                    item {
                        Text(
                            text = "No comments yet. Start the conversation!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(comments, key = { it.id }) { comment ->
                        val isReply = comment.parentCommentId.isNotBlank()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (isReply) 28.dp else 0.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            UserAvatar(
                                name = comment.authorName,
                                avatarData = comment.authorAvatar,
                                size = 34.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = comment.authorName,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = formatRelativeTime(comment.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    replyingTo = comment
                                    commentText = "@${comment.authorName} "
                                }) {
                                    Text("Reply", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            if (replyingTo != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Replying to ${replyingTo!!.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { replyingTo = null }) {
                        Text("Cancel", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    placeholder = { Text("Write a comment...") },
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            viewModel.addComment(
                                post = post,
                                author = currentUser,
                                text = commentText,
                                parentCommentId = replyingTo?.id ?: ""
                            )
                            commentText = ""
                            replyingTo = null
                        }
                    },
                    modifier = Modifier.testTag("submit_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send comment",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
