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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.workout.FileFormats

class AccountComposeHost(
    context: Context,
    state: StateFlow<AccountUiState>,
    actions: AccountScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                AccountScreen(uiState, actions)
            }
        }
    }
}

interface AccountScreenActions {
    fun onNavigateUp()

    fun onOpenUrl(url: String)

    fun onLiveAddressChanged(address: String)

    fun onAutomaticUploadChanged(enabled: Boolean)

    fun onFormatChanged(format: FileFormats.Format, enabled: Boolean)

    fun onLiveChanged(enabled: Boolean)

    fun onClearUploads()

    fun onUpload()

    fun onDownload()

    fun onDisconnect()

    fun onOk()
}

@Composable
fun AccountScreen(state: AccountUiState, actions: AccountScreenActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.app_name),
            onNavigateUp = actions::onNavigateUp,
        ) {
            OverflowMenu(
                listOf(
                    MenuEntry(
                        text = stringResource(CommonR.string.Clear_uploads),
                        onClick = actions::onClearUploads,
                    ),
                    MenuEntry(
                        text = stringResource(CommonR.string.Upload_missing_workouts),
                        onClick = actions::onUpload,
                    ),
                    MenuEntry(
                        text = stringResource(CommonR.string.Disconnect_account),
                        onClick = actions::onDisconnect,
                    ),
                ),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.systemBars.union(WindowInsets.ime)
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(dimensionResource(R.dimen.activity_margin)),
            ) {
                AccountTitle(state, actions, Modifier.align(Alignment.CenterHorizontally))
                Options(state, actions, Modifier.padding(top = 32.dp))
            }
            Buttons(state, actions)
        }
    }
}

@Composable
private fun AccountTitle(
    state: AccountUiState,
    actions: AccountScreenActions,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clickable(enabled = state.url != null) { state.url?.let(actions::onOpenUrl) }
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        if (state.icon != null) {
            Image(painter = painterResource(state.icon), contentDescription = state.name)
        } else {
            Text(
                text = state.name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 18.sp,
            )
        }
    }
}

@Composable
private fun Options(
    state: AccountUiState,
    actions: AccountScreenActions,
    modifier: Modifier = Modifier,
) {
    // The check boxes are below each other, after the widest label
    var labelWidth by remember { mutableIntStateOf(0) }
    val minLabelWidth = with(LocalDensity.current) { labelWidth.toDp() }
    val labelModifier = Modifier
        .widthIn(min = minLabelWidth)
        .onSizeChanged { labelWidth = maxOf(labelWidth, it.width) }

    Column(modifier = modifier) {
        if (state.liveAddress != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("${stringResource(CommonR.string.RunnerUp_live_address)}:", labelModifier)
                UnderlinedTextField(
                    value = state.liveAddress,
                    onValueChange = actions::onLiveAddressChanged,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (state.automaticUpload != null) {
            CheckRow(
                checked = state.automaticUpload,
                onCheckedChange = actions::onAutomaticUploadChanged,
            ) {
                Label(stringResource(CommonR.string.Automatic_upload), labelModifier)
            }
        }
        if (state.formats != null) {
            Label(stringResource(CommonR.string.File_format), labelModifier)
            FileFormats.ALL_FORMATS.forEach { format ->
                CheckRow(
                    checked = state.formats.contains(format),
                    onCheckedChange = { actions.onFormatChanged(format, it) },
                ) {
                    Label(format.name, labelModifier)
                }
            }
        }
        if (state.live != null) {
            CheckRow(checked = state.live, onCheckedChange = actions::onLiveChanged) {
                Label(stringResource(CommonR.string.Live), labelModifier)
            }
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun CheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Checkbox,
            onValueChange = onCheckedChange,
        ),
    ) {
        label()
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(6.dp))
    }
}

@Composable
private fun Buttons(state: AccountUiState, actions: AccountScreenActions) {
    GradientButton(
        text = stringResource(CommonR.string.Disconnect),
        brush = RunnerUpTheme.colors.stopButton,
        onClick = actions::onDisconnect,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.automaticUpload != null) {
        GradientButton(
            text = stringResource(CommonR.string.Upload),
            brush = RunnerUpTheme.colors.actionButton,
            onClick = actions::onUpload,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (state.canDownload) {
        GradientButton(
            text = stringResource(CommonR.string.Download),
            brush = RunnerUpTheme.colors.actionButton,
            onClick = actions::onDownload,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    GradientButton(
        text = stringResource(CommonR.string.OK),
        brush = RunnerUpTheme.colors.resumeButton,
        onClick = actions::onOk,
        modifier = Modifier.fillMaxWidth(),
    )
}
