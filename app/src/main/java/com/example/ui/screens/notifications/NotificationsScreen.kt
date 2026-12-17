package com.example.ui.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.OpportunityRepository
import com.example.model.AppNotification
import com.example.model.NotificationType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.SkillTagChip
import com.example.ui.components.UserAvatar
import com.example.util.formatRelativeTime
import kotlinx.coroutines.launch

@Composable
fun NotificationsScreen(
    currentUserId: String,
    opportunityRepository: OpportunityRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("All") }
    val notifications by opportunityRepository.observeNotifications(currentUserId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val filters = remember { listOf("All", "Jobs", "Social", "System") }
    val filtered = notifications.filter { notif ->
        if (filter == "All") true
        else NotificationType.fromRaw(notif.type).filterLabel == filter
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(
            title = "Notifications",
            onBack = onBack,
            actions = {
                if (notifications.any { it.unread }) {
                    IconButton(
                        onClick = { scope.launch { opportunityRepository.markAllNotificationsRead(notifications) } },
                        modifier = Modifier.testTag("notifications_mark_all_read")
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = "Mark all as read")
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Notification settings")
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { label ->
                SkillTagChip(
                    label = label,
                    selected = filter == label,
                    onClick = { filter = label }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "All caught up",
                        subtitle = "New followers, likes, comments, job updates, and messages will appear here."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { notif ->
                    FloatingCard(
                        onClick = {
                            scope.launch {
                                if (notif.unread) opportunityRepository.markNotificationRead(notif.id)
                            }
                            onNotificationClick(notif)
                        },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                UserAvatar(
                                    name = notif.actorName,
                                    avatarData = notif.actorAvatar,
                                    size = 44.dp
                                )
                                val badgeIcon = when (notif.type) {
                                    "LIKE" -> Icons.Rounded.Favorite
                                    "JOB", "APPLICATION" -> Icons.Rounded.Work
                                    else -> Icons.Rounded.PersonAdd
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            badgeIcon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                            append(notif.actorName)
                                        }
                                        append(" ")
                                        append(notif.message)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = formatRelativeTime(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (notif.unread) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
