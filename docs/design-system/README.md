South Tyrol Transit is a calm, data-first Material 3 Expressive system for an unofficial public-transport app in South Tyrol / Alto Adige. It exists to answer one question fast - when does my bus or train leave, and is that time live? - and every rule below serves that.

## Principles

- **The number is the hero.** A countdown ("3 min") is the biggest thing on a board, set in `time-large` (rows) or `time-display` (the hero), with tabular figures so it never jitters.
- **Live is earned, and said.** A time is drawn in `status-live` with the live glyph only when a realtime prediction backs it. A scheduled time stays `on-surface` and the freshness pill says "Scheduled". Never imply realtime that is not there.
- **Never colour alone.** Delays carry text ("+4", "On time"), statuses carry a word and an icon, and line badges differ by shape per mode as well as colour.
- **Quiet by default.** One hero per screen; emphasis is the muted `secondary-container`, never a bright primary container. Users asked for calmer boards, and the system was toned down to match.
- **Times are local to the network.** Every clock time is Europe/Rome, whatever the device zone.

## Content

- Plain, short sentences in the second person where needed: "You are offline. Downloaded timetables stay available." Say what happened and what still works.
- Sentence case everywhere: "Next departure", "Later departures", "Live data unavailable". No exclamation marks, no emoji.
- Compact time vocabulary: "Now", "3 min", "14:05", "+4", "−1" (a real minus sign), "On time", "Cancelled", "Stop skipped", "Extra service", "Not current". Ages read "Updated 20 s ago"; compact pills "Live · 16 s".
- Distances: under 1 km to the nearest 10 m ("350 m"), then one decimal ("27.4 km"), whole kilometres from 100 km ("112 km"); German and Italian use a decimal comma ("27,4 km"). On a trip they count from the run's first stop.
- Car park forecasts speak in free spaces, rounded to tens from 50: "Filling up: about 190 free by 13:00", "Getting emptier: about 180 free by 14:00", "About as now for the next hours", "Likely full from about 12:00"; a tapped half hour reads "13:00: about 190 free" over "Likely between 160 and 250 free".
- Charging stations: "24 of 32 points free", "3 free" over "of 4", "1 out of order", "cable attached", "socket, bring your cable". Their time reads "Status as of 16:00", never "Live": operators report a status only when it changes. No prices are published.
- Bike boxes: "7 of 18 boxes free", "Full · 0 of 30 places free" for a shared depot, "Out of service right now."; facilities as pills ("Covered", "Video surveillance", "Booking required"); a full site names the nearest one with space: "Nearest bike boxes with space: Brixen, Individual boxes, 3 free, 150 m away." with "Show on map".
- E-bike sharing: "2 e-bikes to rent", "Free docks" over "To return an e-bike"; a closed station reads "Out of service right now." It is sharing, never "charging": the docks charge the shared bikes.
- Map sheets never end with a source line ("Data: ..."): sources are credited in the map's attribution and on the About screen.
- Train numbers are shown as the feed gives them ("R 1834"), never derived from the line.
- Bikes: "Bikes allowed" and "No bikes"; nothing at all when the timetable does not say. When the user travels with a bike and a leg's rule is unknown, say so and what to do: "The timetable does not say whether bus 1 takes bikes. Check before you travel."
- Place names are shown as the feed gives them, often bilingual: "Bozen/Bolzano", "Meran/Merano". The "Stop names" setting ("Same as app", German, Italian) picks their language apart from the app's; it reaches every stop, line, trip and saved-stop name, while alerts and every other string stay in the app language. A German destination comes from the stop names where it can be worked out; otherwise it stays Italian rather than half translated.
- Ropeways have no line number, so their badge shows a short name: the feed name without "Seilbahn", "Funivia" and the like or a leading article ("Rittner Seilbahn" reads "Rittner", "Funivia del Renon" reads "Renon"); the icon alone when nothing short is left. TalkBack keeps the full name.
- Saved places: Home and Work, then your own places, each with a short name (up to 30 characters, "Short names fit best") and one of twelve icons. A tap on a place card finds connections from your location; a long press offers "Arrive here" and "Start from here". Saving over Home or Work warns first: "This replaces your current Home, Via Roma 5."
- The run before you board, above the boarding stop of a plan's leg: "Bus 211 is 3 stops away", "Bus 211 is about 3 stops away" when estimated, "Bus 211 is on its way to your stop", "Bus 211 is at your stop"; before the run starts "Starts at Bozen/Bolzano at 14:05" over "4 stops before you board". The line under it says where the time comes from: "Live · left Kardaun 14:02", "Live · at Kardaun", "Estimated from the timetable", "Position not current", "Trains report no position". The boarding stop's note reads "You board here".
- A ride followed from a stop's board counts down to that stop: "At Kardaun in 4 min" in the notification until the bus leaves it, and the stop's row on the trip timeline is highlighted ("Your stop" for TalkBack).
- The trip screen says only what a rider needs: the line badge and destination as its heading, "Bikes allowed" or "No bikes" when the timetable says, "Cancelled", then the stops. No date, operator, train number, run length or vehicle-position line; an estimated position shows only as the dimmed vehicle. Its service notices collapse to one slim row, "2 service notices".
- A planner leg's notice opens its full alert in a sheet, expanded; when only the line can be matched the sheet is headed "Alerts for line 211", and with nothing known it repeats the notice over "The full alert isn't available right now."
- The following strip says the next thing to do in one line: "Leaves from Waltherplatz", "Get off at Meran/Merano", "Change at Bozen/Bolzano", "Walk to Waltherplatz · 201"; for a single ride "Next: Kardaun · estimated", "At Kardaun", "Last seen near Kardaun", "Reached Meran/Merano". Off plan it ends with "Find another way".
- Every string exists in English, German and Italian; Ladin is partial and falls back to German. Leave room: German runs about a third longer.
- TalkBack gets full sentences: "Bus line 201", "4 minutes late", "Live, updated 20 seconds ago".

