package com.tarteel.light.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.speech.LiveRecitation
import com.tarteel.light.data.speech.RecitationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class ReciteViewModel(
    application: Application, repo: QuranRepository, surah: Int, fromAyah: Int, fromWord: Int = 0
) : AndroidViewModel(application) {
    val verses = repo.ayahs(surah)
    private val text = verses.associate { it.number to it.text }
    private var engine = LiveRecitation(text, fromAyah, fromWord)
    val words = engine.words
    private val _frame = MutableStateFlow(engine.update("", true))
    val frame = _frame.asStateFlow()
    private val _listening = MutableStateFlow(false)
    val listening = _listening.asStateFlow()
    private val _finishing = MutableStateFlow(false)
    val finishing = _finishing.asStateFlow()
    private val _micReady = MutableStateFlow(false)
    val micReady = _micReady.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val listener = RecitationListener(
        context = application,
        onPartial = { _frame.value = engine.update(it, false) },
        onFinal = {
            val frame = engine.update(it, true)
            _frame.value = frame
            frame.complete
        },
        onStopped = {
            _frame.value = engine.update("", false)
            _micReady.value = false
            _listening.value = false
            _finishing.value = false
        },
        onError = { _error.value = it },
        onReady = { _micReady.value = true },
        onRetry = { _micReady.value = false }
    )

    fun start() {
        if (_listening.value || _frame.value.complete || words.isEmpty()) return
        _error.value = null
        _listening.value = listener.start()
    }
    fun stop() {
        if (_listening.value) {
            _finishing.value = true
            listener.stop()
        }
    }
    fun cancel() { listener.cancel() }
    fun permissionDenied() { _error.value = "اسمح بالميكروفون للتسميع. يمكنك السماح من إعدادات التطبيق أيضًا." }
    fun restart(fromAyah: Int) {
        cancel()
        engine = LiveRecitation(text, fromAyah)
        _error.value = null
        _frame.value = engine.update("", true)
    }
    override fun onCleared() { cancel(); super.onCleared() }

    class Factory(val app: Application, val repo: QuranRepository, val surah: Int, val ayah: Int, val word: Int = 0) :
        ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ReciteViewModel(app, repo, surah, ayah, word) as T
    }
}
