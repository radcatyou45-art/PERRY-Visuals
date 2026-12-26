const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const { spawn } = require('node:child_process');
const crypto = require('node:crypto');
const AdmZip = require('adm-zip');
const { Client, Authenticator } = require('minecraft-launcher-core');
const { syncModForVersion } = require('./mod-sync.cjs');
const { prepareOptimizationMods } = require('./optimization-mods.cjs');
const { ensureJavaForMinecraft } = require('./java-runtime.cjs');

const SUPPORTED = new Set(['1.16.5', '1.21.4', '1.21.11']);
const FABRIC_META = 'https://meta.fabricmc.net';
const MOJANG_VERSION_MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const INSTALLER_DIR = path.join(os.homedir(), '.perryvisuals', 'cache');
const PROTECTED_VANILLA_LIBRARIES = new Set([
  'net.java.dev.jna:jna',
  'net.java.dev.jna:jna-platform',
  'com.github.oshi:oshi-core'
]);
const JNA_BOOT_LIBRARY_PATH_KEY = 'jna.boot.library.path';
const LAUNCH_JVM_PROPERTIES = [
  'java.library.path',
  'jna.tmpdir',
  JNA_BOOT_LIBRARY_PATH_KEY,
  'org.lwjgl.system.SharedLibraryExtractPath',
  'io.netty.native.workdir'
];

function resolveManualJavaPath(requestedPath) {
  const candidate = String(requestedPath || '').trim();
  if (!candidate) return null;
  if (!fs.existsSync(candidate) || !fs.statSync(candidate).isFile()) {
    throw new Error(`Указанный путь к Java не найден или не является файлом: ${candidate}`);
  }
  const base = path.basename(candidate).toLowerCase();
  const valid = process.platform === 'win32'
    ? ['javaw.exe', 'java.exe'].includes(base)
    : base === 'java';
  if (!valid) {
    throw new Error(process.platform === 'win32'
      ? 'Укажите полный путь к javaw.exe (или java.exe).'
      : 'Укажите полный путь к исполняемому файлу java.');
  }
  return candidate;
}

function getConsoleJavaPath(javawPath) {
  if (process.platform !== 'win32') return javawPath;
  const sibling = path.join(path.dirname(javawPath), 'java.exe');
  return fs.existsSync(sibling) ? sibling : javawPath;
}

async function readLatestLog(gameRoot) {
  const logPath = path.join(gameRoot, 'logs', 'latest.log');
  try {
    const stat = await fs.promises.stat(logPath);
    const handle = await fs.promises.open(logPath, 'r');
    try {
      const size = Math.min(stat.size, 24000);
      const buffer = Buffer.alloc(size);
      await handle.read(buffer, 0, size, Math.max(0, stat.size - size));
      return buffer.toString('utf8');
    } finally { await handle.close(); }
  } catch { return ''; }
}

function buildLaunchError(message, output, latestLog) {
  const parts = [message];
  if (output) parts.push(`\n--- Вывод Java / Fabric ---\n${output.slice(-30000)}`);
  if (latestLog) parts.push(`\n--- logs/latest.log ---\n${latestLog.slice(-24000)}`);
  if (!output && !latestLog) parts.push('\nJava не вернула подробный stderr. Проверьте, что выбрана подходящая Java и что файлы игры целые.');
  return new Error(parts.join('\n'));
}

async function getJson(url) {
  const response = await fetch(url, { signal: AbortSignal.timeout(30000) });
  if (!response.ok) throw new Error(`Не удалось получить JSON (HTTP ${response.status}): ${url}`);
  return response.json();
}

function sha1(buffer) {
  return crypto.createHash('sha1').update(buffer).digest('hex');
}

async function writeJsonAtomic(destination, value) {
  await fs.promises.mkdir(path.dirname(destination), { recursive: true });
  const temp = `${destination}.part`;
  await fs.promises.writeFile(temp, `${JSON.stringify(value, null, 2)}\n`, 'utf8');
  await fs.promises.rename(temp, destination);
}

