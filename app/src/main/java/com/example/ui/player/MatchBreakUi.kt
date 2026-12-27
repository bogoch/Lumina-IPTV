package com.example.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.football.awayNameHe
import com.example.data.football.homeNameHe
import com.example.ui.components.Bidi
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGoldContainer
import com.example.ui.theme.EaseOutStrong
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.PitchGreenContainer
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.viewmodel.BreakTarget
import com.example.viewmodel.BreakUi
import com.example.viewmodel.HalfTimeOffer
import com.example.viewmodel.RecapOffer
import com.example.viewmodel.MatchBreak
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// "הפסקה": one motif for all of it, a dial that empties as the time to return comes closer.

/** "2:40", "0:09", "15:00". */
internal fun breakClockText(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

/** "לספורט 5", and "ל־Sky Sports" or "ל־5GOLD": a Latin name or a digit takes a hyphen. */
internal fun toChannelText(name: String): String {
    val hebrew = name.trim().firstOrNull()?.let { it in 'א'..'ת' } == true
    return (if (hebrew) "ל" else "ל־") + Bidi.isolate(name.trim())
}

private fun TextStyle.steadyDigits() = copy(fontFeatureSettings = "tnum")

/**
 * A ring showing [fraction] of the time, clockwise from the top. Drawn only, never re-laid out.
 * With [ticks] it is made of that many separate marks, so small numbers can be counted.
 */
@Composable
private fun BreakDial(
    fraction: Float,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    color: Color = CinemaGold,
    track: Color = ObsidianGlassBorder,
    ticks: Int = 0,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val w = stroke.toPx()
                val arc = Size(this.size.width - w, this.size.height - w)
                val at = Offset(w / 2f, w / 2f)
                val shown = fraction.coerceIn(0f, 1f)
                if (ticks > 0) {
                    val step = 360f / ticks
                    val gap = step * 0.34f
                    repeat(ticks) { i ->
                        drawArc(
                            if (i < (shown * ticks).roundToInt()) color else track,
                            -90f + i * step + gap / 2f, step - gap, useCenter = false, topLeft = at, size = arc,
                            style = Stroke(w)
                        )
                    }
                } else {
                    drawArc(track, 0f, 360f, useCenter = false, topLeft = at, size = arc, style = Stroke(w))
                    if (shown > 0f) {
                        drawArc(
                            color, -90f, 360f * shown, useCenter = false, topLeft = at, size = arc,
                            style = Stroke(w, cap = StrokeCap.Round)
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * The return card's dial: the channel's logo in the middle, where the viewer is going, and the
 * seconds on a small badge over the ring. Without a logo the seconds take the middle.
 */
@Composable
private fun ReturnDial(ui: BreakUi, seconds: Int, size: Dp, accent: Color) {
    var logoFailed by remember(ui.target.logoUrl) { mutableStateOf(false) }
    val hasLogo = ui.target.logoUrl.isNotBlank() && !logoFailed
    val digits = if (size >= 100.dp) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displaySmall
    // Eases for a moment each second, only while this card is up.
    val shown by animateFloatAsState(
        seconds * 1000f / MatchBreak.RETURN_COUNTDOWN_MS, tween(300, easing = EaseOutStrong), label = "returnDial"
    )
    BreakDial(fraction = shown, size = size, stroke = 6.dp, color = accent, track = ObsidianSurfaceHighest) {
        Box(
            modifier = Modifier.size(size - 24.dp).background(ObsidianCanvas, CircleShape).clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (hasLogo) {
                AsyncImage(
                    model = ui.target.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onError = { logoFailed = true },
                    // The square inside the circle, so a wide logo is never cut by it.
                    modifier = Modifier.size((size - 24.dp) * 0.7f)
                )
            } else {
                Text("$seconds", style = digits.steadyDigits(), color = PlatinumText)
            }
        }
        if (hasLogo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 9.dp)
                    .background(ObsidianSurface, RoundedCornerShape(50))
                    .padding(3.dp)
                    .background(accent, RoundedCornerShape(50))
                    .widthIn(min = 34.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$seconds",
                    style = MaterialTheme.typography.titleMedium.steadyDigits(),
                    fontWeight = FontWeight.Bold,
                    color = ObsidianCanvas
                )
            }
        }
    }
}

/**
 * Half-time cards stand on the pitch: the halfway line runs through the round sign at the card's
 * start, which becomes the centre circle. [centerFromStart] is the middle of that sign.
 */
private fun Modifier.halfwayLine(centerFromStart: Dp): Modifier = drawBehind {
    val fromStart = centerFromStart.toPx()
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart else fromStart
    drawLine(PitchGreen.copy(alpha = 0.32f), Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
}

/** The cards' surface: dark, tinted at the side of the round sign by what the card is about. */
private fun Modifier.breakCardSurface(tint: Color, border: Color, signCenter: Dp, pitch: Boolean): Modifier =
    clip(RoundedCornerShape(28.dp))
        .background(ObsidianSurface)
        .drawBehind {
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - signCenter.toPx() else signCenter.toPx()
            drawRect(Brush.radialGradient(listOf(tint, Color.Transparent), Offset(x, size.height / 2f), size.height * 1.5f))
        }
        .then(if (pitch) Modifier.halfwayLine(signCenter) else Modifier)
        .border(1.dp, border, RoundedCornerShape(28.dp))

/** The small sign in the chip and in the controls: a draining dial, or a ball while at half-time. */
@Composable
private fun BreakSign(ui: BreakUi, size: Dp) {
    val seconds = ui.secondsLeft
    if (seconds == null) {
        Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = PitchGreen, modifier = Modifier.size(size))
    } else {
        BreakDial(fraction = seconds / ui.totalSeconds.coerceAtLeast(1).toFloat(), size = size, stroke = 2.5.dp)
    }
}

/** "ספורט 5 · 2:40", or "ספורט 5 · אחרי המחצית". */
@Composable
private fun BreakWhereAndWhen(ui: BreakUi, nameMaxWidth: Dp) {
    val seconds = ui.secondsLeft
    Text(
        text = Bidi.isolate(ui.target.channelName),
        style = MaterialTheme.typography.labelLarge,
        color = PlatinumText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = nameMaxWidth)
    )
    // Keeps "ספורט 5" and "2:40" from reading as one number.
    Text("·", style = MaterialTheme.typography.labelLarge, color = SlateMutedText)
    Text(
        text = if (seconds == null) "אחרי המחצית" else Bidi.ltr(breakClockText(seconds)),
        style = MaterialTheme.typography.labelLarge.steadyDigits(),
        fontWeight = FontWeight.Bold,
        color = if (seconds == null) PitchGreen else CinemaGold,
        maxLines = 1
    )
}

/** Where the viewer will return and when, over the video. Only a sign: no focus, no clicks. */
@Composable
internal fun BreakChip(state: State<BreakUi?>, modifier: Modifier = Modifier) {
    val ui = state.value ?: return
    Row(
        modifier = modifier
            .testTag("break_chip")
            .background(ObsidianCanvas.copy(alpha = 0.82f), RoundedCornerShape(50))
            .border(1.dp, PlatinumText.copy(alpha = 0.10f), RoundedCornerShape(50))
            .padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BreakSign(ui, size = 16.dp)
        BreakWhereAndWhen(ui, nameMaxWidth = 160.dp)
    }
}

/** The control that starts a break; while one runs it shows it, and opens the same panel. */
@Composable
internal fun BreakPill(state: State<BreakUi?>, focusRequester: FocusRequester, onClick: () -> Unit) {
    val ui = state.value
    Row(
        modifier = Modifier
            .testTag("player_break_pill")
            .focusRequester(focusRequester)
            .luminaInteractive(
                shape = RoundedCornerShape(50),
                tvScale = 1.06f,
                unfocusedBorderColor = CinemaGold.copy(alpha = 0.7f),
                onClick = onClick
            )
            .background(ObsidianSurface.copy(alpha = 0.88f))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (ui == null) {
            Icon(Icons.Filled.Timer, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
            Text("הפסקה", style = MaterialTheme.typography.labelLarge, color = PlatinumText, maxLines = 1)
        } else {
            BreakSign(ui, size = 16.dp)
            BreakWhereAndWhen(ui, nameMaxWidth = 160.dp)
        }
    }
}

/** Choose when to come back. While away it also returns now or calls the return off. */
@Composable
internal fun BreakChooserDialog(
    state: State<BreakUi?>,
    channelName: String,
    onChoose: (Int) -> Unit,
    onReturnNow: () -> Unit,
    onCancelBreak: () -> Unit,
    onDismiss: () -> Unit
) {
    val ui = state.value
    val away = ui != null && !ui.atHome
    val firstFocus = remember { FocusRequester() }
    PlayerInlineDialog(onDismiss = onDismiss, maxWidth = 480.dp, initialFocus = firstFocus) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("break_chooser")
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (away) "חוזרים ${toChannelText(ui!!.target.channelName)}" else "חזור לכאן בעוד…",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val seconds = ui?.secondsLeft
                Text(
                    text = when {
                        ui == null -> "אפשר לעבור ערוצים בינתיים. בסוף נחזור ${toChannelText(channelName)}."
                        seconds == null -> "כשהמחצית השנייה תתחיל. אפשר גם לבחור זמן."
                        else -> "בעוד ${Bidi.ltr(breakClockText(seconds))}. אפשר לבחור זמן אחר."
                    },
                    style = MaterialTheme.typography.bodyMedium.steadyDigits(),
                    color = SlateMutedText
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MatchBreak.MINUTE_CHOICES.forEach { minutes ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("break_minutes_$minutes")
                            .then(if (minutes == USUAL_AD_BREAK_MIN && !away) Modifier.focusRequester(firstFocus) else Modifier)
                            .luminaInteractive(shape = RoundedCornerShape(20.dp), onClick = { onChoose(minutes) })
                            .background(ObsidianSurfaceElevated)
                            .padding(top = 14.dp, bottom = 12.dp)
                            .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // One mark per minute: 2, 3 and 5 differ at a glance, 15 is the full circle.
                        BreakDial(
                            fraction = minutes / MatchBreak.MINUTE_CHOICES.last().toFloat(),
                            size = 56.dp,
                            stroke = 4.dp,
                            track = ObsidianSurfaceHighest,
                            ticks = MatchBreak.MINUTE_CHOICES.last()
                        ) {
                            Text("$minutes", style = MaterialTheme.typography.headlineMedium, color = PlatinumText)
                        }
                        Text("דקות", style = MaterialTheme.typography.labelMedium, color = SlateMutedText)
                    }
                }
            }
            if (ui != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (away) {
                        BreakButton(
                            "חזור עכשיו", CinemaGold, ObsidianCanvas,
                            Modifier.focusRequester(firstFocus).testTag("break_chooser_return"), onReturnNow
                        )
                    }
                    BreakButton(
                        "בטל את החזרה", ObsidianSurfaceHighest, PlatinumText,
                        Modifier.testTag("break_chooser_cancel"), onCancelBreak
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakButton(text: String, fill: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .luminaInteractive(shape = RoundedCornerShape(14.dp), onClick = onClick)
            .background(fill)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}

/**
 * "חוזר לספורט 5" with a ten second dial, over whatever plays. On TV [takesFocus] puts the remote
 * on "חזור עכשיו"; the arrows stay between the two buttons, and Back stays here.
 */
@Composable
fun BreakReturnCard(
    state: State<BreakUi?>,
    /** What is on that channel now, when the guide knows. */
    findNowTitle: (BreakTarget) -> String?,
    onReturnNow: () -> Unit,
    onStay: () -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true
) {
    val isTv = LocalIsTvMode.current
    val ui = state.value ?: return
    val nowTitle = remember(ui.target) { findNowTitle(ui.target) }
    val seconds = ui.secondsLeft ?: 0
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(200, easing = EaseOutStrong)) }
    val returnFocus = remember { FocusRequester() }
    val stayFocus = remember { FocusRequester() }
    BackHandler(onBack = onStay)
    if (isTv && takesFocus) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { returnFocus.requestFocus() }
        }
    }
    var acceptsOk by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(STRAY_OK_MS)
        acceptsOk = true
    }
    val match = ui.match
    val accent = if (match != null) PitchGreen else CinemaGold
    val dialSize = if (isTv) 124.dp else 84.dp
    val cardPadding = if (isTv) 24.dp else 18.dp
    val spoken = (if (match != null) "המחצית השנייה מתחילה. " else "") + "חוזר ${toChannelText(ui.target.channelName)} בעוד ${MatchBreak.RETURN_COUNTDOWN_MS / 1000} שניות"
    Row(
        modifier = modifier
            .testTag("break_return_card")
            .graphicsLayer {
                alpha = appear.value
                translationY = (appear.value - 1f) * 32.dp.toPx()
            }
            .widthIn(max = if (isTv) 580.dp else 440.dp)
            .fillMaxWidth()
            .breakCardSurface(
                tint = if (match != null) PitchGreenContainer else CinemaGoldContainer.copy(alpha = 0.7f),
                border = accent.copy(alpha = 0.5f),
                signCenter = cardPadding + dialSize / 2,
                pitch = match != null
            )
            .onPreviewKeyEvent { event ->
                // Two buttons side by side, "return" on the right. Handled here so the remote
                // cannot wander from the card to the player's own buttons behind it.
                if (event.key.isOkKey() && !acceptsOk) return@onPreviewKeyEvent true
                if (event.key !in ARROWS) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    if (event.key == Key.DirectionLeft) runCatching { stayFocus.requestFocus() }
                    if (event.key == Key.DirectionRight) runCatching { returnFocus.requestFocus() }
                }
                true
            }
            .padding(cardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 24.dp else 16.dp)
    ) {
        ReturnDial(ui, seconds, dialSize, accent)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (match != null) "המחצית השנייה מתחילה" else "חוזר ${toChannelText(ui.target.channelName)}",
                style = if (isTv) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                color = PlatinumText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                }
            )
            Text(
                text = when {
                    match != null -> Bidi.pair(match.homeName, match.awayName) + " · " + Bidi.isolate(ui.target.channelName)
                    !nowTitle.isNullOrBlank() -> "עכשיו: ${Bidi.isolate(nowTitle)}"
                    else -> "הזמן שבחרת עבר"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (match != null) PlatinumText.copy(alpha = 0.86f) else SlateMutedText,
                // Long team names go to a second line rather than losing the channel.
                maxLines = if (match != null) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTv && !takesFocus) {
                    KeyHint("חזור", "כדי להישאר כאן")
                } else {
                    BreakButton(
                        "חזור עכשיו", accent, ObsidianCanvas,
                        Modifier.focusRequester(returnFocus).testTag("break_return_now"), onReturnNow
                    )
                    BreakButton(
                        "הישאר כאן", ObsidianSurfaceHighest, PlatinumText,
                        Modifier.focusRequester(stayFocus).testTag("break_stay"), onStay
                    )
                }
            }
        }
    }
}

