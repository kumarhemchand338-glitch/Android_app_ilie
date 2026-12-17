package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val avatarData: String = "",
    val coverData: String = "",
    val profession: String = "",
    val skills: List<String> = emptyList(),
    val experienceYears: Long = 0L,
    val bio: String = "",
    val country: String = "",
    val state: String = "",
    val city: String = "",
    val preferredLanguage: String = "English",
    val accountPrivate: Boolean = false,
    val profileCompleted: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val rating: Double = 0.0,
    val reviewsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayLocation: String
        get() = listOf(city, state, country).filter { it.isNotBlank() }.joinToString(", ")
}

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val blockedUserIds: List<String> = emptyList(),
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyJobs: Boolean = true,
    val notifyFollows: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PortfolioProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val mediaData: String = "",
    val mediaKind: String = "PHOTO",
    val skillsUsed: List<String> = emptyList(),
    val projectDate: String = "",
    val clientName: String = "",
    val ownerVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val organization: String = "",
    val period: String = "",
    val details: String = "",
    val ownerVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserReview(
    @DocumentId val id: String = "",
    val reviewerId: String = "",
    val reviewerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