async function ensureVanillaVersion(root, mcVersion, onProgress = () => {}) {
  onProgress({ stage: 'vanilla', percent: 42, message: `Проверка ванильного Minecraft ${mcVersion}...` });
  const manifest = await getJson(MOJANG_VERSION_MANIFEST);
  const manifestEntry = manifest.versions?.find(entry => entry.id === mcVersion && entry.type === 'release');
  if (!manifestEntry?.url) throw new Error(`Minecraft ${mcVersion} не найден в официальном version_manifest_v2.json Mojang.`);

  const versionInfo = await getJson(manifestEntry.url);
  if (versionInfo.id !== mcVersion) throw new Error(`Mojang вернул неверную версию ${versionInfo.id}, ожидалась ${mcVersion}.`);
  const client = versionInfo.downloads?.client;
  if (!client?.url || !client?.sha1) {
    throw new Error(`В официальном JSON Minecraft ${mcVersion} отсутствует downloads.client.url или downloads.client.sha1.`);
  }

  const versionDir = path.join(root, 'versions', mcVersion);
  const versionJsonPath = path.join(versionDir, `${mcVersion}.json`);
  const clientJarPath = path.join(versionDir, `${mcVersion}.jar`);
  await fs.promises.mkdir(versionDir, { recursive: true });
  await writeJsonAtomic(versionJsonPath, versionInfo);

  let validJar = false;
  try {
    const existing = await fs.promises.readFile(clientJarPath);
    validJar = sha1(existing).toLowerCase() === String(client.sha1).toLowerCase();
  } catch { /* download below */ }

  if (!validJar) {
    onProgress({ stage: 'vanilla', percent: 48, message: `Скачивание клиента Minecraft ${mcVersion}...` });
    const response = await fetch(client.url, { signal: AbortSignal.timeout(180000) });
    if (!response.ok) throw new Error(`Не удалось скачать клиент Minecraft ${mcVersion}: HTTP ${response.status}.`);
    const bytes = Buffer.from(await response.arrayBuffer());
    const actualHash = sha1(bytes).toLowerCase();
    if (actualHash !== String(client.sha1).toLowerCase()) {
      throw new Error(`Контрольная сумма клиента Minecraft ${mcVersion} не совпала (SHA-1). Файл не установлен.`);
    }
    const tempJar = `${clientJarPath}.part`;
    await fs.promises.writeFile(tempJar, bytes);
    await fs.promises.rename(tempJar, clientJarPath);
  }

  const savedInfo = JSON.parse(await fs.promises.readFile(versionJsonPath, 'utf8'));
  if (savedInfo.id !== mcVersion || !savedInfo.downloads?.client?.url) {
    throw new Error(`Не удалось подготовить корректный ванильный профиль Minecraft ${mcVersion}.`);
  }
  onProgress({ stage: 'vanilla', percent: 54, message: `Клиент Minecraft ${mcVersion} готов.` });
  return { versionJsonPath, clientJarPath, versionInfo: savedInfo };
}

async function downloadFile(url, destination) {
  const response = await fetch(url, { signal: AbortSignal.timeout(120000) });
  if (!response.ok) throw new Error(`Не удалось скачать файл (HTTP ${response.status}).`);
  const bytes = Buffer.from(await response.arrayBuffer());
  await fs.promises.mkdir(path.dirname(destination), { recursive: true });
  const temp = `${destination}.part`;
  await fs.promises.writeFile(temp, bytes);
  await fs.promises.rename(temp, destination);
}

function runInstaller(javaPath, installerPath, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(javaPath, ['-jar', installerPath, ...args], { windowsHide: true });
    let output = '';
    child.stdout?.on('data', chunk => { output += chunk.toString(); });
    child.stderr?.on('data', chunk => { output += chunk.toString(); });
    child.once('error', reject);
    child.once('close', code => code === 0 ? resolve(output) : reject(new Error(`Fabric Installer завершился с кодом ${code}.\n${output.slice(-5000)}`)));
  });
}

async function ensureFabric(root, mcVersion, javaPath) {
  const loaders = await getJson(`${FABRIC_META}/v2/versions/loader/${mcVersion}`);
  const loader = loaders.find(item => item.loader?.stable) || loaders[0];
  if (!loader?.loader?.version) throw new Error(`Не найдена версия Fabric для Minecraft ${mcVersion}.`);
  const loaderVersion = loader.loader.version;
  const profileId = `fabric-loader-${loaderVersion}-${mcVersion}`;
  const profileFile = path.join(root, 'versions', profileId, `${profileId}.json`);

  if (!fs.existsSync(profileFile)) {
    const installers = await getJson(`${FABRIC_META}/v2/versions/installer`);
    const installer = installers.find(item => item.stable) || installers[0];
    if (!installer?.version) throw new Error('Не удалось определить версию Fabric Installer.');
    const installerPath = path.join(INSTALLER_DIR, `fabric-installer-${installer.version}.jar`);
    if (!fs.existsSync(installerPath)) {
      await downloadFile(`https://maven.fabricmc.net/net/fabricmc/fabric-installer/${installer.version}/fabric-installer-${installer.version}.jar`, installerPath);
    }
    await runInstaller(javaPath, installerPath, ['client', '-dir', root, '-mcversion', mcVersion, '-loader', loaderVersion]);
  }

  if (!fs.existsSync(profileFile)) {
    throw new Error(`Fabric Installer завершился, но профиль ${profileId} не найден.`);
  }

  let profile;
  try { profile = JSON.parse(await fs.promises.readFile(profileFile, 'utf8')); }
  catch (error) { throw new Error(`Не удалось прочитать профиль Fabric ${profileId}: ${error.message}`); }
  if (profile.inheritsFrom !== mcVersion) {
    profile.inheritsFrom = mcVersion;
    await writeJsonAtomic(profileFile, profile);
  }
  if (!profile.mainClass || !profile.inheritsFrom) {
    throw new Error(`Профиль Fabric ${profileId} неполный: отсутствует mainClass или inheritsFrom.`);
  }
  return { profileId, loaderVersion, profileFile, profile };
}

