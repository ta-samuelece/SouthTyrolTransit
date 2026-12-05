# FreshnessIndicator

The data-freshness pill: "Live · updated 20 s ago", "Scheduled", "Not current", "Live data unavailable".

**The consumer provides** `freshness`, `fetchedAt`, a ticking `now`, an optional `extra` qualifier ("no vehicles reported") and `compact`.

- Live sits in `live-container` with `on-live-container` text. Every other state is `surface-container-highest` with `on-surface-variant` text; the grey `status-stale` tints the icon only, because as small text on that pill it misses 4.5:1.
- It goes in the top bar, compact ("Live · 16 s"), wherever the screen has one: stop, trip, journey, alerts. Inline only where there is no bar (the map, two-pane detail panes). One per screen.
- TalkBack reads the full sentence politely as it changes.
