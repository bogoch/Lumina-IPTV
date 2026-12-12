package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.FocusGlowRing

val LocalIsTvMode = compositionLocalOf { false }
val LocalIsInPipMode = compositionLocalOf { false }
val LocalAutoPipSetter = compositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Unified touch + Android TV D-Pad focusable modifier.
 * When focused via TV remote (or keyboard), applies a crisp glowing border,
 * spring zoom scale, elevated shadow, and handles D-Pad Center / Enter activation
 * as well as touch long-press / TV Menu key for quick action menus.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.luminaInteractive(
    shape: Shape = RoundedCornerShape(16.dp),
    tvScale: Float = 1.05f,
    unfocusedBorderColor: Color = Color.Transparent,
    unfocusedBorderWidth: Dp = 1.dp,
    focusShadow: Boolean = true,
    focusedBackground: Color = Color.Transparent,
    onFocused: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val isTv = LocalIsTvMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val keyPress = remember { DpadPressState() }

    val targetScale = if (isFocused) (if (isTv) tvScale else 1.02f) else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tvFocusScale"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) FocusGlowRing else unfocusedBorderColor,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tvFocusBorder"
    )
    val borderWidth = if (isFocused) (if (isTv) 2.5.dp else 2.dp) else unfocusedBorderWidth

    this
        .zIndex(if (isFocused) 4f else 0f)
        .scale(scale)
        .then(
            if (isFocused && focusShadow) {
                Modifier.shadow(
                    elevation = if (isTv) 18.dp else 8.dp,
                    shape = shape,
                    ambientColor = MaterialTheme.colorScheme.primary,
                    spotColor = MaterialTheme.colorScheme.primary
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(if (isFocused && focusedBackground != Color.Transparent) Modifier.background(focusedBackground) else Modifier)
        .border(borderWidth, borderColor, shape)
        .onFocusChanged { state ->
            if (state.isFocused) {
                onFocused?.invoke()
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
 * Tracks one OK/Enter press from the remote: a short press clicks on release,
 * holding the key (auto-repeat) long-clicks once and the release is then ignored.
 */
internal class DpadPressState {
    private var down = false
    private var longFired = false

    fun handle(event: androidx.compose.ui.input.key.KeyEvent, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
        when (event.type) {
            KeyEventType.KeyDown -> {
                val repeat = event.nativeKeyEvent.repeatCount
                if (repeat == 0) {
                    down = true
                    longFired = false
                } else if (down && !longFired && onLongClick != null) {
                    longFired = true
                    onLongClick()
                }
            }
            KeyEventType.KeyUp -> {
                val wasDown = down
                val wasLong = longFired
                down = false
                longFired = false
                if (wasDown && !wasLong) onClick()
            }
            else -> Unit
        }
    }
}
