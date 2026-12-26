package org.runnerup.view

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.runnerup.R

class DetailComposeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DetailScreen(
                        onBack = { finish() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(onBack: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Summary", "Laps", "Map", "Graph", "Uploads")

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Workout Details") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            // Can use back icon
                        }
                    }
                )
                // Appbar statistics
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Distance: 0.00 km")
                    Text(text = "Time: 00:00")
                    Text(text = "Pace: 0:00 /km")
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Button(
                    onClick = { /* Resume */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Resume")
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { /* Upload */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Upload")
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { /* Save */ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Save")
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { /* Discard */ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Discard")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(text = title) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                when (selectedTab) {
                    0 -> SummaryTabContent()
                    1 -> Text("Laps Content")
                    2 -> Text("Map Content")
                    3 -> Text("Graph Content")
                    4 -> Text("Uploads Content")
                }
            }
        }
    }
}

@Composable
fun SummaryTabContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = "Running",
            onValueChange = {},
            label = { Text("Sport") },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true
        )
        OutlinedTextField(
            value = "",
            onValueChange = {},
            label = { Text("Manual Distance") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = "",
            onValueChange = {},
            label = { Text("Notes about your workout") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4
        )
    }
}
