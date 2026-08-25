# Screen Consistency Audit

Before proposing a screen, compare it with 2–4 adjacent BeamDocs screens or shared components. Prefer direct code and the UI System over memory.

Audit:

- top bar title, back behavior, and shell relationship;
- hierarchy, primary/secondary action placement, density, spacing, tokens, and icon semantics;
- empty, loading, error, offline, and permission handling;
- Polish/German text length and 150%/200% font-scale behavior.

For each consequential choice, declare either `reuse` with the matching existing surface/component or `conscious divergence` with a short reason. A divergence must preserve product behavior and identify its required QA.