function parseLibraryCoordinate(name) {
  const parts = String(name || '').trim().split(':');
  if (parts.length < 3 || !parts[0] || !parts[1] || !parts[2]) return null;
  return {
    groupId: parts[0],
    artifactId: parts[1],
    version: parts[2],
    classifier: parts[3] || ''
  };
}

function coordinateKey(coord) {
  return `${coord.groupId}:${coord.artifactId}`;
}

function coordinateFullKey(coord) {
  return `${coordinateKey(coord)}:${coord.version}:${coord.classifier || ''}`;
}

function normalizePathKey(value) {
  const resolved = path.resolve(value);
  return process.platform === 'win32' ? resolved.toLowerCase() : resolved;
}

function compareLibraryVersions(leftValue, rightValue) {
  const left = String(leftValue || '').split(/[.\-+_]/).filter(Boolean);
  const right = String(rightValue || '').split(/[.\-+_]/).filter(Boolean);
  const length = Math.max(left.length, right.length);
  for (let index = 0; index < length; index++) {
    const a = left[index];
    const b = right[index];
    if (a === undefined && b === undefined) return 0;
    if (a === undefined) return -1;
    if (b === undefined) return 1;
    const aNumeric = /^\d+$/.test(a);
    const bNumeric = /^\d+$/.test(b);
    if (aNumeric && bNumeric) {
      const diff = Number(a) - Number(b);
      if (diff !== 0) return diff > 0 ? 1 : -1;
      continue;
    }
    if (aNumeric !== bNumeric) return aNumeric ? 1 : -1;
    const aLower = a.toLowerCase();
    const bLower = b.toLowerCase();
    if (aLower !== bLower) return aLower > bLower ? 1 : -1;
  }
  return 0;
}

function resolveLibraryPath(libraryRoot, library) {
  const artifactPath = library?.downloads?.artifact?.path;
  if (artifactPath) return path.resolve(libraryRoot, artifactPath);
  const coord = parseLibraryCoordinate(library?.name);
  if (!coord) return null;
  const fileName = `${coord.artifactId}-${coord.version}${coord.classifier ? `-${coord.classifier}` : ''}.jar`;
  return path.resolve(libraryRoot, ...coord.groupId.split('.'), coord.artifactId, coord.version, fileName);
}

function parseLibraryPath(jarPath, libraryRoot) {
  const relative = path.relative(path.resolve(libraryRoot), path.resolve(jarPath));
  if (!relative || relative.startsWith('..') || path.isAbsolute(relative)) return null;
  const segments = relative.split(path.sep).filter(Boolean);
  if (segments.length < 4) return null;
  const fileName = segments[segments.length - 1];
  const version = segments[segments.length - 2];
  const artifactId = segments[segments.length - 3];
  const groupId = segments.slice(0, -3).join('.');
  if (!fileName.toLowerCase().endsWith('.jar')) return null;
  const prefix = `${artifactId}-${version}`;
  if (!fileName.startsWith(prefix)) return null;
  let classifier = fileName.slice(prefix.length, -4);
  if (classifier.startsWith('-')) classifier = classifier.slice(1);
  return { groupId, artifactId, version, classifier };
}

function getGameOs() {
  if (process.platform === 'win32') return 'windows';
  if (process.platform === 'darwin') return 'osx';
  return 'linux';
}

function isModernMinecraftVersion(version) {
  return parseInt(String(version).split('.')[1], 10) >= 19;
}

function ruleMatchesHost(rule, gameOs) {
  if (!rule || rule.action === undefined) return false;
  if (rule.features && Object.keys(rule.features).length) return false;
  if (rule.os) {
    if (rule.os.name && rule.os.name !== gameOs) return false;
    if (rule.os.arch) {
      const allowedArch = process.arch === 'x64'
        ? ['x86_64', 'x64', 'amd64']
        : process.arch === 'ia32'
          ? ['x86', 'i386']
          : process.arch === 'arm64'
            ? ['arm64', 'aarch64']
            : [process.arch];
      if (!allowedArch.includes(rule.os.arch)) return false;
    }
  }
  return true;
}

function rulesAllowForHost(rules, gameOs) {
  if (!Array.isArray(rules) || !rules.length) return true;
  let allowed = false;
  for (const rule of rules) {
    if (!ruleMatchesHost(rule, gameOs)) continue;
    allowed = rule.action === 'allow';
  }
  return allowed;
}

function nativeClassifierMatchesHost(classifier) {
  const gameOs = getGameOs();
  if (!classifier || !classifier.startsWith(`natives-${gameOs}`)) return false;
  const suffix = classifier.slice(`natives-${gameOs}`.length);
  if (gameOs === 'windows') {
    if (process.arch === 'arm64') return suffix === '-arm64';
    if (process.arch === 'ia32') return suffix === '-x86';
    return suffix === '';
  }
  if (gameOs === 'osx') {
    if (process.arch === 'arm64') return suffix === '-arm64';
    return suffix === '' || suffix === '-patch';
  }
  if (process.arch === 'arm64') return suffix === '-arm64' || suffix === '-aarch64';
  if (process.arch === 'ia32') return suffix === '-x86';
  return suffix === '';
}

function isAsciiWithoutWhitespace(value) {
  return /^[\x21-\x7E]+$/.test(String(value || ''));
}

