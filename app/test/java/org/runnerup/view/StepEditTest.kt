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
import org.runnerup.common.util.Constants.DB
import org.runnerup.workout.Dimension
import org.runnerup.workout.Intensity
import org.runnerup.workout.Step

class StepEditTest {
    private val step = Step()

    private fun edit() = StepEdit.from(step, KM) { 2 }

    @Test
    fun aNewStepHasNoDurationAndNoTarget() {
        edit().applyTo(step, KM) { null }

        assertEquals(Intensity.ACTIVE, step.getIntensity())
        assertNull(step.getDurationType())
        assertNull(step.getTargetType())
    }

    @Test
    fun durationIsStored() {
        edit().withDurationType(DB.DIMENSION.TIME, step).copy(seconds = 90).applyTo(step, KM) { null }
        assertEquals(Dimension.TIME, step.getDurationType())
        assertEquals(90.0, step.getDurationValue(), 0.0)
        assertEquals(90, edit().seconds)

        edit().withDurationType(DB.DIMENSION.DISTANCE, step).copy(meters = 400).applyTo(step, KM) { null }
        assertEquals(Dimension.DISTANCE, step.getDurationType())
        assertEquals(400, edit().meters)
    }

    @Test
    fun paceIsPerKmOrMile() {
        val edit = edit().withTargetType(DB.DIMENSION.PACE, step, MILE) { 0 }
        edit.copy(lowPace = 480, highPace = 510).applyTo(step, MILE) { null }

        assertEquals(Dimension.PACE, step.getTargetType())
        assertEquals(480 / MILE, step.getTargetValue().minValue, 1e-9)
        val saved = StepEdit.from(step, MILE) { 0 }
        assertEquals(480, saved.lowPace)
        assertEquals(510, saved.highPace)
    }

    @Test
    fun aZoneIsStoredAsItsHeartRates() {
        val edit = edit().withTargetType(DB.DIMENSION.HRZ, step, KM) { 0 }
        edit.copy(hrZone = 1).applyTo(step, KM) { if (it == 1) 120 to 140 else null }

        assertEquals(Dimension.HR, step.getTargetType())
        assertEquals(120.0, step.getTargetValue().minValue, 0.0)
        assertEquals(140.0, step.getTargetValue().maxValue, 0.0)
        assertEquals(DB.DIMENSION.HRZ, edit().targetType)
        assertEquals(2, edit().hrZone)
    }

    @Test
    fun aHeartRateTargetStaysIfThereAreNoZones() {
        step.setTargetType(Dimension.HR)
        step.setTargetValue(120.0, 140.0)

        edit().applyTo(step, KM) { null }

        assertEquals(Dimension.HR, step.getTargetType())
        assertEquals(120.0, step.getTargetValue().minValue, 0.0)
    }

    private companion object {
        const val KM = 1000.0
        const val MILE = 1609.344
    }
}
