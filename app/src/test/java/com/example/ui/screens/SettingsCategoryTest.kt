package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCategoryTest {
    @Test
    fun phoneShowsEverySection() {
        SettingsCategory.entries.forEach { section ->
            assertTrue(settingsSectionVisible(section, isTv = false, selected = SettingsCategory.PROVIDERS))
        }
    }

    @Test
    fun tvShowsOnlyTheChosenCategory() {
        SettingsCategory.entries.forEach { selected ->
            SettingsCategory.entries.forEach { section ->
                assertEquals(section == selected, settingsSectionVisible(section, isTv = true, selected = selected))
            }
        }
        assertFalse(settingsSectionVisible(SettingsCategory.FOOTBALL, isTv = true, selected = SettingsCategory.EPG))
    }

    @Test
    fun unknownSavedNameFallsBackToProviders() {
        assertEquals(SettingsCategory.EPG, SettingsCategory.fromName("EPG"))
        assertEquals(SettingsCategory.PROVIDERS, SettingsCategory.fromName("REMOVED_CATEGORY"))
    }
}
