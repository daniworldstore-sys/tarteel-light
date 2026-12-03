package com.tarteel.light.data.speech

data class VoiceVerse(val surah: Int, val ayah: Int, val text: String)
data class VoiceMatch(val surah: Int, val ayah: Int, val spokenWordsInAyah: Int)

/** Exact, conservative lookup across verses. Never resolve a repeated passage by proximity. */
class VoiceVerseIndex(verses: List<VoiceVerse>) {
    private data class Word(val surah: Int, val ayah: Int, val word: Int, val base: String, val alt: String)
    private val split = Regex("\\s+")
    private val words = verses.flatMap { verse ->
        verse.text.split(split).filter { LiveRecitation.normalize(it).isNotEmpty() }.mapIndexed { i, raw ->
            Word(verse.surah, verse.ayah, i, LiveRecitation.normalize(raw), LiveRecitation.expanded(raw))
        }
    }
    private val starts = buildMap<String, MutableList<Int>> {
        words.forEachIndexed { i, word ->
            getOrPut(word.base) { mutableListOf() }.add(i)
            if (word.alt != word.base) getOrPut(word.alt) { mutableListOf() }.add(i)
        }
    }
    private val istiAdha = listOf("اعوذ", "بالله", "من", "الشيطان", "الرجيم")
    private val basmala = listOf("بسم", "الله", "الرحمن", "الرحيم")

    fun find(transcript: String, minWords: Int): VoiceMatch? {
        var heard = transcript.split(split).map(LiveRecitation::normalize).filter(String::isNotEmpty)
        if (heard.take(istiAdha.size) == istiAdha) heard = heard.drop(istiAdha.size)
        // Basmala alone is a customary opening to many surahs.
        if (heard == basmala || heard.size < minWords || heard.distinct().size < 2) return null
        val exact = match(heard)
        if (exact != null) return exact
        // A customary opening need not be present in the verse assets.
        if (heard.take(basmala.size) == basmala && heard.size >= basmala.size + minWords) {
            return match(heard.drop(basmala.size))
        }
        return null
    }

    private fun match(heard: List<String>): VoiceMatch? {
        var unique: VoiceMatch? = null
        for (start in starts[heard.first()].orEmpty()) {
            val end = start + heard.lastIndex
            if (end >= words.size || words[end].surah != words[start].surah) continue
            if (heard.indices.any { i -> val word = words[start + i]; heard[i] != word.base && heard[i] != word.alt }) continue
            if (unique != null) return null
            val last = words[end]
            unique = VoiceMatch(last.surah, last.ayah, last.word + 1)
        }
        return unique
    }
}
