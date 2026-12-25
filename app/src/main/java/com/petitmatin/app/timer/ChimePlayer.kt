package com.petitmatin.app.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.petitmatin.app.R
import com.petitmatin.app.data.preferences.ChimeSound

class ChimePlayer(private val context: Context) {
    private var activePlayer: MediaPlayer? = null

    @Synchronized
    fun play(sound: ChimeSound, isPreview: Boolean = false) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        if (isPreview || ringerMode != AudioManager.RINGER_MODE_SILENT) {
            vibrateGently()
        }

        if (sound == ChimeSound.VIBRATION_ONLY) return

        // Respect phone's silent / vibrate-only mode during actual routine playback
        if (!isPreview && ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return
        }

        val rawRes = when (sound) {
            ChimeSound.CARILLON -> R.raw.chime_carillon
            ChimeSound.GOUTTE -> R.raw.chime_goutte
            ChimeSound.VIBRATION_ONLY -> return
        }

        runCatching {
            releasePlayerLocked()

            context.resources.openRawResourceFd(rawRes)?.use { afd ->
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    setOnCompletionListener { mp -> releaseIfCurrent(mp) }
                    setOnErrorListener { mp, _, _ ->
                        releaseIfCurrent(mp)
                        true
                    }
                    prepare()
                    start()
                }
                activePlayer = player
            }
        }
    }

    @Synchronized
    private fun releaseIfCurrent(player: MediaPlayer) {
        runCatching { player.release() }
        if (activePlayer === player) {
            activePlayer = null
        }
    }

    private fun releasePlayerLocked() {
        runCatching { activePlayer?.release() }
        activePlayer = null
    }

    private fun vibrateGently() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return
            val pattern = longArrayOf(0L, 140L, 90L, 180L)
            val amplitudes = intArrayOf(0, 120, 0, 150)
            if (vibrator.hasAmplitudeControl()) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
            } else {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        }
    }
}
