package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.di.AppContainer
import com.example.model.NotificationType
import com.example.model.Post
import com.example.model.UserProfile
import com.example.ui.components.FloatingBottomNavBar
import com.example.ui.components.MainNavTab
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.auth.OnboardingScreen
import com.example.ui.screens.auth.SplashScreen
import com.example.ui.screens.auth.UserRegistrationScreen
import com.example.ui.screens.business.BusinessProfileScreen
import com.example.ui.screens.createpost.CreatePostScreen
import com.example.ui.screens.feed.HomeFeedScreen
import com.example.ui.screens.feed.HomeFeedViewModel
import com.example.ui.screens.groups.GroupsScreen
import com.example.ui.screens.jobs.JobDetailsScreen
import com.example.ui.screens.jobs.JobsScreen
import com.example.ui.screens.messages.MessagesScreen
import com.example.ui.screens.network.NetworkScreen
import com.example.ui.screens.notifications.NotificationsScreen
import com.example.ui.screens.portfolio.PortfolioScreen
import com.example.ui.screens.profile.UserProfileScreen
import com.example.ui.screens.search.SearchScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.theme.ILieTheme
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private object Routes {
    const val HOME = "home"
    const val NETWORK = "network"
    const val JOBS = "jobs"
    const val MY_PROFILE = "my_profile"
    const val CREATE_POST = "create_post"
    const val JOB_DETAILS = "job_details/{jobId}"
    const val USER_PROFILE = "user_profile/{userId}"
    const val PORTFOLIO = "portfolio/{userId}"
    const val BUSINESS = "business?businessId={businessId}"
    const val GROUPS = "groups"
    const val MESSAGES = "messages?chatId={chatId}"
    const val NOTIFICATIONS = "notifications"
    const val SEARCH = "search"
    const val SETTINGS = "settings"

    fun jobDetails(jobId: String) = "job_details/$jobId"
    fun userProfile(userId: String) = "user_profile/$userId"
    fun portfolio(userId: String) = "portfolio/$userId"
    fun business(businessId: String? = null) =
        if (businessId.isNullOrBlank()) "business" else "business?businessId=$businessId"
    fun messages(chatId: String? = null) =
        if (chatId.isNullOrBlank()) "messages" else "messages?chatId=$chatId"
}

