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

import androidx.annotation.DrawableRes
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.workout.Workout.StepListEntry

data class StartUiState(
    val selectedTab: Int = 0,
    val sports: List<String> = emptyList(),
    val selectedSportIndex: Int = 0,
    // Basic tab
    val basicAudioSchemes: List<String> = emptyList(),
    val basicAudioScheme: String = "",
    val targetTypeLabels: List<String> = emptyList(),
    val targetTypeValues: List<Int> = emptyList(),
    val basicTargetType: Int = -1,
    val hrzDisabled: Boolean = true,
    val basicTargetPace: String = "00:05:00",
    val hrZones: List<String> = emptyList(),
    val basicTargetHrzIndex: Int = 0,
    // Interval tab
    val intervalAudioSchemes: List<String> = emptyList(),
    val intervalAudioScheme: String = "",
    val intervalRepetitions: String = "8",
    val intervalTypeLabels: List<String> = emptyList(),
    val intervalType: Int = 1,
    val intervalTime: String = "00:01:00",
    val intervalDistance: String = "1000",
    val intervalDistanceDisplay: String = "1000 m",
    val intervalRestType: Int = 0,
    val intervalRestTime: String = "00:01:00",
    val intervalRestDistance: String = "200",
    val intervalRestDistanceDisplay: String = "200 m",
    // Advanced tab
    val advancedAudioSchemes: List<String> = emptyList(),
    val advancedAudioScheme: String = "",
    val advancedWorkouts: List<String> = emptyList(),
    val advancedWorkoutName: String = "",
    val advancedSteps: List<StepListEntry> = emptyList(),
    val advancedStepsVersion: Int = 0,
    // Status bar & devices
    val statusDetailsShown: Boolean = false,
    val gpsEnableButtonText: String? = null,
    @param:DrawableRes val gpsIconRes: Int? = null,
    val gpsMessage: String = "",
    val gpsDetailMessage: String = "",
    val hrIndicatorVisible: Boolean = false,
    val hrMessage: String = "",
    val wearOsIndicatorVisible: Boolean = false,
    val wearOsMessage: String = "",
    val showNoDevicesConnected: Boolean = false,
    // Start button
    val startButtonVisible: Boolean = false,
)

class StartViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(StartUiState())
    val uiState: StateFlow<StartUiState> = _uiState.asStateFlow()

    fun update(transform: (StartUiState) -> StartUiState) {
        _uiState.update(transform)
    }
}
