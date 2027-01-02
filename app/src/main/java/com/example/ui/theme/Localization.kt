package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import com.example.data.model.AppLanguage
import com.example.data.model.AppThemeId

@Immutable
data class CoreUiStrings(
    val appTitle: String,
    val navShelf: String,
    val navPhotos: String,
    val navVideos: String,
    val navMap: String,
    val navSettings: String,
    val cancel: String,
    val save: String,
    val delete: String,
    val edit: String,
    val add: String,
    val close: String,
    val back: String,
    val clear: String,
    val optional: String,
    val shelfTagline: String,
    val notebooksTab: String,
    val journalTreeTab: String,
    val searchPlaceholder: String,
    val noMatchingEntries: String,
    val quietShelfTitle: String,
    val quietShelfBody: String,
    val newNotebook: String,
    val notebookCountSingular: String,
    val notebookCountPlural: String,
    val emptyLabel: String,
    val entrySingular: String,
    val entryPlural: String,
    val noEntriesYet: String,
    val writeFirstEntryPrefix: String,
    val deleteNotebookTitle: String,
    val deleteEntryTitle: String,
    val photosTitle: String,
    val videosTitle: String,
    val savedOffline: String,
    val noPhotosTitle: String,
    val noPhotosBody: String,
    val importPhotos: String,
    val noVideosTitle: String,
    val noVideosBody: String,
    val importVideos: String,
    val photoDetails: String,
    val videoDetails: String,
    val captionLabel: String,
    val locationOptionalLabel: String,
    val linkToNotebook: String,
    val settingsTitle: String,
    val appearanceSection: String,
    val alabasterLight: String,
    val obsidianDark: String,
    val languageSection: String,
    val localStorageSection: String,
    val backupSection: String,
    val backupBody: String,
    val exportBtn: String,
    val importBtn: String,
    val cloudSyncSection: String,
    val cloudSyncTitle: String,
    val cloudSyncBody: String,
    val updatesSection: String,
    val autoCheckOnLaunch: String,
    val checkForUpdates: String,
    val checkingLabel: String,
    val upToDateLabel: String,
    val updateAvailablePrefix: String,
    val repositoryPrefix: String
)

@Immutable
data class JourneyStrings(
    val journalTreeEmptyTitle: String,
    val journalTreeEmptyBody: String,
    val newJourney: String,
    val editJourney: String,
    val deleteJourneyTitle: String,
    val deleteJourneyBody: String,
    val journeyTitleLabel: String,
    val journeySubtitleLabel: String,
    val startLocationLabel: String,
    val destinationLabel: String,
    val viewRouteOnMap: String,
    val addStopNode: String,
    val editStopNode: String,
    val deleteNodeTitle: String,
    val deleteNodeBody: String,
    val roleStart: String,
    val roleStop: String,
    val roleDestination: String,
    val arrivedLabel: String,
    val departedLabel: String,
    val notesLabel: String,
    val photosLabel: String,
    val videosLabel: String,
    val voiceNoteLabel: String,
    val useCurrentGps: String,
    val searchPlaceHint: String,
    val emptyJourneyNodesTitle: String,
    val emptyJourneyNodesBody: String,
    val moveUp: String,
    val moveDown: String,
    val linkToJourney: String,
    val activeJourneyRouteBanner: String,
    val stopsSingular: String,
    val stopsPlural: String,
    val noRouteCoords: String,
    val recordVoice: String,
    val stopRecording: String,
    val expensesTab: String,
    val stopsTab: String,
    val addExpense: String,
    val editExpense: String,
    val deleteExpenseTitle: String,
    val deleteExpenseBody: String,
    val totalTripCost: String,
    val categoryBreakdown: String,
    val splitPerPerson: String,
    val peopleCountLabel: String,
    val paidByLabel: String,
    val payerNameLabel: String,
    val amountBdtLabel: String,
    val expenseNoteLabel: String,
    val linkedStopLabel: String,
    val noLinkedStop: String,
    val noExpensesTitle: String,
    val noExpensesBody: String,
    val catTransport: String,
    val catFood: String,
    val catStay: String,
    val catTicket: String,
    val catOther: String,
    val exportPdfBook: String,
    val generatingPdf: String,
    val pdfReadyTitle: String,
    val pdfExportFailed: String,
    val peopleLabel: String,
    val addPersonHint: String,
    val withPrefix: String,
    val filterByFriend: String,
    val matchingPhotosVideos: String,
    val matchingStops: String,
    val calendarTitle: String,
    val noMemoriesOnDate: String,
    val memoriesOnDateSuffix: String
)

