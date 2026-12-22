package com.example.ui.providers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.ProviderSaveResult
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h1200dp-land-xhdpi")
class ProviderSetupDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var shown by mutableStateOf(true)
    /** The skipCheck value of each save. */
    private val submits = mutableListOf<Boolean>()
    private val job = Job()
    private var answer: (ProviderSaveResult) -> Unit = {}

    private fun open() {
        composeRule.setContent {
            LuminaTheme {
                if (shown) ProviderSetupDialog(
                    onDismiss = { shown = false },
                    onSubmit = { _, _, _, _, _, _, _, _, skipCheck, onResult ->
                        submits += skipCheck
                        answer = onResult
                        job
                    }
                )
            }
        }
        composeRule.onNodeWithTag("provider_name_input").performTextInput("סלון")
        composeRule.onNodeWithTag("provider_server_input").performTextInput("http://line.test")
        composeRule.onNodeWithTag("provider_username_input").performTextInput("u")
        composeRule.onNodeWithTag("provider_password_input").performTextInput("p")
    }

    private fun press(tag: String) = composeRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    private fun result(result: ProviderSaveResult) {
        composeRule.runOnIdle { answer(result) }
        composeRule.waitForIdle()
    }

    @Test
    fun aRefusedLoginKeepsTheDialogWithTheReason() {
        open()
        press("save_provider_button")
        result(ProviderSaveResult.NotSaved("שם המשתמש או הסיסמה שגויים.", canSaveAnyway = false))
        assertTrue(shown)
        composeRule.onNodeWithTag("provider_error").assertTextContains("שם המשתמש או הסיסמה שגויים.")
        composeRule.onNodeWithTag("save_provider_anyway_button").assertDoesNotExist()
    }

    @Test
    fun whenTheLoginCannotBeChecked_itCanBeSavedAnyway() {
        open()
        press("save_provider_button")
        result(ProviderSaveResult.NotSaved("אין חיבור", canSaveAnyway = true))
        composeRule.onNodeWithTag("save_provider_anyway_button").requestFocus()
        press("save_provider_anyway_button")
        composeRule.waitForIdle()
        assertEquals(listOf(false, true), submits)
        // Still there while saving, and when the save fails, so the TV remote keeps its place.
        composeRule.onNodeWithTag("save_provider_anyway_button").assertIsFocused()
        result(ProviderSaveResult.NotSaved("שמירת הספק בענן נכשלה.", canSaveAnyway = false))
        composeRule.onNodeWithTag("save_provider_anyway_button").assertIsFocused()
        press("save_provider_anyway_button")
        result(ProviderSaveResult.Saved)
        assertFalse(shown)
    }

    @Test
    fun changingADetailClearsTheOfferToSkipTheCheck() {
        open()
        press("save_provider_button")
        result(ProviderSaveResult.NotSaved("אין חיבור", canSaveAnyway = true))
        composeRule.onNodeWithTag("provider_password_input").performTextInput("2")
        composeRule.onNodeWithTag("save_provider_anyway_button").assertDoesNotExist()
    }

    @Test
    fun closingTheDialogStopsTheCheck() {
        open()
        press("save_provider_button")
        composeRule.onNodeWithText("ביטול").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertFalse(shown)
        assertTrue(job.isCancelled)
    }

    @Test
    fun aSecondPressWhileSavingDoesNothing_andAFailureAllowsAnotherTry() {
        open()
        press("save_provider_button")
        press("save_provider_button")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("שומר...", useUnmergedTree = true).assertExists()
        press("save_provider_button")
        assertEquals(1, submits.size)
        composeRule.runOnUiThread { answer(ProviderSaveResult.NotSaved("שגיאה", canSaveAnyway = false)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("שמור וסנכרן", useUnmergedTree = true).assertExists()
        press("save_provider_button")
        assertEquals(2, submits.size)
    }
}
