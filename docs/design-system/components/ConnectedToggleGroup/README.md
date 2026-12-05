# ConnectedToggleGroup

A Material 3 Expressive connected button group for one choice among a few options.

**The consumer provides** `options`, `selected`, `onSelect`, a `label` per option, optional `icon`s, `uncheckedContainerColor` and `equalWidth`.

- Use it for any one-of-several choice (departures/arrivals, results sort, current/planned alerts, theme), never filter chips. Filter chips are for multi-select filters only.
- Many options or long labels: a choice row that opens a radio dialog instead.
- Unselected buttons sit on `surface-container`; on a card of that colour pass `surface-container-highest`, or they vanish. Selected: `secondary-container`.
- `equalWidth = false` lets each button take its label's width; wrap in a horizontal scroll if the labels may not fit.
