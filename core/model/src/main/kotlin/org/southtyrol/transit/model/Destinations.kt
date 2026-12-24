package org.southtyrol.transit.model

/**
 * Destinations a run has already passed. STA gives some runs the name of a place they only call at on the
 * way: the morning 110 from Laives to Bolzano goes through Bronzolo first and is called "Bronzolo" all the
 * way, so after Bronzolo a board would send people in the wrong direction. From there on the run is named
 * after its last stop instead.
 *
 * Names are compared by their longer words. A destination that cannot be found among the stops ("Skibus A",
 * or a place the stops spell differently) is always kept.
 */
object Destinations {
    private const val MIN_WORD = 4
    private val partSeparator = Regex("\\s+-\\s*|\\s*-\\s+")

    private fun words(text: String): Set<String> = TextNormalizer.key(text).split(' ').filterTo(HashSet()) { it.length >= MIN_WORD }

    /** Whether [stop] is a place [headsign] names. */
    fun names(headsign: String, stop: String): Boolean = words(stop).let { s -> words(headsign).any { it in s } }

    /**
     * The index in [stops] (a run's calls in order, in the headsign's language) from which [headsign] lies
     * behind the vehicle: its last call there. Null when it names the last stop, or when any place it names
     * ("Falzes - Terento") is not among the stops.
     */
    fun passedFrom(headsign: String, stops: List<String>): Int? {
        val parts = headsign.split(partSeparator).map(::words).filter { it.isNotEmpty() }
        if (parts.isEmpty() || stops.isEmpty()) return null
        val stopWords = stops.map(::words)
        val last = parts.maxOf { part ->
            stopWords.indexOfLast { stop -> part.any { it in stop } }.also { if (it < 0) return null }
        }
        return last.takeIf { it < stops.lastIndex }
    }
}
