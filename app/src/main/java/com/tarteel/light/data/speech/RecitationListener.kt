package com.tarteel.light.data.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * On-device speech recognition (Android's built-in SpeechRecognizer).
 * No audio leaves the device through this app — recognition is done by
 * the system's recogniser, and only the resulting text is compared locally.
 * Callers must hold RECORD_AUDIO and must stop any playback first
 * (see ReciteViewModel — listening and playback never run together).
 *
 * The recognizer instance is REUSED across attempts instead of being
 * destroyed and recreated on every start: quick destroy/create cycles
 * are a known cause of ERROR_SERVER_DISCONNECTED (code 11) from the
 * recognition service. It is only destroyed when the screen goes away
 * (see destroy(), called from ReciteViewModel.onCleared) or when the
 * service itself reports a disconnect or a busy engine.
 *
 * A second tap while a session is still running is ignored: Android
 * requires waiting for onResults/onError before startListening again,
 * and starting while busy is exactly what produces
 * ERROR_RECOGNIZER_BUSY (code 8).
 */
class RecitationListener(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    val isAvailable: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        if (listening) return
        if (recognizer == null) {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onPartialResults(results: Bundle?) {
                    results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.let(onPartial)
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.let(onFinal)
                }
                override fun onError(error: Int) {
                    listening = false
                    // A busy or disconnected service leaves a dead recognizer
                    // behind; drop it so the next attempt creates a fresh one.
                    if (error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) destroy()
                    onError(errorMessage(error))
                }
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            listening = true
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            listening = false
            destroy()
            onError("تعذّر بدء الاستماع — حاول مجدداً.")
        }
    }

    /** Stop listening but keep the recognizer alive for the next attempt. */
    fun stop() {
        listening = false
        try { recognizer?.stopListening() } catch (_: Exception) {}
        try { recognizer?.cancel() } catch (_: Exception) {}
    }

    /** Release the recognizer for good (screen/ViewModel going away). */
    fun destroy() {
        listening = false
        try { recognizer?.cancel() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
    }

    /** Plain-Arabic explanation of a SpeechRecognizer error code. */
    private fun errorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER,
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
            "انقطع الاتصال بخدمة التعرّف على الكلام — تأكد من الإنترنت وحاول مجدداً."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "لم أسمع كلاماً واضحاً — حاول مجدداً بصوت أوضح."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "انتهت مهلة الاستماع قبل أن تتكلم — اضغط الزر وحاول مجدداً."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "لا يوجد إذن للميكروفون — فعّله من إعدادات التطبيق."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "محرك الاستماع مشغول — انتظر لحظة وحاول مجدداً."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "اللغة العربية غير متاحة في محرك التعرف على الكلام على هذا الجهاز."
        else -> "تعذّر الاستماع (رمز $error). تأكد من الميكروفون وحاول مجدداً."
    }
}
