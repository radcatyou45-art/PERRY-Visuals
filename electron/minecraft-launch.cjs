const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const { spawn } = require('node:child_process');
const crypto = require('node:crypto');
const { Client, Authenticator } = require('minecraft-launcher-core');
const { syncModForVersion } = require('./mod-sync.cjs');
const { prepareOptimizationMods } = require('./optimization-mods.cjs');
const { ensureJavaForMinecraft } = require('./java-runtime.cjs');

const SUPPORTED = new Set(['1.16.5', '1.21.4', '1.21.11']);
const FABRIC_META = 'https://meta.fabricmc.net';
const MOJANG_VERSION_MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const INSTALLER_DIR = path.join(os.homedir(), '.perryvisuals', 'cache');
const LAUNCHER_CONFIG = path.join(os.homedir(), '.perryvisuals', 'launcher_config.json');

function resolveManualJavaPath(requestedPath) {
  const candidate = String(requestedPath || '').trim();
  if (!candidate) return null;
  if (!fs.existsSync(candidate) || !fs.statSync(candidate).isFile()) {
    throw new Error(`Указанный путь к Java не существует или не является файлом: ${candidate}`);
  }
  if (!['javaw.exe', 'java.exe'].includes(path.basename(candidate).toLowerCase())) {
    throw new Error('Укажите полный путь именно к javaw.exe (или java.exe).');
  }
  return candidate;
}

