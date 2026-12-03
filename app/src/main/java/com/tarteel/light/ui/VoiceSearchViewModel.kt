package com.tarteel.light.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.speech.RecitationListener
import com.tarteel.light.data.speech.VoiceMatch
import com.tarteel.light.data.speech.VoiceVerse
import com.tarteel.light.data.speech.VoiceVerseIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class VoiceSearchViewModel(application: Application, private val repo: QuranRepository) : AndroidViewModel(application) {
    private var index: VoiceVerseIndex? = null
    private var preparation: Job? = null
    private var finalized = ""
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _active = MutableStateFlow(false)
    val active = _active.asStateFlow()
    private val _match = MutableStateFlow<VoiceMatch?>(null)
    val match = _match.asStateFlow()

    private val listener = RecitationListener(
        context = application,
        onPartial = { text ->
            locate(text, 4)?.let {
                _match.value = it
                listenerStopAfterMatch()
            }
        },
        onFinal = { text ->
            val found = locate(text, 2)
            if (found != null) {
                _match.value = found
                true
            } else {
                finalized = (finalized + " " + text).trim().split(Regex("\\s+")).takeLast(24).joinToString(" ")
                _message.value = "الموضع لسه مش محدد. كمّل كام كلمة متتالية."
                false
            }
        },
        onStopped = { _active.value = false },
        onError = { _message.value = it; _active.value = false },
        onReady = { _message.value = "الميكروفون جاهز. اقرأ من أي مكان." },
        onRetry = { _message.value = "بنعيد الاتصال بخدمة التعرّف…" }
    )

    private fun locate(text: String, min: Int): VoiceMatch? {
        if (text.isBlank()) return null
        return index?.find((finalized + " " + text).trim(), min)
            ?: if (finalized.isNotBlank()) index?.find(text, min) else null
    }

    private fun listenerStopAfterMatch() { listener.cancel() }

    fun start() {
        if (_active.value) return
        _match.value = null
        finalized = ""
        _active.value = true
        _message.value = if (index == null) "بجهّز فهرس الآيات…" else "اقرأ من أي موضع في المصحف."
        preparation = viewModelScope.launch {
            try {
                if (index == null) index = withContext(Dispatchers.Default) {
                    val corpus = repo.allSurahs().flatMap { surah ->
                        coroutineContext.ensureActive()
                        repo.ayahs(surah.number).map { VoiceVerse(surah.number, it.number, it.text) }
                    }
                    VoiceVerseIndex(corpus)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _message.value = "تعذّر تجهيز فهرس الآيات."
                _active.value = false
                return@launch
            }
            _message.value = "بجهّز الميكروفون…"
            _active.value = listener.start()
        }
    }

    fun cancel() {
        preparation?.cancel()
        preparation = null
        listener.cancel()
        _active.value = false
    }

    fun takeMatch() { _match.value = null; _message.value = null }
    fun permissionDenied() { _message.value = "البحث بالصوت يحتاج إذن الميكروفون." }
    override fun onCleared() { cancel(); super.onCleared() }

    class Factory(private val app: Application, private val repo: QuranRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VoiceSearchViewModel(app, repo) as T
    }
}
