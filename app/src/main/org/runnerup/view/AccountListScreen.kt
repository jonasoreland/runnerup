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

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR

class AccountListComposeHost(
    context: Context,
    state: StateFlow<AccountListUiState>,
    actions: AccountListScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                AccountListScreen(uiState, actions)
            }
        }
    }
}

interface AccountListScreenActions {
    fun onNavigateUp()

    fun onAccountClick(name: String)

    fun onAutomaticUploadChanged(name: String, enabled: Boolean)

    fun onToggleShowsDisabled()
}

@Composable
fun AccountListScreen(state: AccountListUiState, actions: AccountListScreenActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.Configure_accounts),
            onNavigateUp = actions::onNavigateUp,
        )
        LazyColumn(
            contentPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues(),
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
        ) {
            // Without keys, so that the list does not scroll when accounts are added at the top
            itemsIndexed(items = state.accounts) { index, account ->
                AccountRow(account, state.startsSection(index), actions)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            item {
                Text(
                    text = stringResource(
                        if (state.showsDisabled) {
                            CommonR.string.Hide_disabled_accounts
                        } else {
                            CommonR.string.Show_disabled_accounts
                        },
                    ).allCaps(),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = actions::onToggleShowsDisabled)
                        .padding(vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun AccountRow(
    account: AccountItem,
    startsSection: Boolean,
    actions: AccountListScreenActions,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.onAccountClick(account.name) }
            .padding(16.dp),
    ) {
        if (startsSection) {
            Text(
                text = stringResource(
                    if (account.isConfigured) {
                        CommonR.string.accounts_category_connected
                    } else {
                        CommonR.string.accounts_category_unconnected
                    },
                ),
                color = MaterialTheme.colorScheme.secondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountIcon(account)
            Text(
                text = account.name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 18.sp,
                textDecoration = if (account.isSupported) null else TextDecoration.LineThrough,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
                    .heightIn(min = 48.dp)
                    .alpha(if (account.isSupported) 1f else 0.5f),
            )
            if (account.automaticUpload != null) {
                UploadSwitch(
                    checked = account.automaticUpload,
                    onCheckedChange = { actions.onAutomaticUploadChanged(account.name, it) },
                )
            }
        }
    }
}

@Composable
private fun AccountIcon(account: AccountItem) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
        if (account.icon != null) {
            ServiceIcon(icon = account.icon, contentDescription = null)
        } else if (account.color != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(colorResource(account.color), CircleShape),
            ) {
                Text(
                    text = account.name.take(1),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** A switch with an arrow on it, which the one of Material can not have in its old form. */
@Composable
private fun UploadSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary
    val offset by animateDpAsState(if (checked) SwitchWidth - ThumbSize else 0.dp)
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .padding(start = 16.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .size(width = SwitchWidth, height = 48.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(width = SwitchWidth - 8.dp, height = 14.dp)
                .background((if (checked) accent else Color.White).copy(alpha = 0.3f), CircleShape),
        )
        Image(
            painter = painterResource(R.drawable.switch_upload),
            contentDescription = stringResource(CommonR.string.Upload),
            colorFilter = ColorFilter.tint(
                color = if (checked) accent else SwitchOffColor,
                blendMode = BlendMode.Modulate,
            ),
            modifier = Modifier
                .offset { IntOffset(x = offset.roundToPx(), y = 0) }
                .size(ThumbSize),
        )
    }
}

private val SwitchWidth = 48.dp
private val ThumbSize = 24.dp
private val SwitchOffColor = Color(0xFFBDBDBD)
