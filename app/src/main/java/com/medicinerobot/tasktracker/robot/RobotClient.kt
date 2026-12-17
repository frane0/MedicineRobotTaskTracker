package com.medicinerobot.tasktracker.robot

import android.net.Network
import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** POST /api/settings sonucu. */
sealed interface SettingsPostResult {
    data object Accepted : SettingsPostResult
    data class Rejected(val message: String) : SettingsPostResult
}

/**
 * Tek OkHttp istemcisi üzerinde WebSocket ve /api/settings çağrıları.
 * network verilirse tüm soketler o ağa bağlanır (mobil veri açıkken bile robota gider).
 */
class RobotClient(network: Network? = null) {

    private val client: OkHttpClient = OkHttpClient.Builder().apply {
        if (network != null) socketFactory(network.socketFactory)
        connectTimeout(10, TimeUnit.SECONDS)
        readTimeout(15, TimeUnit.SECONDS)
        writeTimeout(10, TimeUnit.SECONDS)
        retryOnConnectionFailure(false)
    }.build()

    private var webSocket: WebSocket? = null

    fun connectWebSocket(
        onStatus: (String) -> Unit,
        onOpen: () -> Unit,
        onClosed: (reason: String) -> Unit,
    ) {
        webSocket?.cancel()
        val request = Request.Builder()
            .url(RobotProtocol.WS_URL)
            .header("Cache-Control", "no-store")
            .build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                onOpen()
            }

            override fun onMessage(ws: WebSocket, text: String) {
                onStatus(text)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                onClosed(reason)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                onClosed(t.message ?: "Bağlantı hatası")
            }
        })
    }

    /** Bağlıysa metin komutu gönderir; kuyruk doluysa false döner. */
    fun send(text: String): Boolean = webSocket?.send(text) ?: false

    fun closeWebSocket() {
        webSocket?.close(1000, "Uygulama kapatıyor")
        webSocket = null
    }

    fun shutdown() {
        closeWebSocket()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    fun fetchSettings(): Result<RobotSettings> = try {
        val request = Request.Builder()
            .url(RobotProtocol.SETTINGS_URL)
            .header("Cache-Control", "no-store")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                Result.failure(IOException("Ayarlar okunamadı (HTTP ${response.code})."))
            } else {
                RobotSettings.parse(body)
                    ?.let { Result.success(it) }
                    ?: Result.failure(IOException("Ayar yanıtı geçersiz."))
            }
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun postSettings(body: String): Result<SettingsPostResult> = try {
        Log.i(TAG, "POST /api/settings uzunluk=${body.length}")
        logLong("POST govde", body)
        val request = Request.Builder()
            .url(RobotProtocol.SETTINGS_URL)
            .post(body.toRequestBody("text/plain".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            Log.i(TAG, "POST cevap HTTP ${response.code} govde=$text")
            val error = runCatching { JSONObject(text).optString("error") }.getOrNull().orEmpty()
            when {
                response.isSuccessful && text.contains("\"ok\":true") -> Result.success(SettingsPostResult.Accepted)
                error.isNotEmpty() -> Result.failure(IOException(error))
                else -> Result.failure(IOException("Ayarlar kabul edilmedi (HTTP ${response.code})."))
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "POST /api/settings basarisiz", e)
        Result.failure(e)
    }

    private fun logLong(label: String, text: String) {
        val chunk = 900
        if (text.length <= chunk) {
            Log.i(TAG, "$label: $text")
            return
        }
        var start = 0
        var part = 0
        while (start < text.length) {
            val end = minOf(start + chunk, text.length)
            Log.i(TAG, "$label [$part]: ${text.substring(start, end)}")
            start = end
            part++
        }
    }

    private companion object {
        const val TAG = "RobotSettings"
    }
}
