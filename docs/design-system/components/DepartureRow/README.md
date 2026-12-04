# DepartureRow

One departure in a grouped list: line badge, destination with platform and delay, and the countdown on the right.

**The consumer provides** a `departure`, a ticking `now`, its `index` and the list `count`, and `onClick`.

- Every row is a `SegmentedListItem` on `surface-container`, `space-2` apart, `radius-group` outside and `radius-inner` between rows (`groupedItemColors`, `groupGap`). The library's own segmented colours vanish in dark mode; always pass these.
- Destination `title-medium` Medium, up to two lines; `on-surface-variant` when cancelled. The second line, in `label-medium` `on-surface-variant`: the train number when the timetable gives one ("RE 5321"), the platform, the delay. An alert adds the warning glyph in `status-delayed`.
- Bikes (`BikeIndicator`) end the second line: the icon alone when allowed, the crossed-out icon with "No bikes" when not, nothing when unknown.
- TalkBack reads one merged sentence: mode and line, train number, destination, countdown, time, delay, platform, notice, bikes.
