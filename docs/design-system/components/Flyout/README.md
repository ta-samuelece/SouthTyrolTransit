# Flyout

Everything that floats over the page for a moment - modal bottom sheets, dialogs, dropdown menus, the place-card pills and the map's search-bar and locate menus - as frosted glass: a translucent surface over a light blur of the page.

**The consumer provides** the flyout's content. Sheets use `TransitModalBottomSheet` in place of `ModalBottomSheet`; dialogs take `flyoutDialogProperties()` and wrap their content in `FlyoutSurfaces`; menus and popups take `flyoutPopupProperties()`, `flyoutContainerColor(...)` and `flyoutBorder()`. All of it lives in `core/designsystem/.../design/FlyoutBlur.kt`.

- The flyout's own surface keeps its usual role (`surface-container-low` for sheets, the menu and dialog defaults) at `opacity-flyout-surface` (86%), over a `size-flyout-blur` (12px) blur of what is behind it. A dialog's own surface is blurred at `size-dialog-blur` (28px) as well.
- Scrims are lighter than Material's: `opacity-flyout-scrim` (16%) behind a sheet or dialog, `opacity-popup-scrim` (10%) behind a menu or popup, since the blur already separates the layers.
- Menus and popups, which have no scrim edge to stand off, get a 1px `outline-variant` hairline at `opacity-flyout-hairline` (40%). Sheets and dialogs get none.
- **Inside** a frosted flyout every surface-container role drops to `opacity-flyout-inner` (50%), so inner cards, grouped rows, pills and toggles share the blur instead of sitting on it as solid blocks. `TransitModalBottomSheet` applies this itself; a dialog wraps its content in `FlyoutSurfaces`.
- Because inner surfaces are see-through, a label must never rely on its background to hide a line behind it: stop the line before the label instead (the car park forecast's "Full" line does this).
- **Only where the system blurs.** On Android 12+ with cross-window blur on. Battery Saver, "Reduce blur effects", an unsupported GPU or API < 31 give the old opaque surfaces, standard scrims and no hairline, unchanged.
- In-layout menus that are not windows (the map's search-bar menu) blur the page with a modifier instead, and its scrim fades in and out; with system animations off both snap.
- A flyout is still a flyout in behaviour: a setting that opens one applies on tap and closes; swiping it away or Back keeps the old value. No setting opens a centred dialog.
- Long flyouts open fully expanded and scroll inside (the map layers sheet), so no switch is out of reach on a short screen.
