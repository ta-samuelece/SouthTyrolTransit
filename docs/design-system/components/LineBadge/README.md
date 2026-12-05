# LineBadge

A line's identity: a mode-specific shape, the mode icon and the line name on a contrast-checked colour.

**Use** wherever a line is named: departure rows, the hero, connection legs, alert scopes, line pages.

**The consumer provides** `name`, `mode`, and optionally the feed's `color`/`textColor` (GTFS route colours win when present), `showIcon` and `large` (the hero).

- The shape is the mode, so lines are never told apart by colour alone: train = two cut corners (`radius-badge`), regional bus = pill (`radius-full`), city bus = `radius-badge`, cable car and funicular = domed top (`radius-tile` over `radius-inner`), on-demand = leaf (`radius-inner`/`radius-tile`), tram, walk and other = `radius-badge-small`.
- Without a feed colour the fill is `mode-*` and the text `on-mode-*`. A feed text colour is used only if it reaches 4.5:1; otherwise black or white, whichever contrasts more.
- Text is `label-large` Bold (`title-medium` Bold when large), one line. Height at least `size-badge` (`size-badge-large`).
- TalkBack reads "Bus line 201" (always the full name, "Cable car Rittner Seilbahn"): the badge clears its own semantics.
- Ropeways (cable car, funicular) show a short name: a feed name of up to six characters as given; otherwise without its generic word (Seilbahn, Standseilbahn, Funivia, Funicolare, Cabinovia, ...) and a leading article, using the first language of a bilingual name; over 12 characters or nothing left, the icon alone. Icons: `gondola_lift` for cable cars, `funicular` for funiculars.
- Do not invent a new mode without a colour and a shape for it.