@Immutable
data class MapAndFieldStrings(
    val mapTitle: String,
    val mapSearchPlaceholder: String,
    val searchingLabel: String,
    val noPlacesFound: String,
    val pinThisSpot: String,
    val dropPinHere: String,
    val locateMe: String,
    val startJourneyNode: String,
    val savePinTitle: String,
    val pinTitleLabel: String,
    val placeNameLabel: String,
    val noteOptionalLabel: String,
    val savePin: String,
    val routeHere: String,
    val turnByTurn: String,
    val openEntry: String,
    val liveRouteActive: String,
    val gpsAccuracyPrefix: String,
    val waitingForGps: String,
    val locationDeniedMsg: String,
    val routeOfflineFallback: String,
    val fieldPlanTab: String,
    val fieldEmptyDesc: String,
    val fieldLoadTemplate: String,
    val fieldResetSchedule: String,
    val fieldResetTitle: String,
    val fieldResetBody: String,
    val fieldCompleted: String,
    val fieldMarkComplete: String,
    val fieldReminderLabel: String,
    val fieldNotesLabel: String,
    val fieldNotesHint: String,
    val voiceToText: String,
    val fieldQuickFieldsTitle: String,
    val fieldAreaVillage: String,
    val fieldPersonMet: String,
    val fieldKeyObservation: String,
    val fieldActionItem: String,
    val fieldCamera: String,
    val fieldCreateJourney: String,
    val fieldOpenJourneyTree: String,
    val fieldToday: String,
    val exportDayReportPdf: String,
    val exportFullLfePdf: String,
    val createFromLfe201: String,
    val midnightFieldTheme: String,
    val sageBotanicalTheme: String,
    val sepiaParchmentTheme: String,
    val smartInsightsTitle: String,
    val detectedLangLabel: String,
    val langEnglishLabel: String,
    val langBanglaLabel: String,
    val langBanglishLabel: String,
    val suggestedMoodLabel: String,
    val autoTagsLabel: String,
    val detectedExpensesLabel: String,
    val pullQuoteLabel: String,
    val applyMoodLabel: String,
    val smartPageView: String,
    val routeMiniMapTitle: String,
    val expenseChartTitle: String,
    val activityChartTitle: String,
    val wordsSuffix: String,
    val noGpsPinsHint: String,
    val noExpensesChartHint: String,
    val storySpreadTitle: String,
    val mediaSpreadTitle: String,
    val build12DayBook: String,
    val bookCompilerTitle: String,
    val bookCompilerBody: String,
    val bookTitleLabel: String,
    val authorNameLabel: String,
    val bookThemeLabel: String,
    val compileAndShareBtn: String,
    val compilingBookMsg: String
)

@Immutable
data class OnlineStrings(
    val weatherUpdating: String,
    val weatherDetailsTitle: String,
    val weatherHumidityLabel: String,
    val weatherWindLabel: String,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val weatherSourceNote: String,
    val refreshLabel: String,
    val roadRouteBadge: String,
    val noNearbyPoisFound: String,
    val poiOfflineError: String,
    val loadingNearbyLabel: String,
    val startGoogleMapsNav: String,
    val translateBnEn: String,
    val translatingLabel: String,
    val translateEmptyHint: String,
    val translateOfflineError: String,
    val translateReplacedMsg: String,
    val cloudEndpointLabel: String,
    val cloudProviderLabel: String,
    val cloudTokenLabel: String,
    val cloudSaveBtn: String,
    val cloudTestBtn: String,
    val cloudBackupNowBtn: String,
    val cloudDisconnectBtn: String,
    val cloudNotConfigured: String,
    val cloudLastSyncedPrefix: String,
    val cloudBackupSuccess: String,
    val cloudConfigSaved: String
)

