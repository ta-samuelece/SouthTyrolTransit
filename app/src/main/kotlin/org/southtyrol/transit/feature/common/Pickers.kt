@file:OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)

package org.southtyrol.transit.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.southtyrol.transit.LocalDarkTheme
import org.southtyrol.transit.R
import org.southtyrol.transit.data.StopSearchRepository
import org.southtyrol.transit.data.LanguageProvider
import org.southtyrol.transit.data.MapRepository
import org.southtyrol.transit.data.NameLanguage
import org.southtyrol.transit.data.SavedItem
import org.southtyrol.transit.data.SavedKind
import org.southtyrol.transit.data.SavedRepository
import org.southtyrol.transit.data.stopName
import org.southtyrol.transit.design.BannerKind
import org.southtyrol.transit.design.Format
import org.southtyrol.transit.design.ModeGlyph
import org.southtyrol.transit.design.StatusBanner
import org.southtyrol.transit.design.TransitLoading
import org.southtyrol.transit.design.TransitModalBottomSheet
import org.southtyrol.transit.design.flyoutContainerColor
import org.southtyrol.transit.design.flyoutDialogProperties
import org.southtyrol.transit.di.NamesLanguage
import org.southtyrol.transit.di.NamesLanguageProvider
import org.southtyrol.transit.map.CameraRequest
import org.southtyrol.transit.map.MapContent
import org.southtyrol.transit.map.StopLabels
import org.southtyrol.transit.map.MapMarker
import org.southtyrol.transit.map.MarkerKind
import org.southtyrol.transit.map.MapViewport
import org.southtyrol.transit.map.TransitMap
import org.southtyrol.transit.model.DataError
import org.southtyrol.transit.model.DataException
import org.southtyrol.transit.model.Geo
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.Stop
import org.southtyrol.transit.model.TransitScheduleDataSource
import org.southtyrol.transit.model.TransportMode
import javax.inject.Inject

/**
 * Saved items as shown: with a chosen Stop names language, each stop's label is the timetable's name in it
 * ([stopName]). The stored labels never change; a change of the setting re-emits.
 */
fun SavedNamesFlow(repo: SavedRepository, schedule: TransitScheduleDataSource, names: NamesLanguageProvider): kotlinx.coroutines.flow.Flow<List<SavedItem>> =
    combine(repo.saved, names.changes) { items, choice ->
        if (choice == NameLanguage.APP) return@combine items
        val language = names.language(choice)
        items.map { item ->
            if (item.kind != SavedKind.STOP) item
            else item.copy(label = choice.stopName(item.label, runCatching { schedule.stop(item.id, language)?.name }.getOrNull()))
        }
    }

/** Saved stops highlighted on maps (station key → stop). */
/** Saved stops with coordinates; stops saved without a location are looked up in the timetable. */
fun SavedStopsFlow(repo: SavedRepository, schedule: TransitScheduleDataSource, names: NamesLanguageProvider): kotlinx.coroutines.flow.Flow<List<Stop>> =
    SavedNamesFlow(repo, schedule, names).map { items ->
        items.filter { it.kind == SavedKind.STOP }.mapNotNull { item ->
            val point = item.place?.point?.takeIf { it.isValid }
                ?: runCatching { schedule.stop(item.id, names.currentAsync())?.point }.getOrNull()?.takeIf { it.isValid }
            point?.let { Stop(item.id, item.label, it, stationKey = item.id) }
        }
    }

data class StopQueryState(val query: String = "", val loading: Boolean = false, val results: List<Stop> = emptyList(), val error: DataError? = null)

