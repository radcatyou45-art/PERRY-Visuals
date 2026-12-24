# PERRY Visuals

Windows desktop launcher for Minecraft Java with Fabric, remote mod synchronization, and GitHub Releases updates.

## Requirements

- Windows 10/11 x64
- Node.js 20+ for development/build
- Java installed for the Minecraft versions being launched (Java 8 for 1.16.5; Java 21 for 1.21.4 and 1.21.11)
- A public GitHub repository for updater and mod manifest hosting

## Development

```powershell
npm install
npm run dev
```

## Build installer locally

```powershell
npm install
npm run build:exe
```

Installer output: `release/PERRY-Visuals-Setup.exe`.

## Minecraft launch

The Play button now uses `minecraft-launcher-core`. It:

1. Downloads and validates the selected mod from `updates/manifest.json` (SHA-256 required).
2. Creates a separate game directory under `%USERPROFILE%\.perryvisuals\game\<minecraft-version>`.
3. Downloads the Fabric installer and installs a Fabric profile for the selected Minecraft version.
4. Copies the verified PERRY Visuals JAR into that profile's `mods` folder.
5. Starts Minecraft using the selected offline username (`suvik` default in the current UI) and the system `java` command.

This stage uses MCLC offline-profile authentication. It does not authenticate Microsoft accounts or verify ownership of a paid Minecraft account; online-mode servers therefore require a later Microsoft sign-in integration. A valid local Java installation is required. Set separate Java executables in `%USERPROFILE%\.perryvisuals\launcher_config.json` if you have multiple Java versions:

```json
{
  "javaPaths": {
    "1.16.5": "C:\\Java\\jdk-8\\bin\\java.exe",
    "1.21.4": "C:\\Java\\jdk-21\\bin\\java.exe",
    "1.21.11": "C:\\Java\\jdk-21\\bin\\java.exe"
  }
}
```

If the file is absent, the launcher uses `java` from PATH.

## Fabric mod source projects

Three independent Gradle projects are in `mods/`:

- `mods/1.16.5`
- `mods/1.21.4`
- `mods/1.21.11`

Each project reads and writes `%USERPROFILE%\.perryvisuals\perry_config.json`; open its ClickGUI with Right Shift. Build an individual project with `gradle -p mods/<version> build`.

Current implementation includes ClickGUI, JSON config persistence, hit particles, full-bright toggle, watermark/FPS, keystrokes, potion count, target label/health and crosshair overlay. Custom Hitboxes, Custom Hand and Aspect Ratio are present as saved GUI/config toggles but their rendering hooks are not yet implemented; they require a further implementation pass before those three options should be considered functional.

## GitHub Releases and automatic builds

1. Push this repository to GitHub with the default branch named `main`.
2. In repository Settings → Actions → General → Workflow permissions, enable **Read and write permissions** for `GITHUB_TOKEN`.
3. Push to `main` or run the `Build PERRY Visuals` workflow manually.

`.github/workflows/build.yml` builds all three Fabric JARs, embeds them in the installer, calculates SHA-256 hashes, updates `updates/manifest.json`, and publishes a GitHub Release containing `PERRY-Visuals-Setup.exe`, `latest.yml`, and the three mod JARs. The launcher checks GitHub Releases for app updates and reads the raw manifest from this repository.

The first workflow run creates the release and populates the manifest. Do not replace the generated hashes with placeholders. Keep the repository public unless you add authenticated access for both the updater and manifest downloader.


## Custom Hitboxes / Custom Hand / Aspect Ratio

The three client-side features are now wired through version-specific Fabric mixins in all three mod projects:

- **Custom Hitboxes** scales client entity bounding boxes by `hitboxScale` (default `1.35`, clamped to `1.0–2.5`). This affects client-side entity targeting/selection only; it cannot change server-side hit detection or reach.
- **Custom Hand** scales the first-person held item and arm transform by `handScale` (default `0.82`, clamped to `0.45–1.5`).
- **Aspect Ratio** adjusts the projection matrix to the requested `aspectRatioValue` (default `1.7777778`, i.e. 16:9; clamped to `1.0–3.0`). This changes the rendered view and can stretch/crop the scene; it does not change the monitor's physical resolution.

All three settings are read from `%USERPROFILE%\.perryvisuals\perry_config.json`. Example:

```json
{
  "customHitboxes": true,
  "hitboxScale": 1.35,
  "customHand": true,
  "handScale": 0.82,
  "aspectRatio": true,
  "aspectRatioValue": 1.7777778
}
```

