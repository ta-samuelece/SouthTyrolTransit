# StatusBanner

A quiet inline banner for offline, stale or partial-data states, with an optional text action.

**The consumer provides** `text`, `kind` (INFO, WARNING, ERROR), an optional `icon`, `action` + `onAction`, and `visible`.

- INFO on `secondary-container`, WARNING on `tertiary-container`, ERROR on `error-container`, each with its `on-` colour. Corners `radius-large`; padding `space-16` by `space-10`; text `body-medium`.
- Expands and fades in and out; announced politely.
- Not for the data-freshness of a screen: that is `FreshnessIndicator`.