function ensureSafeRuntimeDirectory(version, gameRoot) {
  const drive = process.env.SystemDrive || 'C:';
  const candidates = [];
  if (process.platform === 'win32') {
    const publicRoot = process.env.PUBLIC || path.join(drive, 'Users', 'Public');
    const programDataRoot = process.env.ProgramData || path.join(drive, 'ProgramData');
    candidates.push(path.join(publicRoot, 'PERRY-Visuals'));
    candidates.push(path.join(programDataRoot, 'PERRY-Visuals'));
    const localTemp = path.join(os.tmpdir(), 'PERRY-Visuals');
    candidates.push(localTemp);
  } else {
    candidates.push('/tmp/PERRY-Visuals');
    candidates.push('/var/tmp/PERRY-Visuals');
    candidates.push(path.join(os.tmpdir(), 'PERRY-Visuals'));
  }

  let userName = '';
  try { userName = os.userInfo().username; } catch { /* ignore */ }
  const userHash = crypto
    .createHash('sha256')
    .update(`${os.homedir()}|${userName}`)
    .digest('hex')
    .slice(0, 12);
  const platformTag = `${process.platform}-${process.arch}`;

  for (const candidate of candidates) {
    if (!isAsciiWithoutWhitespace(candidate)) continue;
    const nativesDir = path.join(candidate, userHash, version, platformTag, 'natives');
    if (!isAsciiWithoutWhitespace(nativesDir)) continue;
    try {
      fs.mkdirSync(nativesDir, { recursive: true });
      const probe = path.join(nativesDir, `.write-probe-${process.pid}`);
      fs.writeFileSync(probe, 'ok');
      fs.unlinkSync(probe);
      return nativesDir;
    } catch { /* try next candidate */ }
  }

  const fallback = path.join(gameRoot, 'natives');
  fs.mkdirSync(fallback, { recursive: true });
  console.warn(`[PERRY] Не удалось создать ASCII-путь без пробелов для natives, используется: ${fallback}`);
  return fallback;
}

function buildLaunchLibraryContext({ gameRoot, version, vanillaInfo, fabricProfile, nativesDir, logger = () => {} }) {
  const libraryRoot = path.join(gameRoot, 'libraries');
  const gameOs = getGameOs();
  const pathIndex = new Map();

  const vanillaEntries = [];
  for (const library of vanillaInfo?.libraries || []) {
    const coord = parseLibraryCoordinate(library.name);
    const libraryPath = resolveLibraryPath(libraryRoot, library);
    if (!coord || !libraryPath) continue;
    const entry = {
      coord,
      key: coordinateKey(coord),
      path: libraryPath,
      rules: library.rules,
      artifact: library.downloads?.artifact || null,
      source: 'vanilla'
    };
    vanillaEntries.push(entry);
    pathIndex.set(normalizePathKey(libraryPath), coord);
  }

  const fabricEntries = [];
  for (const library of fabricProfile?.libraries || []) {
    const coord = parseLibraryCoordinate(library.name);
    const libraryPath = resolveLibraryPath(libraryRoot, library);
    if (!coord || !libraryPath) continue;
    const entry = {
      coord,
      key: coordinateKey(coord),
      path: libraryPath,
      rules: library.rules || null,
      artifact: library.downloads?.artifact || null,
      source: 'fabric'
    };
    fabricEntries.push(entry);
    pathIndex.set(normalizePathKey(libraryPath), coord);
  }

  const vanillaVersions = new Map();
  for (const entry of vanillaEntries) {
    const current = vanillaVersions.get(entry.key);
    if (!current || compareLibraryVersions(entry.coord.version, current) > 0) {
      vanillaVersions.set(entry.key, entry.coord.version);
    }
  }
  const vanillaSelection = new Map();
  for (const [key, selectedVersion] of vanillaVersions) {
    vanillaSelection.set(key, {
      version: selectedVersion,
      entries: vanillaEntries.filter(entry => entry.key === key && entry.coord.version === selectedVersion)
    });
  }

  const guaranteedKeys = new Set(PROTECTED_VANILLA_LIBRARIES);
  const fabricKeys = new Set(fabricEntries.map(entry => entry.key));
  const fabricArtifactIds = new Set(fabricEntries.map(entry => entry.coord.artifactId));
  for (const entry of vanillaEntries) {
    if (fabricKeys.has(entry.key) || fabricArtifactIds.has(entry.coord.artifactId)) {
      guaranteedKeys.add(entry.key);
    }
  }

  return {
    version,
    gameRoot,
    libraryRoot,
    gameOs,
    nativesDir,
    pathIndex,
    vanillaEntries,
    fabricEntries,
    vanillaSelection,
    guaranteedKeys,
    logger,
    isModern: isModernMinecraftVersion(version),
    jnaDispatchExtracted: false
  };
}

function getKnownTargetVersion(key, context) {
  let version = context.vanillaSelection.get(key)?.version || null;
  for (const entry of context.fabricEntries) {
    if (entry.key !== key) continue;
    if (!version || compareLibraryVersions(entry.coord.version, version) > 0) {
      version = entry.coord.version;
    }
  }
  return version;
}

