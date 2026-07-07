# BeamDocs AI Lessons

Reusable lessons from Rafael's corrections and agent mistakes. Keep this file
short, practical and specific so future agents can apply it before changing
code.

## How To Use This File

- Read this file before starting BeamDocs work.
- When Rafael corrects an agent, add one concise rule here before continuing.
- When an agent catches its own repeated mistake, add one concise rule here
  before continuing.
- Prefer specific, reusable rules over vague reminders.
- Keep lessons scoped to BeamDocs unless the rule is clearly useful across all
  Rafael projects.

## Lessons

- Before changing BeamDocs code or UI, read the relevant source-of-truth docs
  from `AGENTS.md` and follow existing architecture, privacy and UI-system
  patterns.
- For debugging, inspect logs, failing commands and local context first; do not
  make random trial-and-error changes.
- For mobile UI, prioritize premium spacing, hierarchy, accessibility and touch
  ergonomics over flashy visual ideas.
- Overlay icons on thumbnails or document previews need a contrast-safe
  backdrop and must use semantic BeamDocs tokens, not ad hoc or nearby colors.
