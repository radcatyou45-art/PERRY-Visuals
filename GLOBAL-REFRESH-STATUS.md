# PERRY Visuals — Global refresh status

Base archive: `PERRY-Visuals-MCLC-Vanilla-Fix.zip`.

## Included in this archive

- New vector PERRY Visuals crown/lightning mark (`build/icon.svg`) with gold gradient `#FFD54F` → `#FF8F00` and a transparent background.
- Generated transparent PNG and multi-size ICO assets; the same 32×32 PNG is bundled as a game resource for each of the three Fabric projects.
- Launcher brand mark updated in the sidebar, hero emblem and promo card.
- Launcher CSS motion refresh: eased tab/page entrance, card reveal, hover lift, gold glow, smoother progress transitions, and reduced-motion support.
- Sodium removed from the launcher's automatic optimization-mod list. On the next optimizer run, its previously managed JAR is removed using the existing managed-files manifest; user-installed files are not swept.
- `electron-builder` update metadata generation explicitly enabled. The existing GitHub Actions workflow already builds the Windows installer and uploads `latest.yml` to the GitHub Release, so its release flow is retained.
- Package version baseline advanced to `1.3.0` (CI still stamps the release version from the Actions run number).

## Not represented as completed

This is a safe visual/launcher foundation update, not the full gameplay feature set requested in the design brief. The following still require implementation and per-version API verification before they can be claimed as working:

- ClickGUI rounded-rectangle/TTF rendering, adaptive clipping and wheel scrolling, animated pill toggles, context menus, right-click binds, and per-module settings.
- A functional waypoint editor, persistence, and 3D world-space labels.
- Fast EXP automation, additional visual/HUD modules, and draggable HUD layout.
- Background player-count relay integration, HUD/launcher statistics, and PlayerListHud mixin badges.
- Rendering the supplied logo in the in-game watermark and player-list rows (the transparent texture asset is included, but rendering hooks are not wired).
- Full parity of every requested control and behavior across Minecraft 1.16.5, 1.21.4 and 1.21.11.

No new anti-cheat evasion/randomized packet behavior has been added. Any future item-use automation should respect server rules and use a transparent configurable delay rather than attempting to bypass server detection.

## Verification performed

- PNG alpha channel and transparent corner checked.
- ICO generated with 16, 32, 48, 64, 128 and 256 pixel sizes.
- JavaScript syntax checks and JSON parsing are run before packaging.
- ZIP integrity checked after packaging.

## Verification not performed

No Gradle build, Electron dependency installation, GitHub Actions run, installer execution, live Minecraft launch, or multiplayer/relay test was performed in this environment. Therefore this archive is not certified as a successful cross-version build. Run the existing GitHub Actions workflow before publishing it as a stable release.
