package com.petitmatin.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.petitmatin.app.PetitMatinApplication
import com.petitmatin.app.data.preferences.UserPreferences
import com.petitmatin.app.history.DurationSuggestion
import com.petitmatin.app.history.DurationSuggestionAnalyzer
import com.petitmatin.app.timer.StepStatus
import com.petitmatin.app.ui.components.UpdatePromptDialog
import com.petitmatin.app.ui.screens.ActionLibraryScreen
import com.petitmatin.app.ui.screens.HabitsScreen
import com.petitmatin.app.ui.screens.HistoryScreen
import com.petitmatin.app.ui.screens.HomeScreen
import com.petitmatin.app.ui.screens.OnboardingScreen
import com.petitmatin.app.ui.screens.RoutineEditorScreen
import com.petitmatin.app.ui.screens.RoutinePlayerScreen
import com.petitmatin.app.ui.screens.SettingsScreen
import com.petitmatin.app.ui.theme.PetitMatinTheme
import com.petitmatin.app.update.UpdatePromptPolicy
import com.petitmatin.app.update.UpdateState
import com.petitmatin.app.util.SessionDatePolicy
import com.petitmatin.app.util.SunTimesCalculator
import com.petitmatin.app.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val HABITS = "habits"
    const val SETTINGS = "settings"
    const val ACTION_LIBRARY = "action_library"
    const val PLAYER = "player"
    const val EDITOR = "editor/{routineId}"
    fun editor(routineId: Long) = "editor/$routineId"
}

