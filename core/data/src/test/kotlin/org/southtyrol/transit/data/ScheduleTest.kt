package org.southtyrol.transit.data

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.southtyrol.transit.model.AlertSource
import org.southtyrol.transit.model.Bikes
import org.southtyrol.transit.model.DataError
import org.southtyrol.transit.model.DataException
import org.southtyrol.transit.model.Departure
import org.southtyrol.transit.model.DepartureBoardDataSource
import org.southtyrol.transit.model.Freshness
import org.southtyrol.transit.model.GtfsTime
import org.southtyrol.transit.model.Place
import org.southtyrol.transit.model.PlaceType
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.RealtimeFeed
import org.southtyrol.transit.model.RealtimeTransitDataSource
import org.southtyrol.transit.model.ServiceAlert
import org.southtyrol.transit.model.ServiceState
import org.southtyrol.transit.model.StopUpdate
import org.southtyrol.transit.model.TransitZone
import org.southtyrol.transit.model.TransportMode
import org.southtyrol.transit.model.TripUpdate
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** In-memory [UserDao] for repository tests. */
class FakeUserDao : UserDao {
    val savedRows = MutableStateFlow<List<SavedRow>>(emptyList())
    val recentRows = MutableStateFlow<List<RecentRow>>(emptyList())
    val cacheRows = HashMap<String, CacheRow>()
    private val notified = HashMap<String, Long>()
    // The DAO's order: kind, then position, newest first among equal positions.
    private val order = compareBy<SavedRow>({ it.kind }, { it.position }).thenByDescending { it.created }
    override fun saved(): Flow<List<SavedRow>> = savedRows.map { it.sortedWith(order) }
    override suspend fun saved(kind: String) = savedRows.value.filter { it.kind == kind }.sortedWith(order)
    override fun isSaved(kind: String, id: String) = savedRows.map { rows -> rows.count { it.kind == kind && it.id == id } }
    override suspend fun save(row: SavedRow) { savedRows.value = savedRows.value.filterNot { it.kind == row.kind && it.id == row.id } + row }
    override suspend fun unsave(kind: String, id: String) { savedRows.value = savedRows.value.filterNot { it.kind == kind && it.id == id } }
    override suspend fun reposition(kind: String, id: String, position: Int) { savedRows.value = savedRows.value.map { if (it.kind == kind && it.id == id) it.copy(position = position) else it } }
    override fun recent(kind: String, limit: Int) = recentRows.map { rows -> rows.filter { it.kind == kind }.sortedByDescending { it.used }.take(limit) }
    override suspend fun touch(row: RecentRow) { recentRows.value = recentRows.value.filterNot { it.kind == row.kind && it.id == row.id } + row }
    override suspend fun trimRecent(kind: String, keep: Int) { val keepIds = recentRows.value.filter { it.kind == kind }.sortedByDescending { it.used }.take(keep).map { it.id }.toSet(); recentRows.value = recentRows.value.filter { it.kind != kind || it.id in keepIds } }
    override suspend fun clearRecent() { recentRows.value = emptyList() }
    override suspend fun clearRecentOf(kind: String) { recentRows.value = recentRows.value.filter { it.kind != kind } }
    override suspend fun cache(row: CacheRow) { cacheRows[row.key] = row }
    override suspend fun cache(key: String) = cacheRows[key]
    override suspend fun pruneCache(before: Long) { cacheRows.values.removeIf { it.fetchedAt < before } }
    override suspend fun notifiedAlerts() = notified.keys.toList()
    override suspend fun markNotified(row: NotifiedAlertRow) { notified.putIfAbsent(row.alertId, row.notifiedAt) }
    override suspend fun pruneNotified(before: Long) { notified.values.removeIf { it < before } }
}

