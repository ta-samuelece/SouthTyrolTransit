package org.southtyrol.transit.map

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.gestures.RotateGestureDetector
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.ImageContent
import org.maplibre.android.maps.ImageStretches
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.not
import org.maplibre.android.style.expressions.Expression.toNumber
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.southtyrol.transit.model.BoundingBox
import org.southtyrol.transit.model.Geo
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.TransportMode
import org.southtyrol.transit.design.ModeColors
import org.maplibre.geojson.Point as GeoPoint

private const val SRC_LINES = "st-lines"
private const val SRC_STOPS = "st-stops"
private const val SRC_STOPS_PLAIN = "st-stops-plain"
private const val L_STOPS_PLAIN = "st-stops-plain-layer"
private const val SRC_VEHICLES = "st-vehicles"
private const val SRC_POIS = "st-pois"
private const val L_LINES = "st-lines-layer"
private const val L_LINES_DASHED = "st-lines-dashed-layer"
private const val L_STOP_CLUSTER = "st-stop-cluster"
private const val L_STOP_CLUSTER_COUNT = "st-stop-cluster-count"
private const val L_STOPS = "st-stops-layer"
private const val L_STOP_DISC = "st-stops-disc"
private const val L_STOP_DISC_PLAIN = "st-stops-plain-disc"
private const val L_STOP_LABELS = "st-stops-label"
private const val L_STOP_LABELS_PLAIN = "st-stops-plain-label"
private const val STOP_CHIP = "stop-chip"
private const val STOP_CHIP_SELECTED = "stop-chip-selected"
private const val STOP_ALERT_DOT = "stop-alert-dot"
private const val STOP_ALERT_MARK = "stop-alert-mark"
private const val L_POIS = "st-pois-layer"
private const val L_POI_POINTS = "st-pois-points"
private const val L_POI_LABEL = "st-pois-label"
private const val L_VEHICLE_CLUSTER = "st-vehicle-cluster"
private const val L_VEHICLE_ARROW = "st-vehicle-arrow"
private const val L_VEHICLES = "st-vehicles-layer"
private const val L_VEHICLE_DOT = "st-vehicles-dot"
private const val SRC_USER = "st-user"
private const val L_USER_ACCURACY = "st-user-accuracy"
private const val L_USER_CONE = "st-user-cone"
private const val L_USER_DOT = "st-user-dot"
private const val USER_CONE = "user-cone"
private const val USER_COLOR = "#1A73E8"
/** Metres per pixel at the equator at zoom 0 with 512 px tiles. */
private const val EARTH_PIXEL_METERS = 78271.517
/** From this zoom vehicles show icon and line number, and mobility points appear. */
private const val FULL_DETAIL_ZOOM = 13f
/** From this zoom mobility points carry their availability pill. */
private const val COUNT_ZOOM = 16f
/** Saved stops: amber fill, readable against both map styles. */
private const val HIGHLIGHT = 0xFFF2B705.toInt()
private const val FONT = "Noto Sans Regular"

/** Base line opacity, and the dimming of a route part already travelled and of passed stops. */
private const val LINE_OPACITY = 0.9f
private const val PASSED_OPACITY = org.southtyrol.transit.design.Progress.PASSED_ALPHA

private class MapHolder {
    var map: MapLibreMap? = null
    var style: Style? = null
    var appliedCamera: CameraRequest? = null
    var stopMarkers: Map<String, MapMarker> = emptyMap()
    var vehicleMarkers: Map<String, MapMarker> = emptyMap()
    var poiMarkers: Map<String, MapMarker> = emptyMap()

    fun marker(id: String): MapMarker? = stopMarkers[id] ?: vehicleMarkers[id] ?: poiMarkers[id]
    var images: MarkerImages? = null
    /** Marker images the current style already holds; a new style starts empty. */
    val added = HashSet<String>()
    /** The following the camera last applied; the gesture listeners report only while it is not NONE. */
    var follow: CameraFollow = CameraFollow.NONE
    /** A two-finger turn ended heading mode: the following that comes next keeps the user's angle. */
    var keepBearing = false
    /** Where a one-finger drag on the map started; null once reported, or for two fingers. */
    var dragFrom: android.graphics.PointF? = null
}

/** In heading mode the user's dot sits this far down the map, so more of what lies ahead shows. */
private const val HEADING_DOT_AT = 0.62
/** Following zooms to this, unless the map is already closer in than [FOLLOW_KEEP_ZOOM]. */
private const val FOLLOW_ZOOM = 17.0
private const val FOLLOW_KEEP_ZOOM = 16.0
/** In heading mode the map leans back this far, so the road ahead shows in perspective. */
private const val HEADING_TILT = 45.0
/** A new fix glides the camera over about the time between fixes. */
private const val FOLLOW_FIX_MILLIS = 1_400
private const val FOLLOW_START_MILLIS = 900

