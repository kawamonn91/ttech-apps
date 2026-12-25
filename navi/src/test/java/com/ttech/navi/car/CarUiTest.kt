package com.ttech.navi.car

import androidx.car.app.model.Distance
import androidx.car.app.model.ItemList
import androidx.car.app.navigation.model.Maneuver as CarManeuver
import com.ttech.navi.domain.Maneuver
import com.ttech.navi.domain.ManeuverKind
import com.ttech.navi.domain.Place
import com.ttech.track.domain.LatLon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarUiTest {
    @Test
    fun buildCarManeuver_handlesNullAndAllKindsIncludingRoundabout() {
        assertEquals(CarManeuver.TYPE_STRAIGHT, buildCarManeuver(null).type)
        val loc = LatLon(35.0, 139.0)
        val cases = listOf(
            Maneuver(ManeuverKind.Turn, "left", 0.0, "", loc) to CarManeuver.TYPE_TURN_NORMAL_LEFT,
            Maneuver(ManeuverKind.Fork, "right", 0.0, "", loc) to CarManeuver.TYPE_FORK_RIGHT,
            Maneuver(ManeuverKind.OnRamp, "slight left", 0.0, "", loc) to CarManeuver.TYPE_ON_RAMP_SLIGHT_LEFT,
            Maneuver(ManeuverKind.OffRamp, "right", 0.0, "", loc) to CarManeuver.TYPE_OFF_RAMP_NORMAL_RIGHT,
            Maneuver(ManeuverKind.Roundabout, null, 0.0, "", loc) to CarManeuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW,
            Maneuver(ManeuverKind.Arrive, null, 0.0, "", loc) to CarManeuver.TYPE_DESTINATION,
        )
        for ((maneuver, expectedType) in cases) {
            val built = buildCarManeuver(maneuver)
            assertEquals(expectedType, built.type)
        }
        val roundabout = buildCarManeuver(Maneuver(ManeuverKind.Roundabout, null, 0.0, "", loc))
        assertEquals(1, roundabout.roundaboutExitNumber)
    }

    @Test
    fun buildCarHomeTemplate_loadingOmitsSingleList() {
        val places = listOf(Place("駅", "東京都", 35.68, 139.76))
        val template = buildCarHomeTemplate(places, starting = true, maxItems = 6) {}
        assertTrue(template.isLoading)
        assertNull(template.singleList)
    }

    @Test
    fun buildCarHomeTemplate_truncatesRecentsToMaxItems() {
        val places = (1..10).map { Place("場所$it", "詳細$it", 35.0 + it * 0.01, 139.0) }
        val template = buildCarHomeTemplate(places, starting = false, maxItems = 6) {}
        val list: ItemList? = template.singleList
        assertEquals(6, list?.items?.size)
    }

    @Test
    fun carDistance_formatsMetersAndKilometers() {
        assertEquals(Distance.UNIT_METERS, carDistance(0.0).displayUnit)
        assertEquals(0.0, carDistance(-10.0).displayDistance, 0.001)
        assertEquals(Distance.UNIT_METERS, carDistance(500.0).displayUnit)
        assertEquals(500.0, carDistance(500.0).displayDistance, 0.001)
        assertEquals(Distance.UNIT_KILOMETERS_P1, carDistance(1500.0).displayUnit)
        assertEquals(1.5, carDistance(1500.0).displayDistance, 0.001)
    }
}
