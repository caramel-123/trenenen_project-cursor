package com.trenenen.arrivalalert.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class ArrivalAnnouncer(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val tts = TextToSpeech(appContext, this)
    private var isReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val available = tts.voices?.filter { !it.features.contains("notInstalled") }
            val voice = available
                ?.filter { it.locale.language == "fil" || it.locale.language == "tl" }
                ?.maxByOrNull { it.quality }
                ?: available?.filter { it.locale.language == "en" && it.locale.country == "PH" }
                ?.maxByOrNull { it.quality }
                ?: available?.filter { it.locale.language == "en" }?.maxByOrNull { it.quality }
            if (voice != null) tts.voice = voice
            var lang = tts.setLanguage(Locale("fil", "PH"))
            if (lang == TextToSpeech.LANG_NOT_SUPPORTED || lang == TextToSpeech.LANG_MISSING_DATA) {
                lang = tts.setLanguage(Locale("en", "PH"))
                if (lang == TextToSpeech.LANG_NOT_SUPPORTED || lang == TextToSpeech.LANG_MISSING_DATA) {
                    tts.language = Locale.US
                }
            }
            tts.setSpeechRate(0.78f)
            tts.setPitch(1.05f)
            isReady = true
        }
    }

    fun announceArrival(stationName: String, onComplete: () -> Unit = {}) {
        if (!isReady) { onComplete(); return }

        val focusRequest = buildFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        var focusResult = audioManager.requestAudioFocus(focusRequest)
        var activeRequest = focusRequest
        if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            activeRequest = buildFocusRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            focusResult = audioManager.requestAudioFocus(activeRequest)
        }

        if (focusResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }

            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "arrival_alert_2") {
                        audioManager.abandonAudioFocusRequest(activeRequest)
                        onComplete()
                    }
                }
            })

            repeat(3) { index ->
                val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                tts.speak(stationName, queueMode, params, "arrival_alert_\$index")
            }
        }
    }

    private fun buildFocusRequest(focusType: Int): AudioFocusRequest {
        return AudioFocusRequest.Builder(focusType)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAcceptsDelayedFocusGain(false)
            .build()
    }

    fun release() {
        tts.stop()
        tts.shutdown()
    }
}