async function downloadVerifiedFile(url, destination, expectedSha1) {
  const response = await fetch(url, { signal: AbortSignal.timeout(120000) });
  if (!response.ok) throw new Error(`Не удалось скачать библиотеку (HTTP ${response.status}): ${url}`);
  const bytes = Buffer.from(await response.arrayBuffer());
  if (expectedSha1 && sha1(bytes).toLowerCase() !== String(expectedSha1).toLowerCase()) {
    throw new Error(`Контрольная сумма библиотеки не совпала: ${path.basename(destination)}`);
  }
  await fs.promises.mkdir(path.dirname(destination), { recursive: true });
  const temp = `${destination}.part-${process.pid}`;
  await fs.promises.writeFile(temp, bytes);
  try {
    await fs.promises.rm(destination, { force: true });
    await fs.promises.rename(temp, destination);
  } catch (error) {
    await fs.promises.unlink(temp).catch(() => {});
    throw error;
  }
}

async function ensureRequiredVanillaLibraries(context) {
  let downloaded = 0;
  for (const key of context.guaranteedKeys) {
    const selection = context.vanillaSelection.get(key);
    if (!selection) continue;
    const targetVersion = getKnownTargetVersion(key, context);
    if (targetVersion && targetVersion !== selection.version) continue;
    for (const entry of selection.entries) {
      if (!rulesAllowForHost(entry.rules, context.gameOs)) continue;
      const artifact = entry.artifact;
      if (!artifact?.url || !artifact?.path) continue;
      let valid = false;
      try {
        const existing = await fs.promises.readFile(entry.path);
        valid = !artifact.sha1 || sha1(existing).toLowerCase() === String(artifact.sha1).toLowerCase();
      } catch { /* download below */ }
      if (valid) continue;
      await downloadVerifiedFile(artifact.url, entry.path, artifact.sha1);
      downloaded++;
    }
  }
  return downloaded;
}

function dedupeClasspathEntries(classpathEntries, context) {
  const removed = [];
  const seenExact = new Set();
  const items = [];

  for (const raw of classpathEntries) {
    if (!raw) continue;
    const resolved = path.resolve(raw);
    const exactKey = normalizePathKey(resolved);
    if (seenExact.has(exactKey)) {
      removed.push(raw);
      continue;
    }
    seenExact.add(exactKey);
    const coord = context.pathIndex.get(exactKey) || parseLibraryPath(resolved, context.libraryRoot);
    items.push({
      raw,
      resolved,
      coord,
      key: coord ? coordinateKey(coord) : null
    });
  }

  const groups = new Map();
  for (const item of items) {
    if (!item.key) continue;
    if (!groups.has(item.key)) groups.set(item.key, []);
    groups.get(item.key).push(item);
  }

  const chosen = new Map();
  for (const key of context.guaranteedKeys) {
    if (groups.has(key)) continue;
    const vanilla = context.vanillaSelection.get(key);
    if (!vanilla) continue;
    const canonicalByCoord = new Map();
    for (const entry of vanilla.entries) {
      if (!rulesAllowForHost(entry.rules, context.gameOs) || !fs.existsSync(entry.path)) continue;
      canonicalByCoord.set(coordinateFullKey(entry.coord), entry.path);
    }
    if (!canonicalByCoord.size) continue;
    chosen.set(key, { targetVersion: vanilla.version, canonicalByCoord });
  }

  for (const [key, group] of groups) {
    const vanilla = context.vanillaSelection.get(key);
    let targetVersion = vanilla?.version || null;
    for (const item of group) {
      if (!targetVersion || compareLibraryVersions(item.coord.version, targetVersion) > 0) {
        targetVersion = item.coord.version;
      }
    }

    const vanillaForTarget = vanilla && vanilla.version === targetVersion ? vanilla.entries : [];
    const findVanillaPath = classifier => vanillaForTarget.find(entry =>
      (entry.coord.classifier || '') === (classifier || '') &&
      rulesAllowForHost(entry.rules, context.gameOs) &&
      fs.existsSync(entry.path)
    )?.path;

    const canonicalByCoord = new Map();
    for (const item of group) {
      if (item.coord.version !== targetVersion) continue;
      const fullKey = coordinateFullKey(item.coord);
      if (canonicalByCoord.has(fullKey)) continue;
      canonicalByCoord.set(fullKey, findVanillaPath(item.coord.classifier) || item.resolved);
    }

    if (context.guaranteedKeys.has(key)) {
      for (const entry of vanillaForTarget) {
        if (!rulesAllowForHost(entry.rules, context.gameOs)) continue;
        const fullKey = coordinateFullKey(entry.coord);
        if (!canonicalByCoord.has(fullKey) && fs.existsSync(entry.path)) {
          canonicalByCoord.set(fullKey, entry.path);
        }
      }
    }

    chosen.set(key, { targetVersion, canonicalByCoord });
  }

  const result = [];
  const emitted = new Set();
  for (const item of items) {
    if (!item.key) {
      const key = normalizePathKey(item.resolved);
      if (!emitted.has(key)) {
        emitted.add(key);
        result.push(item.raw);
      }
      continue;
    }
    const info = chosen.get(item.key);
    if (!info) {
      result.push(item.raw);
      continue;
    }
    if (item.coord.version !== info.targetVersion) {
      removed.push(item.raw);
      continue;
    }
    const fullKey = coordinateFullKey(item.coord);
    const canonical = info.canonicalByCoord.get(fullKey) || item.resolved;
    const canonicalKey = normalizePathKey(canonical);
    if (!emitted.has(canonicalKey)) {
      emitted.add(canonicalKey);
      result.push(canonical);
    } else if (normalizePathKey(item.resolved) !== canonicalKey) {
      removed.push(item.raw);
    }
    if (normalizePathKey(canonical) !== normalizePathKey(item.resolved)) {
      removed.push(item.raw);
    }
  }

  for (const info of chosen.values()) {
    for (const canonical of info.canonicalByCoord.values()) {
      const canonicalKey = normalizePathKey(canonical);
      if (!emitted.has(canonicalKey)) {
        emitted.add(canonicalKey);
        result.push(canonical);
      }
    }
  }

  return { entries: result, removed: [...new Set(removed)] };
}

