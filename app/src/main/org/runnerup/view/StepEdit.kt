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
import kotlin.math.roundToLong
import org.runnerup.common.util.Constants.DB
import org.runnerup.workout.Dimension
import org.runnerup.workout.Intensity
import org.runnerup.workout.Range
import org.runnerup.workout.Step

/** The values in the dialog that edits a [Step]. */
@Immutable
data class StepEdit(
    val intensity: Int,
    /** A value of [DB.DIMENSION], [NONE] if the step ends when the user presses a button. */
    val durationType: Int = NONE,
    /** False if the distance is shown, which also is the case until the user has a duration. */
    val showsTime: Boolean = false,
    val seconds: Long = 60,
    val meters: Long = 1000,
    /** A value of [DB.DIMENSION], or [NONE]. */
    val targetType: Int = NONE,
    /** False if the pace is shown, which also is the case until the user has a target. */
    val showsHrZone: Boolean = false,
    /** In seconds per km or mile, as are all paces here. */
    val lowPace: Long = 5 * 60,
    val highPace: Long = 5 * 60 + 30,
    /** The index of the zone, the first one is 0. */
    val hrZone: Int = 0,
) {
    fun withDurationType(type: Int, step: Step): StepEdit = when (type) {
        DB.DIMENSION.TIME -> copy(
            durationType = type,
            showsTime = true,
            seconds = step.getDurationValue().toLong(),
        )

        DB.DIMENSION.DISTANCE -> copy(
            durationType = type,
            showsTime = false,
            meters = step.getDurationValue().toLong(),
        )

        else -> copy(durationType = type)
    }

    /** @param matchZone finds the index of the zone for a range of heart rates */
    fun withTargetType(
        type: Int,
        step: Step,
        unitMeters: Double,
        matchZone: (Range) -> Int,
    ): StepEdit {
        val target = step.getTargetValue()
        return when (type) {
            DB.DIMENSION.PACE -> copy(
                targetType = type,
                showsHrZone = false,
                lowPace = target?.let { (it.minValue * unitMeters).roundToLong() } ?: lowPace,
                highPace = target?.let { (it.maxValue * unitMeters).roundToLong() } ?: highPace,
            )

            // The user selects a zone, the step has its limits
            DB.DIMENSION.HR, DB.DIMENSION.HRZ -> copy(
                targetType = DB.DIMENSION.HRZ,
                showsHrZone = true,
                hrZone = target?.let { matchZone(it).coerceAtLeast(0) } ?: 0,
            )

            else -> copy(targetType = type)
        }
    }

    /** @param zoneLimits the heart rates of a zone, null if the zones are not configured */
    fun applyTo(step: Step, unitMeters: Double, zoneLimits: (Int) -> Pair<Int, Int>?) {
        step.setIntensity(Intensity.valueOf(intensity))
        step.setDurationType(Dimension.valueOf(durationType))
        when (durationType) {
            DB.DIMENSION.TIME -> step.setDurationValue(seconds.toDouble())
            DB.DIMENSION.DISTANCE -> step.setDurationValue(meters.toDouble())
        }

        when (targetType) {
            DB.DIMENSION.PACE -> {
                step.setTargetType(Dimension.PACE)
                step.setTargetValue(lowPace / unitMeters, highPace / unitMeters)
            }

            DB.DIMENSION.HRZ -> {
                // Without zones the target stays as it is
                zoneLimits(hrZone)?.let { (low, high) ->
                    step.setTargetType(Dimension.HR)
                    step.setTargetValue(low.toDouble(), high.toDouble())
                }
            }

            else -> step.setTargetType(Dimension.valueOf(targetType))
        }
    }

    companion object {
        const val NONE = -1

        fun from(step: Step, unitMeters: Double, matchZone: (Range) -> Int): StepEdit =
            StepEdit(step.getIntensity().getValue())
                .withDurationType(step.getDurationType()?.getValue() ?: NONE, step)
                .withTargetType(step.getTargetType()?.getValue() ?: NONE, step, unitMeters, matchZone)
    }
}
