package com.tarteel.light.data.speech

import com.tarteel.light.data.model.RecitationResult
import com.tarteel.light.data.model.WordResult
import com.tarteel.light.data.model.WordStatus

/**
 * Compares what SpeechRecognizer heard with the real ayah text.
 * Runs fully on-device; no audio is ever uploaded.
 *
 * Arabic is normalised before comparing so that recognition differences
 * in hamza / alef forms / diacritics do not count as mistakes:
 *  أ إ آ ٱ → ا ، ة → ه ، ى → ي ، remove tashkeel + tatweel.
 * This is a pronunciation *approximation* — Android's recogniser is not a
 * tajweed engine, and the UI says so honestly.
 */
object RecitationChecker {

    fun normalize(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                'ـ' -> { /* tatweel: drop */ }
                in '\u064B'..'\u0652', 'ٰ', 'ٓ', 'ٔ', 'ٕ' -> { /* tashkeel: drop */ }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(Regex("[^\\u0600-\\u06FF\\s]"), " ")
            .split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    fun tokenize(text: String): List<String> =
        normalize(text).split(" ").filter { it.isNotEmpty() }

    /** Word-by-word diff: correct / wrong / missing (extra heard words are reported as EXTRA). */
    fun check(surah: Int, ayah: Int, expectedText: String, heardText: String): RecitationResult {
        val expected = tokenize(expectedText)
        val heard = tokenize(heardText)
        val results = ArrayList<WordResult>()
        var correct = 0; var wrong = 0; var missing = 0
        // Simple positional alignment, with a 1-word look-ahead for a skipped word.
        var h = 0
        for (i in expected.indices) {
            when {
                h < heard.size && heard[h] == expected[i] -> {
                    results += WordResult(expected[i], WordStatus.CORRECT); correct++; h++
                }
                h + 1 < heard.size && heard[h + 1] == expected[i] -> {
                    // Heard word does not match; the expected word was skipped.
                    results += WordResult(expected[i], WordStatus.MISSING); missing++
                    results += WordResult(heard[h], WordStatus.EXTRA)
                    h++
                }
                h < heard.size -> {
                    results += WordResult(expected[i], WordStatus.WRONG); wrong++; h++
                }
                else -> {
                    results += WordResult(expected[i], WordStatus.MISSING); missing++
                }
            }
        }
        return RecitationResult(
            surah = surah, ayah = ayah, heardText = heardText,
            words = results, correctCount = correct,
            wrongCount = wrong, missingCount = missing
        )
    }
}
