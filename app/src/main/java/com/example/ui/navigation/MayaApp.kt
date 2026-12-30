package com.example.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.FuturisticBackground
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.bodyFontFor
import com.example.ui.theme.localizedStrings
import com.example.ui.viewmodel.MayaViewModel
import kotlinx.coroutines.launch

const val ROUTE_CHAT = "chat"
const val ROUTE_VOICE = "voice"
const val ROUTE_STUDIO = "studio"
const val ROUTE_HISTORY = "history"
const val ROUTE_PROFILE = "profile"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MayaApp(
    viewModel: MayaViewModel,
    onSignOut: () -> Unit = {}
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val studioError by viewModel.studioError.collectAsStateWithLifecycle()
    val lastVoiceTranscript by viewModel.lastVoiceTranscript.collectAsStateWithLifecycle()
    val lastMayaVoiceReply by viewModel.lastMayaVoiceReply.collectAsStateWithLifecycle()

    val strings = localizedStrings(settings.language)
    val isHindi = settings.language == com.example.data.model.AppLanguage.HINDI

    val destinations = remember(strings) {
        listOf(
            NavDestination(ROUTE_CHAT, strings.navChat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
            NavDestination(ROUTE_VOICE, strings.navVoice, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "nav_voice"),
            NavDestination(ROUTE_STUDIO, strings.navStudio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
            NavDestination(ROUTE_HISTORY, strings.navHistory, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
            NavDestination(ROUTE_PROFILE, strings.navProfile, Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile")
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CHAT

    fun showToast(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    FuturisticBackground(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            tonalElevation = 4.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = bodyFontFor(isHindi)
                                            ),
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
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
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets(0.dp))
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = bodyFontFor(isHindi)
                                            )
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_CHAT,
                            enterTransition = { fadeIn() },
                            exitTransition = { fadeOut() }
                        ) {
                            composable(ROUTE_CHAT) {
                                ChatScreen(
                                    messages = messages,
                                    settings = settings,
                                    ttsState = ttsState,
                                    speechState = speechState,
                                    isThinking = isThinking,
                                    streamingReply = streamingReply,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    onSendMessage = { text, fromVoice -> viewModel.sendMessage(text, fromVoice) },
                                    onToggleSpeak = viewModel::toggleSpeechForMessage,
                                    onStartVoice = viewModel::startVoiceListening,
                                    onStopVoice = viewModel::stopVoiceListening,
                                    onClearSpeechError = viewModel::clearSpeechError,
                                    onClearChat = viewModel::clearActiveChat,
                                    onNewChat = viewModel::startNewChat,
                                    onOpenVoiceHub = { navigateToTab(ROUTE_VOICE) },
                                    onToggleLanguage = viewModel::setLanguage,
                                    onShowMessage = ::showToast
                                )
                            }

                            composable(ROUTE_VOICE) {
                                VoiceScreen(
                                    settings = settings,
                                    speechState = speechState,
                                    ttsState = ttsState,
                                    isThinking = isThinking,
                                    lastTranscript = lastVoiceTranscript,
                                    lastMayaReply = lastMayaVoiceReply,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    onStartVoice = {
                                        viewModel.startVoiceListening { transcript ->
                                            viewModel.sendMessage(transcript, fromVoice = true)
                                        }
                                    },
                                    onStopVoice = viewModel::stopVoiceListening,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onSpeechResult = { transcript ->
                                        viewModel.sendMessage(transcript, fromVoice = true)
                                    },
                                    onClearSpeechError = viewModel::clearSpeechError,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onShowMessage = ::showToast
                                )
                            }

                            composable(ROUTE_STUDIO) {
                                StudioScreen(
                                    settings = settings,
                                    savedImages = generatedImages,
                                    isGenerating = isGeneratingImage,
                                    errorMessage = studioError,
                                    onGeneratePreview = viewModel::generateImagePreview,
                                    onDeleteRecord = viewModel::deleteGeneratedImageRecord
                                )
                            }

                            composable(ROUTE_HISTORY) {
                                HistoryScreen(
                                    sessions = sessions,
                                    activeSessionId = activeSessionId,
                                    settings = settings,
                                    onOpenSession = { sessionId ->
                                        viewModel.selectSession(sessionId)
                                        navigateToTab(ROUTE_CHAT)
                                    },
                                    onDeleteSession = viewModel::deleteSession,
                                    onClearAllHistory = viewModel::clearAllHistory,
                                    onShowMessage = ::showToast
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                ProfileSettingsScreen(
                                    settings = settings,
                                    ttsState = ttsState,
                                    isLiveAiConnected = viewModel.isLiveAiConnected,
                                    userEmail = viewModel.currentUserEmail,
                                    onSaveProfile = viewModel::updateProfile,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onSetAutoSpeak = viewModel::setAutoSpeak,
                                    onSelectVoiceStyle = viewModel::setVoiceStyle,
                                    onSetPitch = viewModel::setVoicePitch,
                                    onSetSpeechRate = viewModel::setSpeechRate,
                                    onTestVoice = viewModel::testFemaleVoice,
                                    onStopVoice = viewModel::stopSpeaking,
                                    onSignOut = onSignOut,
                                    onShowMessage = ::showToast
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
