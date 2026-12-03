package com.tarteel.light.data.speech

import java.text.Normalizer

enum class Mistake { CHANGED, MISSING }
data class ReciteWord(val ayah: Int, val display: String, val match: String)
data class ReciteMark(val kind: Mistake, val fixed: Boolean = false)
data class ReciteFrame(
    val cursor: Int, val ayah: Int, val marks: Map<Int, ReciteMark>,
    val additions: List<Int>, val complete: Boolean
)

/** Replays each partial from the last final checkpoint, never from a previous partial. */
class LiveRecitation(verses: Map<Int, String>, fromAyah: Int) {
    val words = verses.flatMap { (ayah, text) ->
        text.split(Regex("\\s+")).mapNotNull { display ->
            normalize(display).takeIf { it.isNotEmpty() }?.let { ReciteWord(ayah, display, it) }
        }
    }
    var cursor: Int = words.indexOfFirst { it.ayah >= fromAyah }.let { if (it < 0) 0 else it }
        private set
    private var marks = emptyMap<Int, ReciteMark>()
    private var additions = emptyList<Int>()

    fun update(transcript: String, final: Boolean): ReciteFrame {
        val heard = transcript.split(Regex("\\s+")).map(::normalize).filter(String::isNotEmpty)
        var pos = cursor
        var h = 0
        val nextMarks = marks.toMutableMap()
        val nextAdditions = additions.toMutableList()
        while (h < heard.size && pos < words.size) {
            val expected = words[pos].match
            val token = heard[h]
            val next = heard.getOrNull(h + 1)
            val nextExpected = words.getOrNull(pos + 1)?.match
            when {
                token == expected -> {
                    nextMarks[pos]?.let { nextMarks[pos] = it.copy(fixed = true) }
                    h++; pos++
                }
                next == expected -> {
                    if (nextMarks[pos]?.fixed != false) nextAdditions.add(pos)
                    h++
                }
                nextExpected != null && token == nextExpected -> {
                    nextMarks[pos] = ReciteMark(Mistake.MISSING)
                    pos++
                }
                nextExpected != null && next == nextExpected -> {
                    nextMarks[pos] = ReciteMark(Mistake.CHANGED)
                    pos++; h++
                }
                else -> {
                    // No anchor: flag this word only on a final result, and hold the cursor.
                    if (final) nextMarks[pos] = ReciteMark(Mistake.CHANGED)
                    break
                }
            }
        }
        if (pos == words.size && words.isNotEmpty() && h < heard.size) {
            repeat(heard.size - h) { nextAdditions.add(words.lastIndex) }
        }
        if (final) {
            cursor = pos
            marks = nextMarks.toMap()
            additions = nextAdditions.toList()
        }
        val ayah = words.getOrNull(pos)?.ayah ?: words.lastOrNull()?.ayah ?: 1
        return ReciteFrame(pos, ayah, nextMarks.toMap(), nextAdditions.toList(), pos == words.size)
    }

    companion object {
        private val nonArabicLetters = Regex("[^\\u0621-\\u063A\\u0641-\\u064A\\u0671]")
        fun normalize(token: String): String = Normalizer.normalize(token, Normalizer.Form.NFD)
            .replace(nonArabicLetters, "")
            .replace('ٱ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
    }
}
