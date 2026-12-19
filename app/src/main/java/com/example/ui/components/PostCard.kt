package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Post
import com.example.ui.theme.LikeRed
import com.example.util.formatCount
import com.example.util.formatRelativeTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(
    post: Post,
    isOwnPost: Boolean,
    isFollowingAuthor: Boolean,
    isLiked: Boolean,
    showFollowAction: Boolean = false,
    isSaved: Boolean,
    onAuthorClick: () -> Unit,
    onFollowClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onReportClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    FloatingCard(modifier = modifier) {
        // Header row: Avatar, Name, Profession/Location/Time, Follow, Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onAuthorClick),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = post.authorName,
                    avatarData = post.authorAvatar,
                    size = 44.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (post.authorProfession.isNotBlank()) append(post.authorProfession)
                        if (post.authorLocation.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(post.authorLocation)
                        }
                        val rel = formatRelativeTime(post.createdAt)
                        if (isNotEmpty()) append(" • ")
                        append(rel)
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isOwnPost && showFollowAction) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onFollowClick)
                        .testTag("post_follow_${post.id}"),
                    shape = RoundedCornerShape(50),
                    color = if (isFollowingAuthor) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (isFollowingAuthor) "Following" else "+ Follow",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isFollowingAuthor) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Post options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (isOwnPost) {
                        DropdownMenuItem(
                            text = { Text("Edit Post") },
                            onClick = { menuExpanded = false; onEditClick() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Post", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDeleteClick() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Report Post") },
                            onClick = { menuExpanded = false; onReportClick() }
                        )
                    }
                }
            }
        }

        if (post.caption.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (post.skills.isNotEmpty() || post.location.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                post.skills.forEach { skill ->
                    SkillTagChip(label = skill)
                }
                if (post.location.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = post.location,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (post.mediaUrls.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            val firstMedia = post.mediaUrls.first()
            SmartImage(
                imageData = firstMedia,
                contentDescription = "Post attachment by ${post.authorName}",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            if (post.mediaUrls.size > 1) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    post.mediaUrls.drop(1).take(3).forEach { extraUrl ->
                        SmartImage(
                            imageData = extraUrl,
                            contentDescription = "Additional post photo",
                            modifier = Modifier
                                .weight(1f)
                                .height(80.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Spacer(Modifier.height(4.dp))

        // Action bar: Like, Comment, Share, Save
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PostActionButton(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                label = formatCount(post.likesCount),
                tint = if (isLiked) LikeRed else MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = "Like post",
                testTag = "like_post_${post.id}",
                onClick = onLikeClick
            )
            PostActionButton(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = formatCount(post.commentsCount),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = "Comment on post",
                testTag = "comment_post_${post.id}",
                onClick = onCommentClick
            )
            PostActionButton(
                icon = Icons.Outlined.Share,
                label = formatCount(post.sharesCount),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = "Share post",
                testTag = "share_post_${post.id}",
                onClick = onShareClick
            )
            IconButton(
                onClick = onSaveClick,
                modifier = Modifier.testTag("save_post_${post.id}")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Save post",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun PostActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}
