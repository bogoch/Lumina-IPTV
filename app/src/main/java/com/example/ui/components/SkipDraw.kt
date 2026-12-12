package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

/**
 * Stops drawing this content (and everything inside it) while [skip] is true. The content stays
 * composed and laid out, so its state, scroll position and focus are kept. Used for the main
 * screens while a full-screen player covers them: nobody sees them, but drawing them under the
 * video every frame slows weak TV sticks.
 */
fun Modifier.skipDrawWhen(skip: Boolean): Modifier =
    if (skip) this.drawWithContent { } else this
