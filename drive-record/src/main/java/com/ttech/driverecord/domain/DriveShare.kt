package com.ttech.driverecord.domain

import com.ttech.track.domain.Format
import com.ttech.track.domain.GeoMath
import com.ttech.track.domain.LatLon
import com.ttech.track.domain.TrackPoint

/**
 * 共有する内容の選択。SNS は誰でも見られるので、自宅などが分かる情報と最高速度は、選んだときだけ載せる。
 * @property hideEnds 出発地・到着地の付近のルート、地名、出発・到着の時刻を載せない
 */
data class ShareOptions(val hideEnds: Boolean = true, val showMaxSpeed: Boolean = false)

object DriveShare {
    const val HIDE_RADIUS_M = 500.0

    /**
     * 出発地・到着地から [radiusM] 以内の点を除く。
     * 途中で自宅の前を通り直すこともあるので、両端だけでなく全部の点を調べる。
     */
    fun hideEnds(points: List<TrackPoint>, radiusM: Double = HIDE_RADIUS_M): List<TrackPoint> {
        if (points.isEmpty()) return points
        val start = points.first().latLon
        val end = points.last().latLon
        fun near(p: LatLon) = GeoMath.distanceMeters(p, start) <= radiusM || GeoMath.distanceMeters(p, end) <= radiusM
        return points.filterNot { near(it.latLon) }
    }

    fun points(points: List<TrackPoint>, options: ShareOptions): List<TrackPoint> =
        if (options.hideEnds) hideEnds(points) else points

    /** 投稿文の初期値。画面で書き直せる */
    fun text(s: DriveSummary, options: ShareOptions): String = buildString {
        appendLine("ドライブしました🚗")
        appendLine("${Format.dateShort(s.startTimeMs)} ${Format.distance(s.distanceM)}・${Format.duration(s.durationMs)}")
        if (!options.hideEnds && s.startLabel != null && s.endLabel != null) appendLine("${s.startLabel} → ${s.endLabel}")
        append("平均 ${Format.speedKmh(s.avgMovingSpeedMps)}")
        if (options.showMaxSpeed) append("・最高 ${Format.speedKmh(s.maxSpeedMps)}")
        appendLine()
        append("#ドライブ #ドライブ記録")
    }
}
