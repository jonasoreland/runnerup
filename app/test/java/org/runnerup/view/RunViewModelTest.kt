package org.runnerup.view

import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyDouble
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.runnerup.common.util.Constants
import org.runnerup.util.Formatter
import org.runnerup.workout.Intensity
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

class RunViewModelTest {
    private val formatter = mock(Formatter::class.java)
    private val resources = mock(Resources::class.java)
    private val workout = mock(Workout::class.java)
    private val viewModel = RunViewModel()

    @Before
    fun setUp() {
        `when`(formatter.formatElapsedTime(any(), anyLong())).thenReturn("time")
        `when`(formatter.formatDistance(any(), anyLong())).thenReturn("distance")
        `when`(formatter.formatVelocityByPreferredUnit(any(), anyDouble())).thenReturn("pace")
        `when`(formatter.formatHeartRate(any(), anyDouble())).thenReturn("hr")
        `when`(resources.getString(anyInt())).thenReturn("text")
        `when`(workout.stepList).thenReturn(emptyList())
    }

    private fun update(showHr: Boolean = false, countdown: String? = null) =
        viewModel.updateWorkout(workout, formatter, resources, showHr, countdown, null)

    private fun step(intensity: Intensity) = Step().apply { setIntensity(intensity) }

    @Test
    fun lockSurvivesWorkoutUpdate() {
        viewModel.setVelocityLabel("min/km")
        viewModel.setButtonsLocked(true)
        update()

        assertTrue(viewModel.uiState.value.buttonsLocked)
        assertEquals("min/km", viewModel.uiState.value.velocityLabel)
        assertEquals(MetricRowState("time", "distance", "pace", ""), viewModel.uiState.value.total)
    }

    @Test
    fun heartRateOnlyShownWhenConnected() {
        update(showHr = false)
        assertEquals("", viewModel.uiState.value.lap.hr)
        update(showHr = true)
        assertEquals("hr", viewModel.uiState.value.lap.hr)
    }

    @Test
    fun intervalRowHiddenForBasicWorkout() {
        val active = step(Intensity.ACTIVE)
        `when`(workout.currentStep).thenReturn(active)
        `when`(workout.workoutType).thenReturn(Constants.WORKOUT_TYPE.BASIC)
        update()
        assertFalse(viewModel.uiState.value.showInterval)

        `when`(workout.workoutType).thenReturn(Constants.WORKOUT_TYPE.INTERVAL)
        update()
        assertTrue(viewModel.uiState.value.showInterval)
    }

    @Test
    fun currentStepIsMarked() {
        val first = step(Intensity.WARMUP)
        val second = step(Intensity.ACTIVE)
        `when`(workout.stepList).thenReturn(
            listOf(Workout.StepListEntry(0, first, 0, null), Workout.StepListEntry(1, second, 1, null)),
        )
        `when`(workout.currentStep).thenReturn(second)
        update()

        val state = viewModel.uiState.value
        assertEquals(1, state.currentStepIndex)
        assertEquals(listOf(false, true), state.workoutRows.map { it.isCurrent })
        assertEquals(listOf(0, 1), state.workoutRows.map { it.level })
    }

    @Test
    fun countdownVisibleOnlyWithText() {
        update(countdown = "0:30")
        assertTrue(viewModel.uiState.value.countdownVisible)
        update(countdown = null)
        assertFalse(viewModel.uiState.value.countdownVisible)
    }
}
