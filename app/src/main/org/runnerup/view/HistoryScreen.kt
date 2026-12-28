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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.util.Formatter
import org.runnerup.workout.Sport

class HistoryComposeHost(
    context: Context,
    state: StateFlow<HistoryUiState>,
    formatter: Formatter,
    actions: HistoryScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                HistoryScreen(uiState, formatter, actions)
            }
        }
    }
}

interface HistoryScreenActions {
    fun onActivityClick(id: Long)

    fun onAddClick()
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    formatter: Formatter,
    actions: HistoryScreenActions,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = RunnerUpTheme.colors.appBar,
            contentColor = RunnerUpTheme.colors.onAppBar,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = stringResource(CommonR.string.History),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = dimensionResource(R.dimen.margin_for_fab)),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                    key(state.loadCount) {
                        HistoryRow(item, formatter, onClick = { actions.onActivityClick(item.id) })
                    }
                    if (index < state.items.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            FloatingActionButton(
                onClick = actions::onAddClick,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add_white_24dp),
                    contentDescription = stringResource(CommonR.string.Add_manual_entry),
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, formatter: Formatter, onClick: () -> Unit) {
    val sportColor = colorResource(Sport.colorOf(item.sport))
    val descriptionColor = MaterialTheme.colorScheme.onSurfaceVariant
    val distance = item.distance
    val time = item.time

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        if (item.startsMonth) {
            Text(
                text = formatter.formatMonth(Date(item.startTime * 1000)),
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(Sport.drawableColored16Of(item.sport)),
                contentDescription = stringResource(CommonR.string.Sport),
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(
                text = distance?.let {
                    formatter.formatDistance(Formatter.Format.TXT_SHORT, it.toLong())
                }.orEmpty(),
                color = sportColor,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatter.formatDateTime(item.startTime),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        Row {
            Text(
                text = time?.let {
                    formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, it)
                }.orEmpty(),
                color = descriptionColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (distance != null && time != null && time != 0L) {
                    formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_LONG, distance / time)
                } else {
                    ""
                },
                color = descriptionColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = item.avgHr?.let {
                    formatter.formatHeartRate(Formatter.Format.TXT_SHORT, it.toDouble())
                }.orEmpty(),
                color = sportColor,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
