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

import android.text.format.DateUtils
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.integerArrayResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants.DB
import org.runnerup.util.Formatter
import org.runnerup.util.HRZones
import org.runnerup.util.SafeParse
import org.runnerup.workout.Dimension
import org.runnerup.workout.Intensity
import org.runnerup.workout.Range
import org.runnerup.workout.Step

private const val HIGHEST_REPEAT_COUNT = 9999

/**
 * A step of a workout, a click opens a dialog to edit it.
 *
 * The step is changed in place, so use a new key after each call of [onChanged].
 */
@Composable
internal fun StepRow(
    step: Step,
    level: Int,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val formatter = remember(context) { Formatter(context) }
    val intensity = step.getIntensity()
    val isRepeat = intensity == Intensity.REPEAT
    var showDialog by remember { mutableStateOf(false) }

    SpinnerRow(
        onClick = { showDialog = true },
        modifier = modifier.padding(start = (level * 8).dp),
    ) {
        if (!isRepeat) {
            Text(
                text = step.getDurationType()?.let {
                    formatter.format(Formatter.Format.TXT_LONG, it, step.getDurationValue())
                } ?: stringResource(CommonR.string.Until_press),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 8.dp),
            )
        }
        Image(
            painter = painterResource(getIcon(intensity)),
            contentDescription = stringResource(CommonR.string.Edit_step),
            modifier = Modifier.padding(start = 8.dp),
        )
        Text(
            text = if (isRepeat) {
                stringResource(CommonR.string.repeat_times, step.getRepeatCount())
            } else {
                formatTarget(step, formatter) ?: stringResource(intensity.getTextId())
            },
            color = colorResource(getColor(intensity)),
            modifier = Modifier
                .weight(2f)
                .padding(start = 8.dp, end = 22.dp),
        )
    }

    if (showDialog && isRepeat) {
        NumberPickerDialog(
            title = stringResource(CommonR.string.repeat),
            initialValue = step.getRepeatCount(),
            range = 0..HIGHEST_REPEAT_COUNT,
            onDismiss = { showDialog = false },
            onConfirm = {
                showDialog = false
                step.setRepeatCount(it)
                onChanged()
            },
        )
    } else if (showDialog) {
        StepDialog(
            step = step,
            onDismiss = { showDialog = false },
            onChanged = {
                showDialog = false
                onChanged()
            },
        )
    }
}

private fun formatTarget(step: Step, formatter: Formatter): String? {
    val type = step.getTargetType() ?: return null
    val target = step.getTargetValue() ?: return null
    val prefix = if (type == Dimension.HR || type == Dimension.HRZ) "HR " else ""
    val low = formatter.format(Formatter.Format.TXT_SHORT, type, target.minValue)
    val high = formatter.format(Formatter.Format.TXT_LONG, type, target.maxValue)
    return "$prefix$low-$high"
}

@DrawableRes
private fun getIcon(intensity: Intensity): Int = when (intensity) {
    Intensity.ACTIVE -> R.drawable.step_active
    Intensity.RESTING -> R.drawable.step_resting
    Intensity.WARMUP -> R.drawable.step_warmup
    Intensity.COOLDOWN -> R.drawable.step_cooldown
    Intensity.REPEAT -> R.drawable.step_repeat
    Intensity.RECOVERY -> R.drawable.step_recovery
}

@ColorRes
private fun getColor(intensity: Intensity): Int = when (intensity) {
    Intensity.ACTIVE -> R.color.stepActive
    Intensity.RESTING -> R.color.stepResting
    Intensity.WARMUP -> R.color.stepWarmup
    Intensity.COOLDOWN -> R.color.stepCooldown
    Intensity.REPEAT -> R.color.stepRepeat
    Intensity.RECOVERY -> R.color.stepRecovery
}

private enum class StepField {
    INTENSITY,
    DURATION_TYPE,
    TIME,
    DISTANCE,
    TARGET_TYPE,
    LOW_PACE,
    HIGH_PACE,
    HR_ZONE,
}

