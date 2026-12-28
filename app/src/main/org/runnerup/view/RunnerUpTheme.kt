/*
 * Copyright (C) 2026 RunnerUp contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.view

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.runnerup.R

/** Colours that have no role in the Material colour scheme. */
@Immutable
data class RunnerUpColors(
    val appBar: Color,
    val onAppBar: Color,
    val statusBar: Color,
    val runBackground: Color,
    val onRunBackground: Color,
    val stepBackground: Color,
    val metricCard: Brush,
    val actionButton: Brush,
    val resumeButton: Brush,
    val stopButton: Brush,
    val lockedButton: Brush,
    val disabledButton: Brush,
    val onDisabledButton: Color,
    val plainButton: Color,
)

private val DarkRunnerUpColors = RunnerUpColors(
    appBar = Color(0xFF004282),
    onAppBar = Color.White,
    statusBar = Color(0xFF424242),
    runBackground = Color(0xFF303030),
    onRunBackground = Color.White,
    stepBackground = Color.Black,
    metricCard = Brush.linearGradient(
        colors = listOf(Color(0xDD000000), Color(0xDD2ECCFA)),
        start = Offset(Float.POSITIVE_INFINITY, 0f),
        end = Offset(0f, Float.POSITIVE_INFINITY),
    ),
    actionButton = Brush.verticalGradient(listOf(Color(0xFF113366), Color(0xFF001122))),
    resumeButton = Brush.verticalGradient(listOf(Color(0xFF7FB883), Color(0xFF1B5934))),
    stopButton = Brush.verticalGradient(listOf(Color(0xFFAB5671), Color(0xFFAB373A))),
    lockedButton = Brush.verticalGradient(listOf(Color(0xFF555555), Color(0xFF222222))),
    disabledButton = Brush.verticalGradient(listOf(Color(0xFF777777), Color(0xFF171717))),
    onDisabledButton = Color(0xFF9D9FA2),
    plainButton = Color(0xFF5A595B),
)

// The sizes of menus and dialogs, in that order
private val RunnerUpShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp),
)

// Dialog titles, and text without a style, look the same as in the Android views
private val RunnerUpTypography = Typography(
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(
        fontSize = 14.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = true),
    ),
)

// A touched item turns lighter, as in the dark AppCompat theme
private const val HighlightAlpha = 0.25f

@OptIn(ExperimentalMaterial3Api::class)
private val RunnerUpRipple = RippleConfiguration(
    color = Color.White,
    rippleAlpha = RippleAlpha(
        draggedAlpha = HighlightAlpha,
        focusedAlpha = HighlightAlpha,
        hoveredAlpha = HighlightAlpha / 2,
        pressedAlpha = HighlightAlpha,
    ),
)

private val LocalRunnerUpColors = staticCompositionLocalOf { DarkRunnerUpColors }

object RunnerUpTheme {
    val colors: RunnerUpColors
        @Composable get() = LocalRunnerUpColors.current
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunnerUpTheme(content: @Composable () -> Unit) {
    // Same as the AppCompat theme of the screens that are not in Compose
    val accent = colorResource(R.color.colorAccent)
    val dialog = Color(0xFF424242)
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
        primaryContainer = colorResource(R.color.colorPrimaryFab),
        onPrimaryContainer = Color.White,
        secondary = accent,
        onSecondary = Color.Black,
        background = Color(0xFF303030),
        onBackground = colorResource(R.color.colorText),
        surface = colorResource(R.color.subsectionBg),
        onSurface = colorResource(R.color.colorText),
        surfaceVariant = colorResource(R.color.subsectionBg),
        onSurfaceVariant = colorResource(R.color.colorTextSecondary),
        // The background of menus
        surfaceContainer = Color(0xFF303030),
        surfaceContainerHigh = dialog,
        surfaceContainerHighest = dialog,
        outlineVariant = Color(0x1FFFFFFF),
        error = Color(0xFFAB373A),
        onError = Color.White,
    )

    CompositionLocalProvider(LocalRunnerUpColors provides DarkRunnerUpColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = RunnerUpShapes,
            typography = RunnerUpTypography,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                LocalRippleConfiguration provides RunnerUpRipple,
                content = content,
            )
        }
    }
}
