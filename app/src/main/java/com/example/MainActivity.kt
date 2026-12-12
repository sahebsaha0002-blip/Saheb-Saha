package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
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
import com.example.data.local.UserAccountEntity
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.UserSettings
import com.example.notifications.RelayNotificationManager
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RelayTheme
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

private object Routes {
    const val CHATS = "chats"
    const val PEOPLE = "people"
    const val SETTINGS = "settings"
    const val CHAT_DETAIL = "chat/{conversationId}"

    fun chatDetail(conversationId: String) = "chat/$conversationId"
}

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object SignedOut : AuthSessionState
    data class SignedIn(val account: UserAccountEntity) : AuthSessionState
}

class MainActivity : ComponentActivity() {

    private val deepLinkConversationId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractDeepLink(intent)

        setContent {
            val app = application as RelayApplication
            val settings by app.preferencesRepository.settings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val sessionFlow = remember(app) {
                app.authRepository.currentAccount.map { account ->
                    if (account == null) AuthSessionState.SignedOut else AuthSessionState.SignedIn(account)
                }
            }
            val sessionState by sessionFlow.collectAsStateWithLifecycle(
                initialValue = AuthSessionState.Loading
            )

            val isDark = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            RelayTheme(darkTheme = isDark) {
                val pendingConvId by deepLinkConversationId.collectAsStateWithLifecycle()

                when (val session = sessionState) {
                    AuthSessionState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    AuthSessionState.SignedOut -> {
                        val authViewModel: AuthViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer { AuthViewModel(app.authRepository) }
                            }
                        )
                        val formState by authViewModel.formState.collectAsStateWithLifecycle()
                        val savedUsernames by authViewModel.registeredUsernames.collectAsStateWithLifecycle()

                        LoginScreen(
                            formState = formState,
                            registeredUsernames = savedUsernames,
                            onToggleMode = authViewModel::setSignUpMode,
                            onUsernameChange = authViewModel::onUsernameChange,
                            onDisplayNameChange = authViewModel::onDisplayNameChange,
                            onPasswordChange = authViewModel::onPasswordChange,
                            onBioChange = authViewModel::onBioChange,
                            onSelectSavedUsername = authViewModel::selectSavedUsername,
                            onSubmit = authViewModel::submit
                        )
                    }

                    is AuthSessionState.SignedIn -> {
                        key(session.account.username) {
                            RelayAppShell(
                                currentAccount = session.account,
                                settings = settings,
                                pendingConversationId = pendingConvId,
                                onConsumePendingConversation = { deepLinkConversationId.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        val convId = intent?.getStringExtra(RelayNotificationManager.EXTRA_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            deepLinkConversationId.value = convId
        }
    }
}

@Composable
private fun RelayAppShell(
    currentAccount: UserAccountEntity,
    settings: UserSettings,
    pendingConversationId: String?,
    onConsumePendingConversation: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var askedNotifOnce by rememberSaveable { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (!askedNotifOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotifOnce = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(pendingConversationId) {
        if (!pendingConversationId.isNullOrBlank()) {
            navController.navigate(Routes.chatDetail(pendingConversationId)) {
                launchSingleTop = true
            }
            onConsumePendingConversation()
        }
    }

    val chatsViewModel: ChatsViewModel = viewModel(
        key = "chats_${currentAccount.username}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as RelayApplication
                ChatsViewModel(app.chatRepository)
            }
        }
    )
    val chatsState by chatsViewModel.uiState.collectAsStateWithLifecycle()

    val settingsViewModel: SettingsViewModel = viewModel(
        key = "settings_${currentAccount.username}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as RelayApplication
                SettingsViewModel(app.preferencesRepository, app.authRepository, app.chatRepository)
            }
        }
    )

    val topDestinations = listOf(
        TopDestination(
            route = Routes.CHATS,
            labelRes = R.string.nav_chats,
            selectedIcon = Icons.AutoMirrored.Filled.Chat,
            unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
            testTag = "nav_chats"
        ),
        TopDestination(
            route = Routes.PEOPLE,
            labelRes = R.string.nav_people,
            selectedIcon = Icons.Filled.Group,
            unselectedIcon = Icons.Outlined.Group,
            testTag = "nav_people"
        ),
        TopDestination(
            route = Routes.SETTINGS,
            labelRes = R.string.nav_settings,
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_settings"
        )
    )

    val showTopLevelNav = currentRoute in setOf(Routes.CHATS, Routes.PEOPLE, Routes.SETTINGS)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == Routes.CHATS && chatsState.totalUnreadCount > 0) {
                                                Badge { Text(chatsState.totalUnreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest.route == Routes.CHATS && chatsState.totalUnreadCount > 0) {
                                                Badge { Text(chatsState.totalUnreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.CHATS,
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.CHATS) {
                        ChatsScreen(
                            state = chatsState,
                            currentUsername = currentAccount.username,
                            onSearchChange = chatsViewModel::onSearchQueryChange,
                            onFilterSelected = chatsViewModel::onFilterSelected,
                            onConversationClick = { convId ->
                                navController.navigate(Routes.chatDetail(convId))
                            },
                            onDirectoryPersonClick = { person ->
                                chatsViewModel.openDirectoryPerson(person) { id ->
                                    navController.navigate(Routes.chatDetail(id))
                                }
                            },
                            onTogglePin = chatsViewModel::togglePin,
                            onToggleMute = chatsViewModel::toggleMute,
                            onCreateChat = { name, role, username ->
                                chatsViewModel.createOrOpenChat(name, role, username) { id ->
                                    navController.navigate(Routes.chatDetail(id))
                                }
                            },
                            onTriggerNotificationDemo = chatsViewModel::triggerIncomingNotificationDemo,
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(Routes.PEOPLE) {
                        PeopleScreen(
                            people = chatsState.peopleDirectory,
                            searchQuery = chatsState.peopleSearchQuery,
                            onSearchChange = chatsViewModel::onPeopleSearchQueryChange,
                            onOpenPersonChat = { person ->
                                chatsViewModel.openDirectoryPerson(person) { id ->
                                    navController.navigate(Routes.chatDetail(id))
                                }
                            },
                            onCreateContact = { name, role, username ->
                                chatsViewModel.createOrOpenChat(name, role, username) { id ->
                                    navController.navigate(Routes.chatDetail(id))
                                }
                            },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            currentUsername = currentAccount.username,
                            onUpdateName = settingsViewModel::updateDisplayName,
                            onToggleNotifications = settingsViewModel::setNotificationsEnabled,
                            onSelectTheme = settingsViewModel::setThemeMode,
                            onToggleHaptics = settingsViewModel::setHapticFeedback,
                            onSendTestNotification = settingsViewModel::sendTestNotification,
                            onSignOut = settingsViewModel::signOut,
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(
                        route = Routes.CHAT_DETAIL,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { entry ->
                        val convId = entry.arguments?.getString("conversationId") ?: return@composable
                        val detailViewModel: ChatDetailViewModel = viewModel(
                            key = "chat_${currentAccount.username}_$convId",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY]) as RelayApplication
                                    ChatDetailViewModel(
                                        conversationId = convId,
                                        chatRepository = app.chatRepository,
                                        mediaStorageHelper = app.mediaStorageHelper,
                                        voiceAudioEngine = app.voiceAudioEngine
                                    )
                                }
                            }
                        )
                        ChatDetailScreen(
                            viewModel = detailViewModel,
                            enableHaptics = settings.hapticFeedback,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
