package com.tarteel.light.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.audio.RecitationPlayer
import com.tarteel.light.data.model.AudioState
import com.tarteel.light.data.model.RECITERS
import com.tarteel.light.data.model.RecitationResult
import com.tarteel.light.data.model.Reciter
import com.tarteel.light.data.speech.RecitationChecker
import com.tarteel.light.data.speech.RecitationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Recitation + correction screen state.
 *
 * THE MUTUAL-EXCLUSION RULE (new requirement):
 *  - startListening() ALWAYS stops playback first.
 *  - playCorrect() ALWAYS stops the listener first.
 *  - stopAll() stops both.
 * There is exactly one [AudioState] at a time, shown in the UI as
 * "يستمع" / "يشغّل" / "يصحح" / idle, so listening and playback can
 * never overlap and the microphone can never hear the player.
 */
class ReciteViewModel(
    application: Application,
    private val repo: QuranRepository
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(AudioState.IDLE)
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private val _heard = MutableStateFlow("")
    val heard: StateFlow<String> = _heard.asStateFlow()

    private val _result = MutableStateFlow<RecitationResult?>(null)
    val result: StateFlow<RecitationResult?> = _result.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _reciter = MutableStateFlow(RECITERS.first())
    val reciter: StateFlow<Reciter> = _reciter.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    /** Ayahs in this session that still need a retry (wrong or missing words). */
    private val _needsRetry = MutableStateFlow<List<Int>>(emptyList())
    val needsRetry: StateFlow<List<Int>> = _needsRetry.asStateFlow()

    private val listener = RecitationListener(
        context = application,
        onPartial = { _heard.value = it },
        onFinal = { text -> finishListening(text) },
        onError = { msg -> _error.value = msg; _state.value = AudioState.IDLE }
    )

    private val player = RecitationPlayer(
        repo = repo,
        onFinished = { if (_state.value == AudioState.PLAYING) _state.value = AudioState.IDLE },
        onError = { msg -> _error.value = msg; _state.value = AudioState.IDLE }
    )

    val listenerAvailable: Boolean get() = listener.isAvailable

    fun setReciter(reciter: Reciter) { _reciter.value = reciter }
    fun setSpeed(speed: Float) {
        _speed.value = speed
        player.setSpeed(speed)
    }

    fun startListening() {
        player.stop()                       // ← never listen while playing
        _error.value = null; _result.value = null; _heard.value = ""
        _state.value = AudioState.LISTENING
        listener.start()
    }

    /** Play the correct recitation of one ayah (or a whole surah when toAyah is set). */
    fun playCorrect(surah: Int, fromAyah: Int, toAyah: Int? = null) {
        listener.stop()                     // ← never play while listening
        _error.value = null
        _state.value = AudioState.PLAYING
        player.setSpeed(_speed.value)
        player.play(_reciter.value, surah, fromAyah, toAyah)
    }

    fun stopAll() {
        listener.stop()
        player.stop()
        if (_state.value != AudioState.CHECKING) _state.value = AudioState.IDLE
    }

    /** Retry an ayah from the summary: clear its result and listen again. */
    fun retryAyah() {
        _result.value = null; _heard.value = ""; _error.value = null
        startListening()
    }

    private fun finishListening(text: String) {
        // Listener is done; move to CHECKING (still not PLAYING).
        _state.value = AudioState.CHECKING
        _heard.value = text
        // The current ayah is supplied by the screen via checkAyah().
        pendingCheck?.let { (surah, ayah) ->
            val expected = repo.ayah(surah, ayah)?.text.orEmpty()
            val res = RecitationChecker.check(surah, ayah, expected, text)
            _result.value = res
            if (res.needsRetry && ayah !in _needsRetry.value) {
                _needsRetry.update { it + ayah }
            } else if (!res.needsRetry) {
                _needsRetry.update { it - ayah }
            }
        }
        _state.value = AudioState.IDLE
    }

    private var pendingCheck: Pair<Int, Int>? = null
    fun setCurrentAyah(surah: Int, ayah: Int) { pendingCheck = surah to ayah }

    override fun onCleared() {
        listener.destroy()
        player.stop()
        super.onCleared()
    }

    class Factory(
        private val app: Application,
        private val repo: QuranRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ReciteViewModel(app, repo) as T
    }
}
