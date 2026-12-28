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
import org.junit.Test
import org.runnerup.export.SyncManager.SyncMode
import org.runnerup.util.SyncActivityItem

class UploadViewModelTest {
    private val viewModel = UploadViewModel()
    private val state get() = viewModel.uiState.value

    private fun activity(id: Long, present: Boolean, skip: Boolean) = SyncActivityItem().apply {
        setId(id)
        setPresentFlag(present)
        setSkipFlag(skip)
    }

    private val activities = listOf(
        activity(1, present = true, skip = false),
        activity(2, present = true, skip = true),
        activity(3, present = false, skip = false),
    )

    @Test
    fun uploadsOnlyWhatIsOnThePhone() {
        viewModel.setActivities(activities, SyncMode.UPLOAD)

        assertEquals(listOf(true, false, true), state.items.map { it.checked })
        assertEquals(listOf(true, true, false), state.items.map { it.enabled })
        assertEquals(1, state.syncCount)
        assertEquals(false, state.download)
    }

    @Test
    fun downloadsOnlyWhatIsNotOnThePhone() {
        viewModel.setActivities(activities, SyncMode.DOWNLOAD)

        assertEquals(listOf(false, false, true), state.items.map { it.enabled })
        assertEquals(1, state.syncCount)
        assertEquals(true, state.download)
    }

    @Test
    fun followsAChangedSelection() {
        viewModel.setActivities(activities, SyncMode.UPLOAD)
        activities[1].setSkipFlag(false)
        viewModel.setActivities(activities, SyncMode.UPLOAD)

        assertEquals(2, state.syncCount)
    }
}
