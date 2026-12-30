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

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class ManageWorkoutsUiState(
    val workouts: List<String> = emptyList(),
    /** Null if no workout is selected. */
    val selected: String? = null,
    val expanded: Boolean = true,
)

class ManageWorkoutsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ManageWorkoutsUiState())
    val uiState: StateFlow<ManageWorkoutsUiState> = _uiState.asStateFlow()

    fun setWorkouts(workouts: List<String>) {
        _uiState.update { state ->
            state.copy(
                workouts = workouts,
                selected = state.selected.takeIf { it in workouts },
            )
        }
    }

    fun select(workout: String) {
        _uiState.update { it.copy(selected = workout) }
    }

    /** Opens or closes the list, a workout that is not shown can not be selected. */
    fun toggleExpanded() {
        _uiState.update { it.copy(expanded = !it.expanded, selected = null) }
    }
}
