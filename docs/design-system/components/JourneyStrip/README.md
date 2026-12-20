# JourneyStrip

The journey or single ride being followed, minimised: a strip at least 52px tall under the navigation bar on every screen but the one that shows it in full.

**The consumer provides** the followed view (`JourneyStrip`: a planned journey; `RideStrip`: one ride followed from the map or its trip) and `onOpen`.

- One button over the whole row; TalkBack reads it as the notification says it, a title and a sentence, with "Open the journey" as its action.
- Leading: the next leg's `LineBadge` without its icon, a 26px `mode-walk` circle with `directions_walk` for a walk, `flag` once arrived, `navigation` before the first step, `error` when off plan or cancelled.
- The text, one line in `label-large` Medium, ellipsised: "Leaves from Waltherplatz", "Get off at Meran/Merano", "Change at Bozen/Bolzano", "Walk to Waltherplatz · 201"; a ride reads "Next: Kardaun · estimated", "At Kardaun", "Reached Meran/Merano".
- Trailing: the countdown in `time-medium` SemiBold, in `strip-live` with the live glyph when a live time backs it, `schedule` otherwise; a delay before it as "+3" in `strip-delayed` Bold. Arrived shows the clock time. Then a 20px chevron.
- **Dark in every theme**: `journey-strip` with `on-journey-strip` (the inverse surface in Light, black in Dark and Pure black), so its status colours are always the dark theme's. Off plan or cancelled it turns `error` with `on-error` and ends with "Find another way".
- A followed vehicle whose position is not current greys its badge to `strip-stale` and shows its age (with `history`) instead of a countdown: "Last seen near Kardaun".
- The strip paints the gesture area below it in its own colour; the navigation bar no longer pads for it.
