# InfoPill

A fact about a run as a small pill: the run's length, a leg's distance, the distance to the destination, "Bikes allowed".

**The consumer provides** the `text`, the `container` colour it sits on, and an `icon` (or custom `leading` content, as `BikesPill` passes `BikeIcon`).

- `size-pill` (28px) tall, `radius-full`, `space-10` side padding, 16px icon, `label-medium` SemiBold in `on-surface`.
- On a page or card: `surface-container-highest`. Inside the `secondary-container` hero: `surface-container-lowest`.
- Several pills wrap in a row, `space-8` apart. Facts only: statuses (cancelled, extra service, not current) stay `StatusPill`.
- Every pill is optional: when the timetable does not give the fact, there is no pill, never an empty or "unknown" one.
