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
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.runnerup.common.R as CommonR

class RunComposeHost(
    context: Context,
    initialState: RunUiState,
    onNewLap: Runnable,
    onPauseResume: Runnable,
    onStop: Runnable,
    onScreenTap: LongTapCallback,
) {
    fun interface LongTapCallback {
        fun onDown(eventTimeMillis: Long)
    }

    private val _state = MutableStateFlow(initialState)
    val state = _state.asStateFlow()

    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                RunScreen(
                    state = uiState,
                    onNewLap = { onNewLap.run() },
                    onPauseResume = { onPauseResume.run() },
                    onStop = { onStop.run() },
                    onPointerDown = { eventTime -> onScreenTap.onDown(eventTime) },
                )
            }
        }
    }

    fun updateState(newState: RunUiState) {
        _state.value = newState
    }
}

private val CardShape = RoundedCornerShape(7.dp)
private val ButtonShape = RoundedCornerShape(5.dp)

private val MetricCardBrush = Brush.linearGradient(
    colors = listOf(Color(0xDD000000), Color(0xDD2ECCFA)),
)

private val BlueButtonBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF113366), Color(0xFF001122)),
)

private val GreenButtonBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF7FB883), Color(0xFF1B5934)),
)

private val RedButtonBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFFAB5671), Color(0xFFAB373A)),
)

private val GrayButtonBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF555555), Color(0xFF222222)),
)

@Composable
fun RunScreen(
    state: RunUiState,
    modifier: Modifier = Modifier,
    onNewLap: () -> Unit = {},
    onPauseResume: () -> Unit = {},
    onStop: () -> Unit = {},
    onPointerDown: (Long) -> Unit = {},
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.currentStepIndex, state.workoutRows.size) {
        if (state.currentStepIndex in state.workoutRows.indices) {
            listState.animateScrollToItem(state.currentStepIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    onPointerDown(down.uptimeMillis.takeIf { it > 0L } ?: SystemClock.uptimeMillis())
                }
            },
    ) {
        // Metric header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            RunHeaderText(
                text = stringResource(CommonR.string.time),
                modifier = Modifier.weight(1f),
            )
            RunHeaderText(
                text = stringResource(CommonR.string.distance),
                modifier = Modifier.weight(1f),
            )
            RunHeaderText(
                text = state.velocityLabel.ifEmpty { stringResource(CommonR.string.Pace) },
                modifier = Modifier.weight(1f),
            )
            if (state.showHr) {
                RunHeaderText(
                    text = stringResource(CommonR.string.metrics_heartrate),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 3.dp),
                )
            }
        }

        // Metric cards
        MetricRowCard(
            title = stringResource(CommonR.string.Total),
            rowState = state.total,
            showHr = state.showHr,
        )
        if (state.showInterval) {
            MetricRowCard(
                title = stringResource(CommonR.string.Interval),
                rowState = state.interval,
                showHr = state.showHr,
            )
        }
        MetricRowCard(
            title = stringResource(CommonR.string.Lap),
            rowState = state.lap,
            showHr = state.showHr,
        )
        MetricRowCard(
            title = stringResource(CommonR.string.Current),
            rowState = state.current,
            showHr = state.showHr,
        )

        // Countdown box
        if (state.countdownVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.countdownText,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CardShape)
                        .background(MetricCardBrush)
                        .border(2.dp, Color.White, CardShape)
                        .padding(20.dp),
                )
            }
        }

        // Workout steps list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(state.workoutRows) { row ->
                WorkoutStepRow(row = row)
            }
        }

        // Optional HR debug log
        if (state.hrDebugVisible) {
            Text(
                text = state.hrDebugText,
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 120.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        // Bottom control buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
        ) {
            RunActionButton(
                text = state.lapButtonText.ifEmpty { stringResource(CommonR.string.Lap) },
                iconRes = CommonR.drawable.ic_av_newlap,
                brush = BlueButtonBrush,
                onClick = onNewLap,
                modifier = Modifier.weight(1f),
            )
            RunActionButton(
                text = stringResource(
                    if (state.isPaused) CommonR.string.Resume else CommonR.string.Pause,
                ),
                iconRes = if (state.isPaused) {
                    CommonR.drawable.ic_av_play_arrow
                } else {
                    CommonR.drawable.ic_av_pause
                },
                brush = if (state.isPaused) GreenButtonBrush else BlueButtonBrush,
                onClick = onPauseResume,
                modifier = Modifier.weight(1f),
            )
        }
        RunActionButton(
            text = stringResource(CommonR.string.Stop),
            iconRes = CommonR.drawable.ic_av_stop,
            brush = if (state.buttonsLocked) GrayButtonBrush else RedButtonBrush,
            onClick = onStop,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RunHeaderText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 15.sp,
        fontStyle = FontStyle.Italic,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun MetricRowCard(
    title: String,
    rowState: MetricRowState,
    showHr: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MetricCardBrush)
            .border(2.dp, Color.White, CardShape)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(start = 10.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetricValueText(rowState.time, Modifier.weight(1f))
            MetricValueText(rowState.distance, Modifier.weight(1f))
            MetricValueText(rowState.pace, Modifier.weight(1f))
            if (showHr) {
                MetricValueText(
                    rowState.hr,
                    Modifier
                        .weight(1f)
                        .padding(end = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricValueText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 20.sp,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun WorkoutStepRow(row: RunWorkoutRowState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (row.isCurrent) Color(0xFF333333) else Color.Black)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(
            text = row.intensity,
            color = Color.White,
            modifier = Modifier
                .weight(1f)
                .padding(start = (row.level * 10).dp),
        )
        Text(
            text = row.durationType,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = row.durationValue,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = row.targetPace,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RunActionButton(
    text: String,
    @DrawableRes iconRes: Int,
    brush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(3.dp)
            .heightIn(min = 48.dp)
            .clip(ButtonShape)
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(end = 28.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(24.dp),
        )
    }
}

@Preview(name = "Run Screen (Dark)")
@Composable
fun RunScreenPreview() {
    RunnerUpTheme {
        RunScreen(
            state = RunUiState(
                velocityLabel = "min/km",
                showHr = true,
                showInterval = true,
                total = MetricRowState(time = "12:34", distance = "2.50", pace = "5:00", hr = "145"),
                interval = MetricRowState(time = "05:00", distance = "1.00", pace = "5:00", hr = "150"),
                lap = MetricRowState(time = "05:00", distance = "1.00", pace = "5:00", hr = "150"),
                current = MetricRowState(pace = "4:50", hr = "155"),
                workoutRows = listOf(
                    RunWorkoutRowState("Warm up", 0, "Time", "05:00", "", false),
                    RunWorkoutRowState("Active", 1, "Distance", "1.00 km", "4:45-5:15", true),
                    RunWorkoutRowState("Rest", 1, "Time", "01:00", "", false),
                ),
                currentStepIndex = 1,
                lapButtonText = "Lap",
            ),
        )
    }
}
