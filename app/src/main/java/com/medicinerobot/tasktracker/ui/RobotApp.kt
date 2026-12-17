package com.medicinerobot.tasktracker.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medicinerobot.tasktracker.robot.RobotConnection
import com.medicinerobot.tasktracker.robot.RobotViewModel
import com.medicinerobot.tasktracker.task.TaskViewModel

@Composable
fun RobotApp(
    viewModel: RobotViewModel,
    taskViewModel: TaskViewModel,
    onConnect: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val taskState by taskViewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // StateFlow.value bir Compose state'i olmadigi icin snapshotFlow kullanilmaz;
    // akis dogrudan toplanir ve her yeni robot durumu gorev modeline iletilir.
    LaunchedEffect(viewModel, taskViewModel) {
        viewModel.uiState.collect { current ->
            taskViewModel.onRobotSample(current.connection, current.status, current.statusAtMillis)
        }
    }

    Scaffold { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Denge Robotu",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                ConnectionLabel(state.connection, modifier = Modifier.padding(end = 8.dp))
                Button(
                    onClick = {
                        viewModel.releaseDrive()
                        viewModel.stopMotors()
                    },
                    enabled = state.connection is RobotConnection.Connected,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Motorları kapat")
                }
            }

            SecondaryScrollableTabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = {
                        if (tab != 0) viewModel.releaseDrive()
                        tab = 0
                    },
                    text = { Text("Kontrol") },
                )
                Tab(
                    selected = tab == 1,
                    onClick = {
                        if (tab == 1) return@Tab
                        tab = 1
                        if (state.connection is RobotConnection.Connected && state.settings.settings == null) {
                            viewModel.loadSettings()
                        }
                    },
                    text = { Text("Gelişmiş ayarlar") },
                )
                Tab(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    text = { Text("Görev Takibi") },
                )
            }

            when (tab) {
                0 -> ControlScreen(state = state, viewModel = viewModel, onConnect = onConnect)
                1 -> SettingsScreen(state = state.settings, viewModel = viewModel)
                else -> TaskScreen(state = taskState, viewModel = taskViewModel)
            }
        }
    }
}

@Composable
private fun ConnectionLabel(connection: RobotConnection, modifier: Modifier = Modifier) {
    val (text, color) = when (connection) {
        is RobotConnection.Connected -> "Robota bağlı" to MaterialTheme.colorScheme.primary
        RobotConnection.Requesting -> "Robot ağı isteniyor…" to MaterialTheme.colorScheme.onSurfaceVariant
        RobotConnection.Connecting -> "Bağlanıyor…" to MaterialTheme.colorScheme.onSurfaceVariant
        RobotConnection.Disconnected, is RobotConnection.Failed ->
            "Bağlantı yok" to MaterialTheme.colorScheme.error
    }
    Text(text = text, color = color, style = MaterialTheme.typography.bodySmall, modifier = modifier)
}