function writeNativeFileSync(destination, data) {
  try {
    if (fs.statSync(destination).size === data.length) return false;
  } catch { /* write below */ }
  const temp = `${destination}.${process.pid}.tmp`;
  fs.writeFileSync(temp, data);
  try {
    try { fs.unlinkSync(destination); } catch (error) { if (error?.code !== 'ENOENT') { /* locked existing file */ } }
    fs.renameSync(temp, destination);
    return true;
  } catch (error) {
    try { fs.unlinkSync(temp); } catch { /* ignore */ }
    if (!fs.existsSync(destination)) throw error;
    return false;
  }
}

function extractNativeJar(jarPath, nativesDir) {
  let extracted = 0;
  const zip = new AdmZip(jarPath);
  for (const entry of zip.getEntries()) {
    if (entry.isDirectory) continue;
    const entryName = entry.entryName.replace(/\\/g, '/');
    if (entryName.toUpperCase().startsWith('META-INF/')) continue;
    const fileName = path.basename(entryName);
    if (!/\.(dll|so|dylib|jnilib)$/i.test(fileName)) continue;
    writeNativeFileSync(path.join(nativesDir, fileName), entry.getData());
    extracted++;
  }
  return extracted;
}

function extractJnaDispatch(jnaJarPath, nativesDir) {
  const archToken = process.arch === 'x64'
    ? 'x86-64'
    : process.arch === 'arm64'
      ? 'aarch64'
      : process.arch === 'ia32'
        ? 'x86'
        : process.arch;
  let platformEntry;
  if (process.platform === 'win32') {
    const windowsArch = process.arch === 'arm64' ? 'aarch64' : process.arch === 'ia32' ? 'x86' : 'x86-64';
    platformEntry = `com/sun/jna/win32-${windowsArch}/jnidispatch.dll`;
  } else if (process.platform === 'darwin') {
    platformEntry = `com/sun/jna/darwin-${archToken}/libjnidispatch.jnilib`;
  } else {
    platformEntry = `com/sun/jna/linux-${archToken}/libjnidispatch.so`;
  }

  const zip = new AdmZip(jnaJarPath);
  const entry = zip.getEntry(platformEntry);
  if (!entry) return false;
  const data = entry.getData();
  const targetNames = [path.basename(platformEntry)];
  if (process.platform === 'darwin') targetNames.push('libjnidispatch.dylib');
  for (const targetName of targetNames) {
    writeNativeFileSync(path.join(nativesDir, targetName), data);
  }
  return true;
}

function extractModernNatives(context, classpathEntries) {
  if (!context.isModern) return;
  const seenJars = new Set();
  for (const entryPath of classpathEntries || []) {
    const resolved = path.resolve(entryPath);
    const normalized = normalizePathKey(resolved);
    if (seenJars.has(normalized)) continue;
    seenJars.add(normalized);
    if (!fs.existsSync(resolved)) continue;
    const coord = context.pathIndex.get(normalized) || parseLibraryPath(resolved, context.libraryRoot);
    if (!coord) continue;
    try {
      if (coord.classifier && nativeClassifierMatchesHost(coord.classifier)) {
        extractNativeJar(resolved, context.nativesDir);
      }
      if (coordinateKey(coord) === 'net.java.dev.jna:jna' && !coord.classifier) {
        if (extractJnaDispatch(resolved, context.nativesDir)) {
          context.jnaDispatchExtracted = true;
        }
      }
    } catch (error) {
      context.logger(`[PERRY] Не удалось распаковать нативную библиотеку ${path.basename(resolved)}: ${error.message}`);
    }
  }
}

