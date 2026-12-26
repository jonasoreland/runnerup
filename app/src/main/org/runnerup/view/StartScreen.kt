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
import android.widget.LinearLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants.DB
import org.runnerup.util.SafeParse
import org.runnerup.widget.DistancePicker
import org.runnerup.widget.DurationPicker
import org.runnerup.widget.NumberPicker

data class StartScreenActions(
    val onTabSelected: (Int) -> Unit = {},
    val onSportSelected: (Int) -> Unit = {},
    val onBasicAudioSelected: (String) -> Unit = {},
    val onBasicTargetTypeSelected: (Int) -> Unit = {},
    val onBasicTargetPaceChanged: (String) -> Unit = {},
    val onBasicTargetHrzSelected: (Int) -> Unit = {},
    val onIntervalAudioSelected: (String) -> Unit = {},
    val onIntervalRepetitionsChanged: (String) -> Unit = {},
    val onIntervalTypeSelected: (Int) -> Unit = {},
    val onIntervalTimeChanged: (String) -> Unit = {},
    val onIntervalDistanceChanged: (String) -> Unit = {},
    val onIntervalRestTypeSelected: (Int) -> Unit = {},
    val onIntervalRestTimeChanged: (String) -> Unit = {},
    val onIntervalRestDistanceChanged: (String) -> Unit = {},
    val onAdvancedAudioSelected: (String) -> Unit = {},
    val onAdvancedWorkoutSelected: (String) -> Unit = {},
    val onAdvancedWorkoutChanged: () -> Unit = {},
    val onToggleStatusDetails: () -> Unit = {},
    val onGpsEnableClick: () -> Unit = {},
    val onStartWorkout: () -> Unit = {},
)

@Composable
fun StartScreen(
    state: StartUiState,
    actions: StartScreenActions = StartScreenActions(),
) {
    val activityMargin = dimensionResource(R.dimen.activity_margin)
    val fabBottomMargin by animateDpAsState(
        targetValue = if (state.statusDetailsShown) {
            dimensionResource(R.dimen.fab_margin_68row)
        } else {
            dimensionResource(R.dimen.fab_margin_44row)
        },
        label = "fabBottomMargin",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SportToolbar(
            sports = state.sports,
            selectedIndex = state.selectedSportIndex,
            onSportSelected = actions.onSportSelected,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(
                    selectedTabIndex = state.selectedTab,
                    containerColor = colorResource(R.color.subsectionBg),
                    contentColor = colorResource(R.color.colorText),
                ) {
                    Tab(
                        selected = state.selectedTab == 0,
                        onClick = { actions.onTabSelected(0) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text(stringResource(CommonR.string.Basic)) },
                    )
                    Tab(
                        selected = state.selectedTab == 1,
                        onClick = { actions.onTabSelected(1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text(stringResource(CommonR.string.Interval)) },
                    )
                    Tab(
                        selected = state.selectedTab == 2,
                        onClick = { actions.onTabSelected(2) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text(stringResource(CommonR.string.Advanced)) },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (state.selectedTab) {
                        0 -> BasicTabContent(state, actions)
                        1 -> IntervalTabContent(state, actions)
                        else -> AdvancedTabContent(state, actions)
                    }
                }

                StartStatusBar(
                    state = state,
                    onToggleDetails = actions.onToggleStatusDetails,
                    onGpsEnableClick = actions.onGpsEnableClick,
                )
            }

            if (state.startButtonVisible) {
                FloatingActionButton(
                    onClick = actions.onStartWorkout,
                    containerColor = colorResource(R.color.colorPrimaryFab),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = activityMargin, end = 16.dp, bottom = fabBottomMargin),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_start_white_24dp),
                        contentDescription = stringResource(CommonR.string.Start),
                    )
                }
            }
        }
    }
}

