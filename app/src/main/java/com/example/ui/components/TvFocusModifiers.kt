package com.example.ui.components

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.FocusGlowRing
import com.example.ui.theme.TvFocusOverlay

val LocalIsTvMode = compositionLocalOf { false }
val LocalIsInPipMode = compositionLocalOf { false }
val LocalAutoPipSetter = compositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Unified touch + Android TV D-Pad focusable modifier, and the app's one TV focus style:
 * a white ring, a light overlay on top of the item's own colours and (for cards that
 * ask for it with [tvScale]) a small zoom. Handles D-Pad Center / Enter activation and
 * touch long-press / TV Menu key for quick action menus.
 *
 * Put the item's own background, border and clip AFTER this modifier, never before it:
 * anything before it is not zoomed, so the ring and the item drift apart (the "box inside
 * the ring" look). TvFocusStyleGuardTest fails the build when that order comes back.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.luminaInteractive(
    shape: Shape = RoundedCornerShape(14.dp),
    tvScale: Float = 1.05f,
    unfocusedBorderColor: Color = Color.Transparent,
    unfocusedBorderWidth: Dp = 1.dp,
    onFocused: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val isTv = LocalIsTvMode.current
    val focusReturn = if (isTv) LocalFocusReturn.current else null
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val keyPress = remember { DpadPressState() }
    val touchPressed by interactionSource.collectIsPressedAsState()
    // Press feedback the moment OK goes down (or a finger touches), not only when the screen
    // changes on release: the item dips to 97% while held.
    val pressed = keyPress.isDown || touchPressed

    val focusScale = if (isFocused) (if (isTv) tvScale else 1.02f) else 1f
    val targetScale = if (pressed) focusScale * 0.97f else focusScale
    // The zoom and ring colour are read only while drawing (graphicsLayer / draw lambdas), not
    // during composition: before, every frame of the focus animation recomposed the whole item
    // (texts, logo, everything inside it) for the item gaining focus and the one losing it, which
    // made moving through lists with the remote stutter on weak TV sticks.
    val scale = animateFloatAsState(
        targetValue = targetScale,
        // No bounce: an overshooting zoom makes the ring wobble, and costs frames on weak sticks.
        // Fast going down, softer coming back.
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (pressed) 3000f else Spring.StiffnessMedium
        ),
        label = "tvFocusScale"
    )

    val borderColor = animateColorAsState(
        targetValue = if (isFocused) FocusGlowRing else unfocusedBorderColor,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tvFocusBorder"
    )
    val borderWidth = if (isFocused) (if (isTv) 2.5.dp else 2.dp) else unfocusedBorderWidth

    this
        .zIndex(if (isFocused) 4f else 0f)
        .graphicsLayer {
            val s = scale.value
            scaleX = s
            scaleY = s
        }
        // No shadow: on TV it showed through see-through items as a dark box, shifted
        // down from the ring.
        .clip(shape)
        .focusRing(borderWidth, { borderColor.value }, shape)
        .then(
            if (isFocused && isTv) {
                Modifier.drawWithContent {
                    drawContent()
                    drawRect(TvFocusOverlay)
                }
            } else {
                Modifier
            }
        )
        .onFocusChanged { state ->
            if (state.isFocused) {
                onFocused?.invoke()
            } else {
                // A long press can open a dialog that takes focus; its KeyUp never comes back here.
                keyPress.reset()
            }
        }
        .onPreviewKeyEvent { event ->
            // OK/Enter is handled here on both KeyDown and KeyUp, so clickable never
            // sees the KeyDown. Before, only KeyUp was consumed: clickable started a
            // press on KeyDown and never got the KeyUp to end it, so the pressed
            // highlight stayed on every item that was ever clicked with the remote.
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    keyPress.handle(event, onClick, onLongClick)
                    true
                }
                Key.Menu, Key.Info -> {
                    if (onLongClick != null && event.type == KeyEventType.KeyUp) {
                        onLongClick()
                    }
                    onLongClick != null
                }
                else -> false
            }
        }
        .remembersFocus(focusReturn)
        .combinedClickable(
            interactionSource = interactionSource,
            // On TV the ring above is the only focus sign; the ripple's own focus
            // layer drew a second, differently sized box inside it.
            indication = if (isTv) null else androidx.compose.material3.ripple(),
            onClick = onClick,
            onLongClick = onLongClick
        )
        .focusable(interactionSource = interactionSource)
}

