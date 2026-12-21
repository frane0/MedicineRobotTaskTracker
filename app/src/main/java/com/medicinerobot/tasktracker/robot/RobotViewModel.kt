package com.medicinerobot.tasktracker.robot

import android.app.Application
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

/** Yön pedi ve klavye için basılı yönler. */
enum class RobotDirection { UP, DOWN, LEFT, RIGHT }

sealed interface RobotConnection {
    data object Disconnected : RobotConnection
    data object Requesting : RobotConnection
    data object Connecting : RobotConnection
    data class Connected(val boundToRobotNetwork: Boolean) : RobotConnection
    data class Failed(val message: String) : RobotConnection
}

/** Gelişmiş ayarlar sekmesinin durumu; taslak metin olarak tutulur. */
data class SettingsDraftUi(
    val settings: RobotSettings? = null,
    val draft: Map<String, String> = emptyMap(),
    val saving: Boolean = false,
    val message: String = "",
    val messageIsError: Boolean = false,
)

data class RobotUiState(
    val connection: RobotConnection = RobotConnection.Disconnected,
    val status: RobotStatus? = null,
    val drivePercent: Int = 60,
    val turnPercent: Int = 60,
    val heldDirections: Set<RobotDirection> = emptySet(),
    val settings: SettingsDraftUi = SettingsDraftUi(),
    /** Her çözümlenen durum mesajının geliş anı. Görev sekmesi kopmayı buradan ölçer. */
    val statusAtMillis: Long = 0L,
)

class RobotViewModel(application: Application) : AndroidViewModel(application) {

    private val network = RobotNetwork(application)
    private val _uiState = MutableStateFlow(RobotUiState())
    val uiState: StateFlow<RobotUiState> = _uiState.asStateFlow()

    private var client: RobotClient? = null
    private var boundNetwork: Network? = null
    private var heartbeatJob: Job? = null
    private var watchdogJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var userDisconnected = false
    private var hostResumed = false

    private val held = MutableStateFlow(emptySet<RobotDirection>())

    // ------------------------------------------------------------------ bağlantı

