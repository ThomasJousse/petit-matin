package com.petitmatin.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.timer.TimerSessionState
import com.petitmatin.app.ui.components.CoconMascot
import com.petitmatin.app.ui.components.EmojiPickerField
import com.petitmatin.app.ui.components.ManualCompletionBottomSheet
import com.petitmatin.app.ui.components.SunMood
import com.petitmatin.app.update.AvailableUpdate
import com.petitmatin.app.update.UpdateState
import com.petitmatin.app.util.SessionDatePolicy
import com.petitmatin.app.util.SunTimesCalculator
import com.petitmatin.app.util.TimeFormatters
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime

@Composable
fun HomeScreen(
    routines: List<RoutineWithActions>,
    completedTodayRoutineIds: Set<Long>,
    activeTimer: TimerSessionState,
    updateState: UpdateState,
    updateBannerDismissed: Boolean,
    onStartUpdate: (AvailableUpdate) -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onRetryUpdate: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onStartRoutine: (RoutineWithActions) -> Unit,
    onRecordManualCompletion: suspend (
        routine: RoutineWithActions,
        date: LocalDate,
        skippedActionIds: Set<Long>,
        skippedSubActionIds: Set<Long>,
        mood: SessionMood?,
        note: String?,
    ) -> Unit,
    onResumeActiveRoutine: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onCreateRoutine: (name: String, emoji: String, moment: RoutineMoment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var manualCompletionTarget by remember { mutableStateOf<RoutineWithActions?>(null) }

    val currentDateTime = remember(nowMillis) { LocalDateTime.now() }
    val currentHour = currentDateTime.hour
    val isLateNight = remember(currentDateTime) { SessionDatePolicy.isLateNightWindow(currentDateTime) }
    val isAfterSunset = remember(nowMillis) { SunTimesCalculator.isMoonTime(ZonedDateTime.now()) }
    val currentMoment = remember(currentHour, isAfterSunset) {
        when {
            currentHour in 5..11 -> RoutineMoment.MORNING
            isAfterSunset -> RoutineMoment.EVENING
            else -> RoutineMoment.DAY
        }
    }

    // Smart featured routine: match current time of day first, then fallback to default
    val featuredRoutine = remember(routines, currentMoment) {
        val matchingMoment = routines.filter { it.routine.routineMoment == currentMoment }
        matchingMoment.firstOrNull { it.routine.isDefault }
            ?: matchingMoment.firstOrNull()
            ?: routines.firstOrNull { it.routine.isDefault }
            ?: routines.firstOrNull()
    }
    val otherRoutines = routines.filter { it.routine.id != featuredRoutine?.routine?.id }

    val (greeting, subtitle) = remember(currentHour, isAfterSunset) {
        when {
            currentHour in 5..11 -> "Bonjour tout en douceur" to "Un moment calme pour bien démarrer ?"
            isAfterSunset -> "Douce soirée" to "Prête à entrer dans ton cocon du soir ?"
            else -> "Belle journée à toi" to "Envie d'une petite parenthèse à ton rythme ?"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Warm header with dynamic Sun / Moon mascot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CoconMascot(mood = SunMood.CHEERFUL, isEvening = isAfterSunset, size = 72.dp)
            }
        }

        // Gentle update banner: tapping launches download/install directly without navigating to Settings
        val bannerUpdate = when (updateState) {
            is UpdateState.Available -> updateState.update
            is UpdateState.Downloading -> updateState.update
            is UpdateState.ReadyToInstall -> updateState.update
            is UpdateState.Error -> updateState.failedUpdate
            else -> null
        }
        val forceShowBanner = updateState is UpdateState.Downloading ||
            updateState is UpdateState.ReadyToInstall ||
            (updateState is UpdateState.Error && updateState.failedUpdate != null)
        if (bannerUpdate != null && (!updateBannerDismissed || forceShowBanner)) {
            item {
                val isError = updateState is UpdateState.Error
                val bannerTitle = when (updateState) {
                    is UpdateState.Downloading -> "Téléchargement de v${bannerUpdate.versionName}…"
                    is UpdateState.ReadyToInstall -> "Mise à jour v${bannerUpdate.versionName} prête"
                    is UpdateState.Error -> "Téléchargement interrompu (v${bannerUpdate.versionName})"
                    else -> "Mise à jour v${bannerUpdate.versionName} disponible"
                }
                val updateSubtitle = when (updateState) {
                    is UpdateState.Downloading -> {
                        val pct = updateState.progress?.let { " ${(it * 100).toInt()} %" } ?: ""
                        "Téléchargement en cours…$pct"
                    }
                    is UpdateState.ReadyToInstall -> if (updateState.needsInstallPermission) {
                        "Autorise l'installation puis touche ici"
                    } else {
                        "Téléchargée • Touche pour installer"
                    }
                    is UpdateState.Error -> "Touche ici pour réessayer"
                    else -> "Touche ici pour télécharger et installer"
                }
                val containerColor = if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val contentColor = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                val borderColor = if (isError) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                }
                Surface(
                    onClick = {
                        when (updateState) {
                            is UpdateState.Available -> onStartUpdate(updateState.update)
                            is UpdateState.ReadyToInstall -> onInstallReadyUpdate()
                            is UpdateState.Error -> onRetryUpdate()
                            else -> Unit
                        }
                    },
                    enabled = updateState !is UpdateState.Downloading,
                    shape = RoundedCornerShape(20.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isError) "⚠️" else "✨",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bannerTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor,
                                )
                                Text(
                                    text = updateSubtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor.copy(alpha = 0.85f),
                                )
                            }
                            if (updateState is UpdateState.Available) {
                                IconButton(onClick = onDismissUpdateBanner) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Masquer",
                                        modifier = Modifier.size(18.dp),
                                        tint = contentColor,
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                        }
                        if (updateState is UpdateState.Downloading) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val progressMod = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .height(6.dp)
                            if (updateState.progress != null) {
                                LinearProgressIndicator(
                                    progress = { updateState.progress },
                                    modifier = progressMod,
                                    strokeCap = StrokeCap.Round,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = progressMod,
                                    strokeCap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active routine banner if running in background
        if (activeTimer.isActive) {
            item {
                Surface(
                    onClick = onResumeActiveRoutine,
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = activeTimer.currentStep?.emoji ?: activeTimer.routineEmoji,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Routine en cours • ${activeTimer.routineName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "${activeTimer.currentStep?.title.orEmpty()} (${TimeFormatters.formatCountdown(activeTimer.remainingSeconds)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "Ouvrir",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        // Featured routine hero card
        if (featuredRoutine != null) {
            item {
                val badgeLabel = when {
                    featuredRoutine.routine.routineMoment == currentMoment -> when (currentMoment) {
                        RoutineMoment.MORNING -> "☀️ Pour ce matin"
                        RoutineMoment.DAY -> "🌤️ Pour la journée"
                        RoutineMoment.EVENING -> "🌙 Pour ce soir"
                        RoutineMoment.ANYTIME -> "⭐ Routine favorite"
                    }
                    featuredRoutine.routine.isDefault -> "⭐ Routine favorite"
                    else -> "${featuredRoutine.routine.routineMoment.emoji} ${featuredRoutine.routine.routineMoment.label}"
                }
                val featuredDoneLabel = if (featuredRoutine.routine.id in completedTodayRoutineIds) {
                    if (isLateNight && featuredRoutine.routine.routineMoment == RoutineMoment.EVENING) {
                        "Faite ce soir"
                    } else {
                        "Faite aujourd'hui"
                    }
                } else {
                    null
                }
                FeaturedRoutineHeroCard(
                    routineWithActions = featuredRoutine,
                    badgeLabel = badgeLabel,
                    nowMillis = nowMillis,
                    completedBadgeLabel = featuredDoneLabel,
                    onStart = { onStartRoutine(featuredRoutine) },
                    onMarkAlreadyDone = { manualCompletionTarget = featuredRoutine },
                    onEdit = { onEditRoutine(featuredRoutine.routine.id) },
                )
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Aucune routine pour l'instant",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Crée ta première routine (matin, soir, sport, rangement…) en choisissant quelques actions simples.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Créer une routine")
                        }
                    }
                }
            }
        }

        // Other routines section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Mes autres routines",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nouvelle")
                }
            }
        }

        if (otherRoutines.isEmpty()) {
            item {
                Surface(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🌙", style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ajouter une autre routine",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Ex. Soirée calme, Sport, Rangement express, Week-end…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            items(otherRoutines, key = { it.routine.id }) { item ->
                val doneLabel = if (item.routine.id in completedTodayRoutineIds) {
                    if (isLateNight && item.routine.routineMoment == RoutineMoment.EVENING) {
                        "Faite ce soir"
                    } else {
                        "Faite aujourd'hui"
                    }
                } else {
                    null
                }
                CompactRoutineCard(
                    routineWithActions = item,
                    nowMillis = nowMillis,
                    completedBadgeLabel = doneLabel,
                    onStart = { onStartRoutine(item) },
                    onMarkAlreadyDone = { manualCompletionTarget = item },
                    onEdit = { onEditRoutine(item.routine.id) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showCreateDialog) {
        CreateRoutineDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, emoji, moment ->
                showCreateDialog = false
                onCreateRoutine(name, emoji, moment)
            },
        )
    }

    manualCompletionTarget?.let { target ->
        val sheetNow = remember(target.routine.id) { LocalDateTime.now() }
        val sheetLateNight = remember(sheetNow) { SessionDatePolicy.isLateNightWindow(sheetNow) }
        val sheetDefaultDate = remember(target.routine.id, sheetNow) {
            SessionDatePolicy.defaultCompletionDate(target.routine.routineMoment, sheetNow)
        }
        ManualCompletionBottomSheet(
            routines = listOf(target),
            initialRoutineId = target.routine.id,
            date = sheetDefaultDate,
            allowRoutineSelection = false,
            allowLateNightDateSwitch = sheetLateNight,
            lateNightCalendarDate = sheetNow.toLocalDate(),
            onDismiss = { manualCompletionTarget = null },
            onConfirm = { routine, chosenDate, skippedActions, skippedSubs, mood, note ->
                onRecordManualCompletion(routine, chosenDate, skippedActions, skippedSubs, mood, note)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedRoutineHeroCard(
    routineWithActions: RoutineWithActions,
    badgeLabel: String,
    nowMillis: Long,
    completedBadgeLabel: String?,
    onStart: () -> Unit,
    onMarkAlreadyDone: () -> Unit,
    onEdit: () -> Unit,
) {
    val routine = routineWithActions.routine
    val enabledActions = routineWithActions.enabledActions
    val totalSeconds = routineWithActions.totalEnabledDurationSeconds
    val estimatedEnd = TimeFormatters.formatEstimatedEndTime(nowMillis, totalSeconds)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = routine.emoji, style = MaterialTheme.typography.headlineMedium)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = routine.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                FilledTonalIconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Modifier la routine",
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfoChip(
                    icon = { Icon(Icons.Rounded.Schedule, null, Modifier.size(15.dp)) },
                    text = if (enabledActions.isEmpty()) {
                        "Aucune action"
                    } else {
                        "${enabledActions.size} étapes • ${TimeFormatters.formatDurationShort(totalSeconds)}"
                    },
                )
                if (enabledActions.isNotEmpty()) {
                    InfoChip(
                        text = "Fin estimée $estimatedEnd",
                        highlighted = true,
                    )
                }
                if (completedBadgeLabel != null) {
                    InfoChip(
                        icon = { Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) },
                        text = completedBadgeLabel,
                        highlighted = true,
                    )
                }
            }

            if (routine.reminderEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Rappel à ${TimeFormatters.formatClockTime(routine.reminderHour, routine.reminderMinute)} • ${TimeFormatters.formatDaysMask(routine.reminderDaysMask)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (enabledActions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    enabledActions.take(4).forEach { action ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = action.emoji, style = MaterialTheme.typography.bodyLarge)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = TimeFormatters.formatDurationShort(action.durationSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (enabledActions.size > 4) {
                        val extra = enabledActions.size - 4
                        Text(
                            text = if (extra == 1) "+ 1 autre étape…" else "+ $extra autres étapes…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (enabledActions.isNotEmpty()) {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Commencer ma routine",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextButton(onClick = onMarkAlreadyDone) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Déjà faite",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter des actions")
                }
            }
        }
    }
}

@Composable
private fun CompactRoutineCard(
    routineWithActions: RoutineWithActions,
    nowMillis: Long,
    completedBadgeLabel: String?,
    onStart: () -> Unit,
    onMarkAlreadyDone: () -> Unit,
    onEdit: () -> Unit,
) {
    val routine = routineWithActions.routine
    val enabledCount = routineWithActions.enabledActions.size
    val totalSeconds = routineWithActions.totalEnabledDurationSeconds
    val moment = routine.routineMoment

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (enabledCount > 0) 6.dp else 14.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = routine.emoji, style = MaterialTheme.typography.titleLarge)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = routine.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (moment != RoutineMoment.ANYTIME) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = moment.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val subtitle = if (enabledCount == 0) {
                        "Aucune action — touche pour éditer"
                    } else {
                        "$enabledCount étapes • ${TimeFormatters.formatDurationShort(totalSeconds)} • Fin ${TimeFormatters.formatEstimatedEndTime(nowMillis, totalSeconds)}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (enabledCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalIconButton(onClick = onStart) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Lancer ${routine.name}",
                        )
                    }
                }
            }

            if (enabledCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (completedBadgeLabel != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = completedBadgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    TextButton(
                        onClick = onMarkAlreadyDone,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Déjà faite",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoChip(
    text: String,
    highlighted: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                icon()
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateRoutineDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, emoji: String, moment: RoutineMoment) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("✨") }
    var selectedMoment by remember { mutableStateOf(RoutineMoment.ANYTIME) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom (ex. Soirée calme, Sport)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )
                Text(
                    text = "Moment de la journée",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RoutineMoment.entries.forEach { moment ->
                        FilterChip(
                            selected = selectedMoment == moment,
                            onClick = { selectedMoment = moment },
                            label = { Text("${moment.emoji} ${moment.label}") },
                        )
                    }
                }
                EmojiPickerField(
                    selectedEmoji = selectedEmoji,
                    label = "Icône de la routine",
                    onEmojiSelected = { selectedEmoji = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.ifBlank { "Ma routine" }, selectedEmoji, selectedMoment) },
            ) {
                Text("Créer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )
}
