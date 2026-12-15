package com.example.browser

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NetworkKind {
    WIFI,
    CELLULAR,
    OTHER,
    OFFLINE
}

data class SystemStatusSnapshot(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val networkKind: NetworkKind = NetworkKind.WIFI,
    val networkLabel: String = "Wi-Fi",
    val clockTime: String = "00:00",
    val dateLabel: String = ""
)

/**
 * Reads authentic Android battery, connectivity, and clock status for ChromeOS Shelf & Quick Settings.
 */
object SystemStatusHelper {

    fun capture(context: Context): SystemStatusSnapshot {
        val (batteryPct, isCharging) = readBattery(context)
        val (netKind, netLabel) = readNetwork(context)
        val now = Date()
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val date = SimpleDateFormat("EEE, dd/MM", Locale.forLanguageTag("vi-VN")).format(now)
        return SystemStatusSnapshot(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            networkKind = netKind,
            networkLabel = netLabel,
            clockTime = clock,
            dateLabel = date
        )
    }

    private fun readBattery(context: Context): Pair<Int, Boolean> {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1

        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val pct = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (cap in 0..100) cap else 100
        }
        return pct to isCharging
    }

    private fun readNetwork(context: Context): Pair<NetworkKind, String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkKind.OFFLINE to "Ngoại tuyến"

        val activeNetwork = cm.activeNetwork ?: return NetworkKind.OFFLINE to "Ngoại tuyến"
        val caps = cm.getNetworkCapabilities(activeNetwork)
            ?: return NetworkKind.OFFLINE to "Ngoại tuyến"

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return NetworkKind.OFFLINE to "Không có mạng"

        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI to "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR to "Di động"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.OTHER to "Ethernet"
            else -> NetworkKind.OTHER to "Đã kết nối"
        }
    }
}
