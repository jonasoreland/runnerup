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
import org.junit.Test

class HRSettingsViewModelTest {
    private val viewModel = HRSettingsViewModel()

    @Test
    fun newestLogLineIsFirst() {
        viewModel.addLog("open")
        viewModel.addLog("connect")
        assertEquals("2: connect\n1: open\n", viewModel.uiState.value.log)
    }

    @Test
    fun logDoesNotGrowForever() {
        repeat(1000) { viewModel.addLog("a line of the log") }
        assertTrue(viewModel.uiState.value.log.startsWith("1000: "))
        assertEquals(5000, viewModel.uiState.value.log.length)
    }

    @Test
    fun resetForgetsTheConnection() {
        viewModel.addLog("open")
        viewModel.setDevice("Sensor", "140")
        viewModel.setBatteryLevel(80)

        viewModel.reset()

        assertEquals(HRSettingsUiState(), viewModel.uiState.value)
    }
}
