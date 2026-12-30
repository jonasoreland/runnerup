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

enum class HRConnection { DISCONNECTED, CONNECTING, CONNECTED }

/** A setting in the menu that is on or off. */
@Immutable
data class HRMenuOption(val preferenceKey: String, val text: String, val checked: Boolean)

@Immutable
data class HRSettingsUiState(
    val deviceName: String = "",
    val heartRate: String = "",
    val batteryLevel: Int? = null,
    val log: String = "",
    val connection: HRConnection = HRConnection.DISCONNECTED,
    val scanEnabled: Boolean = true,
    val connectEnabled: Boolean = false,
    val menuOptions: List<HRMenuOption> = emptyList(),
)

class HRSettingsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HRSettingsUiState())
    val uiState: StateFlow<HRSettingsUiState> = _uiState.asStateFlow()

    private var logLines = 0

    /** Forgets the values of an earlier connection. */
    fun reset() {
        logLines = 0
        _uiState.value = HRSettingsUiState()
    }

    /** Shows the newest line first. */
    fun addLog(line: String) {
        logLines++
        _uiState.update { it.copy(log = "$logLines: $line\n${it.log}".take(MAX_LOG_LENGTH)) }
    }

    fun setDevice(name: String, heartRate: String) {
        _uiState.update { it.copy(deviceName = name, heartRate = heartRate) }
    }

    fun setHeartRate(heartRate: String) {
        _uiState.update { it.copy(heartRate = heartRate) }
    }

    fun setBatteryLevel(percent: Int) {
        _uiState.update { it.copy(batteryLevel = percent) }
    }

    fun setConnection(connection: HRConnection, connectEnabled: Boolean) {
        _uiState.update { it.copy(connection = connection, connectEnabled = connectEnabled) }
    }

    fun setScanEnabled(enabled: Boolean) {
        _uiState.update { it.copy(scanEnabled = enabled) }
    }

    fun setMenuOptions(options: List<HRMenuOption>) {
        _uiState.update { it.copy(menuOptions = options) }
    }

    private companion object {
        const val MAX_LOG_LENGTH = 5000
    }
}