/** Stop search by name: the same stops as the planner, from the EFA stop finder and the offline timetable. */
@HiltViewModel
class StopSearchViewModel @Inject constructor(
    private val stops: StopSearchRepository,
    @NamesLanguage private val language: LanguageProvider,
) : ViewModel() {
    private val _state = MutableStateFlow(StopQueryState())
    val state: StateFlow<StopQueryState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Only a changed query starts a search: the search's own updates (loading, results) must not
            // re-trigger it, or the list keeps reloading in a loop.
            _state.map { it.query.trim() }.distinctUntilChanged().debounce(250).collectLatest { query ->
                if (query.length < 2) { _state.update { it.copy(results = emptyList(), loading = false, error = null) }; return@collectLatest }
                _state.update { it.copy(loading = true) }
                try {
                    stops.search(query, language.currentAsync()).collect { results ->
                        _state.update { it.copy(results = results, loading = false, error = null) }
                    }
                } catch (e: DataException) {
                    _state.update { it.copy(results = emptyList(), loading = false, error = e.error) }
                }
            }
        }
    }

    fun query(value: String) = _state.update { it.copy(query = value) }
}

/** Bottom sheet to find a stop by name or on the map. */
@Composable
fun StopSearchSheet(onPick: (Stop) -> Unit, onDismiss: () -> Unit, viewModel: StopSearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mapOpen by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TransitModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            val field = rememberQueryFieldState(state.query, viewModel::query)
            OutlinedTextField(
                state = field, lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(stringResource(R.string.departures_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = { if (field.text.isNotEmpty()) IconButton(onClick = { field.clearText() }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear)) } },
                shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        LazyColumn(Modifier.keepsSheetOpen().fillMaxHeight().imePadding(), contentPadding = PaddingValues(16.dp)) {
            item {
                SegmentedListItem(
                    onClick = { mapOpen = true }, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = groupedItemColors(), modifier = Modifier.groupGap(0, 1),
                    leadingContent = { Icon(Icons.Rounded.Map, contentDescription = null) },
                ) { Text(stringResource(R.string.pick_on_map)) }
            }
            if (state.loading) item { TransitLoading() }
            state.error?.let { item { StatusBanner(Format.error(it), kind = BannerKind.ERROR) } }
            itemsIndexed(state.results, key = { _, s -> s.id }, contentType = { _, _ -> "stop" }) { i, stop ->
                SegmentedListItem(
                    onClick = { onPick(stop) }, shapes = ListItemDefaults.segmentedShapes(i, state.results.size), colors = groupedItemColors(),
                    leadingContent = { ModeGlyph(TransportMode.BUS) },
                    modifier = Modifier.padding(top = if (i == 0) 12.dp else 0.dp).groupGap(i, state.results.size),
                ) { Text(stop.name) }
            }
        }
    }
    if (mapOpen) MapPickerDialog(allowPoint = false, onStop = { mapOpen = false; onPick(it) }, onPoint = {}, onDismiss = { mapOpen = false })
}

data class LineQueryState(val query: String = "", val loading: Boolean = true, val available: Boolean = true, val results: List<org.southtyrol.transit.model.Line> = emptyList())

/** Line search over the downloaded timetable (lines only exist there). */
@HiltViewModel
class LineSearchViewModel @Inject constructor(
    private val lines: org.southtyrol.transit.data.LineRepository,
    private val schedule: TransitScheduleDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(LineQueryState())
    val state: StateFlow<LineQueryState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Only a changed query starts a search: the search's own updates (loading, results) must not
            // re-trigger it, or the list keeps reloading in a loop.
            _state.map { it.query.trim() }.distinctUntilChanged().debounce(200).collectLatest { query ->
                val available = runCatching { schedule.isAvailable() }.getOrDefault(false)
                val results = if (available) runCatching { lines.search(query) }.getOrDefault(emptyList()) else emptyList()
                _state.update { if (it.query.trim() == query) it.copy(loading = false, available = available, results = results) else it }
            }
        }
    }

    fun query(value: String) { _state.update { it.copy(query = value, loading = it.loading || value.trim() != it.query.trim()) } }
}

