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
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.util.Formatter
import org.runnerup.util.SafeParse

class ManualComposeHost(
    context: Context,
    state: StateFlow<ManualUiState>,
    formatter: Formatter,
    actions: ManualScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        keepKeyboardClosedAtStart()
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                ManualScreen(uiState, formatter, actions)
            }
        }
    }
}

interface ManualScreenActions {
    fun onNavigateUp()

    fun onSave()

    fun onSportSelected(sport: Int)

    fun onDateClick()

    fun onTimeClick()

    fun onDurationChanged(seconds: Long)

    fun onDistanceChanged(meters: Long)

    fun onNotesChanged(notes: String)
}

private enum class ManualDialog { SPORT, DURATION, DISTANCE }

@Composable
fun ManualScreen(state: ManualUiState, formatter: Formatter, actions: ManualScreenActions) {
    val context = LocalContext.current
    val margin = dimensionResource(R.dimen.activity_margin)
    val start = Date(state.startTimeMillis)
    val duration = if (state.durationSeconds == 0L) {
        "00:00:00"
    } else {
        DateUtils.formatElapsedTime(state.durationSeconds)
    }
    var dialog by remember { mutableStateOf<ManualDialog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.Manual_activity_title),
            onNavigateUp = actions::onNavigateUp,
        ) {
            TextButton(onClick = actions::onSave) {
                Text(
                    text = stringResource(CommonR.string.Save).allCaps(),
                    color = RunnerUpTheme.colors.onAppBar,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.systemBars.union(WindowInsets.ime)
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
        ) {
            // The notes fill the rest of the screen, and the screen scrolls if it is too small
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .height(IntrinsicSize.Max)
                    .padding(start = margin, end = margin, bottom = margin),
            ) {
                SettingRow(
                    label = stringResource(CommonR.string.Sport),
                    value = state.sports.getOrElse(state.sport) { "" },
                    onClick = { dialog = ManualDialog.SPORT },
                )
                SettingRow(
                    label = stringResource(CommonR.string.Date),
                    value = DateFormat.getDateFormat(context).format(start),
                    onClick = actions::onDateClick,
                )
                SettingRow(
                    label = stringResource(CommonR.string.Start_hour),
                    value = DateFormat.getTimeFormat(context).format(start),
                    onClick = actions::onTimeClick,
                )
                SettingRow(
                    label = stringResource(CommonR.string.Duration),
                    value = duration,
                    onClick = { dialog = ManualDialog.DURATION },
                )
                SettingRow(
                    label = stringResource(CommonR.string.Distance),
                    value = if (state.distanceMeters == 0L) {
                        ""
                    } else {
                        "${state.distanceMeters} ${stringResource(CommonR.string.metrics_distance_m)}"
                    },
                    onClick = { dialog = ManualDialog.DISTANCE },
                )
                state.speed?.let { speed ->
                    // Follows from the duration and the distance
                    SettingRow(
                        label = stringResource(CommonR.string.pace),
                        value = formatter.formatVelocityByPreferredUnit(
                            Formatter.Format.TXT_SHORT,
                            speed,
                        ),
                        enabled = false,
                        onClick = {},
                    )
                }
                NotesField(
                    notes = state.notes,
                    hint = stringResource(CommonR.string.Add_workout_notes),
                    onNotesChanged = actions::onNotesChanged,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }
    }

    when (dialog) {
        ManualDialog.SPORT -> SingleChoiceDialog(
            title = stringResource(CommonR.string.Sport),
            options = state.sports,
            selectedIndex = state.sport,
            onDismiss = { dialog = null },
            onSelect = {
                dialog = null
                actions.onSportSelected(it)
            },
        )

        ManualDialog.DURATION -> DurationPickerDialog(
            title = stringResource(CommonR.string.Duration),
            initialValue = duration,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                actions.onDurationChanged(SafeParse.parseSeconds(it, 0))
            },
        )

        ManualDialog.DISTANCE -> DistancePickerDialog(
            title = stringResource(CommonR.string.Distance),
            initialMeters = state.distanceMeters,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                actions.onDistanceChanged(it)
            },
        )

        null -> {}
    }
}
