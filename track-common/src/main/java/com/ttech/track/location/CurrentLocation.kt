package com.ttech.track.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.ttech.track.domain.LatLon
import com.ttech.track.domain.TrackPoint
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** ルートの出発地にする、いまの場所を調べる */
object CurrentLocation {
    private const val FRESH_MS = 30_000L

    @SuppressLint("MissingPermission")
    fun lastKnown(context: Context): LatLon? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        return last?.let { LatLon(it.latitude, it.longitude) }
    }

    @SuppressLint("MissingPermission")
    suspend fun get(context: Context, timeoutMs: Long = 15_000L): LatLon? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last: Location? = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return LatLon(last.latitude, last.longitude)

        val tracker = GpsTracker(context, intervalMs = 1000L)
        val fix = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<TrackPoint?> { cont ->
                val started = tracker.start(object : GpsTracker.Listener {
                    override fun onPoint(point: TrackPoint) {
                        if (cont.isActive) cont.resume(point)
                    }

                    override fun onStatus(status: GpsStatus) {}
                })
                if (!started && cont.isActive) cont.resume(null)
                cont.invokeOnCancellation { tracker.stop() }
            }
        }
        tracker.stop()
        return fix?.let { LatLon(it.lat, it.lon) } ?: last?.let { LatLon(it.latitude, it.longitude) }
    }
}
