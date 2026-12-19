package com.example.ui.screens.network

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.UserRepository
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieSearchBar
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.SkillTagChip
import com.example.ui.components.SmartImage
import com.example.ui.components.UserAvatar
import com.example.util.formatCount
import kotlinx.coroutines.launch

enum class NetworkTab(val label: String) {
    PEOPLE("People"),
    COMPANIES("Companies"),
    GROUPS("Groups"),
    JOBS("Jobs")
}

@Composable
fun NetworkScreen(
    currentUser: UserProfile,
    blockedUserIds: Set<String>,
    userRepository: UserRepository,
    opportunityRepository: OpportunityRepository,
    snackbarHostState: SnackbarHostState,
    onOpenUserProfile: (String) -> Unit,
    onOpenBusiness: (String) -> Unit,
    onCreateBusiness: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenJobs: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(NetworkTab.PEOPLE) }
    var peopleFilter by remember { mutableStateOf("Discover") } // Discover, Following, Followers

    val professionals by userRepository.observePublicProfessionals(60L)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val followingIds by userRepository.observeFollowingIds(currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val followerIds by userRepository.observeFollowerIds(currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val businesses by opportunityRepository.observeBusinesses()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val groups by opportunityRepository.observeDiscoverGroups()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ILieTopAppBar(
            title = "Network",
            actions = {
                IconButton(onClick = onCreateBusiness, modifier = Modifier.testTag("network_add_business")) {
                    Icon(Icons.Rounded.AddBusiness, contentDescription = "Create business page")
                }
                IconButton(onClick = onOpenGroups, modifier = Modifier.testTag("network_open_groups")) {
                    Icon(Icons.Rounded.Groups, contentDescription = "Communities & Groups")
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ILieSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search people, skills, professions..."
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NetworkTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { if (tab == NetworkTab.JOBS) onOpenJobs() else selectedTab = tab }
                            .testTag("network_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                NetworkTab.PEOPLE -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Discover", "Following (${followingIds.size})", "Followers (${followerIds.size})").forEachIndexed { idx, label ->
                                val key = when (idx) {
                                    0 -> "Discover"
                                    1 -> "Following"
                                    else -> "Followers"
                                }
                                SkillTagChip(
                                    label = label,
                                    selected = peopleFilter == key,
                                    onClick = { peopleFilter = key }
                                )
                            }
                        }
                    }

                    val filtered = professionals
                        .filter { it.uid != currentUser.uid && it.uid !in blockedUserIds }
                        .filter {
                            when (peopleFilter) {
                                "Following" -> it.uid in followingIds
                                "Followers" -> it.uid in followerIds
                                else -> true
                            }
                        }
                        .filter { pro ->
                            if (query.isBlank()) true
                            else {
                                val q = query.trim().lowercase()
                                pro.fullName.lowercase().contains(q) ||
                                    pro.profession.lowercase().contains(q) ||
                                    pro.skills.any { it.lowercase().contains(q) } ||
                                    pro.displayLocation.lowercase().contains(q)
                            }
                        }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.People,
                                title = "No matching professionals",
                                subtitle = "Try a different skill or profession search, or invite colleagues to join i Lie."
                            )
                        }
                    } else {
                        items(filtered, key = { it.uid }) { pro ->
                            val isFollowing = pro.uid in followingIds
                            FloatingCard(
                                onClick = { onOpenUserProfile(pro.uid) },
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(
                                        name = pro.fullName,
                                        avatarData = pro.avatarData,
                                        size = 50.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pro.fullName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pro.profession.ifBlank { "Professional" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${formatCount(pro.followersCount)} Followers" +
                                                if (pro.displayLocation.isNotBlank()) " • ${pro.displayLocation}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (isFollowing) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    userRepository.toggleFollow(pro.uid, currentUser.fullName, currentUser.avatarData)
                                                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Following")
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    userRepository.toggleFollow(pro.uid, currentUser.fullName, currentUser.avatarData)
                                                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Follow")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                NetworkTab.COMPANIES -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Businesses & Companies", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onCreateBusiness) {
                                Text("+ Create Page")
                            }
                        }
                    }

                    val filteredBiz = businesses.filter {
                        query.isBlank() ||
                            it.name.contains(query, ignoreCase = true) ||
                            it.industry.contains(query, ignoreCase = true)
                    }

                    if (filteredBiz.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.Business,
                                title = "No business pages yet",
                                subtitle = "Create a business page to showcase services, products, and open roles.",
                                actionLabel = "Create Business Page",
                                onAction = onCreateBusiness
                            )
                        }
                    } else {
                        items(filteredBiz, key = { it.id }) { biz ->
                            FloatingCard(onClick = { onOpenBusiness(biz.id) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        if (biz.logoData.isNotBlank()) {
                                            SmartImage(biz.logoData, "${biz.name} logo", modifier = Modifier.size(48.dp))
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(biz.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("${biz.industry} • ${biz.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${formatCount(biz.followersCount)} Followers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    TextButton(onClick = { onOpenBusiness(biz.id) }) {
                                        Text("View")
                                    }
                                }
                            }
                        }
                    }
                }

                NetworkTab.JOBS -> Unit
                NetworkTab.GROUPS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Professional Communities", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onOpenGroups) {
                                Text("Open All Groups")
                            }
                        }
                    }

                    val filteredGroups = groups.filter {
                        query.isBlank() ||
                            it.name.contains(query, ignoreCase = true) ||
                            it.category.contains(query, ignoreCase = true)
                    }

                    if (filteredGroups.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.Groups,
                                title = "No public communities yet",
                                subtitle = "Start an Electricians Hub, Farmers Network, or Designers Circle.",
                                actionLabel = "Explore Groups",
                                onAction = onOpenGroups
                            )
                        }
                    } else {
                        items(filteredGroups, key = { it.id }) { group ->
                            val joined = currentUser.uid in group.memberIds
                            FloatingCard(onClick = onOpenGroups) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(46.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(group.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("${group.category} • ${formatCount(group.membersCount)} Members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                opportunityRepository.toggleJoinGroup(group)
                                                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (joined) "Joined" else "Join")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