## Colour

The palette is an alpine teal primary, a warm stone secondary and a sun-amber tertiary, generated from Material tonal palettes and checked for WCAG AA on every on/container pair. Three themes share one set of roles: **Light**, **Dark**, and **Pure black** (Dark with `background`, `surface`, `surface-dim` and `surface-container-lowest` set to black; raised containers keep their tones so cards still stand apart). Users may switch to wallpaper colours on Android 12+; the roles stay the same.

- Pages on `surface`; grouped lists and cards on `surface-container`; pills and toggles that sit on a container on `surface-container-highest`.
- Primary text `on-surface`, secondary text `on-surface-variant`; both pass 4.5:1 on every surface in every theme. Section headers in `primary`.
- Emphasis is `secondary-container` with `on-secondary-container`: the hero, info banners, tonal buttons, selected toggles. `primary-container` is an alias of it on purpose; ask for `secondary-container` in new work.
- Banners: info `secondary-container`, warning `tertiary-container`, error `error-container`.
- Status: `status-live` / `status-on-time` (green), `status-delayed` (amber-brown), `status-early` (blue, so early is never mistaken for on time), `status-cancelled` (red), `status-stale` (grey). `status-stale` is for icons only: as small text on `surface-container-highest` it reaches only 3.5:1 (light) and 3.9:1 (dark).
- The following strip is dark in every theme: `journey-strip` with `on-journey-strip`, and the dark theme's status colours as `strip-live`, `strip-delayed` and `strip-stale`; `error` with `on-error` when the journey is off plan or the run is cancelled.
- Line identity: `mode-*` fills with `on-mode-*` text, the same in every theme. A GTFS route colour from the feed replaces the mode colour; its text colour is kept only if it reaches 4.5:1, otherwise black or white.
- Map points: `mobility-parking`, `mobility-bike-sharing`, `mobility-car-sharing`, `mobility-charging` and `mobility-bike-parking` fill their tiles with `on-mobility` icons, the same in every theme. E-bike sharing shares `mobility-charging` and is told apart by its icon; bike boxes are darker than bike sharing, so the two differ in lightness as well as hue. `on-mobility` (white) also rings every marker so it stands off both map styles. `mobility-badge` with `on-mobility-badge` is the corner badge of a charging station with fast charging.

## Type

Roboto (the Android system face) on the Material 3 baseline scale, plus four time styles.

- Countdowns: `time-display` (48/52 SemiBold, -1 tracking) for the hero, `time-hero` (34/40), `time-large` (26/32) on rows, `time-medium` (18/24) in compact views. Always tabular figures.
- Display, headline and label styles also use tabular figures, so any number in a label lines up.
- Destinations: `title-medium` Medium on rows, `title-large` Medium in the hero. Line names: `label-large` Bold. Pills and secondary times: `label-medium` (SemiBold in pills). Section headers: `title-small` in `primary`. Body copy: `body-medium`.

## Space, shape and progress

