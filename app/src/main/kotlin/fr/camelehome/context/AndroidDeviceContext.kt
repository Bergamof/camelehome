package fr.camelehome.context

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.CancellationSignal
import android.os.Process
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class AndroidDeviceContext(private val context: Context) : DeviceContext {
    override fun headset(): Boolean = context.getSystemService(AudioManager::class.java)
        .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .any { it.type in HEADSETS }

    override fun charging(): Boolean = context.getSystemService(BatteryManager::class.java).isCharging

    private val locations get() = context.getSystemService(LocationManager::class.java)

    private fun provider() = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { locations.allProviders.contains(it) && locations.isProviderEnabled(it) }
        ?.takeIf { hasLocationPermission(context) }

    override fun canLocate(): Boolean = provider() != null

    override suspend fun position(): Position? = provider()?.let { current(locations, it) }

    @SuppressLint("MissingPermission")
    private suspend fun current(manager: LocationManager, provider: String): Position? =
        withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val cancel = CancellationSignal()
                continuation.invokeOnCancellation { cancel.cancel() }
                manager.getCurrentLocation(provider, cancel, context.mainExecutor) { location ->
                    continuation.resume(location?.let { Position(it.latitude, it.longitude) })
                }
            }
        }

    override fun usageSince(since: Long): List<UsageEvent>? = context
        .takeIf(::hasUsageAccess)
        ?.getSystemService(UsageStatsManager::class.java)
        ?.queryEvents(since, System.currentTimeMillis())
        ?.let(::resumed)

    private fun resumed(events: UsageEvents): List<UsageEvent> = buildList {
        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                add(UsageEvent(event.packageName, event.timeStamp))
            }
        }
    }

    companion object {
        private const val LOCATION_TIMEOUT_MS = 10_000L
        private val HEADSETS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
        )

        fun hasLocationPermission(context: Context) =
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        fun hasUsageAccess(context: Context) = context.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }
}
