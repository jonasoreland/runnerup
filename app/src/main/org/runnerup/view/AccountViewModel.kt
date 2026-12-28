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
import org.runnerup.workout.FileFormats

@Immutable
data class AccountUiState(
    val name: String = "",
    /** Null if [name] is shown instead. */
    @DrawableRes val icon: Int? = null,
    /** The page that a click on the icon or the name opens, null if there is none. */
    val url: String? = null,
    /** The address of the server for live tracking, null if the account has none. */
    val liveAddress: String? = null,
    /** Null if nothing can be uploaded to the account. */
    val automaticUpload: Boolean? = null,
    /** Null if the format of the files can not be selected. */
    val formats: FileFormatSelection? = null,
    /** Null if the account has no live tracking. */
    val live: Boolean? = null,
    val canDownload: Boolean = false,
)

/** The formats as in the database, a list of their values with commas. */
@Immutable
data class FileFormatSelection(val value: String) {
    fun contains(format: FileFormats.Format): Boolean = FileFormats(value).contains(format)

    /** Null if no format would be left. */
    fun with(format: FileFormats.Format, enabled: Boolean): FileFormatSelection? {
        val formats = FileFormats(value)
        if (enabled) formats.add(format) else formats.remove(format)
        return formats.toString().takeIf { it.isNotEmpty() }?.let(::FileFormatSelection)
    }
}

class AccountViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    fun setAccount(account: AccountUiState) {
        _uiState.value = account
    }

    fun setLiveAddress(address: String) {
        _uiState.update { it.copy(liveAddress = address) }
    }

    fun setAutomaticUpload(enabled: Boolean) {
        _uiState.update { it.copy(automaticUpload = enabled) }
    }

    fun setLive(enabled: Boolean) {
        _uiState.update { it.copy(live = enabled) }
    }

    /** @return the new formats to store, null if the last format can not be removed */
    fun setFormat(format: FileFormats.Format, enabled: Boolean): String? {
        val formats = _uiState.value.formats?.with(format, enabled) ?: return null
        _uiState.update { it.copy(formats = formats) }
        return formats.value
    }
}
