package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FluentLoopRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.configureAppCheck
import com.example.ui.AuthScreen
import com.example.ui.FluentLoopViewModel
import com.example.ui.components.FeedbackReportSheet
import com.example.ui.components.SubscriptionPaywallSheet
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiPracticeScreen
import com.example.ui.screens.FindPartnerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InterviewLabScreen
import com.example.ui.screens.LiveRoomScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.signOutUser
import com.example.ui.theme.FluentLoopTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class LoopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    PARTNER("partner", "Partner", Icons.Rounded.Forum, Icons.Outlined.Forum),
    AI_PRACTICE("ai_practice", "AI Chat", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    INTERVIEW("interview", "Interview", Icons.Rounded.Badge, Icons.Outlined.Badge),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FluentLoopTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FluentLoopRoot()
                }
            }
        }
    }
}

@Composable
private fun FluentLoopRoot() {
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
            FluentLoopAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName
            )
        }
    }
}

@Composable
private fun FluentLoopAuthenticatedApp(
    currentUserId: String,
    displayName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: FluentLoopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                FluentLoopViewModel(
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    repository = FluentLoopRepository(context.applicationContext)
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val myQueueEntry by viewModel.myQueueEntry.collectAsStateWithLifecycle()
    val waitingPartners by viewModel.waitingPartners.collectAsStateWithLifecycle()
    val activeRooms by viewModel.activeRooms.collectAsStateWithLifecycle()
    val currentRoom by viewModel.currentRoom.collectAsStateWithLifecycle()
    val currentRoomMessages by viewModel.currentRoomMessages.collectAsStateWithLifecycle()
    val aiSession by viewModel.aiSession.collectAsStateWithLifecycle()
    val latestReport by viewModel.latestReport.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val matchingBusy by viewModel.matchingBusy.collectAsStateWithLifecycle()
    val showPaywall by viewModel.showPaywall.collectAsStateWithLifecycle()

    var currentTabName by rememberSaveable { mutableStateOf(LoopTab.HOME.name) }
    val currentTab = LoopTab.entries.firstOrNull { it.name == currentTabName } ?: LoopTab.HOME
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Full-screen active AI chat or AI HR Interview session
    if (aiSession.active) {
        AiChatScreen(
            state = aiSession,
            onSendMessage = viewModel::sendAiMessage,
            onFinishAndEvaluate = viewModel::finishAiSessionAndEvaluate,
            onExitWithoutReport = viewModel::exitAiSessionWithoutReport
        )
        return
    }

    // Full-screen active Live Partner Room
    val activeRoom = currentRoom
    if (activeRoom != null) {
        LiveRoomScreen(
            room = activeRoom,
            messages = currentRoomMessages,
            currentUserId = currentUserId,
            onSendMessage = viewModel::sendLiveRoomMessage,
            onToggleVideo = viewModel::toggleLiveRoomVideo,
            onFinishRoom = viewModel::finishLiveRoom,
            onReportAndBlock = { partnerId, reason, details ->
                viewModel.blockAndReportPartner(partnerId, activeRoom.id, reason, details)
            },
            onBack = viewModel::closeRoom
        )
        return
    }

    val profile = (profileState as? UiState.Success)?.data
        ?: UserProfile(id = currentUserId, userId = currentUserId, displayName = displayName ?: "Learner")
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 3.dp
                    ) {
                        LoopTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        LoopTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val pState = profileState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Warming up your speaking studio...")
                            }
                        }
                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Couldn't load your profile",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = pState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Text("Sign Out & Retry")
                                }
                            }
                        }
                        is UiState.Success -> {
                            when (currentTab) {
                                LoopTab.HOME -> HomeScreen(
                                    profile = profile,
                                    recentSessions = sessions,
                                    activeRooms = activeRooms,
                                    onOpenFindPartner = { currentTabName = LoopTab.PARTNER.name },
                                    onOpenAiPractice = { currentTabName = LoopTab.AI_PRACTICE.name },
                                    onOpenInterviewLab = { currentTabName = LoopTab.INTERVIEW.name },
                                    onOpenRoom = viewModel::openRoom,
                                    onOpenPaywall = viewModel::openPaywall
                                )
                                LoopTab.PARTNER -> FindPartnerScreen(
                                    profile = profile,
                                    myQueueEntry = myQueueEntry,
                                    waitingPartners = waitingPartners,
                                    activeRooms = activeRooms,
                                    matchingBusy = matchingBusy,
                                    onStartMatch = viewModel::startSmartMatch,
                                    onCancelQueue = viewModel::cancelMatchQueue,
                                    onOpenRoom = viewModel::openRoom,
                                    onFallbackToAi = { currentTabName = LoopTab.AI_PRACTICE.name }
                                )
                                LoopTab.AI_PRACTICE -> AiPracticeScreen(
                                    profile = profile,
                                    onSelectScenario = viewModel::startAiScenario,
                                    onOpenPaywall = viewModel::openPaywall
                                )
                                LoopTab.INTERVIEW -> InterviewLabScreen(
                                    profile = profile,
                                    onStartInterview = viewModel::startInterview,
                                    onOpenPaywall = viewModel::openPaywall
                                )
                                LoopTab.PROFILE -> ProfileScreen(
                                    profile = profile,
                                    onSavePreferences = viewModel::updatePreferences,
                                    onOpenPaywall = viewModel::openPaywall,
                                    onSignOut = { signOutUser(credentialManager, scope) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val reportToShow = latestReport
    if (reportToShow != null) {
        FeedbackReportSheet(
            report = reportToShow,
            onDismiss = viewModel::dismissReport
        )
    }

    if (showPaywall) {
        SubscriptionPaywallSheet(
            isPremium = profile.premiumActive,
            onSelectPremium = { viewModel.switchPlan(true) },
            onSelectFree = { viewModel.switchPlan(false) },
            onDismiss = viewModel::dismissPaywall
        )
    }
}
