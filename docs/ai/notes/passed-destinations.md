---
type: Finding
title: Destinations a run has already passed
description: About one trip in six has a headsign naming a place it only passes; from its last call there boards, the trip page and the map's vehicle sheet show the last stop instead, worked out when a board is read, so no re-import is needed; names are compared in the feed's Italian, never in the translated text; line pages still show the headsign.
tags: [gtfs, headsign, boards, trips]
generated:
  by: claude-code/claude-opus-5-6
  at: "2026-12-24T00:00:00Z"
status: stable
---

# The feed

`trip_headsign` is not always where a run ends. The 110 leaving Laives, Bivio Zona Industriale at 04:18
goes through Bronzolo first, then back through Laives to Bolzano station, and is called "Bronzolo" all the
way. At Laives, Posta (04:26) the board therefore sent people in the wrong direction. The STA planner (EFA)
names the same run "Bolzano Stazione". In the feed of 2026-12-16 about 4,000 of 25,926 trips, many of them
loops, are named after a place they pass before their last stop.

# The rule

`Destinations.passedFrom` in `core/model/src/main/kotlin/org/southtyrol/transit/model/Destinations.kt`
gives the call from which the headsign is behind the vehicle: the last call at any place it names. From that
call on, that call included, the destination is the last stop. Before it, the headsign stays.

- Words of four letters or more are compared, so a match on "Stazione" alone counts. That errs towards
  keeping the headsign, and when it does replace it, the last stop is still true.
- Every part of "Falzes - Terento" must be found among the stops, otherwise nothing changes: a place spelled
  differently at its stop ("Corces" and "Corzes") may still be ahead.
- Compare the feed's own Italian names on both sides. The displayed headsign may be German while the stop
  names are not, or the other way round.

# Where it applies

- Boards, the map's stop sheet and the widget: `GtfsSchedule.scheduledDepartures`, per call, at query time.
  Nothing is stored, so `GtfsImporter.VERSION` stays as it is.
- Trip page, vehicle sheet and followed rides: `TripDetail.destination(from)`, seen from the call picked on
  a board, otherwise from the last call the vehicle served.
- Not on line pages (`lineVariants`, `variantTrips`), which show whole runs from their first stop, nor on
  boards that come from the planner, which names its own directions.
