package com.example.data.repository

import com.example.model.AppNotification
import com.example.model.BusinessPage
import com.example.model.GroupCommunity
import com.example.model.GroupPost
import com.example.model.JobApplication
import com.example.model.JobListing
import com.example.model.UserProfile
import com.example.util.InputValidator
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OpportunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in before accessing opportunities.")

    // --- JOBS ---
    fun observeOpenJobs(): Flow<List<JobListing>> {
        if (auth.currentUser == null) return emptyFlow()
        return db.collection("jobs")
            .whereEqualTo("status", "OPEN")
            .snapshots()
            .map { snap ->
                snap.toObjects(JobListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "jobs")
                throw error
            }
    }

    suspend fun createJob(
        companyName: String,
        title: String,
        category: String,
        description: String,
        requiredSkills: List<String>,
        experienceRequired: String,
        salaryRange: String,
        salaryMin: Long,
        jobType: String,
        isRemote: Boolean,
        location: String,
        deadline: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("jobs").document()
        return try {
            docRef.set(
                mapOf(
                    "createdBy" to uid,
                    "companyId" to "",
                    "companyName" to InputValidator.sanitizeText(companyName, 100),
                    "companyLogo" to "",
                    "title" to InputValidator.sanitizeText(title, 120),
                    "category" to InputValidator.sanitizeText(category, 60),
                    "description" to InputValidator.sanitizeText(description, 3000),
                    "requiredSkills" to requiredSkills.take(15),
                    "experienceRequired" to InputValidator.sanitizeText(experienceRequired, 60),
                    "salaryRange" to InputValidator.sanitizeText(salaryRange, 80),
                    "salaryMin" to salaryMin.coerceAtLeast(0L),
                    "jobType" to jobType,
                    "remoteWork" to isRemote,
                    "location" to InputValidator.sanitizeText(location, 120),
                    "deadline" to InputValidator.sanitizeText(deadline, 40),
                    "status" to "OPEN",
                    "applicantsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun applyToJob(job: JobListing, applicant: UserProfile, coverNote: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val jobRef = db.collection("jobs").document(job.id)
        val appRef = jobRef.collection("applications").document(uid)
        return try {
            val existing = appRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("You have already applied to this job."))
            }
            val batch = db.batch()
            batch.set(
                appRef,
                mapOf(
                    "jobId" to job.id,
                    "jobTitle" to job.title.take(120),
                    "companyName" to job.companyName.take(100),
                    "jobOwnerId" to job.createdBy,
                    "applicantId" to uid,
                    "applicantName" to applicant.fullName.ifBlank { "Applicant" }.take(80),
                    "applicantProfession" to applicant.profession.take(80),
                    "coverNote" to InputValidator.sanitizeText(coverNote, 1000),
                    "status" to "SUBMITTED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(jobRef, mapOf("applicantsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
            if (job.createdBy != uid) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to job.createdBy,
                        "actorId" to uid,
                        "actorName" to applicant.fullName.ifBlank { "Applicant" }.take(80),
                        "actorAvatar" to applicant.avatarData.take(450_000),
                        "type" to "APPLICATION",
                        "targetId" to job.id,
                        "message" to "applied for ${job.title.take(80)}.",
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, appRef.path)
            Result.failure(e)
        }
    }

    suspend fun getMyApplicationForJob(jobId: String): JobApplication? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            db.collection("jobs").document(jobId).collection("applications").document(uid)
                .get().await()
                .toObject(JobApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    // --- BUSINESSES ---
    fun observeBusinesses(): Flow<List<BusinessPage>> {
        if (auth.currentUser == null) return emptyFlow()
        return db.collection("businesses")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(BusinessPage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.followersCount }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "businesses")
                throw error
            }
    }

    suspend fun createBusiness(
        name: String,
        industry: String,
        description: String,
        location: String,
        website: String,
        contactInfo: String,
        services: List<String>,
        products: List<String>,
        logoData: String = "",
        coverData: String = ""
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("businesses").document()
        return try {
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "name" to InputValidator.sanitizeText(name, 100),
                    "industry" to InputValidator.sanitizeText(industry, 80),
                    "description" to InputValidator.sanitizeText(description, 1500),
                    "location" to InputValidator.sanitizeText(location, 120),
                    "website" to InputValidator.sanitizeText(website, 200),
                    "contactInfo" to InputValidator.sanitizeText(contactInfo, 160),
                    "logoData" to logoData.take(450_000),
                    "coverData" to coverData.take(450_000),
                    "services" to services.take(20),
                    "products" to products.take(20),
                    "followersCount" to 0L,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun isFollowingBusiness(businessId: String): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("businesses").document(businessId).collection("followers").document(uid).get().await().exists()
        } catch (_: Exception) { false }
    }

    suspend fun toggleFollowBusiness(businessId: String): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val bizRef = db.collection("businesses").document(businessId)
        val folRef = bizRef.collection("followers").document(uid)
        return try {
            val following = folRef.get().await().exists()
            val batch = db.batch()
            if (following) {
                batch.delete(folRef)
                batch.update(bizRef, mapOf("followersCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(folRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(bizRef, mapOf("followersCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(!following)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, bizRef.path)
            Result.failure(e)
        }
    }

    // --- GROUPS ---
    fun observeDiscoverGroups(): Flow<List<GroupCommunity>> {
        if (auth.currentUser == null) return emptyFlow()
        return db.collection("groups")
            .whereEqualTo("groupPrivate", false)
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupCommunity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.membersCount }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "groups")
                throw error
            }
    }

    fun observeMyGroups(userId: String): Flow<List<GroupCommunity>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        return db.collection("groups")
            .whereArrayContains("memberIds", userId)
            .snapshots()
            .map { snap -> snap.toObjects(GroupCommunity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, "groups")
                throw error
            }
    }

    suspend fun createGroup(name: String, category: String, description: String, isPrivate: Boolean): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("groups").document()
        return try {
            docRef.set(
                mapOf(
                    "name" to InputValidator.sanitizeText(name, 100),
                    "category" to InputValidator.sanitizeText(category, 60),
                    "description" to InputValidator.sanitizeText(description, 1000),
                    "groupPrivate" to isPrivate,
                    "adminIds" to listOf(uid),
                    "memberIds" to listOf(uid),
                    "membersCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleJoinGroup(group: GroupCommunity): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("groups").document(group.id)
        val isMember = uid in group.memberIds
        return try {
            if (isMember) {
                if (group.memberIds.size <= 1) {
                    return Result.failure(IllegalStateException("As the only member, you cannot leave an empty group."))
                }
                docRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "membersCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "memberIds" to FieldValue.arrayUnion(uid),
                        "membersCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(!isMember)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeGroupPosts(group: GroupCommunity): Flow<List<GroupPost>> {
        val uid = auth.currentUser?.uid ?: return emptyFlow()
        val base = db.collection("groups").document(group.id).collection("posts")
        val query = if (!group.groupPrivate) {
            base.whereEqualTo("groupPublic", true)
        } else {
            base.whereArrayContains("groupMemberIds", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(GroupPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "groups/${group.id}/posts")
                throw error
            }
    }

    suspend fun addGroupPost(group: GroupCommunity, authorName: String, text: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("groups").document(group.id).collection("posts").document()
        return try {
            docRef.set(
                mapOf(
                    "groupId" to group.id,
                    "authorId" to uid,
                    "authorName" to authorName.ifBlank { "Member" }.take(80),
                    "text" to InputValidator.sanitizeText(text, 1500),
                    "groupPublic" to !group.groupPrivate,
                    "groupMemberIds" to group.memberIds.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---
    fun observeNotifications(userId: String): Flow<List<AppNotification>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        return db.collection("notifications")
            .whereEqualTo("recipientId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, "notifications")
                throw error
            }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("notifications").document(notifId)
        return try {
            ref.update("unread", false).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<AppNotification>) {
        if (auth.currentUser == null) return
        val unread = notifications.filter { it.unread }
        if (unread.isEmpty()) return
        try {
            val batch = db.batch()
            unread.take(50).forEach { notif ->
                batch.update(db.collection("notifications").document(notif.id), "unread", false)
            }
            batch.commit().await()
        } catch (_: Exception) { }
    }
}
