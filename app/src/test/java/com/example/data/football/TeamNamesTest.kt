package com.example.data.football

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamNamesTest {

    @Test
    fun normalize_unifiesHebrewQuotesAndDots() {
        assertEquals("הפועל בש", TeamNames.normalize("הפועל ב''ש"))
        assertEquals("הפועל בש", TeamNames.normalize("הפועל ב\"ש"))
        assertEquals("הפועל בש", TeamNames.normalize("הפועל ב״ש"))
        assertEquals("מ חיפה", TeamNames.normalize("מ. חיפה"))
        assertEquals("ביתר ים", TeamNames.normalize("בית\"ר י-ם"))
        assertEquals("atletico madrid", TeamNames.normalize("Atlético Madrid"))
    }

    @Test
    fun hebrewName_forShortenedEspnNames() {
        assertEquals("הפועל באר שבע", TeamNames.hebrewName("Hapoel Be'er"))
        assertEquals("קריסטל פאלאס", TeamNames.hebrewName("C Palace"))
        assertEquals("יובנטוס", TeamNames.hebrewName("Juventus"))
        assertEquals("אינטר", TeamNames.hebrewName("Internazionale"))
        assertEquals("מילאן", TeamNames.hebrewName("AC Milan"))
    }

    @Test
    fun containsTerm_wholeWordsWithHebrewPrefix() {
        assertTrue(TeamNames.containsTerm(TeamNames.normalize("ניצחון ליובנטוס הערב"), "יובנטוס"))
        assertFalse(TeamNames.containsTerm(TeamNames.normalize("מילאנו - ב. מינכן"), "מילאן"))
        assertFalse(TeamNames.containsTerm("international friendly", "inter"))
    }
}
