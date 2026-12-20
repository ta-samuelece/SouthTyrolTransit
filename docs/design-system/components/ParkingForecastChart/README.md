# ParkingForecastChart

A car park's next hours in its sheet: half-hour bars of how full it is, from two hours measured, through now, to the operator's forecast about three hours ahead, with the words in free spaces.

**Use** in the parking sheet, between the availability line and "Get directions", only when the car park publishes a forecast issued within the last 90 minutes and its current count is live. Otherwise show nothing: no empty card, no "no forecast" message.

**The consumer provides** the capacity, the measured half hours, the current free count and the forecast half hours, each with its likely range of free spaces, plus the outlook.

- A `surface-container` card at `radius-group`; "Next hours" in `title-small` `primary` as a heading.
- The caption (`title-medium`) names the outlook in free spaces: "Filling up: about 190 free by 13:00", "Getting emptier: …", "About as now for the next hours", or "Likely full from about 12:00", which also gets a warning `StatusBanner` above it. Below, in `label-medium` `on-surface-variant`: "Now 292 free. Tap a bar to see that half hour."
- Bars are 120px for a full car park, `space-4` apart, `radius-inner` top corners. Measured: `outline`. Now: `primary`. Forecast: `secondary-container` with a 1.5px `primary` outline and a 2px `on-secondary-container` line for the likely range. A dashed `outline` line marks full, labelled "Full · 403" at its end; the line stops `space-4` before the label rather than running behind it, since the card is see-through inside a frosted sheet (see `Flyout`).
- Tapping a bar selects it (2.5px `on-surface` ring) and changes the caption: "13:00: about 190 free" over "Likely between 160 and 250 free", or "09:30: 295 free" over "Measured". The live caption is announced politely.
- Ticks under the bars: the hour on full hours, "Now" in bold `primary` under the current bar, allowed past the bar's width. A legend (Earlier, Now, Forecast with its likely range) closes the card.
- Each bar is a real selectable element read by TalkBack as one sentence ("13:00, about 190 free, likely between 160 and 250 free"); the ticks and legend are hidden from it.
- Numbers in the words are rounded to tens from 50 up; the feed's forecasts count occupied spaces and are turned into free ones.