function getConsoleJavaPath(javawPath) {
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
  if (!output && !latestLog) parts.push('\nJava не вернула подробный stderr. Проверьте, что указана совместимая Java и что файлы игры доступны.');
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

/**
 * Install Mojang's official vanilla version metadata and client JAR.
 * Fabric's profile inherits this version; MCLC reads downloads.client from it.
 */
async function ensureVanillaVersion(root, mcVersion, onProgress = () => {}) {
  onProgress({ stage: 'vanilla', percent: 42, message: `Проверяем ванильный Minecraft ${mcVersion}…` });
  const manifest = await getJson(MOJANG_VERSION_MANIFEST);
  const manifestEntry = manifest.versions?.find(entry => entry.id === mcVersion && entry.type === 'release');
  if (!manifestEntry?.url) throw new Error(`Minecraft ${mcVersion} отсутствует в официальном version_manifest_v2.json Mojang.`);

  const versionInfo = await getJson(manifestEntry.url);
  if (versionInfo.id !== mcVersion) throw new Error(`Mojang вернул метаданные версии ${versionInfo.id}, ожидалась ${mcVersion}.`);
  const client = versionInfo.downloads?.client;
  if (!client?.url || !client?.sha1) {
    throw new Error(`В официальном JSON Minecraft ${mcVersion} отсутствует downloads.client.url или downloads.client.sha1.`);
  }

  const versionDir = path.join(root, 'versions', mcVersion);
  const versionJsonPath = path.join(versionDir, `${mcVersion}.json`);
  const clientJarPath = path.join(versionDir, `${mcVersion}.jar`);
  await fs.promises.mkdir(versionDir, { recursive: true });
  // Always refresh this small metadata file so downloads.client is guaranteed to exist.
  await writeJsonAtomic(versionJsonPath, versionInfo);

  let validJar = false;
  try {
    const existing = await fs.promises.readFile(clientJarPath);
    validJar = sha1(existing).toLowerCase() === String(client.sha1).toLowerCase();
  } catch { /* Missing or unreadable client JAR: download it below. */ }

  if (!validJar) {
    onProgress({ stage: 'vanilla', percent: 48, message: `Скачиваем клиент Minecraft ${mcVersion}…` });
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

  // Final sanity check: the exact vanilla JSON MCLC resolves must expose downloads.client.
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
    // Do not pass -noprofile: the installer must create the version JSON consumed by MCLC.
    await runInstaller(javaPath, installerPath, ['client', '-dir', root, '-mcversion', mcVersion, '-loader', loaderVersion]);
  }

  if (!fs.existsSync(profileFile)) {
    throw new Error(`Fabric Installer завершился, но профиль ${profileId} не найден.`);
  }

  let profile;
  try { profile = JSON.parse(await fs.promises.readFile(profileFile, 'utf8')); }
  catch (error) { throw new Error(`Не удалось прочитать профиль Fabric ${profileId}: ${error.message}`); }
  // Keep the installed Fabric profile, but make its parent version explicit and correct.
  if (profile.inheritsFrom !== mcVersion) {
    profile.inheritsFrom = mcVersion;
    await writeJsonAtomic(profileFile, profile);
  }
  if (!profile.mainClass || !profile.inheritsFrom) {
    throw new Error(`Профиль Fabric ${profileId} неполный: отсутствует mainClass или inheritsFrom.`);
  }
  return { profileId, loaderVersion, profileFile };
}

async function launchMinecraft({ version, username = 'Player', javaPath = '', memory = 4096, gameDirectory = '', onProgress = () => {}, onLog = () => {}, onExitError = () => {} }) {
  if (!SUPPORTED.has(version)) throw new Error(`Minecraft ${version} не поддерживается.`);
  const safeUsername = String(username).replace(/[^A-Za-z0-9_]/g, '').slice(0, 16) || 'Player';
  const home = os.homedir();
  const base = path.join(home, '.perryvisuals');
  const gameRoot = gameDirectory ? path.join(gameDirectory, version) : path.join(base, 'game', version);
  await fs.promises.mkdir(gameRoot, { recursive: true });

  // Prefer an explicitly configured Java; otherwise install the matching portable Temurin JRE.
  const manualJavaPath = resolveManualJavaPath(javaPath);
  let runtime;
  if (manualJavaPath) {
    runtime = { javawPath: manualJavaPath, javaPath: getConsoleJavaPath(manualJavaPath), major: version === '1.16.5' ? 8 : 21 };
    onProgress({ stage: 'java', percent: 18, message: 'Используем Java из настроек…' });
  } else {
    runtime = await ensureJavaForMinecraft(version, onProgress);
  }
  const selectedJavaPath = runtime.javawPath;
  const installerJavaPath = runtime.javaPath || getConsoleJavaPath(selectedJavaPath);

  // Sync and verify the published JAR before touching the game's mods directory.
  onProgress({ stage: 'mod', percent: 20, message: 'Проверяем мод PERRY Visuals…' });
  const synced = await syncModForVersion(version, home);
  onProgress({ stage: 'fabric', percent: 35, message: 'Проверяем Fabric…' });
  if (!synced.filePath || !fs.existsSync(synced.filePath)) {
    throw new Error(`Для Minecraft ${version} нет опубликованного мода PERRY Visuals. Игра не запущена.`);
  }

  // MCLC expects the vanilla parent JSON (including downloads.client) to exist before loading Fabric.
  await ensureVanillaVersion(gameRoot, version, onProgress);
  const fabric = await ensureFabric(gameRoot, version, installerJavaPath);
  onProgress({ stage: 'files', percent: 62, message: 'Подготавливаем игровые файлы…' });
  const modsDir = path.join(gameRoot, 'mods');
  await fs.promises.mkdir(modsDir, { recursive: true });
  const installedJar = path.join(modsDir, path.basename(synced.filePath));
  await fs.promises.copyFile(synced.filePath, installedJar);

  // Install verified, version-matched optimization mods from Modrinth.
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
    onProgress({ stage: 'download', percent, message: progress?.type || 'Загрузка файлов Minecraft…' });
  });
  const authorization = await Authenticator.getAuth(safeUsername);
  const options = {
    authorization,
    root: gameRoot,
    javaPath: selectedJavaPath,
    version: { number: version, type: 'release', custom: fabric.profileId },
    memory: { max: `${Math.max(2048, Math.min(Number(memory) || 4096, 16384))}M`, min: '1G' },
    customArgs: [
      '-XX:+UseG1GC', '-XX:MaxGCPauseMillis=50', '-XX:+ParallelRefProcEnabled',
      '-XX:+DisableExplicitGC', '-XX:G1ReservePercent=20',
      '-XX:InitiatingHeapOccupancyPercent=15', '-XX:G1HeapRegionSize=8M',
      '-XX:+UseStringDeduplication'
    ]
  };

  onProgress({ stage: 'launch', percent: 85, message: 'Запускаем Minecraft…' });
  let child;
  try {
    child = await launcher.launch(options);
  } catch (error) {
    const latestLog = await readLatestLog(gameRoot);
    throw buildLaunchError(`Не удалось запустить Minecraft: ${error?.message || error}`, logBuffer.join('\n'), latestLog);
  }
  if (!child || typeof child.once !== 'function') {
    const latestLog = await readLatestLog(gameRoot);
    throw buildLaunchError('minecraft-launcher-core не вернул процесс Minecraft. Проверьте выбранную Java и параметры запуска.', logBuffer.join('\n'), latestLog);
  }

  child.stdout?.on('data', chunk => appendLog(chunk.toString()));
  child.stderr?.on('data', chunk => appendLog(chunk.toString()));
  child.once('error', async error => {
    appendLog(`Ошибка процесса Java: ${error.message}`);
    const latestLog = await readLatestLog(gameRoot);
    onExitError(buildLaunchError(`Ошибка процесса Minecraft: ${error.message}`, logBuffer.join('\n'), latestLog).message);
  });
  child.once('close', async code => {
    if (code !== 0) {
      const latestLog = await readLatestLog(gameRoot);
      const detail = buildLaunchError(`Minecraft завершился с кодом ${code}.`, logBuffer.join('\n'), latestLog).message;
      console.error(detail);
      onExitError(detail);
    }
  });
  onProgress({ stage: 'done', percent: 100, message: 'Minecraft запущен.' });

  return {
    status: 'launched', version, username: safeUsername, loader: 'Fabric',
    loaderVersion: fabric.loaderVersion, modVersion: synced.modVersion,
    gameRoot, javaPath: selectedJavaPath, javaMajor: runtime.major,
    optimizationMods: optimized.installed,
    message: `Minecraft ${version} запущен через Fabric с Java ${runtime.major}.`
  };
}

module.exports = { launchMinecraft, ensureVanillaVersion, ensureFabric };
