package com.example.data.repository

import com.example.model.CareerEntry
import com.example.model.PortfolioProject
import com.example.model.UserPrivateInfo
import com.example.model.UserProfile
import com.example.model.UserReview
import com.example.util.InputValidator
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // Keep Firestore networking enabled before server-backed profile operations.
    // A previous offline state otherwise makes even the final registration save fail.
    private suspend fun ensureFirestoreNetwork() {
        db.enableNetwork().await()
    }

    suspend fun ensureProfileInitialized(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val docRef = db.collection("users").document(uid)
        val privateRef = docRef.collection("private").document("info")
        return try {
            ensureFirestoreNetwork()
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val displayName = (firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "i Lie Professional").take(80)
            val avatar = firebaseUser.photoUrl?.toString()?.take(450_000) ?: ""
            val payload = mapOf(
                "uid" to uid,
                "fullName" to displayName,
                "avatarData" to avatar,
                "coverData" to "",
                "profession" to "Skilled Professional",
                "skills" to emptyList<String>(),
                "experienceYears" to 0L,
                "bio" to "",
                "country" to "",
                "state" to "",
                "city" to "",
                "preferredLanguage" to "English",
                "accountPrivate" to false,
                "profileCompleted" to false,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "rating" to 0.0,
                "reviewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val privatePayload = mapOf(
                "uid" to uid,
                "email" to (firebaseUser.email ?: "").take(160),
                "phoneNumber" to (firebaseUser.phoneNumber ?: "").take(40),
                "blockedUserIds" to emptyList<String>(),
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyMessages" to true,
                "notifyJobs" to true,
                "notifyFollows" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            privateRef.set(privatePayload).await()

            val createdSnap = docRef.get().await()
            val profile = createdSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(uid = uid, fullName = displayName, profession = "Skilled Professional")
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        if (userId.isBlank() || auth.currentUser == null) return emptyFlow()
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                emit(null)
            }
    }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        val path = "users/$userId/private/info"
        return db.collection("users").document(userId).collection("private").document("info")
            .snapshots()
            .map { it.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                emit(null)
            }
    }

    fun observePublicProfessionals(limitCount: Long = 50L): Flow<List<UserProfile>> {
        if (auth.currentUser == null) return emptyFlow()
        val path = "users"
        return db.collection("users")
            .whereEqualTo("accountPrivate", false)
            .limit(limitCount)
            .snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun updateProfile(
        fullName: String,
        profession: String,
        skills: List<String>,
        experienceYears: Long,
        bio: String,
        country: String,
        state: String,
        city: String,
        preferredLanguage: String,
        avatarData: String? = null,
        coverData: String? = null,
        markCompleted: Boolean = true
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid)
        return try {
            ensureFirestoreNetwork()
            val cleanName = InputValidator.sanitizeText(fullName, 80).ifEmpty { "i Lie Professional" }
            val cleanProfession = InputValidator.sanitizeText(profession, 80).ifEmpty { "Skilled Professional" }
            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "profession" to cleanProfession,
                "skills" to skills.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(25),
                "experienceYears" to experienceYears.coerceIn(0L, 80L),
                "bio" to InputValidator.sanitizeText(bio, 600),
                "country" to InputValidator.sanitizeText(country, 80),
                "state" to InputValidator.sanitizeText(state, 80),
                "city" to InputValidator.sanitizeText(city, 80),
                "preferredLanguage" to InputValidator.sanitizeText(preferredLanguage, 40).ifEmpty { "English" },
                "profileCompleted" to markCompleted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) updates["avatarData"] = avatarData.take(450_000)
            if (coverData != null) updates["coverData"] = coverData.take(450_000)
            // Avoid a read-before-write here: a server-backed get() fails when the
            // Firestore client is offline, even though the SDK can queue writes locally.
            // Update first; if the profile really does not exist, create a complete
            // rules-valid document. This also supports the local fallback profile path.
            try {
                docRef.update(updates).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "accountPrivate" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                createPayload.putAll(updates)
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateContactAndPrefs(
        email: String? = null,
        phoneNumber: String? = null,
        notifyLikes: Boolean? = null,
        notifyComments: Boolean? = null,
        notifyMessages: Boolean? = null,
        notifyJobs: Boolean? = null,
        notifyFollows: Boolean? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("private").document("info")
        return try {
            ensureFirestoreNetwork()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            email?.let { updates["email"] = it.trim().take(160) }
            phoneNumber?.let { updates["phoneNumber"] = it.trim().take(40) }
            notifyLikes?.let { updates["notifyLikes"] = it }
            notifyComments?.let { updates["notifyComments"] = it }
            notifyMessages?.let { updates["notifyMessages"] = it }
            notifyJobs?.let { updates["notifyJobs"] = it }
            notifyFollows?.let { updates["notifyFollows"] = it }
            // Avoid a read-before-write so a missing/offline cache does not block
            // the final registration step. Create the private document only on NOT_FOUND.
            try {
                docRef.update(updates).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                createPayload.putAll(updates)
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setAccountPrivate(isPrivate: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "accountPrivate" to isPrivate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUserId: String, shouldBlock: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("private").document("info")
        return try {
            val updateVal = if (shouldBlock) FieldValue.arrayUnion(targetUserId) else FieldValue.arrayRemove(targetUserId)
            docRef.update(
                mapOf(
                    "blockedUserIds" to updateVal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        val path = "users/$userId/following"
        return db.collection("users").document(userId).collection("following")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                emit(emptySet())
            }
    }

    fun observeFollowerIds(userId: String): Flow<Set<String>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        val path = "users/$userId/followers"
        return db.collection("users").document(userId).collection("followers")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                emit(emptySet())
            }
    }

    suspend fun toggleFollow(targetUserId: String, currentUserName: String, currentUserAvatar: String): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid == targetUserId) return Result.failure(IllegalArgumentException("Cannot follow yourself"))
        val followingRef = db.collection("users").document(uid).collection("following").document(targetUserId)
        val followerRef = db.collection("users").document(targetUserId).collection("followers").document(uid)
        val myDoc = db.collection("users").document(uid)
        val targetDoc = db.collection("users").document(targetUserId)

        return try {
            val alreadyFollowing = followingRef.get().await().exists()
            val batch = db.batch()
            if (alreadyFollowing) {
                batch.delete(followingRef)
                batch.delete(followerRef)
                batch.update(myDoc, mapOf("followingCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetDoc, mapOf("followersCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                batch.set(followingRef, mapOf("targetId" to targetUserId, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(followerRef, mapOf("followerId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(myDoc, mapOf("followingCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(targetDoc, mapOf("followersCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to targetUserId,
                        "actorId" to uid,
                        "actorName" to currentUserName.ifBlank { "Someone" }.take(80),
                        "actorAvatar" to currentUserAvatar.take(450_000),
                        "type" to "FOLLOW",
                        "targetId" to uid,
                        "message" to "started following you.",
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(!alreadyFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, followingRef.path)
            Result.failure(e)
        }
    }

    // Portfolio
    fun observePortfolio(userId: String): Flow<List<PortfolioProject>> {
        if (userId.isBlank() || auth.currentUser == null) return emptyFlow()
        val path = "users/$userId/portfolio"
        return db.collection("users").document(userId).collection("portfolio")
            .whereEqualTo("ownerVisible", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(PortfolioProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun savePortfolioProject(project: PortfolioProject): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val colRef = db.collection("users").document(uid).collection("portfolio")
        val docRef = if (project.id.isNotBlank()) colRef.document(project.id) else colRef.document()
        return try {
            if (project.id.isNotBlank()) {
                docRef.update(
                    mapOf(
                        "title" to InputValidator.sanitizeText(project.title, 120),
                        "description" to InputValidator.sanitizeText(project.description, 1000),
                        "mediaData" to project.mediaData.take(550_000),
                        "mediaKind" to project.mediaKind,
                        "skillsUsed" to project.skillsUsed.take(15),
                        "projectDate" to project.projectDate.take(40),
                        "clientName" to project.clientName.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to InputValidator.sanitizeText(project.title, 120),
                        "description" to InputValidator.sanitizeText(project.description, 1000),
                        "mediaData" to project.mediaData.take(550_000),
                        "mediaKind" to project.mediaKind,
                        "skillsUsed" to project.skillsUsed.take(15),
                        "projectDate" to project.projectDate.take(40),
                        "clientName" to project.clientName.take(100),
                        "ownerVisible" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePortfolioProject(projectId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("portfolio").document(projectId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // Career Entries (experiences / education / certificates)
    fun observeCareerEntries(userId: String, subcollection: String): Flow<List<CareerEntry>> {
        if (userId.isBlank() || auth.currentUser == null) return emptyFlow()
        val path = "users/$userId/$subcollection"
        return db.collection("users").document(userId).collection(subcollection)
            .whereEqualTo("ownerVisible", true)
            .snapshots()
            .map { snap -> snap.toObjects(CareerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun addCareerEntry(subcollection: String, title: String, organization: String, period: String, details: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection(subcollection).document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to InputValidator.sanitizeText(title, 120),
                    "organization" to InputValidator.sanitizeText(organization, 120),
                    "period" to InputValidator.sanitizeText(period, 60),
                    "details" to InputValidator.sanitizeText(details, 500),
                    "ownerVisible" to true,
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

    suspend fun deleteCareerEntry(subcollection: String, entryId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection(subcollection).document(entryId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // Reviews
    fun observeReviews(userId: String): Flow<List<UserReview>> {
        if (userId.isBlank() || auth.currentUser == null) return emptyFlow()
        val path = "users/$userId/reviews"
        return db.collection("users").document(userId).collection("reviews")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap -> snap.toObjects(UserReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun deleteUserDocument(): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.collection("private").document("info").delete().await()
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userRef.path)
            Result.failure(e)
        }
    }
}
