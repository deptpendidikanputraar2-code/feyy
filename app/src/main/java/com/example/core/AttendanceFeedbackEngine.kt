package com.example.core

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.math.abs

enum class ScanFeedbackType {
    NEW_SINGLE,
    NEW_BATCH,
    DUPLICATE,
    AMBIGUOUS,
    ERROR
}

class AttendanceFeedbackEngine(context: Context) {
    private val appContext = context.applicationContext
    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
    }.getOrNull()

    private var ttsReady = false
    private var tts: TextToSpeech? = null

    private val distinctSuccessTones = intArrayOf(
        ToneGenerator.TONE_DTMF_9,
        ToneGenerator.TONE_DTMF_B,
        ToneGenerator.TONE_DTMF_D,
        ToneGenerator.TONE_PROP_ACK
    )

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val idLocale = Locale("id", "ID")
                    val res = tts?.setLanguage(idLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale.getDefault())
                    }
                    tts?.setSpeechRate(1.18f)
                    ttsReady = true
                }
            }
        }
    }

    fun trigger(
        type: ScanFeedbackType,
        personKey: String = "",
        spokenText: String = "",
        soundEnabled: Boolean = true,
        voiceEnabled: Boolean = true
    ) {
        vibrateFor(type)
        if (soundEnabled) {
            playToneFor(type, personKey)
        }
        if (voiceEnabled && ttsReady && spokenText.isNotBlank()) {
            runCatching {
                tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "scan_${System.currentTimeMillis()}")
            }
        }
    }

    private fun playToneFor(type: ScanFeedbackType, personKey: String) {
        val tg = toneGenerator ?: return
        runCatching {
            when (type) {
                ScanFeedbackType.NEW_SINGLE -> {
                    val idx = abs(personKey.hashCode()) % distinctSuccessTones.size
                    tg.startTone(distinctSuccessTones[idx], 130)
                }
                ScanFeedbackType.NEW_BATCH -> {
                    tg.startTone(ToneGenerator.TONE_PROP_ACK, 210)
                }
                ScanFeedbackType.DUPLICATE -> {
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 130)
                }
                ScanFeedbackType.AMBIGUOUS -> {
                    tg.startTone(ToneGenerator.TONE_PROP_PROMPT, 160)
                }
                ScanFeedbackType.ERROR -> {
                    tg.startTone(ToneGenerator.TONE_SUP_ERROR, 260)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateFor(type: ScanFeedbackType) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (type) {
                    ScanFeedbackType.NEW_SINGLE -> VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                    ScanFeedbackType.NEW_BATCH -> VibrationEffect.createWaveform(longArrayOf(0L, 35L, 45L, 55L), -1)
                    ScanFeedbackType.DUPLICATE -> VibrationEffect.createOneShot(22L, 90)
                    ScanFeedbackType.AMBIGUOUS -> VibrationEffect.createWaveform(longArrayOf(0L, 40L, 40L, 40L), -1)
                    ScanFeedbackType.ERROR -> VibrationEffect.createWaveform(longArrayOf(0L, 85L, 65L, 85L), -1)
                }
                vibrator.vibrate(effect)
            } else {
                when (type) {
                    ScanFeedbackType.NEW_SINGLE -> vibrator.vibrate(45L)
                    ScanFeedbackType.NEW_BATCH -> vibrator.vibrate(longArrayOf(0L, 35L, 45L, 55L), -1)
                    ScanFeedbackType.DUPLICATE -> vibrator.vibrate(22L)
                    ScanFeedbackType.AMBIGUOUS -> vibrator.vibrate(longArrayOf(0L, 40L, 40L, 40L), -1)
                    ScanFeedbackType.ERROR -> vibrator.vibrate(longArrayOf(0L, 85L, 65L, 85L), -1)
                }
            }
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
    }
}
