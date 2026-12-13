package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.model.CompanionLanguage
import com.example.ui.AimeViewModel
import com.example.ui.navigation.CompanionRoute
import com.example.ui.navigation.HistoryRoute
import com.example.ui.navigation.MemoryRoute
import com.example.ui.navigation.ModelsRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.CompanionScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AimeTheme {
                AimeAppRoot()
            }
        }
    }
}

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun AimeAppRoot(viewModel: AimeViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val telemetry by viewModel.memoryTelemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val modelStates by viewModel.modelStates.collectAsStateWithLifecycle()

    val activeLanguage = CompanionLanguage.fromCode(settings.languageCode)

    val destinations = listOf(
        TopLevelDestination(CompanionRoute, R.string.nav_companion, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_companion"),
        TopLevelDestination(HistoryRoute, R.string.nav_history, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_history"),
        TopLevelDestination(MemoryRoute, R.string.nav_memory, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_memory"),
        TopLevelDestination(ModelsRoute, R.string.nav_models, Icons.Filled.Download, Icons.Outlined.Download, "nav_models"),
        TopLevelDestination(SettingsRoute, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = currentDest?.hasRoute(dest.route::class) == true
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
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
                    NavigationRail {
                        destinations.forEach { dest ->
                            val selected = currentDest?.hasRoute(dest.route::class) == true
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = CompanionRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<CompanionRoute> {
                        CompanionScreen(
                            voiceState = voiceState,
                            telemetry = telemetry,
                            messages = activeMessages,
                            modelStates = modelStates,
                            activeLanguage = activeLanguage,
                            onStartVoice = viewModel::startVoiceConversation,
                            onPauseVoice = viewModel::pauseVoiceConversation,
                            onResumeVoice = viewModel::resumeVoiceConversation,
                            onStopVoice = viewModel::stopVoiceConversation,
                            onSendText = viewModel::sendTextPrompt,
                            onOpenModels = { navigateTo(ModelsRoute) },
                            onOpenSettings = { navigateTo(SettingsRoute) }
                        )
                    }
                    composable<HistoryRoute> {
                        HistoryScreen(
                            conversations = conversations,
                            activeConversationId = voiceState.activeConversationId,
                            activeMessages = activeMessages,
                            onSelectConversation = viewModel::selectConversation,
                            onNewConversation = {
                                viewModel.startNewConversation()
                                navigateTo(CompanionRoute)
                            },
                            onDeleteConversation = viewModel::deleteConversation,
                            onClearAllHistory = viewModel::clearAllHistory
                        )
                    }
                    composable<MemoryRoute> {
                        MemoryScreen(
                            memories = memories,
                            injectMemoryEnabled = settings.injectPersistentMemory,
                            onAddMemory = viewModel::addMemory,
                            onTogglePinned = viewModel::toggleMemoryPinned,
                            onDeleteMemory = viewModel::deleteMemory,
                            onClearAllMemories = viewModel::clearAllMemories
                        )
                    }
                    composable<ModelsRoute> {
                        ModelsScreen(
                            modelStates = modelStates,
                            llamaBinaryState = voiceState.llamaBinaryState,
                            sherpaBinaryState = voiceState.sherpaBinaryState,
                            freeStorageMb = viewModel.availableStorageMb(),
                            usedModelsStorageMb = viewModel.usedModelsStorageMb(),
                            onDownload = viewModel::downloadModel,
                            onCancel = viewModel::cancelModelDownload,
                            onDelete = viewModel::deleteModel
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            settings = settings,
                            telemetry = telemetry,
                            llamaSystemInfo = viewModel.llamaSystemInfo(),
                            onSelectLanguage = viewModel::setLanguage,
                            onCpuThreadsChange = viewModel::setCpuThreads,
                            onContextWindowChange = viewModel::setContextWindow,
                            onLowMemorySequentialChange = viewModel::setLowMemorySequential,
                            onUseMmapChange = viewModel::setUseMmap,
                            onSystemTtsFallbackChange = viewModel::setSystemTtsFallback,
                            onVadThresholdChange = viewModel::setVadThreshold,
                            onSpeechSpeedChange = viewModel::setSpeechSpeed,
                            onBackgroundContinueChange = viewModel::setBackgroundContinue,
                            onWakeLockChange = viewModel::setUseWakeLock,
                            onSaveHistoryChange = viewModel::setSaveHistory,
                            onInjectMemoryChange = viewModel::setInjectMemory,
                            onReleaseUnusedMemory = viewModel::releaseUnusedNativeMemory
                        )
                    }
                }
            }
        }
    }
}