@Immutable
data class WalkStrings(
    val stepTrackerTitle: String,
    val stepTrackerSubtitle: String,
    val walkLiveBadge: String,
    val walkPausedBadge: String,
    val walkStartBtn: String,
    val walkPauseBtn: String,
    val walkResumeBtn: String,
    val walkFinishBtn: String,
    val walkDropPinBtn: String,
    val walkStepsLabel: String,
    val walkDistanceLabel: String,
    val walkTimeLabel: String,
    val walkPaceLabel: String,
    val walkCaloriesLabel: String,
    val walkStopsLabel: String,
    val walkIndoorEstimate: String,
    val walkGpsActive: String,
    val walkSensorStepCounter: String,
    val walkSensorStepDetector: String,
    val walkSensorAccelerometer: String,
    val walkSensorGpsOnly: String,
    val walkPermissionTitle: String,
    val walkPermissionBody: String,
    val walkGrantPermissions: String,
    val walkPermissionDeniedNotice: String,
    val walkManualPinTitle: String,
    val walkManualPinLabelHint: String,
    val walkManualPinNoteHint: String,
    val walkHistoryTitle: String,
    val walkHistoryEmpty: String,
    val walkSummaryTitle: String,
    val walkStartPinLabel: String,
    val walkFinishPinLabel: String,
    val walkAutoStopLabel: String,
    val walkManualPinBadge: String,
    val walkMinStaySuffix: String,
    val walkAddToJournalBtn: String,
    val walkExportSheetTitle: String,
    val walkExportNotebook: String,
    val walkExportJourney: String,
    val walkExportLfeDay: String,
    val walkNoNotebooksHint: String,
    val walkNoJourneysHint: String,
    val walkNoLfeHint: String,
    val walkSavedToJournalMsg: String,
    val walkDeleteTitle: String,
    val walkDeleteBody: String,
    val walkDiscardTitle: String,
    val walkDiscardBody: String,
    val walkDiscardBtn: String,
    val walkStepsUnit: String,
    val walkRenameTitle: String,
    val walkNoRouteGpsNote: String,
    val walkTabPoster: String,
    val walkTabMap: String,
    val walkSharePngBtn: String,
    val walkSharePdfBtn: String,
    val walkGeneratingRecap: String,
    val walkPauseStopBadge: String,
    val walkMovingLabel: String,
    val walkHaltLabel: String,
    val walkTransitLabel: String,
    val walkFarthestLabel: String,
    val walkLongestHaltLabel: String,
    val walkTotalHaltLabel: String,
    val walkStartToEndLabel: String,
    val walkRefreshPosterBtn: String,
    val walkShareFailedMsg: String,
    val walkRecapPosterHint: String,
    val walkTimelineTitle: String,
    val walkRecapReadyMsg: String,
    val walkPdfMissingNote: String,
    val walkDistrictsPassedLabel: String
)

/**
 * Facade keeping all localized string properties accessible directly on AppStrings
 * while staying well below the DEX/JVM 255-parameter constructor limit.
 */
