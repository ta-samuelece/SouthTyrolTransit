package org.southtyrol.transit.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class PlatformNamesTest {
    private val t0 = Instant.parse("2026-12-22T18:30:00Z")

    private fun timetable(line: String, stopId: String, destination: String, mode: TransportMode = TransportMode.BUS, platform: String = "") =
        Departure("t$line", stopId, 1, "r", line, mode, destination, t0, platform = platform)

    private fun planner(line: String, platform: String, destination: String, ids: List<String> = emptyList(), mode: TransportMode = TransportMode.BUS, at: Instant = t0) =
        Departure("efa:$line", "it:1:100", 0, "", line, mode, destination, at, platform = platform, platformIds = ids, tripLinked = false)

    private fun fill(d: Departure, vararg live: Departure) = PlatformNames.fill(listOf(d), PlatformNames.of(live.toList()), live.toList()).single().platform

    @Test fun namesAPlatformByStopIdWhateverItsCase() {
        assertEquals("D", fill(timetable("8", "it:1:100:1:16", "Ospedale"), planner("120", "D", "Salorno", listOf("IT:1:100:1:16"), at = t0.plusSeconds(900))))
    }

    @Test fun keepsTheTimetablesOwnName() {
        assertEquals("1", fill(timetable("8", "it:1:100:1:1", "Ospedale", platform = "1"), planner("8", "C", "Ospedale", listOf("it:1:100:1:1"))))
    }

    @Test fun trainsTakeTheTrackOfTheSameRun() {
        val train = timetable("REG", "it:1:100:50:7", "Merano", TransportMode.TRAIN)
        assertEquals("3", fill(train, planner("R", "3", "Meran", mode = TransportMode.TRAIN), planner("R", "4", "Brennero", mode = TransportMode.TRAIN)))
    }

    @Test fun staysBlankWhenTheRunIsNotCertain() {
        val bus = timetable("8", "it:1:100:1:1", "Ospedale")
        // Another direction, another line, another time, or two equally good runs from different platforms.
        assertEquals("", fill(bus, planner("8", "C", "Stadio")))
        assertEquals("", fill(bus, planner("9", "C", "Ospedale")))
        assertEquals("", fill(bus, planner("8", "C", "Ospedale", at = t0.plusSeconds(120))))
        assertEquals("", fill(bus, planner("8", "C", "Ospedale"), planner("8", "D", "Ospedale")))
    }

    @Test fun fillsOnlyBlankStops() {
        val stops = listOf(Stop("it:1:100:1:1", "Station", Point(46.5, 11.3)), Stop("it:1:100:1:2", "Station", Point(46.5, 11.3), platform = "2"), Stop("it:1:100:1:3", "Station", Point(46.5, 11.3)))
        assertEquals(listOf("A", "2", ""), PlatformNames.fillStops(stops, mapOf("it:1:100:1:1" to "A", "it:1:100:1:2" to "B")).map { it.platform })
    }
}
