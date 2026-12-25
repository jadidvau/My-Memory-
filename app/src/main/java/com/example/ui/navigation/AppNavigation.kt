package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.GitHubUpdateDialog
import com.example.ui.components.GlassBottomNavBar
import com.example.ui.components.SparkleBurstOverlay
import com.example.ui.components.TopTab
import com.example.ui.screens.editor.MemoryEditorScreen
import com.example.ui.screens.map.TourMapScreen
import com.example.ui.screens.notebook.NotebookScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.shelf.ShelfScreen
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.viewmodel.MainViewModel

@Composable
fun PerfectMemoryAppRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopTab.SHELF.route
    val journalPalette = LocalJournalPalette.current

    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredEntries.collectAsStateWithLifecycle()
    val mappedEntries by viewModel.mappedEntries.collectAsStateWithLifecycle()
    val throwbackEntry by viewModel.throwbackEntry.collectAsStateWithLifecycle()
    val learnedWords by viewModel.learnedWords.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilterTag by viewModel.activeFilterTag.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val activeUpdatePopup by viewModel.activeUpdatePopup.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val sparkleEvent by viewModel.sparkleEvent.collectAsStateWithLifecycle()

    var mapFocusEntryId by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val showBottomBar = currentRoute in setOf(TopTab.SHELF.route, TopTab.MAP.route, TopTab.SETTINGS.route)

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = TopTab.SHELF.route,
            enterTransition = { fadeIn(tween(240)) },
            exitTransition = { fadeOut(tween(180)) }
        ) {
            composable(TopTab.SHELF.route) {
                ShelfScreen(
                    notebooks = notebooks,
                    filteredEntries = filteredEntries,
                    throwbackEntry = throwbackEntry,
                    searchQuery = searchQuery,
                    activeFilterTag = activeFilterTag,
                    availableTags = allTags,
                    isDarkTheme = settings.isDarkTheme,
                    onToggleTheme = { viewModel.toggleDarkTheme(!settings.isDarkTheme) },
                    onSearchChange = viewModel::setSearchQuery,
                    onTagClick = viewModel::toggleFilterTag,
                    onOpenNotebook = { nbId ->
                        navController.navigate("notebook/$nbId")
                    },
                    onOpenMemory = { nbId, entryId ->
                        navController.navigate("notebook/$nbId?entryId=$entryId")
                    },
                    onCreateNotebook = { title, subtitle, hex, icon ->
                        viewModel.saveNotebook(title, subtitle, hex, icon)
                    }
                )
            }

            composable(TopTab.MAP.route) {
                TourMapScreen(
                    mappedEntries = mappedEntries,
                    initialFocusEntryId = mapFocusEntryId,
                    isDarkTheme = settings.isDarkTheme,
                    onOpenMemory = { nbId, entryId ->
                        navController.navigate("notebook/$nbId?entryId=$entryId")
                    }
                )
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    settings = settings,
                    currentVersion = viewModel.currentAppVersion,
                    storageStats = storageStats,
                    updateCheckState = updateCheckState,
                    onToggleDarkTheme = viewModel::toggleDarkTheme,
                    onExportBackup = viewModel::exportBackup,
                    onImportBackup = viewModel::importBackup,
                    onSaveGitHubRepo = viewModel::updateGitHubRepo,
                    onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                    onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                    onPreviewUpdatePopup = viewModel::previewUpdatePopup
                )
            }

            composable(
                route = "notebook/{notebookId}?entryId={entryId}",
                arguments = listOf(
                    navArgument("notebookId") { type = NavType.StringType },
                    navArgument("entryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                ),
                enterTransition = {
                    scaleIn(initialScale = 0.94f, animationSpec = tween(280)) + fadeIn(tween(240))
                },
                exitTransition = {
                    fadeOut(tween(180))
                },
                popEnterTransition = {
                    fadeIn(tween(220))
                },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = tween(240)) + fadeOut(tween(200))
                }
            ) { entry ->
                val nbId = entry.arguments?.getString("notebookId") ?: return@composable
                val highlightId = entry.arguments?.getString("entryId")
                val notebook = notebooks.firstOrNull { it.id == nbId }

                if (notebook != null) {
                    val nbEntries = remember(allEntries, nbId) {
                        allEntries.filter { it.notebookId == nbId }
                    }
                    NotebookScreen(
                        notebook = notebook,
                        entries = nbEntries,
                        highlightEntryId = highlightId,
                        audioPlayer = viewModel.audioPlayer,
                        onBack = { navController.popBackStack() },
                        onEditNotebook = { title, subtitle, hex, icon ->
                            viewModel.saveNotebook(title, subtitle, hex, icon, existingId = notebook.id)
                        },
                        onDeleteNotebook = {
                            viewModel.deleteNotebook(notebook.id)
                            navController.popBackStack()
                        },
                        onWriteNewEntry = {
                            navController.navigate("editor/$nbId")
                        },
                        onEditEntry = { eId ->
                            navController.navigate("editor/$nbId?entryId=$eId")
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteEntry = viewModel::deleteMemory,
                        onOpenOnMap = { eId ->
                            mapFocusEntryId = eId
                            navController.navigate(TopTab.MAP.route) {
                                popUpTo(TopTab.SHELF.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }

            composable(
                route = "editor/{notebookId}?entryId={entryId}",
                arguments = listOf(
                    navArgument("notebookId") { type = NavType.StringType },
                    navArgument("entryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                ),
                enterTransition = {
                    slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(260)) + fadeIn(tween(200))
                },
                popExitTransition = {
                    slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(220)) + fadeOut(tween(180))
                }
            ) { entry ->
                val nbId = entry.arguments?.getString("notebookId") ?: return@composable
                val editEntryId = entry.arguments?.getString("entryId")
                val existingEntry = remember(allEntries, editEntryId) {
                    if (editEntryId != null) allEntries.firstOrNull { it.id == editEntryId } else null
                }

                MemoryEditorScreen(
                    notebookId = nbId,
                    existingEntry = existingEntry,
                    learnedWords = learnedWords,
                    savedPlaces = savedPlaces,
                    savedTags = allTags,
                    audioRecorder = viewModel.audioRecorder,
                    audioPlayer = viewModel.audioPlayer,
                    onCopyMedia = viewModel::copyMediaToLocal,
                    onShowMessage = viewModel::showToast,
                    onBack = { navController.popBackStack() },
                    onSave = { saved ->
                        viewModel.saveMemoryEntry(saved) {
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        // Glassmorphic Floating Bottom Navigation Bar
        if (showBottomBar) {
            GlassBottomNavBar(
                currentRoute = currentRoute,
                onSelectTab = { tab ->
                    if (tab.route != currentRoute) {
                        navController.navigate(tab.route) {
                            popUpTo(TopTab.SHELF.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Sparkle feedback burst when saving a memory
        SparkleBurstOverlay(triggerTimestamp = sparkleEvent)

        // Snackbar Host positioned above floating bottom nav bar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showBottomBar) 88.dp else 18.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = journalPalette.goldAccent,
                shape = RoundedCornerShape(16.dp)
            )
        }
    }

    // Smart GitHub Release Auto-Update Popup
    activeUpdatePopup?.let { release ->
        GitHubUpdateDialog(
            release = release,
            currentVersion = viewModel.currentAppVersion,
            downloadState = downloadState,
            onDismiss = viewModel::dismissUpdatePopup,
            onStartDownload = viewModel::startUpdateDownload,
            onInstallNow = viewModel::installDownloadedUpdate
        )
    }
}