@Composable
private fun SportToolbar(
    sports: List<String>,
    selectedIndex: Int,
    onSportSelected: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = sports.getOrElse(selectedIndex) { "" }

    Surface(
        color = colorResource(R.color.colorPrimary),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(enabled = sports.isNotEmpty()) { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = selectedLabel,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "▾",
                    color = Color.White,
                    fontSize = 14.sp,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                sports.forEachIndexed { index, label ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            onSportSelected(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BasicTabContent(
    state: StartUiState,
    actions: StartScreenActions,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    var showAudioDialog by remember { mutableStateOf(false) }
    var showTargetTypeDialog by remember { mutableStateOf(false) }
    var showPaceDialog by remember { mutableStateOf(false) }
    var showHrzDialog by remember { mutableStateOf(false) }

    val selectedTargetIndex = state.targetTypeValues.indexOf(state.basicTargetType).coerceAtLeast(0)
    val selectedTargetLabel = state.targetTypeLabels.getOrElse(selectedTargetIndex) { "" }
    val selectedHrzLabel = state.hrZones.getOrElse(state.basicTargetHrzIndex) { "" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(margin),
    ) {
        SettingRow(
            label = stringResource(CommonR.string.Audio_cue_settings),
            value = state.basicAudioScheme,
            onClick = { showAudioDialog = true },
        )
        SettingRow(
            label = stringResource(CommonR.string.Target),
            value = selectedTargetLabel,
            onClick = { showTargetTypeDialog = true },
        )
        when (state.basicTargetType) {
            DB.DIMENSION.HRZ -> {
                SettingRow(
                    label = stringResource(CommonR.string.Target_heart_rate_zone),
                    value = selectedHrzLabel,
                    enabled = state.hrZones.isNotEmpty(),
                    onClick = { showHrzDialog = true },
                )
            }
            DB.DIMENSION.PACE -> {
                SettingRow(
                    label = stringResource(CommonR.string.Target_pace_HHMMSS),
                    value = state.basicTargetPace,
                    enabled = true,
                    onClick = { showPaceDialog = true },
                )
            }
            else -> {
                SettingRow(
                    label = stringResource(CommonR.string.Target_pace_HHMMSS),
                    value = state.basicTargetPace,
                    enabled = false,
                    onClick = {},
                )
            }
        }
    }

    if (showAudioDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Audio_cue_settings),
            options = state.basicAudioSchemes,
            selectedIndex = state.basicAudioSchemes.indexOf(state.basicAudioScheme).coerceAtLeast(0),
            onDismiss = { showAudioDialog = false },
            onSelect = { index ->
                showAudioDialog = false
                actions.onBasicAudioSelected(state.basicAudioSchemes[index])
            },
        )
    }
    if (showTargetTypeDialog) {
        val disabled = if (state.hrzDisabled) {
            val hrzIdx = state.targetTypeValues.indexOf(DB.DIMENSION.HRZ)
            if (hrzIdx >= 0) setOf(hrzIdx) else emptySet()
        } else {
            emptySet()
        }
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Target),
            options = state.targetTypeLabels,
            selectedIndex = selectedTargetIndex,
            disabledIndices = disabled,
            onDismiss = { showTargetTypeDialog = false },
            onSelect = { index ->
                showTargetTypeDialog = false
                val value = state.targetTypeValues.getOrElse(index) { -1 }
                actions.onBasicTargetTypeSelected(value)
            },
        )
    }
    if (showPaceDialog) {
        DurationPickerDialog(
            title = stringResource(CommonR.string.Target_pace_HHMMSS),
            initialValue = state.basicTargetPace,
            onDismiss = { showPaceDialog = false },
            onConfirm = { newValue ->
                showPaceDialog = false
                actions.onBasicTargetPaceChanged(newValue)
            },
        )
    }
    if (showHrzDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Target_heart_rate_zone),
            options = state.hrZones,
            selectedIndex = state.basicTargetHrzIndex.coerceIn(0, (state.hrZones.size - 1).coerceAtLeast(0)),
            onDismiss = { showHrzDialog = false },
            onSelect = { index ->
                showHrzDialog = false
                actions.onBasicTargetHrzSelected(index)
            },
        )
    }
}

