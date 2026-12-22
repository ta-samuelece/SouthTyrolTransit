---
type: Finding
title: Stop boards take live times from two sources - GTFS-RT first, then the EFA departure monitor
description: Where GTFS-RT has no prediction (often), boards, the map stop sheet and the widget overlay EFA delays matched by line and scheduled minute; trips do the same per stop, looking up the planner reference themselves when opened without one, which is the only way trains get live times; GTFS-RT delays only propagate through updates with a stop_sequence.
tags: [realtime, gtfs-rt, efa, departures, freshness, trains]
generated:
  by: claude-code/claude-opus-5-6
  at: "2026-12-22T19:00:00Z"
verified:
  by: claude-code/claude-opus-5-5
  at: "2026-10-09T12:00:00Z"
status: stable
sources:
  - id: overlay-code
    resource: ../../../core/model/src/main/kotlin/org/southtyrol/transit/model/Realtime.kt
    title: LiveOverlay and LiveTripMerge
  - id: board-merge
    resource: ../../../core/data/src/main/kotlin/org/southtyrol/transit/data/TransitRepository.kt
    title: DepartureRepository.liveOverlay and merge
  - id: commits
    resource: https://github.com/ta-samuelece/SouthTyrolTransit/commit/75bdf86
    title: 75bdf86 (boards, 2026-10-06) and cd00c0b (trip timeline, 2026-10-07)
---

# What happens

The GTFS-RT trip-updates feed is often empty or thin (`docs/DEVELOPMENT.md`, "Known API limitations": about 57 trip updates at a time)
while the STA journey planner (EFA) still reports delays. So a timetable board gets live times in two
layers, applied in `DepartureRepository.merge`:[^board-merge]

1. **GTFS-RT** via `RealtimeMerge.departure`, when the trip-updates feed counts as live.
2. **EFA overlay** via `LiveOverlay.apply`, for departures still without a prediction. The overlay comes
   from `DepartureRepository.liveOverlay`, which asks the EFA departure monitor for 80 entries and
   returns an empty list on any error - it is a best-effort extra, never a reason to fail the board.

`LiveOverlay` matching:[^overlay-code]

- same line, compared by `lineKey` (case, spacing and a leading `Bus`/`Tram`/`Zug`/`Treno` ignored), and
  scheduled time within **60 s**; a similar destination breaks ties;
- fallback for trains, which are labelled differently in the two sources: GTFS says `REG`, while the EFA
  parser labels trains by `trainType` (`R`, `RV`, ...) - see [EFA parsing](./efa-parsing-quirks.md). The
  fallback matches same mode, same minute, similar destination;
- each EFA entry is used at most once; a cancelled EFA entry marks the departure cancelled.

Callers: `StopViewModel`, the map's stop sheet (`MapScreen`) and `DeparturesWidget` - the latter two only
when the board comes from the downloaded timetable (`BoardSource.SCHEDULE`).[^commits]

Trips use the sibling `LiveTripMerge`: the EFA stop sequence for the run, matched per call by station and
scheduled time within **120 s**, so loops visiting a station twice still match the right call. The stop
sequence needs the run's planner reference (`Departure.liveRef`). A trip opened from a board gets it from
the overlay match above; one opened without it (from a line page, a map vehicle) looks it up with
`TripRepository.findLiveRef`: the EFA board of the run's next station still to depart by timetable (the
arrivals board of the last station once only that is left, up to an hour after it), matched with the same
`LiveOverlay` rules. `TripViewModel` tries this on its poll only while GTFS-RT has no update for the run,
at most every 2 minutes, and keeps the first reference found.

# Platform names come from the planner too

The timetable has no platform name (`platform_code`) at Bolzano station, and possibly elsewhere: seen on
2026-12-22 in a device screenshot, where every map marker fell back to the stop's name. EFA does name them, so
`DepartureRepository.liveOverlay` also learns names from each planner board and keeps them in memory
(`platformNames`), and `merge` fills blank platforms with `PlatformNames.fill`. The stop screen's map labels
and platform list use the same names through `StopViewModel.platforms`.

- **By stop id first**, compared without case. EFA's `pointGid` is the timetable's `stop_id` for most
  platforms (`it:22021:468:2:3086` is in the EFA board and in the GTFS-RT feed), but platform D has
  `IT:22021:468:1:16` for point 46816, so `<gid>:<area>:<platform>` is learned as well.
- **Else by the same run** (line, minute, similar destination). Railway tracks come with an empty
  `pointGid`, so trains rely on this. When runs that match equally well name different platforms, the
  platform stays blank: a wrong one is worse than none.
- A name the timetable does have is never replaced, so a track change on the day is not shown there.
- A platform is learned only once a planner board lists a departure from it (80 entries are asked for).

# Trains

STA's GTFS-RT feeds carry **buses only**: on 2026-10-24 at 18:16 the live vehicle feed had 135 line labels
and the trip-updates feed 183 updates, none of them a train. So for trains the planner is the only live
source, and no open source gives their positions (the Open Data Hub mobility API has no train type either).
The trip screen places a train by its stop times (`RunPositions.estimate`) and shows that estimate only as
the dimmed vehicle marker on its map and in the timeline, with no words. The user decided on 2026-10-24
that trains must **not** be drawn on the main map from such estimates: map vehicles are GPS fixes, and an
estimated train would not be an actual live entry.

# How GTFS-RT predictions propagate

`RealtimeMerge.predict` matches a stop-time update by `stop_sequence` when the update has one, else by the
platform-level `stop_id`. Downstream propagation uses only earlier updates **that carry a
`stop_sequence`**, and only their *delay* fields - an upstream update with an absolute time but no delay
stops propagation; the trip-level delay is used only when nothing else applies. So if stops further down
show the schedule, check the feed's shape before "fixing" the UI. A trip update older than 300 s is
ignored *before* the cancellation check, so a stale cancellation is not shown (pinned by
`staleUpdateIsNotUsedForPredictions`). Cancelled departures stay on the board until 60 s after their
scheduled time. GTFS-RT `ADDED` trips appear only if a static trip with the same `trip_id` exists - boards
are built from the timetable or the EFA board only, so added trips are effectively unsupported.

`FreshnessPolicy.feed` returns `STALE` (not `UNAVAILABLE`) once a feed is older than 3 minutes, despite its
KDoc; `UNAVAILABLE` means never fetched.

# Rules that follow from it

- The overlay counts as fresh for **3 minutes** after it was fetched (`overlayFresh` in `merge`).
- A board says "Live" only when at least one departure actually carries live data. A fresh but empty
  GTFS-RT feed must not make a pure timetable look live.
- The board's "updated ... ago" uses whichever source is newer.
- Boards built from the EFA board itself (`BoardSource.NETWORK`, no timetable downloaded) get no overlay -
  they already are EFA data.

# What was checked

Read the code paths named above on 2026-10-09 (`Realtime.kt`, `TransitRepository.kt`, the three call
sites); the propagation section from a second code read the same day. The reference lookup is pinned by
`ScheduleTest.tripOpenedWithoutReferenceFindsItOnThePlannerBoard` (2026-10-24); it has not been checked
against the live planner or on a device. The train coverage of the GTFS-RT feeds was read from the live
feeds on 2026-10-24.

[^board-merge]: DepartureRepository.liveOverlay and merge
[^overlay-code]: LiveOverlay and LiveTripMerge
[^commits]: 75bdf86 and cd00c0b