@Composable
internal fun MapLibreTransitMap(
    content: MapContent,
    modifier: Modifier,
    camera: CameraRequest?,
    darkTheme: Boolean,
    interactive: Boolean,
    onMarkerClick: (MapMarker) -> Unit,
    onViewportChanged: (MapViewport) -> Unit,
    compassTopMargin: Dp?,
    user: UserLocation?,
    follow: CameraFollow,
    onFollowGesture: (MapGesture) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val style = LocalMapStyle.current
    val pureBlack = LocalMapPureBlack.current
    val styleUrl = when {
        !darkTheme -> style.lightUrl
        pureBlack -> style.blackUrl
        else -> style.darkUrl
    }
    val raster = style.raster
    val holder = remember { MapHolder() }
    var styleVersion by remember { mutableStateOf(0) }
    val clickHandler by rememberUpdatedState(onMarkerClick)
    val viewportHandler by rememberUpdatedState(onViewportChanged)
    val gestureHandler by rememberUpdatedState(onFollowGesture)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true).attributionEnabled(false).logoEnabled(false)).apply {
            onCreate(Bundle())
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                // Android 18 holds a process with no visible UI but a running location or dataSync foreground
                // service (journey following, timetable sync) to a soft memory limit, and suppresses
                // TRIM_MEMORY_UI_HIDDEN while that service runs, so the map's tile cache is released here.
                Lifecycle.Event.ON_STOP -> { mapView.onStop(); mapView.onLowMemory() }
                else -> Unit
            }
        }
        // No `level >= TRIM_MEMORY_UI_HIDDEN` guard: that would skip TRIM_MEMORY_RUNNING_LOW, whose constant is
        // lower. Test with `adb shell am send-trim-memory org.southtyrol.transit RUNNING_LOW`.
        @Suppress("DEPRECATION")
        val memoryCallbacks = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) mapView.onLowMemory()
            }
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = mapView.onLowMemory()
        }
        val appContext = context.applicationContext
        appContext.registerComponentCallbacks(memoryCallbacks)
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            appContext.unregisterComponentCallbacks(memoryCallbacks)
            mapView.onPause(); mapView.onStop(); mapView.onDestroy()
            holder.map = null; holder.style = null
        }
    }

    // Its own effect, so a margin that changes (the search bar moved to the other edge) is applied at once.
    LaunchedEffect(mapView, compassTopMargin) {
        val top = compassTopMargin ?: return@LaunchedEffect
        mapView.getMapAsync { map ->
            val ui = map.uiSettings
            ui.setCompassMargins(ui.compassMarginLeft, (top.value * density).toInt(), ui.compassMarginRight, ui.compassMarginBottom)
        }
    }

    // Listeners once per map view: the style effect below re-runs on every theme or map type change.
    // Applied again whenever it changes: one map can switch between still and live (the map lip opening).
    LaunchedEffect(mapView, interactive) {
        mapView.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = interactive
            map.uiSettings.isScrollGesturesEnabled = interactive
            map.uiSettings.isZoomGesturesEnabled = interactive
            // In heading mode the locate button is the compass (see the following effect below).
            map.uiSettings.isCompassEnabled = interactive && holder.follow != CameraFollow.HEADING
        }
    }
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            holder.map = map
            map.uiSettings.isTiltGesturesEnabled = false
            if (map.cameraPosition.target == null || holder.appliedCamera == null) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(Geo.Bolzano.latitude, Geo.Bolzano.longitude), 9.0))
            }
            map.addOnCameraIdleListener {
                val bounds = map.projection.visibleRegion.latLngBounds
                val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                viewportHandler(
                    MapViewport(
                        BoundingBox(bounds.latitudeSouth, bounds.longitudeWest, bounds.latitudeNorth, bounds.longitudeEast),
                        map.cameraPosition.zoom,
                        Point(target.latitude, target.longitude),
                    ),
                )
                // Following may have left the map tilted, and there is no tilt gesture: lay it flat again
                // once the drag that let go of the user has ended.
                if (holder.follow == CameraFollow.NONE && map.cameraPosition.tilt > 0.5) {
                    map.easeCamera(CameraUpdateFactory.tiltTo(0.0), 400)
                }
            }
            // Only the user's own camera moves end or change following, and only a real one-finger drag lets
            // go: a pinch moves its focal point too, and a finger resting on the map jitters a few pixels.
            val dragSlop = 2f * android.view.ViewConfiguration.get(context).scaledTouchSlop
            map.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                override fun onMoveBegin(detector: MoveGestureDetector) {
                    holder.dragFrom = if (detector.pointersCount == 1) android.graphics.PointF(detector.focalPoint.x, detector.focalPoint.y) else null
                }
                override fun onMove(detector: MoveGestureDetector) {
                    val from = holder.dragFrom ?: return
                    if (detector.pointersCount != 1) { holder.dragFrom = null; return }
                    if (holder.follow == CameraFollow.NONE) return
                    if (kotlin.math.hypot(detector.focalPoint.x - from.x, detector.focalPoint.y - from.y) < dragSlop) return
                    holder.dragFrom = null
                    gestureHandler(MapGesture.PAN)
                }
                override fun onMoveEnd(detector: MoveGestureDetector) { holder.dragFrom = null }
            })
            map.addOnRotateListener(object : MapLibreMap.OnRotateListener {
                override fun onRotateBegin(detector: RotateGestureDetector) {
                    if (holder.follow == CameraFollow.NONE) return
                    if (holder.follow == CameraFollow.HEADING) holder.keepBearing = true
                    gestureHandler(MapGesture.ROTATE)
                }
                override fun onRotate(detector: RotateGestureDetector) = Unit
                override fun onRotateEnd(detector: RotateGestureDetector) = Unit
            })
            map.addOnMapClickListener { latLng ->
                val screen = map.projection.toScreenLocation(latLng)
                val box = android.graphics.RectF(screen.x - 24 * density, screen.y - 24 * density, screen.x + 24 * density, screen.y + 24 * density)
                val clusters = map.queryRenderedFeatures(box, L_STOP_CLUSTER, L_VEHICLE_CLUSTER)
                if (clusters.isNotEmpty()) {
                    val geometry = clusters.first().geometry() as? GeoPoint
                    if (geometry != null) map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(geometry.latitude(), geometry.longitude()), map.cameraPosition.zoom + 2))
                    return@addOnMapClickListener true
                }
                val hit = map.queryRenderedFeatures(
                    box,
                    L_VEHICLES, L_VEHICLE_DOT, L_POIS, L_POI_POINTS,
                    L_STOP_DISC, L_STOP_DISC_PLAIN, L_STOPS, L_STOPS_PLAIN, L_STOP_LABELS, L_STOP_LABELS_PLAIN,
                ).firstNotNullOfOrNull { f -> f.getStringProperty("id")?.let(holder::marker) }
                if (hit != null) clickHandler(hit)
                hit != null
            }
        }
    }

    LaunchedEffect(mapView, styleUrl, raster, darkTheme) {
        mapView.getMapAsync { map ->
            map.setStyle(Style.Builder().fromUri(styleUrl)) { loaded ->
                // Above the base style, below every transit layer installLayers adds next.
                if (raster != null) installRaster(loaded, raster)
                installLayers(loaded, darkTheme)
                holder.images = MarkerImages(density, darkTheme).also {
                    loaded.addImage(USER_CONE, it.userCone())
                    loaded.addImage(STOP_ALERT_DOT, it.stopAlert(withMark = false))
                    loaded.addImage(STOP_ALERT_MARK, it.stopAlert(withMark = true))
                    fun registerChip(name: String, chip: ChipImage) {
                        loaded.addImage(
                            name,
                            chip.bitmap,
                            chip.stretchX.map { s -> ImageStretches(s.first, s.second) },
                            chip.stretchY.map { s -> ImageStretches(s.first, s.second) },
                            ImageContent(chip.content.left, chip.content.top, chip.content.right, chip.content.bottom),
                        )
                    }
                    registerChip(STOP_CHIP, it.stopChip(selected = false))
                    registerChip(STOP_CHIP_SELECTED, it.stopChip(selected = true))
                }
                holder.added.clear()
                holder.style = loaded
                styleVersion++
            }
        }
    }

    // Push data whenever a layer or the style changes, one source per effect: building the features runs on
    // the main thread, and a vehicle poll must not rebuild hundreds of unchanged stops.
    LaunchedEffect(content.lines, styleVersion) {
        val loaded = holder.style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(SRC_LINES)?.setGeoJson(FeatureCollection.fromFeatures(content.lines.map { it.toFeature() }))
    }
    LaunchedEffect(content.stops, content.clusterStops, styleVersion) {
        holder.stopMarkers = content.stops.associateBy { it.id }
        val loaded = holder.style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        val images = holder.images ?: return@LaunchedEffect
        val stopFeatures = content.stops.map { it.toStopFeature(loaded, images, holder.added) }
        loaded.getSourceAs<GeoJsonSource>(SRC_STOPS)?.setGeoJson(FeatureCollection.fromFeatures(if (content.clusterStops) stopFeatures else emptyList()))
        loaded.getSourceAs<GeoJsonSource>(SRC_STOPS_PLAIN)?.setGeoJson(FeatureCollection.fromFeatures(if (content.clusterStops) emptyList() else stopFeatures))
    }
    LaunchedEffect(content.stopLabels, styleVersion) {
        val loaded = holder.style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        for (id in listOf(L_STOP_LABELS, L_STOP_LABELS_PLAIN)) {
            val layer = loaded.getLayerAs<SymbolLayer>(id) ?: continue
            when (content.stopLabels) {
                StopLabels.OFF -> layer.setProperties(PropertyFactory.visibility(Property.NONE))
                StopLabels.ZOOMED -> {
                    layer.minZoom = STOP_LABEL_ZOOM
                    layer.setProperties(PropertyFactory.visibility(Property.VISIBLE))
                }
            }
        }
    }
    LaunchedEffect(content.vehicles, styleVersion) {
        holder.vehicleMarkers = content.vehicles.associateBy { it.id }
        val loaded = holder.style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        val images = holder.images ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(SRC_VEHICLES)?.setGeoJson(FeatureCollection.fromFeatures(content.vehicles.map { it.toVehicleFeature(loaded, images, holder.added) }))
    }
    LaunchedEffect(content.pois, styleVersion) {
        holder.poiMarkers = content.pois.associateBy { it.id }
        val loaded = holder.style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        val images = holder.images ?: return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(SRC_POIS)?.setGeoJson(FeatureCollection.fromFeatures(content.pois.map { if (it.isMobility()) it.toMobilityFeature(loaded, images, holder.added) else it.toFeature() }))
    }

    // Its own source, so a new fix or compass reading moves only the dot, at the rate they arrive.
    LaunchedEffect(user, styleVersion) {
        val loaded = holder.style ?: return@LaunchedEffect
        if (!loaded.isFullyLoaded) return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(user?.toFeature())))
    }

    LaunchedEffect(camera, styleVersion) {
        val map = holder.map ?: return@LaunchedEffect
        val request = camera ?: return@LaunchedEffect
        if (request == holder.appliedCamera) return@LaunchedEffect
        holder.appliedCamera = request
        when (request) {
            // Without the padding and tilt heading mode may have left, so the point lands in the middle.
            is CameraRequest.Center -> {
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder(map.cameraPosition).target(LatLng(request.point.latitude, request.point.longitude))
                            .zoom(request.zoom).tilt(0.0).padding(0.0, 0.0, 0.0, 0.0).build(),
                    ),
                    600,
                )
            }
            is CameraRequest.Fit -> {
                val valid = request.points.filter { it.isValid }
                when {
                    valid.size >= 2 -> {
                        val bounds = LatLngBounds.Builder().includes(valid.map { LatLng(it.latitude, it.longitude) }).build()
                        val px = { dp: Int -> (dp * density).toInt() }
                        val insets = request.insets
                        val update = if (insets == null) CameraUpdateFactory.newLatLngBounds(bounds, px(request.paddingDp))
                        else CameraUpdateFactory.newLatLngBounds(bounds, px(insets.side), px(insets.top), px(insets.side), px(insets.bottom))
                        runCatching { map.animateCamera(update, 600) }
                    }
                    valid.size == 1 -> { map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(valid[0].latitude, valid[0].longitude), 15.0), 600) }
                }
            }
        }
    }

    // Following: a flight onto the user, then the camera is moved every frame - the position glides from fix
    // to fix, the bearing tracks the compass at once. Pinch zoom keeps following, around the dot (the focal
    // point); the gesture listeners above report anything else the user does.
    val currentUser by rememberUpdatedState(user)
    LaunchedEffect(follow, styleVersion) {
        val map = holder.map ?: return@LaunchedEffect
        // In heading mode the locate button is the compass, as in Google Maps: tapping it turns the map north.
        // The map's own compass would turn it behind the button's back, and MapLibre reports that turn only
        // later, through a Handler, so it cannot be told apart from this code's own camera moves.
        map.uiSettings.isCompassEnabled = follow != CameraFollow.HEADING && map.uiSettings.isScrollGesturesEnabled
        if (follow == CameraFollow.NONE) {
            holder.follow = CameraFollow.NONE
            map.uiSettings.focalPoint = null
            holder.keepBearing = false
            return@LaunchedEffect
        }
        // Without a fix nothing has started yet: the first fix is the entry into following.
        val first = snapshotFlow { currentUser }.filterNotNull().first()
        val previous = holder.follow
        holder.follow = follow
        val heading = follow == CameraFollow.HEADING
        val height = mapView.height.toDouble()
        // Padding at the top moves the camera's centre, and with it the dot, down the map.
        val top = if (heading) height * (2 * HEADING_DOT_AT - 1) else 0.0
        val position = map.cameraPosition
        val flight = CameraPosition.Builder(position).target(LatLng(first.point.latitude, first.point.longitude))
            .padding(0.0, top, 0.0, 0.0).tilt(if (heading) HEADING_TILT else 0.0)
        when {
            heading && first.heading != null -> flight.bearing(first.heading.toDouble())
            !holder.keepBearing -> flight.bearing(0.0)
        }
        if (previous == CameraFollow.NONE) flight.zoom(if (position.zoom > FOLLOW_KEEP_ZOOM) position.zoom else FOLLOW_ZOOM)
        holder.keepBearing = false
        map.easeCamera(CameraUpdateFactory.newCameraPosition(flight.build()), FOLLOW_START_MILLIS, true)
        map.uiSettings.focalPoint = android.graphics.PointF(mapView.width / 2f, ((top + height) / 2).toFloat())
        // Nothing moves the camera during the flight: easing again from mid-flight stops the zoom and tilt halfway.
        delay(FOLLOW_START_MILLIS.toLong())

        var shown = first.point
        var from = shown
        var to = shown
        var glideStart = 0L
        while (true) {
            val now = withFrameMillis { it }
            val at = currentUser ?: continue
            if (at.point != to) { from = shown; to = at.point; glideStart = now }
            // Linear over about the time between fixes, so the glides join into one movement.
            val t = ((now - glideStart).toDouble() / FOLLOW_FIX_MILLIS).coerceIn(0.0, 1.0)
            val target = Point(from.latitude + (to.latitude - from.latitude) * t, from.longitude + (to.longitude - from.longitude) * t)
            val camera = map.cameraPosition
            val bearing = if (heading && at.heading != null) at.heading.toDouble() else camera.bearing
            val turn = ((bearing - camera.bearing + 540.0) % 360.0) - 180.0
            if (target == shown && kotlin.math.abs(turn) < 0.1) continue
            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(camera).target(LatLng(target.latitude, target.longitude)).bearing(bearing).build(),
                ),
            )
            shown = target
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun MapMarker.toFeature(): Feature {
    val props = JsonObject().apply {
        addProperty("id", id)
        addProperty("kind", kind.name)
        addProperty("label", label)
        addProperty("color", "#%06X".format(color ?: defaultColor()))
        addProperty("stale", stale)
        addProperty("selected", selected)
        addProperty("highlighted", highlighted)
        if (bearing != null) addProperty("bearing", bearing)
    }
    return Feature.fromGeometry(GeoPoint.fromLngLat(point.longitude, point.latitude), props)
}

