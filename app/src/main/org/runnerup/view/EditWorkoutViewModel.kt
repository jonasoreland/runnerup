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
import org.runnerup.workout.RepeatStep
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

@Immutable
data class EditWorkoutUiState(
    val name: String = "",
    /** True for a workout that existed before, which has no button to delete it. */
    val isExisting: Boolean = false,
    val steps: List<Workout.StepListEntry> = emptyList(),
    /** Changes with every edit, as the steps are changed in place. */
    val version: Int = 0,
)

class EditWorkoutViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(EditWorkoutUiState())
    val uiState: StateFlow<EditWorkoutUiState> = _uiState.asStateFlow()

    /** Null until [setWorkout], or if the file could not be read. */
    var workout: Workout? = null
        private set

    fun setName(name: String, isExisting: Boolean) {
        _uiState.update { it.copy(name = name, isExisting = isExisting) }
    }

    fun setWorkout(workout: Workout) {
        this.workout = workout
        refresh()
    }

    fun addStep(step: Step) = edit { it.addStep(step) }

    /** Adds a step at the end of a repeat, or after any other step. */
    fun addStepAfter(step: Step) = edit { workout ->
        if (step is RepeatStep) {
            step.steps.add(Step())
        } else {
            findList(workout, step)?.let { it.add(it.indexOf(step) + 1, Step()) }
        }
    }

    fun deleteStep(step: Step) = edit { findList(it, step)?.remove(step) }

    /** Shows the steps again after a change. */
    fun refresh() {
        val steps = workout?.stepList.orEmpty()
        _uiState.update { it.copy(steps = steps, version = it.version + 1) }
    }

    private fun edit(change: (Workout) -> Unit) {
        workout?.let(change)
        refresh()
    }

    /** Finds the list that has the step, either the one of the workout or the one of a repeat. */
    private fun findList(workout: Workout, step: Step): MutableList<Step>? {
        val repeats = workout.steps.filterIsInstance<RepeatStep>().map { it.steps }
        return (listOf(workout.steps) + repeats).find { step in it }
    }
}