/** Builds a tiny but tricky GTFS feed: past-midnight trips, calendar exceptions, translations, platforms. */
object SyntheticGtfs {
    fun zip(dir: File, variant: String = "a", brokenStopTimes: Boolean = false, viaTrip: Boolean = false): File {
        val files = mapOf(
            "agency.txt" to "agency_id,agency_name,agency_url,agency_timezone,agency_lang\nsta,STA,https://example.org,Europe/Rome,IT\n",
            "stops.txt" to """
                stop_id,stop_name,stop_lat,stop_lon,location_type,parent_station,platform_code,wheelchair_boarding
                "it:1:100:1:1","Bolzano, Stazione","46.4966","11.3580","","","1","1"
                "it:1:100:1:2","Bolzano, Stazione","46.4967","11.3581","","","2","1"
                "it:1:200:0:1","Merano, Stazione","46.6720","11.1500","","","",""
                "it:1:300:0:1","Bressanone, Stazione","46.7099","11.6497","","","",""
                """.trimIndent() + "\n",
            "routes.txt" to "route_id,agency_id,route_short_name,route_long_name,route_type,route_color\nr201,sta,201,Bolzano - Merano,3,FFEE00\nrR,sta,R,,2,\n",
            "trips.txt" to "route_id,service_id,trip_id,shape_id,trip_headsign,direction_id,trip_short_name,bikes_allowed\n" +
                "r201,WK,t1,s1,Merano,0,,2\nr201,WK,t2,s1,Merano,0,,\nrR,SUN,t3,,Bressanone,1,R 1834,1\nr201,WK,t4$variant,s1,Merano,0,,0\n" +
                // Named after a place it only passes: Merano - Bressanone - Merano - Bolzano.
                (if (viaTrip) "r201,WK,t5,,Bressanone,1,,\n" else ""),
            "stop_times.txt" to buildString {
                append("trip_id,arrival_time,departure_time,stop_id,stop_sequence,pickup_type,drop_off_type,shape_dist_traveled\n")
                append("t1,08:00:00,08:00:00,it:1:100:1:1,1,0,0\nt1,08:40:00,08:40:00,it:1:200:0:1,2,0,0\n")
                append("t2,24:30:00,24:30:00,it:1:100:1:2,1,0,0\nt2,25:10:00,25:10:00,it:1:200:0:1,2,0,0\n")
                append("t3,09:00:00,09:00:00,it:1:100:1:2,1,0,0,0.00\nt3,09:30:00,09:30:00,it:1:300:0:1,2,0,0,40112.55\n")
                append("t4$variant,10:00:00,10:00:00,it:1:100:1:1,1,0,0\nt4$variant,10:40:00,10:40:00,it:1:200:0:1,2,0,0\n")
                if (viaTrip) append("t5,11:00:00,11:00:00,it:1:200:0:1,1,0,0\nt5,11:20:00,11:20:00,it:1:300:0:1,2,0,0\nt5,11:40:00,11:40:00,it:1:200:0:1,3,0,0\nt5,12:20:00,12:20:00,it:1:100:1:1,4,0,0\n")
                if (brokenStopTimes) repeat(5) { append("ghost,10:00:00,10:00:00,nowhere,$it,0,0\n") }
            },
            "calendar.txt" to "service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date\nWK,1,1,1,1,1,0,0,20260101,20261231\n",
            "calendar_dates.txt" to "service_id,date,exception_type\nSUN,20261004,1\nWK,20261005,2\n",
            "shapes.txt" to "shape_id,shape_pt_lat,shape_pt_lon,shape_pt_sequence\ns1,46.4966,11.3580,1\ns1,46.55,11.30,2\ns1,46.5501,11.3001,3\ns1,46.6720,11.1500,4\n",
            "translations.txt" to "table_name,field_name,language,translation,record_id\nstops,stop_name,de,\"Bozen, Bahnhof\",it:1:100:1:1\nstops,stop_name,de,\"Bozen, Bahnhof\",it:1:100:1:2\ntrips,trip_headsign,de,Meran,t1\n",
        )
        val file = File(dir, "gtfs-$variant-$brokenStopTimes-$viaTrip.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, content) in files) {
                zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray()); zip.closeEntry()
            }
        }
        return file
    }
}

