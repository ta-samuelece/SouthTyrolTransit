# PlaceCard

A saved place on the Plan screen: its round glyph, its name and the place's own name, in a row of cards that scrolls sideways.

**The consumer provides** the saved item (Home, Work or a place of the user's own with its label and icon), the place, and three actions: `onClick` (find connections from the current location), `onArrive` and `onStartHere`.

- 120px wide, `surface-container`, `radius-group`, `space-12` padding and `space-8` between glyph and text. Every card in the row takes the height of the tallest, `AddPlaceCard` included.
- The label in `title-medium`, the place's name under it in `body-small` `on-surface-variant`; both one line, ellipsised.
- `PlaceGlyph`: a 40px circle in `secondary-container` with a 22px `on-secondary-container` icon - `home`, `work`, or the place's own icon (star, heart, school, sport, shopping, food, doctor, mountains, person, theatre, station, pin). Search results and sheets use the same glyph for a saved place.
- **Tap** plans from your location to the place. **Long press** turns the card `secondary-container`, like a toggled FAB, and drops a FAB-style menu below it (above it where the screen ends): two 56px `secondary-container` pills, "Arrive here" (`location_on`) and "Start from here" (`trip_origin`), each fading and scaling in 40ms after the one before. A tap elsewhere closes it.
- **AddPlaceCard** ends the row: `surface` with a 1px `outline` border, a `surface-container-highest` circle with a `primary` `add`, and "Add place".
- The row reaches past the screen's `space-16` gutter on both sides, so the next card peeks out at the edge and the row reads as scrollable; the first card still lines up with the content above.
- Saving or editing a place opens the place editor sheet: Home, Work or Other in a `ConnectedToggleGroup`, then for Other a name (30 characters at most) and an icon picked from 48px circles (`surface-container-highest`; selected `secondary-container` with a 2px `primary` ring). Choosing Home or Work over a saved one shows a warning `StatusBanner` first.
- TalkBack: the tap reads "Find connections from your location", the long press "Options for Home".