@Composable
private fun IntervalTabContent(
    state: StartUiState,
    actions: StartScreenActions,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    val fabMargin = dimensionResource(R.dimen.margin_for_fab)
    var showAudioDialog by remember { mutableStateOf(false) }
    var showRepsDialog by remember { mutableStateOf(false) }
    var showIntervalTypeDialog by remember { mutableStateOf(false) }
    var showIntervalTimeDialog by remember { mutableStateOf(false) }
    var showIntervalDistanceDialog by remember { mutableStateOf(false) }
    var showRestTypeDialog by remember { mutableStateOf(false) }
    var showRestTimeDialog by remember { mutableStateOf(false) }
    var showRestDistanceDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = margin, top = margin, end = margin, bottom = fabMargin),
    ) {
        SettingRow(
            label = stringResource(CommonR.string.Audio_cue_settings),
            value = state.intervalAudioScheme,
            onClick = { showAudioDialog = true },
        )
        SettingRow(
            label = stringResource(CommonR.string.Repetitions),
            value = state.intervalRepetitions,
            onClick = { showRepsDialog = true },
        )
        SettingRow(
            label = stringResource(CommonR.string.Interval_type),
            value = state.intervalTypeLabels.getOrElse(state.intervalType) { "" },
            onClick = { showIntervalTypeDialog = true },
        )
        if (state.intervalType == 0) {
            SettingRow(
                label = "",
                value = state.intervalTime,
                onClick = { showIntervalTimeDialog = true },
            )
        } else {
            SettingRow(
                label = "",
                value = state.intervalDistanceDisplay,
                onClick = { showIntervalDistanceDialog = true },
            )
        }
        SettingRow(
            label = stringResource(CommonR.string.Rest_type),
            value = state.intervalTypeLabels.getOrElse(state.intervalRestType) { "" },
            onClick = { showRestTypeDialog = true },
        )
        if (state.intervalRestType == 0) {
            SettingRow(
                label = "",
                value = state.intervalRestTime,
                onClick = { showRestTimeDialog = true },
            )
        } else {
            SettingRow(
                label = "",
                value = state.intervalRestDistanceDisplay,
                onClick = { showRestDistanceDialog = true },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = true,
                    onCheckedChange = null,
                    enabled = false,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CommonR.string.warm_up),
                    color = colorResource(R.color.colorTextSecondary),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = true,
                    onCheckedChange = null,
                    enabled = false,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CommonR.string.cool_down),
                    color = colorResource(R.color.colorTextSecondary),
                )
            }
        }
    }

    if (showAudioDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Audio_cue_settings),
            options = state.intervalAudioSchemes,
            selectedIndex = state.intervalAudioSchemes.indexOf(state.intervalAudioScheme).coerceAtLeast(0),
            onDismiss = { showAudioDialog = false },
            onSelect = { index ->
                showAudioDialog = false
                actions.onIntervalAudioSelected(state.intervalAudioSchemes[index])
            },
        )
    }
    if (showRepsDialog) {
        NumberPickerDialog(
            title = stringResource(CommonR.string.Repetitions),
            initialValue = SafeParse.parseInt(state.intervalRepetitions, 8),
            onDismiss = { showRepsDialog = false },
            onConfirm = { newValue ->
                showRepsDialog = false
                actions.onIntervalRepetitionsChanged(newValue.toString())
            },
        )
    }
    if (showIntervalTypeDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Interval_type),
            options = state.intervalTypeLabels,
            selectedIndex = state.intervalType.coerceIn(0, (state.intervalTypeLabels.size - 1).coerceAtLeast(0)),
            onDismiss = { showIntervalTypeDialog = false },
            onSelect = { index ->
                showIntervalTypeDialog = false
                actions.onIntervalTypeSelected(index)
            },
        )
    }
    if (showIntervalTimeDialog) {
        DurationPickerDialog(
            title = stringResource(CommonR.string.Interval_type),
            initialValue = state.intervalTime,
            onDismiss = { showIntervalTimeDialog = false },
            onConfirm = { newValue ->
                showIntervalTimeDialog = false
                actions.onIntervalTimeChanged(newValue)
            },
        )
    }
    if (showIntervalDistanceDialog) {
        DistancePickerDialog(
            title = stringResource(CommonR.string.Interval_type),
            initialMeters = SafeParse.parseLong(state.intervalDistance, 1000L),
            onDismiss = { showIntervalDistanceDialog = false },
            onConfirm = { meters ->
                showIntervalDistanceDialog = false
                actions.onIntervalDistanceChanged(meters.toString())
            },
        )
    }
    if (showRestTypeDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Rest_type),
            options = state.intervalTypeLabels,
            selectedIndex = state.intervalRestType.coerceIn(0, (state.intervalTypeLabels.size - 1).coerceAtLeast(0)),
            onDismiss = { showRestTypeDialog = false },
            onSelect = { index ->
                showRestTypeDialog = false
                actions.onIntervalRestTypeSelected(index)
            },
        )
    }
    if (showRestTimeDialog) {
        DurationPickerDialog(
            title = stringResource(CommonR.string.Rest_type),
            initialValue = state.intervalRestTime,
            onDismiss = { showRestTimeDialog = false },
            onConfirm = { newValue ->
                showRestTimeDialog = false
                actions.onIntervalRestTimeChanged(newValue)
            },
        )
    }
    if (showRestDistanceDialog) {
        DistancePickerDialog(
            title = stringResource(CommonR.string.Rest_type),
            initialMeters = SafeParse.parseLong(state.intervalRestDistance, 200L),
            onDismiss = { showRestDistanceDialog = false },
            onConfirm = { meters ->
                showRestDistanceDialog = false
                actions.onIntervalRestDistanceChanged(meters.toString())
            },
        )
    }
}