@Composable
fun LineSearchSheet(onPick: (org.southtyrol.transit.model.Line) -> Unit, onDismiss: () -> Unit, viewModel: LineSearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TransitModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            val field = rememberQueryFieldState(state.query, viewModel::query)
            OutlinedTextField(
                state = field, lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(stringResource(R.string.lines_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = { if (field.text.isNotEmpty()) IconButton(onClick = { field.clearText() }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear)) } },
                shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        LazyColumn(Modifier.keepsSheetOpen().fillMaxHeight().imePadding(), contentPadding = PaddingValues(16.dp)) {
            when {
                state.loading && state.results.isEmpty() -> item { TransitLoading() }
                !state.available -> item { StatusBanner(stringResource(R.string.saved_lines_need_timetable), kind = BannerKind.INFO) }
            }
            itemsIndexed(state.results, key = { _, l -> l.key }, contentType = { _, _ -> "line" }) { i, line ->
                SegmentedListItem(
                    onClick = { onPick(line) }, shapes = ListItemDefaults.segmentedShapes(i, state.results.size), colors = groupedItemColors(), modifier = Modifier.groupGap(i, state.results.size),
                    leadingContent = { org.southtyrol.transit.design.LineBadge(line.name, line.mode, color = line.color, textColor = line.textColor) },
                ) { Text(line.longName.ifBlank { line.name }) }
            }
        }
    }
}

@HiltViewModel
class MapPickerViewModel @Inject constructor(
    private val map: MapRepository,
    saved: SavedRepository,
    private val language: NamesLanguageProvider,
    schedule: TransitScheduleDataSource,
    private val location: org.southtyrol.transit.location.LocationProvider,
) : ViewModel() {
    private val _user = MutableStateFlow<Point?>(null)
    val user: StateFlow<Point?> = _user.asStateFlow()
    private val _camera = MutableStateFlow<CameraRequest>(CameraRequest.Center(Geo.Bolzano, 13.8))
    val camera: StateFlow<CameraRequest> = _camera.asStateFlow()
    private val _locationProblem = MutableStateFlow<org.southtyrol.transit.location.LocationResult?>(null)
    val locationProblem: StateFlow<org.southtyrol.transit.location.LocationResult?> = _locationProblem.asStateFlow()

    fun hasLocationPermission() = location.hasPermission()

    /** Centres on the device position; [quiet] skips the error message (used when opening the picker). */
    fun locate(quiet: Boolean = false) = viewModelScope.launch {
        when (val r = location.current()) {
            is org.southtyrol.transit.location.LocationResult.Found -> {
                _user.value = r.point
                _camera.value = CameraRequest.Center(r.point, 15.5, key = _camera.value.key + 1)
            }
            else -> if (!quiet) _locationProblem.value = r
        }
    }

    fun locationDenied() { _locationProblem.value = org.southtyrol.transit.location.LocationResult.PermissionDenied }
    fun clearLocationProblem() { _locationProblem.value = null }

    /** Starts where the user is when location is already allowed, else at the first saved stop or Bolzano. */
    fun start(fallback: Point?) {
        if (fallback != null && _camera.value.key == 0) _camera.value = CameraRequest.Center(fallback, 13.8, key = 1)
        if (location.hasPermission()) locate(quiet = true)
    }

    private val _stops = MutableStateFlow<List<Stop>>(emptyList())
    val stops: StateFlow<List<Stop>> = _stops.asStateFlow()
    val savedStops: StateFlow<List<Stop>> = SavedStopsFlow(saved, schedule, language).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val viewport = MutableStateFlow<MapViewport?>(null)
    val center: StateFlow<MapViewport?> = viewport.asStateFlow()

    init {
        viewModelScope.launch {
            viewport.debounce(300).collectLatest { v ->
                _stops.value = if (v != null && v.zoom >= 13.5) runCatching { map.stops(v.box, language.currentAsync()) }.getOrDefault(emptyList()) else emptyList()
            }
        }
    }

    fun onViewport(v: MapViewport) { viewport.value = v }
}

