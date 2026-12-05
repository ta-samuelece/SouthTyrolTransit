# NextDepartureCard

The hero of a stop board: the next departure with a large countdown, in the muted `secondary-container` so it leads without shouting.

**The consumer provides** a `departure`, a ticking `now`, `onClick` and `joined` (when the departure list continues below it).

- One hero per screen, `radius-hero` corners. Joined: the bottom corners become `radius-inner` and the rows below continue its group.
- Shown only on live boards, and only while the first row is not an earlier departure.
- Large `LineBadge` with the train number beside it in `label-large` when the timetable gives one, destination in `title-large` Medium, platform and `DelayLabel`, countdown in `time-display`.
- Below, `InfoPill`s on `surface-container-lowest`: "Bikes allowed" / "No bikes" and the distance to the destination ("88.6 km to Brenner/Brennero"), each only when the timetable gives it.
- The soonest catchable connection (`JourneyCard` emphasized) is the planner's equivalent.
