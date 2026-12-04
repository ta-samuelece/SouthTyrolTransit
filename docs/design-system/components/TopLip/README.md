# TopLip

The top of a tab's main view as a lip: a `secondary-container` band from under the status bar, holding the title between two icon buttons, with the page below as a `surface` sheet whose top corners are `radius-hero` (28px). Plan and Alerts use it.

**The consumer provides** the title and its level, the start and end buttons (48px icon buttons), whether the lip is expanded, what stays in the lip under the title, the content that opens inside it, whether that content is modal, and the page itself.

- The title is centred, `headline-small` in `on-secondary-container`, one line, ellipsised, and a heading for TalkBack.
- **The title steps.** A new title slides in from below when its level rises and from above when it falls, on the expressive spatial spring, cross-fading as it goes. Plan opens on "South Tyrol Transit" (level 0), gives way to "Where to?" (1) after 1.6 s, and reads "Routing options" (2) while the options are open. With animations off, Plan starts on "Where to?".
- **Expanded**, the lip grows downward under the title row to the full height of its content and pushes the sheet down, with `space-16` sides, `space-24` below and `space-10` between items. It scrolls only on a screen too short for it.
- **Always in the lip** (`lipContent`): what a view keeps under the title, `lipContentGap` above the sheet. Alerts keeps its `AlertDashboard` there, with a `space-24` gap, `space-16` while the cards are slim. With no such content, the lip ends under the title.
- **Closing.** While a modal lip is open, a touch or the start of a scroll anywhere on the sheet closes it and does nothing else, so the page underneath neither scrolls nor reacts. Back closes it too, and so does the start button.
- **Non-modal** (`modal = false`): the sheet stays usable while the lip is open, because what opened filters it. Alerts' search field opens at the bottom of the lip, in the `surface` tone, filters as you type and stays open when the list is touched; Back or the search button closes and clears it.
- **Controls inside the lip** are `surface` cards at `radius-large`, `space-8` apart, so they stand off the `secondary-container`. On Plan: two switch tiles side by side, "Wheelchair?" and "With a bike?" (the `accessible_forward` or `pedal_bike` icon and the switch on top, the short label in `title-small` under them; the whole tile toggles, TalkBack reads the full name); Prefer, Walking and Longest walk as three `CycleButton`s; then the transport modes in a card, selected filter chips `primary` with `on-primary`, unselected ones an `outline` border. No hint lines.
- On Plan the start button is the routing options (`tune`), on Alerts it is search (`search`), both icon toggles that turn `primary` with `on-primary` while open; the end button is Settings (`settings`). The Alerts title stays fixed.
- No shadow: the sheet stands off the lip by tone and its rounded corners.
