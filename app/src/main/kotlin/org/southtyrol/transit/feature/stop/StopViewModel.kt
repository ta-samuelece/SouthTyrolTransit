package org.southtyrol.transit.feature.stop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.southtyrol.transit.data.AlertMatcher
import org.southtyrol.transit.data.AlertRepository
import org.southtyrol.transit.data.Board
import org.southtyrol.transit.data.BoardSource
import org.southtyrol.transit.data.DepartureRepository
import org.southtyrol.transit.data.LineRepository
import org.southtyrol.transit.data.NameLanguage
import org.southtyrol.transit.data.RealtimeRepository
import org.southtyrol.transit.data.SavedKind
import org.southtyrol.transit.data.SavedRepository
import org.southtyrol.transit.data.stopName
import org.southtyrol.transit.di.NamesLanguageProvider
import org.southtyrol.transit.model.DataError
import org.southtyrol.transit.model.DataException
import org.southtyrol.transit.model.Departure
import org.southtyrol.transit.model.Line
import org.southtyrol.transit.model.PlatformNames
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.ServiceAlert
import org.southtyrol.transit.model.Stop
import org.southtyrol.transit.model.TransitScheduleDataSource
import java.time.Duration
import java.time.Instant

data class StopState(
    val stop: Stop? = null,
    val name: String = "",
    val platforms: List<Stop> = emptyList(),
    val lines: List<Line> = emptyList(),
    val arrivals: Boolean = false,
    val loading: Boolean = true,
    val scheduled: List<Departure> = emptyList(),
    val source: BoardSource = BoardSource.SCHEDULE,
    val loadedAt: Instant? = null,
    val error: DataError? = null,
    /** Start of the shown window; null = live ("now", moving with time). */
    val start: Instant? = null,
    /** End of the shown window; null = [DEFAULT_WINDOW] after the start. */
    val end: Instant? = null,
    /** Extending the window while the current board stays visible. */
    val loadingMore: Boolean = false,
    /** Live times from the departure monitor, overlaid where GTFS-RT has none. */
    val liveTimes: org.southtyrol.transit.data.LiveTimes? = null,
    /** False when arrivals would equal departures, so the toggle is hidden. */
    val showArrivalsToggle: Boolean = false,
    /** Directions to choose from (two-way stops); empty when there is no choice. */
    val directions: List<org.southtyrol.transit.model.StopDirection> = emptyList(),
    /** Selected direction, or null for all. */
    val direction: org.southtyrol.transit.model.StopDirection? = null,
    /** Keys of the lines the board is narrowed to; empty for all. */
    val lineFilter: Set<String> = emptySet(),
) {
    val live: Boolean get() = start == null && end == null
}

/**
 * The board keeps the name it was opened with, so it reads like the result that was tapped: search names
 * follow the app's language where the timetable may only have the Italian one. The timetable's name is for
 * boards opened without a name, such as from a journey's stops, and wins when the user chose a names
 * language ([stopName]), so a board opened from a saved stop or the widget follows the setting.
 */
internal fun boardTitle(opened: String, timetable: String?, names: NameLanguage): String =
    names.stopName(opened, timetable).ifBlank { timetable.orEmpty() }

private val DEFAULT_WINDOW: Duration = Duration.ofHours(4)
private val STEP: Duration = Duration.ofHours(1)

