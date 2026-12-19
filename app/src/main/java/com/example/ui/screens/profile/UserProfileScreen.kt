package com.example.ui.screens.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.ChatRepository
import com.example.data.repository.PostRepository
import com.example.data.repository.UserRepository
import com.example.model.CareerEntry
import com.example.model.Post
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.PostCard
import com.example.ui.components.SkillTagChip
import com.example.ui.components.SmartImage
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueLight
import com.example.ui.theme.RatingAmber
import com.example.util.ImageCompressor
import com.example.util.InputValidator
import com.example.util.formatCount
import kotlinx.coroutines.launch

private enum class ProfileTab(val label: String) {
    PORTFOLIO("Portfolio"),
    POSTS("Posts"),
    ABOUT("About")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    targetUserId: String,
    currentUser: UserProfile,
    isBottomTabRoot: Boolean,
    userRepository: UserRepository,
    postRepository: PostRepository,
    chatRepository: ChatRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPortfolio: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onEditPost: (Post) -> Unit,
    onCreateBusiness: () -> Unit
) {
    if (!isBottomTabRoot) {
        BackHandler(onBack = onBack)
    }

    val scope = rememberCoroutineScope()
    val isMe = targetUserId == currentUser.uid

    val observedProfile by userRepository.observeUserProfile(targetUserId)
        .collectAsStateWithLifecycle(initialValue = if (isMe) currentUser else null)
    val profile = observedProfile ?: if (isMe) currentUser else UserProfile(uid = targetUserId, fullName = "Professional")

    val portfolio by userRepository.observePortfolio(targetUserId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val userPosts by postRepository.observeUserPosts(targetUserId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val savedPostIds by postRepository.observeSavedPostIds(currentUser.uid)
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val experiences by userRepository.observeCareerEntries(targetUserId, "experiences")
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val education by userRepository.observeCareerEntries(targetUserId, "education")
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val certificates by userRepository.observeCareerEntries(targetUserId, "certificates")
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val reviews by userRepository.observeReviews(targetUserId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var likedPostIds by remember(currentUser.uid) { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(userPosts, currentUser.uid) {
        val liked = mutableSetOf<String>()
        for (post in userPosts) {
            if (postRepository.isPostLikedByMe(post.id)) liked.add(post.id)
        }
        likedPostIds = liked
    }

    var selectedTab by remember { mutableStateOf(ProfileTab.PORTFOLIO) }
    var showEditDialog by remember { mutableStateOf(false) }
    var addCareerTarget by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (!isBottomTabRoot) Modifier.navigationBarsPadding() else Modifier)
    ) {
        // Top Header
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(58.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isBottomTabRoot) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = if (isMe) "My Profile" else profile.fullName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isMe) {
                    IconButton(onClick = onCreateBusiness) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = "Create business page")
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_button")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                } else {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Profile options")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Block User") },
                                onClick = {
                                    menuExpanded = false
                                    scope.launch {
                                        userRepository.toggleBlockUser(targetUserId, true)
                                            .onSuccess { snackbarHostState.showSnackbar("User blocked") }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Report User") },
                                onClick = {
                                    menuExpanded = false
                                    scope.launch {
                                        chatRepository.submitReport("USER", targetUserId, "Reported from profile")
                                            .onSuccess { snackbarHostState.showSnackbar("Report submitted") }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (isBottomTabRoot) 110.dp else 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cover + Avatar + Bio Card
            item {
                FloatingCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (profile.coverData.isNotBlank()) {
                            SmartImage(
                                imageData = profile.coverData,
                                contentDescription = "Profile cover",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(125.dp)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(125.dp)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                                    .background(Brush.linearGradient(listOf(ElectricBlueLight, ElectricBlue)))
                            )
                        }

                        UserAvatar(
                            name = profile.fullName,
                            avatarData = profile.avatarData,
                            size = 86.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 16.dp)
                                .offset(y = 38.dp)
                                .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        )
                    }

                    Spacer(Modifier.height(44.dp))

                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.fullName,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = profile.profession.ifBlank { "Skilled Professional" } +
                                        if (profile.displayLocation.isNotBlank()) " • ${profile.displayLocation}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isMe) {
                                IconButton(
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier.testTag("edit_profile_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                                }
                            }
                        }

                        if (profile.reviewsCount > 0 || profile.experienceYears > 0) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (profile.reviewsCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = RatingAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "${profile.rating} (${profile.reviewsCount} Reviews)",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                if (profile.experienceYears > 0) {
                                    Text(
                                        text = "${profile.experienceYears} yrs experience",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (profile.bio.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (profile.skills.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                profile.skills.forEach { skill -> SkillTagChip(label = skill) }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Keep the profile summary focused on posts and community size.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileStat(formatCount(profile.postsCount), "Posts")
                            ProfileStat(formatCount(profile.followersCount), "Members")
                        }

                        Spacer(Modifier.height(14.dp))

                        if (isMe) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Edit Profile")
                                }
                                Button(
                                    onClick = { onOpenPortfolio(targetUserId) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Portfolio")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        chatRepository.getOrCreateConversation(currentUser, profile, false)
                                            .onSuccess { chatId -> onOpenChat(chatId) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Error") }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Message")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            // Tabs: Portfolio | Posts | About
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { selectedTab = tab }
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

            when (selectedTab) {
                ProfileTab.PORTFOLIO -> {
                    item {
                        Text(
                            "Work Showcase (${portfolio.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    if (portfolio.isEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyStateView(
                                    icon = Icons.Rounded.WorkOutline,
                                    title = "No portfolio items yet",
                                    subtitle = if (isMe) "Add photos or project details to show clients your craftsmanship." else "This user hasn't added portfolio projects yet.",
                                )
                            }
                        }
                    } else {
                        items(portfolio, key = { it.id }) { project ->
                            FloatingCard(
                                onClick = { onOpenPortfolio(targetUserId) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                if (project.mediaData.isNotBlank()) {
                                    SmartImage(
                                        imageData = project.mediaData,
                                        contentDescription = project.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                Text(project.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                if (project.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(project.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                ProfileTab.POSTS -> {
                    if (userPosts.isEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyStateView(
                                    icon = Icons.Rounded.WorkOutline,
                                    title = "No posts yet",
                                    subtitle = "Shared work updates will appear here."
                                )
                            }
                        }
                    } else {
                        items(userPosts, key = { it.id }) { post ->
                            PostCard(
                                post = post,
                                isOwnPost = isMe,
                                isFollowingAuthor = false,
                                isLiked = post.id in likedPostIds,
                                isSaved = post.id in savedPostIds,
                                onAuthorClick = {},
                                onFollowClick = {},
                                onLikeClick = {
                                    val wasLiked = post.id in likedPostIds
                                    likedPostIds = if (wasLiked) likedPostIds - post.id else likedPostIds + post.id
                                    scope.launch {
                                        postRepository.toggleLike(post, currentUser.fullName, currentUser.avatarData)
                                            .onFailure {
                                                likedPostIds = if (wasLiked) likedPostIds + post.id else likedPostIds - post.id
                                                snackbarHostState.showSnackbar(it.localizedMessage ?: "Unable to update like")
                                            }
                                    }
                                },
                                onCommentClick = {},
                                onShareClick = {},
                                onSaveClick = { scope.launch { postRepository.toggleSavePost(post.id) } },
                                onEditClick = { onEditPost(post) },
                                onDeleteClick = { scope.launch { postRepository.deletePost(post.id) } },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                ProfileTab.ABOUT -> {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CareerSectionCard(
                                title = "Experience",
                                entries = experiences,
                                isMe = isMe,
                                onAdd = { addCareerTarget = "experiences" },
                                onDelete = { id -> scope.launch { userRepository.deleteCareerEntry("experiences", id) } }
                            )
                            CareerSectionCard(
                                title = "Education & Training",
                                entries = education,
                                isMe = isMe,
                                onAdd = { addCareerTarget = "education" },
                                onDelete = { id -> scope.launch { userRepository.deleteCareerEntry("education", id) } }
                            )
                            CareerSectionCard(
                                title = "Certificates & Licenses",
                                entries = certificates,
                                isMe = isMe,
                                onAdd = { addCareerTarget = "certificates" },
                                onDelete = { id -> scope.launch { userRepository.deleteCareerEntry("certificates", id) } }
                            )
                            FloatingCard {
                                Text("Client & Peer Reviews (${reviews.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Spacer(Modifier.height(8.dp))
                                if (reviews.isEmpty()) {
                                    Text("No reviews yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    reviews.forEach { rev ->
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            Text("${rev.reviewerName} • ${rev.rating}★", style = MaterialTheme.typography.labelLarge)
                                            Text(rev.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    if (showEditDialog) {
        EditProfileDialog(
            profile = profile,
            userRepository = userRepository,
            onDismiss = { showEditDialog = false },
            onSaved = {
                showEditDialog = false
                scope.launch { snackbarHostState.showSnackbar("Profile updated") }
            }
        )
    }

    if (addCareerTarget != null) {
        AddCareerEntryDialog(
            sectionName = addCareerTarget!!,
            onDismiss = { addCareerTarget = null },
            onSave = { title, org, period, details ->
                val target = addCareerTarget!!
                addCareerTarget = null
                scope.launch {
                    userRepository.addCareerEntry(target, title, org, period, details)
                }
            }
        )
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CareerSectionCard(
    title: String,
    entries: List<CareerEntry>,
    isMe: Boolean,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit
) {
    FloatingCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            if (isMe) {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add $title")
                }
            }
        }
        if (entries.isEmpty()) {
            Text("Nothing added yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            entries.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.labelLarge)
                        if (entry.organization.isNotBlank() || entry.period.isNotBlank()) {
                            Text(
                                listOf(entry.organization, entry.period).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (entry.details.isNotBlank()) {
                            Text(entry.details, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (isMe) {
                        IconButton(onClick = { onDelete(entry.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    userRepository: UserRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf(profile.fullName) }
    var profession by remember { mutableStateOf(profile.profession) }
    var skills by remember { mutableStateOf(profile.skills.joinToString(", ")) }
    var bio by remember { mutableStateOf(profile.bio) }
    var city by remember { mutableStateOf(profile.city) }
    var state by remember { mutableStateOf(profile.state) }
    var country by remember { mutableStateOf(profile.country) }
    var exp by remember { mutableStateOf(profile.experienceYears.toString()) }
    var avatarData by remember { mutableStateOf(profile.avatarData) }
    var coverData by remember { mutableStateOf(profile.coverData) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                ImageCompressor.compressUriToDataUrl(context, it, maxDimension = 512)
                    .onSuccess { avatarData = it }
                    .onFailure { errorMessage = it.localizedMessage ?: "Could not process avatar" }
            }
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                ImageCompressor.compressUriToDataUrl(context, it, maxDimension = 800)
                    .onSuccess { coverData = it }
                    .onFailure { errorMessage = it.localizedMessage ?: "Could not process cover" }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Edit Profile", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
                    Button(onClick = {
                        if (saving) return@Button
                        saving = true
                        errorMessage = null
                        scope.launch {
                            val result = userRepository.updateProfile(
                                fullName = fullName,
                                profession = profession,
                                skills = InputValidator.parseCommaList(skills),
                                experienceYears = exp.toLongOrNull() ?: 0L,
                                bio = bio,
                                country = country,
                                state = state,
                                city = city,
                                preferredLanguage = profile.preferredLanguage,
                                avatarData = avatarData,
                                coverData = coverData
                            )
                            saving = false
                            result.onSuccess { onSaved() }
                                .onFailure { errorMessage = it.localizedMessage ?: "Could not save profile" }
                        }
                    }, enabled = !saving) {
                        if (saving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Saving")
                        } else Text("Save")
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        ) { Text("Change Avatar") }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        ) { Text("Change Cover") }
                    }
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = profession, onValueChange = { profession = it }, label = { Text("Profession") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = exp, onValueChange = { exp = it.filter { ch -> ch.isDigit() } }, label = { Text("Years Experience") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Biography") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun AddCareerEntryDialog(
    sectionName: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var org by remember { mutableStateOf("") }
    var period by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    val label = when (sectionName) {
        "experiences" -> "Role / Job Title"
        "education" -> "Course / Training / School"
        else -> "Certificate / License Name"
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)
                    .navigationBarsPadding().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Add Entry", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("Organization / Issuer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Dates / Year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") }, modifier = Modifier.fillMaxWidth())
                }
                Button(enabled = title.isNotBlank(), onClick = { onSave(title, org, period, details) }, modifier = Modifier.fillMaxWidth()) { Text("Add") }
            }
        }
    }
}
