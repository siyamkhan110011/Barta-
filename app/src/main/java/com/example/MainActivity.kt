package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.screens.*
import com.example.ui.theme.BartaTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { ThemePreferences(context) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val scope = rememberCoroutineScope()

            BartaTheme(themeMode = themeMode) {
                BartaRootApp(
                    themeMode = themeMode,
                    onChangeThemeMode = { mode ->
                        scope.launch { prefs.setThemeMode(mode) }
                    }
                )
            }
        }
    }
}

private enum class BartaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    MESSAGES("Messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    ALERTS("Alerts", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

private sealed interface BartaOverlay {
    data class Profile(val userId: String) : BartaOverlay
    data class DirectChat(val conversation: Conversation, val recipient: UserProfile) : BartaOverlay
    data class ServerRoom(val serverId: String) : BartaOverlay
    data class ServerAdmin(val serverId: String) : BartaOverlay
    data object Verification : BartaOverlay
    data object PlatformAdmin : BartaOverlay
}

@Composable
private fun BartaRootApp(
    themeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val uid = user.uid
            val email = user.email.orEmpty()
            val displayName = user.displayName.orEmpty().ifBlank { "Barta Member" }
            val photoUrl = user.photoUrl?.toString().orEmpty()
            val isPlatformAdmin = email.equals(ExternalProviderConfig.PLATFORM_ADMIN_EMAIL, ignoreCase = true)

            val viewModel: BartaViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        val socialRepo = BartaSocialRepository(db)
                        val serverRepo = BartaMessagingAndServerRepository(db, socialRepo)
                        BartaViewModel(
                            socialRepo = socialRepo,
                            serverRepo = serverRepo,
                            currentUserId = uid,
                            currentUserEmail = email,
                            currentUserDisplayName = displayName,
                            currentUserPhotoUrl = photoUrl,
                            isPlatformAdmin = isPlatformAdmin
                        )
                    }
                }
            )

            BartaAuthenticatedShell(
                viewModel = viewModel,
                themeMode = themeMode,
                onChangeThemeMode = onChangeThemeMode,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun BartaAuthenticatedShell(
    viewModel: BartaViewModel,
    themeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onSignedOut: () -> Unit
) {
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    // Gate first-time users into onboarding profile creation until user_profiles/{uid} exists
    if (profileState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (profileState is UiState.Success && (profileState as UiState.Success<UserProfile?>).data == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                OnboardingProfileScreen(viewModel = viewModel, onCompleted = { })
            }
        }
        return
    }

    var currentTab by remember { mutableStateOf(BartaTab.HOME) }
    var messagesInitialTab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<BartaOverlay?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (overlay == null && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        BartaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    if (tab == BartaTab.ALERTS && unreadCount > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                if (overlay == null && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(Modifier.height(16.dp))
                        BartaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    if (tab == BartaTab.ALERTS && unreadCount > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val active = overlay) {
                        is BartaOverlay.Profile -> ProfileScreen(
                            userId = active.userId,
                            viewModel = viewModel,
                            onBack = { overlay = null },
                            onStartChat = { recipient ->
                                val convId = SecurityUtils.conversationIdFor(viewModel.currentUserId, recipient.userId)
                                overlay = BartaOverlay.DirectChat(
                                    Conversation(id = convId, participantUids = listOf(viewModel.currentUserId, recipient.userId).sorted()),
                                    recipient
                                )
                            },
                            onOpenVerification = { overlay = BartaOverlay.Verification }
                        )
                        is BartaOverlay.DirectChat -> DirectChatDetailScreen(
                            conversation = active.conversation,
                            recipient = active.recipient,
                            viewModel = viewModel,
                            onBack = { overlay = null }
                        )
                        is BartaOverlay.ServerRoom -> ServerRoomScreen(
                            serverId = active.serverId,
                            viewModel = viewModel,
                            onBack = { overlay = null },
                            onOpenAdminPanel = { sId -> overlay = BartaOverlay.ServerAdmin(sId) }
                        )
                        is BartaOverlay.ServerAdmin -> ServerAdminPanelScreen(
                            serverId = active.serverId,
                            viewModel = viewModel,
                            onBack = { overlay = BartaOverlay.ServerRoom(active.serverId) }
                        )
                        BartaOverlay.Verification -> VerificationScreen(
                            viewModel = viewModel,
                            onBack = { overlay = null }
                        )
                        BartaOverlay.PlatformAdmin -> PlatformAdminScreen(
                            viewModel = viewModel,
                            onBack = { overlay = null }
                        )
                        null -> when (currentTab) {
                            BartaTab.HOME -> HomeFeedScreen(
                                viewModel = viewModel,
                                onOpenProfile = { uid -> overlay = BartaOverlay.Profile(uid) },
                                onStartChatWith = { user ->
                                    val convId = SecurityUtils.conversationIdFor(viewModel.currentUserId, user.userId)
                                    overlay = BartaOverlay.DirectChat(
                                        Conversation(id = convId, participantUids = listOf(viewModel.currentUserId, user.userId).sorted()),
                                        user
                                    )
                                }
                            )
                            BartaTab.MESSAGES -> MessagesHubScreen(
                                viewModel = viewModel,
                                initialTab = messagesInitialTab,
                                onOpenConversation = { conv, rec ->
                                    val target = rec ?: UserProfile(userId = conv.participantUids.firstOrNull { it != viewModel.currentUserId }.orEmpty(), fullName = "Barta Member")
                                    overlay = BartaOverlay.DirectChat(conv, target)
                                },
                                onOpenServer = { sId -> overlay = BartaOverlay.ServerRoom(sId) }
                            )
                            BartaTab.ALERTS -> NotificationsScreen(
                                viewModel = viewModel,
                                onOpenNotification = { notif ->
                                    when (notif.category) {
                                        "SERVER_JOIN", "SERVER_NOTICE", "ROLE_CHANGE", "SERVER_INVITE" -> {
                                            if (notif.targetId.isNotBlank()) overlay = BartaOverlay.ServerRoom(notif.targetId)
                                        }
                                        "VERIFICATION" -> overlay = BartaOverlay.Verification
                                        "FOLLOW" -> if (notif.targetId.isNotBlank()) overlay = BartaOverlay.Profile(notif.targetId)
                                        "MESSAGE", "MESSAGE_REQUEST" -> {
                                            messagesInitialTab = 0
                                            currentTab = BartaTab.MESSAGES
                                        }
                                        else -> currentTab = BartaTab.HOME
                                    }
                                }
                            )
                            BartaTab.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                currentThemeMode = themeMode,
                                onChangeThemeMode = onChangeThemeMode,
                                onOpenProfile = { overlay = BartaOverlay.Profile(viewModel.currentUserId) },
                                onOpenVerification = { overlay = BartaOverlay.Verification },
                                onOpenPlatformAdmin = { overlay = BartaOverlay.PlatformAdmin },
                                onSignedOut = onSignedOut
                            )
                        }
                    }
                }
            }
        }
    }
}
