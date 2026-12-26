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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import org.runnerup.R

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
        error = Color(0xFFAB373A),
        onError = Color.White,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
