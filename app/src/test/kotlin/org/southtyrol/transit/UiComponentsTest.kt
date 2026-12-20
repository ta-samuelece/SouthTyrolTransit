package org.southtyrol.transit

import android.content.Context
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.southtyrol.transit.data.Codec
import org.southtyrol.transit.data.JourneyRequest
import org.southtyrol.transit.data.NameLanguage
import org.southtyrol.transit.design.ErrorState
import org.southtyrol.transit.design.MessageState
import org.southtyrol.transit.design.TransitTheme
import org.southtyrol.transit.feature.alerts.findOpenedAlert
import org.southtyrol.transit.feature.common.AlertCard
import org.southtyrol.transit.feature.common.AlertSheet
import org.southtyrol.transit.feature.common.DepartureRow
import org.southtyrol.transit.feature.common.searchPending
import org.southtyrol.transit.feature.stop.boardTitle
import org.southtyrol.transit.feature.trip.TripNoticesCard
import org.southtyrol.transit.feature.journey.JourneyCard
import org.southtyrol.transit.data.UserSettings
import org.southtyrol.transit.feature.map.MapLayersSheet
import org.southtyrol.transit.feature.onboarding.OnboardingContent
import org.southtyrol.transit.feature.onboarding.OnboardingStep
import org.southtyrol.transit.feature.planner.RequestCodec
import org.southtyrol.transit.model.DataError
import org.southtyrol.transit.model.Departure
import org.southtyrol.transit.model.FareInformation
import org.southtyrol.transit.model.FareKind
import org.southtyrol.transit.model.FareTicket
import org.southtyrol.transit.model.Freshness
import org.southtyrol.transit.model.Journey
import org.southtyrol.transit.model.Leg
import org.southtyrol.transit.model.Place
import org.southtyrol.transit.model.PlaceType
import org.southtyrol.transit.model.Point
import org.southtyrol.transit.model.RoutePreference
import org.southtyrol.transit.model.SearchOptions
import org.southtyrol.transit.model.ServiceAlert
import org.southtyrol.transit.model.ServiceState
import org.southtyrol.transit.model.TransitZone
import org.southtyrol.transit.model.TransportMode
import java.math.BigDecimal
import java.time.Instant
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class UiComponentsTest {
    @get:Rule val compose = createComposeRule()

    private val now = Instant.now()
    private val bozen = Place("66000468", "Bozen, Bahnhof", PlaceType.STOP, Point(46.4966, 11.3584), "Bozen", "it:22021:468")
    private val meran = Place("66000221", "Meran, Therme", PlaceType.STOP, Point(46.6705, 11.1585), "Meran", "it:22021:221")

    @Test fun journeySearchRequestSurvivesNavigation() {
        val at = ZonedDateTime.of(2026, 10, 5, 8, 15, 0, 0, TransitZone)
        val request = JourneyRequest(bozen, meran, SearchOptions(at = at, arriveBy = true, preference = RoutePreference.FASTEST, excludedModes = setOf(TransportMode.CABLE_CAR), wheelchair = true, maxWalkMinutes = 30))
        val decoded = RequestCodec.decode(RequestCodec.encode(request, leaveNow = false))!!
        assertEquals(request.from, decoded.from)
        assertEquals(request.to, decoded.to)
        assertEquals(at.toInstant(), decoded.options.at.toInstant())
        assertTrue(decoded.options.arriveBy && decoded.options.wheelchair)
        assertEquals(RoutePreference.FASTEST, decoded.options.preference)
        assertEquals(30, decoded.options.maxWalkMinutes)
        assertEquals(setOf(TransportMode.CABLE_CAR), decoded.options.excludedModes)
        // "Leave now" requests are re-evaluated at decode time.
        val later = Instant.parse("2026-10-06T10:00:00Z")
        assertEquals(later, RequestCodec.decode(RequestCodec.encode(request, leaveNow = true), later)!!.options.at.toInstant())
    }

    @Test fun journeyResultCardShowsSummaryAndSelects() {
        val dep = now.plusSeconds(600)
        val journey = Journey(
            "j1",
            listOf(
                Leg(TransportMode.TRAIN, "R", "Meran", bozen, meran, dep, dep.plusSeconds(2400), predictedDeparture = dep.plusSeconds(300), predictedArrival = dep.plusSeconds(2700), realtime = true),
            ),
            changes = 0,
            fare = FareInformation(listOf(FareTicket("STANDARD", FareKind.SINGLE, BigDecimal("7.00"), "EUR")), "EFA"),
        )
        var selected: String? = null
        compose.setContent { TransitTheme(dynamicColor = false) { JourneyCard(journey, selected = false, onClick = { selected = journey.id }) } }
        compose.onNodeWithText("0 changes").assertIsDisplayed()
        compose.onNodeWithText("€ 7.00").assertIsDisplayed()
        compose.onNodeWithText("Up to 5 min late").assertIsDisplayed()
        compose.onNodeWithContentDescription("Departs", substring = true).performClick()
        assertEquals("j1", selected)
    }

    @Test fun journeyCardDurationMovesBelowTimesWhenTheyFillTheRow() {
        val dep = now.plusSeconds(600)
        val journey = Journey("j1", listOf(Leg(TransportMode.BUS, "201", "Meran", bozen, meran, dep, dep.plusSeconds(3720))), changes = 0)
        // Robolectric's stand-in font draws about 1 px per character, so the row only fills on a card this narrow.
        compose.setContent { TransitTheme(dynamicColor = false) { JourneyCard(journey, selected = false, onClick = {}, modifier = Modifier.width(66.dp)) } }
        val duration = compose.onNodeWithText("1 h 02 min", useUnmergedTree = true).fetchSemanticsNode()
        val time = compose.onAllNodesWithText(":", substring = true, useUnmergedTree = true)[0].fetchSemanticsNode()
        assertTrue("duration should sit below the times", duration.boundsInRoot.top >= time.boundsInRoot.bottom)
        val layouts = mutableListOf<TextLayoutResult>()
        duration.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        assertEquals(1, layouts.single().lineCount)
    }

    @Test fun journeyCardDurationStaysBesideTimesWhenThereIsRoom() {
        val dep = now.plusSeconds(600)
        val journey = Journey("j1", listOf(Leg(TransportMode.BUS, "201", "Meran", bozen, meran, dep, dep.plusSeconds(3720))), changes = 0)
        compose.setContent { TransitTheme(dynamicColor = false) { JourneyCard(journey, selected = false, onClick = {}, modifier = Modifier.width(600.dp)) } }
        val duration = compose.onNodeWithText("1 h 02 min", useUnmergedTree = true).fetchSemanticsNode()
        val time = compose.onAllNodesWithText(":", substring = true, useUnmergedTree = true)[0].fetchSemanticsNode()
        assertTrue("duration should share the times' row", duration.boundsInRoot.top < time.boundsInRoot.bottom)
    }

    @Test fun searchIsPendingFromTheKeystroke() {
        assertTrue(searchPending(loading = false, old = "bo", new = "boz"))
        assertTrue("a running search stays pending", searchPending(loading = true, old = "boz", new = "boz "))
        assertFalse("spaces start no search", searchPending(loading = false, old = "boz", new = "boz "))
        assertFalse("too short to search", searchPending(loading = true, old = "bo", new = "b"))
        assertTrue("a query restored on start is not searched yet", searchPending(loading = false, old = "", new = "boz"))
    }

    @Test fun boardKeepsTheNameItWasOpenedWith() {
        assertEquals("Bahnhof Meran Untermais", boardTitle("Bahnhof Meran Untermais", "Merano, Stazione di Merano Maia Bassa", NameLanguage.APP))
        assertEquals("Merano, Stazione di Merano Maia Bassa", boardTitle("", "Merano, Stazione di Merano Maia Bassa", NameLanguage.APP))
        assertEquals("", boardTitle("", null, NameLanguage.APP))
    }

    @Test fun boardTakesTheTimetableNameInAChosenNamesLanguage() {
        assertEquals("Merano, Stazione di Merano Maia Bassa", boardTitle("Bahnhof Meran Untermais", "Merano, Stazione di Merano Maia Bassa", NameLanguage.ITALIAN))
        assertEquals("Bozen, Bahnhof Bozen", boardTitle("Bolzano, Stazione di Bolzano", "Bozen, Bahnhof Bozen", NameLanguage.GERMAN))
        // Not in the timetable: the name it was opened with stays.
        assertEquals("Bozen, Bahnhof Bozen", boardTitle("Bozen, Bahnhof Bozen", null, NameLanguage.ITALIAN))
        assertEquals("", boardTitle("", null, NameLanguage.GERMAN))
    }

    @Test fun stopDepartureShowsCountdownDelayAndOpensTrip() {
        val departure = Departure("t1", "it:22021:468:1:1", 3, "r", "201", TransportMode.BUS, "Meran", now.plusSeconds(180), predicted = now.plusSeconds(420), freshness = Freshness.LIVE, platform = "D", hasAlert = true)
        var opened = false
        compose.setContent { TransitTheme(dynamicColor = false) { DepartureRow(departure, now, 0, 1, onClick = { opened = true }) } }
        compose.onNodeWithText("Meran").assertIsDisplayed()
        compose.onNodeWithText("7 min").assertIsDisplayed()
        compose.onNodeWithText("Platform D").assertIsDisplayed()
        compose.onNodeWithContentDescription("4 minutes late", substring = true).performClick()
        assertTrue(opened)
    }

    @Test fun cancelledDepartureIsLabelledNotOnlyColoured() {
        val departure = Departure("t2", "s", 1, "r", "110", TransportMode.BUS, "Bronzolo", now.plusSeconds(300), state = ServiceState.CANCELLED, freshness = Freshness.LIVE)
        compose.setContent { TransitTheme(dynamicColor = false) { DepartureRow(departure, now, 0, 1, onClick = null) } }
        compose.onNodeWithContentDescription("Cancelled", substring = true).assertIsDisplayed()
    }

    @Test fun alertsExpandAndSwitchLanguage() {
        val alert = ServiceAlert(
            "a1", mapOf("de" to "Baustelle Linie 201", "it" to "Cantiere linea 201", "en" to "Construction line 201"),
            mapOf("de" to "Umleitung über Gries", "it" to "Deviazione via Gries", "en" to "Diversion via Gries"),
            lineNames = setOf("201"), periods = listOf(now.minusSeconds(3600) to now.plusSeconds(86_400)), observedAt = now, effect = "DETOUR",
        )
        compose.setContent { TransitTheme(dynamicColor = false) { AlertCard(alert, "en", now) } }
        compose.onNodeWithText("Construction line 201").assertIsDisplayed()
        compose.onNodeWithText("Construction line 201").performClick()
        compose.onNodeWithText("Diversion via Gries").assertIsDisplayed()
        compose.onNodeWithText("DE").performClick()
        compose.onNodeWithText("Umleitung über Gries").assertIsDisplayed()
    }

    @Test fun alertSheetOpensExpandedSwitchesLanguageAndHandlesLineTap() {
        val alert = ServiceAlert(
            "a1", mapOf("de" to "Baustelle Linie 201", "en" to "Construction line 201"),
            mapOf("de" to "Umleitung über Gries", "en" to "Diversion via Gries"),
            lineNames = setOf("201"), periods = listOf(now.minusSeconds(3600) to now.plusSeconds(86_400)), observedAt = now, effect = "DETOUR",
        )
        var tappedLine: String? = null
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                AlertSheet(listOf(alert), "en", now, onDismiss = {}, onLine = { tappedLine = it })
            }
        }
        compose.onNodeWithText("Construction line 201").assertIsDisplayed()
        compose.onNodeWithText("Diversion via Gries").assertIsDisplayed()
        compose.onNodeWithText("DE").performClick()
        compose.onNodeWithText("Umleitung über Gries").assertIsDisplayed()
        compose.onNodeWithText("201", useUnmergedTree = true).performClick()
        assertEquals("201", tappedLine)
    }

    @Test fun alertSheetShowsEmptyContentWhenNoAlerts() {
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                AlertSheet(emptyList(), "en", now, onDismiss = {}, empty = { Text("Unavailable") })
            }
        }
        compose.onNodeWithText("Unavailable").assertIsDisplayed()
    }

    @Test fun findOpenedAlertMatchesPrimaryOrAliasAndFallsBackToSnapshot() {
        val livePrimary = ServiceAlert("a1", mapOf("en" to "Live primary"), emptyMap(), observedAt = now)
        val liveMerged = ServiceAlert("a2", mapOf("en" to "Live merged"), emptyMap(), observedAt = now, aliases = setOf("legacy:9"))
        val snapshot = ServiceAlert("legacy:9", mapOf("en" to "Snapshot"), emptyMap(), observedAt = now)
        assertEquals(livePrimary, findOpenedAlert(listOf(livePrimary, liveMerged), setOf("a1"), snapshot))
        assertEquals(liveMerged, findOpenedAlert(listOf(livePrimary, liveMerged), setOf("legacy:9"), snapshot))
        assertEquals(snapshot, findOpenedAlert(listOf(livePrimary), setOf("legacy:9"), snapshot))
        assertNull(findOpenedAlert(listOf(livePrimary), setOf("missing"), null))
    }

    @Test fun openAlertIntentRoundTripsStripsTripsAndOmitsOversizedSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alert = ServiceAlert(
            id = "gtfs:1",
            headers = mapOf("en" to "Detour"),
            descriptions = mapOf("en" to "Via Gries"),
            trips = setOf("trip-1", "trip-2"),
            lineNames = setOf("201"),
            observedAt = Instant.ofEpochSecond(1_760_000_000),
            aliases = setOf("efa:7"),
        )
        val other = alert.copy(id = "gtfs:2")
        val intent = MainActivity.openAlertIntent(context, alert)
        val otherIntent = MainActivity.openAlertIntent(context, other)
        assertTrue(intent.data != otherIntent.data)

        val parsed = MainActivity.parseAlertIntent(intent)
        assertNotNull(parsed)
        assertEquals("gtfs:1", parsed!!.id)
        assertEquals(setOf("gtfs:1", "efa:7"), parsed.ids)
        val decoded = Codec.alert(parsed.snapshot!!)
        assertNotNull(decoded)
        assertTrue(decoded!!.trips.isEmpty())
        assertEquals("Detour", decoded.headers["en"])

        val huge = alert.copy(descriptions = mapOf("en" to "x".repeat(MainActivity.MAX_ALERT_SNAPSHOT_CHARS + 100)))
        val hugeParsed = MainActivity.parseAlertIntent(MainActivity.openAlertIntent(context, huge))
        assertNotNull(hugeParsed)
        assertEquals("gtfs:1", hugeParsed!!.id)
        assertNull(hugeParsed.snapshot)

        val badIntent = android.content.Intent(context, MainActivity::class.java)
            .putExtra("org.southtyrol.transit.ALERT_ID", "gtfs:1\nbad")
        assertNull(MainActivity.parseAlertIntent(badIntent))
    }

    @Test fun tripNoticesCollapseToTheCount() {
        val headline = "Construction line 201"
        val alert = ServiceAlert(
            "a1", mapOf("de" to headline, "it" to headline, "en" to headline), mapOf("en" to "Diversion via Gries"),
            lineNames = setOf("201"), periods = listOf(now.minusSeconds(3600) to now.plusSeconds(86_400)), observedAt = now, effect = "DETOUR",
        )
        compose.setContent { TransitTheme(dynamicColor = false) { TripNoticesCard(listOf(alert), now) } }
        compose.onNodeWithText("1 service notice").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText(headline).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("1 service notice").performClick()
        compose.onNodeWithText(headline).assertIsDisplayed()
    }

    @Test fun offlineStateExplainsAndRetries() {
        var retried = false
        compose.setContent { TransitTheme(dynamicColor = false) { ErrorState(DataError.Offline, onRetry = { retried = true }) } }
        compose.onNodeWithText("You are offline", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }

    @Test fun locationPermissionDeniedStateKeepsAppUsable() {
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                MessageState(
                    androidx.compose.ui.res.stringResource(R.string.location_denied),
                    androidx.compose.ui.res.stringResource(R.string.location_denied_hint),
                )
            }
        }
        compose.onNodeWithText("Location permission was not granted.").assertIsDisplayed()
        compose.onNodeWithText("search for stops by name", substring = true).assertIsDisplayed()
    }

    @Test fun onboardingFrameOffersBackAndSkip() {
        var skipped = false
        var back = false
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                OnboardingContent(OnboardingStep.LOCATION, onBack = { back = true }, onSkip = { skipped = true }) {
                    androidx.compose.material3.Text("Step body")
                }
            }
        }
        compose.onNodeWithText("Step body").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Skip").performClick()
        assertTrue(back && skipped)
    }

    @Test fun onboardingSummaryHasNoProgressOrSkip() {
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                OnboardingContent(OnboardingStep.DONE, onBack = {}, onSkip = {}) { androidx.compose.material3.Text("Summary") }
            }
        }
        compose.onNodeWithText("Summary").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertDoesNotExist()
    }

    @Test fun floatingNavPillShowsAllLabelsAndSwitchesTabs() {
        var selected = org.southtyrol.transit.ui.TopLevel.PLAN
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                var tab by remember { mutableStateOf(selected) }
                org.southtyrol.transit.ui.FloatingNavPill(selected = tab, onSelect = { tab = it; selected = it })
            }
        }
        compose.onNodeWithText("Plan").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Map").assertIsDisplayed().assertIsNotSelected()
        compose.onNodeWithText("Alerts").assertIsDisplayed().assertIsNotSelected()

        compose.onNodeWithText("Map").performClick()
        compose.waitForIdle()
        assertEquals(org.southtyrol.transit.ui.TopLevel.MAP, selected)
        compose.onNodeWithText("Plan").assertIsDisplayed().assertIsNotSelected()
        compose.onNodeWithText("Map").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Alerts").assertIsDisplayed().assertIsNotSelected()
    }

    @Test fun mapLayersSheetTogglesStopLabelsAndDisablesThemWithoutStops() {
        var toggledTo: Boolean? = null
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                MapLayersSheet(
                    prefs = UserSettings(showStops = true, showStopLabels = true),
                    hidden = emptySet(),
                    onMapBase = {},
                    onStops = {},
                    onStopLabels = { toggledTo = it },
                    onVehicles = {},
                    onLayer = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Stop labels").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(false, toggledTo)
    }

    @Test fun mapLayersSheetDisablesStopLabelsWhenStopsAreOff() {
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                MapLayersSheet(
                    prefs = UserSettings(showStops = false, showStopLabels = true),
                    hidden = emptySet(),
                    onMapBase = {},
                    onStops = {},
                    onStopLabels = {},
                    onVehicles = {},
                    onLayer = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("Stop labels").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
    }

    @Test fun flyoutBlurTokensToggleTranslucentSurfaceAndWindowRadii() {
        val base = androidx.compose.ui.graphics.Color(0xFFE3EAE7)
        val blurredColor = org.southtyrol.transit.design.flyoutContainerColor(base, blurred = true)
        assertEquals(base.copy(alpha = org.southtyrol.transit.design.FlyoutBlur.SurfaceAlpha), blurredColor)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.SurfaceAlpha, blurredColor.alpha, 0.005f)
        assertEquals(base, org.southtyrol.transit.design.flyoutContainerColor(base, blurred = false))

        val shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
        val blurredDialog = org.southtyrol.transit.design.flyoutDialogProperties(windowShape = shape, usePlatformDefaultWidth = false, blurred = true)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.BackdropRadius, blurredDialog.blurBehindRadius)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.SurfaceBlurRadius, blurredDialog.backgroundBlurRadius)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.ScrimAlpha, blurredDialog.scrimAlpha, 0.001f)
        assertEquals(shape, blurredDialog.windowShape)
        assertFalse(blurredDialog.usePlatformDefaultWidth)

        val fallbackDialog = org.southtyrol.transit.design.flyoutDialogProperties(windowShape = shape, blurred = false)
        assertEquals(0.dp, fallbackDialog.blurBehindRadius)
        assertEquals(0.dp, fallbackDialog.backgroundBlurRadius)
        assertTrue(fallbackDialog.scrimAlpha.isNaN())
        assertEquals(null, fallbackDialog.windowShape)

        val blurredPopup = org.southtyrol.transit.design.flyoutPopupProperties(blurred = true)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.BackdropRadius, blurredPopup.blurBehindRadius)
        assertEquals(org.southtyrol.transit.design.FlyoutBlur.PopupScrimAlpha, blurredPopup.scrimAlpha, 0.001f)

        val fallbackPopup = org.southtyrol.transit.design.flyoutPopupProperties(blurred = false)
        assertEquals(0.dp, fallbackPopup.blurBehindRadius)
        assertTrue(fallbackPopup.scrimAlpha.isNaN())
    }

    @Test fun flyoutInnerColorSchemeMakesOnlySurfaceContainersTranslucent() {
        val scheme = androidx.compose.material3.lightColorScheme()
        val inner = org.southtyrol.transit.design.flyoutInnerColorScheme(scheme)
        val alpha = org.southtyrol.transit.design.FlyoutBlur.InnerSurfaceAlpha
        listOf(
            scheme.surfaceContainerLowest to inner.surfaceContainerLowest,
            scheme.surfaceContainerLow to inner.surfaceContainerLow,
            scheme.surfaceContainer to inner.surfaceContainer,
            scheme.surfaceContainerHigh to inner.surfaceContainerHigh,
            scheme.surfaceContainerHighest to inner.surfaceContainerHighest,
        ).forEach { (opaque, translucent) -> assertEquals(opaque.copy(alpha = alpha), translucent) }
        assertEquals(scheme.primary, inner.primary)
        assertEquals(scheme.surface, inner.surface)
        assertEquals(scheme.secondaryContainer, inner.secondaryContainer)
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun transitModalBottomSheetRendersContent() {
        compose.setContent {
            TransitTheme(dynamicColor = false) {
                org.southtyrol.transit.design.TransitModalBottomSheet(onDismissRequest = {}) {
                    androidx.compose.material3.Text("Sheet content")
                }
            }
        }
        compose.onNodeWithText("Sheet content").assertIsDisplayed()
    }
}
