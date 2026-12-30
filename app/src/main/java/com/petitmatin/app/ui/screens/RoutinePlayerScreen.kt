package com.petitmatin.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.history.DurationSuggestion
import com.petitmatin.app.timer.StepStatus
import com.petitmatin.app.timer.TimerSessionState
import com.petitmatin.app.ui.components.CoconMascot
import com.petitmatin.app.ui.components.DurationSuggestionsCard
import com.petitmatin.app.ui.components.SessionMoodSelector
import com.petitmatin.app.ui.components.SessionNoteField
import com.petitmatin.app.ui.components.SunMood
import com.petitmatin.app.util.SunTimesCalculator
import com.petitmatin.app.util.TimeFormatters
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RoutinePlayerScreen(
    state: TimerSessionState,
    keepScreenOn: Boolean,
    durationSuggestions: List<DurationSuggestion>,
    onTogglePause: () -> Unit,
    onAddOneMinute: () -> Unit,
    onCompleteStep: () -> Unit,
    onSkipStep: () -> Unit,
    onToggleSubAction: (Long) -> Unit,
    onQuitRoutine: () -> Unit,
    onSaveCompletedCheckIn: (SessionMood?, String?) -> Unit,
    onChangeCompletedDate: (LocalDate) -> Unit,
    onApplyDurationSuggestion: (DurationSuggestion) -> Unit,
    onDismissDurationSuggestion: (DurationSuggestion) -> Unit,
    onDismissCompleted: (mood: SessionMood?, note: String?, saveCheckIn: Boolean) -> Unit,
    onBackToHomeKeepingRunning: () -> Unit,
) {
    val context = LocalContext.current
    DisposableEffect(keepScreenOn, state.isActive) {
        val window = (context as? Activity)?.window
        if (keepScreenOn && state.isActive) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var showQuitDialog by remember { mutableStateOf(false) }
    var completedMood by remember(state.status) { mutableStateOf<SessionMood?>(null) }
    var completedNote by remember(state.status) { mutableStateOf("") }
    var hasModifiedCheckIn by remember(state.status) { mutableStateOf(false) }

    // Keep estimated end time fresh even while paused or waiting
    var clockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.status, state.remainingSeconds, state.overtimeSeconds) {
        clockMillis = System.currentTimeMillis()
        if (state.status == StepStatus.PAUSED || state.status == StepStatus.WAITING_NEXT) {
            while (true) {
                delay(10_000L)
                clockMillis = System.currentTimeMillis()
            }
        }
    }

    BackHandler(enabled = state.isActive || state.status == StepStatus.COMPLETED) {
        if (state.status == StepStatus.COMPLETED) {
            onDismissCompleted(completedMood, completedNote, hasModifiedCheckIn)
        } else {
            showQuitDialog = true
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        if (state.status == StepStatus.COMPLETED) {
            RoutineCompletedView(
                state = state,
                selectedMood = completedMood,
                note = completedNote,
                durationSuggestions = durationSuggestions,
                onSelectMood = { mood ->
                    completedMood = mood
                    hasModifiedCheckIn = true
                    onSaveCompletedCheckIn(mood, completedNote)
                },
                onNoteChange = { updated ->
                    completedNote = updated
                    hasModifiedCheckIn = true
                },
                onChangeCompletedDate = onChangeCompletedDate,
                onApplyDurationSuggestion = onApplyDurationSuggestion,
                onDismissDurationSuggestion = onDismissDurationSuggestion,
                onDone = {
                    onDismissCompleted(completedMood, completedNote, hasModifiedCheckIn)
                },
            )
        } else if (state.currentStep == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Aucune routine active")
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBackToHomeKeepingRunning) {
                        Text("Retour")
                    }
                }
            }
        } else {
            val step = state.currentStep!!
            val estimatedEnd = TimeFormatters.formatEstimatedEndTime(
                nowMillis = clockMillis,
                remainingSeconds = state.totalRemainingRoutineSeconds,
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { showQuitDialog = true }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Arrêter")
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${state.routineEmoji} ${state.routineName}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Étape ${state.currentIndex + 1} sur ${state.steps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Fin $estimatedEnd",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = {
                        if (state.steps.isEmpty()) 0f
                        else (state.currentIndex.toFloat() + state.currentStepProgress) / state.steps.size.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                )

                Spacer(modifier = Modifier.weight(1f))

                // Circular timer centerpiece
                val animatedProgress by animateFloatAsState(
                    targetValue = state.currentStepProgress,
                    animationSpec = tween(durationMillis = 450),
                    label = "ring_progress",
                )

                val ringTrackColor = MaterialTheme.colorScheme.surfaceVariant
                val ringFillColor = when (state.status) {
                    StepStatus.WAITING_NEXT -> MaterialTheme.colorScheme.secondary
                    StepStatus.PAUSED -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                val hasSubActions = step.subActions.isNotEmpty()
                val ringSize = if (hasSubActions) 206.dp else 258.dp

                Box(
                    modifier = Modifier.size(ringSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 14.dp.toPx()
                        drawArc(
                            color = ringTrackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = ringFillColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = step.emoji,
                            fontSize = 44.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (state.status == StepStatus.WAITING_NEXT) {
                                if (state.overtimeSeconds > 0) {
                                    "+${TimeFormatters.formatCountdown(state.overtimeSeconds)}"
                                } else {
                                    "00:00"
                                }
                            } else {
                                TimeFormatters.formatCountdown(state.remainingSeconds)
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (state.status == StepStatus.WAITING_NEXT) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                        )

                        val statusChip = when (state.status) {
                            StepStatus.PAUSED -> "En pause"
                            StepStatus.WAITING_NEXT -> "Temps écoulé ✨"
                            else -> null
                        }
                        if (statusChip != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = statusChip,
                                style = MaterialTheme.typography.labelLarge,
                                color = ringFillColor,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (hasSubActions) 18.dp else 28.dp))

                Text(
                    text = step.title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                if (step.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = step.note,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }

                if (hasSubActions) {
                    val haptic = LocalHapticFeedback.current
                    val checkedCount = step.subActions.count { it.isChecked }
                    Spacer(modifier = Modifier.height(14.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 176.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "À faire pendant cette étape",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "$checkedCount/${step.subActions.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            step.subActions.forEach { sub ->
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSubAction(sub.id)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sub.isChecked) {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (sub.isChecked) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = if (sub.isChecked) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(sub.emoji, style = MaterialTheme.typography.bodyLarge)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (sub.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            color = if (sub.isChecked) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Next step teaser
                state.nextStep?.let { next ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = "À suivre : ${next.emoji} ${next.title} (${TimeFormatters.formatDurationShort(next.plannedDurationSeconds)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Controls
                if (state.status == StepStatus.WAITING_NEXT) {
                    val isLast = state.nextStep == null
                    Button(
                        onClick = onCompleteStep,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLast) "Terminer ma routine ✨" else "Passer à la suite ✨",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onAddOneMinute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajouter 1 minute")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onAddOneMinute,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(25.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text("+1 min", style = MaterialTheme.typography.labelLarge)
                        }

                        FilledTonalButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp),
                            shape = RoundedCornerShape(25.dp),
                        ) {
                            Icon(
                                imageVector = if (state.status == StepStatus.PAUSED) {
                                    Icons.Rounded.PlayArrow
                                } else {
                                    Icons.Rounded.Pause
                                },
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.status == StepStatus.PAUSED) "Reprendre" else "Pause",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        OutlinedButton(
                            onClick = onSkipStep,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(25.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Passer", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onCompleteStep,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(27.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.nextStep == null) "Terminer la routine" else "C'est fait • Suivant",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showQuitDialog) {
        AlertDialog(
            onDismissRequest = { showQuitDialog = false },
            title = { Text("Quitter la routine ?") },
            text = { Text("Tu peux la laisser tourner en arrière-plan ou l'arrêter pour aujourd'hui.") },
            confirmButton = {
                Button(
                    onClick = {
                        showQuitDialog = false
                        onQuitRoutine()
                    },
                ) {
                    Text("Arrêter")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showQuitDialog = false
                            onBackToHomeKeepingRunning()
                        },
                    ) {
                        Text("Réduire")
                    }
                    TextButton(onClick = { showQuitDialog = false }) {
                        Text("Continuer")
                    }
                }
            },
        )
    }
}

@Composable
private fun RoutineCompletedView(
    state: TimerSessionState,
    selectedMood: SessionMood?,
    note: String,
    durationSuggestions: List<DurationSuggestion>,
    onSelectMood: (SessionMood?) -> Unit,
    onNoteChange: (String) -> Unit,
    onChangeCompletedDate: (LocalDate) -> Unit,
    onApplyDurationSuggestion: (DurationSuggestion) -> Unit,
    onDismissDurationSuggestion: (DurationSuggestion) -> Unit,
    onDone: () -> Unit,
) {
    var appliedAdjustmentsCount by remember(state.routineId, state.status) { mutableIntStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CoconMascot(
            mood = SunMood.CELEBRATING,
            isEvening = SunTimesCalculator.isMoonTime() || state.routineEmoji == "🌙",
            size = 120.dp,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Beau moment pris pour toi !",
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(6.dp))

        val completedDate = state.completedDate
        val calendarDate = state.completedCalendarDate
        val completionSubtitle = remember(completedDate, calendarDate) {
            if (completedDate != null && calendarDate != null && completedDate.isBefore(calendarDate)) {
                val formatted = completedDate.format(
                    DateTimeFormatter.ofPattern("EEEE d MMM", Locale.FRANCE),
                )
                "Tu viens de terminer ta routine à ton rythme. Elle a été comptée pour la soirée d'hier ($formatted)."
            } else {
                "Tu viens de terminer ta routine à ton rythme. Elle a été ajoutée en douceur dans ton historique."
            }
        }
        Text(
            text = completionSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.routineEmoji, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(state.routineName, style = MaterialTheme.typography.labelLarge)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeFormatters.formatDurationShort(state.totalElapsedSeconds.coerceAtLeast(1)),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Temps passé",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.completedStepsCount}/${state.steps.size}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Étapes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (state.completedAtLateNight && calendarDate != null && completedDate != null) {
            val yesterday = remember(calendarDate) { calendarDate.minusDays(1) }
            val shortFmt = remember { DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE) }
            val yesterdayLabel = remember(yesterday) { "Hier soir (${yesterday.format(shortFmt)})" }
            val todayLabel = remember(calendarDate) { "Aujourd'hui (${calendarDate.format(shortFmt)})" }

            Spacer(modifier = Modifier.height(14.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "🌙 Jour comptabilisé (après minuit)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = completedDate == yesterday,
                            onClick = { onChangeCompletedDate(yesterday) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text(yesterdayLabel, maxLines = 1)
                        }
                        SegmentedButton(
                            selected = completedDate == calendarDate,
                            onClick = { onChangeCompletedDate(calendarDate) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text(todayLabel, maxLines = 1)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Gentle optional check-in card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Comment te sens-tu ?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (selectedMood != null) "${selectedMood.emoji} Enregistré" else "Facultatif",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedMood != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                SessionMoodSelector(
                    selectedMood = selectedMood,
                    onSelectMood = onSelectMood,
                )

                SessionNoteField(
                    note = note,
                    onNoteChange = onNoteChange,
                )
            }
        }

        if (durationSuggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            DurationSuggestionsCard(
                suggestions = durationSuggestions,
                onApplySuggestion = { suggestion ->
                    appliedAdjustmentsCount += 1
                    onApplyDurationSuggestion(suggestion)
                },
                onDismissSuggestion = onDismissDurationSuggestion,
            )
        } else if (appliedAdjustmentsCount > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            ) {
                Text(
                    text = if (appliedAdjustmentsCount == 1) {
                        "✓ Durée ajustée pour tes prochaines séances"
                    } else {
                        "✓ Durées ajustées pour tes prochaines séances"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        val hasCheckIn = selectedMood != null || note.isNotBlank()
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(27.dp),
        ) {
            Text(
                text = if (hasCheckIn) "Enregistrer et revenir à l'accueil" else "Retour à l'accueil",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
