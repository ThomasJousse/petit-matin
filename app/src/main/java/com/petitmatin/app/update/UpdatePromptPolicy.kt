package com.petitmatin.app.update

object UpdatePromptPolicy {

    fun shouldRunQuietCheck(
        state: UpdateState,
        lastCheckMillis: Long,
        nowMillis: Long,
        intervalMs: Long,
        hasCheckedInCurrentSession: Boolean = true,
    ): Boolean {
        val stateAllowsCheck = when (state) {
            UpdateState.Idle,
            UpdateState.UpToDate,
            -> true
            is UpdateState.Error -> state.failedUpdate == null
            UpdateState.Checking,
            is UpdateState.Available,
            is UpdateState.Downloading,
            is UpdateState.ReadyToInstall,
            -> false
        }
        if (!stateAllowsCheck) return false
        if (!hasCheckedInCurrentSession) return true
        if (lastCheckMillis <= 0L || nowMillis < lastCheckMillis) return true
        return (nowMillis - lastCheckMillis) >= intervalMs
    }

    fun shouldShowAutoPrompt(
        state: UpdateState,
        lastPromptedTag: String,
        isRoutineActive: Boolean,
    ): Boolean {
        if (isRoutineActive) return false
        val available = state as? UpdateState.Available ?: return false
        val tag = available.update.tagName.trim()
        if (tag.isEmpty()) return false
        return !tag.equals(lastPromptedTag.trim(), ignoreCase = true)
    }

    fun shouldPrioritizeInSettings(state: UpdateState): Boolean = when (state) {
        is UpdateState.Available,
        is UpdateState.Downloading,
        is UpdateState.ReadyToInstall,
        -> true
        is UpdateState.Error -> state.failedUpdate != null
        UpdateState.Idle,
        UpdateState.Checking,
        UpdateState.UpToDate,
        -> false
    }
}