/**
 * Same look as Modifier.border (a stroke inside the bounds, drawn over the content), but the
 * colour is read while drawing, so an animated colour redraws the ring without recomposing.
 */
private fun Modifier.focusRing(width: Dp, color: () -> Color, shape: Shape): Modifier =
    drawWithCache {
        val strokePx = width.toPx()
        val half = strokePx / 2f
        val inner = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f))
        val outline = shape.createOutline(inner, layoutDirection, this)
        val stroke = Stroke(width = strokePx)
        onDrawWithContent {
            drawContent()
            val c = color()
            if (strokePx > 0f && c.alpha > 0f) {
                translate(half, half) { drawOutline(outline, c, style = stroke) }
            }
        }
    }

/**
 * Tracks one OK/Enter press from the remote: a short press clicks on release,
 * holding the key (auto-repeat) long-clicks once and the release is then ignored.
 */
internal class DpadPressState {
    private var down = false
    private var longFired = false

    /** True while OK/Enter is held (observable, drives the press dip). */
    var isDown by mutableStateOf(false)
        private set

    fun reset() {
        down = false
        isDown = false
        longFired = false
    }

    fun handle(event: androidx.compose.ui.input.key.KeyEvent, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
        when (event.type) {
            KeyEventType.KeyDown -> {
                val repeat = event.nativeKeyEvent.repeatCount
                if (repeat == 0) {
                    down = true
                    isDown = true
                    longFired = false
                } else if (down && !longFired && onLongClick != null) {
                    longFired = true
                    isDown = false
                    onLongClick()
                }
            }
            KeyEventType.KeyUp -> {
                val wasDown = down
                val wasLong = longFired
                down = false
                isDown = false
                longFired = false
                if (wasDown && !wasLong) onClick()
            }
            else -> Unit
        }
    }
}

/**
 * Material buttons, icon buttons, chips and switches show focus with their ripple's
 * "focused" layer, which by default is ~10% and almost invisible from the couch.
 * On TV this makes that layer a clear white highlight, so every Material control
 * matches the luminaInteractive focus look without touching each call site.
 * Also bumps the smallest text styles on TV for reading from across the room.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
fun ProvideTvFocusIndication(isTv: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
    if (!isTv) {
        content()
        return
    }
    @Suppress("DEPRECATION")
    val config = remember {
        androidx.compose.material3.RippleConfiguration(
            color = Color.White,
            rippleAlpha = androidx.compose.material.ripple.RippleAlpha(
                draggedAlpha = 0.16f,
                focusedAlpha = 0.24f,
                hoveredAlpha = 0.08f,
                pressedAlpha = 0.20f
            )
        )
    }
    // The smallest text styles were sized for a phone held at arm's length; from the couch
    // they are unreadable, so on TV they get a little bigger.
    val base = androidx.compose.material3.MaterialTheme.typography
    val tvTypography = remember(base) {
        base.copy(
            labelSmall = base.labelSmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
            labelMedium = base.labelMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            bodySmall = base.bodySmall.copy(fontSize = 14.sp, lineHeight = 19.sp),
            bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp)
        )
    }
    androidx.compose.material3.MaterialTheme(
        colorScheme = androidx.compose.material3.MaterialTheme.colorScheme,
        shapes = androidx.compose.material3.MaterialTheme.shapes,
        typography = tvTypography
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalRippleConfiguration provides config,
            content = content
        )
    }
}

/**
 * Phone only: reserves a 48dp touch area around a smaller round button (36-40dp) so a finger
 * can't miss it or hit its neighbour. The visible circle keeps its size; TV is unchanged.
 * Put it before the button's own size.
 */
fun Modifier.phoneTouchTarget(): Modifier = composed {
    if (LocalIsTvMode.current) this else this.minimumInteractiveComponentSize()
}
