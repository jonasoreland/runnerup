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
import org.junit.Assert.assertNull
import org.junit.Test

class ManageWorkoutsViewModelTest {
    private val viewModel = ManageWorkoutsViewModel()
    private val selected get() = viewModel.uiState.value.selected

    @Test
    fun selectionStaysUntilTheWorkoutIsDeleted() {
        viewModel.setWorkouts(listOf("Hills", "Tempo"))
        viewModel.select("Tempo")

        viewModel.setWorkouts(listOf("Hills", "Long run", "Tempo"))
        assertEquals("Tempo", selected)

        viewModel.setWorkouts(listOf("Hills", "Long run"))
        assertNull(selected)
    }

    @Test
    fun aHiddenWorkoutIsNotSelected() {
        viewModel.setWorkouts(listOf("Hills"))
        viewModel.select("Hills")
        viewModel.toggleExpanded()
        assertNull(selected)
    }
}
