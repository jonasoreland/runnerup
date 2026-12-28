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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.runnerup.util.SafeParse

@Immutable
data class HRZoneRow(
    val name: String,
    /** The lowest heart rate of the zone, as typed by the user. */
    val low: String = "",
    val high: String = "",
)

@Immutable
data class HRZonesUiState(
    val age: Int? = null,
    val sexes: List<String> = emptyList(),
    /** Index in [sexes]. */
    val sex: Int = 0,
    val maxHr: Int? = null,
    val zones: List<HRZoneRow> = emptyList(),
)

class HRZonesViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HRZonesUiState())
    val uiState: StateFlow<HRZonesUiState> = _uiState.asStateFlow()

    fun setup(age: Int?, sexes: List<String>, sex: Int, maxHr: Int?, zoneNames: List<String>) {
        _uiState.value = HRZonesUiState(age, sexes, sex, maxHr, zoneNames.map { HRZoneRow(it) })
    }

    fun setAge(age: Int) {
        _uiState.update { it.copy(age = age) }
    }

    fun setSex(sex: Int) {
        _uiState.update { it.copy(sex = sex) }
    }

    fun setMaxHr(maxHr: Int) {
        _uiState.update { it.copy(maxHr = maxHr) }
    }

    /** Sets all zones. A zone ends where the next one starts, so there is one more limit. */
    fun setLimits(limits: List<Int>) {
        _uiState.update { state ->
            state.copy(
                zones = state.zones.mapIndexed { index, zone ->
                    if (index + 1 < limits.size) {
                        zone.copy(
                            low = formatHr(limits[index]),
                            high = formatHr(limits[index + 1]),
                        )
                    } else {
                        zone
                    }
                },
            )
        }
    }

    /** The limits of all zones, null if a field has no number. */
    fun getLimits(): List<Int>? {
        val zones = _uiState.value.zones
        val texts = zones.map { it.low } + listOfNotNull(zones.lastOrNull()?.high)
        return texts.map { it.toIntOrNull() ?: return null }
    }

    /** Sets what the user types, which is checked by [finishLow]. */
    fun setLow(index: Int, text: String) = updateZone(index) { it.copy(low = text) }

    /** Keeps the zones in order, and moves the end of the previous zone. */
    fun finishLow(index: Int) {
        val state = _uiState.value
        val zones = state.zones
        var low = SafeParse.parseInt(zones[index].low, 0)

        // Each zone has at least one heart beat
        val highest = (state.maxHr ?: DEFAULT_MAX_HR) - (zones.size - index)
        low = minOf(low, highest)
        if (index < zones.lastIndex) {
            val next = SafeParse.parseInt(zones[index + 1].low, low + 1)
            low = minOf(low, next - 1)
        }
        if (index > 0) {
            val previous = SafeParse.parseInt(zones[index - 1].low, low - 1)
            low = maxOf(low, previous + 1)
        }

        updateZone(index) { it.copy(low = formatHr(low)) }
        if (index > 0) {
            updateZone(index - 1) { it.copy(high = formatHr(low)) }
        }
    }

    private fun updateZone(index: Int, change: (HRZoneRow) -> HRZoneRow) {
        _uiState.update { state ->
            state.copy(zones = state.zones.mapIndexed { i, zone -> if (i == index) change(zone) else zone })
        }
    }

    private fun formatHr(value: Int) = "%d".format(value)

    companion object {
        /** Used until the user has set the age or the maximum. */
        const val DEFAULT_MAX_HR = 180
    }
}