- Spacing follows the code exactly, mostly on a 4px rhythm with a few component-specific steps: `space-16` screen gutter and card padding, `space-8` between items in a row, `space-20` around the hero and above section headers, `space-24` below a screen's last item and below an open lip's content, `space-2` between items of a grouped list.
- **Grouped lists**: each item on its own `surface-container` segment, `radius-group` (20px) outside, `radius-inner` (4px) between, `space-2` apart. Every grouped list item uses this; the library's default segmented colours vanish in dark mode.
- **The hero**: `radius-hero` (28px) in `secondary-container`; joined to the list below, its bottom corners become `radius-inner`.
- Banners `radius-large`; pills, buttons and regional-bus badges `radius-full`.
- Expressive shapes (Material `MaterialShapes`) frame glyphs: Cookie9Sided for empty states, Square / Arch / Pill / Cookie4Sided for mode glyphs.
- **Progress along a run** is one convention everywhere: the travelled part of a line and passed stops are drawn at `opacity-passed` (0.35); departed connections at `opacity-departed` (0.7) with a label. Do not pick another alpha.
- **The run before you board** is drawn on a dashed rail (6px dashes, 5px gaps), like the map's approach line; from the boarding stop on the rail is solid. Earlier stops the vehicle has passed are dimmed the same way.
- **The vehicle on a stop timeline** is a 24px circle in the line colour with the white mode icon (85% when estimated from the times). On the collapsed "earlier stops" row an estimated or no longer current position is `status-stale` grey with the `history` icon, as on the map.
- **Distance along a run** is only "Next stop in 1.2 km", a note under the next stop, and only from a fresh GPS position: an estimate or a stale fix would claim a precision the app does not have. There is no progress bar and no "travelled · to go" line.
- No shadows, except on what floats over content: the place card menu's pills (3dp), the optional floating navigation pill (3dp), and the vehicle on a stop timeline (2dp). Everything else is separated by tone, not elevation.

## Components

