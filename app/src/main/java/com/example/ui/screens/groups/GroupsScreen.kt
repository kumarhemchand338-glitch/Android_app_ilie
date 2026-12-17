package com.example.ui.screens.groups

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.OpportunityRepository
import com.example.model.GroupCommunity
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieSearchBar
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.SkillTagChip
import com.example.util.formatCount
import com.example.util.formatRelativeTime
import kotlinx.coroutines.launch

@Composable
fun GroupsScreen(
    currentUser: UserProfile,
    opportunityRepository: OpportunityRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val discoverGroups by opportunityRepository.observeDiscoverGroups().collectAsStateWithLifecycle(initialValue = emptyList())
    val myGroups by opportunityRepository.observeMyGroups(currentUser.uid).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedTab by remember { mutableStateOf("Discover") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<GroupCommunity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (selectedGroup != null) {
        GroupDetailView(
            group = (discoverGroups + myGroups).firstOrNull { it.id == selectedGroup!!.id } ?: selectedGroup!!,
            currentUser = currentUser,
            opportunityRepository = opportunityRepository,
            snackbarHostState = snackbarHostState,
            onBack = { selectedGroup = null }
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
            title = "Groups",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("groups_create_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create group")
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ILieSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search communities (Electricians, Farmers...)"
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkillTagChip(label = "Discover", selected = selectedTab == "Discover", onClick = { selectedTab = "Discover" })
                SkillTagChip(label = "My Groups (${myGroups.size})", selected = selectedTab == "My Groups", onClick = { selectedTab = "My Groups" })
            }
        }

        val list = (if (selectedTab == "Discover") discoverGroups else myGroups).filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (list.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Groups,
                        title = "No communities here yet",
                        subtitle = "Create a group like Electricians Hub, Farmers Network, or Graphic Designers.",
                        actionLabel = "Create Group",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(list, key = { it.id }) { group ->
                    val joined = currentUser.uid in group.memberIds
                    FloatingCard(onClick = { selectedGroup = group }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(group.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = if (group.groupPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                        contentDescription = if (group.groupPrivate) "Private group" else "Public group",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text("${group.category} • ${formatCount(group.membersCount)} Members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (joined) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            opportunityRepository.toggleJoinGroup(group)
                                                .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Cannot leave") }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Joined") }
                            } else {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            opportunityRepository.toggleJoinGroup(group)
                                                .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Cannot join") }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Join") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var isPrivate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Professional Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group Name") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Profession / Category") }, singleLine = true)
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                        Text("Private Community")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && category.isNotBlank(),
                    onClick = {
                        showCreateDialog = false
                        scope.launch {
                            opportunityRepository.createGroup(name, category, description, isPrivate)
                                .onSuccess { snackbarHostState.showSnackbar("Group created!") }
                                .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GroupDetailView(
    group: GroupCommunity,
    currentUser: UserProfile,
    opportunityRepository: OpportunityRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val posts by opportunityRepository.observeGroupPosts(group).collectAsStateWithLifecycle(initialValue = emptyList())
    var postDraft by remember { mutableStateOf("") }
    val isMember = currentUser.uid in group.memberIds
    val isAdmin = currentUser.uid in group.adminIds

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(title = group.name, onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FloatingCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(group.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            Text("${group.category} • ${group.membersCount} Members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isAdmin) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Admin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    if (group.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(group.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                opportunityRepository.toggleJoinGroup(group)
                                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (isMember) "Leave Group" else "Join Group")
                    }
                }
            }

            if (posts.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Groups,
                        title = "No discussions yet",
                        subtitle = "Start a discussion or ask a question in ${group.name}."
                    )
                }
            } else {
                items(posts, key = { it.id }) { gp ->
                    FloatingCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(gp.authorName, style = MaterialTheme.typography.labelLarge)
                            Text(formatRelativeTime(gp.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(gp.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (isMember) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = postDraft,
                        onValueChange = { postDraft = it },
                        placeholder = { Text("Share in ${group.name}...") },
                        modifier = Modifier.weight(1f),
                        maxLines = 3
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = {
                        if (postDraft.isNotBlank()) {
                            val txt = postDraft
                            postDraft = ""
                            scope.launch {
                                opportunityRepository.addGroupPost(group, currentUser.fullName, txt)
                            }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Post to group", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
