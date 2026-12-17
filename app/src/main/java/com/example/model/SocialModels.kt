package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PostVisibility(val label: String) {
    PUBLIC("Everyone"),
    FOLLOWERS("Followers"),
    PRIVATE("Only Me");

    companion object {
        fun fromRaw(raw: String): PostVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorProfession: String = "",
    val authorAvatar: String = "",
    val authorLocation: String = "",
    val caption: String = "",
    val mediaUrls: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val taggedUserNames: List<String> = emptyList(),
    val location: String = "",
    val visibility: String = PostVisibility.PUBLIC.name,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorProfession: String = "",
    val authorAvatar: String = "",
    val parentCommentId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class NotificationType(val filterLabel: String) {
    FOLLOW("Social"),
    LIKE("Social"),
    COMMENT("Social"),
    MENTION("Social"),
    MESSAGE("Social"),
    JOB("Jobs"),
    APPLICATION("Jobs"),
    GROUP("System");

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.name == raw } ?: FOLLOW
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorAvatar: String = "",
    val type: String = NotificationType.FOLLOW.name,
    val targetId: String = "",
    val message: String = "",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
