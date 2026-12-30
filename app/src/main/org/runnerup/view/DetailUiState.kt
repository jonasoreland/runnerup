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
import org.runnerup.workout.Sport

enum class DetailTab {
    NOTES,
    LAPS,
    MAP,
    GRAPH,
    UPLOAD,
}

@Immutable
data class LapRowState(
    val type: String,
    val time: String,
    val distance: String,
    val pace: String,
    /** Empty if the lap has no heart rate. */
    val hr: String,
)

@Immutable
data class UploadRowState(
    val name: String,
    val uploaded: Boolean,
    val selected: Boolean,
    /** True if the uploaded activity can be opened in a browser. */
    val hasLink: Boolean,
)

@Immutable
data class DetailUiState(
    /** True for the screen shown after a run, false for an activity opened from the history. */
    val saveMode: Boolean = false,
    val edit: Boolean = false,
    val title: String = "",
    val distance: String = "",
    val time: String = "",
    /** Null if there is no pace to show. */
    val pace: String? = null,
    val sports: List<String> = emptyList(),
    val sport: Int = 0,
    val manualDistanceMeters: Long = 0,
    val manualDistance: String = "",
    val notes: String = "",
    val hasMap: Boolean = false,
    val selectedTab: DetailTab = DetailTab.NOTES,
    val laps: List<LapRowState> = emptyList(),
    val uploads: List<UploadRowState> = emptyList(),
    val showHrZones: Boolean = false,
) {
    val showManualDistance: Boolean
        get() = edit && Sport.hasManualDistance(sport)

    val tabs: List<DetailTab>
        get() = DetailTab.entries.filter {
            it != DetailTab.MAP || (hasMap && !Sport.isWithoutGps(sport))
        }

    val showLapHr: Boolean
        get() = laps.any { it.hr.isNotEmpty() }

    val showUploadButton: Boolean
        get() = !saveMode && uploads.any { it.selected && !it.uploaded }

    val showButtons: Boolean
        get() = saveMode || edit || showUploadButton
}

interface DetailScreenActions {
    fun onBack()

    fun onShare()

    fun onEdit()

    fun onRecompute()

    fun onSimplify()

    fun onDelete()

    fun onTabSelected(tab: DetailTab)

    fun onSportSelected(sport: Int)

    fun onManualDistanceChanged(meters: Long)

    fun onNotesChanged(notes: String)

    fun onUploadSelected(name: String, selected: Boolean)

    fun onClearUpload(name: String)

    fun onOpenUpload(name: String)

    fun onConfigureAccounts()

    fun onResumeClick()

    fun onUploadClick()

    fun onSaveClick()

    fun onDiscardClick()
}
