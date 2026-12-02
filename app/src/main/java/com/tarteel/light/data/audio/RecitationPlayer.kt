package com.tarteel.light.data.audio

import android.media.MediaPlayer
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.model.Reciter

/**
 * Correct-recitation playback — streaming only, on demand.
 * No audio files are bundled in the APK (that is what made similar apps
 * ~200 MB). Each ayah is streamed as one small MP3 from the
 * Islamic Network CDN (`cdn.islamic.network/quran/audio/128/<edition>/<global>.mp3`)
 * and played in order; nothing is downloaded to storage.
 * Playback speed uses MediaPlayer.PlaybackParams (API 23+, minSdk here is 24).
 */
object RecitationSources {
    fun ayahUrl(reciter: Reciter, globalAyahNumber: Int): String =
        "https://cdn.islamic.network/quran/audio/128/${reciter.edition}/$globalAyahNumber.mp3"
}

class RecitationPlayer(
    private val repo: QuranRepository,
    private val onFinished: () -> Unit,
    private val onError: (String) -> Unit
) {
    private var player: MediaPlayer? = null
    private var queue: List<String> = emptyList()
    private var index = 0
    private var speed = 1f
    var isPlaying: Boolean = false
        private set

    fun setSpeed(speed: Float) {
        this.speed = speed.coerceIn(0.5f, 2f)
        try { player?.playbackParams = player!!.playbackParams.setSpeed(this.speed) } catch (_: Exception) {}
    }

    /** Play one ayah, or a whole surah (ayahs queued one after another). */
    fun play(reciter: Reciter, surah: Int, fromAyah: Int, toAyah: Int? = null) {
        stop()
        val ayahs = repo.ayahs(surah)
        val end = toAyah ?: ayahs.size
        queue = ayahs.filter { it.number in fromAyah..end }
            .map { RecitationSources.ayahUrl(reciter, repo.globalAyahNumber(surah, it.number)) }
        if (queue.isEmpty()) return
        index = 0
        playCurrent()
    }

    private fun playCurrent() {
        if (index >= queue.size) { isPlaying = false; onFinished(); return }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(queue[index])
                setOnPreparedListener { p ->
                    try { p.playbackParams = p.playbackParams.setSpeed(speed) } catch (_: Exception) {}
                    p.start(); this@RecitationPlayer.isPlaying = true
                }
                setOnCompletionListener { index++; playCurrent() }
                setOnErrorListener { _, _, _ ->
                    onError("تعذّر تشغيل التلاوة. تحقق من الاتصال بالإنترنت."); true
                }
                prepareAsync()
            }
            player = mp
        } catch (e: Exception) {
            onError("تعذّر تشغيل التلاوة: ${e.message}")
        }
    }

    fun stop() {
        isPlaying = false
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        queue = emptyList()
    }
}
