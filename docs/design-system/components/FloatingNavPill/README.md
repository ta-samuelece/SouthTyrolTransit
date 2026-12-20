# FloatingNavPill

The optional floating navigation bar: one compact pill holding Plan, Map and Alerts, hovering over the page instead of a full-width bar. Off by default; "Floating navigation bar" in Settings → Appearance turns it on.

**The consumer provides** `selected` (the current tab) and `onSelect`.

- A `surface-container-high` pill, `radius-full`, `size-nav-pill` (64px) tall, with a 1px `outline-variant` hairline at `opacity-nav-hairline` (45%) and a 3dp shadow - one of the few things that float, so one of the few with a shadow.
- It spans the screen width less `space-16` each side, the same width as the map's bottom search bar and locate button together, and hovers 12px above the gesture bar, or above `JourneyStrip` while a journey or ride is followed.
- Three equal items, each 52px tall, `space-4` apart inside 6px of padding. Every label always shows (`label-medium`, ellipsised on one line): the selected item is a `secondary-container` pill with `on-secondary-container`, its filled icon and a SemiBold label; the others are `on-surface-variant` with outlined icons and Medium labels. Colours cross-fade, and snap with system animations off.
- Lists, FABs, map controls and snackbars pad themselves by the pill's height plus its margin, so nothing ends up under it.
- TalkBack reads the items as tabs in one selectable group.
- Wide screens ignore the setting and keep the adaptive navigation rail.
