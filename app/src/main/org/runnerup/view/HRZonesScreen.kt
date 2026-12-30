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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR

private const val HIGHEST_VALUE = 300

class HRZonesComposeHost(
    context: Context,
    state: StateFlow<HRZonesUiState>,
    actions: HRZonesScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        keepKeyboardClosedAtStart()
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                HRZonesScreen(uiState, actions)
            }
        }
    }
}

interface HRZonesScreenActions {
    fun onNavigateUp()

    fun onClear()

    fun onAgeChanged(age: Int)

    fun onSexSelected(sex: Int)

    fun onMaxHrChanged(maxHr: Int)

    fun onLowChanged(index: Int, text: String)

    /** The user has left the field of the zone. */
    fun onLowFinished(index: Int)
}

private enum class HRZonesDialog { AGE, SEX, MAX_HR }

@Composable
fun HRZonesScreen(state: HRZonesUiState, actions: HRZonesScreenActions) {
    val margin = dimensionResource(R.dimen.activity_margin)
    var dialog by remember { mutableStateOf<HRZonesDialog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.Heart_Rate_Zones),
            onNavigateUp = actions::onNavigateUp,
        ) {
            OverflowMenu(
                listOf(
                    MenuEntry(
                        text = stringResource(CommonR.string.Clear_heart_rate_zone_settings),
                        onClick = actions::onClear,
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
                )
                .verticalScroll(rememberScrollState())
                .padding(start = margin, end = margin, bottom = margin),
        ) {
            SettingRow(
                label = stringResource(CommonR.string.Age),
                value = state.age?.toString().orEmpty(),
                onClick = { dialog = HRZonesDialog.AGE },
            )
            SettingRow(
                label = stringResource(CommonR.string.Sex),
                value = state.sexes.getOrElse(state.sex) { "" },
                onClick = { dialog = HRZonesDialog.SEX },
            )
            SettingRow(
                label = stringResource(CommonR.string.Maximum_heart_rate_MHR),
                value = state.maxHr?.toString().orEmpty(),
                onClick = { dialog = HRZonesDialog.MAX_HR },
            )
            // The fields start below each other, after the widest name
            var nameWidth by remember { mutableIntStateOf(0) }
            state.zones.forEachIndexed { index, zone ->
                ZoneRow(
                    zone = zone,
                    index = index,
                    last = index == state.zones.lastIndex,
                    actions = actions,
                    minNameWidth = with(LocalDensity.current) { nameWidth.toDp() },
                    onNameWidth = { nameWidth = maxOf(nameWidth, it) },
                )
            }
        }
    }

    when (dialog) {
        HRZonesDialog.AGE -> NumberPickerDialog(
            title = stringResource(CommonR.string.Age),
            initialValue = state.age ?: 0,
            range = 0..HIGHEST_VALUE,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                actions.onAgeChanged(it)
            },
        )

        HRZonesDialog.SEX -> SingleChoiceDialog(
            title = stringResource(CommonR.string.Sex),
            options = state.sexes,
            selectedIndex = state.sex,
            onDismiss = { dialog = null },
            onSelect = {
                dialog = null
                actions.onSexSelected(it)
            },
        )

        HRZonesDialog.MAX_HR -> NumberPickerDialog(
            title = stringResource(CommonR.string.Maximum_heart_rate_MHR),
            initialValue = state.maxHr ?: 0,
            range = 0..HIGHEST_VALUE,
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                actions.onMaxHrChanged(it)
            },
        )

        null -> {}
    }
}

@Composable
private fun ZoneRow(
    zone: HRZoneRow,
    index: Int,
    last: Boolean,
    actions: HRZonesScreenActions,
    minNameWidth: Dp,
    onNameWidth: (Int) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }

    Row {
        Text(
            text = zone.name,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .widthIn(min = minNameWidth)
                .onSizeChanged { onNameWidth(it.width) }
                .alignByBaseline(),
        )
        UnderlinedTextField(
            value = zone.low,
            onValueChange = { actions.onLowChanged(index, it) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = if (last) ImeAction.Done else ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                onDone = { focusManager.clearFocus() },
            ),
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                // The space around the line of an EditText
                .padding(start = 4.dp, end = 4.dp, bottom = 7.dp)
                .onFocusChanged {
                    if (focused && !it.isFocused) {
                        actions.onLowFinished(index)
                    }
                    focused = it.isFocused
                },
        )
        // Follows from the next zone
        UnderlinedTextField(
            value = zone.high,
            onValueChange = {},
            enabled = false,
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
                // The space around the line of an EditText
                .padding(start = 4.dp, end = 4.dp, bottom = 7.dp),
        )
    }
}
