package com.medicinerobot.tasktracker.robot

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build

/**
 * ESP32'nin açtığı DengeRobot ağını ister ve dönen Network'ü soketlere bağlar.
 *
 * API 29+ : WifiNetworkSpecifier ile sistem penceresinden ağ istenir; dönen Network
 *           soket fabrikasına verilir, böylece mobil veri açıkken trafik robota gider.
 * API 24-28: specifier yoktur; kullanıcı ağa elle katıldıysa mevcut Wi-Fi kullanılır.
 */
class RobotNetwork(context: Context) {

    private val appContext = context.applicationContext
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var resultSink: ((Network?) -> Unit)? = null
    private var delivered = false

    fun request(onResult: (Network?) -> Unit) {
        release()
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        if (cm == null) {
            onResult(null)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            onResult(existingWifiNetwork(cm))
            return
        }

        resultSink = onResult
        delivered = false

        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(RobotProtocol.SSID)
            .setWpa2Passphrase(RobotProtocol.PASSWORD)
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier)
            .build()

        val newCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                deliver(network)
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                deliver(network)
            }

            override fun onUnavailable() {
                // Kullanıcı pencereyi kapattı veya ağ bulunamadı.
                deliver(null)
            }

            override fun onLost(network: Network) {
                // Bağlantı kopmasını soket hatası üzerinden raporluyoruz.
            }
        }
        callback = newCallback
        // requestNetwork, CHANGE_NETWORK_STATE izni beyan edilmemisse SecurityException atar.
        try {
            cm.requestNetwork(request, newCallback)
        } catch (_: SecurityException) {
            release()
            deliver(null)
        }
    }

    /** Kullanıcı sistemin penceresini kapattıysa beklemeyi sonlandırmak için. */
    fun giveUp() {
        release()
    }

    fun release() {
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        callback?.let { cb -> runCatching { cm?.unregisterNetworkCallback(cb) } }
        callback = null
        resultSink = null
    }

    private fun deliver(network: Network?) {
        if (!delivered) {
            delivered = true
            resultSink?.invoke(network)
        }
    }

    @Suppress("DEPRECATION")
    private fun existingWifiNetwork(cm: ConnectivityManager): Network? =
        runCatching {
            cm.allNetworks.firstOrNull { network ->
                cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrNull()
}
