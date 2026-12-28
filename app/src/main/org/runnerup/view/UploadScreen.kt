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
import android.content.res.Resources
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants.DB
import org.runnerup.util.Formatter
import org.runnerup.workout.Sport

class UploadComposeHost(
    context: Context,
    state: StateFlow<UploadUiState>,
    formatter: Formatter,
    actions: UploadScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                UploadScreen(uiState, formatter, actions)
            }
        }
    }
}

interface UploadScreenActions {
    fun onActivityClick(id: Long)

    /** The index is the position in the list. */
    fun onActivityChecked(index: Int, checked: Boolean)

    fun onSelectAll()

    fun onClearAll()

    /** Uploads or downloads the selected activities. */
    fun onSync()
}

@Composable
fun UploadScreen(state: UploadUiState, formatter: Formatter, actions: UploadScreenActions) {
    val margin = dimensionResource(R.dimen.activity_margin)
    val syncText = stringResource(
        if (state.download) CommonR.string.Download else CommonR.string.Upload,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        RunnerUpAppBar(title = stringResource(CommonR.string.app_name))
        Column(
            modifier = Modifier
                .weight(1f)
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = margin, top = margin, end = margin),
            ) {
                if (state.synchronizerIcon != null) {
                    Image(
                        painter = painterResource(state.synchronizerIcon),
                        contentDescription = state.synchronizerName,
                    )
                } else {
                    Text(
                        text = state.synchronizerName,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 18.sp,
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(margin),
            ) {
                itemsIndexed(state.items) { index, item ->
                    UploadRow(
                        item = item,
                        formatter = formatter,
                        onClick = if (state.download || item.id == null) {
                            null
                        } else {
                            { actions.onActivityClick(item.id) }
                        },
                        onCheckedChange = { actions.onActivityChecked(index, it) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Row {
                PlainButton(
                    text = stringResource(CommonR.string.Select_all),
                    onClick = actions::onSelectAll,
                    modifier = Modifier.weight(1f),
                )
                PlainButton(
                    text = stringResource(CommonR.string.Clear_all),
                    onClick = actions::onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
            GradientButton(
                text = if (state.syncCount > 0) "$syncText (${state.syncCount})" else syncText,
                brush = RunnerUpTheme.colors.actionButton,
                onClick = actions::onSync,
                enabled = state.syncCount > 0,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun UploadRow(
    item: UploadItem,
    formatter: Formatter,
    onClick: (() -> Unit)?,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() },
    ) {
        Text(
            text = item.startTime?.let { formatter.formatDateTime(it) }.orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = sportText(LocalResources.current, item.sport),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )
        // The rows are as high as the check boxes of Android views
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
            Checkbox(
                checked = item.checked,
                onCheckedChange = onCheckedChange,
                enabled = item.enabled,
                colors = CheckboxDefaults.colors(
                    checkmarkColor = MaterialTheme.colorScheme.background,
                ),
            )
        }
    }
}

private fun sportText(resources: Resources, sport: Int?): String = Sport.textOf(
    resources,
    if (sport == null) DB.ACTIVITY.SPORT_RUNNING else Sport.valueOf(sport).dbValue,
)
