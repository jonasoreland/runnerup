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

import android.database.Cursor
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.db.entities.ActivityEntity

@Immutable
data class HistoryItem(
    val id: Long,
    /** Start time in seconds. */
    val startTime: Long,
    val distance: Double?,
    /** Duration in seconds. */
    val time: Long?,
    val sport: Int,
    val avgHr: Int?,
    /** True for the first activity shown of a month. */
    val startsMonth: Boolean = false,
)

@Immutable
data class HistoryUiState(
    val items: List<HistoryItem> = emptyList(),
    /** Changes with every load, as the units of the unchanged items may be different. */
    val loadCount: Int = 0,
)

class HistoryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    /** Shows the activities of the cursor, null if there are none. */
    fun setActivities(cursor: Cursor?) {
        val items = mutableListOf<HistoryItem>()
        if (cursor != null) {
            cursor.moveToPosition(-1)
            while (cursor.moveToNext()) {
                val entity = ActivityEntity(cursor)
                items += HistoryItem(
                    id = entity.id,
                    startTime = entity.startTime ?: 0,
                    distance = entity.distance,
                    time = entity.time,
                    sport = entity.sport ?: 0,
                    avgHr = entity.avgHr,
                )
            }
        }
        _uiState.update { HistoryUiState(markMonths(items), it.loadCount + 1) }
    }

    companion object {
        /** Marks where a new month starts, in a list sorted by start time. */
        internal fun markMonths(
            items: List<HistoryItem>,
            zone: TimeZone = TimeZone.getDefault(),
        ): List<HistoryItem> {
            val calendar = Calendar.getInstance(zone)
            var previous: Pair<Int, Int>? = null
            return items.map { item ->
                calendar.timeInMillis = item.startTime * 1000
                val month = calendar.get(Calendar.YEAR) to calendar.get(Calendar.MONTH)
                val startsMonth = month != previous
                previous = month
                item.copy(startsMonth = startsMonth)
            }
        }
    }
}