@Immutable
data class AppStrings(
    val isBangla: Boolean,
    val core: CoreUiStrings,
    val journey: JourneyStrings,
    val mapField: MapAndFieldStrings,
    val online: OnlineStrings,
    val walk: WalkStrings
) {
    fun uiFont(latinDefault: FontFamily = InterFontFamily): FontFamily {
        return if (isBangla) HindSiliguriFontFamily else latinDefault
    }

    // Core UI
    val appTitle: String get() = core.appTitle
    val navShelf: String get() = core.navShelf
    val navPhotos: String get() = core.navPhotos
    val navVideos: String get() = core.navVideos
    val navMap: String get() = core.navMap
    val navSettings: String get() = core.navSettings
    val cancel: String get() = core.cancel
    val save: String get() = core.save
    val delete: String get() = core.delete
    val edit: String get() = core.edit
    val add: String get() = core.add
    val close: String get() = core.close
    val back: String get() = core.back
    val clear: String get() = core.clear
    val optional: String get() = core.optional
    val shelfTagline: String get() = core.shelfTagline
    val notebooksTab: String get() = core.notebooksTab
    val journalTreeTab: String get() = core.journalTreeTab
    val searchPlaceholder: String get() = core.searchPlaceholder
    val noMatchingEntries: String get() = core.noMatchingEntries
    val quietShelfTitle: String get() = core.quietShelfTitle
    val quietShelfBody: String get() = core.quietShelfBody
    val newNotebook: String get() = core.newNotebook
    val notebookCountSingular: String get() = core.notebookCountSingular
    val notebookCountPlural: String get() = core.notebookCountPlural
    val emptyLabel: String get() = core.emptyLabel
    val entrySingular: String get() = core.entrySingular
    val entryPlural: String get() = core.entryPlural
    val noEntriesYet: String get() = core.noEntriesYet
    val writeFirstEntryPrefix: String get() = core.writeFirstEntryPrefix
    val deleteNotebookTitle: String get() = core.deleteNotebookTitle
    val deleteEntryTitle: String get() = core.deleteEntryTitle
    val photosTitle: String get() = core.photosTitle
    val videosTitle: String get() = core.videosTitle
    val savedOffline: String get() = core.savedOffline
    val noPhotosTitle: String get() = core.noPhotosTitle
    val noPhotosBody: String get() = core.noPhotosBody
    val importPhotos: String get() = core.importPhotos
    val noVideosTitle: String get() = core.noVideosTitle
    val noVideosBody: String get() = core.noVideosBody
    val importVideos: String get() = core.importVideos
    val photoDetails: String get() = core.photoDetails
    val videoDetails: String get() = core.videoDetails
    val captionLabel: String get() = core.captionLabel
    val locationOptionalLabel: String get() = core.locationOptionalLabel
    val linkToNotebook: String get() = core.linkToNotebook
    val settingsTitle: String get() = core.settingsTitle
    val appearanceSection: String get() = core.appearanceSection
    val alabasterLight: String get() = core.alabasterLight
    val obsidianDark: String get() = core.obsidianDark
    val languageSection: String get() = core.languageSection
    val localStorageSection: String get() = core.localStorageSection
    val backupSection: String get() = core.backupSection
    val backupBody: String get() = core.backupBody
    val exportBtn: String get() = core.exportBtn
    val importBtn: String get() = core.importBtn
    val cloudSyncSection: String get() = core.cloudSyncSection
    val cloudSyncTitle: String get() = core.cloudSyncTitle
    val cloudSyncBody: String get() = core.cloudSyncBody
    val updatesSection: String get() = core.updatesSection
    val autoCheckOnLaunch: String get() = core.autoCheckOnLaunch
    val checkForUpdates: String get() = core.checkForUpdates
    val checkingLabel: String get() = core.checkingLabel
    val upToDateLabel: String get() = core.upToDateLabel
    val updateAvailablePrefix: String get() = core.updateAvailablePrefix
    val repositoryPrefix: String get() = core.repositoryPrefix

    // Journey & Expenses & Calendar
    val journalTreeEmptyTitle: String get() = journey.journalTreeEmptyTitle
    val journalTreeEmptyBody: String get() = journey.journalTreeEmptyBody
    val newJourney: String get() = journey.newJourney
    val editJourney: String get() = journey.editJourney
    val deleteJourneyTitle: String get() = journey.deleteJourneyTitle
    val deleteJourneyBody: String get() = journey.deleteJourneyBody
    val journeyTitleLabel: String get() = journey.journeyTitleLabel
    val journeySubtitleLabel: String get() = journey.journeySubtitleLabel
    val startLocationLabel: String get() = journey.startLocationLabel
    val destinationLabel: String get() = journey.destinationLabel
    val viewRouteOnMap: String get() = journey.viewRouteOnMap
    val addStopNode: String get() = journey.addStopNode
    val editStopNode: String get() = journey.editStopNode
    val deleteNodeTitle: String get() = journey.deleteNodeTitle
    val deleteNodeBody: String get() = journey.deleteNodeBody
    val roleStart: String get() = journey.roleStart
    val roleStop: String get() = journey.roleStop
    val roleDestination: String get() = journey.roleDestination
    val arrivedLabel: String get() = journey.arrivedLabel
    val departedLabel: String get() = journey.departedLabel
    val notesLabel: String get() = journey.notesLabel
    val photosLabel: String get() = journey.photosLabel
    val videosLabel: String get() = journey.videosLabel
    val voiceNoteLabel: String get() = journey.voiceNoteLabel
    val useCurrentGps: String get() = journey.useCurrentGps
    val searchPlaceHint: String get() = journey.searchPlaceHint
    val emptyJourneyNodesTitle: String get() = journey.emptyJourneyNodesTitle
    val emptyJourneyNodesBody: String get() = journey.emptyJourneyNodesBody
    val moveUp: String get() = journey.moveUp
    val moveDown: String get() = journey.moveDown
    val linkToJourney: String get() = journey.linkToJourney
    val activeJourneyRouteBanner: String get() = journey.activeJourneyRouteBanner
    val stopsSingular: String get() = journey.stopsSingular
    val stopsPlural: String get() = journey.stopsPlural
    val noRouteCoords: String get() = journey.noRouteCoords
    val recordVoice: String get() = journey.recordVoice
    val stopRecording: String get() = journey.stopRecording
    val expensesTab: String get() = journey.expensesTab
    val stopsTab: String get() = journey.stopsTab
    val addExpense: String get() = journey.addExpense
    val editExpense: String get() = journey.editExpense
    val deleteExpenseTitle: String get() = journey.deleteExpenseTitle
    val deleteExpenseBody: String get() = journey.deleteExpenseBody
    val totalTripCost: String get() = journey.totalTripCost
    val categoryBreakdown: String get() = journey.categoryBreakdown
    val splitPerPerson: String get() = journey.splitPerPerson
    val peopleCountLabel: String get() = journey.peopleCountLabel
    val paidByLabel: String get() = journey.paidByLabel
    val payerNameLabel: String get() = journey.payerNameLabel
    val amountBdtLabel: String get() = journey.amountBdtLabel
    val expenseNoteLabel: String get() = journey.expenseNoteLabel
    val linkedStopLabel: String get() = journey.linkedStopLabel
    val noLinkedStop: String get() = journey.noLinkedStop
    val noExpensesTitle: String get() = journey.noExpensesTitle
    val noExpensesBody: String get() = journey.noExpensesBody
    val catTransport: String get() = journey.catTransport
    val catFood: String get() = journey.catFood
    val catStay: String get() = journey.catStay
    val catTicket: String get() = journey.catTicket
    val catOther: String get() = journey.catOther
    val exportPdfBook: String get() = journey.exportPdfBook
    val generatingPdf: String get() = journey.generatingPdf
    val pdfReadyTitle: String get() = journey.pdfReadyTitle
    val pdfExportFailed: String get() = journey.pdfExportFailed
    val peopleLabel: String get() = journey.peopleLabel
    val addPersonHint: String get() = journey.addPersonHint
    val withPrefix: String get() = journey.withPrefix
    val filterByFriend: String get() = journey.filterByFriend
    val matchingPhotosVideos: String get() = journey.matchingPhotosVideos
    val matchingStops: String get() = journey.matchingStops
    val calendarTitle: String get() = journey.calendarTitle
    val noMemoriesOnDate: String get() = journey.noMemoriesOnDate
    val memoriesOnDateSuffix: String get() = journey.memoriesOnDateSuffix

    // Map & Field Plan & Themes & Smart Insights
    val mapTitle: String get() = mapField.mapTitle
    val mapSearchPlaceholder: String get() = mapField.mapSearchPlaceholder
    val searchingLabel: String get() = mapField.searchingLabel
    val noPlacesFound: String get() = mapField.noPlacesFound
    val pinThisSpot: String get() = mapField.pinThisSpot
    val dropPinHere: String get() = mapField.dropPinHere
    val locateMe: String get() = mapField.locateMe
    val startJourneyNode: String get() = mapField.startJourneyNode
    val savePinTitle: String get() = mapField.savePinTitle
    val pinTitleLabel: String get() = mapField.pinTitleLabel
    val placeNameLabel: String get() = mapField.placeNameLabel
    val noteOptionalLabel: String get() = mapField.noteOptionalLabel
    val savePin: String get() = mapField.savePin
    val routeHere: String get() = mapField.routeHere
    val turnByTurn: String get() = mapField.turnByTurn
    val openEntry: String get() = mapField.openEntry
    val liveRouteActive: String get() = mapField.liveRouteActive
    val gpsAccuracyPrefix: String get() = mapField.gpsAccuracyPrefix
    val waitingForGps: String get() = mapField.waitingForGps
    val locationDeniedMsg: String get() = mapField.locationDeniedMsg
    val routeOfflineFallback: String get() = mapField.routeOfflineFallback
    val fieldPlanTab: String get() = mapField.fieldPlanTab
    val fieldEmptyDesc: String get() = mapField.fieldEmptyDesc
    val fieldLoadTemplate: String get() = mapField.fieldLoadTemplate
    val fieldResetSchedule: String get() = mapField.fieldResetSchedule
    val fieldResetTitle: String get() = mapField.fieldResetTitle
    val fieldResetBody: String get() = mapField.fieldResetBody
    val fieldCompleted: String get() = mapField.fieldCompleted
    val fieldMarkComplete: String get() = mapField.fieldMarkComplete
    val fieldReminderLabel: String get() = mapField.fieldReminderLabel
    val fieldNotesLabel: String get() = mapField.fieldNotesLabel
    val fieldNotesHint: String get() = mapField.fieldNotesHint
    val voiceToText: String get() = mapField.voiceToText
    val fieldQuickFieldsTitle: String get() = mapField.fieldQuickFieldsTitle
    val fieldAreaVillage: String get() = mapField.fieldAreaVillage
    val fieldPersonMet: String get() = mapField.fieldPersonMet
    val fieldKeyObservation: String get() = mapField.fieldKeyObservation
    val fieldActionItem: String get() = mapField.fieldActionItem
    val fieldCamera: String get() = mapField.fieldCamera
    val fieldCreateJourney: String get() = mapField.fieldCreateJourney
    val fieldOpenJourneyTree: String get() = mapField.fieldOpenJourneyTree
    val fieldToday: String get() = mapField.fieldToday
    val exportDayReportPdf: String get() = mapField.exportDayReportPdf
    val exportFullLfePdf: String get() = mapField.exportFullLfePdf
    val createFromLfe201: String get() = mapField.createFromLfe201
    val midnightFieldTheme: String get() = mapField.midnightFieldTheme
    val sageBotanicalTheme: String get() = mapField.sageBotanicalTheme
    val sepiaParchmentTheme: String get() = mapField.sepiaParchmentTheme
    val smartInsightsTitle: String get() = mapField.smartInsightsTitle
    val detectedLangLabel: String get() = mapField.detectedLangLabel
    val langEnglishLabel: String get() = mapField.langEnglishLabel
    val langBanglaLabel: String get() = mapField.langBanglaLabel
    val langBanglishLabel: String get() = mapField.langBanglishLabel
    val suggestedMoodLabel: String get() = mapField.suggestedMoodLabel
    val autoTagsLabel: String get() = mapField.autoTagsLabel
    val detectedExpensesLabel: String get() = mapField.detectedExpensesLabel
    val pullQuoteLabel: String get() = mapField.pullQuoteLabel
    val applyMoodLabel: String get() = mapField.applyMoodLabel
    val smartPageView: String get() = mapField.smartPageView
    val routeMiniMapTitle: String get() = mapField.routeMiniMapTitle
    val expenseChartTitle: String get() = mapField.expenseChartTitle
    val activityChartTitle: String get() = mapField.activityChartTitle
    val wordsSuffix: String get() = mapField.wordsSuffix
    val noGpsPinsHint: String get() = mapField.noGpsPinsHint
    val noExpensesChartHint: String get() = mapField.noExpensesChartHint
    val storySpreadTitle: String get() = mapField.storySpreadTitle
    val mediaSpreadTitle: String get() = mapField.mediaSpreadTitle
    val build12DayBook: String get() = mapField.build12DayBook
    val bookCompilerTitle: String get() = mapField.bookCompilerTitle
    val bookCompilerBody: String get() = mapField.bookCompilerBody
    val bookTitleLabel: String get() = mapField.bookTitleLabel
    val authorNameLabel: String get() = mapField.authorNameLabel
    val bookThemeLabel: String get() = mapField.bookThemeLabel
    val compileAndShareBtn: String get() = mapField.compileAndShareBtn
    val compilingBookMsg: String get() = mapField.compilingBookMsg

    // Online Smart Features
    val weatherUpdating: String get() = online.weatherUpdating
    val weatherDetailsTitle: String get() = online.weatherDetailsTitle
    val weatherHumidityLabel: String get() = online.weatherHumidityLabel
    val weatherWindLabel: String get() = online.weatherWindLabel
    val sunriseLabel: String get() = online.sunriseLabel
    val sunsetLabel: String get() = online.sunsetLabel
    val weatherSourceNote: String get() = online.weatherSourceNote
    val refreshLabel: String get() = online.refreshLabel
    val roadRouteBadge: String get() = online.roadRouteBadge
    val noNearbyPoisFound: String get() = online.noNearbyPoisFound
    val poiOfflineError: String get() = online.poiOfflineError
    val loadingNearbyLabel: String get() = online.loadingNearbyLabel
    val startGoogleMapsNav: String get() = online.startGoogleMapsNav
    val translateBnEn: String get() = online.translateBnEn
    val translatingLabel: String get() = online.translatingLabel
    val translateEmptyHint: String get() = online.translateEmptyHint
    val translateOfflineError: String get() = online.translateOfflineError
    val translateReplacedMsg: String get() = online.translateReplacedMsg
    val cloudEndpointLabel: String get() = online.cloudEndpointLabel
    val cloudProviderLabel: String get() = online.cloudProviderLabel
    val cloudTokenLabel: String get() = online.cloudTokenLabel
    val cloudSaveBtn: String get() = online.cloudSaveBtn
    val cloudTestBtn: String get() = online.cloudTestBtn
    val cloudBackupNowBtn: String get() = online.cloudBackupNowBtn
    val cloudDisconnectBtn: String get() = online.cloudDisconnectBtn
    val cloudNotConfigured: String get() = online.cloudNotConfigured
    val cloudLastSyncedPrefix: String get() = online.cloudLastSyncedPrefix
    val cloudBackupSuccess: String get() = online.cloudBackupSuccess
    val cloudConfigSaved: String get() = online.cloudConfigSaved

    // Field Walk / Step Tracker
    val stepTrackerTitle: String get() = walk.stepTrackerTitle
    val stepTrackerSubtitle: String get() = walk.stepTrackerSubtitle
    val walkLiveBadge: String get() = walk.walkLiveBadge
    val walkPausedBadge: String get() = walk.walkPausedBadge
    val walkStartBtn: String get() = walk.walkStartBtn
    val walkPauseBtn: String get() = walk.walkPauseBtn
    val walkResumeBtn: String get() = walk.walkResumeBtn
    val walkFinishBtn: String get() = walk.walkFinishBtn
    val walkDropPinBtn: String get() = walk.walkDropPinBtn
    val walkStepsLabel: String get() = walk.walkStepsLabel
    val walkDistanceLabel: String get() = walk.walkDistanceLabel
    val walkTimeLabel: String get() = walk.walkTimeLabel
    val walkPaceLabel: String get() = walk.walkPaceLabel
    val walkCaloriesLabel: String get() = walk.walkCaloriesLabel
    val walkStopsLabel: String get() = walk.walkStopsLabel
    val walkIndoorEstimate: String get() = walk.walkIndoorEstimate
    val walkGpsActive: String get() = walk.walkGpsActive
    val walkSensorStepCounter: String get() = walk.walkSensorStepCounter
    val walkSensorStepDetector: String get() = walk.walkSensorStepDetector
    val walkSensorAccelerometer: String get() = walk.walkSensorAccelerometer
    val walkSensorGpsOnly: String get() = walk.walkSensorGpsOnly
    val walkPermissionTitle: String get() = walk.walkPermissionTitle
    val walkPermissionBody: String get() = walk.walkPermissionBody
    val walkGrantPermissions: String get() = walk.walkGrantPermissions
    val walkPermissionDeniedNotice: String get() = walk.walkPermissionDeniedNotice
    val walkManualPinTitle: String get() = walk.walkManualPinTitle
    val walkManualPinLabelHint: String get() = walk.walkManualPinLabelHint
    val walkManualPinNoteHint: String get() = walk.walkManualPinNoteHint
    val walkHistoryTitle: String get() = walk.walkHistoryTitle
    val walkHistoryEmpty: String get() = walk.walkHistoryEmpty
    val walkSummaryTitle: String get() = walk.walkSummaryTitle
    val walkStartPinLabel: String get() = walk.walkStartPinLabel
    val walkFinishPinLabel: String get() = walk.walkFinishPinLabel
    val walkAutoStopLabel: String get() = walk.walkAutoStopLabel
    val walkManualPinBadge: String get() = walk.walkManualPinBadge
    val walkMinStaySuffix: String get() = walk.walkMinStaySuffix
    val walkAddToJournalBtn: String get() = walk.walkAddToJournalBtn
    val walkExportSheetTitle: String get() = walk.walkExportSheetTitle
    val walkExportNotebook: String get() = walk.walkExportNotebook
    val walkExportJourney: String get() = walk.walkExportJourney
    val walkExportLfeDay: String get() = walk.walkExportLfeDay
    val walkNoNotebooksHint: String get() = walk.walkNoNotebooksHint
    val walkNoJourneysHint: String get() = walk.walkNoJourneysHint
    val walkNoLfeHint: String get() = walk.walkNoLfeHint
    val walkSavedToJournalMsg: String get() = walk.walkSavedToJournalMsg
    val walkDeleteTitle: String get() = walk.walkDeleteTitle
    val walkDeleteBody: String get() = walk.walkDeleteBody
    val walkDiscardTitle: String get() = walk.walkDiscardTitle
    val walkDiscardBody: String get() = walk.walkDiscardBody
    val walkDiscardBtn: String get() = walk.walkDiscardBtn
    val walkStepsUnit: String get() = walk.walkStepsUnit
    val walkRenameTitle: String get() = walk.walkRenameTitle
    val walkNoRouteGpsNote: String get() = walk.walkNoRouteGpsNote
    val walkTabPoster: String get() = walk.walkTabPoster
    val walkTabMap: String get() = walk.walkTabMap
    val walkSharePngBtn: String get() = walk.walkSharePngBtn
    val walkSharePdfBtn: String get() = walk.walkSharePdfBtn
    val walkGeneratingRecap: String get() = walk.walkGeneratingRecap
    val walkPauseStopBadge: String get() = walk.walkPauseStopBadge
    val walkMovingLabel: String get() = walk.walkMovingLabel
    val walkHaltLabel: String get() = walk.walkHaltLabel
    val walkTransitLabel: String get() = walk.walkTransitLabel
    val walkFarthestLabel: String get() = walk.walkFarthestLabel
    val walkLongestHaltLabel: String get() = walk.walkLongestHaltLabel
    val walkTotalHaltLabel: String get() = walk.walkTotalHaltLabel
    val walkStartToEndLabel: String get() = walk.walkStartToEndLabel
    val walkRefreshPosterBtn: String get() = walk.walkRefreshPosterBtn
    val walkShareFailedMsg: String get() = walk.walkShareFailedMsg
    val walkRecapPosterHint: String get() = walk.walkRecapPosterHint
    val walkTimelineTitle: String get() = walk.walkTimelineTitle
    val walkRecapReadyMsg: String get() = walk.walkRecapReadyMsg
    val walkPdfMissingNote: String get() = walk.walkPdfMissingNote
    val walkDistrictsPassedLabel: String get() = walk.walkDistrictsPassedLabel
}

fun stringsFor(language: AppLanguage): AppStrings {
    return if (language == AppLanguage.BANGLA) BanglaStrings else EnglishStrings
}

fun AppStrings.themeName(themeId: AppThemeId): String = when (themeId) {
    AppThemeId.ALABASTER -> alabasterLight
    AppThemeId.OBSIDIAN -> obsidianDark
    AppThemeId.MIDNIGHT_FIELD -> midnightFieldTheme
    AppThemeId.SAGE_BOTANICAL -> sageBotanicalTheme
    AppThemeId.SEPIA_PARCHMENT -> sepiaParchmentTheme
}

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
