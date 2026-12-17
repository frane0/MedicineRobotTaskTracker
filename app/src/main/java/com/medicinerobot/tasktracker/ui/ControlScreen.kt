package com.medicinerobot.tasktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medicinerobot.tasktracker.robot.RobotConnection
import com.medicinerobot.tasktracker.robot.RobotDirection
import com.medicinerobot.tasktracker.robot.RobotStatus
import com.medicinerobot.tasktracker.robot.RobotUiState
import com.medicinerobot.tasktracker.robot.RobotViewModel

@Composable
fun ControlScreen(state: RobotUiState, viewModel: RobotViewModel, onConnect: () -> Unit) {
    val status = state.status
    val connected = state.connection is RobotConnection.Connected
    val busy = status?.busy == true || status?.state == RobotStatus.STATE_CALIBRATING
    val stateName = status?.state ?: ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ConnectionCard(state, onConnect, viewModel)

        // Denge ve sürüş
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Denge ve sürüş", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Açılışta ve ayar uygulandıktan sonra motorlar kapalı kalır. Robotu denge duruşunda tutup dengeyi başlatın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = viewModel::startBalance,
                        enabled = connected && !busy && status?.ready == true &&
                            stateName != RobotStatus.STATE_ACTIVE && stateName != RobotStatus.STATE_MOTOR_TEST,
                    ) { Text("Dengeyi başlat") }
                    OutlinedButton(
                        onClick = viewModel::calibrate,
                        enabled = connected && !busy && stateName == RobotStatus.STATE_CLOSED,
                    ) { Text("Yeniden kalibre et") }
                }
                DrivePad(state, viewModel)
                SliderRow(
                    label = "Sürüş",
                    value = state.drivePercent,
                    onChange = viewModel::setDrivePercent,
                )
                SliderRow(
                    label = "Dönüş",
                    value = state.turnPercent,
                    onChange = viewModel::setTurnPercent,
                )
                Text(
                    "Yön tuşları / W A S D ile de sürülebilir. Ortadaki düğme yalnızca sürüş isteğini bırakır; denge devam eder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                Text("Motor yönü kısa testi — tekerlekler boşta olmalı", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.motorTest(0) },
                        enabled = connected && !busy && status?.ready == true && stateName != RobotStatus.STATE_MOTOR_TEST,
                    ) { Text("Sol ileri") }
                    OutlinedButton(
                        onClick = { viewModel.motorTest(1) },
                        enabled = connected && !busy && status?.ready == true && stateName != RobotStatus.STATE_MOTOR_TEST,
                    ) { Text("Sağ ileri") }
                    OutlinedButton(
                        onClick = { viewModel.motorTest(2) },
                        enabled = connected && !busy && status?.ready == true && stateName != RobotStatus.STATE_MOTOR_TEST,
                    ) { Text("İkisi ileri") }
                }
            }
        }

        // Canlı durum
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Canlı durum", style = MaterialTheme.typography.titleMedium)
                if (status == null) {
                    Text("Telemetri bekleniyor…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    StatsGrid(status)
                    if (status.isCalibrating) {
                        LinearProgressIndicator(
                            progress = { (status.calibrationPercent.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = status.notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Motorları kapat düğmesi yazılımdan durdurur; fiziksel güç kesmenin yerine geçmez.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Kalibrasyon
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Kalibrasyon", style = MaterialTheme.typography.titleMedium)
                if (status == null) {
                    Text("Kalibrasyon bekleniyor.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        text = when {
                            status.isCalibrating -> "Ölçülüyor: robotu hareketsiz tutun."
                            !status.calibrationReady ->
                                if (status.savedCalibration) {
                                    "Etkin kalibrasyon hazır değil. Yeniden ölçün veya kayıtlı kalibrasyona dönün."
                                } else {
                                    "İlk kalibrasyonu yapın; uygun sonucu bulunca kaydedin."
                                }
                            status.calibrationMatchesSaved ->
                                "Etkin kalibrasyon kalıcı kayıtla aynı. Sonraki açılışta kullanılacak."
                            status.savedCalibration ->
                                "Etkin kalibrasyon kayıtlı değerden farklı. Uygunsa motorları kapatıp kaydedin."
                            else -> "Etkin kalibrasyon henüz kaydedilmedi. Uygunsa motorları kapatıp kaydedin."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Stat("Denge referansı", if (status.calibrationReady) fmt(status.reference) + "°" else "–")
                        Stat("Kalıcı kayıt", if (status.savedCalibration) "Kayıt var" else "Kayıt yok")
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = viewModel::saveCalibration,
                            enabled = connected && !busy && stateName == RobotStatus.STATE_CLOSED && status?.calibrationReady == true,
                        ) { Text("Mevcut kalibrasyonu kaydet") }
                        OutlinedButton(
                            onClick = viewModel::loadCalibration,
                            enabled = connected && !busy && stateName == RobotStatus.STATE_CLOSED && status?.savedCalibration == true,
                        ) { Text("Kayıtlı kalibrasyona dön") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = viewModel::calibrateGyro,
                            enabled = connected && !busy && stateName == RobotStatus.STATE_CLOSED && status?.calibrationReady == true,
                        ) { Text("Yalnızca jiroskopu kalibre et") }
                        BackupButton(viewModel, enabled = connected && status?.calibrationReady == true && !busy)
                    }
                }
                Text(
                    "Yeni denemeler kaydınızı değiştirmez; yalnızca Kaydet ile üzerine yazılır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ConnectionCard(state: RobotUiState, onConnect: () -> Unit, viewModel: RobotViewModel) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (val connection = state.connection) {
                is RobotConnection.Connected -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Robota bağlı", color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::disconnect) { Text("Bağlantıyı kes") }
                    }
                }
                RobotConnection.Requesting -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            "Sistem penceresinden DengeRobot ağını seçin.",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                RobotConnection.Connecting -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Robota bağlanılıyor…", modifier = Modifier.weight(1f))
                    }
                }
                RobotConnection.Disconnected -> {
                    Button(onClick = onConnect) { Text("Robota bağlan") }
                    Text(
                        "Uygulama DengeRobot ağına (robot1234) bağlanacak ve 192.168.4.1 üzerinden konuşacak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is RobotConnection.Failed -> {
                    Button(onClick = onConnect) { Text("Tekrar bağlan") }
                    Text(
                        connection.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrivePad(state: RobotUiState, viewModel: RobotViewModel) {
    val held = state.heldDirections
    val connected = state.connection is RobotConnection.Connected
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .onPreviewKeyEvent { event ->
                val direction = when (event.key) {
                    Key.W, Key.DirectionUp -> RobotDirection.UP
                    Key.S, Key.DirectionDown -> RobotDirection.DOWN
                    Key.A, Key.DirectionLeft -> RobotDirection.LEFT
                    Key.D, Key.DirectionRight -> RobotDirection.RIGHT
                    else -> null
                }
                when {
                    direction != null && event.type == KeyEventType.KeyDown -> {
                        viewModel.pressDirection(direction)
                        true
                    }
                    direction != null && event.type == KeyEventType.KeyUp -> {
                        viewModel.releaseDirection(direction)
                        true
                    }
                    event.key == Key.Spacebar && event.type == KeyEventType.KeyDown -> {
                        viewModel.releaseDrive()
                        viewModel.stopMotors()
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldButton(
                text = "▲",
                held = RobotDirection.UP in held,
                enabled = connected,
                onHold = { viewModel.pressDirection(RobotDirection.UP) },
                onRelease = { viewModel.releaseDirection(RobotDirection.UP) },
                modifier = Modifier.size(width = 76.dp, height = 64.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton(
                    text = "◀",
                    held = RobotDirection.LEFT in held,
                    enabled = connected,
                    onHold = { viewModel.pressDirection(RobotDirection.LEFT) },
                    onRelease = { viewModel.releaseDirection(RobotDirection.LEFT) },
                    modifier = Modifier.size(width = 76.dp, height = 64.dp),
                )
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.releaseDrive()
                    },
                    modifier = Modifier.size(width = 76.dp, height = 64.dp),
                ) {
                    Text("Sürüşü\nbırak", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                }
                HoldButton(
                    text = "▶",
                    held = RobotDirection.RIGHT in held,
                    enabled = connected,
                    onHold = { viewModel.pressDirection(RobotDirection.RIGHT) },
                    onRelease = { viewModel.releaseDirection(RobotDirection.RIGHT) },
                    modifier = Modifier.size(width = 76.dp, height = 64.dp),
                )
            }
            HoldButton(
                text = "▼",
                held = RobotDirection.DOWN in held,
                enabled = connected,
                onHold = { viewModel.pressDirection(RobotDirection.DOWN) },
                onRelease = { viewModel.releaseDirection(RobotDirection.DOWN) },
                modifier = Modifier.size(width = 76.dp, height = 64.dp),
            )
        }
    }
}

@Composable
private fun HoldButton(
    text: String,
    held: Boolean,
    enabled: Boolean,
    onHold: () -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (held) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val content = if (held) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) container else container.copy(alpha = 0.45f))
            .pointerInput(enabled) {
                detectTapGestures(
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        onHold()
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = content, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun SliderRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.width(64.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 10f..100f,
            steps = 89,
            modifier = Modifier.weight(1f),
        )
        Text("%${fmtInt(value)}", modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun StatsGrid(status: RobotStatus) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Durum", status.state, Modifier.weight(1f))
            Stat("Açı", "${fmt(status.angleRoll)}°", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Sol PWM", fmtInt(status.leftPwm), Modifier.weight(1f))
            Stat("Sağ PWM", fmtInt(status.rightPwm), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Denge hatası", "${fmt(status.error)}°", Modifier.weight(1f))
            Stat("Öğrenilen düzeltme", "${fmt(status.trim)}°", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Dönüş hızı", "${fmt(status.yawRate, 2)}°/s", Modifier.weight(1f))
            Stat("Dönüş düzeltmesi", fmt(status.turnPwm, 2), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}
