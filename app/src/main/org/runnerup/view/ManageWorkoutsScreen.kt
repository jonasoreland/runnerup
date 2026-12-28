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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR

class ManageWorkoutsComposeHost(
    context: Context,
    state: StateFlow<ManageWorkoutsUiState>,
    actions: ManageWorkoutsScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                ManageWorkoutsScreen(uiState, actions)
            }
        }
    }
}

interface ManageWorkoutsScreenActions {
    fun onNavigateUp()

    fun onToggleExpanded()

    fun onSelect(workout: String)

    fun onCreateWorkout()

    fun onShare(workout: String)

    fun onEdit(workout: String)

    fun onDelete(workout: String)
}

@Composable
fun ManageWorkoutsScreen(state: ManageWorkoutsUiState, actions: ManageWorkoutsScreenActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(
            title = stringResource(CommonR.string.Manage_workouts),
            onNavigateUp = actions::onNavigateUp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                ),
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                item {
                    CategoryRow(state.expanded, actions::onToggleExpanded)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (state.expanded) {
                    items(items = state.workouts, key = { it }) { workout ->
                        WorkoutRow(
                            name = workout,
                            selected = workout == state.selected,
                            onClick = { actions.onSelect(workout) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            Buttons(state.selected, actions)
        }
    }
}

@Composable
private fun CategoryRow(expanded: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = dimensionResource(R.dimen.activity_margin), vertical = 12.dp),
    ) {
        Text(
            text = stringResource(CommonR.string.my_phone),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        Image(
            painter = painterResource(
                if (expanded) {
                    R.drawable.ic_expand_up_white_24dp
                } else {
                    R.drawable.ic_expand_down_white_24dp
                },
            ),
            contentDescription = null,
        )
    }
}

@Composable
private fun WorkoutRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp)
            .heightIn(min = 48.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.padding(6.dp),
        )
        Text(text = name, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** All buttons but the one to create a workout need a selected workout. */
@Composable
private fun Buttons(selected: String?, actions: ManageWorkoutsScreenActions) {
    Row {
        GradientButton(
            text = stringResource(CommonR.string.Share),
            brush = RunnerUpTheme.colors.actionButton,
            onClick = { selected?.let(actions::onShare) },
            enabled = selected != null,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        GradientButton(
            text = stringResource(CommonR.string.Edit),
            brush = RunnerUpTheme.colors.actionButton,
            onClick = { selected?.let(actions::onEdit) },
            enabled = selected != null,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
    }
    Row {
        GradientButton(
            text = stringResource(CommonR.string.Create),
            brush = RunnerUpTheme.colors.resumeButton,
            onClick = actions::onCreateWorkout,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        GradientButton(
            text = stringResource(CommonR.string.Delete),
            brush = RunnerUpTheme.colors.stopButton,
            onClick = { selected?.let(actions::onDelete) },
            enabled = selected != null,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
