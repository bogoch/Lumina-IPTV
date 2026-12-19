package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

/** Strong ease-out for things the user triggers: starts fast, settles gently. */
val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** Drawers and side panels sliding in from an edge. */
val EaseDrawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