@Composable
fun PetitMatinApp(
    app: PetitMatinApplication,
    pendingOpenTimer: Boolean,
    pendingStartRoutineId: Long?,
    onConsumedPendingNavigation: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefsState by app.preferencesRepository.preferences.collectAsStateWithLifecycle(initialValue = null)
    val routinesFlow = remember { app.routineRepository.observeRoutines() }
    val customActionsFlow = remember { app.routineRepository.observeCustomActions() }
    val allLogsFlow = remember { app.routineRepository.observeAllLogsWithSteps() }
    val routines by routinesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val customActions by customActionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val allLogs by allLogsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val timerState by app.timerController.state.collectAsStateWithLifecycle()
    val updateState by app.appUpdateManager.state.collectAsStateWithLifecycle()
    val updateBannerDismissed by app.appUpdateManager.bannerDismissed.collectAsStateWithLifecycle()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {},
    )

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val prefs = prefsState ?: UserPreferences()

    PetitMatinTheme(
        themeMode = prefs.themeMode,
        colorPalette = prefs.colorPalette,
    ) {
        if (prefsState == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            )
            return@PetitMatinTheme
        }

        if (!prefs.onboardingDone) {
            OnboardingScreen(
                onComplete = { selectedActions ->
                    scope.launch {
                        app.routineRepository.seedFromOnboarding(selectedActions)
                        app.preferencesRepository.setOnboardingDone(true)
                    }
                },
                onSkip = {
                    scope.launch {
                        app.routineRepository.seedFromOnboarding(emptyList())
                        app.preferencesRepository.setOnboardingDone(true)
                    }
                },
            )
            return@PetitMatinTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val lifecycleOwner = LocalLifecycleOwner.current

        var showUpdateDialog by remember { mutableStateOf(false) }
        var promptedTagInSession by remember { mutableStateOf<String?>(null) }
        var isMoonTime by remember { mutableStateOf(SunTimesCalculator.isMoonTime()) }
        var currentDateTime by remember { mutableStateOf(LocalDateTime.now()) }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    app.appUpdateManager.onAppResumed()
                    isMoonTime = SunTimesCalculator.isMoonTime()
                    currentDateTime = LocalDateTime.now()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(lifecycleOwner) {
            while (true) {
                delay(2 * 60 * 1000L)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    app.appUpdateManager.checkQuietlyIfDue()
                }
            }
        }

        LaunchedEffect(Unit) {
            app.routineRepository.ensureBuiltInLibrarySeeded()
            if (!prefs.customActionsBackfilled) {
                app.routineRepository.backfillExistingCustomActionsIfNeeded()
                app.preferencesRepository.setCustomActionsBackfilled(true)
            }
        }

        LaunchedEffect(updateState, prefs.lastPromptedUpdateTag, timerState.isActive, currentRoute) {
            val isRoutineBusy = timerState.isActive || currentRoute == Routes.PLAYER
            if (
                UpdatePromptPolicy.shouldShowAutoPrompt(
                    state = updateState,
                    lastPromptedTag = prefs.lastPromptedUpdateTag,
                    isRoutineActive = isRoutineBusy,
                )
            ) {
                val tag = (updateState as UpdateState.Available).update.tagName
                if (promptedTagInSession != tag) {
                    promptedTagInSession = tag
                    showUpdateDialog = true
                }
            }
        }

        // Handle deep-links from persistent timer notification or scheduled morning reminder
        LaunchedEffect(pendingOpenTimer, pendingStartRoutineId, routines) {
            if (pendingOpenTimer) {
                if (timerState.isActive || timerState.status == StepStatus.COMPLETED) {
                    navController.navigate(Routes.PLAYER) {
                        launchSingleTop = true
                    }
                }
                onConsumedPendingNavigation()
            } else if (pendingStartRoutineId != null && pendingStartRoutineId > 0L && routines.isNotEmpty()) {
                if (timerState.isActive) {
                    // Don't clobber an already running routine; bring user back to it
                    navController.navigate(Routes.PLAYER) {
                        launchSingleTop = true
                    }
                } else {
                    val target = routines.firstOrNull { it.routine.id == pendingStartRoutineId }
                    if (target != null && target.enabledActions.isNotEmpty()) {
                        requestNotificationPermissionIfNeeded()
                        app.timerController.startRoutine(target)
                        navController.navigate(Routes.PLAYER) {
                            launchSingleTop = true
                        }
                    }
                }
                onConsumedPendingNavigation()
            }
        }

        val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.HISTORY, Routes.HABITS, Routes.SETTINGS)
        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(Unit) {
            while (true) {
                delay(60_000L)
                isMoonTime = SunTimesCalculator.isMoonTime()
                currentDateTime = LocalDateTime.now()
            }
        }

        val completedDatesByRoutineId = remember(allLogs) {
            allLogs.groupBy(
                keySelector = { it.log.routineId },
                valueTransform = { it.log.completedDate },
            ).mapValues { (_, dates) -> dates.toSet() }
        }
        val completedTodayRoutineIds = remember(routines, completedDatesByRoutineId, currentDateTime) {
            routines
                .filter { rwa ->
                    SessionDatePolicy.isCompletedForActiveCycle(
                        routineId = rwa.routine.id,
                        moment = rwa.routine.routineMoment,
                        completedDatesByRoutineId = completedDatesByRoutineId,
                        now = currentDateTime,
                    )
                }
                .map { it.routine.id }
                .toSet()
        }

        val applyDurationSuggestion: (DurationSuggestion) -> Unit = { suggestion ->
            val targetRoutine = routines.firstOrNull { it.routine.id == suggestion.routineId }
            val targetAction = targetRoutine?.sortedActions?.firstOrNull { it.id == suggestion.actionId }
            if (targetAction != null) {
                scope.launch {
                    app.routineRepository.updateAction(
                        targetAction.copy(durationSeconds = suggestion.suggestedDurationSeconds),
                    )
                    app.preferencesRepository.clearDismissedDurationSuggestion(
                        routineId = suggestion.routineId,
                        actionTitle = suggestion.actionTitle,
                    )
                    val formatted = TimeFormatters.formatDurationShort(suggestion.suggestedDurationSeconds)
                    snackbarHostState.showSnackbar(
                        "${suggestion.actionEmoji} ${suggestion.actionTitle} ajustée à $formatted ✨",
                    )
                }
            }
        }

        val dismissDurationSuggestion: (DurationSuggestion) -> Unit = { suggestion ->
            scope.launch {
                app.preferencesRepository.dismissDurationSuggestion(suggestion)
            }
        }

        val pruneRemovedPriorityHabits: suspend () -> Unit = {
            val activeKeys = app.routineRepository.getActiveHabitKeys()
            app.preferencesRepository.retainOnlyPriorityHabits(activeKeys)
        }

        val setRemindersPaused: (Boolean) -> Unit = { paused ->
            scope.launch {
                app.preferencesRepository.setRemindersPaused(paused)
                val allRoutines = app.routineRepository.getAllRoutines()
                val activeCount = allRoutines.count { it.reminderEnabled }
                if (!paused && activeCount > 0) {
                    requestNotificationPermissionIfNeeded()
                }
                app.reminderScheduler.syncAllRoutines(
                    routines = allRoutines,
                    remindersPaused = paused,
                )
                val message = when {
                    paused -> "Mode pause / vacances activé — tes rappels sont suspendus 🏖️"
                    activeCount > 0 ->
                        "Rappels réactivés ($activeCount rappel${if (activeCount > 1) "s" else ""} replanifié${if (activeCount > 1) "s" else ""}) ✨"
                    else -> "Mode pause / vacances désactivé ✨"
                }
                snackbarHostState.showSnackbar(message)
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NavigationBarItem(
                            selected = currentRoute == Routes.HOME,
                            onClick = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isMoonTime) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny,
                                    contentDescription = null,
                                )
                            },
                            label = { Text("Routines") },
                        )
                        val hasUpdateNotice = UpdatePromptPolicy.shouldPrioritizeInSettings(updateState)
                        NavigationBarItem(
                            selected = currentRoute == Routes.HISTORY,
                            onClick = {
                                navController.navigate(Routes.HISTORY) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                            label = { Text("Historique") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.HABITS,
                            onClick = {
                                navController.navigate(Routes.HABITS) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.AutoGraph, contentDescription = null) },
                            label = { Text("Habitudes") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.SETTINGS,
                            onClick = {
                                navController.navigate(Routes.SETTINGS) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (hasUpdateNotice) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null)
                                }
                            },
                            label = { Text("Réglages") },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier,
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        routines = routines,
                        completedTodayRoutineIds = completedTodayRoutineIds,
                        activeTimer = timerState,
                        updateState = updateState,
                        updateBannerDismissed = updateBannerDismissed,
                        onStartUpdate = { update ->
                            scope.launch {
                                app.preferencesRepository.setLastPromptedUpdateTag(update.tagName)
                            }
                            app.appUpdateManager.downloadAndInstall(update)
                        },
                        onInstallReadyUpdate = { app.appUpdateManager.retryInstallIfReady() },
                        onRetryUpdate = { app.appUpdateManager.retryFailedDownloadOrCheck() },
                        onDismissUpdateBanner = { app.appUpdateManager.dismissHomeBanner() },
                        onStartRoutine = { routineWithActions ->
                            requestNotificationPermissionIfNeeded()
                            app.timerController.startRoutine(routineWithActions)
                            navController.navigate(Routes.PLAYER) {
                                launchSingleTop = true
                            }
                        },
                        onRecordManualCompletion = { routine, chosenDate, skippedActionIds, skippedSubActionIds, mood, note ->
                            val today = LocalDate.now()
                            val savedId = app.routineRepository.recordManualCompletion(
                                routineWithActions = routine,
                                date = chosenDate,
                                skippedActionIds = skippedActionIds,
                                skippedSubActionIds = skippedSubActionIds,
                                mood = mood,
                                note = note,
                                today = today,
                                preserveActualTimestamp = true,
                            )
                            if (savedId != null) {
                                val dateLabel = when (chosenDate) {
                                    today -> "pour aujourd'hui"
                                    today.minusDays(1) -> "pour hier soir"
                                    else -> "pour le ${chosenDate.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE))}"
                                }
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "${routine.routine.emoji} ${routine.routine.name} enregistrée $dateLabel ✨",
                                    )
                                }
                            }
                        },
                        onResumeActiveRoutine = {
                            navController.navigate(Routes.PLAYER) {
                                launchSingleTop = true
                            }
                        },
                        onEditRoutine = { routineId ->
                            navController.navigate(Routes.editor(routineId))
                        },
                        onCreateRoutine = { name, emoji, moment ->
                            scope.launch {
                                val newId = app.routineRepository.createRoutine(name, emoji, moment)
                                navController.navigate(Routes.editor(newId))
                            }
                        },
                    )
                }

                composable(Routes.HISTORY) {
                    HistoryScreen(
                        allLogs = allLogs,
                        routines = routines,
                        onToggleStepSkipped = { step ->
                            scope.launch { app.routineRepository.toggleHistoryStepSkipped(step) }
                        },
                        onDeleteLog = { logId ->
                            scope.launch { app.routineRepository.deleteCompletionLog(logId) }
                        },
                        onUpdateSessionCheckIn = { logId, mood, note ->
                            app.routineRepository.updateCompletionCheckIn(
                                logId = logId,
                                mood = mood,
                                note = note,
                            )
                        },
                        onMoveLogToDate = { logWithSteps, newDate ->
                            val moved = app.routineRepository.updateCompletionDate(
                                logId = logWithSteps.log.id,
                                newDate = newDate,
                            )
                            if (moved) {
                                val formatted = newDate.format(
                                    DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE),
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "${logWithSteps.log.routineEmoji} ${logWithSteps.log.routineName} déplacée au $formatted ✨",
                                    )
                                }
                            }
                            moved
                        },
                        onRecordManualCompletion = { routine, date, skippedActionIds, skippedSubActionIds, mood, note ->
                            val savedId = app.routineRepository.recordManualCompletion(
                                routineWithActions = routine,
                                date = date,
                                skippedActionIds = skippedActionIds,
                                skippedSubActionIds = skippedSubActionIds,
                                mood = mood,
                                note = note,
                            )
                            if (savedId != null) {
                                val dateLabel = if (date == LocalDate.now()) {
                                    "pour aujourd'hui"
                                } else {
                                    "pour le ${date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE))}"
                                }
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "${routine.routine.emoji} ${routine.routine.name} enregistrée $dateLabel ✨",
                                    )
                                }
                            }
                        },
                    )
                }

                composable(Routes.HABITS) {
                    HabitsScreen(
                        allLogs = allLogs,
                        routines = routines,
                        libraryActions = customActions,
                        priorityHabits = prefs.priorityHabits,
                        onTogglePriorityHabit = { title ->
                            scope.launch { app.preferencesRepository.togglePriorityHabit(title) }
                        },
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        preferences = prefs,
                        updateState = updateState,
                        libraryActionsCount = customActions.size,
                        activeRemindersCount = routines.count { it.routine.reminderEnabled },
                        isRoutineTimerActive = timerState.isActive,
                        onOpenActionLibrary = {
                            navController.navigate(Routes.ACTION_LIBRARY)
                        },
                        onSetRemindersPaused = setRemindersPaused,
                        onSetAutoAdvance = { enabled ->
                            scope.launch { app.preferencesRepository.setAutoAdvance(enabled) }
                        },
                        onSetKeepScreenOn = { enabled ->
                            scope.launch { app.preferencesRepository.setKeepScreenOn(enabled) }
                        },
                        onSetChimeSound = { sound ->
                            scope.launch { app.preferencesRepository.setChimeSound(sound) }
                        },
                        onPreviewChime = { sound ->
                            app.chimePlayer.play(sound, isPreview = true)
                        },
                        onSetThemeMode = { mode ->
                            scope.launch { app.preferencesRepository.setThemeMode(mode) }
                        },
                        onSetColorPalette = { palette ->
                            scope.launch { app.preferencesRepository.setColorPalette(palette) }
                        },
                        onExportBackup = { uri ->
                            app.backupManager.exportToUri(uri)
                        },
                        onReadBackupForPreview = { uri ->
                            app.backupManager.readAndValidateFromUri(uri)
                        },
                        onConfirmRestoreBackup = { document ->
                            if (!document.preferences.remindersPaused && document.routines.any { it.reminderEnabled }) {
                                requestNotificationPermissionIfNeeded()
                            }
                            app.backupManager.restoreBackup(document)
                        },
                        onCheckForUpdates = { app.appUpdateManager.checkForUpdates() },
                        onDownloadUpdate = { update ->
                            scope.launch {
                                app.preferencesRepository.setLastPromptedUpdateTag(update.tagName)
                            }
                            app.appUpdateManager.downloadAndInstall(update)
                        },
                        onInstallReadyUpdate = { app.appUpdateManager.retryInstallIfReady() },
                        onRetryUpdate = { app.appUpdateManager.retryFailedDownloadOrCheck() },
                        onSubmitFeedback = { category, message ->
                            app.feedbackClient.sendFeedback(category, message)
                        },
                    )
                }

                composable(Routes.ACTION_LIBRARY) {
                    ActionLibraryScreen(
                        libraryActions = customActions,
                        onBack = { navController.popBackStack() },
                        onCreateAction = { title, emoji, seconds, note, category ->
                            scope.launch {
                                app.routineRepository.saveCustomActionToCatalog(
                                    title = title,
                                    emoji = emoji,
                                    defaultDurationSeconds = seconds,
                                    note = note,
                                    category = category,
                                )
                            }
                        },
                        onUpdateActionAndSync = { original, title, emoji, seconds, note, category ->
                            scope.launch {
                                app.routineRepository.updateCustomActionAndSync(
                                    original = original,
                                    newTitle = title,
                                    newEmoji = emoji,
                                    newDefaultDurationSeconds = seconds,
                                    newNote = note,
                                    newCategory = category,
                                )
                                app.preferencesRepository.renamePriorityHabit(original.title, title)
                                app.preferencesRepository.renameDismissedDurationSuggestion(original.title, title)
                            }
                        },
                        onDeleteAction = { item ->
                            scope.launch {
                                app.routineRepository.deleteCustomActionFromCatalog(item)
                                pruneRemovedPriorityHabits()
                            }
                        },
                    )
                }

                composable(
                    route = Routes.EDITOR,
                    arguments = listOf(navArgument("routineId") { type = NavType.LongType }),
                ) { entry ->
                    val routineId = entry.arguments?.getLong("routineId") ?: return@composable
                    val routineFlow = remember(routineId) { app.routineRepository.observeRoutine(routineId) }
                    val initialRoutine = remember(routineId) { routines.firstOrNull { it.routine.id == routineId } }
                    val routineWithActions by routineFlow
                        .collectAsStateWithLifecycle(initialValue = initialRoutine)
                    val editorDurationSuggestions = remember(
                        routineWithActions,
                        allLogs,
                        prefs.dismissedDurationSuggestions,
                    ) {
                        routineWithActions?.let { rwa ->
                            DurationSuggestionAnalyzer.analyzeRoutine(
                                routineWithActions = rwa,
                                allLogs = allLogs,
                                dismissedSuggestions = prefs.dismissedDurationSuggestions,
                            )
                        }.orEmpty()
                    }

                    RoutineEditorScreen(
                        routineWithActions = routineWithActions,
                        customActions = customActions,
                        durationSuggestions = editorDurationSuggestions,
                        remindersPaused = prefs.remindersPaused,
                        canDeleteRoutine = routines.size > 1,
                        onBack = { navController.popBackStack() },
                        onResumeReminders = { setRemindersPaused(false) },
                        onUpdateRoutine = { updated ->
                            scope.launch {
                                app.routineRepository.updateRoutine(updated)
                                val isPaused = app.preferencesRepository.preferences.first().remindersPaused
                                app.reminderScheduler.scheduleForRoutine(
                                    routine = updated,
                                    remindersPaused = isPaused,
                                )
                            }
                        },
                        onSetDefault = { id ->
                            scope.launch { app.routineRepository.setDefaultRoutine(id) }
                        },
                        onDeleteRoutine = { routine ->
                            scope.launch {
                                app.reminderScheduler.cancelForRoutine(routine.id)
                                app.routineRepository.deleteRoutine(routine)
                                pruneRemovedPriorityHabits()
                                navController.popBackStack()
                            }
                        },
                        onStartRoutine = { rwa ->
                            requestNotificationPermissionIfNeeded()
                            app.timerController.startRoutine(rwa)
                            navController.navigate(Routes.PLAYER) {
                                launchSingleTop = true
                            }
                        },
                        onAddAction = { title, emoji, seconds, note, subActions ->
                            scope.launch {
                                app.routineRepository.addAction(routineId, title, emoji, seconds, note, subActions)
                            }
                        },
                        onSaveCustomActionToCatalog = { title, emoji, seconds, note, category ->
                            scope.launch {
                                app.routineRepository.saveCustomActionToCatalog(
                                    title = title,
                                    emoji = emoji,
                                    defaultDurationSeconds = seconds,
                                    note = note,
                                    category = category,
                                )
                            }
                        },
                        onUpdateCustomActionAndSync = { original, title, emoji, seconds, note, category ->
                            scope.launch {
                                app.routineRepository.updateCustomActionAndSync(
                                    original = original,
                                    newTitle = title,
                                    newEmoji = emoji,
                                    newDefaultDurationSeconds = seconds,
                                    newNote = note,
                                    newCategory = category,
                                )
                                app.preferencesRepository.renamePriorityHabit(original.title, title)
                                app.preferencesRepository.renameDismissedDurationSuggestion(original.title, title)
                            }
                        },
                        onDeleteCustomActionFromCatalog = { action ->
                            scope.launch {
                                app.routineRepository.deleteCustomActionFromCatalog(action)
                                pruneRemovedPriorityHabits()
                            }
                        },
                        onUpdateAction = { updated ->
                            scope.launch { app.routineRepository.updateAction(updated) }
                        },
                        onUpdateActionWithSubActions = { updated, subActions ->
                            scope.launch {
                                app.routineRepository.updateActionWithSubActions(updated, subActions)
                                pruneRemovedPriorityHabits()
                            }
                        },
                        onDeleteAction = { action ->
                            scope.launch {
                                app.routineRepository.deleteAction(action)
                                pruneRemovedPriorityHabits()
                            }
                        },
                        onReorderActions = { reordered ->
                            scope.launch { app.routineRepository.reorderActions(reordered) }
                        },
                        onApplyDurationSuggestion = applyDurationSuggestion,
                        onDismissDurationSuggestion = dismissDurationSuggestion,
                        onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
                    )
                }

                composable(Routes.PLAYER) {
                    val completedRoutine = remember(routines, timerState.routineId, timerState.status) {
                        if (timerState.status == StepStatus.COMPLETED) {
                            routines.firstOrNull { it.routine.id == timerState.routineId }
                        } else {
                            null
                        }
                    }
                    val playerDurationSuggestions = remember(
                        completedRoutine,
                        allLogs,
                        prefs.dismissedDurationSuggestions,
                    ) {
                        completedRoutine?.let { rwa ->
                            DurationSuggestionAnalyzer.analyzeRoutine(
                                routineWithActions = rwa,
                                allLogs = allLogs,
                                dismissedSuggestions = prefs.dismissedDurationSuggestions,
                            )
                        }.orEmpty()
                    }

                    RoutinePlayerScreen(
                        state = timerState,
                        keepScreenOn = prefs.keepScreenOn,
                        durationSuggestions = playerDurationSuggestions,
                        onTogglePause = { app.timerController.togglePause() },
                        onAddOneMinute = { app.timerController.addOneMinute() },
                        onCompleteStep = { app.timerController.completeCurrentStep() },
                        onSkipStep = { app.timerController.skipCurrentStep() },
                        onToggleSubAction = { subId -> app.timerController.toggleSubAction(subId) },
                        onQuitRoutine = {
                            app.timerController.stopAndReset()
                            navController.popBackStack()
                        },
                        onSaveCompletedCheckIn = { mood, note ->
                            app.timerController.saveCompletedCheckIn(mood, note)
                        },
                        onChangeCompletedDate = { newDate ->
                            app.timerController.updateCompletedDate(newDate)
                        },
                        onApplyDurationSuggestion = applyDurationSuggestion,
                        onDismissDurationSuggestion = dismissDurationSuggestion,
                        onDismissCompleted = { mood, note, saveCheckIn ->
                            app.timerController.dismissCompletedScreen(
                                mood = mood,
                                note = note,
                                saveCheckIn = saveCheckIn,
                            )
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        },
                        onBackToHomeKeepingRunning = {
                            navController.popBackStack()
                        },
                    )
                }
            }
        }

        if (showUpdateDialog) {
            UpdatePromptDialog(
                updateState = updateState,
                onStartDownload = { update ->
                    scope.launch {
                        app.preferencesRepository.setLastPromptedUpdateTag(update.tagName)
                    }
                    app.appUpdateManager.downloadAndInstall(update)
                },
                onInstallReady = { app.appUpdateManager.retryInstallIfReady() },
                onRetry = { app.appUpdateManager.retryFailedDownloadOrCheck() },
                onDismiss = {
                    val tagToRemember = when (val s = updateState) {
                        is UpdateState.Available -> s.update.tagName
                        is UpdateState.ReadyToInstall -> s.update.tagName
                        is UpdateState.Error -> s.failedUpdate?.tagName
                        else -> null
                    }
                    if (!tagToRemember.isNullOrBlank()) {
                        scope.launch {
                            app.preferencesRepository.setLastPromptedUpdateTag(tagToRemember)
                        }
                    }
                    showUpdateDialog = false
                },
            )
        }
    }
}
