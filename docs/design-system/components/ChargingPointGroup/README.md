# ChargingPointGroup

One row of a charging station's sheet: the station's points of one connector type, power and cable, with how many are free and a square per point.

**Use** in the charging-station sheet, one row per group, in a grouped list (`radius-group` outside, `radius-inner` between, `space-2` apart), most powerful first and undescribed points last.

**The consumer provides** the group's `connector` (type, kW, AC or DC, cable attached or socket; absent when the operator does not describe it) and each point's `status`, plus its `index` and `count` in the list.

- A 44px `secondary-container` glyph with the connector's short name ("CCS", "Type 2"), or the number of points when undescribed. Title "CCS · 400 kW" in `title-medium`; detail "DC · cable attached" or "AC · socket, bring your cable" in `body-medium` `on-surface-variant`.
- The count on the right: "3 free" in `status-live` (`on-surface-variant` when none) over "of 4" in `label-medium`. No count at all when no point has a known status, never a zero.
- The squares, 10px at 3px radius, `space-4` apart: free `status-live`, in use `status-delayed`, out of order a 2px `status-cancelled` outline, unknown `status-stale`. Shown for up to 24 points, a single point included; they repeat the count and are hidden from TalkBack.
- Out-of-order points also get a line in words: `warning` icon and "1 out of order" in `status-cancelled`. Colour is never the only signal.
- TalkBack reads the row as one sentence: "CCS · 400 kW, DC · cable attached, 3 free of 4, 1 out of order".
- Above the list the station says "24 of 32 points free" with an `InfoPill` "Status as of 16:00": operators report a status only when it changes, so a charger never shows the "Live" freshness pill.

