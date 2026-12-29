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

import android.content.ContentValues
import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyDouble
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.runnerup.common.util.Constants.DB
import org.runnerup.util.Formatter
import org.runnerup.workout.Intensity

class DetailViewModelTest {
    private val formatter = mock(Formatter::class.java)
    private val resources = mock(Resources::class.java)
    private val viewModel = DetailViewModel()
    private val state get() = viewModel.uiState.value

    @Before
    fun setUp() {
        `when`(formatter.formatElapsedTime(any(), anyLong())).thenReturn("time")
        `when`(formatter.formatDistance(any(), anyLong())).thenReturn("distance")
        `when`(formatter.formatVelocityByPreferredUnit(any(), anyDouble())).thenReturn("pace")
        `when`(formatter.formatHeartRate(any(), anyDouble())).thenReturn("hr")
        `when`(resources.getString(anyInt())).thenReturn("m")
    }

    private fun lap(intensity: Intensity, time: Long, hr: Int?): ContentValues {
        val lap = mock(ContentValues::class.java)
        `when`(lap.getAsInteger(DB.LAP.INTENSITY)).thenReturn(intensity.ordinal)
        `when`(lap.getAsLong(DB.LAP.TIME)).thenReturn(time)
        `when`(lap.getAsDouble(DB.LAP.DISTANCE)).thenReturn(null)
        `when`(lap.getAsInteger(DB.LAP.AVG_HR)).thenReturn(hr)
        return lap
    }

    @Test
    fun mapIsHiddenForSportWithoutGps() {
        viewModel.setup(saveMode = false, hasMap = true, sports = emptyList())
        viewModel.setSport(DB.ACTIVITY.SPORT_RUNNING)
        viewModel.selectTab(DetailTab.MAP)
        assertEquals(DetailTab.MAP, state.selectedTab)

        viewModel.setSport(DB.ACTIVITY.SPORT_TREADMILL)
        assertFalse(DetailTab.MAP in state.tabs)
        assertEquals(DetailTab.NOTES, state.selectedTab)
    }

    @Test
    fun mapCannotBeSelectedInBuildWithoutMap() {
        viewModel.setup(saveMode = false, hasMap = false, sports = emptyList())
        viewModel.selectTab(DetailTab.MAP)
        assertEquals(DetailTab.NOTES, state.selectedTab)
    }

    @Test
    fun manualDistanceOnlyWhenEditing() {
        viewModel.setSport(DB.ACTIVITY.SPORT_TREADMILL)
        assertFalse(state.showManualDistance)
        viewModel.setEdit(true)
        assertTrue(state.showManualDistance)
        viewModel.setSport(DB.ACTIVITY.SPORT_RUNNING)
        assertFalse(state.showManualDistance)
    }

    @Test
    fun paceIsHiddenWithoutTime() {
        viewModel.setTotals(1000.0, null, formatter, resources)
        assertNull(state.pace)
        assertEquals("", state.time)
        assertEquals("1000 m", state.manualDistance)

        viewModel.setTotals(1000.0, 300, formatter, resources)
        assertEquals("pace", state.pace)
    }

    @Test
    fun lapsWithMissingValues() {
        viewModel.setLaps(
            arrayOf(lap(Intensity.WARMUP, 0, null), lap(Intensity.ACTIVE, 60, 0)),
            formatter,
            resources,
        )
        assertEquals(LapRowState("(m)", "time", "distance", "", ""), state.laps[0])
        assertEquals(LapRowState("", "time", "distance", "pace", ""), state.laps[1])
        assertFalse(state.showLapHr)

        viewModel.setLaps(arrayOf(lap(Intensity.ACTIVE, 60, 150)), formatter, resources)
        assertTrue(state.showLapHr)
    }

    @Test
    fun uploadButtonNeedsPendingUploadOfSavedActivity() {
        viewModel.setUploads(
            listOf(
                UploadRowState("Done", uploaded = true, selected = false, hasLink = false),
                UploadRowState("Other", uploaded = false, selected = false, hasLink = false),
            ),
        )
        viewModel.setUploadSelected("Done", true)
        assertFalse(state.showUploadButton)
        viewModel.setUploadSelected("Other", true)
        assertTrue(state.showUploadButton)

        viewModel.setup(saveMode = true, hasMap = false, sports = emptyList())
        assertFalse(state.showUploadButton)
    }

    @Test
    fun accountIsListedOnceAfterTwoUploads() {
        val row = UploadRowState("File", uploaded = true, selected = false, hasLink = false)
        viewModel.setUploads(listOf(row, row, row.copy(name = "Other")))
        assertEquals(listOf("File", "Other"), state.uploads.map { it.name })
    }
}
