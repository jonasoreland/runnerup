package org.runnerup.view

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.runnerup.R

class DetailComposeHost(
    context: Context,
    private val actions: DetailScreenActions,
    private val mapViewProvider: () -> View?,
    private val graphViewProvider: () -> View?,
    private val hrZonesContainerProvider: () -> View?
) {
    val composeView = ComposeView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private var currentState by mutableStateOf(DetailUiState())

    init {
        composeView.setContent {
            RunnerUpTheme {
                DetailScreen(
                    state = currentState,
                    actions = actions,
                    mapViewProvider = mapViewProvider,
                    graphViewProvider = graphViewProvider,
                    hrZonesContainerProvider = hrZonesContainerProvider
                )
            }
        }
    }

    fun updateState(state: DetailUiState) {
        currentState = state
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: DetailUiState,
    actions: DetailScreenActions,
    mapViewProvider: () -> View?,
    graphViewProvider: () -> View?,
    hrZonesContainerProvider: () -> View?
) {
    val tabs = mutableListOf<Pair<DetailTab, String>>().apply {
        add(DetailTab.NOTES to "Notes")
        add(DetailTab.LAPS to "Laps")
        if (state.mapTabVisible) {
            add(DetailTab.MAP to "Map")
        }
        add(DetailTab.GRAPH to "Graph")
        add(DetailTab.UPLOAD to "Upload")
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { actions.onBack() }) {
                        // Use text or simple label / basic icon since vector icons might differ
                        Text("←", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { actions.onShare() }) {
                            Text("Share", color = Color.White)
                        }
                        TextButton(onClick = { actions.onEdit() }) {
                            Text("Edit", color = Color.White)
                        }
                    }
                }

                // Statistics row (distance, time, pace)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        text = state.distanceText,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.showPaceSeparator) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color.White)
                        )
                    }
                    Text(
                        text = state.timeText,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.showPaceSeparator) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color.White)
                        )
                    }
                    Text(
                        text = state.paceText,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.mode == 0) { // MODE_SAVE
                    Button(
                        onClick = { actions.onResumeClick() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Resume")
                    }
                    Button(
                        onClick = { actions.onUploadClick() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Upload")
                    }
                    Button(
                        onClick = { actions.onSaveClick() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save")
                    }
                    Button(
                        onClick = { actions.onDiscardClick() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Discard")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val selectedIndex = tabs.indexOfFirst { it.first == state.selectedTab }.coerceAtLeast(0)
            PrimaryScrollableTabRow(selectedTabIndex = selectedIndex) {
                tabs.forEachIndexed { _, pair ->
                    Tab(
                        selected = state.selectedTab == pair.first,
                        onClick = { actions.onTabSelected(pair.first) },
                        text = { Text(pair.second) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                when (state.selectedTab) {
                    DetailTab.NOTES -> NotesTabContent(state, actions, hrZonesContainerProvider)
                    DetailTab.LAPS -> LapsTabContent(state)
                    DetailTab.MAP -> {
                        AndroidView(
                            factory = { ctx ->
                                mapViewProvider() ?: View(ctx)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    DetailTab.GRAPH -> {
                        AndroidView(
                            factory = { ctx ->
                                graphViewProvider() ?: View(ctx)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    DetailTab.UPLOAD -> UploadTabContent(state, actions)
                }
            }
        }
    }
}

@Composable
fun NotesTabContent(
    state: DetailUiState,
    actions: DetailScreenActions,
    hrZonesContainerProvider: () -> View?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = state.sportName,
            onValueChange = {},
            label = { Text("Sport") },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            enabled = state.edit,
            trailingIcon = {
                if (state.edit) {
                    TextButton(onClick = { actions.onSportClick() }) {
                        Text("Change")
                    }
                }
            }
        )

        if (state.showManualDistance) {
            OutlinedTextField(
                value = state.manualDistanceText,
                onValueChange = { actions.onManualDistanceChanged(it) },
                label = { Text("Distance") },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.edit
            )
        }

        OutlinedTextField(
            value = state.notesText,
            onValueChange = { actions.onNotesChanged(it) },
            label = { Text("Notes about your workout") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            enabled = state.edit
        )

        if (state.showHrZonesBar) {
            AndroidView(
                factory = { ctx ->
                    hrZonesContainerProvider() ?: View(ctx)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )
        }
    }
}

@Composable
fun LapsTabContent(state: DetailUiState) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.laps.forEach { lap ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(lap.typeLabel)
                    Text(lap.distanceText)
                    Text(lap.timeText)
                    Text(lap.paceText)
                    if (lap.hrVisible) {
                        Text(lap.hrText)
                    }
                }
            }
        }
    }
}

@Composable
fun UploadTabContent(state: DetailUiState, actions: DetailScreenActions) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.reports.forEach { report ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(report.name)
                Checkbox(
                    checked = report.selected,
                    onCheckedChange = { checked ->
                        actions.onAccountCheckedChange(report.id, checked)
                    }
                )
            }
        }
    }
}
