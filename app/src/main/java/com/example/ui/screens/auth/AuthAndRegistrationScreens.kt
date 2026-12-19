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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    preferences: AppPreferences,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember(initialProfile.uid) { mutableStateOf(0) }
    var fullName by remember(initialProfile.uid) { mutableStateOf(initialProfile.fullName) }
    var profession by remember(initialProfile.uid) { mutableStateOf(if (initialProfile.profession == "Skilled Professional") "" else initialProfile.profession) }
    var skillsText by remember(initialProfile.uid) { mutableStateOf(initialProfile.skills.joinToString(", ")) }
    var years by remember(initialProfile.uid) { mutableStateOf(if (initialProfile.experienceYears > 0) initialProfile.experienceYears.toString() else "") }
    var phone by remember(initialProfile.uid) { mutableStateOf("") }
    var email by remember(initialProfile.uid) { mutableStateOf(userEmail) }
    var city by remember(initialProfile.uid) { mutableStateOf(initialProfile.city) }
    var state by remember(initialProfile.uid) { mutableStateOf(initialProfile.state) }
    var country by remember(initialProfile.uid) { mutableStateOf(initialProfile.country) }
    var bio by remember(initialProfile.uid) { mutableStateOf(initialProfile.bio) }
    var language by remember(initialProfile.uid) { mutableStateOf(initialProfile.preferredLanguage.ifBlank { "English" }) }
    var avatar by remember(initialProfile.uid) { mutableStateOf(initialProfile.avatarData) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val professions = remember { listOf("Graphic Designer", "Video Editor", "Programmer", "Mechanic", "Freelancer", "Technician") }
    val languages = remember { listOf("English", "Hindi", "Spanish", "French", "Arabic") }
    val titles = remember { listOf("Your identity", "Your skills", "Contact details", "Your location", "About you", "Language & photo") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val result = ImageCompressor.compressUriToDataUrl(context, uri, maxDimension = 512)
            result.onSuccess { avatar = it }.onFailure { error = it.localizedMessage ?: "Could not load photo" }
        }
    }

    var draftLoaded by remember(initialProfile.uid) { mutableStateOf(false) }

    LaunchedEffect(initialProfile.uid) {
        val draft = preferences.getRegistrationDraft(initialProfile.uid)
        if (draft.isNotEmpty()) {
            step = (draft["step"]?.toIntOrNull() ?: 0).coerceIn(0, 5)
            fullName = draft["fullName"] ?: fullName
            profession = draft["profession"] ?: profession
            skillsText = draft["skillsText"] ?: skillsText
            years = draft["years"] ?: years
            phone = draft["phone"] ?: phone
            email = draft["email"] ?: email
            city = draft["city"] ?: city
            state = draft["state"] ?: state
            country = draft["country"] ?: country
            bio = draft["bio"] ?: bio
            language = draft["language"] ?: language
            avatar = draft["avatar"] ?: avatar
        }
        draftLoaded = true
    }

    LaunchedEffect(draftLoaded, step, fullName, profession, skillsText, years, phone, email, city, state, country, bio, language, avatar) {
        if (draftLoaded) {
            delay(350)
            preferences.saveRegistrationDraft(initialProfile.uid, mapOf(
                "step" to step.toString(), "fullName" to fullName, "profession" to profession,
                "skillsText" to skillsText, "years" to years, "phone" to phone, "email" to email,
                "city" to city, "state" to state, "country" to country, "bio" to bio,
                "language" to language, "avatar" to avatar
            ))
        }
    }

    fun finishLocally() {
        scope.launch {
            preferences.markProfileSetupDone(initialProfile.uid)
            preferences.clearRegistrationDraft(initialProfile.uid)
            onCompleted()
        }
    }

    fun save(allowLater: Boolean = false) {
        val exp = years.toLongOrNull() ?: 0L
        if (!allowLater && exp !in 0L..80L) {
            error = "Experience must be between 0 and 80 years."
            step = 1
            return
        }
        saving = true
        error = null
        scope.launch {
            try {
                // One public profile write only. Email/phone are private optional
                // fields and must never hold up entry to the app.
                val result = withTimeoutOrNull(if (allowLater) 4_000L else 30_000L) {
                    userRepository.updateProfile(
                        fullName = fullName,
                        profession = profession,
                        skills = InputValidator.parseCommaList(skillsText),
                        experienceYears = exp,
                        bio = bio,
                        country = country,
                        state = state,
                        city = city,
                        preferredLanguage = language,
                        avatarData = avatar,
                        markCompleted = true
                    )
                }

                // Private contact details are optional and saved independently.
                if (email.isNotBlank() || phone.isNotBlank()) {
                    withTimeoutOrNull(3_000L) {
                        userRepository.updatePrivateContactAndPrefs(email = email, phoneNumber = phone)
                    }
                }

                if (!allowLater && result == null) {
                    error = "Saving your profile timed out. Please retry when the connection is available."
                } else if (!allowLater && result?.isFailure == true) {
                    error = result.exceptionOrNull()?.localizedMessage
                        ?: "Profile could not be saved. Please retry."
                } else {
                    finishLocally()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (allowLater) finishLocally()
                else error = e.localizedMessage ?: "Could not save your profile. Choose Maybe Later to continue."
            } finally {
                saving = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        Text("Complete Your Profile", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text("Step " + (step + 1) + " of 6  •  " + titles[step], color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(18.dp))
        FloatingCard {
            when (step) {
                0 -> {
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(value = profession, onValueChange = { profession = it }, label = { Text("Profession") }, singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        professions.forEach { item -> SkillTagChip(label = item, selected = profession.equals(item, true), onClick = { profession = item }) }
                    }
                }
                1 -> {
                    OutlinedTextField(value = skillsText, onValueChange = { skillsText = it }, label = { Text("Skills (comma-separated)") }, minLines = 2, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(value = years, onValueChange = { years = it.filter { ch -> ch.isDigit() }.take(2) }, label = { Text("Years of Experience") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                }
                2 -> {
                    OutlinedTextField(value = phone, onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(20) }, label = { Text("Phone (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Private)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                }
                3 -> {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                }
                4 -> {
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, enabled = !saving, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(value = bio, onValueChange = { bio = it.take(600) }, label = { Text("Short Biography") }, minLines = 3, maxLines = 5, enabled = !saving, modifier = Modifier.fillMaxWidth())
                }
                else -> {
                    Text("Preferred Language", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        languages.forEach { item -> SkillTagChip(label = item, selected = language == item, onClick = { language = item }) }
                    }
                    Spacer(Modifier.height(22.dp))
                    Text("Profile Photo (Optional)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(name = fullName.ifBlank { "i Lie" }, avatarData = avatar, size = 64.dp)
                        Spacer(Modifier.width(14.dp))
                        Button(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !saving) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Photo")
                        }
                    }
                }
            }
            if (error != null) {
                Spacer(Modifier.height(14.dp))
                Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(22.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step > 0) {
                    Button(onClick = { error = null; step -= 1 }, enabled = !saving, modifier = Modifier.weight(1f)) { Text("Back") }
                }
                Button(onClick = { save(allowLater = true) }, enabled = !saving, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) {
                    Text("Maybe Later")
                }
                Button(onClick = { error = null; if (step < 5) step += 1 else save() }, enabled = !saving, modifier = Modifier.weight(1f)) {
                    if (saving) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text(if (step == 5) "Save & Enter" else "Next")
                }
            }
        }
    }
}
