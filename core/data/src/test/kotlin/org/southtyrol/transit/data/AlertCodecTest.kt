package org.southtyrol.transit.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.southtyrol.transit.model.AlertSource
import org.southtyrol.transit.model.ServiceAlert
import java.time.Instant

class AlertCodecTest {
    private val now = Instant.ofEpochSecond(1_760_000_000)

    @Test fun singleAlertRoundTripsAllFieldsIncludingAliases() {
        val alert = ServiceAlert(
            id = "gtfs:1",
            headers = mapOf("en" to "Detour", "de" to "Umleitung"),
            descriptions = mapOf("en" to "Via Gries", "de" to "Über Gries"),
            routes = setOf("r201"),
            stops = setOf("it:22021:468"),
            trips = setOf("t1"),
            lineNames = setOf("201"),
            periods = listOf(now.minusSeconds(600) to now.plusSeconds(3600), now.plusSeconds(7200) to null),
            observedAt = now,
            effect = "DETOUR",
            cause = "CONSTRUCTION",
            severity = "WARNING",
            urls = mapOf("en" to "https://example.org/alert"),
            source = AlertSource.GTFS_RT,
            aliases = setOf("efa:42", "efa:43"),
        )
        val decoded = Codec.alert(Codec.alert(alert))
        assertNotNull(decoded)
        assertEquals(alert, decoded)
    }

    @Test fun singleAlertReturnsNullForMalformedJson() {
        assertNull(Codec.alert("{not json"))
        assertNull(Codec.alert("[]"))
    }

    @Test fun alertListStillParsesCacheWithoutAliases() {
        val legacy = """[{"id":"efa:1","source":"EFA","effect":"DETOUR","cause":"","severity":"","observedAt":1760000000,"headers":{"de":"Test"},"descriptions":{"de":"Body"},"urls":{},"routes":[],"stops":[],"trips":[],"lines":["201"],"periods":[[1760000000,null]]}]"""
        val parsed = Codec.alerts(legacy)
        assertEquals(1, parsed.size)
        assertEquals("efa:1", parsed.single().id)
        assertTrue(parsed.single().aliases.isEmpty())
    }
}