    /** Sistem Wi-Fi penceresi gösterilir; izinler önceden verilmiş olmalı. */
    fun connect() {
        val current = _uiState.value.connection
        if (current is RobotConnection.Connected ||
            current == RobotConnection.Requesting ||
            current == RobotConnection.Connecting
        ) {
            return
        }
        userDisconnected = false
        reconnectAttempt = 0
        _uiState.update {
            it.copy(connection = RobotConnection.Requesting, status = null, statusAtMillis = 0L)
        }

        watchdogJob?.cancel()
        watchdogJob = viewModelScope.launch {
            delay(NETWORK_REQUEST_TIMEOUT_MS)
            if (_uiState.value.connection == RobotConnection.Requesting) {
                network.release()
                _uiState.update {
                    it.copy(
                        connection = RobotConnection.Failed(
                            "Robot ağına katılma zaman aşımına uğradı. Tekrar deneyin."
                        )
                    )
                }
            }
        }

        network.request { requested ->
            viewModelScope.launch {
                watchdogJob?.cancel()
                if (userDisconnected) return@launch
                if (requested == null) {
                    _uiState.update {
                        it.copy(
                            connection = RobotConnection.Failed(
                                "Robot ağına katılınmadı. Ayarlar'dan DengeRobot ağına katılın veya tekrar deneyin."
                            )
                        )
                    }
                    return@launch
                }
                boundNetwork = requested
                _uiState.update { it.copy(connection = RobotConnection.Connecting) }
                openSocket(requested)
            }
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        if (granted) {
            connect()
        } else {
            _uiState.update {
                it.copy(
                    connection = RobotConnection.Failed(
                        "Wi-Fi izinleri verilmedi. Robotun ağına bağlanmak için izin gerekli."
                    )
                )
            }
        }
    }

    fun disconnect() {
        userDisconnected = true
        stopHeartbeat()
        reconnectJob?.cancel()
        watchdogJob?.cancel()
        held.value = emptySet()
        _uiState.update { it.copy(heldDirections = emptySet()) }
        client?.shutdown()
        client = null
        boundNetwork = null
        network.release()
        _uiState.update {
            it.copy(connection = RobotConnection.Disconnected, status = null, statusAtMillis = 0L)
        }
    }

    private fun openSocket(requested: Network) {
        val old = client
        client = null
        old?.shutdown()
        val newClient = RobotClient(requested)
        client = newClient
        newClient.connectWebSocket(
            onStatus = { text ->
                RobotStatus.parse(text)?.let { status ->
                    _uiState.update {
                        it.copy(status = status, statusAtMillis = System.currentTimeMillis())
                    }
                }
            },
            onOpen = {
                reconnectAttempt = 0
                newClient.send(RobotProtocol.CMD_STATUS_SNAPSHOT)
                _uiState.update {
                    it.copy(connection = RobotConnection.Connected(boundToRobotNetwork = true))
                }
                if (hostResumed) startHeartbeat()
            },
            onClosed = { handleSocketClosed() },
        )
    }

    private fun handleSocketClosed() {
        if (userDisconnected) return
        stopHeartbeat()
        held.value = emptySet()
        _uiState.update { it.copy(heldDirections = emptySet()) }
        val wasConnected = _uiState.value.connection is RobotConnection.Connected
        if (wasConnected && reconnectAttempt < 1) {
            // Web arayüzü gibi kısa arayla bir kez yeniden dene.
            reconnectAttempt++
            _uiState.update { it.copy(connection = RobotConnection.Connecting) }
            reconnectJob?.cancel()
            val requested = boundNetwork
            reconnectJob = viewModelScope.launch {
                delay(RECONNECT_DELAY_MS)
                if (!userDisconnected && requested != null && client != null) {
                    openSocket(requested)
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    connection = RobotConnection.Failed(
                        "Bağlantı yok — yeniden denenemedi. Robota tekrar bağlanın."
                    )
                )
            }
            client?.shutdown()
            client = null
        }
    }

    /** Etkinlik görünümden çekilince sürüş isteğini bırak ve kalp atışını durdur. */
    fun onHostStopped() {
        hostResumed = false
        stopHeartbeat()
        val wasDriving = held.value.isNotEmpty()
        held.value = emptySet()
        _uiState.update { it.copy(heldDirections = emptySet()) }
        // Yalnız telefon sürüyorsa durdur; eldivenin sürüşünü kesme.
        if (wasDriving) client?.send(RobotProtocol.drive(0, 0))
    }

    fun onHostResumed() {
        hostResumed = true
        if (_uiState.value.connection is RobotConnection.Connected) startHeartbeat()
    }

    override fun onCleared() {
        userDisconnected = true
        stopHeartbeat()
        watchdogJob?.cancel()
        reconnectJob?.cancel()
        client?.shutdown()
        network.release()
        super.onCleared()
    }

    // ------------------------------------------------------------------ sürüş

    fun driveCommand(): Pair<Int, Int> {
        val state = _uiState.value
        if (state.status?.isActive != true) return 0 to 0
        val heldSet = held.value
        var drive = (if (RobotDirection.UP in heldSet) 1 else 0) -
            (if (RobotDirection.DOWN in heldSet) 1 else 0)
        var turn = (if (RobotDirection.RIGHT in heldSet) 1 else 0) -
            (if (RobotDirection.LEFT in heldSet) 1 else 0)
        drive = drive.coerceIn(-1, 1)
        turn = turn.coerceIn(-1, 1)
        return (drive * state.drivePercent) to (turn * state.turnPercent)
    }

    fun pressDirection(direction: RobotDirection) {
        held.update { it + direction }
        _uiState.update { it.copy(heldDirections = held.value) }
        sendDriveNow()
    }

    fun releaseDirection(direction: RobotDirection) {
        held.update { it - direction }
        _uiState.update { it.copy(heldDirections = held.value) }
        sendDriveNow()
    }

    /** Sürüş isteğini bırakır; denge devam eder. */
    fun releaseDrive() {
        held.value = emptySet()
        _uiState.update { it.copy(heldDirections = emptySet()) }
        client?.send(RobotProtocol.drive(0, 0))
    }

    private fun sendDriveNow() {
        val (drive, turn) = driveCommand()
        client?.send(RobotProtocol.drive(drive, turn))
    }

    fun setDrivePercent(value: Int) {
        _uiState.update { it.copy(drivePercent = value.coerceIn(10, 100)) }
    }

    fun setTurnPercent(value: Int) {
        _uiState.update { it.copy(turnPercent = value.coerceIn(10, 100)) }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                val (drive, turn) = driveCommand()
                client?.send(RobotProtocol.heartbeat(drive, turn, directionHeld = held.value.isNotEmpty()))
                val telemetry = _uiState.value.status?.telemetryMs?.takeIf { it > 0 } ?: 100
                delay(minOf(100, telemetry).toLong())
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    // ------------------------------------------------------------------ komutlar

    fun startBalance() {
        releaseDrive()
        send(RobotProtocol.CMD_START)
    }

    fun stopMotors() {
        releaseDrive()
        send(RobotProtocol.CMD_STOP)
    }

    fun calibrate() {
        releaseDrive()
        send(RobotProtocol.CMD_CALIBRATE)
    }

    fun saveCalibration() = send(RobotProtocol.CMD_SAVE_CALIBRATION)

    fun loadCalibration() = send(RobotProtocol.CMD_LOAD_CALIBRATION)

    fun calibrateGyro() = send(RobotProtocol.CMD_CALIBRATE_GYRO)

    fun motorTest(side: Int) {
        releaseDrive()
        send(RobotProtocol.motorTest(side))
    }

    private fun send(command: String) {
        client?.send(command)
    }

    // ------------------------------------------------------------------ ayarlar

    fun loadSettings() {
        val current = client ?: run {
            setSettingsMessage("Ayarları yüklemek için robota bağlı olun.", isError = true)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val fetched = runCatching { current.fetchSettings() }.getOrElse {
                Result.failure(IOException(it.message ?: "Ayarlar alınamadı."))
            }
            fetched.onSuccess { settings ->
                updateSettings {
                    it.copy(
                        settings = settings,
                        draft = defaultDraft(settings),
                        message = "Robottaki ayarlar yüklendi. Değişiklikler Kaydet ve uygula ile gönderilir.",
                        messageIsError = false,
                    )
                }
            }.onFailure { error ->
                updateSettings {
                    it.copy(message = error.message ?: "Ayarlar alınamadı.", messageIsError = true)
                }
            }
        }
    }

    fun updateDraft(key: String, raw: String) {
        updateSettings { it.copy(draft = it.draft + (key to raw)) }
    }

    fun resetParam(key: String) {
        val original = _uiState.value.settings.settings?.param(key)?.original ?: return
        setDraftValue(key, original)
    }

    fun restoreAll() {
        val settings = _uiState.value.settings.settings ?: return
        updateSettings {
            it.copy(
                draft = defaultDraft(settings) + settings.params.associate { p -> p.key to RobotProtocol.formatValue(p.original) },
                message = "Tüm taslak orijinal değerlere getirildi. Motor yönleri de orijinale döner. Henüz robota gönderilmedi.",
                messageIsError = false,
            )
        }
    }

    fun saveSettings() {
        val draftUi = _uiState.value.settings
        val settings = draftUi.settings ?: return
        if (draftUi.saving) return
        val error = RobotProtocol.validate(settings, draftUi.draft)
        if (error != null) {
            setSettingsMessage(error, isError = true)
            return
        }
        if (_uiState.value.status?.busy == true) {
            setSettingsMessage("Kalibrasyon veya ayar uygulama sürüyor.", isError = true)
            return
        }
        val oldRevision = settings.revision
        val body = RobotProtocol.settingsBody(settings, draftUi.draft)
        val current = client ?: return

        viewModelScope.launch {
            updateSettings {
                it.copy(
                    saving = true,
                    message = "Gönderiliyor; motorlar durdurulup ayarlar kaydedilecek…",
                    messageIsError = false,
                )
            }
            val post = withContext(Dispatchers.IO) {
                runCatching { current.postSettings(body) }.getOrElse {
                    Result.failure<SettingsPostResult>(IOException(it.message ?: "İstek başarısız."))
                }
            }
            val accepted = post.getOrNull()
            if (accepted != SettingsPostResult.Accepted) {
                updateSettings {
                    it.copy(
                        saving = false,
                        message = post.exceptionOrNull()?.message ?: "Ayarlar kabul edilmedi.",
                        messageIsError = true,
                    )
                }
                return@launch
            }
            updateSettings {
                it.copy(message = "Kontrol ayarları kaydediliyor; mevcut denge referansı korunuyor.")
            }

            val deadline = System.currentTimeMillis() + SETTINGS_SAVE_TIMEOUT_MS
            while (System.currentTimeMillis() < deadline && isActive) {
                delay(500)
                val fetched = withContext(Dispatchers.IO) {
                    runCatching { current.fetchSettings() }.getOrNull()?.getOrNull()
                }
                if (fetched == null || fetched.busy) continue
                if (fetched.revision == oldRevision) {
                    updateSettings {
                        it.copy(
                            saving = false,
                            message = "Kalıcı kayıt tamamlanamadı. Eski ayarlar korunuyor; durum mesajını kontrol edin.",
                            messageIsError = true,
                        )
                    }
                    return@launch
                }
                updateSettings {
                    it.copy(
                        settings = fetched,
                        draft = defaultDraft(fetched),
                        saving = false,
                        message = "Kontrol ayarları kaydedildi. Denge referansı korundu; dengeyi ayrıca başlatın.",
                        messageIsError = false,
                    )
                }
                return@launch
            }
            updateSettings {
                it.copy(
                    saving = false,
                    message = "İşlemin sonucu henüz doğrulanamadı. Yeniden göndermeden önce robottakileri yükleyin.",
                    messageIsError = true,
                )
            }
        }
    }

    // ------------------------------------------------------------------ yedek

    /** Web arayüzündeki dışa aktarım JSON'uyla aynı biçim. */
    fun backupJson(): String? {
        val settings = _uiState.value.settings.settings ?: return null
        val status = _uiState.value.status ?: return null
        val calibration = JSONObject()
            .put("reference", status.reference)
            .put("gx", status.gyroXOffset)
            .put("gy", status.gyroYOffset)
            .put("gz", status.gyroZOffset)
            .put("trim", status.trim)
            .put("saved", status.savedCalibration)
            .put("matchesSaved", status.calibrationMatchesSaved)
        return JSONObject()
            .put("firmware", "kalibrasyon-v2")
            .put("settings", JSONObject(settings.rawJson))
            .put("calibration", calibration)
            .toString(2)
    }

    // ------------------------------------------------------------------ yardımcı

    private fun defaultDraft(settings: RobotSettings): Map<String, String> =
        settings.params.associate { it.key to RobotProtocol.formatValue(it.value) }

    private fun setDraftValue(key: String, value: Double) {
        updateSettings { it.copy(draft = it.draft + (key to RobotProtocol.formatValue(value))) }
    }

    private fun setSettingsMessage(message: String, isError: Boolean) {
        updateSettings { it.copy(message = message, messageIsError = isError) }
    }

    private fun updateSettings(transform: (SettingsDraftUi) -> SettingsDraftUi) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
    }

    companion object {
        private const val NETWORK_REQUEST_TIMEOUT_MS = 90_000L
        private const val RECONNECT_DELAY_MS = 1_000L
        private const val SETTINGS_SAVE_TIMEOUT_MS = 120_000L
    }
}