@Composable
private fun StepDialog(step: Step, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val unitMeters = remember(context) { Formatter.getUnitMeters(context) }
    val hrZones = remember(context) { HRZones(context) }
    val zoneLimits = { zone: Int ->
        // The zones of the user start at 1
        hrZones.getHRValues(zone + 1)?.let { it.first to it.second }
    }
    val matchZone = { target: Range ->
        // The match is the limit above the zone, and the zones of the user start at 1
        hrZones.match(target.minValue, target.maxValue) - 2
    }
    var edit by remember { mutableStateOf(StepEdit.from(step, unitMeters, matchZone)) }
    var openField by remember { mutableStateOf<StepField?>(null) }

    val intensities = stringArrayResource(CommonR.array.step_intensity_types).toList()
    val intensityValues = integerArrayResource(R.array.step_intensity_values)
    val durationTypes = stringArrayResource(CommonR.array.duration_types).toList()
    val durationValues = integerArrayResource(R.array.step_duration_values)
    val targetTypes = stringArrayResource(CommonR.array.target_types).toList()
    val targetValues = integerArrayResource(R.array.target_values)
    val zoneName = stringResource(CommonR.string.Zone)
    val zones = (0 until hrZones.getCount()).map { zone ->
        zoneLimits(zone)?.let { (low, high) -> "$zoneName ${zone + 1} ($low - $high)" }.orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(CommonR.string.Edit_step)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SettingRow(
                    label = stringResource(CommonR.string.Step_intensity),
                    value = intensities[intensityValues.indexOrFirst(edit.intensity)],
                    onClick = { openField = StepField.INTENSITY },
                )
                SettingRow(
                    label = stringResource(CommonR.string.Type),
                    value = durationTypes[durationValues.indexOrFirst(edit.durationType)],
                    onClick = { openField = StepField.DURATION_TYPE },
                )
                SettingRow(
                    label = "",
                    value = if (edit.showsTime) {
                        DateUtils.formatElapsedTime(edit.seconds)
                    } else {
                        "${edit.meters} ${stringResource(CommonR.string.metrics_distance_m)}"
                    },
                    enabled = edit.durationType != StepEdit.NONE,
                    onClick = {
                        openField = if (edit.showsTime) StepField.TIME else StepField.DISTANCE
                    },
                )
                SettingRow(
                    label = stringResource(CommonR.string.Target),
                    value = targetTypes[targetValues.indexOrFirst(edit.targetType)],
                    onClick = { openField = StepField.TARGET_TYPE },
                )
                val hasTarget = edit.targetType != StepEdit.NONE
                if (edit.showsHrZone) {
                    SettingRow(
                        label = stringResource(CommonR.string.heart_rate_zone),
                        value = zones.getOrElse(edit.hrZone) { "" },
                        enabled = hasTarget && zones.isNotEmpty(),
                        onClick = { openField = StepField.HR_ZONE },
                    )
                } else {
                    SettingRow(
                        label = stringResource(CommonR.string.Low_pace),
                        value = DateUtils.formatElapsedTime(edit.lowPace),
                        enabled = hasTarget,
                        onClick = { openField = StepField.LOW_PACE },
                    )
                    SettingRow(
                        label = stringResource(CommonR.string.High_pace),
                        value = DateUtils.formatElapsedTime(edit.highPace),
                        enabled = hasTarget,
                        onClick = { openField = StepField.HIGH_PACE },
                    )
                }
            }
        },
        confirmButton = {
            DialogButton(
                text = stringResource(CommonR.string.OK),
                onClick = {
                    edit.applyTo(step, unitMeters, zoneLimits)
                    onChanged()
                },
            )
        },
        dismissButton = {
            DialogButton(text = stringResource(CommonR.string.Cancel), onClick = onDismiss)
        },
    )

    val close = { openField = null }
    val change = { newEdit: StepEdit ->
        openField = null
        edit = newEdit
    }
    when (openField) {
        StepField.INTENSITY -> SingleChoiceDialog(
            title = stringResource(CommonR.string.Step_intensity),
            options = intensities,
            selectedIndex = intensityValues.indexOrFirst(edit.intensity),
            onDismiss = close,
            onSelect = { change(edit.copy(intensity = intensityValues[it])) },
        )

        StepField.DURATION_TYPE -> SingleChoiceDialog(
            title = stringResource(CommonR.string.Type),
            options = durationTypes,
            selectedIndex = durationValues.indexOrFirst(edit.durationType),
            onDismiss = close,
            onSelect = { change(edit.withDurationType(durationValues[it], step)) },
        )

        StepField.TIME -> DurationPickerDialog(
            title = null,
            initialValue = DateUtils.formatElapsedTime(edit.seconds),
            onDismiss = close,
            onConfirm = { change(edit.copy(seconds = SafeParse.parseSeconds(it, 60))) },
        )

        StepField.DISTANCE -> DistancePickerDialog(
            title = null,
            initialMeters = edit.meters,
            onDismiss = close,
            onConfirm = { change(edit.copy(meters = it)) },
        )

        StepField.TARGET_TYPE -> SingleChoiceDialog(
            title = stringResource(CommonR.string.Target),
            options = targetTypes,
            selectedIndex = targetValues.indexOrFirst(edit.targetType),
            disabledIndices = if (hrZones.isConfigured()) {
                emptySet()
            } else {
                setOf(targetValues.indexOf(DB.DIMENSION.HRZ))
            },
            onDismiss = close,
            onSelect = { change(edit.withTargetType(targetValues[it], step, unitMeters, matchZone)) },
        )

        StepField.LOW_PACE -> DurationPickerDialog(
            title = stringResource(CommonR.string.Low_pace),
            initialValue = DateUtils.formatElapsedTime(edit.lowPace),
            onDismiss = close,
            onConfirm = { change(edit.copy(lowPace = SafeParse.parseSeconds(it, 5 * 60))) },
        )

        StepField.HIGH_PACE -> DurationPickerDialog(
            title = stringResource(CommonR.string.High_pace),
            initialValue = DateUtils.formatElapsedTime(edit.highPace),
            onDismiss = close,
            onConfirm = { change(edit.copy(highPace = SafeParse.parseSeconds(it, 5 * 60))) },
        )

        StepField.HR_ZONE -> SingleChoiceDialog(
            title = stringResource(CommonR.string.heart_rate_zone),
            options = zones,
            selectedIndex = edit.hrZone,
            onDismiss = close,
            onSelect = { change(edit.copy(hrZone = it)) },
        )

        null -> {}
    }
}

/** The first entry is shown for a value that is not in the list. */
private fun IntArray.indexOrFirst(value: Int): Int = indexOf(value).coerceAtLeast(0)
