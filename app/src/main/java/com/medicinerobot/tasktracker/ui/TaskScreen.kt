package com.medicinerobot.tasktracker.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.medicinerobot.tasktracker.task.Movement
import com.medicinerobot.tasktracker.task.SavedResult
import com.medicinerobot.tasktracker.task.TaskPhase
import com.medicinerobot.tasktracker.task.TaskType
import com.medicinerobot.tasktracker.task.TaskUiState
import com.medicinerobot.tasktracker.task.TaskViewModel
import com.medicinerobot.tasktracker.task.TravelDirection
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TaskScreen(state: TaskUiState, viewModel: TaskViewModel) {
    val now = rememberNowMillis()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.phase != TaskPhase.RESULT) {
            TaskCameraSection(state, viewModel)
        }
        when (state.phase) {
            TaskPhase.SELECT -> SelectContent(state, now, viewModel)
            TaskPhase.RUNNING -> RunningContent(state, viewModel)
            TaskPhase.RESULT -> ResultContent(state, viewModel)
        }
    }
}

@Composable
private fun TaskCameraSection(state: TaskUiState, viewModel: TaskViewModel) {
    val context = LocalContext.current
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraGranted = granted
    }
    LaunchedEffect(cameraGranted) {
        if (!cameraGranted) launcher.launch(Manifest.permission.CAMERA)
    }
    Text(
        text = "Telefonu parkurun yan-üstüne sabitleyin. Robot etiketi ID 1, zemin 10–13, istasyon 20, kutu 30.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (cameraGranted) {
        TaskCameraPreview(
            analyzer = viewModel.analyzer,
            onAnalysis = viewModel::onVision,
            recording = state.recording,
            outputFile = state.recordingFile,
            onVideoFinalized = viewModel::onVideoFinalized,
            onVideoUnavailable = viewModel::onVideoUnavailable,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp)),
        )
        val vision = state.vision
        Text(
            text = when {
                vision?.robotTagSeen == true -> "Robot etiketi görüldü"
                vision != null -> "Robot etiketi aranıyor"
                else -> "Kamera açık; etiket bekleniyor"
            },
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        Text("Kamera izni olmadan hareket izlenemez.")
        TextButton(
            onClick = { launcher.launch(Manifest.permission.CAMERA) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Kamera iznini ver")
        }
    }
}

@Composable
private fun SelectContent(state: TaskUiState, now: Long, viewModel: TaskViewModel) {
    LinkCard(state, now)
    Text("Test edilecek görevi seçin. Sonuç zaman damgalı JSON olarak saklanır; video varsa aynı kayda eklenir.")
    TaskType.entries.forEach { task ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(task.title(), style = MaterialTheme.typography.titleMedium)
                Text(task.summary(), style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { viewModel.startTask(task) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Testi başlat")
                }
            }
        }
    }
    if (state.records.isNotEmpty()) {
        Text("Geçmiş kayıtlar", style = MaterialTheme.typography.titleMedium)
        state.records.forEach { saved ->
            RecordCard(saved)
        }
    }
}

@Composable
private fun RunningContent(state: TaskUiState, viewModel: TaskViewModel) {
    val task = state.task
    Text(
        text = task?.title() ?: "Görev",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val metrics = state.metrics
            MetricRow("Süre", formatDuration(metrics?.elapsedMillis ?: 0L))
            MetricRow("Mesafe", formatMeters(metrics?.distanceMeters ?: 0f))
            MetricRow("Eğim", formatTilt(metrics?.tiltDegrees ?: state.tiltDegrees))
            MetricRow("Hareket", (state.vision?.movement ?: metrics?.movement ?: Movement.UNMEASURED).label())
            MetricRow("Yön", (state.vision?.direction ?: metrics?.direction).label())
            MetricRow("Konum", formatPosition(metrics?.lastXMeters ?: state.vision?.lastXMeters, metrics?.lastYMeters ?: state.vision?.lastYMeters))
            MetricRow("Kutu", formatLoad(metrics?.loadSecure ?: state.vision?.loadSecure))
            MetricRow("İstasyon", formatDock(metrics?.dockedVisually ?: state.vision?.dockedVisually))
            MetricRow("Şarj", formatCharging(metrics?.charging ?: state.charging))
            MetricRow("Pil", formatBattery(metrics?.batteryPercent ?: state.batteryPercent))
            MetricRow("Kayıt", if (state.recording) "video kaydı açık" else "video kapalı")
            Text(metrics?.details ?: "Görev sürüyor")
        }
    }
    OutlinedButton(
        onClick = viewModel::markLoadDropped,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text("Kutu düştü")
    }
    Button(
        onClick = viewModel::endTask,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text("Testi bitir")
    }
}