@Composable
private fun AdvancedTabContent(
    state: StartUiState,
    actions: StartScreenActions,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    val fabMargin = dimensionResource(R.dimen.margin_for_fab)
    var showAudioDialog by remember { mutableStateOf(false) }
    var showWorkoutDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = margin, top = margin, end = margin, bottom = 16.dp),
        ) {
            SettingRow(
                label = stringResource(CommonR.string.Audio_cue_settings),
                value = state.advancedAudioScheme,
                onClick = { showAudioDialog = true },
            )
            SettingRow(
                label = stringResource(CommonR.string.Workout),
                value = state.advancedWorkoutName,
                onClick = { showWorkoutDialog = true },
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colorResource(R.color.subsectionBg)),
            contentPadding = PaddingValues(
                start = margin,
                top = margin,
                end = margin,
                bottom = fabMargin,
            ),
        ) {
            itemsIndexed(
                items = state.advancedSteps,
                key = { index, _ -> "${state.advancedWorkoutName}_${state.advancedStepsVersion}_$index" },
            ) { _, entry ->
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { ctx: Context ->
                        StepButton(ctx, null)
                    },
                    update = { button ->
                        val density = button.resources.displayMetrics.density
                        button.setStep(entry.step())
                        button.setPadding((entry.level() * 8 * density + 0.5f).toInt(), 0, 0, 0)
                        button.setOnChangedListener(actions.onAdvancedWorkoutChanged)
                    },
                )
            }
        }
    }

    if (showAudioDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Audio_cue_settings),
            options = state.advancedAudioSchemes,
            selectedIndex = state.advancedAudioSchemes.indexOf(state.advancedAudioScheme).coerceAtLeast(0),
            onDismiss = { showAudioDialog = false },
            onSelect = { index ->
                showAudioDialog = false
                actions.onAdvancedAudioSelected(state.advancedAudioSchemes[index])
            },
        )
    }
    if (showWorkoutDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Workout),
            options = state.advancedWorkouts,
            selectedIndex = state.advancedWorkouts.indexOf(state.advancedWorkoutName).coerceAtLeast(0),
            onDismiss = { showWorkoutDialog = false },
            onSelect = { index ->
                showWorkoutDialog = false
                actions.onAdvancedWorkoutSelected(state.advancedWorkouts[index])
            },
        )
    }
}

