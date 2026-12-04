# MapLip

The top of the journey, following, stop and trip screens: the map fills the lip from under the status bar, the back button and the live pill sit on it, and the page is a `surface` sheet below it with `radius-hero` (28px) corners and a drag handle. It replaces the top bar and the old map cards in those pages.

**The consumer provides** the map content, the page's list (its scroll state), a `title` for the covered header, the back action and an end slot (the live `FreshnessIndicator`, compact), and the page itself. Loading and error states use the lip with the back button alone.

- **No title in the lip.** The sheet's first item says what the page is (a stop's name, a trip's line badge and destination).
- **Closed**, the map is a still 110px strip below the button row (186px from under the status bar); it takes no gestures. The button row is a 48px back button in `surface` with `on-surface`, `space-12` above and `space-16` below.
- **Open**: a tap on the map, or a tap or drag on the handle, opens it to 65% of the page, live and draggable. A drag back, a touch on the sheet or Back closes it. Each new height re-fits the camera clear of the buttons and the sheet's corners; the credit sits 28px up, above the corners.
- **The handle** is 32 × 4px, `on-surface-variant` at 40%, centred in a 32px band across the sheet's top, as on a bottom sheet.
- **Scrolling covers it.** Scrolling the list first slides the sheet up over the strip: a `surface` layer fades in over the map, so the lip becomes a plain header; the back button's tone, the sheet's corners and the handle fade, and once the list has scrolled 48px the header shows the page's `title`. It comes back only when a scroll down starts from the list's top, and settles at either end after a fling.
- **Motion**: the sheet moves every frame, but the map is resized only when it settles (at once on opening, after the sheet has covered it on closing): a map resized every frame stutters.
- The journey detail pane beside the results uses it with no back button and no status-bar inset. The line page, which shows several vehicles, keeps a static map card in its list that enlarges to 60% of the page.
- No shadow: the sheet stands off the map by its corners.
