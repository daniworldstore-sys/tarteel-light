package com.tarteel.light.data.speech

import org.junit.Assert.*
import org.junit.Test

class LiveRecitationTest {
    private fun engine() = LiveRecitation(linkedMapOf(
        1 to "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ",
        2 to "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ",
        3 to "ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"
    ), 1)

    @Test fun followsAcrossVersesAndIgnoresQuranicMarks() {
        val e = engine()
        val start = e.update("بسم الله الرحمن الرحيم الحمد", true)
        assertEquals(2, start.ayah)
        assertEquals(5, start.cursor)
        assertTrue(start.marks.isEmpty())
        assertEquals(5, e.update("", false).cursor)
    }

    @Test fun changingPartialDoesNotLeaveFalseMistakes() {
        val e = engine()
        val provisional = e.update("بسم كريم", false)
        assertEquals(1, provisional.cursor)
        assertTrue(provisional.marks.isEmpty())
        val corrected = e.update("بسم الله", true)
        assertEquals(2, corrected.cursor)
        assertTrue(corrected.marks.isEmpty())
    }

    @Test fun replacementMarkedAndRetryRemovesUnresolvedState() {
        val e = engine()
        val wrong = e.update("بسم كريم", true)
        assertEquals(Mistake.CHANGED, wrong.marks[1]?.kind)
        assertFalse(wrong.marks.getValue(1).fixed)
        val fixed = e.update("الله الرحمن الرحيم", true)
        assertEquals(4, fixed.cursor)
        assertTrue(fixed.marks.getValue(1).fixed)
    }

    @Test fun skippingWordDoesNotMarkEntireRemainder() {
        val e = engine()
        val skipped = e.update("بسم الرحمن الرحيم", true)
        assertEquals(setOf(1), skipped.marks.keys)
        assertEquals(Mistake.MISSING, skipped.marks[1]?.kind)
        assertEquals(4, skipped.cursor)
    }

    @Test fun insertionIsAnAnnotationNotAReplacementOfQuranText() {
        val e = engine()
        val extra = e.update("بسم كلام الله الرحمن الرحيم", true)
        assertEquals(listOf(1), extra.additions)
        assertTrue(extra.marks.isEmpty())
        assertEquals(4, extra.cursor)
        assertEquals("ٱللَّهِ", e.words[1].display)
    }

    @Test fun emptySegmentDoesNotAdvanceOrMark() {
        val e = engine()
        assertEquals(0, e.update("", true).cursor)
        assertTrue(e.update("١  ۞", true).marks.isEmpty())
    }

    @Test fun startFromSelectedVerse() {
        val e = LiveRecitation(linkedMapOf(1 to "بِسۡمِ ٱللَّهِ", 2 to "ٱلۡحَمۡدُ لِلَّهِ"), 2)
        assertEquals(2, e.cursor)
        assertEquals(4, e.update("الحمد لله", true).cursor)
    }
}
