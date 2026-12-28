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
import org.junit.Before
import org.junit.Test

class HRZonesViewModelTest {
    private val viewModel = HRZonesViewModel()
    private val zones get() = viewModel.uiState.value.zones

    @Before
    fun setUp() {
        viewModel.setup(age = 40, listOf("Male", "Female"), sex = 0, maxHr = 180, listOf("1", "2", "3"))
        viewModel.setLimits(listOf(100, 120, 150, 180))
    }

    @Test
    fun aZoneEndsWhereTheNextOneStarts() {
        assertEquals(listOf("100", "120", "150"), zones.map { it.low })
        assertEquals(listOf("120", "150", "180"), zones.map { it.high })
        assertEquals(listOf(100, 120, 150, 180), viewModel.getLimits())
    }

    @Test
    fun aNewStartMovesTheEndOfThePreviousZone() {
        viewModel.setLow(1, "130")
        viewModel.finishLow(1)

        assertEquals(listOf(100, 130, 150, 180), viewModel.getLimits())
        assertEquals("130", zones[0].high)
    }

    @Test
    fun zonesStayInOrder() {
        viewModel.setLow(1, "170")
        viewModel.finishLow(1)
        assertEquals("149", zones[1].low)

        viewModel.setLow(1, "90")
        viewModel.finishLow(1)
        assertEquals("101", zones[1].low)

        viewModel.setLow(2, "250")
        viewModel.finishLow(2)
        assertEquals("179", zones[2].low)
    }

    @Test
    fun anEmptyFieldIsNotSaved() {
        viewModel.setLow(1, "")
        assertNull(viewModel.getLimits())
    }
}
