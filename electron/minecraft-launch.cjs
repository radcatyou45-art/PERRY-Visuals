const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const { spawn } = require('node:child_process');
const { Client, Authenticator } = require('minecraft-launcher-core');
const { syncModForVersion } = require('./mod-sync.cjs');

const SUPPORTED = new Set(['1.16.5', '1.21.4', '1.21.11']);
const FABRIC_META = 'https://meta.fabricmc.net';
const INSTALLER_DIR = path.join(os.homedir(), '.perryvisuals', 'cache');
const LAUNCHER_CONFIG = path.join(os.homedir(), '.perryvisuals', 'launcher_config.json');

function resolveJavaPath(version, requestedPath) {
  try {
    const config = JSON.parse(fs.readFileSync(LAUNCHER_CONFIG, 'utf8'));
    const configured = config?.javaPaths?.[version];
    if (typeof configured === 'string' && configured.trim()) return configured;
  } catch {}
  return requestedPath || 'java';
}

async function getJson(url) {
  const response = await fetch(url, { signal: AbortSignal.timeout(30000) });
  if (!response.ok) throw new Error(`Fabric Meta вернул HTTP ${response.status}: ${url}`);
  return response.json();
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
  if (fs.existsSync(profileFile)) return { profileId, loaderVersion };

  const installers = await getJson(`${FABRIC_META}/v2/versions/installer`);
  const installer = installers.find(item => item.stable) || installers[0];
  if (!installer?.version) throw new Error('Не удалось определить версию Fabric Installer.');
  const installerPath = path.join(INSTALLER_DIR, `fabric-installer-${installer.version}.jar`);
  if (!fs.existsSync(installerPath)) {
    await downloadFile(`https://maven.fabricmc.net/net/fabricmc/fabric-installer/${installer.version}/fabric-installer-${installer.version}.jar`, installerPath);
  }
  await runInstaller(javaPath, installerPath, ['client', '-dir', root, '-mcversion', mcVersion, '-loader', loaderVersion, '-noprofile']);
  if (!fs.existsSync(profileFile)) {
    // Some installer releases create the profile even when -noprofile is ignored; search exact id.
    const candidate = path.join(root, 'versions', profileId, `${profileId}.json`);
    if (!fs.existsSync(candidate)) throw new Error('Fabric Installer завершился, но профиль Fabric не найден.');
  }
  return { profileId, loaderVersion };
}

async function launchMinecraft({ version, username = 'Player', javaPath = 'java', memory = 4096 }) {
  if (!SUPPORTED.has(version)) throw new Error(`Minecraft ${version} не поддерживается.`);
  const safeUsername = String(username).replace(/[^A-Za-z0-9_]/g, '').slice(0, 16) || 'Player';
  const home = os.homedir();
  const base = path.join(home, '.perryvisuals');
  const gameRoot = path.join(base, 'game', version);
  const selectedJavaPath = resolveJavaPath(version, javaPath);
  await fs.promises.mkdir(gameRoot, { recursive: true });

  // Sync and verify the published JAR before touching the game's mods directory.
  const synced = await syncModForVersion(version, home);
  if (!synced.filePath || !fs.existsSync(synced.filePath)) {
    throw new Error(`Для Minecraft ${version} нет опубликованного мода PERRY Visuals. Игра не запущена.`);
  }

  const fabric = await ensureFabric(gameRoot, version, selectedJavaPath);
  const modsDir = path.join(gameRoot, 'mods');
  await fs.promises.mkdir(modsDir, { recursive: true });
  const installedJar = path.join(modsDir, path.basename(synced.filePath));
  await fs.promises.copyFile(synced.filePath, installedJar);

  const launcher = new Client();
  launcher.on('debug', message => console.log('[Minecraft]', message));
  launcher.on('data', message => console.log('[Minecraft]', message));
  launcher.on('progress', progress => console.log('[Minecraft progress]', progress));
  const authorization = await Authenticator.getAuth(safeUsername);
  const options = {
    authorization,
    root: gameRoot,
    javaPath: selectedJavaPath,
    version: { number: fabric.profileId, type: 'release' },
    memory: { max: `${Math.max(2048, Math.min(Number(memory) || 4096, 16384))}M`, min: '1G' },
    customArgs: []
  };

  const child = await launcher.launch(options);
  if (!child || typeof child.once !== 'function') {
    throw new Error('minecraft-launcher-core не вернул процесс Minecraft. Проверьте установленную Java.');
  }
  child.once('close', code => { if (code !== 0) console.error(`Minecraft завершился с кодом ${code}.`); });

  return {
    status: 'launched', version, username: safeUsername, loader: 'Fabric',
    loaderVersion: fabric.loaderVersion, modVersion: synced.modVersion,
    gameRoot, message: `Minecraft ${version} запущен через Fabric.`
  };
}

module.exports = { launchMinecraft };
