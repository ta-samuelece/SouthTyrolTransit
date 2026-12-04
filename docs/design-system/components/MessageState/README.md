# MessageState

An empty or error state: a 96px expressive shape framing a 40px glyph, a title, optional body and one action.

**The consumer provides** `title`, optional `body`, `icon`, `action` + `onAction`, and `isError`. `ErrorState` wraps it for a `DataError` with "Try again".

- The frame is Material's Cookie9Sided shape (`size-message-glyph`) in `secondary-container`, or `error-container` when `isError`. Offline is not an error: it uses the neutral frame and the cloud-off glyph.
- Title `title-large`, body `body-medium` in `on-surface-variant`, centred; the button at least `size-touch` tall.
- Copy is a plain sentence that says what happened and, if useful, what still works.
