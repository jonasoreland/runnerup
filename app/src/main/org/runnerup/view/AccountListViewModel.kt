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

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class AccountItem(
    val name: String,
    /** False if the app no longer has the service. */
    val isSupported: Boolean,
    val isConfigured: Boolean = false,
    /** Null if the service has no icon, it then gets a circle with [color]. */
    @DrawableRes val icon: Int? = null,
    @ColorRes val color: Int? = null,
    /** Null if nothing can be uploaded to the account. */
    val automaticUpload: Boolean? = null,
)

@Immutable
data class AccountListUiState(
    val accounts: List<AccountItem> = emptyList(),
    val showsDisabled: Boolean = false,
) {
    /** A section has the connected accounts, or the ones that are not. */
    fun startsSection(index: Int): Boolean =
        index == 0 || accounts[index].isConfigured != accounts[index - 1].isConfigured
}

class AccountListViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AccountListUiState())
    val uiState: StateFlow<AccountListUiState> = _uiState.asStateFlow()

    fun setAccounts(accounts: List<AccountItem>) {
        _uiState.update { it.copy(accounts = accounts) }
    }

    fun toggleShowsDisabled() {
        _uiState.update { it.copy(showsDisabled = !it.showsDisabled) }
    }

    fun setAutomaticUpload(name: String, enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map {
                    if (it.name == name) it.copy(automaticUpload = enabled) else it
                },
            )
        }
    }
}
