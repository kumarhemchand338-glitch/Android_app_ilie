package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppPreferences
import com.example.data.repository.AuthRepository
import com.example.data.repository.UserRepository
import com.example.model.UserPrivateInfo
import com.example.model.UserProfile
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.SkillTagChip
import com.example.ui.components.UserAvatar
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    currentUser: UserProfile,
    privateInfo: UserPrivateInfo?,
    preferences: AppPreferences,
    userRepository: UserRepository,
    authRepository: AuthRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onViewProfile: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAccountDialog by remember { mutableStateOf(false) }
    var showNotifDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(title = "Settings", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FloatingCard(onClick = onViewProfile, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(currentUser.fullName, currentUser.avatarData, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(currentUser.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("View Profile", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                FloatingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.PersonOutline,
                        title = "Account",
                        subtitle = privateInfo?.email?.ifBlank { "Update contact info" } ?: "Update contact info",
                        onClick = { showAccountDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private Account", style = MaterialTheme.typography.bodyLarge)
                            Text("Hide your profile from public discovery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = currentUser.accountPrivate,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    userRepository.setAccountPrivate(checked)
                                        .onSuccess { snackbarHostState.showSnackbar(if (checked) "Account set to private" else "Account is now public") }
                                }
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Security,
                        title = "Security",
                        subtitle = "Google Credential Manager active",
                        onClick = { infoDialogTitle = "Security" }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notification Preferences",
                        subtitle = "Likes, comments, messages & jobs",
                        onClick = { showNotifDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Language,
                        title = "Language",
                        subtitle = currentUser.preferredLanguage,
                        onClick = { showLanguageDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Block,
                        title = "Blocked Users",
                        subtitle = "${privateInfo?.blockedUserIds?.size ?: 0} blocked",
                        onClick = { showBlockedDialog = true }
                    )
                }
            }

            item {
                FloatingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        title = "Help & Support",
                        subtitle = "Contact & community guidelines",
                        onClick = { infoDialogTitle = "Help & Support" }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Description,
                        title = "Terms & Privacy Policy",
                        subtitle = "User agreement and data isolation",
                        onClick = { infoDialogTitle = "Terms & Privacy Policy" }
                    )
                }
            }

            item {
                FloatingCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "Log Out",
                        subtitle = "Sign out of this device",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "settings_logout_button",
                        onClick = {
                            scope.launch { authRepository.signOut(context) }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "Delete Account",
                        subtitle = "Permanently remove profile and account",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "settings_delete_account_button",
                        onClick = { showDeleteConfirm = true }
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        var email by remember { mutableStateOf(privateInfo?.email ?: "") }
        var phone by remember { mutableStateOf(privateInfo?.phoneNumber ?: "") }
        FullScreenAlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("Account Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAccountDialog = false
                    scope.launch {
                        userRepository.updatePrivateContactAndPrefs(email = email, phoneNumber = phone)
                            .onSuccess { snackbarHostState.showSnackbar("Account details updated") }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAccountDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNotifDialog) {
        var likes by remember { mutableStateOf(privateInfo?.notifyLikes ?: true) }
        var comments by remember { mutableStateOf(privateInfo?.notifyComments ?: true) }
        var messages by remember { mutableStateOf(privateInfo?.notifyMessages ?: true) }
        var jobs by remember { mutableStateOf(privateInfo?.notifyJobs ?: true) }
        var follows by remember { mutableStateOf(privateInfo?.notifyFollows ?: true) }
        FullScreenAlertDialog(
            onDismissRequest = { showNotifDialog = false },
            title = { Text("Notification Preferences") },
            text = {
                Column {
                    NotifToggle("Likes", likes) { likes = it }
                    NotifToggle("Comments & Replies", comments) { comments = it }
                    NotifToggle("Messages", messages) { messages = it }
                    NotifToggle("Job Updates", jobs) { jobs = it }
                    NotifToggle("New Followers", follows) { follows = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showNotifDialog = false
                    scope.launch {
                        userRepository.updatePrivateContactAndPrefs(
                            notifyLikes = likes,
                            notifyComments = comments,
                            notifyMessages = messages,
                            notifyJobs = jobs,
                            notifyFollows = follows
                        ).onSuccess { snackbarHostState.showSnackbar("Notification settings saved") }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNotifDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLanguageDialog) {
        val languages = listOf("English", "Hindi", "Spanish", "French", "Arabic")
        FullScreenAlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { lang ->
                        SkillTagChip(
                            label = lang,
                            selected = currentUser.preferredLanguage == lang,
                            onClick = {
                                showLanguageDialog = false
                                scope.launch {
                                    preferences.setLanguage(lang)
                                    userRepository.updateProfile(
                                        fullName = currentUser.fullName,
                                        profession = currentUser.profession,
                                        skills = currentUser.skills,
                                        experienceYears = currentUser.experienceYears,
                                        bio = currentUser.bio,
                                        country = currentUser.country,
                                        state = currentUser.state,
                                        city = currentUser.city,
                                        preferredLanguage = lang
                                    )
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showBlockedDialog) {
        val blocked = privateInfo?.blockedUserIds ?: emptyList()
        FullScreenAlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text("Blocked Users") },
            text = {
                if (blocked.isEmpty()) {
                    Text("You haven't blocked anyone.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blocked.forEach { blockedId ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(blockedId.take(16), style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = {
                                    scope.launch { userRepository.toggleBlockUser(blockedId, false) }
                                }) { Text("Unblock") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBlockedDialog = false }) { Text("Close") } }
        )
    }

    if (infoDialogTitle != null) {
        FullScreenAlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(infoDialogTitle!!) },
            text = {
                Text(
                    when (infoDialogTitle) {
                        "Security" -> "Your session is protected via Google Sign-In and Android Credential Manager. Password management is handled securely through your Google Account."
                        "Help & Support" -> "Need assistance with your i Lie account or want to report abuse? Use the Report action on any post, profile, or chat thread, or email ilieofficial16@gmail.com."
                        else -> "i Lie stores public professional profiles separately from private PII (email, phone, blocked users) and enforces strict Firestore security rules."
                    }
                )
            },
            confirmButton = { TextButton(onClick = { infoDialogTitle = null }) { Text("OK") } }
        )
    }

    if (showDeleteConfirm) {
        FullScreenAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = { Text("This permanently deletes your profile, private settings, and authentication session. This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            userRepository.deleteUserDocument()
                            authRepository.deleteAuthAccount(context)
                                .onFailure { snackbarHostState.showSnackbar("Please re-authenticate and try again.") }
                        }
                    }
                ) { Text("Delete Forever") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NotifToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


@Composable
private fun FullScreenAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit = {}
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