/** Where the chooser starts: the likely length of an ad break. */
private const val USUAL_AD_BREAK_MIN = 3

/** An OK pressed this soon after a card appeared was meant for what was there before it. */
internal const val STRAY_OK_MS = 700L

private val ARROWS = setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)

/** A key of the remote and what it does here: the card is answered without taking the focus. */
@Composable
private fun KeyHint(keyName: String, does: String, keyFill: Color = ObsidianSurfaceHighest, keyInk: Color = PlatinumText) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = keyName,
            style = MaterialTheme.typography.labelMedium,
            color = keyInk,
            modifier = Modifier
                .background(keyFill, RoundedCornerShape(6.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        )
        Text(does, style = MaterialTheme.typography.labelLarge, color = PlatinumText, maxLines = 1)
    }
}

/** "מחצית. להחזיר אותך לתחילת המחצית השנייה?" */
@Composable
internal fun HalfTimeOfferCard(
    offer: HalfTimeOffer,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) = MatchOfferCard(
    label = "מחצית • ${Bidi.pair(offer.homeName, offer.awayName)}",
    question = "להחזיר אותך לתחילת המחצית השנייה?",
    accept = "כן, תחזיר אותי",
    tag = "half_time",
    onAccept = onAccept, onDismiss = onDismiss, modifier = modifier
)

