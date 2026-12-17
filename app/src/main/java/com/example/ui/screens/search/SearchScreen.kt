package com.example.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.local.AppPreferences
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.PostRepository
import com.example.data.repository.UserRepository
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieSearchBar
import com.example.ui.components.SkillTagChip
import com.example.ui.components.UserAvatar
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    preferences: AppPreferences,
    userRepository: UserRepository,
    postRepository: PostRepository,
    opportunityRepository: OpportunityRepository,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenJobDetails: (String) -> Unit,
    onOpenBusiness: (String) -> Unit,
    onOpenGroups: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }

    val recentSearches by preferences.recentSearches.collectAsStateWithLifecycle(initialValue = emptyList())
    val people by userRepository.observePublicProfessionals(60L).collectAsStateWithLifecycle(initialValue = emptyList())
    val posts by postRepository.observePublicPosts(50L).collectAsStateWithLifecycle(initialValue = emptyList())
    val jobs by opportunityRepository.observeOpenJobs().collectAsStateWithLifecycle(initialValue = emptyList())
    val businesses by opportunityRepository.observeBusinesses().collectAsStateWithLifecycle(initialValue = emptyList())
    val groups by opportunityRepository.observeDiscoverGroups().collectAsStateWithLifecycle(initialValue = emptyList())

    val popularSkills = remember {
        listOf("Electrician", "Plumber", "UI Designer", "Farming", "Video Editing", "Web Development", "Solar Technician", "Mechanic")
    }

    val cleanQuery = query.trim().lowercase()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ILieSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search people, skills, jobs, groups...",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("search_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cleanQuery.isEmpty()) {
                if (recentSearches.isNotEmpty()) {
                    item {
                        FloatingCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent Searches", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { scope.launch { preferences.clearRecentSearches() } }) {
                                    Text("Clear")
                                }
                            }
                            recentSearches.forEach { term ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { query = term }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(12.dp))
                                    Text(term, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.NorthWest, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item {
                    FloatingCard {
                        Text("Popular & Trending Skills", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            popularSkills.forEach { skill ->
                                SkillTagChip(
                                    label = skill,
                                    onClick = {
                                        query = skill
                                        scope.launch { preferences.addRecentSearch(skill) }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                val matchedPeople = people.filter {
                    it.fullName.lowercase().contains(cleanQuery) ||
                        it.profession.lowercase().contains(cleanQuery) ||
                        it.skills.any { s -> s.lowercase().contains(cleanQuery) }
                }
                val matchedJobs = jobs.filter {
                    it.title.lowercase().contains(cleanQuery) ||
                        it.companyName.lowercase().contains(cleanQuery) ||
                        it.requiredSkills.any { s -> s.lowercase().contains(cleanQuery) }
                }
                val matchedBiz = businesses.filter {
                    it.name.lowercase().contains(cleanQuery) || it.industry.lowercase().contains(cleanQuery)
                }
                val matchedGroups = groups.filter {
                    it.name.lowercase().contains(cleanQuery) || it.category.lowercase().contains(cleanQuery)
                }
                val matchedPosts = posts.filter {
                    it.caption.lowercase().contains(cleanQuery) ||
                        it.skills.any { s -> s.lowercase().contains(cleanQuery) } ||
                        it.hashtags.any { h -> h.lowercase().contains(cleanQuery) }
                }

                if (matchedPeople.isEmpty() && matchedJobs.isEmpty() && matchedBiz.isEmpty() && matchedGroups.isEmpty() && matchedPosts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.Search,
                            title = "No results for \"$query\"",
                            subtitle = "Try searching another skill, profession, company, or job title."
                        )
                    }
                } else {
                    if (matchedPeople.isNotEmpty()) {
                        item { Text("People (${matchedPeople.size})", style = MaterialTheme.typography.titleSmall) }
                        items(matchedPeople.take(6), key = { "sp_${it.uid}" }) { pro ->
                            FloatingCard(
                                onClick = {
                                    scope.launch { preferences.addRecentSearch(query) }
                                    onOpenUserProfile(pro.uid)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(pro.fullName, pro.avatarData, size = 42.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(pro.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(pro.profession, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (matchedJobs.isNotEmpty()) {
                        item { Text("Jobs (${matchedJobs.size})", style = MaterialTheme.typography.titleSmall) }
                        items(matchedJobs.take(6), key = { "sj_${it.id}" }) { job ->
                            FloatingCard(
                                onClick = {
                                    scope.launch { preferences.addRecentSearch(query) }
                                    onOpenJobDetails(job.id)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(job.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text("${job.companyName} • ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (matchedBiz.isNotEmpty()) {
                        item { Text("Companies (${matchedBiz.size})", style = MaterialTheme.typography.titleSmall) }
                        items(matchedBiz.take(5), key = { "sb_${it.id}" }) { biz ->
                            FloatingCard(
                                onClick = {
                                    scope.launch { preferences.addRecentSearch(query) }
                                    onOpenBusiness(biz.id)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(biz.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text("${biz.industry} • ${biz.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (matchedGroups.isNotEmpty()) {
                        item { Text("Groups (${matchedGroups.size})", style = MaterialTheme.typography.titleSmall) }
                        items(matchedGroups.take(5), key = { "sg_${it.id}" }) { grp ->
                            FloatingCard(
                                onClick = {
                                    scope.launch { preferences.addRecentSearch(query) }
                                    onOpenGroups()
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(grp.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text("${grp.category} • ${grp.membersCount} members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (matchedPosts.isNotEmpty()) {
                        item { Text("Posts (${matchedPosts.size})", style = MaterialTheme.typography.titleSmall) }
                        items(matchedPosts.take(6), key = { "spost_${it.id}" }) { post ->
                            FloatingCard(
                                onClick = {
                                    scope.launch { preferences.addRecentSearch(query) }
                                    onOpenUserProfile(post.authorId)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(post.authorName, style = MaterialTheme.typography.labelLarge)
                                Text(post.caption, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }
}
