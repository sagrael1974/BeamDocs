---
name: beamdocs-ui-variants
description: Produce exactly three meaningful BeamDocs UI variants for one component or fragment when Rafael explicitly asks to compare directions. Do not use for a whole-screen redesign or automatic implementation.
---

# BeamDocs UI Variants

Use only when Rafael explicitly asks to compare alternatives. Work on exactly one UI element per run, such as a document row, empty state, action rail, or folder shortcut; never vary an entire screen. Use Polish by default.

## Define a real experiment

Before code or previews, name one primary axis: `structure`, `density`, `emphasis`, `typography`, or `writing`. Define three named positions on that axis, with a distinct trade-off for each. Keep product behavior, token source, privacy copy, navigation, 48dp targets, and the accessibility floor constant.

Do not produce color-only variants. Each candidate must preserve the same function and critical behavior while making a genuinely different decision on the selected axis.

## Isolation and data safety

Use Compose Preview or `src/debug` by default. Production code must not import a variant harness, and the harness must not import production-only policy or repositories. Create a temporary debug-only runtime entry point only when Rafael explicitly asks for runtime variants; do not add a release-navigation route.

Use synthetic, privacy-safe fixtures only. Never use device data, real document names, raw OCR, paths, or URIs.

Read [variant-protocol.md](references/variant-protocol.md) before creating variants.

## Minimum evaluation and report

For every candidate check 48dp targets, semantics, and meaningful pressed/disabled/loading states, plus PL/DE at font scales 1.0 and 2.0. Report:

| Variant | Axis position | When it fits | Cost/trade-off | Preview/debug location | Checked viewports |
| --- | --- | --- | --- | --- | --- |

Do not choose a favorite unless Rafael asks for a recommendation. Once Rafael selects one, the implementation task must promote only that candidate into production and remove the debug harness and rejected alternatives in the same slice.