**Build note:** source and mixin wiring are included for 1.16.5, 1.21.4 and 1.21.11. This environment does not have Gradle installed and no game runtime is available, so the three Gradle builds and in-game visual checks have not been executed here. Run the GitHub Actions workflow or `gradle build` in each `mods/<version>` directory before distributing the JARs.


## Gradle dependency fixes (December 2026)

- Minecraft 1.16.5 uses Fabric API `0.42.0+1.16` (the published coordinate for 1.16.5).
- Minecraft 1.21.11 uses `fabric-loom` `1.14.10`, Gradle `9.2.1`, Yarn `1.21.11+build.4`, and Fabric API `0.141.7+1.21.11`.
- Minecraft 1.21.4 HUD calls include the required `shadow` argument and FPS uses the `MinecraftClient` instance.
- All three Gradle projects explicitly include the Fabric Maven repository.

See [BUILD-FIXES.md](BUILD-FIXES.md) for the patch summary. Full Gradle compilation must still be confirmed by GitHub Actions; this environment has no Gradle executable and cannot reach external Maven repositories.


### Latest build follow-up
The 1.16.5 client entrypoint includes the Yarn `KeyBinding` import from `net.minecraft.client.options`. The 1.21.11 Mixin injections use `remap = false` for their Yarn-named targets to avoid missing obfuscation-mapping diagnostics from the annotation processor. See `BUILD-FIXES.md`.


## Этап 1 — рабочие функции лаунчера

- Offline-аккаунты хранятся в JSON в каталоге `app.getPath('userData')` (`perry-data.json`).
- Настройки RAM (2–16 ГБ) и каталога игры сохраняются в том же JSON.
- Игровые каталоги разделены по версиям: `<папка игры>/<версия>/mods` и `resourcepacks`.
- В разделе «Сборки» можно перетаскивать `.jar` в Mods и `.zip` в Resourcepacks.
- Приложение использует `build/icon.svg`, `build/icon.png` и `build/icon.ico`.

### Важно перед локальным запуском

Для синхронизации официального JAR PERRY Visuals укажите владельца репозитория в `electron/update-config.cjs`. GitHub Actions при релизной сборке подставляет `owner/repo` автоматически из `github.repository`. Сам workflow и матрица компиляции Fabric-модов сохранены.

## Автоматическая FPS-оптимизация (Stage 2)

При запуске каждой из поддерживаемых Fabric-версий лаунчер запрашивает Modrinth API и подбирает последние стабильные релизы Lithium, FerriteCore и Entity Culling строго под выбранную версию Minecraft и Fabric. JAR-файлы проверяются по SHA-512 (или SHA-1, если SHA-512 отсутствует) до установки. Обязательные зависимости, указанные в метаданных Modrinth, также устанавливаются автоматически.

Управляемые файлы отмечаются в `mods/.perry-optimization-mods.json`. При следующем обновлении оптимизатора удаляются только устаревшие файлы из этого манифеста; вручную добавленные моды не затрагиваются. Если для выбранной версии Modrinth не публикует стабильный совместимый релиз одного из обязательных оптимизационных модов, запуск останавливается с понятной ошибкой вместо установки несовместимого JAR.

Для запуска добавлены JVM-аргументы G1GC: `UseG1GC`, `MaxGCPauseMillis=50`, `ParallelRefProcEnabled`, `DisableExplicitGC`, `G1ReservePercent=20`, `InitiatingHeapOccupancyPercent=15`, `G1HeapRegionSize=8M` и `UseStringDeduplication`. Это настройки сборщика мусора, а не гарантия фиксированного FPS: итог зависит от компьютера, драйверов, настроек графики и конкретного мира.


## Автообновление лаунчера

Автообновление работает в установленной Windows-сборке через GitHub Releases репозитория
`radcatyou45-art/PERRY-Visuals`. `electron-builder` использует `build.publish` из `package.json`
и создаёт `release/latest.yml`; workflow проверяет наличие этого файла и публикует его вместе
с `release/PERRY-Visuals-Setup.exe`. В GitHub Actions для публикации необходимы права
`contents: write` и `secrets.GITHUB_TOKEN`.

При старте установленный лаунчер проверяет GitHub Releases, загружает обновление в фоне,
показывает статус и предлагает перезапуск после завершения загрузки. В режиме разработки
(`npm run dev`) проверка отключена — это штатное поведение `electron-updater`.

## Global visual refresh

See [GLOBAL-REFRESH-STATUS.md](GLOBAL-REFRESH-STATUS.md) for the included launcher/logo changes and the gameplay systems that still require implementation and cross-version validation. Sodium is no longer installed automatically; the classic vanilla video settings screen is therefore not replaced by Sodium's menu.