private fun MapMarker.toStopFeature(style: Style, images: MarkerImages, added: MutableSet<String>): Feature {
    val feature = toFeature()
    feature.addBooleanProperty("alert", alert)
    if (isDiscStop()) {
        val key = images.stopDiscKey(this)
        style.ensureImage(added, key) { images.stopDisc(this) }
        feature.addBooleanProperty("disc", true)
        feature.addStringProperty("discIcon", key)
    }
    return feature
}

private fun UserLocation.toFeature(): Feature {
    val props = JsonObject().apply {
        // The halo's radius in pixels at zoom 0; the layer doubles it per zoom level (512 px tiles).
        accuracyMeters?.let { addProperty("accuracy0", it / (EARTH_PIXEL_METERS * kotlin.math.cos(Math.toRadians(point.latitude)))) }
        heading?.let { addProperty("heading", it) }
    }
    return Feature.fromGeometry(GeoPoint.fromLngLat(point.longitude, point.latitude), props)
}

private fun Style.ensureImage(added: MutableSet<String>, key: String, draw: () -> Bitmap) {
    if (added.add(key)) addImage(key, draw())
}

private fun MapMarker.toVehicleFeature(style: Style, images: MarkerImages, added: MutableSet<String>): Feature {
    val feature = toFeature()
    val key = images.vehicleKey(this)
    style.ensureImage(added, key) { images.vehicle(this) }
    feature.addStringProperty("icon", key)
    feature.addStringProperty("color", "#%06X".format(images.vehicleColor(this)))
    // A position that is not current gets no heading, so it never looks live.
    if (bearing != null && !stale) {
        val arrow = images.arrowKey(this)
        style.ensureImage(added, arrow) { images.arrow(this) }
        feature.addStringProperty("arrow", arrow)
    }
    return feature
}