/** "נכנסת באמצע. לראות מה פספסת?" */
@Composable
internal fun RecapOfferCard(
    offer: RecapOffer,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) = MatchOfferCard(
    label = "נכנסת באמצע • ${Bidi.pair(offer.fixture.homeNameHe, offer.fixture.awayNameHe)}",
    question = "לראות מה פספסת?",
    accept = "כן, תראה לי",
    tag = "recap",
    onAccept = onAccept, onDismiss = onDismiss, modifier = modifier
)

/**
 * Quiet: it takes no focus, and the player maps OK and Back to it while its own controls are
 * hidden. Names only, never the score.
 */
@Composable
private fun MatchOfferCard(
    label: String,
    question: String,
    accept: String,
    tag: String,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier
) {
    val isTv = LocalIsTvMode.current
    Row(
        modifier = modifier
            .testTag("${tag}_offer")
            .widthIn(max = if (isTv) 520.dp else 440.dp)
            .fillMaxWidth()
            .breakCardSurface(
                tint = PitchGreenContainer.copy(alpha = 0.8f),
                border = PitchGreen.copy(alpha = 0.45f),
                signCenter = (if (isTv) 20.dp else 16.dp) + 24.dp,
                pitch = true
            )
            .padding(if (isTv) 20.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(PitchGreenContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = PitchGreen, modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PitchGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = question,
                style = MaterialTheme.typography.titleLarge,
                color = PlatinumText,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 20.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTv) {
                    KeyHint("OK", accept, keyFill = PitchGreen, keyInk = ObsidianCanvas)
                    KeyHint("חזור", "לא תודה")
                } else {
                    BreakButton(accept, PitchGreen, ObsidianCanvas, Modifier.testTag("${tag}_accept"), onAccept)
                    BreakButton("לא תודה", ObsidianSurfaceHighest, PlatinumText, onClick = onDismiss)
                }
            }
        }
    }
}
