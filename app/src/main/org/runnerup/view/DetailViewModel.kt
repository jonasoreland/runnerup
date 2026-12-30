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
import androidx.lifecycle.ViewModel
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants.DB
import org.runnerup.util.Formatter
import org.runnerup.workout.Intensity

class DetailViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    fun setup(saveMode: Boolean, hasMap: Boolean, sports: List<String>) {
        _uiState.update { it.copy(saveMode = saveMode, hasMap = hasMap, sports = sports) }
    }

    fun setTitle(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun setEdit(edit: Boolean) {
        _uiState.update { it.copy(edit = edit) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun setSport(sport: Int) {
        _uiState.update {
            val state = it.copy(sport = sport)
            if (state.selectedTab in state.tabs) state else state.copy(selectedTab = DetailTab.NOTES)
        }
    }

    fun selectTab(tab: DetailTab) {
        _uiState.update { if (tab in it.tabs) it.copy(selectedTab = tab) else it }
    }

    /**
     * Shows the totals of the activity.
     *
     * @param distance distance in meters, null if it is not known
     * @param time time in seconds, null if it is not known
     */
    fun setTotals(distance: Double?, time: Long?, formatter: Formatter, resources: Resources) {
        val meters = (distance ?: 0.0).toLong()
        _uiState.update {
            it.copy(
                distance = if (distance != null) {
                    formatter.formatDistance(Formatter.Format.TXT_SHORT, meters)
                } else {
                    ""
                },
                time = if (time != null) {
                    formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, time)
                } else {
                    ""
                },
                pace = pace(distance ?: 0.0, time ?: 0, formatter),
                manualDistanceMeters = meters,
                manualDistance = if (distance != null) {
                    "$meters ${resources.getString(CommonR.string.metrics_distance_m)}"
                } else {
                    ""
                },
            )
        }
    }

    /** Shows laps read from the database. */
    fun setLaps(laps: Array<ContentValues>, formatter: Formatter, resources: Resources) {
        val rows = laps.map { lap ->
            val intensity = Intensity.entries[lap.getAsInteger(DB.LAP.INTENSITY)]
            val distance = lap.getAsDouble(DB.LAP.DISTANCE) ?: 0.0
            val time = lap.getAsLong(DB.LAP.TIME) ?: 0
            val hr = lap.getAsInteger(DB.LAP.AVG_HR) ?: 0
            LapRowState(
                type = when (intensity) {
                    Intensity.COOLDOWN,
                    Intensity.RESTING,
                    Intensity.RECOVERY,
                    Intensity.WARMUP,
                    Intensity.REPEAT,
                    -> String.format(
                        Locale.getDefault(),
                        "(%s)",
                        resources.getString(intensity.textId),
                    )
                    else -> ""
                },
                time = formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, time),
                distance = formatter.formatDistance(Formatter.Format.TXT_LONG, distance.toLong()),
                pace = pace(distance, time, formatter).orEmpty(),
                hr = if (hr > 0) {
                    formatter.formatHeartRate(Formatter.Format.TXT_LONG, hr.toDouble())
                } else {
                    ""
                },
            )
        }
        _uiState.update { it.copy(laps = rows) }
    }

    fun setShowHrZones(show: Boolean) {
        _uiState.update { it.copy(showHrZones = show) }
    }

    /** An activity can be uploaded more than once to the same account, which is still one row. */
    fun setUploads(uploads: List<UploadRowState>) {
        _uiState.update { it.copy(uploads = uploads.distinctBy(UploadRowState::name)) }
    }

    fun setUploadSelected(name: String, selected: Boolean) {
        _uiState.update {
            it.copy(
                uploads = it.uploads.map { row ->
                    if (row.name == name && !row.uploaded) row.copy(selected = selected) else row
                },
            )
        }
    }

    private fun pace(distance: Double, time: Long, formatter: Formatter): String? =
        if (time != 0L) {
            formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_LONG, distance / time)
        } else {
            null
        }
}
