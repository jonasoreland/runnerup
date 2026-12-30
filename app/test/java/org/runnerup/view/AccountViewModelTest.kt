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
import org.runnerup.workout.FileFormats

class AccountViewModelTest {
    private val viewModel = AccountViewModel()

    @Test
    fun formatsAreAddedAndRemoved() {
        viewModel.setAccount(AccountUiState(formats = FileFormatSelection("tcx")))

        assertEquals("tcx,gpx", viewModel.setFormat(FileFormats.GPX, true))
        assertEquals("gpx", viewModel.setFormat(FileFormats.TCX, false))
        assertEquals("gpx", viewModel.uiState.value.formats?.value)
    }

    @Test
    fun theLastFormatStays() {
        viewModel.setAccount(AccountUiState(formats = FileFormatSelection("tcx")))

        assertNull(viewModel.setFormat(FileFormats.TCX, false))
        assertEquals("tcx", viewModel.uiState.value.formats?.value)
    }
}