@HiltViewModel(assistedFactory = StopViewModel.Factory::class)
class StopViewModel @AssistedInject constructor(
    @Assisted("key") val stationKey: String,
    @Assisted("name") private val initialName: String,
    private val schedule: TransitScheduleDataSource,
    private val departures: DepartureRepository,
    private val realtime: RealtimeRepository,
    private val lines: LineRepository,
    private val saved: SavedRepository,
    alerts: AlertRepository,
    private val language: NamesLanguageProvider,
) : ViewModel() {
    @AssistedFactory
    interface Factory { fun create(@Assisted("key") stationKey: String, @Assisted("name") name: String): StopViewModel }

    private val _state = MutableStateFlow(StopState(name = initialName))
    val state: StateFlow<StopState> = _state.asStateFlow()

    val isSaved = saved.isSaved(SavedKind.STOP, stationKey).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** The lines for the filter: the user's saved lines first, each group in the usual line order. */
    val filterLines: StateFlow<List<Line>> = combine(_state, saved.saved) { s, items ->
        val keys = items.filter { it.kind == SavedKind.LINE }.map { it.id }.toSet()
        s.lines.sortedBy { it.key !in keys }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val alertState = alerts.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), org.southtyrol.transit.data.AlertsState())

    /** Alerts for this stop or the lines serving it. */
    val stopAlerts: StateFlow<List<ServiceAlert>> = combine(alertState, _state) { a, s ->
        val now = Instant.now()
        a.alerts.filter { alert -> alert.active(now) && (AlertMatcher.affectsStop(alert, stationKey) || s.lines.any { AlertMatcher.affectsLine(alert, it) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Scheduled board merged with the latest realtime snapshot (recomputed on every RT refresh). */
    val board: StateFlow<Board?> = combine(_state, realtime.snapshot, alertState) { s, snapshot, a ->
        if (s.loadedAt == null) null else departures.merge(s.scheduled, s.source, snapshot, a.alerts, s.arrivals, keepFrom = s.start, live = s.liveTimes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** The stop's platforms, named by the departure monitor where the timetable leaves the name out. */
    val platforms: StateFlow<List<Stop>> = combine(_state, departures.platformNames) { s, names -> PlatformNames.fillStops(s.platforms, names) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Loads the stop in the names language, and again (with the board) when the Stop names setting changes.
        viewModelScope.launch {
            var first = true
            language.changes.collectLatest { choice ->
                val lang = language.language(choice)
                val stop = runCatching { schedule.stop(stationKey, lang) }.getOrNull()
                val platforms = runCatching { schedule.stationStops(stationKey, lang) }.getOrDefault(emptyList())
                val served = runCatching { lines.atStop(stationKey) }.getOrDefault(emptyList())
                val toggle = departures.arrivalsDiffer(stationKey)
                val directions = departures.directions(stationKey, lang)
                _state.update {
                    it.copy(
                        stop = stop, name = boardTitle(initialName, stop?.name, choice), platforms = platforms, lines = served, showArrivalsToggle = toggle,
                        directions = directions, direction = it.direction?.let { d -> directions.firstOrNull { o -> o.platformIds == d.platformIds } },
                    )
                }
                if (!first) refresh(force = true)
                first = false
            }
        }
    }

    /** Reloads the scheduled board when it is older than a minute (or on demand). */
    suspend fun refresh(force: Boolean = false) {
        val s = _state.value
        val now = Instant.now()
        if (force || s.loadedAt == null || Duration.between(s.loadedAt, now) > Duration.ofMinutes(1)) {
            val from = s.start ?: now
            val until = s.end ?: from.plus(DEFAULT_WINDOW)
            // Loads can overlap (quick taps on "later", a periodic refresh): one finishing after the
            // window changed must not overwrite the newer window's board.
            fun sameWindow(n: StopState) = n.start == s.start && n.end == s.end && n.arrivals == s.arrivals
            try {
                val (list, source) = departures.load(stationKey, s.arrivals, from, language.currentAsync(), Duration.between(from, until).coerceAtLeast(STEP))
                _state.update { if (sameWindow(it)) it.copy(scheduled = list, source = source, loadedAt = now, loading = false, loadingMore = false, error = null) else it }
            } catch (e: DataException) {
                _state.update { if (sameWindow(it)) it.copy(loading = false, loadingMore = false, error = e.error) else it }
            }
        }
        val current = _state.value
        if (current.source == BoardSource.SCHEDULE) {
            departures.pollRealtime()
            // Live times only exist around now; skip the overlay for boards far in the past or future.
            val from = current.start ?: now
            if (Duration.between(now, from).abs() < Duration.ofHours(3)) {
                val live = departures.liveOverlay(stationKey, from.coerceAtLeast(now.minus(Duration.ofMinutes(30))), current.arrivals, language.currentAsync())
                _state.update { if (it.arrivals == current.arrivals) it.copy(liveTimes = live) else it }
            }
        }
    }

    /** The board narrowed to the chosen lines and direction (directions only apply to timetable boards). */
    val visible: StateFlow<List<Departure>> = combine(board, _state) { b, s ->
        val departures = b?.departures.orEmpty()
        val lines = s.lines.filter { it.key in s.lineFilter }
        org.southtyrol.transit.model.BoardFilter.apply(departures, lines, s.direction.takeIf { b?.source == BoardSource.SCHEDULE })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleLine(key: String) = _state.update { it.copy(lineFilter = if (key in it.lineFilter) it.lineFilter - key else it.lineFilter + key) }
    fun setDirection(direction: org.southtyrol.transit.model.StopDirection?) = _state.update { it.copy(direction = direction) }
    fun clearFilters() = _state.update { it.copy(lineFilter = emptySet(), direction = null) }

    fun setArrivals(value: Boolean) {
        if (value == _state.value.arrivals) return
        _state.update { it.copy(arrivals = value, loading = true, loadedAt = null, scheduled = emptyList(), liveTimes = null) }
        viewModelScope.launch { refresh(force = true) }
    }

    /** Shows departures from an hour before the current window start. */
    fun earlier() = reload { s ->
        val from = s.start ?: Instant.now()
        s.copy(start = from.minus(STEP), end = s.end ?: from.plus(DEFAULT_WINDOW))
    }

    /** Extends the window by an hour (keeps what is shown). */
    fun later() = reload { s ->
        // A live board stays live (keeps moving with time); only its end moves out.
        s.copy(end = (s.end ?: (s.start ?: Instant.now()).plus(DEFAULT_WINDOW)).plus(STEP))
    }

    /** Starts the board at a chosen date and time. */
    fun setTime(time: Instant) = reload(clear = true) { it.copy(start = time, end = null) }

    /** Back to the live board. */
    fun now() = reload(clear = true) { it.copy(start = null, end = null) }

    private fun reload(clear: Boolean = false, change: (StopState) -> StopState) {
        _state.update { change(it).let { n -> if (clear) n.copy(loading = true, loadedAt = null, scheduled = emptyList()) else n.copy(loadingMore = true) } }
        viewModelScope.launch { refresh(force = true) }
    }

    fun toggleSaved() = viewModelScope.launch {
        val s = _state.value
        val stop = s.stop?.copy(name = s.name) ?: Stop(stationKey, s.name, s.platforms.firstOrNull()?.point ?: Point(0.0, 0.0), stationKey = stationKey)
        if (isSaved.value) saved.remove(SavedKind.STOP, stationKey) else saved.saveStop(stop)
    }

}
