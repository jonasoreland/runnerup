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
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.common.R as CommonR

/** The chart is an Android view, owned by the activity. */
class HRSettingsComposeHost(
    context: Context,
    state: StateFlow<HRSettingsUiState>,
    actions: HRSettingsScreenActions,
    chart: View,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                HRSettingsScreen(uiState, actions, chart)
            }
        }
    }
}

interface HRSettingsScreenActions {
    fun onNavigateUp()

    fun onConfigureZones()

    fun onClear()

    fun onMenuOptionClick(option: HRMenuOption)

    fun onScan()

    /** Connects, or disconnects if there is a connection. */
    fun onConnect()
}

@Composable
fun HRSettingsScreen(state: HRSettingsUiState, actions: HRSettingsScreenActions, chart: View) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.Heart_Rate_Monitor),
            onNavigateUp = actions::onNavigateUp,
        ) {
            OverflowMenu(
                listOf(
                    MenuEntry(
                        text = stringResource(CommonR.string.Configure_heart_rate_zones),
                        onClick = actions::onConfigureZones,
                    ),
                    MenuEntry(
                        text = stringResource(CommonR.string.Clear_HR_settings),
                        onClick = actions::onClear,
                    ),
                ) + state.menuOptions.map {
                    MenuEntry(
                        text = it.text,
                        checked = it.checked,
                        onClick = { actions.onMenuOptionClick(it) },
                    )
                },
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                ),
        ) {
            DeviceCard(state)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(8.dp),
            ) {
                AndroidView(
                    factory = { chart },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
                if (state.batteryLevel != null) {
                    Text(
                        text = "${stringResource(CommonR.string.Battery_level)}: ${state.batteryLevel}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Text(
                    text = state.log,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        // Only for debugging, a screen reader skips it
                        .clearAndSetSemantics {},
                )
            }
            GradientButton(
                text = stringResource(CommonR.string.Scan),
                brush = RunnerUpTheme.colors.actionButton,
                onClick = actions::onScan,
                enabled = state.scanEnabled,
                modifier = Modifier.fillMaxWidth(),
            )
            GradientButton(
                text = stringResource(
                    when (state.connection) {
                        HRConnection.DISCONNECTED -> CommonR.string.Connect
                        HRConnection.CONNECTING -> CommonR.string.Connecting
                        HRConnection.CONNECTED -> CommonR.string.Disconnect
                    },
                ),
                brush = RunnerUpTheme.colors.resumeButton,
                onClick = actions::onConnect,
                enabled = state.connectEnabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DeviceCard(state: HRSettingsUiState) {
    val color = RunnerUpTheme.colors.onRunBackground
    Column(modifier = Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp)) {
        Row(modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = stringResource(CommonR.string.Device),
                color = color,
                fontSize = 15.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(CommonR.string.Heart_rate),
                color = color,
                fontSize = 15.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(RunnerUpTheme.colors.metricCard)
                .border(2.dp, color, CardShape)
                // The space above was an empty title
                .padding(start = 10.dp, top = 22.dp, end = 10.dp, bottom = 2.dp),
        ) {
            Text(
                text = state.deviceName,
                color = color,
                fontSize = 20.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = state.heartRate,
                color = color,
                fontSize = 20.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
