# UpdateSheet

The bottom sheet that offers a new version of the app and follows it through download and install, with what is new in cards above the buttons.

**The consumer provides** the update state, the release (version, notes, publish date, whether it is a preview), the cards and notes in the app's language if the release has them, and the actions: update, later, skip, cancel, install, retry, open the release page.

- A `surface-container-low` modal sheet, opened fully. Three parts: the hero and the buttons stay fixed, and everything between them scrolls, so "Update" is always in reach however many cards a release has.
- **The hero** is a `secondary-container` card at `radius-hero`, `space-20` padding, `space-16` from the sheet's sides: a 20px icon and the state in `title-small`, the version at 48px SemiBold, then one line in `body-medium`. A version too long for that, as previews are, drops to 34px. Failed turns it `error-container` with `on-error-container`.
- **The states.** Update available: "You have 0.1.6 · Published 1 Nov", dates in Europe/Rome. A preview adds a "Preview" chip (`surface`, `label-medium`); a stable release has no chip. Downloading: bytes on the right of the state, a wavy progress bar and a line saying Android will ask before installing. Ready to install: Android opens its installer by itself, and the sheet says what it will ask. Failed: says why.
- **Highlight cards**: a `title-small` `primary` heading ("What's new"), then cards in a group 2px apart, `surface-container-high`, `radius-group` at the group's ends and `radius-inner` between. Each has a 40px `secondary-container` circle with a 20px `on-secondary-container` icon, a title in `body-large` Medium and a sentence or two in `body-medium` `on-surface-variant`. The most important comes first.
- **All changes** closes the list, a 48px text row with `expand_more`, and turns the sheet into the full notes under "What's new in 0.1.7", with a back button (`expand_less`). The notes' `##` headings are `title-small` `primary`.
- **No cards** (a preview that has none, or a release whose file cannot be fetched): the same sheet with the plain notes where the cards would be, and no All changes row.
- **The buttons** sit on an `outline-variant` divider, `space-24` below. Update available: "Skip this version" on the left, in `on-surface-variant`, wrapping if a translation needs it; "Later" and a filled "Update" on the right. Downloading: "Cancel" and a disabled "Install". Ready: "Later", "Install". Failed: "Later", and "Try again" for a failed download, "Open release page" for anything else. On all changes, "Release page" takes the left.
- **During a download** the sheet has no drag handle and ignores swipes, taps outside and Back; only "Cancel" stops it. Otherwise closing it counts as "Later".
- **Settings** has two ways in: "Update to 0.1.7" opens this sheet, and "What's new in this version" opens the same layout for the installed version, from notes bundled in the app, with only "Got it".
- **The Google Play build** has no updater, so none of the offer states: after a real update (not a fresh install) it opens the same sheet once for the installed version, the hero reading "App updated", with the bundled cards and only "Got it". Settings' Updates group there is one line, "Updates come through Google Play."
- Text comes in the app's language, English where a translation is missing.
- A card's icon comes from a fixed list; a name the installed build does not know shows `auto_awesome`, since the installed version is what draws the sheet.
