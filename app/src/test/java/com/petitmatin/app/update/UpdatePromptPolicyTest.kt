package com.petitmatin.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdatePromptPolicyTest {

    private val sampleUpdate = AvailableUpdate(
        tagName = "v2.7.0",
        versionName = "2.7.0",
        releaseNotes = "- Nouveautés de test",
        apkDownloadUrl = "https://example.com/cocon-v2.7.0.apk",
        apkFileName = "cocon-v2.7.0.apk",
        htmlUrl = "https://example.com/releases/v2.7.0",
    )

    private val thirtyMinMs = 30 * 60 * 1000L

    @Test
    fun quietCheckRunsWhenIdleOrUpToDateAfterInterval() {
        val now = 10_000_000L
        val oldCheck = now - thirtyMinMs

        assertTrue(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.Idle, oldCheck, now, thirtyMinMs))
        assertTrue(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.UpToDate, oldCheck, now, thirtyMinMs))
        assertTrue(
            UpdatePromptPolicy.shouldRunQuietCheck(
                UpdateState.Error("Réseau indisponible", failedUpdate = null),
                oldCheck,
                now,
                thirtyMinMs,
            ),
        )
    }

    @Test
    fun quietCheckSkipsBeforeIntervalElapsed() {
        val now = 10_000_000L
        val recentCheck = now - (thirtyMinMs - 1_000L)

        assertFalse(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.Idle, recentCheck, now, thirtyMinMs))
        assertFalse(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.UpToDate, recentCheck, now, thirtyMinMs))
    }

    @Test
    fun quietCheckRunsOnFirstLaunchOrClockReset() {
        val now = 5_000_000L
        assertTrue(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.Idle, 0L, now, thirtyMinMs))
        assertTrue(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.Idle, now + 60_000L, now, thirtyMinMs))
    }

    @Test
    fun quietCheckAlwaysRunsOnColdStartEvenWhenLastCheckWasRecent() {
        val now = 10_000_000L
        val fiveSecondsAgo = now - 5_000L
        val twoMinMs = 2 * 60 * 1000L

        assertTrue(
            UpdatePromptPolicy.shouldRunQuietCheck(
                state = UpdateState.Idle,
                lastCheckMillis = fiveSecondsAgo,
                nowMillis = now,
                intervalMs = twoMinMs,
                hasCheckedInCurrentSession = false,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                state = UpdateState.Idle,
                lastCheckMillis = fiveSecondsAgo,
                nowMillis = now,
                intervalMs = twoMinMs,
                hasCheckedInCurrentSession = true,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                state = UpdateState.Available(sampleUpdate),
                lastCheckMillis = fiveSecondsAgo,
                nowMillis = now,
                intervalMs = twoMinMs,
                hasCheckedInCurrentSession = false,
            ),
        )
    }

    @Test
    fun quietCheckDoesNotInterruptActiveUpdateOrDownloadError() {
        val now = 10_000_000L
        val oldCheck = 0L

        assertFalse(UpdatePromptPolicy.shouldRunQuietCheck(UpdateState.Checking, oldCheck, now, thirtyMinMs))
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                UpdateState.Available(sampleUpdate),
                oldCheck,
                now,
                thirtyMinMs,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                UpdateState.Downloading(sampleUpdate, 0.5f),
                oldCheck,
                now,
                thirtyMinMs,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                UpdateState.ReadyToInstall(sampleUpdate, File("test.apk")),
                oldCheck,
                now,
                thirtyMinMs,
            ),
        )
        assertFalse(
            UpdatePromptPolicy.shouldRunQuietCheck(
                UpdateState.Error("Erreur téléchargement", failedUpdate = sampleUpdate),
                oldCheck,
                now,
                thirtyMinMs,
            ),
        )
    }

    @Test
    fun autoPromptShowsOncePerVersionAndNeverDuringRoutine() {
        val available = UpdateState.Available(sampleUpdate)

        assertTrue(UpdatePromptPolicy.shouldShowAutoPrompt(available, lastPromptedTag = "", isRoutineActive = false))
        assertTrue(UpdatePromptPolicy.shouldShowAutoPrompt(available, lastPromptedTag = "v2.6.0", isRoutineActive = false))

        // Already prompted for this exact tag (case/whitespace insensitive)
        assertFalse(UpdatePromptPolicy.shouldShowAutoPrompt(available, lastPromptedTag = "v2.7.0", isRoutineActive = false))
        assertFalse(UpdatePromptPolicy.shouldShowAutoPrompt(available, lastPromptedTag = " V2.7.0 ", isRoutineActive = false))

        // Never interrupt a running routine
        assertFalse(UpdatePromptPolicy.shouldShowAutoPrompt(available, lastPromptedTag = "", isRoutineActive = true))

        // Do not auto-prompt on non-Available states
        assertFalse(UpdatePromptPolicy.shouldShowAutoPrompt(UpdateState.Idle, lastPromptedTag = "", isRoutineActive = false))
        assertFalse(UpdatePromptPolicy.shouldShowAutoPrompt(UpdateState.UpToDate, lastPromptedTag = "", isRoutineActive = false))
    }

    @Test
    fun prioritizesUpdateCardInSettingsWhenActionable() {
        assertTrue(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.Available(sampleUpdate)))
        assertTrue(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.Downloading(sampleUpdate, 0.2f)))
        assertTrue(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.ReadyToInstall(sampleUpdate, File("a.apk"))))
        assertTrue(
            UpdatePromptPolicy.shouldPrioritizeInSettings(
                UpdateState.Error("Erreur", failedUpdate = sampleUpdate),
            ),
        )

        assertFalse(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.Idle))
        assertFalse(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.Checking))
        assertFalse(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.UpToDate))
        assertFalse(UpdatePromptPolicy.shouldPrioritizeInSettings(UpdateState.Error("Erreur", failedUpdate = null)))
    }
}