@RunWith(RobolectricTestRunner::class)
class ScheduleTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val store = ScheduleStore(context, TransitHttp(OkHttpClient()))
    private val schedule = GtfsSchedule(store)

    private fun at(date: String, time: String) = LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(TransitZone).toInstant()

    @Test fun importAndQuery() = runTest {
        assertFalse(schedule.isAvailable())
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir), mapOf("source" to "test")))
        assertTrue(schedule.isAvailable())
        val info = store.loadInfo()!!
        assertEquals(4, info.stops)
        assertEquals(20260101, info.firstDate)
        assertTrue(info.hasShapes)

        // Search finds the station by its German and Italian names, accent/case-insensitively.
        val stations = schedule.searchStops("bozen bahn", "de")
        assertEquals(listOf("it:1:100"), stations.map { it.id })
        assertEquals("Bozen, Bahnhof", stations.first().name)
        assertEquals("Bolzano, Stazione", schedule.searchStops("bolzano", "it").first().name)
        assertEquals(2, schedule.stationStops("it:1:100", "it").size)

        // Monday 5 Oct 2026 is removed for WK via calendar_dates; Sunday 4 Oct adds SUN.
        val sunday = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-04", "07:00"), at("2026-10-05", "02:00"), false, "it", 50)
        assertEquals(listOf("t3"), sunday.map { it.tripId })
        assertEquals(TransportMode.TRAIN, sunday.first().mode)

        // Friday 2 Oct: t2 runs at 24:30 → 00:30 on Saturday; queried from Saturday it still appears.
        val afterMidnight = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-03", "00:00"), at("2026-10-03", "01:00"), false, "de", 50)
        assertEquals(listOf("t2"), afterMidnight.map { it.tripId })
        assertEquals(LocalDate.of(2026, 10, 2), afterMidnight.first().serviceDate)
        assertEquals(LocalTime.of(0, 30), afterMidnight.first().scheduled.atZone(TransitZone).toLocalTime())

        val friday = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-02", "07:00"), at("2026-10-02", "12:00"), false, "de", 50)
        assertEquals(listOf("t1", "t4a"), friday.map { it.tripId })
        assertEquals("Meran", friday.first().destination) // per-trip translation
        assertEquals("Meran", friday.last().destination) // headsign-text dictionary fallback
        assertEquals("Merano", schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-02", "07:00"), at("2026-10-02", "12:00"), false, "it", 50).last().destination)
        assertEquals(0xFFEE00L, friday.first().color)
        assertEquals(0x000000L, friday.first().textColor)

        // Terminating trips are not departures, but are arrivals.
        assertTrue(schedule.scheduledDepartures(listOf("it:1:200"), at("2026-10-02", "07:00"), at("2026-10-02", "12:00"), false, "it", 50).isEmpty())
        assertEquals(2, schedule.scheduledDepartures(listOf("it:1:200"), at("2026-10-02", "07:00"), at("2026-10-02", "12:00"), true, "it", 50).size)

        val nearby = schedule.nearbyStops(Point(46.4966, 11.3580), 500.0, "it")
        assertEquals("it:1:100", nearby.first().id)

        val lines = schedule.linesAtStops(listOf("it:1:100"))
        assertEquals(listOf("R", "201"), lines.map { it.name })
        // Bolzano has the train and bus 201, Merano only the bus; an unknown key is left out.
        assertEquals(
            mapOf("it:1:100" to TransportMode.TRAIN, "it:1:200" to TransportMode.BUS, "it:1:300" to TransportMode.TRAIN),
            schedule.stationModes(listOf("it:1:100", "it:1:200", "it:1:300", "it:9:999")),
        )
        val line201 = schedule.searchLines("201").single()
        val variants = schedule.lineVariants(line201, "it")
        assertEquals(1, variants.size)
        assertEquals(2, variants.first().stops.size)
        assertTrue(variants.first().shape.size in 3..4)
        assertEquals(2, schedule.variantTrips(line201, variants.first(), at("2026-10-02", "06:00"), at("2026-10-02", "12:00"), "it").size)

        val trip = schedule.trip("t2", LocalDate.of(2026, 10, 2), "de")!!
        assertEquals(2, trip.stops.size)
        assertEquals("Bozen, Bahnhof", trip.stops.first().stop.name)
        assertEquals(LocalTime.of(1, 10), trip.stops.last().scheduledArrival.atZone(TransitZone).toLocalTime())
    }

    @Test fun aDestinationAlreadyPassedGivesWayToTheLastStop() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, viaTrip = true), emptyMap()))
        suspend fun board(station: String, language: String) =
            schedule.scheduledDepartures(listOf(station), at("2026-10-02", "10:50"), at("2026-10-02", "13:00"), false, language, 50).map { it.destination }
        // Merano is called at twice: before Bressanone, and after it on the way to Bolzano.
        assertEquals(listOf("Bressanone", "Bolzano, Stazione"), board("it:1:200", "it"))
        assertEquals(listOf("Bressanone", "Bozen, Bahnhof"), board("it:1:200", "de"))
        assertEquals(listOf("Bolzano, Stazione"), board("it:1:300", "it"))

        val trip = schedule.trip("t5", LocalDate.of(2026, 10, 2), "de")!!
        assertEquals("Bressanone", trip.destination(null))
        assertEquals("Bressanone", trip.destination(0))
        assertEquals("Bozen, Bahnhof", trip.destination(2))
        assertNull(schedule.trip("t1", LocalDate.of(2026, 10, 2), "de")!!.trip.headsignPassedFrom)
    }

    @Test fun missingGermanStopNamesAreFilledOnceAndFeedNamesWin() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap()))
        assertEquals("Merano, Stazione", schedule.stop("it:1:200", "de")?.name)
        val names = mapOf("it:1:100" to "Bozen, Busbahnhof", "it:1:200" to "Meran, Bahnhof", "it:1:300" to "Brixen, Bahnhof", "it:9:999" to "Nowhere")
        assertTrue(store.fillStopNames { names })
        // Filled where the feed has no German name; the feed's own translation is kept.
        assertEquals("Meran, Bahnhof", schedule.stop("it:1:200", "de")?.name)
        assertEquals("Merano, Stazione", schedule.stop("it:1:200", "it")?.name)
        assertEquals("Bozen, Bahnhof", schedule.stop("it:1:100", "de")?.name)
        // The filled name is searchable offline.
        assertEquals(listOf("it:1:200"), schedule.searchStops("meran bahn", "de").map { it.id })
        // The untranslated destination "Bressanone" follows its trip's last stop.
        val sunday = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-04", "07:00"), at("2026-10-05", "02:00"), false, "de", 50)
        assertEquals("Brixen", sunday.single { it.tripId == "t3" }.destination)
        // Once per timetable: the names are not asked for again.
        assertFalse(store.fillStopNames { error("asked again") })
        // A new timetable gets its own fill.
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, "b"), emptyMap()))
        assertEquals("Merano, Stazione", schedule.stop("it:1:200", "de")?.name)
        assertTrue(store.fillStopNames { names })
    }

    @Test fun noStopNamesLeaveTheTimetableUnmarked() = runTest {
        assertFalse(store.fillStopNames { error("no timetable, nothing to ask") })
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap()))
        assertFalse(store.fillStopNames { emptyMap() })
        assertTrue(store.fillStopNames { mapOf("it:1:200" to "Meran, Bahnhof") })
    }

    @Test fun trainNumbersBikesAndDistancesAreImported() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir), mapOf("source" to "test")))
        val train = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-04", "07:00"), at("2026-10-04", "12:00"), false, "it", 50).single()
        assertEquals("R 1834", train.tripName)
        assertEquals(Bikes.ALLOWED, train.bikes)
        assertEquals(40113.0, train.remainingMeters!!, 0.1)

        val buses = schedule.scheduledDepartures(listOf("it:1:100"), at("2026-10-02", "07:00"), at("2026-10-02", "12:00"), false, "it", 50)
        assertEquals(listOf(Bikes.NOT_ALLOWED, Bikes.UNKNOWN), buses.map { it.bikes })
        assertEquals(listOf("", ""), buses.map { it.tripName })
        assertNull(buses.first().remainingMeters)

        val trip = schedule.trip("t3", LocalDate.of(2026, 10, 4), "it")!!
        assertEquals("R 1834", trip.trip.shortName)
        assertEquals(Bikes.ALLOWED, trip.trip.bikes)
        assertEquals(listOf(0.0, 40113.0), trip.stops.map { it.distanceMeters })
        assertEquals(40113.0, trip.lengthMeters!!, 0.1)
        assertNull(schedule.trip("t1", LocalDate.of(2026, 10, 2), "it")!!.lengthMeters)
    }

    @Test fun directionsArePlatformsLabelledByTheirNextStops() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir), mapOf("source" to "test")))
        // Platform 1 only goes to Merano; platform 2 to Merano and Bressanone. The town prefix
        // ("Bolzano, ") would be dropped for stops in the same town; these are in other towns.
        val directions = schedule.stationDirections("it:1:100", "it")
        assertEquals(2, directions.size)
        val one = directions.single { "it:1:100:1:1" in it.platformIds }
        assertEquals(listOf("Merano, Stazione"), one.towards)
        val two = directions.single { "it:1:100:1:2" in it.platformIds }
        assertEquals(setOf("Merano, Stazione", "Bressanone, Stazione"), two.towards.toSet())
        // Each direction knows the lines calling at its platforms.
        assertTrue(one.lineKeys.isNotEmpty())
        assertTrue(two.lineKeys.isNotEmpty())
        // A stop with a single platform offers no choice.
        assertTrue(schedule.stationDirections("it:1:200", "it").isEmpty())
    }

    @Test fun reimportOfSameFeedIsSkippedAndNewFeedSwaps() = runTest {
        val zip = SyntheticGtfs.zip(context.cacheDir, "a")
        assertTrue(store.importFile(zip, emptyMap()))
        assertFalse(store.importFile(zip, emptyMap()))
        val firstName = store.activeName()
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, "b"), emptyMap()))
        assertTrue(store.activeName() != firstName)
        assertNotNull(schedule.trip("t4b", LocalDate.of(2026, 10, 2), "it"))
        assertNull(schedule.trip("t4a", LocalDate.of(2026, 10, 2), "it"))
    }

    @Test fun activatingANewScheduleKeepsTheOldOneOpenForRunningQueries() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, "a"), emptyMap()))
        val dir = File(context.filesDir, "schedule")
        fun databases() = dir.listFiles()!!.filter { it.name.startsWith("schedule-") && it.name.endsWith(".db") }
        store.withDatabase { old ->
            // A query is running on the old schedule while the new one is activated.
            assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, "b"), emptyMap()))
            assertNotNull(old.schedule().trip("t4a"))
            assertEquals(2, databases().size)
        }
        assertEquals(1, databases().size)
        assertNotNull(schedule.trip("t4b", LocalDate.of(2026, 10, 2), "it"))
    }

    @Test fun sameFeedIsImportedAgainAfterAnImporterChange() = runTest {
        val zip = SyntheticGtfs.zip(context.cacheDir, "a")
        assertTrue(store.importFile(zip, emptyMap()))
        assertEquals(GtfsImporter.VERSION, store.loadInfo()!!.importerVersion)
        // A database built by an older importer (or before versions were recorded) is rebuilt from the same feed.
        store.withDatabase { it.openHelper.writableDatabase.execSQL("DELETE FROM meta WHERE `key` = 'importerVersion'") }
        assertEquals(0, store.loadInfo()!!.importerVersion)
        assertTrue(store.importFile(zip, emptyMap()))
        assertEquals(GtfsImporter.VERSION, store.loadInfo()!!.importerVersion)
        assertFalse(store.importFile(zip, emptyMap()))
    }

    @Test fun brokenFeedKeepsWorkingSchedule() = runTest {
        assertTrue(store.importFile(SyntheticGtfs.zip(context.cacheDir, "a"), emptyMap()))
        val active = store.activeName()
        try {
            store.importFile(SyntheticGtfs.zip(context.cacheDir, "c", brokenStopTimes = true), emptyMap())
            fail("Broken feed must be rejected")
        } catch (e: GtfsValidationException) {
            assertTrue(e.message!!.contains("Broken"))
        }
        assertEquals(active, store.activeName())
        assertNotNull(schedule.trip("t1", LocalDate.of(2026, 10, 2), "it"))
        val files = File(context.filesDir, "schedule").listFiles()!!.filter { it.name.startsWith("schedule-") && it.name.endsWith(".db") }
        assertEquals(1, files.size)
    }

    @Test fun noScheduleFallsBackToNetworkBoard() = runTest {
        val network = object : DepartureBoardDataSource {
            override suspend fun departures(stopGlobalId: String, at: Instant, arrivals: Boolean, language: String, limit: Int) =
                EfaXml.departures(fixture("efa_dm.xml"), at)
        }
        val realtime = RealtimeRepository(object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = throw java.io.IOException() }, FakeUserDao())
        val repo = DepartureRepository(schedule, network, realtime)
        val (list, source) = repo.load("it:22021:468", false, Instant.parse("2026-10-04T18:00:00Z"), "de")
        assertEquals(BoardSource.NETWORK, source)
        assertEquals(15, list.size)
        val board = repo.merge(list, source, realtime.snapshot.value, emptyList(), false, Instant.parse("2026-10-04T18:00:00Z"))
        assertEquals(Freshness.LIVE, board.realtime)
    }

    @Test fun tripOpenedWithoutReferenceFindsItOnThePlannerBoard() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val date = LocalDate.of(2026, 10, 4)
        val train = schedule.trip("t3", date, "it")!!
        val asked = mutableListOf<Pair<String, Boolean>>()
        // The planner names the train "R 1834" towards "Brixen": only the train fallback matches it.
        var planner = listOf(Departure("efa", "it:1:100", 0, "", "R 1834", TransportMode.TRAIN, "Brixen Bressanone", at("2026-10-04", "09:00"), predicted = at("2026-10-04", "09:04"), liveRef = "ref-t3"))
        val board = object : DepartureBoardDataSource {
            override suspend fun departures(stopGlobalId: String, at: Instant, arrivals: Boolean, language: String, limit: Int): List<Departure> {
                asked += stopGlobalId to arrivals
                return planner
            }
        }
        val realtime = RealtimeRepository(object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = throw java.io.IOException() }, FakeUserDao())
        val trips = TripRepository(schedule, realtime, board = board)

        // Before departure: the board of the first station, departures.
        assertEquals("ref-t3", trips.findLiveRef(train, "it", at("2026-10-04", "08:50")))
        assertEquals(train.stops.first().stop.stationKey to false, asked.last())
        // Under way, nothing left to depart: the arrivals board of the last station.
        planner = planner.map { it.copy(scheduled = at("2026-10-04", "09:30"), predicted = at("2026-10-04", "09:33")) }
        assertEquals("ref-t3", trips.findLiveRef(train, "it", at("2026-10-04", "09:10")))
        assertEquals(train.stops.last().stop.stationKey to true, asked.last())
        // Long over: nothing is asked.
        val calls = asked.size
        assertEquals("", trips.findLiveRef(train, "it", at("2026-10-04", "11:00")))
        assertEquals(calls, asked.size)
        // No live time on the planner's board: no reference.
        planner = planner.map { it.copy(predicted = null) }
        assertEquals("", trips.findLiveRef(train, "it", at("2026-10-04", "09:10")))
        // No board at all, or a failing one: no reference, no error.
        assertEquals("", TripRepository(schedule, realtime).findLiveRef(train, "it", at("2026-10-04", "08:50")))
        val failing = object : DepartureBoardDataSource {
            override suspend fun departures(stopGlobalId: String, at: Instant, arrivals: Boolean, language: String, limit: Int): List<Departure> = throw DataException(DataError.Offline)
        }
        assertEquals("", TripRepository(schedule, realtime, board = failing).findLiveRef(train, "it", at("2026-10-04", "08:50")))
    }

    @Test fun scheduledDeparturesMergeRealtimeAndAlerts() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val now = at("2026-10-02", "07:55")
        val list = schedule.scheduledDepartures(listOf("it:1:100"), now, at("2026-10-02", "12:00"), false, "it", 50)
        val source = object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = throw java.io.IOException() }
        val realtime = RealtimeRepository(source, FakeUserDao(), clock = { now })
        val repo = DepartureRepository(schedule, object : DepartureBoardDataSource { override suspend fun departures(stopGlobalId: String, at: Instant, arrivals: Boolean, language: String, limit: Int) = emptyList<Departure>() }, realtime) { now }

        // Without a realtime feed everything is scheduled.
        val scheduled = repo.merge(list, BoardSource.SCHEDULE, realtime.snapshot.value, emptyList(), false, now)
        assertEquals(Freshness.UNAVAILABLE, scheduled.realtime)
        assertTrue(scheduled.departures.all { it.predicted == null })

        val snapshot = realtime.snapshot.value.copy(
            updates = mapOf(
                "t1" to listOf(TripUpdate("t1", "r201", LocalDate.of(2026, 10, 2), now, ServiceState.NORMAL, listOf(StopUpdate("it:1:100:1:1", 1, null, null, 120, 120, ServiceState.NORMAL)))),
                "t4a" to listOf(TripUpdate("t4a", "r201", LocalDate.of(2026, 10, 2), now, ServiceState.CANCELLED, emptyList())),
            ),
            updatesFetchedAt = now,
        )
        val alert = ServiceAlert("a", mapOf("de" to "Umleitung"), emptyMap(), routes = setOf("r201"), observedAt = now)
        val board = repo.merge(list, BoardSource.SCHEDULE, snapshot, listOf(alert), false, now)
        assertEquals(Freshness.LIVE, board.realtime)
        assertEquals(120L, board.departures.first { it.tripId == "t1" }.delaySeconds)
        assertEquals(ServiceState.CANCELLED, board.departures.first { it.tripId == "t4a" }.state)
        assertTrue(board.departures.all { it.hasAlert })

        // Stale feed: predictions are not shown as live.
        val later = now.plusSeconds(600)
        val stale = repo.merge(list, BoardSource.SCHEDULE, snapshot, emptyList(), false, later)
        assertEquals(Freshness.STALE, stale.realtime)
        assertTrue(stale.departures.none { it.predicted != null })
    }

    @Test fun departureMonitorNamesPlatformsTheTimetableLeavesOut() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val now = at("2026-10-02", "07:55")
        // The timetable names the platform of neither t1 nor t4 here.
        val list = schedule.scheduledDepartures(listOf("it:1:100"), now, at("2026-10-02", "12:00"), false, "it", 50).map { it.copy(platform = "") }
        var planner = listOf(
            Departure("efa:201", "it:1:100", 0, "", "201", TransportMode.BUS, "Merano", at("2026-10-02", "08:00"), platform = "C", platformIds = listOf("IT:1:100:1:1"), tripLinked = false),
        )
        val board = object : DepartureBoardDataSource { override suspend fun departures(stopGlobalId: String, at: Instant, arrivals: Boolean, language: String, limit: Int) = planner }
        val realtime = RealtimeRepository(object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = throw java.io.IOException() }, FakeUserDao(), clock = { now })
        val repo = DepartureRepository(schedule, board, realtime) { now }
        fun platforms(live: LiveTimes) = repo.merge(list, BoardSource.SCHEDULE, realtime.snapshot.value, emptyList(), false, now, live = live).departures.associate { it.tripId to it.platform }

        // One call from a platform names it for every run there.
        val first = platforms(repo.liveOverlay("it:1:100", now, false, "it"))
        assertEquals("C", first["t1"])
        assertEquals("C", first["t4a"])
        // A later poll that brings nothing keeps the names.
        planner = emptyList()
        assertEquals(first, platforms(repo.liveOverlay("it:1:100", now, false, "it")))
    }

    @Test fun offlinePlaceSearchUsesSchedule() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val offlineGeocoder = object : org.southtyrol.transit.model.GeocodingLocationDataSource {
            override suspend fun search(query: String, language: String): List<Place> = throw DataException(DataError.Offline)
            override suspend fun reverse(point: Point, language: String): Place? = null
        }
        val (places, error) = PlacesRepository(offlineGeocoder, schedule).search("Bozen", "de")
        assertEquals(DataError.Offline, error)
        assertEquals(PlaceType.STOP, places.single().type)
        assertEquals("it:1:100", places.single().stopGlobalId)
    }

    @Test fun onlinePlaceSearchAddsScheduleStopsEfaLeftOut() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        // EFA "identifies" a single, different place and drops the station the timetable knows.
        val other = Place("66000999", "Bozen, Fernbushaltestelle", PlaceType.STOP, Point(46.5, 11.35), "Bozen", "it:22021:999")
        val identifying = object : org.southtyrol.transit.model.GeocodingLocationDataSource {
            override suspend fun search(query: String, language: String): List<Place> = listOf(other)
            override suspend fun reverse(point: Point, language: String): Place? = null
        }
        val (places, error) = PlacesRepository(identifying, schedule).search("Bozen", "de")
        assertNull(error)
        assertEquals(listOf("it:22021:999", "it:1:100"), places.map { it.stopGlobalId })

        // A station EFA already returned is not listed twice.
        val same = other.copy(id = "66000100", stopGlobalId = "it:1:100")
        val complete = object : org.southtyrol.transit.model.GeocodingLocationDataSource {
            override suspend fun search(query: String, language: String): List<Place> = listOf(same)
            override suspend fun reverse(point: Point, language: String): Place? = null
        }
        assertEquals(listOf(same), PlacesRepository(complete, schedule).search("Bozen", "de").first)
    }

    @Test fun mapAndPlannerListTheSameStopsUnderTheSameNames() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val point = Point(46.65, 11.15)
        val local = schedule.searchStops("Bozen", "de")
        val station = local.single()
        val online = listOf(
            // Only EFA knows this one, under a name of the app's language.
            Place("66000301", "Bahnhof Meran Untermais", PlaceType.STOP, point, "Meran", "it:22021:301"),
            Place("streetID:1::2:-1:Bozner Strasse", "Bozner Strasse", PlaceType.STREET, point),
        )
        val places = PlacesRepository.merged(online, local, schedule, "de")
        assertEquals(listOf("Bahnhof Meran Untermais", "Bozner Strasse", station.name), places.map { it.name })

        val stops = StopSearchRepository.stopsOf(places, local)
        assertEquals(places.filter { it.type == PlaceType.STOP }.map { it.name }, stops.map { it.name })
        assertEquals(listOf("it:22021:301", station.stationKey), stops.map { it.stationKey })
    }

    @Test fun stopNamesFromTheOtherLanguageGiveWayToTheTimetable() = runTest {
        store.importFile(SyntheticGtfs.zip(context.cacheDir), emptyMap())
        val local = schedule.searchStops("Bozen", "de")
        val station = local.single()
        val inApp = Place("1", "Bahnhof Bozen", PlaceType.STOP, station.point, "Bozen", station.stationKey)
        assertEquals("Bahnhof Bozen", PlacesRepository.merged(listOf(inApp), local, schedule, "de").single().name)

        val other = inApp.copy(name = "Stazione di Bolzano", nameInOtherLanguage = true)
        assertEquals(station.name, PlacesRepository.merged(listOf(other), local, schedule, "de").single().name)
        // Also when the timetable's own search did not match the query.
        assertEquals(station.name, PlacesRepository.merged(listOf(other), emptyList(), schedule, "de").single().name)
        // Not a timetable station: EFA's name is all there is.
        val foreign = other.copy(stopGlobalId = "at:47:1")
        assertEquals("Stazione di Bolzano", PlacesRepository.merged(listOf(foreign), local, schedule, "de").first().name)
    }

    @Test fun cachedAlertsSurviveRestartAsStale() = runTest {
        val user = FakeUserDao()
        val now = Instant.parse("2026-10-04T18:00:00Z")
        val rtSource = object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = fixture("service_alerts.pb") }
        val efa = object : org.southtyrol.transit.model.AlertDataSource { override suspend fun alerts(language: String) = EfaXml.alerts(fixture("efa_addinfo.xml"), now) }
        val online = AlertRepository(RealtimeRepository(rtSource, user) { now }, efa, user) { now }
        online.refresh("de")
        val live = online.state.first()
        assertEquals(Freshness.LIVE, live.freshness)
        assertTrue(live.alerts.any { it.source == AlertSource.EFA })
        assertTrue(live.alerts.any { it.source == AlertSource.GTFS_RT })

        // Next day, offline: the cached alerts are shown but marked stale.
        val tomorrow = now.plusSeconds(86_400)
        val offlineRt = object : RealtimeTransitDataSource { override suspend fun fetch(feed: RealtimeFeed) = throw java.io.IOException() }
        val offlineEfa = object : org.southtyrol.transit.model.AlertDataSource { override suspend fun alerts(language: String) = throw DataException(DataError.Offline) }
        val offline = AlertRepository(RealtimeRepository(offlineRt, user) { tomorrow }, offlineEfa, user) { tomorrow }
        offline.refresh("de")
        val state = offline.state.first()
        assertEquals(Freshness.STALE, state.freshness)
        assertTrue(state.alerts.isNotEmpty())
        assertNotNull(state.error)
    }

    @Test fun savedAndRecentItems() = runTest {
        val user = FakeUserDao()
        val saved = SavedRepository(user)
        val place = Place("66000468", "Bozen, Bahnhof", PlaceType.STOP, Point(46.49, 11.35), "Bozen", "it:22021:468")
        saved.savePlace(SavedRepository.HOME, "Home", place)
        assertEquals(place, saved.saved.first().single().place)
        saved.addRecentJourney(place, place.copy(id = "2", name = "Meran"))
        assertEquals("Meran", saved.recentJourneys().first().single().route!!.second.name)
        saved.remove(SavedKind.PLACE, SavedRepository.HOME)
        assertTrue(saved.saved.first().isEmpty())
        assertEquals(GtfsTime.dateKey(LocalDate.of(2026, 10, 4)), 20261004)
    }
}