private fun MapMarker.toMobilityFeature(style: Style, images: MarkerImages, added: MutableSet<String>): Feature {
    val feature = toFeature()
    val plain = images.mobilityKey(this, withCount = false)
    style.ensureImage(added, plain) { images.mobility(this, withCount = false) }
    feature.addStringProperty("icon", plain)
    val counted = if (label.isBlank()) plain else images.mobilityKey(this, withCount = true)
    style.ensureImage(added, counted) { images.mobility(this, withCount = true) }
    feature.addStringProperty("iconCount", counted)
    return feature
}

private fun MapMarker.defaultColor(): Long = when (kind) {
    MarkerKind.PARKING, MarkerKind.BIKE_SHARING, MarkerKind.CAR_SHARING, MarkerKind.CHARGING,
    MarkerKind.BIKE_PARKING, MarkerKind.EBIKE_SHARING -> mobilityColor(kind)
    MarkerKind.ORIGIN -> 0x2E7D32
    MarkerKind.DESTINATION -> 0xC62828
    MarkerKind.USER -> 0x1A73E8
    MarkerKind.ALERT -> 0xE65100
    MarkerKind.STOP -> 0x455A64
    MarkerKind.VEHICLE -> ModeColors.container(mode ?: TransportMode.BUS)
}

private fun MapPolyline.toFeature(): Feature {
    val props = JsonObject().apply {
        addProperty("id", id)
        addProperty("color", "#%06X".format(color))
        addProperty("width", widthDp)
        addProperty("dashed", dashed)
        addProperty("opacity", LINE_OPACITY * opacity.coerceIn(0f, 1f))
    }
    return Feature.fromGeometry(LineString.fromLngLats(points.map { GeoPoint.fromLngLat(it.longitude, it.latitude) }), props)
}

