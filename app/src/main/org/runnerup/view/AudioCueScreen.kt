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

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.common.R as CommonR

/** Shows the settings of one audio cue scheme. Another scheme needs a new host. */
class AudioCueComposeHost(
    context: Context,
    schemes: List<String>,
    selectedScheme: Int,
    preferences: StateFlow<List<PreferenceRow>>,
    actions: AudioCueScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val rows by preferences.collectAsState()
            RunnerUpTheme {
                AudioCueScreen(schemes, selectedScheme, rows, actions)
            }
        }
    }
}

interface AudioCueScreenActions {
    fun onSchemeSelected(index: Int)

    fun onNewScheme()

    fun onDeleteScheme()

    fun onPreferenceClick(index: Int)
}

/** The first scheme is the default one, which cannot be deleted. */
@Composable
fun AudioCueScreen(
    schemes: List<String>,
    selectedScheme: Int,
    preferences: List<PreferenceRow>,
    actions: AudioCueScreenActions,
) {
    val label = stringResource(CommonR.string.Audio_cue_settings)
    val horizontalInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
    var showSchemeDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(title = stringResource(CommonR.string.app_name)) {
            OverflowMenu(
                listOf(
                    MenuEntry(
                        text = stringResource(CommonR.string.New_settings),
                        onClick = actions::onNewScheme,
                    ),
                    MenuEntry(
                        text = stringResource(CommonR.string.Delete_settings),
                        enabled = selectedScheme != 0,
                        onClick = actions::onDeleteScheme,
                    ),
                ),
            )
        }
        SettingRow(
            label = label,
            value = schemes.getOrElse(selectedScheme) { "" },
            onClick = { showSchemeDialog = true },
            modifier = Modifier.windowInsetsPadding(horizontalInsets),
        )
        PreferenceList(
            rows = preferences,
            onClick = actions::onPreferenceClick,
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(horizontalInsets),
        )
    }

    if (showSchemeDialog) {
        SingleChoiceDialog(
            title = label,
            options = schemes,
            selectedIndex = selectedScheme,
            onDismiss = { showSchemeDialog = false },
            onSelect = {
                showSchemeDialog = false
                actions.onSchemeSelected(it)
            },
        )
    }
}