function applyLaunchArgumentsFix(launchArguments, context) {
  let classpathEntries = null;
  const classpathTokenIndex = launchArguments.findIndex(arg => arg === '-cp' || arg === '-classpath');
  if (classpathTokenIndex !== -1 && classpathTokenIndex + 1 < launchArguments.length) {
    const separator = process.platform === 'win32' ? ';' : ':';
    const originalEntries = String(launchArguments[classpathTokenIndex + 1]).split(separator).filter(Boolean);
    try {
      const deduped = dedupeClasspathEntries(originalEntries, context);
      classpathEntries = deduped.entries;
      launchArguments[classpathTokenIndex + 1] = deduped.entries.join(separator);
      if (deduped.removed.length) {
        context.logger(`[PERRY] Classpath: исключены дубликаты/старые версии библиотек: ${deduped.removed.map(item => path.basename(item)).join(', ')}`);
      }
    } catch (error) {
      classpathEntries = originalEntries;
      context.logger(`[PERRY] Не удалось очистить classpath от дублей: ${error.message}`);
    }
  }

  if (context.isModern) {
    try {
      extractModernNatives(context, classpathEntries);
    } catch (error) {
      context.logger(`[PERRY] Не удалось распаковать natives: ${error.message}`);
    }
  }

  const properties = [
    `-Djava.library.path=${context.nativesDir}`,
    `-Djna.tmpdir=${context.nativesDir}`,
    `-Dorg.lwjgl.system.SharedLibraryExtractPath=${context.nativesDir}`,
    `-Dio.netty.native.workdir=${context.nativesDir}`
  ];
  if (context.jnaDispatchExtracted) {
    properties.push(`-D${JNA_BOOT_LIBRARY_PATH_KEY}=${context.nativesDir}`);
  }

  for (let index = launchArguments.length - 1; index >= 0; index--) {
    const arg = launchArguments[index];
    if (typeof arg !== 'string') continue;
    if (LAUNCH_JVM_PROPERTIES.some(name => arg.startsWith(`-D${name}=`))) {
      launchArguments.splice(index, 1);
    }
  }

  let insertAt = launchArguments.findIndex(arg => arg === '-cp' || arg === '-classpath');
  if (insertAt === -1) insertAt = 0;
  launchArguments.splice(insertAt, 0, ...properties);
}

