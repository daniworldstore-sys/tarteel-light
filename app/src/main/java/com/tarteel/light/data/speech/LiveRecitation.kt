package com.tarteel.light.data.speech

import java.text.Normalizer

data class QuranToken(val display: String, val range: IntRange, val base: String, val alt: String)

enum class Mistake { CHANGED, MISSING }
data class ReciteWord(val ayah: Int, val display: String, val match: String, val alternate: String) {
    fun matches(heard: String?): Boolean = heard != null && (heard == match || heard == alternate)
}
data class ReciteMark(val kind: Mistake, val fixed: Boolean = false)
data class ReciteFrame(
    val cursor: Int, val ayah: Int, val marks: Map<Int, ReciteMark>,
    val additions: List<Int>, val complete: Boolean
)

/** Replays each partial from the last final checkpoint, never from a previous partial. */
class LiveRecitation(verses: Map<Int, String>, fromAyah: Int, fromWord: Int = 0) {
    val words = verses.flatMap { (ayah, text) ->
        quranTokens(text).map { ReciteWord(ayah, it.display, it.base, it.alt) }
    }
    private val entry = words.indexOfFirst { it.ayah >= fromAyah }.coerceAtLeast(0)
    var cursor: Int = entry + fromWord.coerceIn(0, words.drop(entry).takeWhile { it.ayah == fromAyah }.size)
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
            val expected = words[pos]
            val token = heard[h]
            val next = heard.getOrNull(h + 1)
            val nextExpected = words.getOrNull(pos + 1)
            when {
                expected.matches(token) -> {
                    nextMarks[pos]?.let { nextMarks[pos] = it.copy(fixed = true) }
                    h++; pos++
                }
                expected.matches(next) -> {
                    if (nextMarks[pos]?.fixed != false) nextAdditions.add(pos)
                    h++
                }
                nextExpected?.matches(token) == true -> {
                    nextMarks[pos] = ReciteMark(Mistake.MISSING)
                    pos++
                }
                nextExpected?.matches(next) == true -> {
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
        private val displayedToken = Regex("\\S+")
        fun quranTokens(text: String): List<QuranToken> {
            val matches = displayedToken.findAll(text).toList()
            val result = ArrayList<QuranToken>(matches.size)
            var i = 0
            while (i < matches.size) {
                val token = matches[i++]
                val next = matches.getOrNull(i)
                // The bundled Uthmani source sometimes separates the orthographic
                // alif of fathatan: preserve its display, but match it as one word.
                val merge = next != null && normalize(next.value) == "ا" &&
                    token.value.any { it == '\u08F0' || it == '\u064B' }
                val end = if (merge) matches[i++].range.last else token.range.last
                val range = token.range.first..end
                val raw = text.substring(range.first, end + 1)
                val base = normalize(raw)
                if (base.isNotEmpty()) result += QuranToken(raw, range, base, expanded(raw))
            }
            return result
        }
        fun expanded(token: String): String = normalize(token.replace('ٰ', 'ا'))
        fun normalize(token: String): String = Normalizer.normalize(token, Normalizer.Form.NFD)
            .replace(nonArabicLetters, "")
            .replace('ٱ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
    }
}
