package com.example.data.repository

import com.example.model.ChatMessage
import com.example.model.Conversation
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

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in to access messages.")

    fun conversationIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        return db.collection("conversations")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastMessageAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, "conversations")
                throw error
            }
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> {
        if (chatId.isBlank() || userId.isBlank() || auth.currentUser?.uid != userId) return emptyFlow()
        return db.collection("conversations").document(chatId).collection("messages")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, "conversations/$chatId/messages")
                throw error
            }
    }

    suspend fun getOrCreateConversation(
        me: UserProfile,
        other: UserProfile,
        isFollowingOther: Boolean
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val chatId = conversationIdFor(uid, other.uid)
        val docRef = db.collection("conversations").document(chatId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val sortedIds = listOf(uid, other.uid).sorted()
                docRef.set(
                    mapOf(
                        "participantIds" to sortedIds,
                        "participantNames" to mapOf(uid to me.fullName, other.uid to other.fullName),
                        "participantAvatars" to mapOf(uid to me.avatarData.take(200_000), other.uid to other.avatarData.take(200_000)),
                        "participantProfessions" to mapOf(uid to me.profession, other.uid to other.profession),
                        "lastMessage" to "",
                        "lastSenderId" to uid,
                        "activeRequest" to !isFollowingOther,
                        "acceptedBy" to if (isFollowingOther) sortedIds else listOf(uid),
                        "typingUserIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "lastMessageAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        participantIds: List<String>,
        senderName: String,
        senderAvatar: String,
        text: String,
        mediaData: String = "",
        mediaKind: String = "NONE"
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanText = InputValidator.sanitizeText(text, 2000)
        if (cleanText.isEmpty() && mediaData.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        val convRef = db.collection("conversations").document(chatId)
        val msgRef = convRef.collection("messages").document()
        val previewText = when {
            cleanText.isNotEmpty() -> cleanText.take(500)
            mediaKind == "VIDEO" -> "Sent a video"
            else -> "Sent a photo"
        }
        return try {
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to chatId,
                    "participantIds" to participantIds,
                    "senderId" to uid,
                    "text" to cleanText,
                    "mediaData" to mediaData.take(450_000),
                    "mediaKind" to mediaKind,
                    "readBy" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to previewText,
                    "lastSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUserIds" to FieldValue.arrayRemove(uid)
                )
            )
            val recipientId = participantIds.firstOrNull { it != uid }
            if (recipientId != null) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to recipientId,
                        "actorId" to uid,
                        "actorName" to senderName.ifBlank { "Someone" }.take(80),
                        "actorAvatar" to senderAvatar.take(450_000),
                        "type" to "MESSAGE",
                        "targetId" to chatId,
                        "message" to "sent you a message: \"${previewText.take(60)}\"",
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
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptMessageRequest(chatId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val convRef = db.collection("conversations").document(chatId)
        return try {
            convRef.update(
                mapOf(
                    "activeRequest" to false,
                    "acceptedBy" to FieldValue.arrayUnion(uid)
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun setTyping(chatId: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val convRef = db.collection("conversations").document(chatId)
        try {
            val op = if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            convRef.update("typingUserIds", op).await()
        } catch (_: Exception) { }
    }

    suspend fun markMessagesRead(chatId: String, messages: List<ChatMessage>) {
        val uid = auth.currentUser?.uid ?: return
        val unread = messages.filter { it.senderId != uid && uid !in it.readBy }
        if (unread.isEmpty()) return
        try {
            val batch = db.batch()
            unread.take(20).forEach { msg ->
                val ref = db.collection("conversations").document(chatId).collection("messages").document(msg.id)
                batch.update(ref, "readBy", FieldValue.arrayUnion(uid))
            }
            batch.commit().await()
        } catch (_: Exception) { }
    }

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("reports").document()
        return try {
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(260),
                    "reason" to InputValidator.sanitizeText(reason, 500).ifEmpty { "Inappropriate behavior" },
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
}