/**
 * Full-screen map to pick a stop (tap a stop marker) or, when [allowPoint], any location under
 * the centre crosshair.
 */
@Composable
fun MapPickerDialog(
    allowPoint: Boolean,
    onStop: (Stop) -> Unit,
    onPoint: (Point) -> Unit,
    onDismiss: () -> Unit,
    viewModel: MapPickerViewModel = hiltViewModel(),
) {
    val stops by viewModel.stops.collectAsStateWithLifecycle()
    val saved by viewModel.savedStops.collectAsStateWithLifecycle()
    val viewport by viewModel.center.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val camera by viewModel.camera.collectAsStateWithLifecycle()
    val problem by viewModel.locationProblem.collectAsStateWithLifecycle()
    val dark = LocalDarkTheme.current
    val savedKeys = saved.map { it.id }.toSet()
    val content = remember(stops, saved, user) {
        val loaded = stops.map { MapMarker(it.id, it.point, MarkerKind.STOP, label = it.name, highlighted = it.id in savedKeys) }
        val extra = saved.filter { s -> stops.none { it.id == s.id } }.map { MapMarker(it.id, it.point, MarkerKind.STOP, label = it.name, highlighted = true) }
        MapContent(stops = loaded + extra, clusterStops = false, stopLabels = StopLabels.ZOOMED, pois = listOfNotNull(user?.let { MapMarker("me", it, MarkerKind.USER) }))
    }
    val byId = remember(stops, saved) { (stops + saved).associateBy { it.id } }
    androidx.compose.runtime.SideEffect(Unit) { viewModel.start(saved.firstOrNull()?.point) }
    val requestLocation = rememberLocationPermission { granted -> if (granted) viewModel.locate() else viewModel.locationDenied() }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val deniedText = stringResource(R.string.location_denied)
    val unavailableText = stringResource(R.string.location_unavailable)
    val settingsText = stringResource(R.string.location_open_settings)
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(problem) {
        val p = problem ?: return@LaunchedEffect
        if (p is org.southtyrol.transit.location.LocationResult.PermissionDenied) snackbar.showLocationDenied(deniedText, settingsText, context)
        else snackbar.showSnackbar(unavailableText)
        viewModel.clearLocationProblem()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            TransitMap(
                content, Modifier.fillMaxSize(), camera = camera, darkTheme = dark,
                onMarkerClick = { m -> byId[m.id]?.let(onStop) },
                onViewportChanged = viewModel::onViewport,
            )
            if (allowPoint) {
                Box(
                    Modifier.align(Alignment.Center).size(22.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) }
            }
            Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 4.dp,
            ) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (allowPoint) R.string.pick_hint_point else R.string.pick_hint_stop),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                    FilledTonalIconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel)) }
                }
            }
            androidx.compose.material3.FloatingActionButton(
                onClick = { if (viewModel.hasLocationPermission()) viewModel.locate() else requestLocation() },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = if (allowPoint) 96.dp else 24.dp),
            ) { Icon(Icons.Rounded.MyLocation, contentDescription = stringResource(R.string.map_center_me)) }
            androidx.compose.material3.SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
            if (allowPoint) {
                Button(
                    onClick = { viewport?.center?.let(onPoint) },
                    enabled = viewport != null,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(stringResource(R.string.pick_use_point), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/**
 * The app's date picker dialog. The library's own calendar/text-input switch (the pencil icon) animates
 * the content in and out while resizing the dialog window every frame, which drags and stutters on a
 * phone (#20) and cannot be turned off. So the picker hides that toggle and shows its own in the
 * headline, which swaps the mode instantly: the picker is recreated in the other mode, keeping the
 * selected date. [onConfirm] receives the selected day as UTC midnight milliseconds.
 */
@Composable
fun TransitDatePickerDialog(
    initialMillis: Long, confirmText: String, onConfirm: (Long) -> Unit, onDismiss: () -> Unit,
    neutral: (@Composable () -> Unit)? = null,
) {
    var typing by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Long?>(initialMillis) }
    val dialogColors = androidx.compose.material3.DatePickerDefaults.colors(
        containerColor = flyoutContainerColor(androidx.compose.material3.DatePickerDefaults.colors().containerColor),
    )
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onConfirm(selected ?: initialMillis) }) { Text(confirmText) } },
        dismissButton = {
            Row {
                neutral?.invoke()
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
        colors = dialogColors,
        properties = flyoutDialogProperties(windowShape = androidx.compose.material3.DatePickerDefaults.shape, usePlatformDefaultWidth = false),
    ) {
        androidx.compose.runtime.key(typing) {
            val state = androidx.compose.material3.rememberDatePickerState(
                initialSelectedDateMillis = selected,
                initialDisplayMode = if (typing) androidx.compose.material3.DisplayMode.Input else androidx.compose.material3.DisplayMode.Picker,
            )
            androidx.compose.runtime.LaunchedEffect(state) { androidx.compose.runtime.snapshotFlow { state.selectedDateMillis }.collect { selected = it } }
            val formatter = remember { androidx.compose.material3.DatePickerDefaults.dateFormatter() }
            androidx.compose.material3.DatePicker(
                state,
                dateFormatter = formatter,
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Color.Transparent),
                showModeToggle = false,
                headline = {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.DatePickerDefaults.DatePickerHeadline(
                            state.selectedDateMillis, state.displayMode, formatter,
                            Modifier.weight(1f).padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                        )
                        androidx.compose.material3.IconButton(onClick = { typing = !typing }, Modifier.padding(end = 12.dp, bottom = 12.dp)) {
                            Icon(
                                if (typing) Icons.Rounded.DateRange else Icons.Rounded.Edit,
                                contentDescription = stringResource(if (typing) R.string.date_picker_to_calendar else R.string.date_picker_to_input),
                            )
                        }
                    }
                },
            )
        }
    }
}

