package com.tarteel.light.data.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Foreground session of short recognizer segments. Calls and callbacks are on the main thread. */
class RecitationListener(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Boolean,
    private val onStopped: () -> Unit,
    private val onError: (String) -> Unit,
    private val onReady: () -> Unit = {},
    private val onRetry: () -> Unit = {}
) {
    private val handler = Handler(Looper.getMainLooper())
    private var service: SpeechRecognizer? = null
    private var generation = 0
    private var active = false
    private var stopping = false
    private var inFlight = false
    private var emptySegments = 0
    private var onDevice = false
    private val recovery = MicRecovery()
    private val resume = Runnable { beginSegment() }
    private val stopTimeout = Runnable { end() }
    private val segmentTimeout = Runnable {
        if (inFlight) fail("لم تستجب خدمة الميكروفون. جرّب بدء التسميع مرة أخرى.")
    }

    fun start(): Boolean {
        if (active) return false
        val default = defaultAvailable()
        val local = localAvailable()
        if (!default && !local) {
            onError("خدمة التعرّف على الكلام غير متاحة على هذا الجهاز.")
            return false
        }
        active = true
        onDevice = !default && local
        recovery.reset()
        emptySegments = 0
        val wait = (lastReleaseAt + 350 - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        if (wait == 0L) beginSegment() else handler.postDelayed(resume, wait)
        return active
    }

    private fun defaultAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    private fun localAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    private fun bind() {
        val id = ++generation
        service = if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else SpeechRecognizer.createSpeechRecognizer(context)
        service?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (generation == id && active && inFlight && !stopping) onReady()
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(results: Bundle?) {
                if (generation == id && active && inFlight && !stopping) {
                    best(results)?.let(onPartial)
                }
            }
            override fun onResults(results: Bundle?) {
                if (generation != id || !active || !inFlight) return
                finishSegment()
                val text = best(results).orEmpty()
                if (text.isNotBlank()) recovery.reset()
                val complete = onFinal(text)
                if (stopping || complete) end() else if (text.isBlank()) retryEmpty() else {
                    emptySegments = 0
                    handler.postDelayed(resume, 100)
                }
            }
            override fun onError(error: Int) {
                if (generation != id || !active || !inFlight) return
                finishSegment()
                onPartial("")
                if (stopping) end()
                else if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) retryEmpty()
                else recover(fault(error), errorMessage(error))
            }
        })
    }

    private fun beginSegment() {
        if (!active || stopping || inFlight) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            if (service == null) bind()
            val recognizer = checkNotNull(service)
            inFlight = true
            handler.postDelayed(segmentTimeout, 45_000)
            recognizer.startListening(intent)
        } catch (_: SecurityException) {
            fail("اسمح باستخدام الميكروفون من إعدادات التطبيق.")
        } catch (_: Exception) {
            recover(MicFault.CLIENT, "تعذّر بدء الاتصال بخدمة التعرّف على الكلام.")
        }
    }

    private fun finishSegment() {
        inFlight = false
        handler.removeCallbacks(segmentTimeout)
    }

    private fun retryEmpty() {
        if (++emptySegments >= 3) fail("لم يصل صوت واضح. تحقق من الميكروفون ثم ابدأ التسميع.")
        else handler.postDelayed(resume, 250)
    }

    /** Request a final result; never immediately cancel it. */
    fun stop() {
        if (!active || stopping) return
        stopping = true
        handler.removeCallbacks(resume)
        if (!inFlight) {
            end()
            return
        }
        try {
            service?.stopListening()
            handler.postDelayed(stopTimeout, 2_500)
        } catch (_: Exception) { end() }
    }

    /** Backgrounding or leaving the screen must release the mic immediately. */
    fun cancel() { if (active || service != null) end() }

    private fun end() {
        active = false
        stopping = false
        finishSegment()
        handler.removeCallbacks(resume)
        handler.removeCallbacks(stopTimeout)
        closeService(cancel = true)
        onStopped()
    }

    private fun closeService(cancel: Boolean) {
        generation++ // ignore callbacks from the previous Android service
        val old = service
        service = null
        if (old != null) {
            if (cancel) runCatching { old.cancel() }
            runCatching { old.destroy() }
            lastReleaseAt = SystemClock.elapsedRealtime()
        }
    }

    private fun recover(fault: MicFault, message: String) {
        if (!active || stopping) { end(); return }
        val next = recovery.plan(fault, onDevice, localAvailable(), defaultAvailable())
        if (next == null) { fail(message); return }
        finishSegment()
        closeService(cancel = false) // error callback already ended this segment
        onDevice = next.onDevice
        handler.removeCallbacks(resume)
        onRetry()
        handler.postDelayed(resume, next.waitMs)
    }

    private fun fault(code: Int): MicFault = when (code) {
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> MicFault.BUSY
        SpeechRecognizer.ERROR_CLIENT -> MicFault.CLIENT
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> MicFault.DISCONNECTED
        SpeechRecognizer.ERROR_AUDIO -> MicFault.AUDIO
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> MicFault.LANGUAGE
        else -> MicFault.OTHER
    }

    private companion object {
        // All listeners run on the main thread. Allow time for Android to
        // release one provider when navigating between search and recitation.
        var lastReleaseAt = -1000L
    }

    private fun fail(message: String) {
        end()
        onError(message)
    }

    private fun best(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private fun errorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "اسمح باستخدام الميكروفون من إعدادات التطبيق."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "خدمة التعرّف فضلت مشغولة بعد المحاولات (رمز 8)."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "العربية غير متاحة في خدمة التعرّف على هذا الجهاز."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
            "انقطع اتصال خدمة التعرّف. تحقّق من الإنترنت ثم أعد المحاولة."
        SpeechRecognizer.ERROR_AUDIO -> "تعذّر التقاط الصوت. تحقّق من تفعيل الميكروفون في الهاتف."
        else -> "تعذّر الاستماع (رمز $error)."
    }
}
