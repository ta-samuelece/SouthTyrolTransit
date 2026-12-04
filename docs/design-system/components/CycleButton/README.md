# CycleButton

One choice among a few values as a single button: the setting's name small on top beside a cycle icon, the current value under it, and each tap moves to the next value, wrapping round. It saves the room of a `ConnectedToggleGroup` where the values are few (three or so) and the current one is what matters. Plan's routing options use three side by side: Prefer, Walking and Longest walk.

**The consumer provides** the short label, the options in cycle order, the selected one, what to do on a change, how to name a value, and optionally the full name for TalkBack and the container colour.

- At least 56px tall, `radius-large` (16px), 10px sides and 8px top and bottom. Inside the Plan lip the container is `surface`.
- The label in `label-medium` `on-surface-variant`, one line; the 16px `autorenew` icon in `primary` at its end; the value in `title-small`, one line, ellipsised.
- **Motion**, on the theme's motion scheme so reduced motion calms it: while pressed the button shrinks to 94% and springs back with a slight bounce (fast spatial spring); the icon turns half a turn on each tap (default spatial spring); the new value slides up in from below as the old one slides out above, clipped to the button, cross-fading.
- TalkBack reads the full name and the value as one button, "Walking speed: Normal", with the action "Switch to Fast".
- Not for more than about four values, nor for a choice where seeing every option matters: reaching the last value takes several taps.