/**
 * The departure time control of Plan and the stop board. At now it is the clock icon alone, a tonal square of
 * [size]; once a time is chosen it widens to that time and turns primary, so a set time is never missed, and
 * a × at its end ([onClear], read as [clearDescription]) goes back to now. Today's time reads alone; another
 * day gets its short weekday, so the button stays narrow. A tap anywhere else calls [onPick].
 * [nowDescription] and [atDescription] (one argument, the full date and time) are what TalkBack reads.
 */
@Composable
fun TimeButton(
    time: java.time.ZonedDateTime?,
    onPick: () -> Unit,
    onClear: () -> Unit,
    @androidx.annotation.StringRes nowDescription: Int,
    @androidx.annotation.StringRes atDescription: Int,
    @androidx.annotation.StringRes clearDescription: Int,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(size * 0.375f)
    val large = size >= 56.dp
    if (time == null) {
        val description = stringResource(nowDescription)
        androidx.compose.material3.FilledTonalButton(
            onClick = onPick, shape = shape, contentPadding = PaddingValues(0.dp),
            modifier = modifier.size(size).semantics { contentDescription = description },
        ) { Icon(Icons.Rounded.Schedule, contentDescription = null) }
        return
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val instant = time.toInstant()
    val full = "${Format.weekdayDate(time.toLocalDate())}, ${Format.time(instant)}"
    val short = if (time.toLocalDate() == java.time.LocalDate.now(org.southtyrol.transit.model.TransitZone)) Format.time(instant)
        else "${time.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)} ${Format.time(instant)}"
    val description = stringResource(atDescription, full)
    Button(
        onClick = onPick, shape = shape, contentPadding = PaddingValues(start = if (large) 16.dp else 12.dp, end = 4.dp),
        modifier = modifier.heightIn(min = size).semantics { contentDescription = description },
    ) {
        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(if (large) 24.dp else 18.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        Text(short, style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, maxLines = 1)
        androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
        // A target of its own inside the button, larger than the icon, so going back to now is easy to hit.
        Box(
            Modifier.size(if (large) 40.dp else 32.dp).clip(CircleShape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClear),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, contentDescription = stringResource(clearDescription), modifier = Modifier.size(18.dp)) }
    }
}

/**
 * One choice among options whose labels run long (a stop's directions, the order of connections): a row
 * button with [icon], the chosen option's [label] and a chevron, opening a bottom sheet titled [title] that
 * lists every option in full as a grouped list, the chosen one in the emphasis colour with a check. A
 * segmented group would cut such labels down to the same first word. In the sheet an option reads as
 * [sheetLabel] (the button's label by default), with [supporting] under it where it gives content.
 */
@Composable
fun <T> ChoiceButton(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    sheetLabel: @Composable (T) -> String = label,
    supporting: (T) -> (@Composable () -> Unit)? = { null },
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val value = label(selected)
    val description = stringResource(R.string.choice_description, title, value)
    Surface(
        onClick = { open = true }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.heightIn(min = androidx.compose.material3.ButtonDefaults.MinHeight).semantics { contentDescription = description },
    ) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) ChoiceSheet(title, options, selected, onSelect = { onSelect(it); open = false }, onDismiss = { open = false }, label = sheetLabel, supporting = supporting)
}

