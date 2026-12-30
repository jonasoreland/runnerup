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

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.export.SyncManager
import org.runnerup.util.SyncActivityItem

@Immutable
data class UploadItem(
    /** Null if the activity is not in the database, as for a download. */
    val id: Long?,
    /** Start time in seconds. */
    val startTime: Long?,
    val sport: Int?,
    val checked: Boolean,
    val enabled: Boolean,
)

@Immutable
data class UploadUiState(
    val synchronizerName: String = "",
    /** Shown instead of the name, if there is one. */
    @param:DrawableRes val synchronizerIcon: Int? = null,
    val download: Boolean = false,
    val items: List<UploadItem> = emptyList(),
    /** Number of activities to upload or download. */
    val syncCount: Int = 0,
)

class UploadViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(UploadUiState())
    val uiState: StateFlow<UploadUiState> = _uiState.asStateFlow()

    fun setSynchronizer(name: String, @DrawableRes icon: Int?) {
        _uiState.update { it.copy(synchronizerName = name, synchronizerIcon = icon) }
    }

    /** Copies the activities, so call this after every change of them. */
    fun setActivities(activities: List<SyncActivityItem>, syncMode: SyncManager.SyncMode) {
        val items = activities.map {
            UploadItem(
                id = it.id,
                startTime = it.startTime,
                sport = it.sport,
                checked = !it.skipActivity(),
                enabled = it.isRelevantForSynch(syncMode),
            )
        }
        _uiState.update {
            it.copy(
                download = syncMode == SyncManager.SyncMode.DOWNLOAD,
                items = items,
                syncCount = items.count { item -> item.checked && item.enabled },
            )
        }
    }
}
