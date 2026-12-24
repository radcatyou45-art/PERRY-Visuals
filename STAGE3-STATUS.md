# PERRY Visuals Stage 3 — source status

This archive preserves the Electron launcher, the three independent Fabric Gradle projects, and the existing GitHub Actions workflow.

## Included source work
- Right Shift ClickGUI shell with six tabs: Visuals, HUD, Utilities, Cosmetics, Binds, Account.
- JSON-backed settings under `~/.perryvisuals/perry_config.json`.
- Offline nickname/session replacement helper (local client identity only; it does not bypass server authentication).
- Per-version client entrypoints using the relevant GUI APIs: MatrixStack + `mouseClicked(double, double, int)` on 1.16.5; DrawContext + Click-based input on 1.21.x.
- Existing renderer mixins and launcher assets/workflow retained.

## Important implementation status
This is a source-stage handoff, not a claim that every requested visual feature is complete. In particular, draggable HUD elements, rendered China Hat/Wings cosmetics, complete potion/target HUD details, jump-circle geometry, full custom-hand transforms, and robust reconnect handling still require implementation/integration. Toggle rows for these features are not equivalent to their full runtime behavior.

The Java/Gradle builds are intentionally left for the configured GitHub Actions workflow, as requested. No local compilation is claimed.
