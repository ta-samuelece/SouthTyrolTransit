---
type: Finding
title: Known defects - open bugs found in the code and not yet fixed
description: The register of open bugs and documentation errors, raised with the user at every session start (keep here or move to GitHub issues); an entry is deleted in the same change that fixes or moves it.
tags: [defects, bugs, backlog]
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-10-31T10:00:00Z"
status: stable
---

Bugs are tracked **here** unless the user decides to move them to GitHub issues: at the start of every
session the hook lists these entries and the agent asks (CLAUDE.md rule 12). One entry per defect,
numbered, title in bold - the hook reads that shape. What goes wrong, where, and the likely fix. When a
fix lands, or an entry moves to a GitHub issue, delete it in the same change - this is a list of what is
open, not a history (git has that). When you find a new defect while working, add it here and tell the
user. Background for each lives in the linked note.

Open bugs that the user moved to GitHub issues are tracked there (labels `bug` and `documentation`) and
no longer listed here - read the issue before working on one, and reference it in the fixing commit
(CLAUDE.md rule 3).

1. **Permission rationale dialogs are not frosted.** The location and notification rationale dialogs
   (`rememberLocationPermission` and the notification launcher in `feature/common/Common.kt`, both plain
   `AlertDialog`s) pass neither `flyoutDialogProperties()` nor `FlyoutSurfaces`, so with system blur on
   they are the only opaque dialogs left, under a full-strength scrim. Fix: give both the flyout dialog
   properties, as `TimetablePrompt.kt` does, and wrap their content in `FlyoutSurfaces`. See
   [map and design system](map-and-design-system.md).
