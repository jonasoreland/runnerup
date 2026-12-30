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
import androidx.lifecycle.ViewModel
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class ManualUiState(
    val sports: List<String> = emptyList(),
    /** Index in [sports], the same as the value in the database. */
    val sport: Int = 0,
    val startTimeMillis: Long = 0,
    val durationSeconds: Long = 0,
    val distanceMeters: Long = 0,
    val notes: String = "",
) {
    /** In meters per second, null if there is no duration yet. */
    val speed: Double?
        get() = if (durationSeconds == 0L) null else distanceMeters.toDouble() / durationSeconds
}

class ManualViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ManualUiState(startTimeMillis = now()))
    val uiState: StateFlow<ManualUiState> = _uiState.asStateFlow()

    fun setSports(sports: List<String>) {
        _uiState.update { it.copy(sports = sports) }
    }

    fun setSport(sport: Int) {
        _uiState.update { it.copy(sport = sport) }
    }

    /** The month is zero based, as in [Calendar]. */
    fun setDate(year: Int, month: Int, day: Int) = updateStart { it.set(year, month, day) }

    fun setTime(hour: Int, minute: Int) = updateStart {
        it.set(Calendar.HOUR_OF_DAY, hour)
        it.set(Calendar.MINUTE, minute)
    }

    fun setDuration(seconds: Long) {
        _uiState.update { it.copy(durationSeconds = seconds) }
    }

    fun setDistance(meters: Long) {
        _uiState.update { it.copy(distanceMeters = meters) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    private fun updateStart(change: (Calendar) -> Unit) {
        _uiState.update {
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = it.startTimeMillis
            change(calendar)
            it.copy(startTimeMillis = calendar.timeInMillis)
        }
    }

    private companion object {
        /** The current time in whole minutes, as the seconds are not shown. */
        fun now(): Long {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar.timeInMillis
        }
    }
}
