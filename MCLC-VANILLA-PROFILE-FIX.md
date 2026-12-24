# MCLC vanilla profile fix

Before launching Fabric, the Electron main process now:

1. Reads Mojang's official `version_manifest_v2.json` and resolves the selected release.
2. Downloads and writes `versions/<minecraft>/<minecraft>.json` with the official `downloads.client` metadata.
3. Downloads `versions/<minecraft>/<minecraft>.jar` when missing or when its SHA-1 does not match Mojang's metadata.
4. Ensures the Fabric profile JSON has `inheritsFrom` set to the selected vanilla version.
5. Passes MCLC the version descriptor `{ number: selectedVersion, type: 'release', custom: fabricProfileName }`.

Only `electron/minecraft-launch.cjs` and this note were changed. Fabric mod source trees, Java runtime installation, and Electron auto-updater files are preserved.