private const val SRC_BASE_RASTER = "st-base-raster"
private const val L_BASE_RASTER = "st-base-raster-layer"

private fun installRaster(style: Style, raster: RasterTiles) {
    val tiles = TileSet("2.2.0", raster.urlTemplate).apply {
        minZoom = raster.minZoom
        maxZoom = raster.maxZoom
        setBounds(raster.bounds.west.toFloat(), raster.bounds.south.toFloat(), raster.bounds.east.toFloat(), raster.bounds.north.toFloat())
    }
    style.addSource(RasterSource(SRC_BASE_RASTER, tiles, 256))
    style.addLayer(RasterLayer(L_BASE_RASTER, SRC_BASE_RASTER))
}

private fun installLayers(style: Style, dark: Boolean) {
    style.addSource(GeoJsonSource(SRC_LINES))
    style.addSource(GeoJsonSource(SRC_STOPS, GeoJsonOptions().withCluster(true).withClusterMaxZoom(13).withClusterRadius(42)))
    style.addSource(GeoJsonSource(SRC_STOPS_PLAIN))
    style.addSource(GeoJsonSource(SRC_VEHICLES, GeoJsonOptions().withCluster(true).withClusterMaxZoom(10).withClusterRadius(36)))
    style.addSource(GeoJsonSource(SRC_POIS))

    // Solid and dashed lines need separate layers: line-dasharray cannot be data-driven on Android.
    style.addLayer(
        LineLayer(L_LINES, SRC_LINES).withFilter(Expression.neq(get("dashed"), literal(true))).withProperties(
            PropertyFactory.lineColor(Expression.toColor(get("color"))),
            PropertyFactory.lineWidth(toNumber(get("width"))),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(toNumber(get("opacity"))),
        ),
    )
    style.addLayer(
        LineLayer(L_LINES_DASHED, SRC_LINES).withFilter(Expression.eq(get("dashed"), literal(true))).withProperties(
            PropertyFactory.lineColor(Expression.toColor(get("color"))),
            PropertyFactory.lineWidth(toNumber(get("width"))),
            PropertyFactory.lineCap(Property.LINE_CAP_BUTT),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(toNumber(get("opacity"))),
            PropertyFactory.lineDasharray(arrayOf(1.5f, 1.2f)),
        ),
    )
    // Stop clusters and stops.
    style.addLayer(
        CircleLayer(L_STOP_CLUSTER, SRC_STOPS).withFilter(has("point_count")).withProperties(
            PropertyFactory.circleColor("#455A64"),
            PropertyFactory.circleOpacity(0.8f),
            PropertyFactory.circleRadius(Expression.step(get("point_count"), literal(14f), Expression.stop(20, 18f), Expression.stop(100, 22f))),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f),
        ),
    )
    style.addLayer(
        SymbolLayer(L_STOP_CLUSTER_COUNT, SRC_STOPS).withFilter(has("point_count")).withProperties(
            PropertyFactory.textField(Expression.toString(get("point_count"))),
            PropertyFactory.textSize(12f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textFont(arrayOf(FONT)),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
    addStopLayers(style, SRC_STOPS, L_STOPS, L_STOP_DISC, L_STOP_LABELS, smallestZoom = 12f, smallestRadius = 3.5f, dark = dark)
    addStopLayers(style, SRC_STOPS_PLAIN, L_STOPS_PLAIN, L_STOP_DISC_PLAIN, L_STOP_LABELS_PLAIN, smallestZoom = 8f, smallestRadius = 3f, dark = dark)
    // Mobility points (marker images, shown from the town zoom) and journey endpoints (plain circles).
    style.addLayer(
        CircleLayer(L_POI_POINTS, SRC_POIS).withFilter(not(has("icon"))).withProperties(
            PropertyFactory.circleColor(Expression.toColor(get("color"))),
            PropertyFactory.circleRadius(10f),
            PropertyFactory.circleOpacity(Expression.switchCase(Expression.eq(get("stale"), literal(true)), literal(0.45f), literal(1f))),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f),
        ),
    )
    style.addLayer(
        SymbolLayer(L_POI_LABEL, SRC_POIS).withFilter(not(has("icon"))).withProperties(
            PropertyFactory.textField(get("label")),
            PropertyFactory.textSize(10f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textFont(arrayOf(FONT)),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
    style.addLayer(
        SymbolLayer(L_POIS, SRC_POIS).withFilter(has("icon")).withProperties(
            PropertyFactory.iconImage(Expression.step(Expression.zoom(), get("icon"), Expression.stop(COUNT_ZOOM, get("iconCount")))),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.symbolSortKey(Expression.switchCase(Expression.eq(get("selected"), literal(true)), literal(1f), literal(0f))),
        ).apply { minZoom = FULL_DETAIL_ZOOM },
    )
    // Vehicles: cluster bubble, heading arrow, body and line label. Stale vehicles are translucent.
    style.addLayer(
        CircleLayer(L_VEHICLE_CLUSTER, SRC_VEHICLES).withFilter(has("point_count")).withProperties(
            PropertyFactory.circleColor("#00796B"),
            PropertyFactory.circleRadius(16f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f),
        ),
    )
    style.addLayer(
        SymbolLayer("$L_VEHICLE_CLUSTER-count", SRC_VEHICLES).withFilter(has("point_count")).withProperties(
            PropertyFactory.textField(Expression.toString(get("point_count"))),
            PropertyFactory.textSize(12f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textFont(arrayOf(FONT)),
            PropertyFactory.textAllowOverlap(true),
        ),
    )
    // Region zoom: a dot in the vehicle's colour.
    style.addLayer(
        CircleLayer(L_VEHICLE_DOT, SRC_VEHICLES).withFilter(not(has("point_count"))).withProperties(
            PropertyFactory.circleColor(Expression.toColor(get("color"))),
            PropertyFactory.circleRadius(5f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f),
        ).apply { maxZoom = FULL_DETAIL_ZOOM },
    )
    // Town zoom and closer: mode icon with the line number, heading arrow on top.
    style.addLayer(
        SymbolLayer(L_VEHICLES, SRC_VEHICLES).withFilter(not(has("point_count"))).withProperties(
            PropertyFactory.iconImage(get("icon")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.symbolSortKey(Expression.switchCase(Expression.eq(get("selected"), literal(true)), literal(1f), literal(0f))),
        ).apply { minZoom = FULL_DETAIL_ZOOM },
    )
    style.addLayer(
        SymbolLayer(L_VEHICLE_ARROW, SRC_VEHICLES).withFilter(Expression.all(not(has("point_count")), has("arrow"))).withProperties(
            PropertyFactory.iconImage(get("arrow")),
            PropertyFactory.iconRotate(toNumber(get("bearing"))),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ).apply { minZoom = FULL_DETAIL_ZOOM },
    )
    // The user, above everything: accuracy halo in true metres at every zoom, compass cone, then the dot.
    style.addSource(GeoJsonSource(SRC_USER))
    style.addLayer(
        CircleLayer(L_USER_ACCURACY, SRC_USER).withFilter(has("accuracy0")).withProperties(
            PropertyFactory.circleRadius(
                Expression.interpolate(
                    Expression.exponential(2), Expression.zoom(),
                    Expression.stop(0, get("accuracy0")),
                    Expression.stop(22, Expression.product(get("accuracy0"), literal(4_194_304f))),
                ),
            ),
            PropertyFactory.circleColor(USER_COLOR),
            PropertyFactory.circleOpacity(0.12f),
            PropertyFactory.circleStrokeColor(USER_COLOR),
            PropertyFactory.circleStrokeOpacity(0.3f),
            PropertyFactory.circleStrokeWidth(1f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP),
        ),
    )
    style.addLayer(
        SymbolLayer(L_USER_CONE, SRC_USER).withFilter(has("heading")).withProperties(
            PropertyFactory.iconImage(USER_CONE),
            PropertyFactory.iconRotate(toNumber(get("heading"))),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
    style.addLayer(
        CircleLayer(L_USER_DOT, SRC_USER).withProperties(
            PropertyFactory.circleColor(USER_COLOR),
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
}

/** Stop dots reach this radius (dp, without the ring) at zoom 16, from smallestRadius at smallestZoom. */
private const val STOP_RADIUS = 7f
private const val SAVED_STOP_RADIUS = 9f
private const val STOP_RING = 2.5f
/** Train and ropeway stations below [STOP_DISC_ZOOM]: a heavier ring says "station" before the icon can. */
private const val RAIL_STOP_RING = 3.5f
/** Outer radius of a station disc image at full size: 11 dp disc plus its 2 dp ring (3 dp when saved). */
private const val DISC_OUTER = 13f
private const val SAVED_DISC_OUTER = 14f
private const val DISC_SIZE_AT_SWITCH = 0.85f

/**
 * One stop source's layers, bottom to top: the selection halo, the dots (hidden for stations from
 * [STOP_DISC_ZOOM], where their disc image takes over), the station discs and the alert badge. Every
 * zoom expression is the top level of its property, with the per-stop choice inside each stop.
 */
private fun addStopLayers(style: Style, source: String, dotLayer: String, discLayer: String, labelLayer: String, smallestZoom: Float, smallestRadius: Float, dark: Boolean) {
    fun flag(name: String) = Expression.eq(get(name), literal(true))
    // Plain sources have no clusters; the same filter is harmless there.
    fun filter(vararg extra: Expression): Expression = Expression.all(not(has("point_count")), *extra)
    val saved = flag("highlighted")
    val disc = flag("disc")
    val base = Expression.switchCase(flag("stale"), literal(PASSED_OPACITY), literal(1f))
    // Dots of stations vanish where the disc layer starts.
    val dotOpacity = Expression.step(Expression.zoom(), base, Expression.stop(STOP_DISC_ZOOM, Expression.switchCase(disc, literal(0f), base)))
    fun radiusAt(zoom: Float) = smallestRadius + (STOP_RADIUS - smallestRadius) * ((zoom - smallestZoom) / (16f - smallestZoom)).coerceIn(0f, 1f)
    val ring = Expression.switchCase(disc, literal(RAIL_STOP_RING), literal(STOP_RING))

    // Selected: a white gap and an on-surface ring outside the dot (the disc image draws its own).
    style.addLayer(
        CircleLayer("$dotLayer-halo", source).withFilter(filter(flag("selected"))).withProperties(
            PropertyFactory.circleColor(Expression.color(android.graphics.Color.WHITE)),
            PropertyFactory.circleRadius(
                Expression.interpolate(
                    Expression.linear(), Expression.zoom(),
                    Expression.stop(smallestZoom, Expression.switchCase(saved, literal(SAVED_STOP_RADIUS + STOP_RING + 1.5f), Expression.sum(ring, literal(smallestRadius + 1.5f)))),
                    Expression.stop(16f, Expression.switchCase(saved, literal(SAVED_STOP_RADIUS + STOP_RING + 1.5f), Expression.sum(ring, literal(STOP_RADIUS + 1.5f)))),
                ),
            ),
            PropertyFactory.circleStrokeColor(Expression.color(if (dark) 0xFFDEE4E1.toInt() else 0xFF171D1B.toInt())),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleOpacity(dotOpacity),
            PropertyFactory.circleStrokeOpacity(dotOpacity),
        ),
    )
    style.addLayer(
        CircleLayer(dotLayer, source).withFilter(filter()).withProperties(
            PropertyFactory.circleColor(Expression.switchCase(saved, Expression.color(HIGHLIGHT), Expression.color(android.graphics.Color.WHITE))),
            PropertyFactory.circleRadius(Expression.switchCase(saved, literal(SAVED_STOP_RADIUS), Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(smallestZoom, smallestRadius), Expression.stop(16, STOP_RADIUS)))),
            PropertyFactory.circleStrokeColor(Expression.toColor(get("color"))),
            PropertyFactory.circleStrokeWidth(ring),
            PropertyFactory.circleOpacity(dotOpacity),
            PropertyFactory.circleStrokeOpacity(dotOpacity),
        ),
    )
    style.addLayer(
        SymbolLayer(discLayer, source).withFilter(filter(disc)).withProperties(
            PropertyFactory.iconImage(get("discIcon")),
            PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(STOP_DISC_ZOOM, DISC_SIZE_AT_SWITCH), Expression.stop(16, 1f))),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconOpacity(base),
            PropertyFactory.symbolSortKey(Expression.switchCase(flag("selected"), literal(1f), literal(0f))),
        ).apply { minZoom = STOP_DISC_ZOOM },
    )
    // The badge sits on the upper right of the marker's edge, wherever that edge is at this zoom.
    fun offset(outer: Float): Expression = literal(arrayOf(outer * 0.72f, -outer * 0.72f))
    fun dotOffset(zoom: Float): Expression = Expression.switchCase(
        saved, offset(SAVED_STOP_RADIUS + STOP_RING),
        disc, offset(radiusAt(zoom) + RAIL_STOP_RING),
        offset(radiusAt(zoom) + STOP_RING),
    )
    fun discOffset(size: Float, zoom: Float): Expression = Expression.switchCase(
        disc, Expression.switchCase(saved, offset(SAVED_DISC_OUTER * size), offset(DISC_OUTER * size)),
        dotOffset(zoom),
    )
    val justBelow = STOP_DISC_ZOOM - 0.01f
    style.addLayer(
        SymbolLayer("$dotLayer-alert", source).withFilter(filter(flag("alert"))).withProperties(
            PropertyFactory.iconImage(Expression.step(Expression.zoom(), literal(STOP_ALERT_DOT), Expression.stop(STOP_DISC_ZOOM, literal(STOP_ALERT_MARK)))),
            PropertyFactory.iconOffset(
                Expression.interpolate(
                    Expression.linear(), Expression.zoom(),
                    Expression.stop(smallestZoom, dotOffset(smallestZoom)),
                    Expression.stop(justBelow, dotOffset(justBelow)),
                    Expression.stop(STOP_DISC_ZOOM, discOffset(DISC_SIZE_AT_SWITCH, STOP_DISC_ZOOM)),
                    Expression.stop(16f, discOffset(1f, 16f)),
                ),
            ),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconOpacity(base),
        ),
    )
    // Tonal map chip label beside each stop dot/disc; visibility and minZoom are driven by MapContent.stopLabels.
    val selected = flag("selected")
    val chipImage = Expression.switchCase(selected, literal(STOP_CHIP_SELECTED), literal(STOP_CHIP))
    val textColor = Expression.switchCase(
        selected,
        Expression.color(stopLabelTextColor(dark, selected = true)),
        Expression.color(stopLabelTextColor(dark, selected = false)),
    )
    val sortKey = Expression.switchCase(
        selected, literal(0f),
        saved, literal(1f),
        disc, literal(2f),
        flag("stale"), literal(4f),
        literal(3f),
    )
    style.addLayer(
        SymbolLayer(labelLayer, source)
            .withFilter(filter(Expression.neq(get("label"), literal(""))))
            .withProperties(
                PropertyFactory.visibility(Property.NONE),
                PropertyFactory.textField(get("label")),
                PropertyFactory.textFont(arrayOf(FONT)),
                PropertyFactory.textSize(11.5f),
                PropertyFactory.textColor(textColor),
                PropertyFactory.textMaxWidth(11f),
                PropertyFactory.textJustify(Property.TEXT_JUSTIFY_AUTO),
                PropertyFactory.textVariableAnchor(
                    arrayOf(
                        Property.TEXT_ANCHOR_LEFT,
                        Property.TEXT_ANCHOR_RIGHT,
                        Property.TEXT_ANCHOR_TOP,
                        Property.TEXT_ANCHOR_BOTTOM,
                    ),
                ),
                PropertyFactory.textRadialOffset(
                    Expression.switchCase(
                        disc, literal(2.15f),
                        saved, literal(2.0f),
                        literal(1.75f),
                    ),
                ),
                PropertyFactory.iconImage(chipImage),
                PropertyFactory.iconTextFit(Property.ICON_TEXT_FIT_BOTH),
                PropertyFactory.iconAllowOverlap(false),
                PropertyFactory.textAllowOverlap(false),
                PropertyFactory.textPadding(3f),
                PropertyFactory.iconPadding(3f),
                PropertyFactory.iconOpacity(base),
                PropertyFactory.textOpacity(base),
                PropertyFactory.symbolSortKey(sortKey),
                // MapLibre sets glyphs slightly below the text box's centre; lift chip and text together
                // so a left- or right-anchored chip is centred on the stop dot.
                PropertyFactory.textTranslate(STOP_CHIP_LIFT),
                PropertyFactory.iconTranslate(STOP_CHIP_LIFT),
            ),
    )
}

/** Upward shift (dp) of stop name chips, measured on device: about half a dp of glyph baseline offset. */
private val STOP_CHIP_LIFT = arrayOf(0f, -0.5f)