/**
 * The bottom sheet behind a [ChoiceButton], also used on its own (the choices in Settings): [title] over
 * every option as a grouped list, the [selected] one in the emphasis colour with a check. A tap calls
 * [onSelect], which is expected to close the sheet; swiping it away, Back or a tap outside calls [onDismiss].
 */
@Composable
fun <T> ChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    label: @Composable (T) -> String,
    supporting: (T) -> (@Composable () -> Unit)? = { null },
) {
    TransitModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Text(
                title, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 4.dp, bottom = 16.dp).semantics { heading() },
            )
            options.forEachIndexed { index, option ->
                val chosen = option == selected
                SegmentedListItem(
                    onClick = { onSelect(option) },
                    shapes = ListItemDefaults.segmentedShapes(index, options.size),
                    colors = if (chosen) ListItemDefaults.segmentedColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) else groupedItemColors(),
                    modifier = Modifier.groupGap(index, options.size).semantics { this.selected = chosen },
                    leadingContent = { if (chosen) Icon(Icons.Rounded.Check, contentDescription = null) else androidx.compose.foundation.layout.Spacer(Modifier.size(24.dp)) },
                    supportingContent = supporting(option),
                ) { Text(label(option)) }
            }
        }
    }
}

/** Date then time picker (in South Tyrol time); [onPicked] receives the chosen moment. */
@Composable
fun DateTimePickerDialogs(initial: java.time.Instant?, onPicked: (java.time.Instant) -> Unit, onDismiss: () -> Unit) {
    val start = (initial ?: java.time.Instant.now()).atZone(org.southtyrol.transit.model.TransitZone)
    var date by rememberSaveable { mutableStateOf<Long?>(null) }
    if (date == null) {
        val initialMillis = start.toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        TransitDatePickerDialog(initialMillis, stringResource(R.string.action_next), onConfirm = { date = it }, onDismiss = onDismiss)
    } else {
        val timeState = androidx.compose.material3.rememberTimePickerState(start.hour, start.minute)
        androidx.compose.material3.TimePickerDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.planner_pick_time)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val day = java.time.Instant.ofEpochMilli(date!!).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    onPicked(day.atTime(timeState.hour, timeState.minute).atZone(org.southtyrol.transit.model.TransitZone).toInstant())
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
            properties = flyoutDialogProperties(windowShape = androidx.compose.material3.TimePickerDialogDefaults.shape, usePlatformDefaultWidth = false),
            containerColor = flyoutContainerColor(androidx.compose.material3.TimePickerDialogDefaults.containerColor),
        ) { org.southtyrol.transit.design.FlyoutSurfaces { androidx.compose.material3.TimePicker(timeState) } }
    }
}
