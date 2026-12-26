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

data class MetricRowState(
    val time: String = "",
    val distance: String = "",
    val pace: String = "",
    val hr: String = "",
)

data class RunWorkoutRowState(
    val intensity: String,
    val level: Int,
    val durationType: String,
    val durationValue: String,
    val targetPace: String,
    val isCurrent: Boolean,
)

data class RunUiState(
    val velocityLabel: String = "",
    val showHr: Boolean = false,
    val showInterval: Boolean = false,
    val total: MetricRowState = MetricRowState(),
    val interval: MetricRowState = MetricRowState(),
    val lap: MetricRowState = MetricRowState(),
    val current: MetricRowState = MetricRowState(),
    val countdownText: String = "",
    val countdownVisible: Boolean = false,
    val workoutRows: List<RunWorkoutRowState> = emptyList(),
    val currentStepIndex: Int = 0,
    val hrDebugVisible: Boolean = false,
    val hrDebugText: String = "",
    val lapButtonText: String = "",
    val isPaused: Boolean = false,
    val buttonsLocked: Boolean = false,
)
