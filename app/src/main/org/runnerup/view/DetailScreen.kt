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
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR

/**
 * Hosts the screen in an activity.
 *
 * The map, the graph and the heart rate zones are Android views, owned by the activity.
 */
class DetailComposeHost(
    context: Context,
    state: StateFlow<DetailUiState>,
    actions: DetailScreenActions,
    mapView: View?,
    graphView: View,
    hrZonesView: View,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                DetailScreen(uiState, actions, mapView, graphView, hrZonesView)
            }
        }
    }
}

@Composable
fun DetailScreen(
    state: DetailUiState,
    actions: DetailScreenActions,
    mapView: View?,
    graphView: View?,
    hrZonesView: View?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        DetailAppBar(state, actions)
        DetailTabRow(state, actions)
        DetailTabContent(
            state = state,
            actions = actions,
            mapView = mapView,
            graphView = graphView,
            hrZonesView = hrZonesView,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        if (state.showButtons) {
            DetailButtons(state, actions)
        }
    }
}

@Composable
private fun DetailAppBar(state: DetailUiState, actions: DetailScreenActions) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = RunnerUpTheme.colors.appBar,
        contentColor = RunnerUpTheme.colors.onAppBar,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 4.dp),
            ) {
                IconButton(onClick = actions::onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back_white_24dp),
                        contentDescription = stringResource(CommonR.string.Navigate_back),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = state.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 20.dp),
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.width(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert_white_24dp),
                            contentDescription = stringResource(CommonR.string.More_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        offset = DpOffset(0.dp, (-48).dp),
                    ) {
                        listOf(
                            CommonR.string.Share_activity to actions::onShare,
                            CommonR.string.Edit_activity to actions::onEdit,
                            CommonR.string.Recompute_activity to actions::onRecompute,
                            CommonR.string.path_simplification_menu to actions::onSimplify,
                            CommonR.string.Delete_activity to actions::onDelete,
                        ).forEach { (label, onClick) ->
                            DropdownMenuItem(
                                text = { Text(text = stringResource(label), fontSize = 16.sp) },
                                onClick = {
                                    menuExpanded = false
                                    onClick()
                                },
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
            ) {
                AppBarTotal(state.distance, Modifier.weight(1f))
                AppBarSeparator()
                AppBarTotal(state.time, Modifier.weight(1f))
                if (state.pace != null) {
                    AppBarSeparator()
                    AppBarTotal(state.pace, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AppBarTotal(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun AppBarSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(16.dp)
            .background(RunnerUpTheme.colors.onAppBar),
    )
}

@Composable
private fun DetailTabRow(state: DetailUiState, actions: DetailScreenActions) {
    val tabs = state.tabs
    RunnerUpTabRow(
        titles = tabs.map { tab ->
            stringResource(
                when (tab) {
                    DetailTab.NOTES -> CommonR.string.Notes
                    DetailTab.LAPS -> CommonR.string.Laps
                    DetailTab.MAP -> CommonR.string.Map
                    DetailTab.GRAPH -> CommonR.string.Graph
                    DetailTab.UPLOAD -> CommonR.string.Upload
                },
            )
        },
        selectedIndex = tabs.indexOf(state.selectedTab).coerceAtLeast(0),
        onSelect = { index -> actions.onTabSelected(tabs[index]) },
    )
}

@Composable
private fun DetailTabContent(
    state: DetailUiState,
    actions: DetailScreenActions,
    mapView: View?,
    graphView: View?,
    hrZonesView: View?,
    modifier: Modifier = Modifier,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    // The buttons are above the navigation bar, so only a screen without them has to avoid it
    val bottomInset = if (state.showButtons) {
        0.dp
    } else {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    }

    Box(modifier = modifier) {
        // The map stops working if it is detached, so keep it here also when it is not shown
        if (mapView != null) {
            RetainedView(view = mapView, visible = state.selectedTab == DetailTab.MAP)
        }
        if (graphView != null) {
            RetainedView(
                view = graphView,
                visible = state.selectedTab == DetailTab.GRAPH,
                modifier = Modifier.padding(
                    start = margin,
                    top = margin,
                    end = margin,
                    bottom = margin + bottomInset,
                ),
            )
        }
        when (state.selectedTab) {
            DetailTab.NOTES -> NotesTab(state, actions, hrZonesView, bottomInset)
            DetailTab.LAPS -> LapsTab(state, bottomInset)
            DetailTab.UPLOAD -> UploadTab(state, actions, bottomInset)
            DetailTab.MAP, DetailTab.GRAPH -> {}
        }
    }
}

/** An Android view that stays attached to the window when it is hidden. */
@Composable
private fun RetainedView(view: View, visible: Boolean, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { view.detached() },
        update = { it.visibility = if (visible) View.VISIBLE else View.GONE },
        // The map draws outside its bounds if it is not clipped
        modifier = if (visible) {
            Modifier
                .fillMaxSize()
                .then(modifier)
                .clipToBounds()
        } else {
            Modifier.size(0.dp)
        },
    )
}

private fun View.detached(): View {
    (parent as? ViewGroup)?.removeView(this)
    return this
}

@Composable
private fun NotesTab(
    state: DetailUiState,
    actions: DetailScreenActions,
    hrZonesView: View?,
    bottomInset: Dp,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    var showSportDialog by remember { mutableStateOf(false) }
    var showDistanceDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = margin, top = margin, end = margin, bottom = margin + bottomInset),
    ) {
        SettingRow(
            label = stringResource(CommonR.string.Sport),
            value = state.sports.getOrElse(state.sport) { "" },
            enabled = state.edit,
            onClick = { showSportDialog = true },
        )
        if (state.showManualDistance) {
            SettingRow(
                label = stringResource(CommonR.string.Distance),
                value = state.manualDistance,
                onClick = { showDistanceDialog = true },
            )
        }
        NotesField(
            notes = state.notes,
            editable = state.edit,
            onNotesChanged = actions::onNotesChanged,
        )
        if (hrZonesView != null) {
            AndroidView(
                factory = { hrZonesView.detached() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showSportDialog) {
        SingleChoiceDialog(
            title = stringResource(CommonR.string.Sport),
            options = state.sports,
            selectedIndex = state.sport,
            onDismiss = { showSportDialog = false },
            onSelect = { index ->
                showSportDialog = false
                actions.onSportSelected(index)
            },
        )
    }
    if (showDistanceDialog) {
        DistancePickerDialog(
            title = stringResource(CommonR.string.Distance),
            initialMeters = state.manualDistanceMeters,
            onDismiss = { showDistanceDialog = false },
            onConfirm = { meters ->
                showDistanceDialog = false
                actions.onManualDistanceChanged(meters)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotesField(notes: String, editable: Boolean, onNotesChanged: (String) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
    )
    BasicTextField(
        value = notes,
        onValueChange = onNotesChanged,
        readOnly = !editable,
        textStyle = LocalTextStyle.current.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 18.sp,
        ),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 4,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth(),
    ) { innerTextField ->
        TextFieldDefaults.DecorationBox(
            value = notes,
            innerTextField = innerTextField,
            enabled = true,
            singleLine = false,
            visualTransformation = VisualTransformation.None,
            interactionSource = interactionSource,
            placeholder = {
                Text(
                    text = stringResource(CommonR.string.Notes_about_your_workout),
                    fontSize = 18.sp,
                )
            },
            colors = colors,
            // The padding of an EditText
            contentPadding = PaddingValues(start = 4.dp, top = 10.dp, end = 4.dp, bottom = 11.dp),
        )
    }
}

@Composable
private fun LapsTab(state: DetailUiState, bottomInset: Dp) {
    val margin = dimensionResource(R.dimen.activity_margin)
    LazyColumn(
        contentPadding = PaddingValues(
            start = margin,
            top = margin,
            end = margin,
            bottom = margin + bottomInset,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(state.laps) { index, lap ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                LapValue(lap.type, Modifier.weight(0.8f))
                LapValue(lap.time, Modifier.weight(1f))
                LapValue(lap.distance, Modifier.weight(1f))
                LapValue(lap.pace, Modifier.weight(1f))
                if (state.showLapHr) {
                    LapValue(lap.hr, Modifier.weight(1f))
                }
            }
            if (index < state.laps.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun LapValue(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun UploadTab(
    state: DetailUiState,
    actions: DetailScreenActions,
    bottomInset: Dp,
) {
    val margin = dimensionResource(R.dimen.activity_margin)
    LazyColumn(
        contentPadding = PaddingValues(
            start = margin,
            top = margin,
            end = margin,
            bottom = margin + bottomInset,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.uploads, key = { it.name }) { upload ->
            UploadRow(upload, actions)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item {
            GradientButton(
                text = stringResource(CommonR.string.Configure_accounts),
                brush = RunnerUpTheme.colors.actionButton,
                onClick = actions::onConfigureAccounts,
                fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun UploadRow(upload: UploadRowState, actions: DetailScreenActions) {
    val checked = upload.uploaded || upload.selected
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = upload.name,
            color = if (upload.hasLink) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontSize = 14.sp,
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = upload.hasLink) { actions.onOpenUpload(upload.name) }
                .padding(vertical = 14.dp),
        )
        // An uploaded activity can only be cleared, with a long press
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Checkbox,
                    onLongClick = if (upload.uploaded) {
                        { actions.onClearUpload(upload.name) }
                    } else {
                        null
                    },
                    onClick = {
                        if (!upload.uploaded) {
                            actions.onUploadSelected(upload.name, !upload.selected)
                        }
                    },
                )
                .semantics { toggleableState = ToggleableState(checked) },
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Text(
                text = stringResource(
                    if (upload.uploaded) CommonR.string.Uploaded else CommonR.string.Upload,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun DetailButtons(state: DetailUiState, actions: DetailScreenActions) {
    val colors = RunnerUpTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
    ) {
        if (state.saveMode) {
            GradientButton(
                text = stringResource(CommonR.string.Resume),
                iconRes = CommonR.drawable.ic_av_play_arrow,
                brush = colors.actionButton,
                onClick = actions::onResumeClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.showUploadButton) {
            GradientButton(
                text = stringResource(CommonR.string.Upload),
                brush = colors.actionButton,
                onClick = actions::onUploadClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.edit) {
            GradientButton(
                text = stringResource(CommonR.string.Save),
                brush = colors.resumeButton,
                onClick = actions::onSaveClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.saveMode) {
            GradientButton(
                text = stringResource(CommonR.string.Discard),
                brush = colors.stopButton,
                onClick = actions::onDiscardClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
