package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class XtreamStatusTest {
    @Test
    fun knownStatusesAreShownInHebrew() {
        assertEquals(XtreamStatus("פעיל", isProblem = false), xtreamStatus("Active"))
        assertEquals(XtreamStatus("ניסיון", isProblem = false), xtreamStatus("Trial"))
        assertEquals(XtreamStatus("פג תוקף", isProblem = true), xtreamStatus("Expired"))
        assertEquals(XtreamStatus("חסום", isProblem = true), xtreamStatus("Banned"))
        assertEquals(XtreamStatus("מושבת", isProblem = true), xtreamStatus("Disabled"))
    }

    @Test
    fun caseAndSpacesDoNotMatter() {
        assertEquals("פעיל", xtreamStatus(" active ").label)
    }

    @Test
    fun unknownStatusIsShownAsIs() {
        assertEquals(XtreamStatus("Pending", isProblem = false), xtreamStatus("Pending"))
    }
}
