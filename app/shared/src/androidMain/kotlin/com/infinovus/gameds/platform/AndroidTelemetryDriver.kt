package com.infinovus.gameds.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.infinovus.gameds.data.repository.DeviceTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Calendar
import java.util.Locale

class AndroidTelemetryDriver(
    private val context: Context,
) : PlatformTelemetryDriver {

    override val telemetry: Flow<DeviceTelemetry> = flow {
        while (currentCoroutineContext().isActive) {
            emit(
                DeviceTelemetry(
                    formattedTime24h = readCurrentTime24h(),
                    batteryPercent = readBatteryPercent(),
                    localIpAddress = discoverLocalIpv4Candidates(context).firstOrNull().orEmpty(),
                )
            )
            delay(2_000L)
        }
    }.flowOn(Dispatchers.IO)

    override fun triggerHapticTap() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            }
        }
    }

    private fun readCurrentTime24h(): String {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    private fun readBatteryPercent(): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val propLevel = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (propLevel in 0..100) return propLevel

        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            100
        }
    }

    companion object {
        @SuppressLint("MissingPermission")
        internal fun discoverLocalIpv4Candidates(context: Context? = null): List<String> {
            val prioritized = mutableListOf<Pair<Int, String>>()

            // 1. Inspect OS NetworkInterfaces (SoftAP / Wi-Fi Direct / WLAN prioritized)
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                if (interfaces != null) {
                    for (nif in interfaces) {
                        if (!nif.isUp || nif.isLoopback) continue
                        val name = nif.name.lowercase(Locale.US)
                        val priority = classifyInterfacePriority(name)
                        if (priority >= 9) continue
                        for (addr in nif.inetAddresses) {
                            if (addr is Inet4Address &&
                                !addr.isLoopbackAddress &&
                                !addr.isAnyLocalAddress &&
                                !addr.isLinkLocalAddress
                            ) {
                                val ip = addr.hostAddress.orEmpty()
                                if (ip.isNotBlank()) {
                                    prioritized.add(priority to ip)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Also query ConnectivityManager LinkProperties for active non-cellular networks
            if (context != null) {
                runCatching {
                    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    @Suppress("DEPRECATION")
                    val networks = cm?.allNetworks.orEmpty()
                    for (network in networks) {
                        val linkProps = cm?.getLinkProperties(network) ?: continue
                        val ifaceName = linkProps.interfaceName.orEmpty().lowercase(Locale.US)
                        val priority = classifyInterfacePriority(ifaceName)
                        if (priority >= 9) continue
                        for (linkAddress in linkProps.linkAddresses) {
                            val addr = linkAddress.address
                            if (addr is Inet4Address &&
                                !addr.isLoopbackAddress &&
                                !addr.isAnyLocalAddress &&
                                !addr.isLinkLocalAddress
                            ) {
                                val ip = addr.hostAddress.orEmpty()
                                if (ip.isNotBlank()) {
                                    prioritized.add(priority to ip)
                                }
                            }
                        }
                    }
                }
            }

            return prioritized
                .sortedBy { it.first }
                .map { it.second }
                .distinct()
        }

        private fun classifyInterfacePriority(name: String): Int = when {
            name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 0
            name.startsWith("wlan1") || name.startsWith("wlan2") -> 1
            name.startsWith("p2p") -> 2
            name.startsWith("wlan") -> 3
            name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("clat") -> 9
            else -> 5
        }
    }
}
