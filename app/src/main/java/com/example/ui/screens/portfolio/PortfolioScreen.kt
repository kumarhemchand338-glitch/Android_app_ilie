package com.example.ui.screens.portfolio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.UserRepository
import com.example.model.PortfolioProject
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILiePrimaryButton
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.SkillTagChip
import com.example.ui.components.SmartImage
import com.example.util.ImageCompressor
import com.example.util.InputValidator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortfolioScreen(
    targetUserId: String,
    currentUserId: String,
    userRepository: UserRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val isOwner = targetUserId == currentUserId
    val projects by userRepository.observePortfolio(targetUserId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var filter by remember { mutableStateOf("All") }
    var editingProject by remember { mutableStateOf<PortfolioProject?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = projects.filter {
        when (filter) {
            "Work Photos" -> it.mediaKind == "PHOTO"
            "Videos" -> it.mediaKind == "VIDEO"
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(
            title = "Portfolio",
            onBack = onBack,
            actions = {
                if (isOwner) {
                    IconButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("portfolio_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add portfolio work")
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Work Photos", "Videos").forEach { label ->
                SkillTagChip(
                    label = label,
                    selected = filter == label,
                    onClick = { filter = label }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.WorkOutline,
                        title = "No portfolio projects",
                        subtitle = if (isOwner) "Upload photos of completed jobs, designs, repairs, or builds to impress clients." else "No projects found in this category.",
                        actionLabel = if (isOwner) "+ Add Work" else null,
                        onAction = if (isOwner) { { showCreateDialog = true } } else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { project ->
                    FloatingCard {
                        if (project.mediaData.isNotBlank()) {
                            SmartImage(
                                imageData = project.mediaData,
                                contentDescription = project.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(project.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                if (project.projectDate.isNotBlank() || project.clientName.isNotBlank()) {
                                    Text(
                                        listOf(project.projectDate, project.clientName.takeIf { it.isNotBlank() }?.let { "Client: $it" })
                                            .filterNotNull()
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isOwner) {
                                IconButton(onClick = { editingProject = project }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit project")
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        userRepository.deletePortfolioProject(project.id)
                                            .onSuccess { snackbarHostState.showSnackbar("Project deleted") }
                                    }
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete project", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (project.description.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(project.description, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (project.skillsUsed.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                project.skillsUsed.forEach { SkillTagChip(label = it) }
                            }
                        }
                    }
                }
            }
        }

        if (isOwner) {
            Box(modifier = Modifier.padding(16.dp)) {
                ILiePrimaryButton(
                    text = "+ Add Work",
                    icon = Icons.Rounded.Add,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("portfolio_bottom_add_work")
                )
            }
        }
    }

    val dialogProject = editingProject ?: if (showCreateDialog) PortfolioProject() else null
    if (dialogProject != null) {
        PortfolioProjectDialog(
            initial = dialogProject,
            onDismiss = {
                showCreateDialog = false
                editingProject = null
            },
            onSave = { updated ->
                showCreateDialog = false
                editingProject = null
                scope.launch {
                    userRepository.savePortfolioProject(updated)
                        .onSuccess { snackbarHostState.showSnackbar("Portfolio saved") }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Failed to save") }
                }
            }
        )
    }
}

@Composable
private fun PortfolioProjectDialog(
    initial: PortfolioProject,
    onDismiss: () -> Unit,
    onSave: (PortfolioProject) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var skills by remember { mutableStateOf(initial.skillsUsed.joinToString(", ")) }
    var projectDate by remember { mutableStateOf(initial.projectDate) }
    var clientName by remember { mutableStateOf(initial.clientName) }
    var mediaData by remember { mutableStateOf(initial.mediaData) }
    var mediaKind by remember { mutableStateOf(initial.mediaKind) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                ImageCompressor.compressUriToDataUrl(context, it, maxDimension = 720, maxBytes = 350_000)
                    .onSuccess { mediaData = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Portfolio Work" else "Edit Portfolio Work") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkillTagChip(label = "Photo", selected = mediaKind == "PHOTO", onClick = { mediaKind = "PHOTO" })
                    SkillTagChip(label = "Video Clip", selected = mediaKind == "VIDEO", onClick = { mediaKind = "VIDEO" })
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (mediaData.isBlank()) "Select Work Image" else "Change Work Image")
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project Title") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2)
                OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Skills Used (comma-separated)") })
                OutlinedTextField(value = projectDate, onValueChange = { projectDate = it }, label = { Text("Project Date (e.g. Dec 2026)") }, singleLine = true)
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name (Optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        initial.copy(
                            title = title,
                            description = description,
                            mediaData = mediaData,
                            mediaKind = mediaKind,
                            skillsUsed = InputValidator.parseCommaList(skills),
                            projectDate = projectDate,
                            clientName = clientName
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
