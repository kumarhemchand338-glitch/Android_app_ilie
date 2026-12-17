package com.example.ui.screens.createpost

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.PostRepository
import com.example.model.Post
import com.example.model.PostVisibility
import com.example.model.UserProfile
import com.example.ui.components.FloatingCard
import com.example.ui.components.SkillTagChip
import com.example.ui.components.SmartImage
import com.example.ui.components.UserAvatar
import com.example.util.ImageCompressor
import com.example.util.InputValidator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatePostScreen(
    currentUser: UserProfile,
    postRepository: PostRepository,
    editingPost: Post? = null,
    onClose: () -> Unit,
    onPublished: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var caption by remember(editingPost?.id) { mutableStateOf(editingPost?.caption ?: "") }
    var skillsText by remember(editingPost?.id) { mutableStateOf(editingPost?.skills?.joinToString(", ") ?: "") }
    var locationText by remember(editingPost?.id) { mutableStateOf(editingPost?.location ?: currentUser.displayLocation) }
    var taggedPeopleText by remember(editingPost?.id) { mutableStateOf(editingPost?.taggedUserNames?.joinToString(", ") ?: "") }
    var visibility by remember(editingPost?.id) { mutableStateOf(PostVisibility.fromRaw(editingPost?.visibility ?: "PUBLIC")) }
    var visibilityMenuExpanded by remember { mutableStateOf(false) }

    val mediaList = remember(editingPost?.id) {
        mutableStateListOf<String>().apply {
            editingPost?.mediaUrls?.let { addAll(it) }
        }
    }
    var isPublishing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.take(4 - mediaList.size).forEach { uri ->
                    ImageCompressor.compressUriToDataUrl(context, uri, maxDimension = 720, maxBytes = 220_000)
                        .onSuccess { mediaList.add(it) }
                        .onFailure { errorMsg = it.localizedMessage ?: "Failed to process media" }
                }
            }
        }
    }

    val quickSkills = remember { listOf("Solar Wiring", "Plumbing", "UI Design", "Farming", "Carpentry", "Coding", "Video Editing") }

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
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("create_post_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
                Text(
                    text = if (editingPost != null) "Edit Post" else "Create Post",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = !isPublishing && (caption.isNotBlank() || mediaList.isNotEmpty()),
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        isPublishing = true
                        errorMsg = null
                        scope.launch {
                            val skills = InputValidator.parseCommaList(skillsText)
                            val tagged = InputValidator.parseCommaList(taggedPeopleText)
                            val res = if (editingPost != null) {
                                postRepository.updatePost(
                                    postId = editingPost.id,
                                    caption = caption,
                                    skills = skills,
                                    location = locationText,
                                    visibility = visibility
                                )
                            } else {
                                postRepository.createPost(
                                    author = currentUser,
                                    caption = caption,
                                    mediaUrls = mediaList.toList(),
                                    skills = skills,
                                    location = locationText,
                                    taggedUserNames = tagged,
                                    visibility = visibility
                                )
                            }
                            isPublishing = false
                            res.onSuccess { onPublished() }
                                .onFailure { errorMsg = it.localizedMessage ?: "Failed to publish post" }
                        }
                    },
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .height(48.dp)
                        .testTag("publish_post_button")
                ) {
                    Text(if (isPublishing) "Saving..." else if (editingPost != null) "Save" else "Post")
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FloatingCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(name = currentUser.fullName, avatarData = currentUser.avatarData, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentUser.fullName, style = MaterialTheme.typography.titleSmall)
                        Box {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { visibilityMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(visibility.label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            DropdownMenu(
                                expanded = visibilityMenuExpanded,
                                onDismissRequest = { visibilityMenuExpanded = false }
                            ) {
                                PostVisibility.entries.forEach { vis ->
                                    DropdownMenuItem(
                                        text = { Text(vis.label) },
                                        onClick = { visibility = vis; visibilityMenuExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = { Text("Share your work, skills, or #hashtags...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_post_caption_input")
                )

                if (editingPost == null) {
                    Spacer(Modifier.height(12.dp))
                    if (mediaList.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(mediaList) { index, dataUrl ->
                                Box(modifier = Modifier.size(110.dp)) {
                                    SmartImage(
                                        imageData = dataUrl,
                                        contentDescription = "Selected photo ${index + 1}",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(26.dp)
                                            .clickable { mediaList.removeAt(index) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable {
                                    multiPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("create_post_pick_photos")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Photos (${mediaList.size}/4)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            FloatingCard {
                OutlinedTextField(
                    value = skillsText,
                    onValueChange = { skillsText = it },
                    leadingIcon = { Icon(Icons.Rounded.Sell, contentDescription = null) },
                    label = { Text("Add Skills (comma-separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickSkills.forEach { skill ->
                        SkillTagChip(
                            label = "+ $skill",
                            onClick = {
                                val current = InputValidator.parseCommaList(skillsText).toMutableList()
                                if (skill !in current) {
                                    current.add(skill)
                                    skillsText = current.joinToString(", ")
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = locationText,
                    onValueChange = { locationText = it },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (editingPost == null) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = taggedPeopleText,
                        onValueChange = { taggedPeopleText = it },
                        leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                        label = { Text("Tag People (names, comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