@Composable
private fun ResultContent(state: TaskUiState, viewModel: TaskViewModel) {
    val result = state.result ?: return
    val passed = result.passed
    Text(
        text = if (passed) "Geçti" else "Kaldı",
        style = MaterialTheme.typography.displaySmall,
        color = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { heading() },
    )
    Text(result.taskType.title(), style = MaterialTheme.typography.titleMedium)
    Text(result.details)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricRow("Süre", formatDuration(result.durationMillis))
            MetricRow("Mesafe", formatMeters(result.distanceMeters))
            MetricRow("Eğim alt", formatTilt(result.tiltMinDegrees))
            MetricRow("Eğim üst", formatTilt(result.tiltMaxDegrees))
            MetricRow("Yön", result.direction.label())
            MetricRow("Son konum", formatPosition(result.lastXMeters, result.lastYMeters))
            MetricRow("Kutu", formatLoad(result.loadSecure))
            MetricRow("İstasyon", formatDock(result.dockedVisually))
            MetricRow("Pil", formatBattery(result.batteryEndPercent))
            MetricRow("Şarj görüldü", if (result.chargingSeen) "evet" else "hayır")
        }
    }
    state.videoNote?.let { note ->
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    state.savedPath?.let { path ->
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val context = LocalContext.current
        val video = state.videoPath?.let(::File)?.takeIf { it.exists() }
        OutlinedButton(
            onClick = { shareResult(context, File(path), video) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(if (video != null) "Kaydı ve videoyu paylaş" else "Kaydı paylaş")
        }
    }
    Button(
        onClick = viewModel::newTest,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text("Yeni test")
    }
}

@Composable
private fun LinkCard(state: TaskUiState, now: Long) {
    val age = if (state.statusAtMillis == 0L) null else now - state.statusAtMillis
    val stale = state.connected && (age == null || age > STALE_LINK_MS)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (state.connected) "Robota bağlı" else "Bağlantı yok",
                style = MaterialTheme.typography.titleMedium,
            )
            if (stale) {
                Text(
                    text = "Durum 2 saniyeden uzun süredir gelmiyor.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            MetricRow("Eğim", formatTilt(state.tiltDegrees))
            MetricRow("Pil", formatBattery(state.batteryPercent))
            MetricRow("Şarj", formatCharging(state.charging))
            MetricRow("Son örnek", formatAge(age, state.connected))
        }
    }
}

@Composable
private fun RecordCard(saved: SavedResult) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(saved.result.taskType.title(), style = MaterialTheme.typography.titleMedium)
            Text(if (saved.result.passed) "Geçti" else "Kaldı — ${saved.result.details}")
            Text(
                text = formatStamp(saved.result.endedAtMillis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { shareResult(context, saved.file, saved.video) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(if (saved.video != null) "Kaydı ve videoyu paylaş" else "Paylaş")
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun rememberNowMillis(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    return now
}

private fun TaskType.title(): String = when (this) {
    TaskType.STATIC_BALANCE -> "Statik denge"
    TaskType.NAVIGATION -> "Robot yönlendirmesi"
    TaskType.CHARGING -> "Şarj etme"
    TaskType.INTEGRATED -> "Bütünleşik görev"
}

private fun TaskType.summary(): String = when (this) {
    TaskType.STATIC_BALANCE -> "30 saniye boyunca dengede kalmak. Eğim ±10° içinde kalmalıdır."
    TaskType.NAVIGATION -> "Doğru yönde 0,8 m'yi aşan yol. Mesafe kamera ölçene kadar geçemez."
    TaskType.CHARGING -> "Şarjın başlangıçtan itibaren 5 saniye içinde görülmesi."
    TaskType.INTEGRATED -> "5 saniye denge, 0,8–1,2 m taşıma, ardından 5 saniye içinde şarj."
}

private fun Movement.label(): String = when (this) {
    Movement.UNMEASURED -> "ölçülmedi"
    Movement.STATIC -> "statik denge"
    Movement.MOVING_FORWARD -> "ileri gidiyor"
    Movement.MOVING_BACK -> "geri gidiyor"
    Movement.TURNING_LEFT -> "sola dönüyor"
    Movement.TURNING_RIGHT -> "sağa dönüyor"
    Movement.RECOVERING -> "toparlanıyor"
}

private fun TravelDirection?.label(): String = when (this) {
    TravelDirection.FORWARD -> "ileri"
    TravelDirection.BACK -> "geri"
    TravelDirection.LEFT -> "sol"
    TravelDirection.RIGHT -> "sağ"
    null -> "—"
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

private fun formatMeters(meters: Float): String = "${fmt(meters.toDouble(), 2)} m"

private fun formatTilt(degrees: Float?): String =
    degrees?.let { "${fmt(it.toDouble(), 1)}°" } ?: "—"

private fun formatBattery(percent: Int?): String = percent?.let { "%$it" } ?: "—"

private fun formatCharging(charging: Boolean?): String = when (charging) {
    true -> "şarj oluyor"
    false -> "şarj olmuyor"
    null -> "bilinmiyor"
}

private fun formatPosition(x: Float?, y: Float?): String =
    if (x == null || y == null) "—" else "${fmt(x.toDouble(), 2)}, ${fmt(y.toDouble(), 2)} m"

private fun formatLoad(secure: Boolean?): String = when (secure) {
    true -> "kutuda"
    false -> "düştü"
    null -> "görülmedi"
}

private fun formatDock(docked: Boolean?): String = when (docked) {
    true -> "istasyona yakın"
    false -> "istasyonda değil"
    null -> "görülmedi"
}

private fun formatAge(ageMillis: Long?, connected: Boolean): String = when {
    !connected -> "bağlantı yok"
    ageMillis == null -> "örnek yok"
    ageMillis < 1_000L -> "şimdi"
    else -> "${ageMillis / 1_000L} sn önce"
}

private fun formatStamp(millis: Long): String {
    val format = SimpleDateFormat("d MMM yyyy HH:mm", Locale.forLanguageTag("tr-TR"))
    return format.format(Date(millis))
}

private fun shareResult(context: Context, file: File, video: File?) {
    val jsonUri = FileProvider.getUriForFile(context, "${context.packageName}.results", file)
    val uris = ArrayList<Uri>()
    uris.add(jsonUri)
    if (video != null && video.exists()) {
        uris.add(FileProvider.getUriForFile(context, "${context.packageName}.results", video))
    }
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, jsonUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(send, "Görev kaydını paylaş"))
}

private const val STALE_LINK_MS = 2_000L
