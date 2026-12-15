package com.ttech.bikenavi.data

import android.content.Context
import com.ttech.track.domain.LatLon
import com.ttech.track.location.CurrentLocation as SharedCurrentLocation

/** ルートの出発地にする、いまの場所を調べる(案内を始める前だけ使う) */
object CurrentLocation {
    fun lastKnown(context: Context): LatLon? = SharedCurrentLocation.lastKnown(context)

    suspend fun get(context: Context, timeoutMs: Long = 15_000L): LatLon? =
        SharedCurrentLocation.get(context, timeoutMs)
}
