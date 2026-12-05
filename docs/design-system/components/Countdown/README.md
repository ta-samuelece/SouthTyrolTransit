# Countdown

The departure hero number: "Now", "3 min", or a clock time, with the clock time underneath when under an hour away.

**The consumer provides** `scheduled`, `predicted` (nullable), `state`, `freshness`, a ticking `now` (`rememberNow`, every 15 s) and a `style` (default `time-large`; the hero uses `time-display`).

- A live prediction is drawn in `status-live` with the live glyph; a scheduled time in `on-surface`. Never colour a scheduled time as live.
- Cancelled or skipped: the scheduled clock time in `status-cancelled`, struck through.
- Already left by more than a minute (browsing earlier times): the clock time in `on-surface-variant`, never "Now".
- The secondary clock time is `label-medium` in `on-surface-variant`. All times are Europe/Rome, whatever the device's zone.
- Figures are tabular, so the number does not jitter as it ticks; the value cross-fades on change.
