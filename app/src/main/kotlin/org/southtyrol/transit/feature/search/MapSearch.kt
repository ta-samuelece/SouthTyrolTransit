@file:OptIn(FlowPreview::class)

package org.southtyrol.transit.feature.search

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.southtyrol.transit.R
import org.southtyrol.transit.data.StopSearchRepository
import org.southtyrol.transit.data.LineRepository
import org.southtyrol.transit.data.SavedItem
import org.southtyrol.transit.data.SavedKind
import org.southtyrol.transit.data.SavedRepository
import org.southtyrol.transit.data.SearchHistoryItem
import org.southtyrol.transit.design.BannerKind
import org.southtyrol.transit.design.Format
import org.southtyrol.transit.design.LineBadge
import org.southtyrol.transit.design.MessageState
import org.southtyrol.transit.design.ModeGlyph
import org.southtyrol.transit.design.SectionHeader
import org.southtyrol.transit.design.StatusBanner
import org.southtyrol.transit.design.TransitLoading
import org.southtyrol.transit.di.NamesLanguageProvider
import org.southtyrol.transit.feature.common.SavedNamesFlow
import org.southtyrol.transit.feature.common.groupGap
import org.southtyrol.transit.feature.common.groupedItemColors
import org.southtyrol.transit.feature.common.rememberLocationPermission
import org.southtyrol.transit.feature.common.rememberQueryFieldState
import org.southtyrol.transit.feature.common.searchPending
import org.southtyrol.transit.location.LocationProvider
import org.southtyrol.transit.location.LocationResult
import org.southtyrol.transit.model.DataError
import org.southtyrol.transit.model.DataException
import org.southtyrol.transit.model.Line
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.Stop
import org.southtyrol.transit.model.TransitScheduleDataSource
import org.southtyrol.transit.model.TransportMode
import org.southtyrol.transit.ui.Navigator
import javax.inject.Inject

sealed class NearbyState {
    data object Idle : NearbyState()
    data object Locating : NearbyState()
    data class Found(val stops: List<Stop>, val outsideRegion: Boolean = false) : NearbyState()
    data object PermissionDenied : NearbyState()
    data object Unavailable : NearbyState()
    data class Error(val error: DataError) : NearbyState()
}

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val stops: List<Stop> = emptyList(),
    val lines: List<Line> = emptyList(),
    val error: DataError? = null,
)

/** The map's search: stops and lines by name, plus saved stops, recent searches and nearby stops while nothing is typed. */
@HiltViewModel
class MapSearchViewModel @Inject constructor(
    private val stopSearch: StopSearchRepository,
    private val lines: LineRepository,
    private val location: LocationProvider,
    private val language: NamesLanguageProvider,
    private val saved: SavedRepository,
    schedule: TransitScheduleDataSource,
    private val handle: SavedStateHandle,
) : ViewModel() {
    private val _search = MutableStateFlow(handle.get<String>("q").orEmpty().let { SearchState(it, loading = searchPending(false, "", it)) })
    val search: StateFlow<SearchState> = _search.asStateFlow()
    private val _nearby = MutableStateFlow<NearbyState>(NearbyState.Idle)
    val nearby: StateFlow<NearbyState> = _nearby.asStateFlow()
    private val _open = MutableStateFlow(handle.get<Boolean>("open") ?: false)
    val open: StateFlow<Boolean> = _open.asStateFlow()

    val savedStops: StateFlow<List<SavedItem>> = SavedNamesFlow(saved, schedule, language).map { list -> list.filter { it.kind == SavedKind.STOP } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Stops and lines opened from here before; a stop that is saved already shows under saved instead. */
    val history: StateFlow<List<SearchHistoryItem>> = combine(saved.searchHistory(), savedStops) { history, starred ->
        val ids = starred.mapTo(HashSet()) { it.id }
        history.filterNot { it is SearchHistoryItem.OfStop && it.stop.id in ids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            // Only a changed query starts a search: the search's own updates (loading, results) must not
            // re-trigger it, or the list keeps reloading in a loop.
            _search.map { it.query.trim() }.distinctUntilChanged().debounce(250).collectLatest { query ->
                if (query.length < 2) { _search.update { it.copy(stops = emptyList(), lines = emptyList(), loading = false, error = null) }; return@collectLatest }
                // Lines come only from the offline timetable; without it the section simply stays empty.
                val found = runCatching { lines.search(query) }.getOrDefault(emptyList())
                try {
                    // The same stops as the planner; a slow network shows the timetable's matches meanwhile.
                    stopSearch.search(query, language.currentAsync()).collect { stops ->
                        _search.update { if (it.query.trim() == query) it.copy(stops = stops, lines = found, loading = false, error = null) else it }
                    }
                } catch (e: DataException) {
                    _search.update { if (it.query.trim() == query) it.copy(stops = emptyList(), lines = found, loading = false, error = e.error) else it }
                }
            }
        }
        // Restored open (after the process was stopped): fill nearby stops again.
        if (_open.value && location.hasPermission()) locate()
    }

    fun query(value: String) { handle["q"] = value; _search.update { it.copy(query = value, loading = searchPending(it.loading, it.query, value)) } }

    private var focusPending = false

    /** Opening the search refreshes nearby stops when location is already allowed. */
    fun open() {
        setOpen(true)
        focusPending = true
        if (location.hasPermission() && _nearby.value !is NearbyState.Locating) locate()
    }

    /** Closing forgets the typed text, so the next search starts on saved and nearby stops. */
    fun close() { query(""); setOpen(false) }

    /** True once per opening: the field takes focus then, not when coming back from a stop board. */
    fun takeFocus(): Boolean = focusPending.also { focusPending = false }

    private fun setOpen(value: Boolean) { handle["open"] = value; _open.value = value }

    fun locate() {
        _nearby.value = NearbyState.Locating
        viewModelScope.launch {
            when (val result = location.current()) {
                is LocationResult.Found -> {
                    try {
                        val stops = stopSearch.nearby(result.point, language.currentAsync())
                        _nearby.value = NearbyState.Found(stops, result.point !in org.southtyrol.transit.model.Geo.SouthTyrol)
                    } catch (e: DataException) {
                        _nearby.value = NearbyState.Error(e.error)
                    }
                }
                LocationResult.PermissionDenied -> _nearby.value = NearbyState.PermissionDenied
                LocationResult.Unavailable -> _nearby.value = NearbyState.Unavailable
            }
        }
    }

    fun denied() { _nearby.value = NearbyState.PermissionDenied }

    fun opened(stop: Stop) { viewModelScope.launch { saved.addSearchedStop(stop) } }
    fun opened(line: Line) { viewModelScope.launch { saved.addSearchedLine(line) } }
    fun clearHistory() { viewModelScope.launch { saved.clearSearchHistory() } }
}

/**
 * The search bar floating over the map; tapping it opens [MapSearchView]. Its trailing app mark opens
 * the app menu - saved items, lines and settings - the one place Settings is reached from.
 */
@Composable
fun MapSearchBar(onOpen: () -> Unit, onMenu: (androidx.compose.ui.geometry.Rect) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // The one raised surface on the map: tone alone does not separate it from light map tiles.
        shadowElevation = 3.dp, modifier = modifier.fillMaxWidth().height(56.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.map_search_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            SearchBarMenuButton(onOpen = onMenu)
        }
    }
}

