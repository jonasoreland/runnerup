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

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualViewModelTest {
    private val viewModel = ManualViewModel()
    private val state get() = viewModel.uiState.value

    private fun start() = Calendar.getInstance().apply { timeInMillis = state.startTimeMillis }

    @Test
    fun startsNowInWholeMinutes() {
        val age = System.currentTimeMillis() - state.startTimeMillis
        assertEquals(0, state.startTimeMillis % 60_000)
        assertEquals(true, age in 0 until 120_000)
    }

    @Test
    fun dateAndTimeDoNotChangeEachOther() {
        viewModel.setTime(18, 45)
        viewModel.setDate(2026, Calendar.JANUARY, 31)
        viewModel.setTime(7, 5)

        val start = start()
        assertEquals(2026, start.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, start.get(Calendar.MONTH))
        assertEquals(31, start.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, start.get(Calendar.HOUR_OF_DAY))
        assertEquals(5, start.get(Calendar.MINUTE))
        assertEquals(0, start.get(Calendar.SECOND))
    }

    @Test
    fun speedNeedsADuration() {
        viewModel.setDistance(5000)
        assertNull(state.speed)

        viewModel.setDuration(1500)
        assertEquals(5000.0 / 1500, state.speed!!, 1e-9)
    }
}
