package org.southtyrol.transit.model

import java.time.Duration

/**
 * Platform names from the online departure monitor, for timetable stops without one: STA's GTFS feed leaves
 * `platform_code` empty at stations whose signs, and the journey planner, do name the platforms.
 */
object PlatformNames {
    private const val TOLERANCE_SECONDS = 60L

    /** Ids are spelled `it:...` in one source and sometimes `IT:...` in the other. */
    private fun key(stopId: String) = stopId.lowercase()

    /** The name of each platform the [live] departures leave from, by platform-level stop id. */
    fun of(live: List<Departure>): Map<String, String> =
        live.filter { it.platform.isNotBlank() }
            .flatMap { d -> d.platformIds.map { key(it) to d.platform } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, names) -> names.groupingBy { it }.eachCount().maxBy { it.value }.key }

    fun fillStops(stops: List<Stop>, names: Map<String, String>): List<Stop> =
        stops.map { s -> if (s.platform.isNotBlank()) s else names[key(s.id)]?.let { s.copy(platform = it) } ?: s }

    /**
     * Fills blank platforms by stop id, else from the same run in [live]. The planner gives railway tracks no
     * stop id, so trains rely on the second. A wrong platform is worse than none: the run must go to a similar
     * destination, and runs that match equally well must agree on the platform.
     */
    fun fill(list: List<Departure>, names: Map<String, String>, live: List<Departure>): List<Departure> {
        val named = live.filter { it.platform.isNotBlank() }
        if (names.isEmpty() && named.isEmpty()) return list
        return list.map { d ->
            if (d.platform.isNotBlank()) return@map d
            val platform = names[key(d.stopId)] ?: run {
                val sameRun = named.filter {
                    Duration.between(it.scheduled, d.scheduled).abs().seconds <= TOLERANCE_SECONDS && LiveOverlay.similar(it.destination, d.destination)
                }
                // Trains are named differently in the two sources (see LiveOverlay); every other line must match.
                sameRun.filter { LiveOverlay.lineKey(it.line) == LiveOverlay.lineKey(d.line) }
                    .ifEmpty { if (d.mode == TransportMode.TRAIN) sameRun.filter { it.mode == TransportMode.TRAIN } else emptyList() }
                    .map { it.platform }.distinct().singleOrNull()
            }
            if (platform == null) d else d.copy(platform = platform)
        }
    }
}
