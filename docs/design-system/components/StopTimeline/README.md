# StopTimeline

The stops of a run as a vertical rail in the line's colour: time, dot, stop name, with the vehicle drawn where it is.

**The consumer provides** the calls, a ticking `now`, the line colour and mode, and per row whether it is passed, next, first, last or marked (your stop). A planner leg (`LegStops`) also takes the run before boarding (`before`) and whether its GPS fix is stale.

- A row: an 88px time column (`time-medium`, tabular; a changed time over the scheduled one struck through in `label-small`), a 28px rail column, then the name in `body-large` (SemiBold when next, `on-surface-variant` when passed), an optional note in `label-medium` `primary` ("Next stop", "Get off", "You board here"), platform and `DelayLabel`. At least 52px tall.
- The rail is 4px wide. Dots are 12px `surface` with a 3px ring in the line colour; the next stop is an 18px filled dot. Passed stops and rail are at `opacity-passed`.
- The vehicle is a 24px circle in the line colour with a 16px white mode icon and a 2px shadow: just above the next stop while on its way, on the stop while it stands there; at 85% when estimated from the times.
- **A planner leg** shows only its first and last stop, with a tonal "9 stops · 32 min" pill on the rail (`expand_more` / `expand_less`) that opens the rest.
- **Earlier stops**: above the boarding stop a row says where the vehicle is - "Bus 211 is 3 stops away" in `body-large` Medium, then "Live · left Kardaun 14:02" in `status-live` with the live glyph, or "Estimated from the timetable", "Position not current", "Trains report no position" in `on-surface-variant`. Closed, the dashed rail runs through it with the vehicle on it (`status-stale` with `history` when estimated or not current). Opened, it lists the earlier stops from one before the vehicle; a "Show 5 earlier stops, from Bozen/Bolzano" text button reveals the rest. The boarding stop's note reads "You board here".
- **Your stop**: while a ride picked from a stop's board is followed, that stop's row on the trip timeline is a `secondary-container` fill at 16px corners, with every text on it in `on-secondary-container` (the distance at 70%), as on the following card. It is a shaped fill, not a clip, so the vehicle above the stop still shows whole. TalkBack adds "Your stop".
- The run before boarding is a **dashed rail** (6px dashes, 5px gaps), like the map's approach line; from the boarding stop the rail is solid. Trains, which report no position, show the times only; the row goes once the vehicle has left your stop.
- TalkBack reads each row as one sentence (name, time, delay, note, vehicle, distance), passed stops with "Passed" as their state; the earlier-stops row is a button whose state reads "Show earlier stops" or "Hide earlier stops".