@Composable
private fun StartStatusBar(
    state: StartUiState,
    onToggleDetails: () -> Unit,
    onGpsEnableClick: () -> Unit,
) {
    Surface(
        color = Color(0xFF424242),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleDetails),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (state.showNoDevicesConnected) {
                            Text(
                                text = stringResource(CommonR.string.No_devices_connected),
                                color = colorResource(R.color.colorText),
                                fontSize = 12.sp,
                            )
                        }
                        if (state.hrIndicatorVisible) {
                            Image(
                                painter = painterResource(R.drawable.ic_heartrate_white_24dp),
                                contentDescription = stringResource(CommonR.string.Heart_Rate_Monitor),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(14.dp),
                            )
                            if (state.statusDetailsShown && state.hrMessage.isNotEmpty()) {
                                Text(
                                    text = state.hrMessage,
                                    color = colorResource(R.color.colorText),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        }
                        if (state.wearOsIndicatorVisible) {
                            Image(
                                painter = painterResource(R.drawable.ic_watch_white_24dp),
                                contentDescription = stringResource(CommonR.string.Wear_OS_Device),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(14.dp),
                            )
                            if (state.wearOsMessage.isNotEmpty()) {
                                Text(
                                    text = state.wearOsMessage,
                                    color = colorResource(R.color.colorText),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        }
                        if (!state.statusDetailsShown) {
                            val iconRes = state.gpsIconRes
                            if (iconRes != null) {
                                Image(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(14.dp),
                                )
                            }
                            if (state.gpsMessage.isNotEmpty()) {
                                Text(
                                    text = state.gpsMessage,
                                    color = colorResource(R.color.colorText),
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    if (state.statusDetailsShown) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            val iconRes = state.gpsIconRes
                            if (iconRes != null) {
                                Image(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(14.dp),
                                )
                            }
                            Text(
                                text = state.gpsDetailMessage,
                                color = colorResource(R.color.colorText),
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(
                            if (state.statusDetailsShown) {
                                R.drawable.ic_expand_down_white_24dp
                            } else {
                                R.drawable.ic_expand_up_white_24dp
                            },
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            val buttonText = state.gpsEnableButtonText
            if (buttonText != null) {
                TextButton(onClick = onGpsEnableClick) {
                    Text(
                        text = buttonText.uppercase(Locale.forLanguageTag(androidx.compose.ui.platform.LocalLocale.current.toLanguageTag())),
                        color = colorResource(R.color.colorAccent),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = colorResource(R.color.colorText),
                fontSize = 16.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
        Text(
            text = value,
            color = colorResource(R.color.colorTextSecondary),
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = Color(0x33FFFFFF))
    }
}

@Composable
private fun SingleChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    disabledIndices: Set<Int> = emptySet(),
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, option ->
                    val isEnabled = index !in disabledIndices
                    val isSelected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .alpha(if (isEnabled) 1f else 0.45f)
                            .clickable(enabled = isEnabled) { onSelect(index) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option,
                            color = if (isSelected) {
                                colorResource(R.color.colorAccent)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CommonR.string.Cancel))
            }
        },
    )
}

@Composable
private fun DurationPickerDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var pickerRef by remember { mutableStateOf<DurationPicker?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        DurationPicker(ctx, null).apply {
                            setEpochTime(SafeParse.parseSeconds(initialValue, 0))
                            pickerRef = this
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val secs = pickerRef?.epochTime ?: 0L
                    onConfirm(formatDurationHms(secs))
                },
            ) {
                Text(stringResource(CommonR.string.OK))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CommonR.string.Cancel))
            }
        },
    )
}

@Composable
private fun DistancePickerDialog(
    title: String,
    initialMeters: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var pickerRef by remember { mutableStateOf<DistancePicker?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        DistancePicker(ctx, null).apply {
                            setDistance(initialMeters)
                            pickerRef = this
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val meters = pickerRef?.distance ?: initialMeters
                    onConfirm(meters)
                },
            ) {
                Text(stringResource(CommonR.string.OK))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CommonR.string.Cancel))
            }
        },
    )
}

@Composable
private fun NumberPickerDialog(
    title: String,
    initialValue: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var pickerRef by remember { mutableStateOf<NumberPicker?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        NumberPicker(ctx, null).apply {
                            orientation = LinearLayout.VERTICAL
                            setDigits(4)
                            setRange(0, 9999, true)
                            value = initialValue
                            pickerRef = this
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = pickerRef?.value ?: initialValue
                    onConfirm(v)
                },
            ) {
                Text(stringResource(CommonR.string.OK))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(CommonR.string.Cancel))
            }
        },
    )
}

private fun formatDurationHms(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val rem = totalSeconds % 3600
    val minutes = rem / 60
    val seconds = rem % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

@Preview(name = "Start Screen (Dark)")
@Composable
fun StartScreenPreview() {
    RunnerUpTheme {
        StartScreen(
            state = StartUiState(
                sports = listOf("Running", "Biking", "Walking"),
                selectedSportIndex = 0,
                basicAudioScheme = "Default",
                targetTypeLabels = listOf("None", "Pace", "HR Zone"),
                targetTypeValues = listOf(-1, DB.DIMENSION.PACE, DB.DIMENSION.HRZ),
                basicTargetType = DB.DIMENSION.PACE,
                basicTargetPace = "00:05:00",
                gpsEnableButtonText = "Start GPS",
                gpsMessage = "GPS off",
                gpsDetailMessage = "GPS off",
            ),
        )
    }
}
