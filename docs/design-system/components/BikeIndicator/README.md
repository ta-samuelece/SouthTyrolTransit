# BikeIndicator

Whether a run carries bicycles (GTFS `bikes_allowed`), as `BikeIcon` on its own or `BikesPill`.

**The consumer provides** the run's `bikes` value and the surface colour the icon sits on (the slash is cut out in it so it reads at 16px).

- **Allowed:** `pedal_bike`. On a board row the icon alone, in `on-surface-variant`; on the hero, a trip or a journey leg, the "Bikes allowed" `InfoPill`.
- **Not allowed:** `pedal_bike` crossed out, always with the words "No bikes". Never the crossed-out icon alone.
- **Unknown** (empty or 0 in the feed): nothing. The only exception is a search "travelling with a bike", where an unknown leg gets a warning banner (`tertiary-container`) saying the timetable does not say and to check before travelling.
- TalkBack: "Bikes allowed" / "No bikes" at the end of the row's sentence.
