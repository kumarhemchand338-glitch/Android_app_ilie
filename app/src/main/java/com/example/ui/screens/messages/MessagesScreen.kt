package com.example.ui.screens.messages

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.ChatRepository
import com.example.data.repository.UserRepository
import com.example.model.Conversation
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieSearchBar
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.MessageBubble
import com.example.ui.components.SkillTagChip
import com.example.ui.components.UserAvatar
import com.example.util.ImageCompressor
import com.example.util.formatRelativeTime
import kotlinx.coroutines.launch

@Composable
fun MessagesScreen(
    currentUser: UserProfile,
    blockedUserIds: Set<String>,
    chatRepository: ChatRepository,
    userRepository: UserRepository,
    snackbarHostState: SnackbarHostState,
    initialChatId: String? = null,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeChatId by remember(initialChatId) { mutableStateOf(initialChatId) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Chats") } // Chats, Requests
    var showNewChatPicker by remember { mutableStateOf(false) }

    val conversations by chatRepository.observeConversations(currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val professionals by userRepository.observePublicProfessionals(50L)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val followingIds by userRepository.observeFollowingIds(currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptySet())

    val activeConversation = conversations.firstOrNull { it.id == activeChatId }

    if (activeChatId != null && activeConversation != null) {
        ChatDetailScreen(
            conversation = activeConversation,
            currentUser = currentUser,
            chatRepository = chatRepository,
            userRepository = userRepository,
            snackbarHostState = snackbarHostState,
            onBack = { activeChatId = null }
        )
        return
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(
            title = "Messages",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { showNewChatPicker = true },
                    modifier = Modifier.testTag("messages_new_chat")
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = "Start new chat")
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ILieSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search chats..."
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val requestCount = conversations.count { it.activeRequest && currentUser.uid !in it.acceptedBy }
                SkillTagChip(label = "All Chats", selected = filterMode == "Chats", onClick = { filterMode = "Chats" })
                SkillTagChip(
                    label = if (requestCount > 0) "Requests ($requestCount)" else "Requests",
                    selected = filterMode == "Requests",
                    onClick = { filterMode = "Requests" }
                )
            }
        }

        val visibleConversations = conversations
            .filter { conv ->
                val otherId = conv.participantIds.firstOrNull { it != currentUser.uid } ?: ""
                otherId !in blockedUserIds
            }
            .filter { conv ->
                val isPendingRequest = conv.activeRequest && currentUser.uid !in conv.acceptedBy
                if (filterMode == "Requests") isPendingRequest else !isPendingRequest
            }
            .filter { conv ->
                if (searchQuery.isBlank()) true
                else {
                    val otherId = conv.participantIds.firstOrNull { it != currentUser.uid } ?: ""
                    val otherName = conv.participantNames[otherId] ?: ""
                    otherName.contains(searchQuery, ignoreCase = true) ||
                        conv.lastMessage.contains(searchQuery, ignoreCase = true)
                }
            }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visibleConversations.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = if (filterMode == "Requests") "No message requests" else "No conversations yet",
                        subtitle = "Message electricians, designers, clients, or recruiters directly on i Lie.",
                        actionLabel = "Start Conversation",
                        onAction = { showNewChatPicker = true }
                    )
                }
            } else {
                items(visibleConversations, key = { it.id }) { conv ->
                    val otherId = conv.participantIds.firstOrNull { it != currentUser.uid } ?: ""
                    val otherName = conv.participantNames[otherId] ?: "Professional"
                    val otherAvatar = conv.participantAvatars[otherId] ?: ""
                    val isOtherTyping = otherId in conv.typingUserIds

                    FloatingCard(
                        onClick = { activeChatId = conv.id },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                name = otherName,
                                avatarData = otherAvatar,
                                size = 48.dp,
                                showOnlineBadge = true
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = otherName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatRelativeTime(conv.lastMessageAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = if (isOtherTyping) "Typing..." else conv.lastMessage.ifBlank { "Tap to chat" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOtherTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatPicker) {
        val candidates = professionals.filter { it.uid != currentUser.uid && it.uid !in blockedUserIds }
        AlertDialog(
            onDismissRequest = { showNewChatPicker = false },
            title = { Text("Start New Chat") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other professionals available yet. Once others join i Lie, you can message them here.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(candidates, key = { it.uid }) { pro ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showNewChatPicker = false
                                        scope.launch {
                                            chatRepository.getOrCreateConversation(currentUser, pro, pro.uid in followingIds)
                                                .onSuccess { activeChatId = it }
                                                .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(pro.fullName, pro.avatarData, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(pro.fullName, style = MaterialTheme.typography.labelLarge)
                                    Text(pro.profession, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ChatDetailScreen(
    conversation: Conversation,
    currentUser: UserProfile,
    chatRepository: ChatRepository,
    userRepository: UserRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val otherId = conversation.participantIds.firstOrNull { it != currentUser.uid } ?: ""
    val otherName = conversation.participantNames[otherId] ?: "Professional"
    val otherAvatar = conversation.participantAvatars[otherId] ?: ""
    val otherProfession = conversation.participantProfessions[otherId] ?: ""
    val isOtherTyping = otherId in conversation.typingUserIds
    val needsAccept = conversation.activeRequest && currentUser.uid !in conversation.acceptedBy

    val messages by chatRepository.observeMessages(conversation.id, currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                ImageCompressor.compressUriToDataUrl(context, it, maxDimension = 640, maxBytes = 250_000)
                    .onSuccess { dataUrl ->
                        chatRepository.sendMessage(
                            chatId = conversation.id,
                            participantIds = conversation.participantIds,
                            senderName = currentUser.fullName,
                            senderAvatar = currentUser.avatarData,
                            text = "",
                            mediaData = dataUrl,
                            mediaKind = "PHOTO"
                        )
                    }
                    .onFailure { snackbarHostState.showSnackbar("Unable to attach photo") }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            chatRepository.markMessagesRead(conversation.id, messages)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(62.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to messages")
                }
                UserAvatar(otherName, otherAvatar, size = 38.dp, showOnlineBadge = true)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(otherName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (isOtherTyping) "Typing..." else otherProfession.ifBlank { "Active" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOtherTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Block User") },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    userRepository.toggleBlockUser(otherId, true)
                                    onBack()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Report Conversation") },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    chatRepository.submitReport("MESSAGE", conversation.id, "Reported chat")
                                        .onSuccess { snackbarHostState.showSnackbar("Conversation reported") }
                                }
                            }
                        )
                    }
                }
            }
        }

        if (needsAccept) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Message Request", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Button(
                        onClick = { scope.launch { chatRepository.acceptMessageRequest(conversation.id) } },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Accept") }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    isMine = msg.senderId == currentUser.uid,
                    isReadByOther = otherId in msg.readBy
                )
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Send photo", tint = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        scope.launch { chatRepository.setTyping(conversation.id, it.isNotBlank()) }
                    },
                    placeholder = { Text("Type a message...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            val textToSend = draft
                            draft = ""
                            scope.launch {
                                chatRepository.sendMessage(
                                    chatId = conversation.id,
                                    participantIds = conversation.participantIds,
                                    senderName = currentUser.fullName,
                                    senderAvatar = currentUser.avatarData,
                                    text = textToSend
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