async function launchMinecraft({ version, username = 'Player', javaPath = '', memory = 4096, gameDirectory = '', serverAddress = '', onProgress = () => {}, onLog = () => {}, onExitError = () => {}, onExit = () => {} }) {
  if (!SUPPORTED.has(version)) throw new Error(`Minecraft ${version} не поддерживается.`);
  const safeUsername = String(username).replace(/[^A-Za-z0-9_]/g, '').slice(0, 16) || 'Player';
  const home = os.homedir();
  const base = path.join(home, '.perryvisuals');
  const gameRoot = gameDirectory ? path.join(gameDirectory, version) : path.join(base, 'game', version);
  await fs.promises.mkdir(gameRoot, { recursive: true });

  const manualJavaPath = resolveManualJavaPath(javaPath);
  let runtime;
  if (manualJavaPath) {
    runtime = { javawPath: manualJavaPath, javaPath: getConsoleJavaPath(manualJavaPath), major: version === '1.16.5' ? 8 : 21 };
    onProgress({ stage: 'java', percent: 18, message: 'Используется указанная Java...' });
  } else {
    runtime = await ensureJavaForMinecraft(version, onProgress);
  }
  const selectedJavaPath = runtime.javawPath;
  const installerJavaPath = runtime.javaPath || getConsoleJavaPath(selectedJavaPath);

  onProgress({ stage: 'mod', percent: 20, message: 'Проверка мода PERRY Visuals...' });
  const synced = await syncModForVersion(version, home);
  onProgress({ stage: 'fabric', percent: 35, message: 'Проверка Fabric...' });
  if (!synced.filePath || !fs.existsSync(synced.filePath)) {
    throw new Error(`Для Minecraft ${version} нет готового мода PERRY Visuals. Мод не найден.`);
  }

  const vanilla = await ensureVanillaVersion(gameRoot, version, onProgress);
  const fabric = await ensureFabric(gameRoot, version, installerJavaPath);
  onProgress({ stage: 'files', percent: 62, message: 'Подготовка файлов игры...' });
  const modsDir = path.join(gameRoot, 'mods');
  await fs.promises.mkdir(modsDir, { recursive: true });
  const installedJar = path.join(modsDir, path.basename(synced.filePath));
  await fs.promises.copyFile(synced.filePath, installedJar);

  const optimized = await prepareOptimizationMods(version, modsDir, onProgress);
  console.log(`[PERRY FPS] Installed ${optimized.count} optimization/dependency mods for ${version}.`);

  const launcher = new Client();
  const logBuffer = [];
  const appendLog = value => {
    const line = String(value ?? '').trim();
    if (!line) return;
    logBuffer.push(line);
    while (logBuffer.join('\n').length > 30000) logBuffer.shift();
    onLog(line);
  };
  launcher.on('debug', message => { console.log('[Minecraft]', message); appendLog(message); });
  launcher.on('data', message => { console.log('[Minecraft]', message); appendLog(message); });
  launcher.on('progress', progress => {
    console.log('[Minecraft progress]', progress);
    const total = Number(progress?.total) || 0;
    const current = Number(progress?.loaded) || 0;
    const percent = total > 0 ? Math.min(98, 86 + Math.round(current / total * 12)) : 88;
    onProgress({ stage: 'download', percent, message: progress?.type || 'Загрузка файлов Minecraft...' });
  });

  const nativesDir = ensureSafeRuntimeDirectory(version, gameRoot);
  const launchLibraryContext = buildLaunchLibraryContext({
    gameRoot,
    version,
    vanillaInfo: vanilla.versionInfo,
    fabricProfile: fabric.profile,
    nativesDir,
    logger: message => { console.log(message); appendLog(message); }
  });
  onProgress({ stage: 'files', percent: 84, message: 'Проверка библиотек Java и natives...' });
  try {
    const librariesDownloaded = await ensureRequiredVanillaLibraries(launchLibraryContext);
    if (librariesDownloaded > 0) {
      console.log(`[PERRY] Ensured ${librariesDownloaded} required vanilla libraries.`);
    }
  } catch (error) {
    throw new Error(`Не удалось подготовить библиотеки Minecraft: ${error.message}`);
  }
  launcher.on('arguments', launchArguments => {
    try {
      applyLaunchArgumentsFix(launchArguments, launchLibraryContext);
    } catch (error) {
      console.error('[PERRY] Не удалось применить исправление аргументов запуска:', error);
      appendLog(`Не удалось применить исправление аргументов запуска: ${error.message}`);
    }
  });

  const authorization = await Authenticator.getAuth(safeUsername);
  const customArgs = [
    '-XX:+UseG1GC', '-XX:MaxGCPauseMillis=50', '-XX:+ParallelRefProcEnabled',
    '-XX:+DisableExplicitGC', '-XX:G1ReservePercent=20',
    '-XX:InitiatingHeapOccupancyPercent=15', '-XX:G1HeapRegionSize=8M',
    '-XX:+UseStringDeduplication'
  ];
  const quickServer = String(serverAddress || '').trim();
  if (quickServer) {
    const [rawHost, rawPort] = quickServer.split(':');
    const host = rawHost.replace(/[^A-Za-z0-9._-]/g, '');
    const port = Number(rawPort || 25565);
    if (host) {
      if (version === '1.16.5') {
        customArgs.push('--server', host, '--port', String(Number.isFinite(port) && port > 0 && port < 65536 ? port : 25565));
      } else {
        customArgs.push('--quickPlayMultiplayer', Number.isFinite(port) && port > 0 && port < 65536 && port !== 25565 ? `${host}:${port}` : host);
      }
    }
  }
  const options = {
    authorization,
    root: gameRoot,
    javaPath: selectedJavaPath,
    version: { number: version, type: 'release', custom: fabric.profileId },
    memory: { max: `${Math.max(2048, Math.min(Number(memory) || 4096, 16384))}M`, min: '1G' },
    overrides: { natives: nativesDir },
    customArgs
  };

  onProgress({ stage: 'launch', percent: 85, message: 'Запуск Minecraft...' });
  let child;
  try {
    child = await launcher.launch(options);
  } catch (error) {
    const latestLog = await readLatestLog(gameRoot);
    throw buildLaunchError(`Не удалось запустить Minecraft: ${error?.message || error}`, logBuffer.join('\n'), latestLog);
  }
  if (!child || typeof child.once !== 'function') {
    const latestLog = await readLatestLog(gameRoot);
    throw buildLaunchError('minecraft-launcher-core не вернул процесс Minecraft. Проверьте выбранную Java и целостность файлов.', logBuffer.join('\n'), latestLog);
  }

  child.stdout?.on('data', chunk => appendLog(chunk.toString()));
  child.stderr?.on('data', chunk => appendLog(chunk.toString()));
  child.once('error', async error => {
    appendLog(`Ошибка процесса Java: ${error.message}`);
    const latestLog = await readLatestLog(gameRoot);
    const msg = buildLaunchError(`Ошибка запуска Minecraft: ${error.message}`, logBuffer.join('\n'), latestLog).message;
    onExitError(msg);
    onExit({ code: 1, error: msg });
  });
  child.once('close', async code => {
    if (code !== 0) {
      const latestLog = await readLatestLog(gameRoot);
      const detail = buildLaunchError(`Minecraft завершился с кодом ${code}.`, logBuffer.join('\n'), latestLog).message;
      console.error(detail);
      onExitError(detail);
    }
    onExit({ code: code ?? 0 });
  });
  onProgress({ stage: 'done', percent: 100, message: 'Minecraft запущен.' });

  return {
    status: 'launched', version, username: safeUsername, loader: 'Fabric',
    loaderVersion: fabric.loaderVersion, modVersion: synced.modVersion,
    gameRoot, javaPath: selectedJavaPath, javaMajor: runtime.major,
    optimizationMods: optimized.installed,
    message: `Minecraft ${version} запущен через Fabric и Java ${runtime.major}.`
  };
}

module.exports = {
  launchMinecraft,
  ensureVanillaVersion,
  ensureFabric,
  ensureSafeRuntimeDirectory,
  buildLaunchLibraryContext,
  ensureRequiredVanillaLibraries,
  dedupeClasspathEntries,
  applyLaunchArgumentsFix
};