- One of several options: `ConnectedToggleGroup`. Where room is short and the values are three or so, a `CycleButton`: name and current value in one button, each tap moves to the next (Plan's Prefer, Walking, Longest walk). Filter chips only for multi-select filters (map layers, "My stops and lines"). Plan's Prefer starts on "Fastest", as on STA's own planner.
- A departure time, on Plan and the stop board: `TimeButton`. Leaving now it is the clock icon alone in `secondary-container`, a square at `radius` 3/8 of its side (64px beside Find connections, 40px on the stop board, as tall as the toggle next to it). A chosen time widens it to that time in `primary`, so a set time is never missed, with a × at its end that goes back to now. Today's time reads alone ("14:30"), another day adds its short weekday ("Sat 14:30").
- A choice whose labels run long on a content screen (a stop's direction, the order of connections): `ChoiceButton`, one row button on `surface-container` with an icon in `primary`, the chosen value, ellipsised, and a chevron. It opens a bottom sheet that lists the options in full as a grouped list, the chosen one in `secondary-container` with a check. A direction reads as its main next stop with the second one under it ("and Piazza Verdi"), then the line badges of that side, or one "All lines" `InfoPill` on `surface-container-highest` when every line of the stop calls there. Never a segmented group whose labels cut down to the same first word, or one that scrolls sideways.
- A setting with many options or long labels (start tab, language, stop names, map type, search bar, "my position" button): a `ChoiceRow` that opens the same sheet as a flyout. A tap applies and closes; swiping it away or Back keeps the setting. No Cancel, and no setting opens a centred dialog.
- Wrapping rows of chips, pills or labels flow onto as many lines as they need (`FlexBox` in Compose), `space-8` apart both ways; text fields keep their own state, with a clear button where they search.
- The stop board's controls: Departures/Arrivals (only where arrivals differ) beside the time button, or alone across the first row when the stop also has directions, with the time button and the direction button below it. The wheelchair mark ends the first row.
- Data freshness: `FreshnessIndicator`, compact, in the top bar; inline only where there is no bar. One per screen.
- Paging in time: `PageButton`, never infinite scroll.
- Facts about a run (length, a leg's distance, "Bikes allowed", distance to the destination): `InfoPill`, with `BikeIndicator` for bikes. Statuses stay `StatusPill`.
- A car park's next hours: `ParkingForecastChart`, in the parking sheet only when a forecast issued within the last 90 minutes exists. Measured bars `outline`, now `primary`, forecast outlined with its likely range; words in free spaces.
- Counts in a mobility sheet (bike box places by socket, e-bikes to rent and free docks) use the same grouped-list row as `ChargingPointGroup`: a 44px `secondary-container` glyph, what is counted, "N free" over "of M". Rows that would only repeat the headline (a site with no socket places) are left out.
- A charging station's points: `ChargingPointGroup`, one row per connector type, power and cable, in a grouped list; facts about the station ("Fast charging", "Open 24/7", "RFID card") are `InfoPill`s, "Fast charging" first and led by the map's bolt badge.
- Saved places on the Plan screen: `PlaceCard`, one height for all, in a row that scrolls sideways edge to edge so the next card peeks out; `Add place` ends the row. Elsewhere a saved place leads its list row with the same round `PlaceGlyph`.
- The stops of a ride, in a plan's leg cards and the trip screen: `StopTimeline`.
- A journey or a single ride being followed, minimised on every other screen: `JourneyStrip`, under the navigation bar.
- An optional compact floating navigation bar pill (`Floating navigation bar` in Settings → Appearance, off by default): `surface-container-high` pill (`radius-full`, 1px `outline-variant` hairline at 45% opacity, 3dp shadow), `64px` tall, spanning the screen width with `space-16` side margins (matching the map's bottom search bar and locate button combined) and hovering `12px` above the gesture bar or above `JourneyStrip`. All three tab labels remain visible at all times, with a `secondary-container` pill wrapping the active item's filled icon and `label-medium` SemiBold label. Wide screens keep the adaptive navigation rail.
- Empty and error states: `MessageState` / `ErrorState`; transient conditions: `StatusBanner`.
- The top of Plan: `TopLip`, a `secondary-container` band with the title between the routing options (left) and Settings (right), the page below it as a `surface` sheet with `radius-hero` top corners. The title steps from "South Tyrol Transit" to "Where to?" as the view opens, and the routing options open inside the lip at their full height, pushing the sheet down; a touch or scroll on the sheet, or Back, closes it.
- The top of Alerts: `TopLip` again, with a fixed title, search on the left and Settings on the right. `AlertDashboard` stays in the lip: your saved lines and stops as toggle cards with counts, only for kinds with something saved, slimming to one line while the list scrolls. Search opens at the bottom of the lip and filters the list without closing.
- The top of the journey, following, stop and trip screens: `MapLip`, the map under the status bar with the back button and live pill on it, and the page below as a `surface` sheet with `radius-hero` corners and a drag handle. Tapping the map or the handle opens it live; scrolling the page covers it with a plain header that takes the page's title. The line page keeps a map card in its list.
- Settings is reached from the gear on the right of the Plan and Alerts lips and from the menu behind the app mark in the map's search bar, not a tab.
- Offering an app update: `UpdateSheet`, a bottom sheet with the version as the hero, highlight cards that scroll between it and the fixed buttons, and all changes one tap away. It stays open during a download; Android always asks before installing. The Google Play build has no updater: after a real update it shows the same sheet once, headed "App updated", with the bundled cards and only "Got it", and Settings' Updates group reads "Updates come through Google Play."
- Map markers: `MapMarker`. Shape tells the kind before colour does: stops are round dots, mobility points rounded squares, live vehicles a mode-icon circle with the line number in a tag of the mode's badge shape.

## Map

- **Stops** are white dots ringed in their mode's colour (`mode-bus` teal for buses), growing with zoom; saved stops are filled `map-stop-saved` amber. The mode is the highest one serving the stop: train, cable car or funicular, tram, city bus, bus. **Train and cable car stations** say so by shape as well as colour: a heavier 3.5px ring below zoom 15, then a `size-map-station` disc in the mode colour with the white mode icon (`train`, `gondola_lift`), ringed in `on-mobility` (3px `map-stop-saved` when saved). Without the offline timetable stops have no mode and keep a `mode-other` ring.
- **Service alerts** in force that name a stop put a `map-stop-alert` badge on its upper right edge: a 7px dot below zoom 15, a 13px badge with a white "!" from 15, ringed in `on-mobility`. Alerts that only name a line add no badge, or every stop of the line would carry one. The stop sheet and board say what the alert is.
- **Selected stops** get a 1.5px white gap and a 3px `on-surface` ring, like selected tiles and vehicles.
- **Mobility points** (parking, bike sharing, car sharing, EV charging, bike boxes, e-bike sharing) are `size-map-tile` squares at `radius-badge`, ringed in `on-mobility`. Where the feed gives a live number, a pill on the corner says how many bikes, cars, free spaces or free charging points there are; no pill means no live number, never zero. "0" is drawn in `on-surface-variant` rather than the kind's colour.
- **Charging stations** with a DC point of 50 kW or more carry the `bolt` badge on the corner opposite the pill; the badge alone is easy to miss, so the station sheet also says "Fast charging" in words. When every point is out of order the tile turns `status-stale` grey and has no pill. Like bike and car sharing, the layer is off by default.
- **Bike boxes** draw a bike inside a box (an outline with a heavier lid around `pedal_bike`); **e-bike sharing** draws `electric_bike`. Either turns `status-stale` grey without a pill when a current report says it is out of service. Both are off by default.
- **Layer switches** are grouped by how you travel - public transport, by car, by bike - in the map's layers sheet. A layer silent across the whole region for a week (bike sharing today) has no switch at all.
- **Live vehicles** are a `size-map-vehicle` circle on the reported position with the mode icon, plus a 24px tag with the line number (`label-large` Bold, at most six characters) in the mode's badge shape, and a heading arrow outside the circle. With a heading between 20° and 160° the tag moves to the left, so the arrow never hides behind it.
- **Not current**: a vehicle whose position is stale turns `status-stale` grey, the `history` icon replaces the mode icon and the arrow is dropped, so an old position never looks live.
- **Selected**: the circle or tile grows to 36px with a 3px `on-surface` ring.
- **Your position** is a `map-user` blue dot with a white ring, above everything else, with an accuracy halo in true metres and, while the compass reports, a 70° cone turned to true north. It follows every fix while the map is on screen (GPS and compass stop in the background); only the locate button moves the camera.
- **Following you**: a tap on the locate button finds you, the next tap follows you (the dot stays centred, north up, the button in `primary` with `my_location`), the next follows your direction (the map turns with the phone, tilts 45° and puts the dot 62% down; the button becomes the compass, `explore`, and the map's own compass hides). A tap there points the map north; a one-finger drag lets go, pinch zoom keeps following. Entering a state flies in over 0.9 s, to zoom 17. A long press still lists the saved stops.
- **By zoom**: up to zoom 12 vehicles are dots in their colour and mobility points are hidden; from 13 full vehicle markers and mobility tiles; from 15 station discs and the alert badge's mark; from 16 the availability pills. Drawing order, bottom to top: stops, mobility points, vehicles, your position.

The component cards here are static web renditions of Jetpack Compose components; their styling comes from `components/bundle.css`, every value a token.

## Motion

Material 3 Expressive motion (the spring-based expressive scheme). When the user turns system animations off, the theme switches to the standard scheme and the loading indicator becomes a static ring; any new animated component must honour reduced motion itself. Countdowns cross-fade; banners expand and fade.

## Iconography

- Material Symbols **Rounded, filled** (Compose `Icons.Rounded.*`): `train`, `tram`, `directions_bus`, `gondola_lift` (cable car), `funicular` (funicular), `local_taxi` (on-demand), `directions_walk`, `podcasts` (live), `schedule`, `history` (stale; also a stale vehicle on the map), `my_location` (following you), `explore` (following your direction; points the map north), `local_parking`, `pedal_bike`, `directions_car`, `ev_station`, `electric_bike` (map mobility points; `pedal_bike` also for bikes on board, crossed out for "No bikes"), `straighten` (a distance), `filter_alt` (connections hidden by a filter), `cloud_off`, `error`, `warning`, `accessible_forward` (wheelchair, in `primary`), `bolt` (fast-charging badge), `train` and `gondola_lift` (also on station discs on the map), `warning` (charging points out of order), `open_in_new` (an operator's payment page), `roofing`, `videocam`, `event_available` (bike box facilities), `location_on` (an address), `info` (an info banner), `home` and `work` (Home and Work), `add` (Add place), `star`, `favorite`, `school`, `fitness_center`, `shopping_cart`, `restaurant`, `local_hospital`, `landscape`, `person`, `theater_comedy`, `train` and `place` (the icons for a place of your own), `star_border` (save a search result as a place; `star` in `primary` once saved), `trip_origin` (Start from here), `signpost` (an address), `my_location` (your current location), `navigation`, `flag` (arrived), `expand_more` / `expand_less` (stops and earlier stops). The bike box glyph is drawn: `pedal_bike` inside an outlined box with a heavier lid. No emoji.
- Icon sizes: 16px in badges, pills and rows; 18px on map markers (22px selected); 20px in large badges and banners; 22px in mode glyphs; 40px in empty states.
- The app icon has eight launcher variants (see the App icons group); Alpine Route is the default.
- Highlight cards on the update sheet name one of a fixed list of icons, in `docs/release-notes/icons.txt`; a name the installed build does not know shows `auto_awesome`.

## Accessibility

- Every text pair holds 4.5:1 in all three themes; the one known miss (`status-stale` as text on a pill) is why that colour tints icons only.
- Touch targets at least `size-touch` (48px).
- List rows merge into one TalkBack sentence; freshness and banners announce politely; section headers and state titles are headings.
