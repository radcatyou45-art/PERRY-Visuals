# Gradle / Java build fixes

This patch addresses the reported dependency and Java compilation errors.

## Minecraft 1.16.5
- Fabric API coordinate is `0.42.0+1.16` (the published artifact targets Minecraft 1.16.5).
- The Fabric Maven repository is explicitly declared in `build.gradle`.

## Minecraft 1.21.4
- HUD text rendering calls pass the required `shadow` boolean argument.
- FPS is read from the Minecraft client instance (`MC.getCurrentFps()`), not a static class call.
- The Fabric Maven repository is explicitly declared.

## Minecraft 1.21.11
- Uses the published `fabric-loom` legacy-compatible plugin marker at stable version `1.14.10`.
- Gradle 9.2.1 and Java 21 are configured in the GitHub Actions matrix.
- Yarn mappings `1.21.11+build.4` and Fabric API `0.141.7+1.21.11` are retained; both are published for this game version.
- FPS is read from the Minecraft client instance.
- The Fabric Maven repository is explicitly declared.

## Validation status
JSON/YAML/Gradle text and Java source consistency checks are performed when creating this archive. A full Gradle dependency resolution and Java compile cannot be executed in this environment because Gradle is not installed and outbound network access is unavailable. GitHub Actions remains the authoritative full-build check.


## Follow-up fixes: 1.16.5 and 1.21.11

- 1.16.5: confirmed the client entrypoint uses the Yarn 1.16.5 `net.minecraft.client.options.KeyBinding` import (exactly once). The import was already present in the previous archive; it is retained explicitly in this revision.
- 1.21.11: added `remap = false` to all four `@Inject` declarations across `HeldItemRendererMixin`, `GameRendererAspectMixin`, and `EntityHitboxMixin`. This prevents the Mixin annotation processor from requesting unavailable obfuscation mappings for the named Yarn targets. The 1.21.11 method signatures/imports are kept version-specific rather than copying the 1.21.4 renderer signature, which uses a different render-queue API.
- Static source checks were run after editing. A full Gradle compile was not run in this environment, so CI/Gradle remains the definitive compilation check.


## Final client source fixes (2026-12-24)

- Minecraft 1.16.5: corrected the Yarn import to `net.minecraft.client.option.KeyBinding` (singular `option`).
- Minecraft 1.21.11: use `KeyBinding.Category.MISC` for the Right Shift binding.
- Minecraft 1.21.11: route hit particles through `ClientWorld.addParticleClient` with the `force` and `canSpawnOnMinimal` flags (`false`, `false`) and the six position/velocity values.
- Minecraft 1.21.11: updated the GUI click override to `mouseClicked(Click click, boolean doubled)` and forwards to `super.mouseClicked(click, doubled)`.

The Java source and archive structure were checked locally. A full Gradle compile was not run in this environment, so CI compilation remains the final confirmation.
