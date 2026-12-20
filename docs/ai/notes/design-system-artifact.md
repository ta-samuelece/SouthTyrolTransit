---
type: Reference
title: The design system has a second copy, a public claude.ai artifact, that must be published by hand
description: docs/design-system/ is mirrored under project/ in the public Design System artifact on claude.ai, which never syncs from the repo; after any UI change send the changed source files there (never tokens.css, manifest.json or api/, which the page generates), then the index last with a new lastChange.
tags: [design-system, artifact, claude-ai, ui]
generated:
  by: claude-code/claude-opus-5-5
  at: "2026-12-20T11:10:00Z"
verified:
  by: claude-code/claude-opus-5-5
  at: "2026-12-20T10:57:00Z"
status: stable
sources:
  - id: artifact
    resource: https://claude.ai/artifact/Di9Pj8gAtWT9Brya6igkat
---

# The design system artifact

The living design system exists twice: `docs/design-system/` in this repository, and the public claude.ai
artifact [South Tyrol Transit](https://claude.ai/artifact/Di9Pj8gAtWT9Brya6igkat) (slug
`66ec5484-2cac-4756-bf0d-f2c3ae3b8bc1`), made from the Design System artifact type. The artifact keeps
the same files under `project/` (`project/README.md`, `project/tokens.json`, `project/components/...`)
and draws the page from them. Nothing copies the repo to it: it stayed on its 2026-12-04 version for two
weeks of UI changes until it was published by hand on 2026-12-20. CLAUDE.md rule 13 makes publishing it
part of every UI change.

## Publishing a change

With the claude-artifacts tools (the Design System type's own `SKILL.md`, read with `read_file`, is the
authority; read it first, it changes with the type's releases):

1. `list_files` on the artifact: the version, and a `sha256` per file. Compare each file you will send
   with the repo's copy before your change (`git show <commit>:docs/design-system/<path> | sha256sum`,
   line endings stripped). A file whose hash matches no repo version was edited on claude.ai: read it,
   merge that edit in, and tell the user, never overwrite it silently.
2. Stage LF copies of the changed source files at `project/<path>` in a scratch folder: `README.md`,
   `tokens.json`, `components/bundle.css`, `components/index.d.ts`, and each touched
   `components/<Card>/README.md` and `preview.html`.
3. **Never send** `tokens.css`, `manifest.json` or anything under `api/`: in the artifact the page
   generates them (the repo keeps its own copies). Never write outside `project/`.
4. One `publish_files` call, `mode: "patch"`, `base_version` from step 1. The artifact is public, so
   every call that changes it needs `shared_live: "public"` and `artifact_title: "South Tyrol Transit"`.
5. Last, the index `project/design-system.json`: read it again right before (the version moves as the
   page regenerates), change only `lastChange` (`by` the person, `at` now, `via` "Claude · GitHub
   ta-samuelece/SouthTyrolTransit@<sha>", `note` what changed), keep every other key, and publish it
   alone.
6. `list_files` again to confirm the new files and hashes. The page itself lives on claude.ai, where the
   built-in browser can neither sign in nor click: ask the user to look at the new cards.

A new component card needs no index entry: the page finds it from its folder and the `@dsCard` line on
the first line of its `preview.html` (`group` must be one the system uses, such as `Structure`).
