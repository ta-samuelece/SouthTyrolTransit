---
name: design-system
description: >-
  Authoritative UI design system for South Tyrol Transit (principles, tokens, copy, iconography,
  map styling, and 26 reusable components under docs/design-system/). Use whenever designing,
  building, or modifying any UI screen, component, theme token, map marker, or copy in app/ or
  core/designsystem/, AND whenever UI changes require updating the design system specs for future
  sessions.
---

# South Tyrol Transit Design System

The living design system lives in `docs/design-system/`. It is the single source of truth for UI
patterns, visual tokens, copy conventions, iconography, and map styling across the app.

## 1. Before any UI work: start from the design system

1. **Read the overview and rules** in `docs/design-system/README.md` (principles, content/copy,
   colour roles, typography, spacing/shape, component usage rules, map rules, motion, iconography).
2. **Look up exact tokens** in `docs/design-system/api/tokens.md` (or `docs/design-system/tokens.json`
   / `tokens.css`) and match them against `core/designsystem/src/main/kotlin/org/southtyrol/transit/design/Tokens.kt`.
3. **Check existing components first** in `docs/design-system/manifest.json` and read the relevant
   `docs/design-system/api/components/<Name>.md` and `docs/design-system/components/<Name>/README.md`
   before creating or editing a screen or composable.
4. **Reuse, do not reinvent**:
   - Prefer existing components and Material 3 Expressive patterns already defined in the system.
   - Follow the core invariants: countdown number as hero (tabular figures), live styling only when
     backed by realtime data, never colour alone for status/delay, quiet `secondary-container`
     emphasis, Europe/Rome times, and trilingual strings (`values/`, `values-de/`, `values-it/`).
   - Launcher icon source PNGs live in `icons/` (not duplicated under `docs/design-system/assets/`),
     while `docs/design-system/assets/App icons/alpine-route.svg` holds the default vector icon.

## 2. When UI patterns change: update `docs/design-system/` AND Figma in the same session

Whenever a task adds a reusable component, changes a token, or alters a component's states, copy,
layout, or visual rules in `core/designsystem/` or `app/`:

1. **Update the affected specs under `docs/design-system/`** in the same session (replace outdated
   sentences rather than appending):
   - **Tokens changed**: update `tokens.json`, `tokens.css`, and `api/tokens.md`.
   - **Component changed**: update `components/<Name>/README.md`, `api/components/<Name>.md`, and
     (when markup/styling changed) `components/<Name>/preview.html`, `components/bundle.css`, and
     `components/index.d.ts`.
   - **New or removed component**: also update `manifest.json` and the `## Components` summary in
     `docs/design-system/README.md`.
   - **Principles, copy, map, or icon rule changed**: update the corresponding section in
     `docs/design-system/README.md`.
2. **Sync the same changes to the Figma design system** (`https://www.figma.com/design/VhY6ka9QgpGkxH8j3PweRT`,
   `fileKey`: `VhY6ka9QgpGkxH8j3PweRT`) in the same session:
   - Load the `figma-use` and `figma-generate-library` skills first, call `create_session`, and
     update the matching variables, text styles, Foundations swatches, or components on the
     appropriate page (`Cover & Foundations` or `Components`; `Mockups` holds design proposals and
     screen explorations)—keeping within the Starter plan's 3-page and 1-mode limits.
   - Verify visual changes with a screenshot after editing.
   - If the Figma MCP server is unavailable in the current session, do not block the code change,
     but explicitly tell the user that the Figma sync is still pending.
3. **State what you updated** in both `docs/design-system/` and Figma in your reply — never update
   either silently.
4. **Commit grouping**: per `AGENTS.md` rule 3, `docs/design-system/` is human/app documentation
   (`docs/` outside `docs/ai/`), so it commits with the app/UI change rather than the AI-material
   commit.

## 3. Visual review & Figma library

- **Figma design system file**: `https://www.figma.com/design/VhY6ka9QgpGkxH8j3PweRT`
  (`fileKey`: `VhY6ka9QgpGkxH8j3PweRT` — 3 pages: `Cover & Foundations`, `Components` [merging the
  former `Core Components` and `Trips, Map & Feedback` boards], and `Mockups` for design proposals
  and screen explorations; 105 local variables across `Color`, `Spacing`, `Radius`, `Size`, 21
  Roboto text styles, and all 27 components/sets matching `docs/design-system/` plus proposal
  components on `Mockups`).
  - **Figma → Compose**: when the user references a Figma frame or design, load
    `figma-design-to-code` and map it onto `docs/design-system/` tokens and `core/designsystem/`.
  - **Repo → Figma**: every change to `docs/design-system/` must also be synced to
    `VhY6ka9QgpGkxH8j3PweRT` per Section 2 above.
- **In-Antigravity visual review**:
  - **Design exploration / mockups before coding**: render a self-contained standalone HTML artifact
    in the side pane (via the `generative_ui` skill) using the tokens from
    `docs/design-system/tokens.css`.
  - **Implemented Jetpack Compose UI**: render the affected `@Preview` composables in the
    **Android Compose Preview** pane (via the `compose-preview` skill) so the live Android rendering
    stays aligned with the design system.
