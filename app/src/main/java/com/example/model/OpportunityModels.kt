package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class JobListing(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val companyLogo: String = "",
    val title: String = "",
    val category: String = "Trades",
    val description: String = "",
    val requiredSkills: List<String> = emptyList(),
    val experienceRequired: String = "1-3 years",
    val salaryRange: String = "",
    val salaryMin: Long = 0L,
    val jobType: String = "Full-time",
    val remoteWork: Boolean = false,
    val location: String = "",
    val deadline: String = "",
    val status: String = "OPEN",
    val applicantsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobApplication(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val jobTitle: String = "",
    val companyName: String = "",
    val jobOwnerId: String = "",
    val applicantId: String = "",
    val applicantName: String = "",
    val applicantProfession: String = "",
    val coverNote: String = "",
    val status: String = "SUBMITTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessPage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val industry: String = "",
    val description: String = "",
    val location: String = "",
    val website: String = "",
    val contactInfo: String = "",
    val logoData: String = "",
    val coverData: String = "",
    val services: List<String> = emptyList(),
    val products: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupCommunity(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val groupPrivate: Boolean = false,
    val adminIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val membersCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupPost(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val groupPublic: Boolean = true,
    val groupMemberIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val participantProfessions: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val activeRequest: Boolean = false,
    val acceptedBy: List<String> = emptyList(),
    val typingUserIds: List<String> = emptyList(),
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val text: String = "",
    val mediaData: String = "",
    val mediaKind: String = "NONE",
    val readBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
