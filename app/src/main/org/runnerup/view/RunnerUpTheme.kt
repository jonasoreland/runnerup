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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import org.runnerup.R

/** Colours that have no role in the Material colour scheme. */
@Immutable
data class RunnerUpColors(
    val statusBar: Color,
    val runBackground: Color,
    val onRunBackground: Color,
    val currentStepBackground: Color,
    val metricCard: Brush,
    val actionButton: Brush,
    val resumeButton: Brush,
    val stopButton: Brush,
    val lockedButton: Brush,
)

private val DarkRunnerUpColors = RunnerUpColors(
    statusBar = Color(0xFF424242),
    runBackground = Color.Black,
    onRunBackground = Color.White,
    currentStepBackground = Color(0xFF333333),
    metricCard = Brush.linearGradient(listOf(Color(0xDD000000), Color(0xDD2ECCFA))),
    actionButton = Brush.verticalGradient(listOf(Color(0xFF113366), Color(0xFF001122))),
    resumeButton = Brush.verticalGradient(listOf(Color(0xFF7FB883), Color(0xFF1B5934))),
    stopButton = Brush.verticalGradient(listOf(Color(0xFFAB5671), Color(0xFFAB373A))),
    lockedButton = Brush.verticalGradient(listOf(Color(0xFF555555), Color(0xFF222222))),
)

private val LocalRunnerUpColors = staticCompositionLocalOf { DarkRunnerUpColors }

object RunnerUpTheme {
    val colors: RunnerUpColors
        @Composable get() = LocalRunnerUpColors.current
}

@Composable
fun RunnerUpTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = colorResource(R.color.colorPrimary),
        onPrimary = Color.White,
        primaryContainer = colorResource(R.color.colorPrimaryFab),
        onPrimaryContainer = Color.White,
        secondary = colorResource(R.color.colorAccent),
        onSecondary = Color.Black,
        background = Color(0xFF121212),
        onBackground = colorResource(R.color.colorText),
        surface = colorResource(R.color.subsectionBg),
        onSurface = colorResource(R.color.colorText),
        surfaceVariant = colorResource(R.color.subsectionBg),
        onSurfaceVariant = colorResource(R.color.colorTextSecondary),
        outlineVariant = Color(0x33FFFFFF),
        error = Color(0xFFAB373A),
        onError = Color.White,
    )

    CompositionLocalProvider(LocalRunnerUpColors provides DarkRunnerUpColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