@Composable
fun ILieApp(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val onboardingCompleted by container.preferences.onboardingCompleted.collectAsStateWithLifecycle(initialValue = true)
    val currentUser by container.authRepository.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = container.authRepository.currentUser())

    var splashDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        container.authRepository.attemptAutoSignIn(context)
    }

    ILieTheme(darkTheme = false) {
        when {
            !splashDone -> {
                SplashScreen(onFinish = { splashDone = true })
            }
            !onboardingCompleted && currentUser == null -> {
                OnboardingScreen(
                    onComplete = {
                        scope.launch { container.preferences.setOnboardingCompleted(true) }
                    }
                )
            }
            currentUser == null -> {
                AuthScreen(
                    authRepository = container.authRepository,
                    onAuthenticated = {
                        scope.launch { container.preferences.setOnboardingCompleted(true) }
                    }
                )
            }
            else -> {
                val signedInUser = currentUser!!
                key(signedInUser.uid) {
                    AuthenticatedAppShell(
                        firebaseUser = signedInUser,
                        container = container
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    firebaseUser: FirebaseUser,
    container: AppContainer
) {
    val uid = firebaseUser.uid
    val locallySetupDone by container.preferences.profileSetupDone(uid).collectAsStateWithLifecycle(initialValue = false)
    var profileReady by remember(uid) { mutableStateOf(false) }
    var fallbackProfile by remember(uid) { mutableStateOf<UserProfile?>(null) }

    LaunchedEffect(uid) {
        // Never leave a newly authenticated user on an endless spinner if Firestore
        // profile creation/read fails. Keep a local profile so the registration screen
        // can show the next actionable step and its own save error.
        val result = withTimeoutOrNull(15_000L) {
            container.userRepository.ensureProfileInitialized(firebaseUser)
        }
        fallbackProfile = result?.getOrNull() ?: UserProfile(
            uid = uid,
            fullName = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "i Lie Professional",
            profession = "Skilled Professional",
            profileCompleted = false
        )
        profileReady = true
    }

    val userProfile by container.userRepository.observeUserProfile(uid)
        .collectAsStateWithLifecycle(initialValue = null)
    val privateInfo by container.userRepository.observePrivateInfo(uid)
        .collectAsStateWithLifecycle(initialValue = null)

    if (!profileReady || (userProfile == null && fallbackProfile == null)) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentProfile = userProfile ?: fallbackProfile ?: UserProfile(
        uid = uid,
        fullName = firebaseUser.displayName ?: "i Lie Professional"
    )

    if (!currentProfile.profileCompleted && !locallySetupDone) {
        UserRegistrationScreen(
            initialProfile = currentProfile,
            userEmail = firebaseUser.email ?: privateInfo?.email ?: "",
            userRepository = container.userRepository,
            preferences = container.preferences,
            onCompleted = {
                // The profile listener may have failed while the device was offline.
                // Advance the local shell immediately after the repository confirms all
                // registration writes, instead of leaving the user on the final step.
                fallbackProfile = currentProfile.copy(profileCompleted = true)
            }
        )
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val blockedUserIds = remember(privateInfo) { (privateInfo?.blockedUserIds ?: emptyList()).toSet() }
    var editingPost by remember { mutableStateOf<Post?>(null) }
    var showCreateChooser by remember { mutableStateOf(false) }

    val homeFeedViewModel: HomeFeedViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                HomeFeedViewModel(
                    currentUserId = uid,
                    userRepository = container.userRepository,
                    postRepository = container.postRepository,
                    opportunityRepository = container.opportunityRepository,
                    chatRepository = container.chatRepository
                )
            }
        }
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val currentBottomTab = when (currentRoute) {
        Routes.HOME -> MainNavTab.HOME
        Routes.NETWORK, Routes.SEARCH -> MainNavTab.EXPLORE
        Routes.MESSAGES -> MainNavTab.INBOX
        Routes.MY_PROFILE -> MainNavTab.PROFILE
        else -> null
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentBottomTab != null) {
                FloatingBottomNavBar(
                    currentTab = currentBottomTab,
                    onSelectTab = { tab ->
                        when (tab) {
                            MainNavTab.HOME -> navigateTopTab(Routes.HOME)
                            MainNavTab.EXPLORE -> navigateTopTab(Routes.NETWORK)
                            MainNavTab.CREATE -> showCreateChooser = true
                            MainNavTab.INBOX -> navigateTopTab(Routes.messages())
                            MainNavTab.PROFILE -> navigateTopTab(Routes.MY_PROFILE)
                        }
                    }
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.HOME) {
                HomeFeedScreen(
                    viewModel = homeFeedViewModel,
                    currentUser = currentProfile,
                    blockedUserIds = blockedUserIds,
                    snackbarHostState = snackbarHostState,
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onOpenMessages = { navController.navigate(Routes.messages()) },
                    onOpenCreatePost = {
                        editingPost = null
                        navController.navigate(Routes.CREATE_POST)
                    },
                    onEditPost = { post ->
                        editingPost = post
                        navController.navigate(Routes.CREATE_POST)
                    },
                    onOpenUserProfile = { targetId ->
                        if (targetId == uid) navigateTopTab(Routes.MY_PROFILE)
                        else navController.navigate(Routes.userProfile(targetId))
                    }
                )
            }

            composable(Routes.NETWORK) {
                NetworkScreen(
                    currentUser = currentProfile,
                    blockedUserIds = blockedUserIds,
                    userRepository = container.userRepository,
                    opportunityRepository = container.opportunityRepository,
                    snackbarHostState = snackbarHostState,
                    onOpenUserProfile = { targetId ->
                        if (targetId == uid) navigateTopTab(Routes.MY_PROFILE)
                        else navController.navigate(Routes.userProfile(targetId))
                    },
                    onOpenBusiness = { bId -> navController.navigate(Routes.business(bId)) },
                    onCreateBusiness = { navController.navigate(Routes.business(null)) },
                    onOpenGroups = { navController.navigate(Routes.GROUPS) },
                    onOpenJobs = { navigateTopTab(Routes.JOBS) }
                )
            }

            composable(Routes.CREATE_POST) {
                CreatePostScreen(
                    currentUser = currentProfile,
                    postRepository = container.postRepository,
                    editingPost = editingPost,
                    onClose = {
                        editingPost = null
                        navController.popBackStack()
                    },
                    onPublished = {
                        editingPost = null
                        navController.popBackStack()
                    }
                )
            }

            composable(Routes.JOBS) {
                JobsScreen(
                    currentUser = currentProfile,
                    opportunityRepository = container.opportunityRepository,
                    snackbarHostState = snackbarHostState,
                    onOpenJobDetails = { jobId -> navController.navigate(Routes.jobDetails(jobId)) }
                )
            }

            composable(
                route = Routes.JOB_DETAILS,
                arguments = listOf(navArgument("jobId") { type = NavType.StringType })
            ) { backStack ->
                val jobId = backStack.arguments?.getString("jobId").orEmpty()
                JobDetailsScreen(
                    jobId = jobId,
                    currentUser = currentProfile,
                    opportunityRepository = container.opportunityRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.MY_PROFILE) {
                UserProfileScreen(
                    targetUserId = uid,
                    currentUser = currentProfile,
                    isBottomTabRoot = true,
                    userRepository = container.userRepository,
                    postRepository = container.postRepository,
                    chatRepository = container.chatRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navigateTopTab(Routes.HOME) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenPortfolio = { targetId -> navController.navigate(Routes.portfolio(targetId)) },
                    onOpenChat = { chatId -> navController.navigate(Routes.messages(chatId)) },
                    onEditPost = { post ->
                        editingPost = post
                        navController.navigate(Routes.CREATE_POST)
                    },
                    onCreateBusiness = { navController.navigate(Routes.business(null)) }
                )
            }

            composable(
                route = Routes.USER_PROFILE,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { backStack ->
                val targetUserId = backStack.arguments?.getString("userId").orEmpty()
                UserProfileScreen(
                    targetUserId = targetUserId,
                    currentUser = currentProfile,
                    isBottomTabRoot = false,
                    userRepository = container.userRepository,
                    postRepository = container.postRepository,
                    chatRepository = container.chatRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenPortfolio = { id -> navController.navigate(Routes.portfolio(id)) },
                    onOpenChat = { chatId -> navController.navigate(Routes.messages(chatId)) },
                    onEditPost = { post ->
                        editingPost = post
                        navController.navigate(Routes.CREATE_POST)
                    },
                    onCreateBusiness = { navController.navigate(Routes.business(null)) }
                )
            }

            composable(
                route = Routes.PORTFOLIO,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { backStack ->
                val targetUserId = backStack.arguments?.getString("userId").orEmpty()
                PortfolioScreen(
                    targetUserId = targetUserId,
                    currentUserId = uid,
                    userRepository = container.userRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.BUSINESS,
                arguments = listOf(navArgument("businessId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { backStack ->
                val bId = backStack.arguments?.getString("businessId")
                BusinessProfileScreen(
                    businessId = bId,
                    currentUser = currentProfile,
                    opportunityRepository = container.opportunityRepository,
                    postRepository = container.postRepository,
                    chatRepository = container.chatRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onOpenJobDetails = { jobId -> navController.navigate(Routes.jobDetails(jobId)) },
                    onOpenChat = { chatId -> navController.navigate(Routes.messages(chatId)) }
                )
            }

            composable(Routes.GROUPS) {
                GroupsScreen(
                    currentUser = currentProfile,
                    opportunityRepository = container.opportunityRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.MESSAGES,
                arguments = listOf(navArgument("chatId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { backStack ->
                val initialChatId = backStack.arguments?.getString("chatId")
                MessagesScreen(
                    currentUser = currentProfile,
                    blockedUserIds = blockedUserIds,
                    chatRepository = container.chatRepository,
                    userRepository = container.userRepository,
                    snackbarHostState = snackbarHostState,
                    initialChatId = initialChatId,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(
                    currentUserId = uid,
                    opportunityRepository = container.opportunityRepository,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onNotificationClick = { notif ->
                        when (NotificationType.fromRaw(notif.type)) {
                            NotificationType.FOLLOW -> {
                                if (notif.actorId.isNotBlank()) {
                                    navController.navigate(Routes.userProfile(notif.actorId))
                                }
                            }
                            NotificationType.MESSAGE -> {
                                navController.navigate(Routes.messages(notif.targetId.ifBlank { null }))
                            }
                            NotificationType.JOB, NotificationType.APPLICATION -> {
                                if (notif.targetId.isNotBlank()) {
                                    navController.navigate(Routes.jobDetails(notif.targetId))
                                } else {
                                    navigateTopTab(Routes.JOBS)
                                }
                            }
                            NotificationType.GROUP -> {
                                navController.navigate(Routes.GROUPS)
                            }
                            NotificationType.LIKE, NotificationType.COMMENT, NotificationType.MENTION -> {
                                navigateTopTab(Routes.HOME)
                            }
                        }
                    }
                )
            }

            composable(Routes.SEARCH) {
                SearchScreen(
                    preferences = container.preferences,
                    userRepository = container.userRepository,
                    postRepository = container.postRepository,
                    opportunityRepository = container.opportunityRepository,
                    onBack = { navController.popBackStack() },
                    onOpenUserProfile = { targetId ->
                        if (targetId == uid) navigateTopTab(Routes.MY_PROFILE)
                        else navController.navigate(Routes.userProfile(targetId))
                    },
                    onOpenJobDetails = { jobId -> navController.navigate(Routes.jobDetails(jobId)) },
                    onOpenBusiness = { bId -> navController.navigate(Routes.business(bId)) },
                    onOpenGroups = { navController.navigate(Routes.GROUPS) }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    currentUser = currentProfile,
                    privateInfo = privateInfo,
                    preferences = container.preferences,
                    userRepository = container.userRepository,
                    authRepository = container.authRepository,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onViewProfile = { navigateTopTab(Routes.MY_PROFILE) }
                )
            }
        }
    }

    if (showCreateChooser) {
        AlertDialog(
            onDismissRequest = { showCreateChooser = false },
            title = { androidx.compose.material3.Text("Create") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showCreateChooser = false
                                editingPost = null
                                navController.navigate(Routes.CREATE_POST)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Add Post", fontWeight = FontWeight.Bold)
                                Text("Share a photo, video or update", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showCreateChooser = false
                                navController.navigate(Routes.portfolio(uid))
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WorkOutline, contentDescription = null, modifier = Modifier.size(28.dp))
                            Column {
                                Text("Add Work", fontWeight = FontWeight.Bold)
                                Text("Showcase a project in your portfolio", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {}
        )
    }
}
