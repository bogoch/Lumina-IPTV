package com.example.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SlateMutedText

/**
 * Colours for every Switch. Material draws an off switch's thumb and border in the theme's outline,
 * which here is nearly the card's colour, so "off" could not be seen. The "on" look is Material's.
 */
@Composable
fun luminaSwitchColors(
    checkedThumbColor: Color = MaterialTheme.colorScheme.onPrimary,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary
): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = checkedThumbColor,
    checkedTrackColor = checkedTrackColor,
    uncheckedThumbColor = SlateMutedText,
    uncheckedBorderColor = SlateMutedText
)
