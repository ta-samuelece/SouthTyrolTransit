# AlertDashboard

The saved lines and stops as cards in the Alerts lip: how many are affected now, how many more are coming up, and which, each card a toggle for its filter.

**The consumer provides** the saved lines and stops, the alerts, the current filter and whether the list has scrolled.

- A row of two cards, `space-8` apart, sharing the taller one's height. A card exists only for a kind with something saved: a lone card spans the width and shows more marks, and with nothing saved there is no dashboard and the lip ends under the title.
- **A card**: at least 148px, 24px corners, 14px padding (12px below). The label in `title-small`, the count in `display-small` SemiBold with "of 5" in `title-medium`, then "affected now" and any "2 coming up" in `label-medium`. The bottom holds the marks: up to three `LineBadge`s (six on a lone card), or one stop name (two on a lone card) as a `secondary-container` pill, then "+2" for the rest.
- **On the `secondary-container` lip** a card is `surface` with `on-surface`, so it does not vanish into it. While its filter is on it is `primary` with `on-primary` and a `check` beside the label, and a stop pill turns `on-primary` with `primary` text.
- **A tap** shows only those alerts, a second tap shows all again. The sheet's heading names the filter ("On your lines"), and while one is on, a tonal "Show all" takes the freshness pill's place. A filter whose card disappears falls back to all alerts.
- **Slim**: once the list scrolls past 24px, the cards become pills at least 52px tall with 26px corners: the label and "3/5" on one line, and the lip's gap drops from `space-24` to `space-16`. They grow back only when a scroll reaches the very top.
- TalkBack hears one sentence for a card, "Your lines: 3 of 5 affected now, 2 coming up", and its toggle state.