/**
 * The search covering the map: saved stops, recent searches and nearby stops while nothing is typed,
 * then matching stops and lines. A stop opens its departure board, a line its line view; going back
 * returns here. Every stop and line opened from here goes into the recent searches.
 */
@Composable
fun MapSearchView(viewModel: MapSearchViewModel, navigator: Navigator, modifier: Modifier = Modifier) {
    val search by viewModel.search.collectAsStateWithLifecycle()
    val nearby by viewModel.nearby.collectAsStateWithLifecycle()
    val saved by viewModel.savedStops.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val requestPermission = rememberLocationPermission { granted -> if (granted) viewModel.locate() else viewModel.denied() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (viewModel.takeFocus()) focus.requestFocus() }
    val onStop: (Stop) -> Unit = { viewModel.opened(it); navigator.stop(it.id, it.name) }
    val onLine: (Line) -> Unit = { viewModel.opened(it); navigator.line(it.key) }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding().imePadding()) {
            val field = rememberQueryFieldState(search.query, viewModel::query)
            TextField(
                state = field, lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(stringResource(R.string.map_search_hint)) },
                leadingIcon = { IconButton(onClick = viewModel::close) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back)) } },
                trailingIcon = { if (field.text.isNotEmpty()) IconButton(onClick = { field.clearText() }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear)) } },
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
            val bottomBarPadding = org.southtyrol.transit.ui.LocalBottomBarPadding.current
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + bottomBarPadding), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // All lines are in the menu behind the app mark in the search bar, not repeated here.
                if (search.query.isNotBlank()) results(search, onStop, onLine)
                else suggestions(saved, history, nearby, onStop, onLine, viewModel::clearHistory, requestPermission, viewModel::locate)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.results(search: SearchState, onStop: (Stop) -> Unit, onLine: (Line) -> Unit) {
    if (search.loading && search.stops.isEmpty() && search.lines.isEmpty()) item { TransitLoading() }
    search.error?.let { item { StatusBanner(Format.error(it), kind = BannerKind.ERROR) } }
    if (!search.loading && search.stops.isEmpty() && search.lines.isEmpty() && search.error == null && search.query.trim().length >= 2) item {
        Text(stringResource(R.string.search_no_results), Modifier.padding(16.dp))
    }
    if (search.stops.isNotEmpty()) {
        item(contentType = "header") { SectionHeader(stringResource(R.string.departures_results)) }
        itemsIndexed(search.stops, key = { _, s -> "r:" + s.id }, contentType = { _, _ -> "stop" }) { i, stop -> StopItem(stop, i, search.stops.size, onStop) }
    }
    if (search.lines.isNotEmpty()) {
        item(contentType = "header") { SectionHeader(stringResource(R.string.lines_title)) }
        itemsIndexed(search.lines, key = { _, l -> "l:" + l.key }, contentType = { _, _ -> "line" }) { i, line ->
            SegmentedListItem(
                onClick = { onLine(line) },
                shapes = ListItemDefaults.segmentedShapes(i, search.lines.size), colors = groupedItemColors(), modifier = Modifier.groupGap(i, search.lines.size),
                leadingContent = { LineBadge(line.name, line.mode, color = line.color, textColor = line.textColor) },
                supportingContent = { Text(Format.mode(line.mode)) },
            ) { Text(line.longName.ifBlank { line.name }, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.suggestions(
    saved: List<SavedItem>, history: List<SearchHistoryItem>, nearby: NearbyState, onStop: (Stop) -> Unit, onLine: (Line) -> Unit,
    clearHistory: () -> Unit, requestPermission: () -> Unit, retry: () -> Unit,
) {
    if (saved.isNotEmpty()) {
        item(contentType = "header") { SectionHeader(stringResource(R.string.departures_saved)) }
        itemsIndexed(saved, key = { _, s -> "s:" + s.id }, contentType = { _, _ -> "saved" }) { i, item ->
            SegmentedListItem(
                onClick = { onStop(Stop(item.id, item.label, item.place?.point ?: Point(0.0, 0.0), stationKey = item.id)) },
                shapes = ListItemDefaults.segmentedShapes(i, saved.size), colors = groupedItemColors(), modifier = Modifier.groupGap(i, saved.size),
                leadingContent = { Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            ) { Text(item.label) }
        }
    }
    if (history.isNotEmpty()) {
        item(contentType = "header") { SectionHeader(stringResource(R.string.map_search_recent)) { TextButton(onClick = clearHistory) { Text(stringResource(R.string.action_clear)) } } }
        itemsIndexed(history, key = { _, h -> "h:" + h.key }, contentType = { _, _ -> "history" }) { i, entry ->
            SegmentedListItem(
                onClick = { when (entry) { is SearchHistoryItem.OfStop -> onStop(entry.stop); is SearchHistoryItem.OfLine -> onLine(entry.line) } },
                shapes = ListItemDefaults.segmentedShapes(i, history.size), colors = groupedItemColors(), modifier = Modifier.groupGap(i, history.size),
                leadingContent = { Icon(Icons.Rounded.History, contentDescription = null) },
                trailingContent = (entry as? SearchHistoryItem.OfLine)?.line?.let { line -> { LineBadge(line.name, line.mode, color = line.color, textColor = line.textColor) } },
            ) {
                when (entry) {
                    is SearchHistoryItem.OfStop -> Text(entry.stop.name)
                    is SearchHistoryItem.OfLine -> Text(entry.line.longName.ifBlank { entry.line.name }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    item(contentType = "header") { SectionHeader(stringResource(R.string.departures_nearby)) }
    when (nearby) {
        NearbyState.Idle -> item {
            MessageState(stringResource(R.string.departures_nearby_prompt), stringResource(R.string.departures_nearby_privacy), icon = Icons.Rounded.NearMe, action = stringResource(R.string.departures_use_location), onAction = requestPermission)
        }
        NearbyState.Locating -> item { TransitLoading() }
        NearbyState.PermissionDenied -> item {
            val context = androidx.compose.ui.platform.LocalContext.current
            MessageState(
                stringResource(R.string.location_denied), stringResource(R.string.location_denied_hint), icon = Icons.Rounded.LocationOff,
                action = stringResource(R.string.location_open_settings), onAction = { org.southtyrol.transit.feature.common.openAppSettings(context) },
            )
        }
        NearbyState.Unavailable -> item { MessageState(stringResource(R.string.location_unavailable), icon = Icons.Rounded.LocationOff, action = stringResource(org.southtyrol.transit.design.R.string.ds_retry), onAction = retry) }
        is NearbyState.Error -> item { StatusBanner(Format.error(nearby.error), kind = BannerKind.ERROR) }
        is NearbyState.Found -> if (nearby.stops.isEmpty()) item {
            Text(stringResource(if (nearby.outsideRegion) R.string.departures_outside_region else R.string.departures_nearby_none), Modifier.padding(16.dp))
        } else {
            itemsIndexed(nearby.stops, key = { _, s -> "n:" + s.id }, contentType = { _, _ -> "stop" }) { i, stop -> StopItem(stop, i, nearby.stops.size, onStop) }
        }
    }
}

@Composable
private fun StopItem(stop: Stop, index: Int, count: Int, onStop: (Stop) -> Unit) {
    SegmentedListItem(
        onClick = { onStop(stop) },
        shapes = ListItemDefaults.segmentedShapes(index, count), colors = groupedItemColors(), modifier = Modifier.groupGap(index, count),
        leadingContent = { ModeGlyph(TransportMode.BUS) },
        supportingContent = stop.distanceMeters?.let { { Text(Format.distance(it)) } },
    ) { Text(stop.name) }
}
