package com.ttech.driverecord.domain

import com.ttech.track.domain.GeoMath
import com.ttech.track.domain.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveShareTest {
    private fun north(meters: List<Double>) =
        meters.mapIndexed { i, m -> TrackPoint(timeMs = i * 1000L, lat = 35.0 + m / 111_195.08, lon = 139.0) }

    private val drive = DriveSummary(
        id = "0", startTimeMs = 0, distanceM = 12_340.0, durationMs = 1_800_000,
        avgMovingSpeedMps = 10.0, maxSpeedMps = 25.0, startLabel = "会津若松市", endLabel = "郡山市",
    )

    @Test
    fun `出発地と到着地から500m以内の点を除く`() {
        val points = north((0..3000 step 100).map { it.toDouble() })
        val shown = DriveShare.points(points, ShareOptions())
        assertTrue(shown.isNotEmpty())
        assertTrue(shown.all { p -> listOf(points.first(), points.last()).all { GeoMath.distanceMeters(it.latLon, p.latLon) > 500 } })
        assertEquals(points, DriveShare.points(points, ShareOptions(hideEnds = false)))
    }

    @Test
    fun `途中で出発地の近くを通り直した点も除く`() {
        val shown = DriveShare.hideEnds(north(listOf(0.0, 1000.0, 100.0, 1000.0, 3000.0)))
        assertEquals(listOf(1000L, 3000L), shown.map { it.timeMs })
    }

    @Test
    fun `短いドライブや空の記録では点が残らない`() {
        assertTrue(DriveShare.hideEnds(north(listOf(0.0, 300.0, 600.0))).isEmpty())
        assertTrue(DriveShare.hideEnds(emptyList()).isEmpty())
    }

    @Test
    fun `地名と最高速度は選んだときだけ投稿文に入る`() {
        val safe = DriveShare.text(drive, ShareOptions())
        assertTrue(safe.contains("12.34 km"))
        assertFalse(safe.contains("会津若松市"))
        assertFalse(safe.contains("最高"))
        val full = DriveShare.text(drive, ShareOptions(hideEnds = false, showMaxSpeed = true))
        assertTrue(full.contains("会津若松市 → 郡山市"))
        assertTrue(full.contains("最高 90 km/h"))
    }
}
