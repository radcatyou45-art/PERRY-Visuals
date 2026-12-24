# PERRY Visuals — Portable Java runtime

The Windows x64 launcher provisions Eclipse Temurin JRE automatically before Fabric installation or Minecraft launch:

- Minecraft 1.16.5 → Java 8 JRE
- Minecraft 1.21.4 and 1.21.11 → Java 21 JRE

Runtime files are stored under `%USERPROFILE%\.perryvisuals\java\temurin-8` and `%USERPROFILE%\.perryvisuals\java\temurin-21`. The launcher requests the current GA package from the official Adoptium v3 assets API, downloads the Windows x64 JRE ZIP, verifies its SHA-256 checksum, extracts it, and records the discovered `javaw.exe` path in `perry-java.json`.

The `Settings` page can save a manually selected `javaw.exe` / `java.exe` path or install the runtime for the currently selected Minecraft version. A configured manual path takes precedence; clear the field to return to automatic Temurin selection.

`minecraft-launcher-core` receives the `javaw.exe` path via `javaPath`. Fabric's installer uses the sibling `java.exe` when present. Startup errors include captured launcher/Java output and the tail of the game's `logs/latest.log`; non-zero exits are also reported back to the launcher window.

Automatic provisioning currently targets Windows x64, matching the launcher's NSIS build target. Other platforms should use the manual Java path.
