# DelayLabel

"+4", "−1", "On time", or a status pill for cancelled, skipped, extra and stale services: always text and colour, never colour alone.

**The consumer provides** `delaySeconds` (nullable: nothing is drawn), `state` and `freshness`.

- Minutes are rounded to the nearest minute. Late in `status-delayed`, early in `status-early` (blue, never green), on time in `status-on-time`, all `label-large` Bold.
- Cancelled and skipped use `StatusPill` with the error icon in `status-cancelled`; an added trip says "Extra service" in `status-early`; stale data says "Not current".
- TalkBack reads "4 minutes late", not "+4".
