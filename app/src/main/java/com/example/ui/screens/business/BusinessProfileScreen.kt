package com.example.ui.screens.business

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.ChatRepository
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.PostRepository
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.JobCard
import com.example.ui.components.PostCard
import com.example.ui.components.SmartImage
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueLight
import com.example.util.ImageCompressor
import com.example.util.InputValidator
import com.example.util.formatCount
import kotlinx.coroutines.launch

@Composable
fun BusinessProfileScreen(
    businessId: String?,
    currentUser: UserProfile,
    opportunityRepository: OpportunityRepository,
    postRepository: PostRepository,
    chatRepository: ChatRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenJobDetails: (String) -> Unit,
    onOpenChat: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val businesses by opportunityRepository.observeBusinesses().collectAsStateWithLifecycle(initialValue = emptyList())
    val jobs by opportunityRepository.observeOpenJobs().collectAsStateWithLifecycle(initialValue = emptyList())

    val activeBiz = remember(businesses, businessId) {
        if (businessId != null) businesses.firstOrNull { it.id == businessId } else businesses.firstOrNull()
    }

    var showCreateDialog by remember(businessId) { mutableStateOf(businessId == null && activeBiz == null) }
    var selectedTab by remember { mutableStateOf("Services") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(
            title = "Business",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create business page")
                }
            }
        )

        if (activeBiz == null) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateView(
                    icon = Icons.Rounded.Business,
                    title = "Create a Business Page",
                    subtitle = "Represent your shop, workshop, farm, agency, or company with services, products, and job openings.",
                    actionLabel = "Create Business Page",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            val ownerPosts by postRepository.observeUserPosts(activeBiz.ownerId)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val ownerJobs = jobs.filter { it.createdBy == activeBiz.ownerId }
            var likedPostIds by remember(activeBiz.ownerId, currentUser.uid) { mutableStateOf(emptySet<String>()) }
            LaunchedEffect(ownerPosts, currentUser.uid) {
                val liked = mutableSetOf<String>()
                for (post in ownerPosts) {
                    if (postRepository.isPostLikedByMe(post.id)) liked.add(post.id)
                }
                likedPostIds = liked
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FloatingCard(contentPadding = PaddingValues(0.dp)) {
                        if (activeBiz.coverData.isNotBlank()) {
                            SmartImage(
                                imageData = activeBiz.coverData,
                                contentDescription = "${activeBiz.name} cover",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                                    .background(Brush.linearGradient(listOf(ElectricBlueLight, ElectricBlue)))
                            )
                        }

                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    if (activeBiz.logoData.isNotBlank()) {
                                        SmartImage(activeBiz.logoData, activeBiz.name, modifier = Modifier.size(56.dp))
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(activeBiz.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                    Text("${activeBiz.industry} • ${activeBiz.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${formatCount(ownerPosts.size.toLong())} Posts • ${formatCount(activeBiz.followersCount)} Members", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }

                            if (activeBiz.description.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(activeBiz.description, style = MaterialTheme.typography.bodyMedium)
                            }

                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                enabled = activeBiz.ownerId != currentUser.uid,
                                onClick = {
                                    scope.launch {
                                        val ownerStub = UserProfile(uid = activeBiz.ownerId, fullName = activeBiz.name, profession = activeBiz.industry, avatarData = activeBiz.logoData)
                                        chatRepository.getOrCreateConversation(currentUser, ownerStub, false)
                                            .onSuccess { onOpenChat(it) }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Contact Business")
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Services", "Posts", "Jobs", "About").forEach { tab ->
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
                                        text = tab,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                when (selectedTab) {
                    "Services" -> {
                        val itemsList = activeBiz.services + activeBiz.products
                        if (itemsList.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.Build,
                                    title = "No services listed",
                                    subtitle = "Services and products offered by ${activeBiz.name} will appear here."
                                )
                            }
                        } else {
                            items(itemsList) { svc ->
                                FloatingCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Text(svc, style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                    "Posts" -> {
                        if (ownerPosts.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.Business,
                                    title = "No business posts yet",
                                    subtitle = "Updates shared by ${activeBiz.name} appear here."
                                )
                            }
                        } else {
                            items(ownerPosts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    isOwnPost = post.authorId == currentUser.uid,
                                    isFollowingAuthor = false,
                                    isLiked = post.id in likedPostIds,
                                    isSaved = false,
                                    onAuthorClick = {},
                                    onFollowClick = {},
                                    onLikeClick = {
                                        val wasLiked = post.id in likedPostIds
                                        likedPostIds = if (wasLiked) likedPostIds - post.id else likedPostIds + post.id
                                        scope.launch {
                                            postRepository.toggleLike(post, currentUser.fullName, currentUser.avatarData)
                                                .onFailure { likedPostIds = if (wasLiked) likedPostIds + post.id else likedPostIds - post.id }
                                        }
                                    },
                                    onCommentClick = {},
                                    onShareClick = {},
                                    onSaveClick = { scope.launch { postRepository.toggleSavePost(post.id) } }
                                )
                            }
                        }
                    }
                    "Jobs" -> {
                        if (ownerJobs.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.Business,
                                    title = "No open positions",
                                    subtitle = "Jobs posted by ${activeBiz.name} appear here."
                                )
                            }
                        } else {
                            items(ownerJobs, key = { it.id }) { job ->
                                JobCard(
                                    job = job,
                                    isSaved = false,
                                    onCardClick = { onOpenJobDetails(job.id) },
                                    onApplyClick = { onOpenJobDetails(job.id) },
                                    onSaveClick = {}
                                )
                            }
                        }
                    }
                    "About" -> {
                        item {
                            FloatingCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text(activeBiz.location, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (activeBiz.website.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Text(activeBiz.website, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (activeBiz.contactInfo.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Text(activeBiz.contactInfo, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateBusinessDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, industry, desc, loc, web, contact, services, products, logo ->
                showCreateDialog = false
                scope.launch {
                    opportunityRepository.createBusiness(name, industry, desc, loc, web, contact, services, products, logo)
                        .onSuccess { snackbarHostState.showSnackbar("Business page created!") }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Failed to create page") }
                }
            }
        )
    }
}

@Composable
private fun CreateBusinessDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, List<String>, List<String>, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var loc by remember { mutableStateOf("") }
    var web by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var services by remember { mutableStateOf("") }
    var products by remember { mutableStateOf("") }
    var logo by remember { mutableStateOf("") }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                ImageCompressor.compressUriToDataUrl(context, it, maxDimension = 384).onSuccess { logo = it }
            }
        }
    }

    FullScreenAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Business Page") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (logo.isBlank()) "Upload Business Logo" else "Logo Selected")
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, singleLine = true)
                OutlinedTextField(value = industry, onValueChange = { industry = it }, label = { Text("Industry (e.g. Electrical Services)") }, singleLine = true)
                OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Location") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, minLines = 2)
                OutlinedTextField(value = services, onValueChange = { services = it }, label = { Text("Services (comma-separated)") })
                OutlinedTextField(value = products, onValueChange = { products = it }, label = { Text("Products (comma-separated)") })
                OutlinedTextField(value = web, onValueChange = { web = it }, label = { Text("Website (optional)") }, singleLine = true)
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Email / Phone") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && industry.isNotBlank() && loc.isNotBlank(),
                onClick = {
                    onSave(
                        name, industry, desc, loc, web, contact,
                        InputValidator.parseCommaList(services),
                        InputValidator.parseCommaList(products),
                        logo
                    )
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


@Composable
private fun FullScreenAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { title() }
                    dismissButton()
                }
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) { text() }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) { confirmButton() }
            }
        }
    }
}
