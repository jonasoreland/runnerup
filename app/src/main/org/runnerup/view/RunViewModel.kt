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

import android.content.res.Resources
import androidx.lifecycle.ViewModel
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants
import org.runnerup.util.Formatter
import org.runnerup.workout.Intensity
import org.runnerup.workout.Scope
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

class RunViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RunUiState())
    val uiState: StateFlow<RunUiState> = _uiState.asStateFlow()

    fun setVelocityLabel(label: String) {
        _uiState.update { it.copy(velocityLabel = label) }
    }

    fun setButtonsLocked(locked: Boolean) {
        _uiState.update { it.copy(buttonsLocked = locked) }
    }

    /**
     * Shows the current values of the workout.
     *
     * @param showHr true if a heart rate sensor is connected
     * @param countdown remaining time or distance of the current pause, null if there is none
     * @param hrDebug heart rate debug log, null if it is not shown
     */
    fun updateWorkout(
        workout: Workout,
        formatter: Formatter,
        resources: Resources,
        showHr: Boolean,
        countdown: String?,
        hrDebug: String?,
    ) {
        val currentStep: Step? = workout.currentStep
        val showInterval = currentStep != null &&
            workout.workoutType != Constants.WORKOUT_TYPE.BASIC &&
            currentStep.intensity == Intensity.ACTIVE
        val steps = workout.stepList

        _uiState.update {
            it.copy(
                showHr = showHr,
                showInterval = showInterval,
                total = metricRow(workout, formatter, Scope.ACTIVITY, Formatter.Format.TXT_SHORT, showHr),
                interval = if (showInterval) {
                    metricRow(workout, formatter, Scope.STEP, Formatter.Format.TXT_LONG, showHr)
                } else {
                    MetricRowState()
                },
                lap = metricRow(workout, formatter, Scope.LAP, Formatter.Format.TXT_LONG, showHr),
                current = MetricRowState(
                    pace = formatPace(workout, formatter, Scope.CURRENT),
                    hr = formatHr(workout, formatter, Scope.CURRENT, showHr),
                ),
                countdownText = countdown.orEmpty(),
                countdownVisible = !countdown.isNullOrEmpty(),
                workoutRows = steps.map { entry ->
                    stepRow(entry.step(), entry.level(), entry.step() === currentStep, formatter, resources)
                },
                currentStepIndex = steps.indexOfFirst { entry -> entry.step() === currentStep }.coerceAtLeast(0),
                hrDebugVisible = hrDebug != null,
                hrDebugText = hrDebug.orEmpty(),
                isPaused = workout.isPaused,
            )
        }
    }

    private fun metricRow(
        workout: Workout,
        formatter: Formatter,
        scope: Scope,
        distanceFormat: Formatter.Format,
        showHr: Boolean,
    ) = MetricRowState(
        time = formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, Math.round(workout.getTime(scope))),
        distance = formatter.formatDistance(distanceFormat, Math.round(workout.getDistance(scope))),
        pace = formatPace(workout, formatter, scope),
        hr = formatHr(workout, formatter, scope, showHr),
    )

    private fun formatPace(workout: Workout, formatter: Formatter, scope: Scope): String =
        formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, workout.getSpeed(scope))

    private fun formatHr(workout: Workout, formatter: Formatter, scope: Scope, showHr: Boolean): String =
        if (showHr) formatter.formatHeartRate(Formatter.Format.TXT_SHORT, workout.getHeartRate(scope)) else ""

    private fun stepRow(
        step: Step,
        level: Int,
        isCurrent: Boolean,
        formatter: Formatter,
        resources: Resources,
    ): RunWorkoutRowState {
        val durationType = step.durationType
        val durationValue = when {
            step.intensity == Intensity.REPEAT && step.currentRepeat >= step.repeatCount ->
                resources.getString(CommonR.string.Finished)

            step.intensity == Intensity.REPEAT ->
                String.format(Locale.getDefault(), "%d/%d", step.currentRepeat + 1, step.repeatCount)

            durationType != null ->
                formatter.format(Formatter.Format.TXT_LONG, durationType, step.durationValue)

            else -> ""
        }
        return RunWorkoutRowState(
            intensity = resources.getString(step.intensity.textId),
            level = level,
            durationType = durationType?.let { resources.getString(it.textId) }.orEmpty(),
            durationValue = durationValue,
            targetPace = formatTarget(step, formatter),
            isCurrent = isCurrent,
        )
    }

    private fun formatTarget(step: Step, formatter: Formatter): String {
        val type = step.targetType ?: return ""
        val range = step.targetValue
        val min = formatter.format(Formatter.Format.TXT_SHORT, type, range.minValue)
        if (range.minValue == range.maxValue) {
            return min
        }
        val max = formatter.format(Formatter.Format.TXT_SHORT, type, range.maxValue)
        return String.format(Locale.getDefault(), "%s-%s", min, max)
    }
}
