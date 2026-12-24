package org.southtyrol.transit.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Stop names and headsigns as in STA's timetable of 2026-12-16. */
class DestinationsTest {
    @Test fun aPlaceOnTheWayIsPassedAtItsLastCall() {
        // The 04:26 from Laives, Posta: to Bolzano, but called "Bronzolo".
        val stops = listOf("Laives, Bivio Zona Industriale", "Bronzolo, Paese", "Bronzolo, Raif", "Laives, Caserma", "Laives, Posta", "Bolzano, Stazione di Bolzano")
        assertEquals(2, Destinations.passedFrom("Bronzolo", stops))
    }

    @Test fun theLastStopIsNeverPassed() {
        assertNull(Destinations.passedFrom("Bronzolo Raif", listOf("Laives, Posta", "Bronzolo, Paese", "Bronzolo, Raif")))
        assertNull(Destinations.passedFrom("Bolzano per Viale Druso", listOf("Bolzano, Viale Druso", "Terlano", "Bolzano, Stazione di Bolzano")))
    }

    @Test fun everyPlaceNamedMustBePassed() {
        val stops = listOf("Brunico, Stazione", "Falzes, Municipio", "Terento, Paese", "Vandoies, Stazione di Vandoies")
        assertEquals(2, Destinations.passedFrom("Falzes - Terento", stops))
        // "Corces" is spelled "Corzes" at its stop, so whether it is still ahead is unknown.
        assertNull(Destinations.passedFrom("Stazione - Corces", listOf("Silandro, Stazione di Silandro", "Corzes, Piazza Chiesa", "Vezzano, Piazza Paese")))
    }

    @Test fun aNameThatIsNoStopIsKept() {
        assertNull(Destinations.passedFrom("Skibus A", listOf("S. Vigilio, Miara", "Valciapa")))
        assertNull(Destinations.passedFrom("Ala", listOf("Bolzano", "Trento", "Rovereto")))
        assertNull(Destinations.passedFrom("", listOf("Bolzano", "Trento")))
        assertNull(Destinations.passedFrom("Bolzano", emptyList()))
    }
}
