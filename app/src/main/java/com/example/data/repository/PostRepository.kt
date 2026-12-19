package com.example.data.repository

import com.example.model.Comment
import com.example.model.Post
import com.example.model.PostVisibility
import com.example.model.UserProfile
import com.example.util.InputValidator
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PostRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in before accessing posts.")

    fun observePublicPosts(limitCount: Long = 40L): Flow<List<Post>> {
        if (auth.currentUser == null) return emptyFlow()
        return db.collection("posts")
            .whereEqualTo("visibility", PostVisibility.PUBLIC.name)
            .limit(limitCount)
            .snapshots()
            .map { snap ->
                snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "posts")
                throw error
            }
    }

    suspend fun loadMorePublicPosts(pageLimit: Long = 60L): Result<List<Post>> {
        if (auth.currentUser == null) return Result.success(emptyList())
        return try {
            val snap = db.collection("posts")
                .whereEqualTo("visibility", PostVisibility.PUBLIC.name)
                .limit(pageLimit)
                .get()
                .await()
            val sorted = snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "posts")
            Result.failure(e)
        }
    }

    fun observeUserPosts(userId: String): Flow<List<Post>> {
        if (userId.isBlank() || auth.currentUser == null) return emptyFlow()
        val isOwn = auth.currentUser?.uid == userId
        val query = if (isOwn) {
            db.collection("posts").whereEqualTo("authorId", userId)
        } else {
            db.collection("posts").whereEqualTo("authorId", userId).whereEqualTo("visibility", PostVisibility.PUBLIC.name)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "posts")
                throw error
            }
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        return db.collection("users").document(userId).collection("savedPosts")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$userId/savedPosts")
                throw error
            }
    }

    suspend fun isPostLikedByMe(postId: String): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("posts").document(postId).collection("likes").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun createPost(
        author: UserProfile,
        caption: String,
        mediaUrls: List<String>,
        skills: List<String>,
        location: String,
        taggedUserNames: List<String>,
        visibility: PostVisibility
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("posts").document()
        val userRef = db.collection("users").document(uid)
        return try {
            val cleanCaption = InputValidator.sanitizeText(caption, 2000)
            val hashtags = InputValidator.extractHashtags(cleanCaption)
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.fullName.ifBlank { "i Lie User" }.take(80),
                    "authorProfession" to author.profession.take(80),
                    "authorAvatar" to author.avatarData.take(450_000),
                    "authorLocation" to author.displayLocation.take(120),
                    "caption" to cleanCaption,
                    "mediaUrls" to mediaUrls.take(4),
                    "hashtags" to hashtags,
                    "skills" to skills.take(15),
                    "taggedUserNames" to taggedUserNames.take(15),
                    "location" to InputValidator.sanitizeText(location, 120),
                    "visibility" to visibility.name,
                    "likesCount" to 0L,
                    "commentsCount" to 0L,
                    "sharesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(userRef, mapOf("postsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePost(
        postId: String,
        caption: String,
        skills: List<String>,
        location: String,
        visibility: PostVisibility
    ): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("posts").document(postId)
        return try {
            val cleanCaption = InputValidator.sanitizeText(caption, 2000)
            docRef.update(
                mapOf(
                    "caption" to cleanCaption,
                    "hashtags" to InputValidator.extractHashtags(cleanCaption),
                    "skills" to skills.take(15),
                    "location" to InputValidator.sanitizeText(location, 120),
                    "visibility" to visibility.name,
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

    suspend fun deletePost(postId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("posts").document(postId)
        val userRef = db.collection("users").document(uid)
        return try {
            val batch = db.batch()
            batch.delete(docRef)
            batch.update(userRef, mapOf("postsCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(post: Post, actorName: String, actorAvatar: String): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val postRef = db.collection("posts").document(post.id)
        val likeRef = postRef.collection("likes").document(uid)
        val notificationRef = if (post.authorId != uid) db.collection("notifications").document() else null
        return try {
            // Read the like edge and update the counter in one transaction. A read-then-batch
            // sequence can race when a user taps Like repeatedly or the network retries.
            val isNowLiked = db.runTransaction { transaction ->
                val existingLike = transaction.get(likeRef).exists()
                if (existingLike) {
                    transaction.delete(likeRef)
                    transaction.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        likeRef,
                        mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())
                    )
                    transaction.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    notificationRef?.let { notifRef ->
                        transaction.set(
                            notifRef,
                            mapOf(
                                "recipientId" to post.authorId,
                                "actorId" to uid,
                                "actorName" to actorName.ifBlank { "Someone" }.take(80),
                                "actorAvatar" to actorAvatar.take(450_000),
                                "type" to "LIKE",
                                "targetId" to post.id,
                                "message" to "liked your post.",
                                "unread" to true,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                !existingLike
            }.await()
            Result.success(isNowLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(postId: String): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val saveRef = db.collection("users").document(uid).collection("savedPosts").document(postId)
        return try {
            val exists = saveRef.get().await().exists()
            if (exists) saveRef.delete().await()
            else saveRef.set(mapOf("postId" to postId, "savedAt" to FieldValue.serverTimestamp())).await()
            Result.success(!exists)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, saveRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(postId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val postRef = db.collection("posts").document(postId)
        return try {
            postRef.update(mapOf("sharesCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path)
            Result.failure(e)
        }
    }

    fun observeComments(postId: String): Flow<List<Comment>> {
        if (postId.isBlank() || auth.currentUser == null) return emptyFlow()
        return db.collection("posts").document(postId).collection("comments")
            .whereEqualTo("postId", postId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, "posts/$postId/comments")
                throw error
            }
    }

    suspend fun addComment(
        post: Post,
        author: UserProfile,
        text: String,
        parentCommentId: String = ""
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document()
        return try {
            val cleanText = InputValidator.sanitizeText(text, 800)
            if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty"))
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to author.fullName.ifBlank { "i Lie User" }.take(80),
                    "authorProfession" to author.profession.take(80),
                    "authorAvatar" to author.avatarData.take(450_000),
                    "parentCommentId" to parentCommentId,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(postRef, mapOf("commentsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()))
            if (post.authorId != uid) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to post.authorId,
                        "actorId" to uid,
                        "actorName" to author.fullName.ifBlank { "Someone" }.take(80),
                        "actorAvatar" to author.avatarData.take(450_000),
                        "type" to "COMMENT",
                        "targetId" to post.id,
                        "message" to "commented on your post: \"${cleanText.take(60)}\"",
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
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }
}
