package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.EditorialBottomNavBar
import com.example.ui.components.GitHubUpdateDialog
import com.example.ui.components.TopTab
import com.example.ui.screens.calendar.MemoryCalendarScreen
import com.example.ui.screens.editor.MemoryEditorScreen
import com.example.ui.screens.field.FieldPlanScreen
import com.example.ui.screens.journey.JourneyDetailScreen
import com.example.ui.screens.map.TourMapScreen
import com.example.ui.screens.media.PhotosTimelineScreen
import com.example.ui.screens.media.VideosTimelineScreen
import com.example.ui.screens.notebook.NotebookScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.shelf.ShelfScreen
import com.example.ui.screens.walk.StepTrackerScreen
import com.example.ui.screens.walk.WalkSummaryScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.stringsFor
import com.example.ui.viewmodel.MainViewModel

@Composable
fun PerfectMemoryAppRoot(
    viewModel: MainViewModel,
    openStepTrackerTrigger: Int = 0
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopTab.SHELF.route
    val palette = LocalJournalPalette.current
    val context = LocalContext.current

    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredEntries.collectAsStateWithLifecycle()
    val filteredMedia by viewModel.filteredMedia.collectAsStateWithLifecycle()
    val filteredJourneyNodes by viewModel.filteredJourneyNodes.collectAsStateWithLifecycle()
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val mapPins by viewModel.mapPins.collectAsStateWithLifecycle()
    val journeys by viewModel.journeys.collectAsStateWithLifecycle()
    val fieldSessions by viewModel.fieldSessions.collectAsStateWithLifecycle()
    val learnedWords by viewModel.learnedWords.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val allPeople by viewModel.allPeople.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val activeUpdatePopup by viewModel.activeUpdatePopup.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isImportingMedia by viewModel.isImportingMedia.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val isRefreshingWeather by viewModel.isRefreshingWeather.collectAsStateWithLifecycle()
    val cloudConfig by viewModel.cloudConfig.collectAsStateWithLifecycle()
    val cloudSyncProgress by viewModel.cloudSyncProgress.collectAsStateWithLifecycle()
    val cloudStatusMessage by viewModel.cloudStatusMessage.collectAsStateWithLifecycle()
    val walkSessions by viewModel.walkSessions.collectAsStateWithLifecycle()
    val walkTrackingState by viewModel.walkTrackingState.collectAsStateWithLifecycle()
    val isGeneratingWalkRecap by viewModel.isGeneratingWalkRecap.collectAsStateWithLifecycle()

    var focusLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var activeRouteJourneyId by remember { mutableStateOf<String?>(null) }

    // Open Step Tracker when tapped from the persistent foreground notification
    LaunchedEffect(openStepTrackerTrigger) {
        if (openStepTrackerTrigger > 0 && currentRoute != "step_tracker") {
            navController.navigate("step_tracker") { launchSingleTop = true }
        }
    }

    // Automatically open Walk Summary & Route Map when Finish saves a completed walk
    LaunchedEffect(Unit) {
        viewModel.completedWalkEvent.collect { completed ->
            navController.navigate("walk_summary/${completed.id}") {
                launchSingleTop = true
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val appStrings = remember(settings.language) { stringsFor(settings.language) }
    val entriesWithLocation = remember(allEntries) { allEntries.filter { it.hasLocation } }
    val showBottomBar = currentRoute in TopTab.entries.map { it.route }

    fun navigateToMapTab() {
        navController.navigate(TopTab.MAP.route) {
            popUpTo(TopTab.SHELF.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = TopTab.SHELF.route,
                enterTransition = { fadeIn(tween(180)) },
                exitTransition = { fadeOut(tween(140)) }
            ) {
                composable(TopTab.SHELF.route) {
                    ShelfScreen(
                        notebooks = notebooks,
                        journeys = journeys,
                        filteredEntries = filteredEntries,
                        searchQuery = searchQuery,
                        isDarkTheme = settings.isDarkTheme,
                        onToggleTheme = viewModel::cycleTheme,
                        onSearchChange = viewModel::setSearchQuery,
                        onOpenNotebook = { nbId -> navController.navigate("notebook/$nbId") },
                        onOpenMemory = { nbId, _ -> navController.navigate("notebook/$nbId") },
                        onSaveNotebook = viewModel::saveNotebook,
                        onDeleteNotebook = viewModel::deleteNotebook,
                        onOpenJourney = { jId -> navController.navigate("journey/$jId") },
                        onViewJourneyOnMap = { jId ->
                            activeRouteJourneyId = jId
                            navigateToMapTab()
                        },
                        onSaveJourney = { title, subtitle, startLabel, destLabel, coverHex, existingId ->
                            viewModel.saveJourney(title, subtitle, startLabel, destLabel, coverHex, existingId)
                        },
                        onDeleteJourney = viewModel::deleteJourney,
                        allPeople = allPeople,
                        filteredMedia = filteredMedia,
                        filteredJourneyNodes = filteredJourneyNodes,
                        onOpenCalendar = { navController.navigate("calendar") },
                        fieldSessions = fieldSessions,
                        onOpenFieldPlan = { navController.navigate("field_plan") },
                        onCreateFromLfe201 = {
                            viewModel.createOrOpenJourneyFromLfe { jId ->
                                navController.navigate("journey/$jId")
                            }
                        },
                        liveWeather = liveWeather,
                        isRefreshingWeather = isRefreshingWeather,
                        onRefreshWeather = { viewModel.refreshLiveWeather(force = true) },
                        walkTrackingState = walkTrackingState,
                        walkHistoryCount = walkSessions.size,
                        onOpenStepTracker = { navController.navigate("step_tracker") }
                    )
                }

                composable(TopTab.PHOTOS.route) {
                    PhotosTimelineScreen(
                        photos = photos,
                        notebooks = notebooks,
                        isImporting = isImportingMedia,
                        onImportPhotos = { uris -> viewModel.importPhotos(uris) },
                        onUpdatePhotoMeta = viewModel::updateMediaItemMeta,
                        onDeletePhoto = viewModel::deleteMediaItem,
                        onShowMessage = viewModel::showToast,
                        savedPeople = allPeople,
                        onOpenCalendar = { navController.navigate("calendar") }
                    )
                }

                composable(TopTab.VIDEOS.route) {
                    VideosTimelineScreen(
                        videos = videos,
                        notebooks = notebooks,
                        isImporting = isImportingMedia,
                        onImportVideos = { uris -> viewModel.importVideos(uris) },
                        onUpdateVideoMeta = viewModel::updateMediaItemMeta,
                        onDeleteVideo = viewModel::deleteMediaItem,
                        savedPeople = allPeople
                    )
                }

                composable("calendar") {
                    MemoryCalendarScreen(
                        entries = allEntries,
                        photos = photos,
                        videos = videos,
                        journeys = journeys,
                        onBack = { navController.popBackStack() },
                        onOpenNotebook = { nbId -> navController.navigate("notebook/$nbId") },
                        onOpenJourney = { jId -> navController.navigate("journey/$jId") }
                    )
                }

                composable("field_plan") {
                    FieldPlanScreen(
                        sessions = fieldSessions,
                        savedPeople = allPeople,
                        onBack = { navController.popBackStack() },
                        onLoadTemplate = viewModel::loadLfeTemplate,
                        onResetSchedule = viewModel::resetLfeSchedule,
                        onSaveSession = viewModel::saveFieldSession,
                        onToggleCompleted = viewModel::toggleFieldSessionCompleted,
                        onToggleReminder = viewModel::toggleFieldSessionReminder,
                        onCopyMedia = viewModel::copyMediaFileForEditor,
                        onExportDayPdf = { dayNum, dayLabel, list ->
                            viewModel.exportFieldDayPdf(
                                dayNumber = dayNum,
                                dayLabel = dayLabel,
                                daySessions = list,
                                isBangla = appStrings.isBangla,
                                shareTitle = appStrings.pdfReadyTitle,
                                errorMsg = appStrings.pdfExportFailed
                            )
                        },
                        onExportFullPdf = {
                            viewModel.exportFullLfePdf(
                                isBangla = appStrings.isBangla,
                                shareTitle = appStrings.pdfReadyTitle,
                                errorMsg = appStrings.pdfExportFailed
                            )
                        },
                        currentThemeId = settings.themeId,
                        onCompile12DayBook = { title, author, themeId ->
                            viewModel.compileLfe12DayBook(
                                bookTitle = title,
                                authorName = author,
                                themeId = themeId,
                                isBangla = appStrings.isBangla,
                                compilingMsg = appStrings.compilingBookMsg,
                                shareTitle = appStrings.pdfReadyTitle,
                                errorMsg = appStrings.pdfExportFailed
                            )
                        },
                        onCreateOrOpenJourney = {
                            viewModel.createOrOpenJourneyFromLfe { jId ->
                                navController.navigate("journey/$jId")
                            }
                        },
                        onShowMessage = viewModel::showToast,
                        liveWeather = liveWeather,
                        isRefreshingWeather = isRefreshingWeather,
                        onRefreshWeather = { viewModel.refreshLiveWeather(force = true) },
                        onOpenStepTracker = { navController.navigate("step_tracker") }
                    )
                }

                composable(TopTab.MAP.route) {
                    TourMapScreen(
                        mapPins = mapPins,
                        entriesWithLocation = entriesWithLocation,
                        notebooks = notebooks,
                        journeys = journeys,
                        activeRouteJourneyId = activeRouteJourneyId,
                        focusLatLon = focusLatLon,
                        audioRecorder = viewModel.audioRecorder,
                        onClearFocus = { focusLatLon = null },
                        onClearJourneyRoute = { activeRouteJourneyId = null },
                        onSavePin = viewModel::saveMapPin,
                        onDeletePin = viewModel::deleteMapPin,
                        onSaveJourney = { title, subtitle, startLabel, destLabel, coverHex, onCreated ->
                            viewModel.saveJourney(title, subtitle, startLabel, destLabel, coverHex, existingId = null, onSaved = onCreated)
                        },
                        onSaveJourneyNode = viewModel::saveJourneyNode,
                        onCopyMedia = viewModel::copyMediaFileForEditor,
                        onOpenMemory = { nbId, _ -> navController.navigate("notebook/$nbId") },
                        onShowMessage = viewModel::showToast,
                        onOpenStepTracker = { navController.navigate("step_tracker") },
                        isWalkTracking = walkTrackingState.isTracking
                    )
                }

                composable("step_tracker") {
                    StepTrackerScreen(
                        trackingState = walkTrackingState,
                        walkHistory = walkSessions,
                        onBack = { navController.popBackStack() },
                        onOpenWalkSummary = { id -> navController.navigate("walk_summary/$id") },
                        onDeleteWalk = viewModel::deleteWalkSession,
                        onShowMessage = viewModel::showToast
                    )
                }

                composable(
                    route = "walk_summary/{sessionId}",
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                ) { entry ->
                    val sessionId = entry.arguments?.getString("sessionId") ?: return@composable
                    val walkSession = walkSessions.firstOrNull { it.id == sessionId }
                    if (walkSession != null) {
                        WalkSummaryScreen(
                            session = walkSession,
                            notebooks = notebooks,
                            journeys = journeys,
                            fieldSessions = fieldSessions,
                            isGeneratingRecap = isGeneratingWalkRecap,
                            onBack = { navController.popBackStack() },
                            onRenameWalk = viewModel::renameWalkSession,
                            onDeleteWalk = viewModel::deleteWalkSession,
                            onRegenerateRecap = { ws, tileBmp ->
                                viewModel.generateWalkRecapAssets(
                                    session = ws,
                                    isBangla = appStrings.isBangla,
                                    baseMapBitmap = tileBmp,
                                    readyMsg = appStrings.walkRecapReadyMsg,
                                    errorMsg = appStrings.walkShareFailedMsg
                                )
                            },
                            onSharePosterPng = { ws ->
                                viewModel.shareWalkPosterPng(
                                    context = context,
                                    session = ws,
                                    isBangla = appStrings.isBangla,
                                    chooserTitle = appStrings.walkSharePngBtn,
                                    errorMsg = appStrings.walkShareFailedMsg
                                )
                            },
                            onSharePdfReport = { ws ->
                                viewModel.shareWalkPdfReport(
                                    context = context,
                                    session = ws,
                                    isBangla = appStrings.isBangla,
                                    chooserTitle = appStrings.walkSharePdfBtn,
                                    errorMsg = appStrings.walkShareFailedMsg
                                )
                            },
                            onSaveToNotebook = { ws, nbId ->
                                viewModel.saveWalkToNotebook(ws, nbId, appStrings.isBangla, appStrings.walkSavedToJournalMsg)
                            },
                            onSaveToJourney = { ws, jId ->
                                viewModel.saveWalkToJourney(ws, jId, appStrings.isBangla, appStrings.walkSavedToJournalMsg)
                            },
                            onSaveToFieldSession = { ws, fsId ->
                                viewModel.saveWalkToFieldSession(ws, fsId, appStrings.isBangla, appStrings.walkSavedToJournalMsg)
                            }
                        )
                    }
                }

                composable(TopTab.SETTINGS.route) {
                    SettingsScreen(
                        settings = settings,
                        currentVersion = viewModel.currentAppVersion,
                        storageStats = storageStats,
                        updateCheckState = updateCheckState,
                        onSelectTheme = viewModel::setThemeId,
                        onSelectLanguage = viewModel::setLanguage,
                        onExportBackup = viewModel::exportBackup,
                        onImportBackup = viewModel::importBackup,
                        onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                        onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                        cloudConfig = cloudConfig,
                        cloudSyncProgress = cloudSyncProgress,
                        cloudStatusMessage = cloudStatusMessage,
                        onSaveCloudConfig = { provider, url, token ->
                            viewModel.saveCloudConnectorConfig(provider, url, token, appStrings.cloudConfigSaved)
                        },
                        onClearCloudConfig = viewModel::clearCloudConnectorConfig,
                        onTestCloudConnection = viewModel::testCloudConnection,
                        onCloudBackupNow = {
                            viewModel.runCloudBackupNow(appStrings.cloudBackupSuccess)
                        }
                    )
                }

                composable(
                    route = "journey/{journeyId}",
                    arguments = listOf(navArgument("journeyId") { type = NavType.StringType })
                ) { entry ->
                    val jId = entry.arguments?.getString("journeyId") ?: return@composable
                    val journey = journeys.firstOrNull { it.id == jId }
                    if (journey != null) {
                        JourneyDetailScreen(
                            journey = journey,
                            audioRecorder = viewModel.audioRecorder,
                            audioPlayer = viewModel.audioPlayer,
                            onBack = { navController.popBackStack() },
                            onEditJourney = { title, subtitle, startLabel, destLabel, coverHex ->
                                viewModel.saveJourney(title, subtitle, startLabel, destLabel, coverHex, existingId = journey.id)
                            },
                            onDeleteJourney = {
                                if (activeRouteJourneyId == journey.id) activeRouteJourneyId = null
                                viewModel.deleteJourney(journey.id)
                                navController.popBackStack()
                            },
                            onSaveNode = viewModel::saveJourneyNode,
                            onDeleteNode = viewModel::deleteJourneyNode,
                            onReorderNodes = viewModel::reorderJourneyNodes,
                            onViewRouteOnMap = {
                                activeRouteJourneyId = journey.id
                                navigateToMapTab()
                            },
                            onFocusCoordOnMap = { lat, lon ->
                                focusLatLon = lat to lon
                                navigateToMapTab()
                            },
                            onCopyMedia = viewModel::copyMediaFileForEditor,
                            onShowMessage = viewModel::showToast,
                            savedPeople = allPeople,
                            onSaveExpense = viewModel::saveTripExpense,
                            onDeleteExpense = viewModel::deleteTripExpense,
                            onExportPdf = {
                                viewModel.exportJourneyPdf(
                                    journey = journey,
                                    isBangla = appStrings.isBangla,
                                    shareTitle = appStrings.pdfReadyTitle,
                                    errorMsg = appStrings.pdfExportFailed
                                )
                            },
                            currentThemeId = settings.themeId,
                            onCompileBook = { title, author, themeId ->
                                viewModel.compileJourneyBook(
                                    journey = journey,
                                    bookTitle = title,
                                    authorName = author,
                                    themeId = themeId,
                                    isBangla = appStrings.isBangla,
                                    compilingMsg = appStrings.compilingBookMsg,
                                    shareTitle = appStrings.pdfReadyTitle,
                                    errorMsg = appStrings.pdfExportFailed
                                )
                            },
                            liveWeather = liveWeather
                        )
                    }
                }

                composable(
                    route = "notebook/{notebookId}",
                    arguments = listOf(navArgument("notebookId") { type = NavType.StringType })
                ) { entry ->
                    val nbId = entry.arguments?.getString("notebookId") ?: return@composable
                    val notebook = notebooks.firstOrNull { it.id == nbId }
                    if (notebook != null) {
                        val nbEntries = remember(allEntries, nbId) { allEntries.filter { it.notebookId == nbId } }
                        NotebookScreen(
                            notebook = notebook,
                            entries = nbEntries,
                            audioPlayer = viewModel.audioPlayer,
                            onBack = { navController.popBackStack() },
                            onEditNotebook = { title, subtitle, hex, icon ->
                                viewModel.saveNotebook(title, subtitle, hex, icon, existingId = notebook.id)
                            },
                            onDeleteNotebook = {
                                viewModel.deleteNotebook(notebook.id)
                                navController.popBackStack()
                            },
                            onWriteNewEntry = { navController.navigate("editor/$nbId") },
                            onEditEntry = { eId -> navController.navigate("editor/$nbId?entryId=$eId") },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDeleteEntry = viewModel::deleteMemory,
                            onOpenOnMap = { lat, lon ->
                                focusLatLon = lat to lon
                                navigateToMapTab()
                            },
                            onExportPdf = {
                                viewModel.exportNotebookPdf(
                                    notebook = notebook,
                                    entries = nbEntries,
                                    isBangla = appStrings.isBangla,
                                    shareTitle = appStrings.pdfReadyTitle,
                                    errorMsg = appStrings.pdfExportFailed
                                )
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
                    )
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
                        savedPeople = allPeople,
                        audioRecorder = viewModel.audioRecorder,
                        audioPlayer = viewModel.audioPlayer,
                        onCopyMedia = viewModel::copyMediaFileForEditor,
                        onShowMessage = viewModel::showToast,
                        onBack = { navController.popBackStack() },
                        onSave = { saved ->
                            viewModel.saveMemoryEntry(saved) { navController.popBackStack() }
                        },
                        liveWeather = liveWeather
                    )
                }
            }

            if (showBottomBar) {
                EditorialBottomNavBar(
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

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (showBottomBar) 72.dp else 16.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = palette.accent,
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        activeUpdatePopup?.let { release ->
            GitHubUpdateDialog(
                release = release,
                currentVersion = viewModel.currentAppVersion,
                onDismiss = viewModel::dismissUpdatePopup,
                onUpdateNow = viewModel::openUpdateDownload,
                onViewReleaseNotes = viewModel::openReleaseNotes
            )
        }
    }
}
