package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.football.FootballFixture
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText

/** The minute a trial of "מה פספסתי?" on a finished match pretends to join at. */
const val RECAP_TRIAL_MINUTE = 64

/** What to watch from the archive of a match that began: its big moments, or all of it. */
@Composable
fun ReplayChoiceDialog(
    fixture: FootballFixture,
    onRecap: () -> Unit,
    onRecapTrial: () -> Unit,
    onFromKickoff: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTv = LocalIsTvMode.current
    val initialFocus = rememberTvInitialFocus(Unit)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(if (isTv) 0.56f else 0.92f)
                .widthIn(max = 520.dp)
                .then(initialFocus.container)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
                .testTag("replay_choice_dialog")
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${Bidi.isolate(fixture.homeNameHe)} נגד ${Bidi.isolate(fixture.awayNameHe)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumText,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                Choice(
                    title = "מה פספסתי?",
                    detail = if (fixture.isLive) "השערים, האדומים והפנדלים עד עכשיו, ואז השידור החי"
                    else "כל השערים, האדומים והפנדלים ברצף",
                    modifier = Modifier.focusRequester(initialFocus.requester).testTag("replay_choice_recap"),
                    onClick = onRecap
                )
                if (fixture.isFinished) {
                    Choice(
                        title = "ניסיון: כאילו נכנסתי בדקה $RECAP_TRIAL_MINUTE",
                        detail = "הרגעים שעד אז, ואז המשחק ממשיך מהדקה הזאת",
                        modifier = Modifier.testTag("replay_choice_trial"),
                        onClick = onRecapTrial
                    )
                }
                Choice(
                    title = "המשחק המלא מההתחלה",
                    detail = "התוצאות מוסתרות עד שיוצאים מהנגן",
                    modifier = Modifier.testTag("replay_choice_full"),
                    onClick = onFromKickoff
                )
            }
        }
    }
}

@Composable
private fun Choice(title: String, detail: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .luminaInteractive(shape = shape, tvScale = 1.02f, unfocusedBorderColor = ObsidianGlassBorder, onClick = onClick)
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = PlatinumText)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = SlateMutedText)
    }
}
