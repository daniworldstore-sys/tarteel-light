package com.tarteel.light.data.speech

import org.junit.Assert.*
import org.junit.Test

class VoiceVerseIndexTest {
    private val index = VoiceVerseIndex(listOf(
        VoiceVerse(1, 1, "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"),
        VoiceVerse(1, 2, "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ"),
        VoiceVerse(1, 3, "ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"),
        VoiceVerse(2, 1, "الۤمّۤ"),
        VoiceVerse(2, 2, "ذَٰلِكَ ٱلۡكِتَٰبُ لَا رَيۡبَ فِيهِ")
    ))

    @Test fun opensFromMidVerseAndReturnsExactSpokenOffset() {
        assertEquals(VoiceMatch(2, 2, 4), index.find("الكتاب لا ريب", 3))
    }
    @Test fun repeatedPhraseDoesNotGuess() {
        assertNull(index.find("الرحمن الرحيم", 2))
    }
    @Test fun resolvesRepeatedOpeningAfterMoreContext() {
        assertEquals(VoiceMatch(1, 2, 4), index.find("الرحمن الرحيم الحمد لله رب العالمين", 4))
    }
    @Test fun doesNotBridgeEndOfOneSurahIntoAnother() {
        assertNull(index.find("الرحمن الرحيم الم ذلك الكتاب", 2))
    }
    @Test fun excludesUnrelatedSpeech() {
        assertNull(index.find("كيف حالك اليوم", 2))
    }
    @Test fun QuranAssetSeparatedTanweenAlefIsOneWord() {
        val verse = "سَلَٰمࣱ قَوۡلࣰ ا مِّن رَّبࣲّ رَّحِيمࣲ‏"
        val expected = "سلام قولا من رب رحيم"
        val index = VoiceVerseIndex(listOf(VoiceVerse(36, 58, verse)))
        assertEquals(VoiceMatch(36, 58, 5), index.find(expected, 4))
        val e = LiveRecitation(mapOf(58 to verse), 58)
        assertEquals(5, e.words.size)
        assertEquals("قَوۡلࣰ ا", e.words[1].display)
        val frame = e.update(expected, true)
        assertTrue(frame.complete)
        assertTrue(frame.marks.isEmpty())
    }

    @Test fun resumesAfterMatchedWords() {
        val engine = LiveRecitation(linkedMapOf(1 to "بِسۡمِ ٱللَّهِ", 2 to "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ"), 2, 2)
        assertEquals(4, engine.cursor)
        assertTrue(engine.update("رب العالمين", true).complete)
    }
}
