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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.runnerup.workout.RepeatStep
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

class EditWorkoutViewModelTest {
    private val viewModel = EditWorkoutViewModel()
    private val steps get() = viewModel.uiState.value.steps.map { it.step() }
    private val levels get() = viewModel.uiState.value.steps.map { it.level() }

    private val first = Step()
    private val firstRepeat = RepeatStep()
    private val secondRepeat = RepeatStep()

    @Before
    fun setUp() {
        viewModel.setWorkout(Workout())
        listOf(first, firstRepeat, secondRepeat).forEach(viewModel::addStep)
    }

    @Test
    fun aStepIsAddedAfterTheSelectedOne() {
        viewModel.addStepAfter(first)

        assertEquals(4, steps.size)
        assertEquals(listOf(first, firstRepeat, secondRepeat), listOf(steps[0], steps[2], steps[3]))
    }

    @Test
    fun aStepOfARepeatIsOnlyAddedToThatRepeat() {
        viewModel.addStepAfter(firstRepeat)
        viewModel.addStepAfter(secondRepeat)
        assertEquals(listOf(0, 0, 1, 0, 1), levels)

        viewModel.addStepAfter(steps.last())
        assertEquals(listOf(0, 0, 1, 0, 1, 1), levels)
    }

    @Test
    fun aRepeatIsDeletedWithItsSteps() {
        viewModel.addStepAfter(firstRepeat)
        viewModel.deleteStep(steps[2])
        assertEquals(listOf(first, firstRepeat, secondRepeat), steps)

        viewModel.addStepAfter(firstRepeat)
        viewModel.deleteStep(firstRepeat)
        assertEquals(listOf(first, secondRepeat), steps)
    }

    @Test
    fun everyEditHasANewVersion() {
        val version = viewModel.uiState.value.version
        viewModel.refresh()
        assertTrue(viewModel.uiState.value.version > version)
    }
}
