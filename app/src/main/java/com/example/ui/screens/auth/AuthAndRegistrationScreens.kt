package com.example.ui.screens.auth

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.AuthOutcome
import com.example.data.repository.AuthRepository
import com.example.data.repository.UserRepository
import com.example.model.UserProfile
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILiePrimaryButton
import com.example.ui.components.OfficialILieLogo
import com.example.ui.components.SkillTagChip
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SoftBlueTint
import com.example.util.ImageCompressor
import com.example.util.InputValidator
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }
    var legalDialogTitle by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(SoftBlueTint, MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            OfficialILieLogo(size = 88.dp, cornerRadius = 22.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "i Lie",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Your Skills. Your Identity.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(28.dp))

            FloatingCard {
                Text(
                    text = "Welcome Back!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Sign in to showcase your craft, connect with professionals, and discover real opportunities.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("email_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("password_input")
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val cleanEmail = email.trim()
                        when {
                            cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() ->
                                errorMessage = "Please enter a valid email address."
                            password.length < 6 ->
                                errorMessage = "Password must be at least 6 characters."
                            else -> {
                                isLoading = true
                                errorMessage = null
                                scope.launch {
                                    val outcome = if (isSignUp) {
                                        authRepository.createAccountWithEmail(cleanEmail, password)
                                    } else {
                                        authRepository.signInWithEmail(cleanEmail, password)
                                    }
                                    isLoading = false
                                    when (outcome) {
                                        is AuthOutcome.Success -> onAuthenticated()
                                        is AuthOutcome.Cancelled -> Unit
                                        is AuthOutcome.Error -> errorMessage = outcome.message
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("email_auth_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = if (isSignUp) "Create account" else "Sign in with Email",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        isSignUp = !isSignUp
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth().testTag("toggle_auth_mode")
                ) {
                    Text(
                        if (isSignUp) "Already have an account? Sign in"
                        else "New to i Lie? Create an account"
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "OR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))

                // Visible Interactive Credential Manager Google Sign-In Button
                Button(
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        scope.launch {
                            when (val outcome = authRepository.signInWithGoogleInteractive(context)) {
                                is AuthOutcome.Success -> {
                                    isLoading = false
                                    onAuthenticated()
                                }
                                is AuthOutcome.Cancelled -> {
                                    isLoading = false
                                }
                                is AuthOutcome.Error -> {
                                    isLoading = false
                                    errorMessage = outcome.message
                                }
                            }
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Protected by Google Credential Manager & Firebase Authentication. Phone & Email sign-in can also be enabled in your Firebase Console.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { legalDialogTitle = "Terms of Service" }) {
                    Text("Terms of Service", style = MaterialTheme.typography.labelMedium)
                }
                Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { legalDialogTitle = "Privacy Policy" }) {
                    Text("Privacy Policy", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (legalDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { legalDialogTitle = null },
            title = { Text(legalDialogTitle!!) },
            text = {
                Text(
                    if (legalDialogTitle == "Terms of Service") {
                        "By using i Lie, you agree to represent your skills honestly, treat community members respectfully, and avoid spam or unauthorized content."
                    } else {
                        "i Lie stores your public professional profile separately from private contact details (email and phone). You control account privacy, blocked users, and account deletion anytime in Settings."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { legalDialogTitle = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserRegistrationScreen(
    initialProfile: UserProfile,
    userEmail: String,
    userRepository: UserRepository,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(initialProfile.uid) { mutableStateOf(initialProfile.fullName) }
    var avatarData by remember(initialProfile.uid) { mutableStateOf(initialProfile.avatarData) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(userEmail) }
    var country by remember { mutableStateOf(initialProfile.country) }
    var state by remember { mutableStateOf(initialProfile.state) }
    var city by remember { mutableStateOf(initialProfile.city) }
    var profession by remember { mutableStateOf(if (initialProfile.profession == "Skilled Professional") "" else initialProfile.profession) }
    var skillsText by remember { mutableStateOf(initialProfile.skills.joinToString(", ")) }
    var experienceYears by remember { mutableStateOf(if (initialProfile.experienceYears > 0) initialProfile.experienceYears.toString() else "") }
    var bio by remember { mutableStateOf(initialProfile.bio) }
    var preferredLanguage by remember { mutableStateOf(initialProfile.preferredLanguage.ifBlank { "English" }) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val suggestedProfessions = remember {
        listOf("Electrician", "Plumber", "Farmer", "Graphic Designer", "Video Editor", "Programmer", "Mechanic", "Freelancer", "Technician")
    }
    val languages = remember { listOf("English", "Hindi", "Spanish", "French", "Arabic") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = ImageCompressor.compressUriToDataUrl(context, uri, maxDimension = 512)
                res.onSuccess { avatarData = it }
                    .onFailure { errorMsg = it.localizedMessage ?: "Could not load photo" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Complete Your Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "No college degree required—showcase what you do best.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                enabled = !isSaving,
                onClick = {
                    isSaving = true
                    scope.launch {
                        userRepository.updateProfile(
                            fullName = fullName.ifBlank { initialProfile.fullName },
                            profession = profession.ifBlank { "Skilled Professional" },
                            skills = InputValidator.parseCommaList(skillsText),
                            experienceYears = experienceYears.toLongOrNull() ?: 0L,
                            bio = bio,
                            country = country,
                            state = state,
                            city = city,
                            preferredLanguage = preferredLanguage,
                            avatarData = avatarData,
                            markCompleted = true
                        )
                        isSaving = false
                        onCompleted()
                    }
                },
                modifier = Modifier.testTag("registration_skip_button")
            ) {
                Text("Skip")
            }
        }

        Spacer(Modifier.height(16.dp))

        FloatingCard {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("registration_pick_photo")
                ) {
                    UserAvatar(name = fullName.ifBlank { "i Lie" }, avatarData = avatarData, size = 92.dp)
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AddAPhoto,
                                contentDescription = "Pick profile photo",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = profession,
                onValueChange = { profession = it },
                label = { Text("Primary Profession (e.g. Electrician, Designer)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestedProfessions.forEach { prof ->
                    SkillTagChip(
                        label = prof,
                        selected = profession.equals(prof, ignoreCase = true),
                        onClick = { profession = prof }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = skillsText,
                onValueChange = { skillsText = it },
                label = { Text("Skills (comma-separated, e.g. Solar Wiring, Fitting)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = experienceYears,
                    onValueChange = { experienceYears = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Years Exp.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email (Private)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("State") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Short Biography") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                languages.forEach { lang ->
                    SkillTagChip(
                        label = lang,
                        selected = preferredLanguage == lang,
                        onClick = { preferredLanguage = lang }
                    )
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(18.dp))
            ILiePrimaryButton(
                text = if (isSaving) "Saving..." else "Save & Enter i Lie",
                icon = Icons.Rounded.CheckCircle,
                enabled = !isSaving,
                onClick = {
                    isSaving = true
                    errorMsg = null
                    scope.launch {
                        val res = userRepository.updateProfile(
                            fullName = fullName,
                            profession = profession,
                            skills = InputValidator.parseCommaList(skillsText),
                            experienceYears = experienceYears.toLongOrNull() ?: 0L,
                            bio = bio,
                            country = country,
                            state = state,
                            city = city,
                            preferredLanguage = preferredLanguage,
                            avatarData = avatarData,
                            markCompleted = true
                        )
                        userRepository.updatePrivateContactAndPrefs(
                            email = email,
                            phoneNumber = phone
                        )
                        isSaving = false
                        res.onSuccess { onCompleted() }
                            .onFailure { errorMsg = it.localizedMessage ?: "Failed to save profile" }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("registration_save_button")
            )
        }
    }
}
