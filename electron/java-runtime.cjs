const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const crypto = require('node:crypto');
const { spawn } = require('node:child_process');
const { pipeline } = require('node:stream/promises');
const { Readable } = require('node:stream');

const JAVA_ROOT = path.join(os.homedir(), '.perryvisuals', 'java');
const CACHE_ROOT = path.join(os.homedir(), '.perryvisuals', 'cache', 'java');
const JAVA_MAJOR_BY_MC = Object.freeze({ '1.16.5': 8, '1.21.4': 21, '1.21.11': 21 });

function requiredMajorForMinecraft(mcVersion) {
  const major = JAVA_MAJOR_BY_MC[mcVersion];
  if (!major) throw new Error(`Неизвестная версия Minecraft: ${mcVersion}`);
  return major;
}

function javaPaths(major) {
  const root = path.join(JAVA_ROOT, `temurin-${major}`);
  return {
    root,
    marker: path.join(root, 'perry-java.json'),
    archive: path.join(CACHE_ROOT, `temurin-${major}-windows-x64.zip`)
  };
}

async function getTemurinAsset(major) {
  const url = `https://api.adoptium.net/v3/assets/latest/${major}/hotspot?architecture=x64&image_type=jre&os=windows&vendor=eclipse`;
  const response = await fetch(url, { signal: AbortSignal.timeout(30000), headers: { accept: 'application/json' } });
  if (!response.ok) throw new Error(`Adoptium API вернул HTTP ${response.status} при поиске Java ${major}.`);
  const assets = await response.json();
  const asset = Array.isArray(assets) ? assets.find(item => item?.binary?.package?.link && item?.binary?.package?.checksum) : null;
  if (!asset) throw new Error(`Adoptium не вернул Windows x64 JRE Java ${major}.`);
  return {
    url: asset.binary.package.link,
    checksum: String(asset.binary.package.checksum).toLowerCase(),
    name: asset.binary.package.name || `temurin-${major}.zip`,
    version: asset.version?.semver || asset.version?.openjdk_version || String(major)
  };
}

async function downloadAndVerify(asset, destination, onProgress = () => {}) {
  await fs.promises.mkdir(path.dirname(destination), { recursive: true });
  const response = await fetch(asset.url, { signal: AbortSignal.timeout(15 * 60 * 1000), redirect: 'follow' });
  if (!response.ok || !response.body) throw new Error(`Не удалось скачать Temurin: HTTP ${response.status}.`);
  const total = Number(response.headers.get('content-length')) || 0;
  let received = 0;
  const hash = crypto.createHash('sha256');
  const meter = new (require('node:stream').Transform)({
    transform(chunk, _encoding, callback) {
      received += chunk.length;
      hash.update(chunk);
      if (total) onProgress({ received, total, percent: Math.min(95, Math.round(received / total * 95)) });
      callback(null, chunk);
    }
  });
  const temp = `${destination}.part`;
  try {
    await pipeline(Readable.fromWeb(response.body), meter, fs.createWriteStream(temp));
    const actual = hash.digest('hex').toLowerCase();
    if (actual !== asset.checksum) throw new Error(`Проверка SHA-256 Java ${asset.version} не пройдена. Ожидалось ${asset.checksum}, получено ${actual}.`);
    await fs.promises.rename(temp, destination);
  } catch (error) {
    await fs.promises.rm(temp, { force: true }).catch(() => {});
    throw error;
  }
}

function extractZip(archive, destination) {
  return new Promise((resolve, reject) => {
    const child = spawn('tar.exe', ['-xf', archive, '-C', destination], { windowsHide: true });
    let output = '';
    child.stdout?.on('data', chunk => { output += chunk.toString(); });
    child.stderr?.on('data', chunk => { output += chunk.toString(); });
    child.once('error', error => reject(new Error(`Не удалось распаковать Java ZIP через tar.exe: ${error.message}`)));
    child.once('close', code => code === 0 ? resolve() : reject(new Error(`Распаковка Java завершилась с кодом ${code}. ${output.slice(-3000)}`)));
  });
}

async function findJavaExecutables(root) {
  const matches = [];
  async function walk(dir, depth = 0) {
    if (depth > 8) return;
    let entries;
    try { entries = await fs.promises.readdir(dir, { withFileTypes: true }); } catch { return; }
    for (const entry of entries) {
      const full = path.join(dir, entry.name);
      if (entry.isFile() && entry.name.toLowerCase() === 'javaw.exe') matches.push(full);
      else if (entry.isDirectory()) await walk(full, depth + 1);
    }
  }
  await walk(root);
  return matches[0] || null;
}

async function getInstalledJava(major) {
  const paths = javaPaths(major);
  try {
    const marker = JSON.parse(await fs.promises.readFile(paths.marker, 'utf8'));
    if (marker.major === major && marker.javawPath && fs.existsSync(marker.javawPath)) {
      const javaExe = path.join(path.dirname(marker.javawPath), 'java.exe');
      return { major, javawPath: marker.javawPath, javaPath: fs.existsSync(javaExe) ? javaExe : marker.javawPath, root: paths.root, version: marker.version || String(major) };
    }
  } catch {}
  const javawPath = await findJavaExecutables(paths.root);
  if (!javawPath) return null;
  const javaExe = path.join(path.dirname(javawPath), 'java.exe');
  return { major, javawPath, javaPath: fs.existsSync(javaExe) ? javaExe : javawPath, root: paths.root, version: String(major) };
}

async function ensureJavaForMinecraft(mcVersion, onProgress = () => {}) {
  if (process.platform !== 'win32' || process.arch !== 'x64') {
    throw new Error('Автоматическая установка Temurin сейчас настроена для Windows x64. Укажите Java вручную в настройках.');
  }
  const major = requiredMajorForMinecraft(mcVersion);
  const installed = await getInstalledJava(major);
  if (installed) {
    onProgress({ stage: 'java', percent: 18, message: `Java ${major} уже установлена.` });
    return installed;
  }

  const paths = javaPaths(major);
  const tempRoot = `${paths.root}.installing`;
  onProgress({ stage: 'java', percent: 3, message: `Получаем Java ${major} от Adoptium…` });
  const asset = await getTemurinAsset(major);
  onProgress({ stage: 'java', percent: 5, message: `Скачиваем Temurin Java ${major}…` });
  await downloadAndVerify(asset, paths.archive, p => onProgress({
    stage: 'java', percent: 5 + Math.round((p.percent || 0) * 0.75),
    message: `Скачиваем Java ${major}… ${p.percent || 0}%`
  }));

  await fs.promises.rm(tempRoot, { recursive: true, force: true });
  await fs.promises.mkdir(tempRoot, { recursive: true });
  onProgress({ stage: 'java', percent: 80, message: `Распаковываем Java ${major}…` });
  await extractZip(paths.archive, tempRoot);
  const extractedJavaw = await findJavaExecutables(tempRoot);
  if (!extractedJavaw) {
    await fs.promises.rm(tempRoot, { recursive: true, force: true });
    throw new Error(`В архиве Temurin Java ${major} не найден bin\\javaw.exe.`);
  }

  await fs.promises.rm(paths.root, { recursive: true, force: true });
  await fs.promises.rename(tempRoot, paths.root);
  const relativeJavaw = path.relative(tempRoot, extractedJavaw);
  const javawPath = path.join(paths.root, relativeJavaw);
  const javaExe = path.join(path.dirname(javawPath), 'java.exe');
  const marker = { major, version: asset.version, archive: asset.name, sha256: asset.checksum, javawPath, installedAt: new Date().toISOString() };
  await fs.promises.writeFile(paths.marker, JSON.stringify(marker, null, 2), 'utf8');
  if (!fs.existsSync(javawPath)) throw new Error('Java распакована, но javaw.exe не найден по итоговому пути.');
  onProgress({ stage: 'java', percent: 90, message: `Java ${major} установлена.` });
  return { major, javawPath, javaPath: fs.existsSync(javaExe) ? javaExe : javawPath, root: paths.root, version: asset.version };
}

async function installJavaForMinecraft(mcVersion, onProgress = () => {}) {
  const major = requiredMajorForMinecraft(mcVersion);
  const installed = await getInstalledJava(major);
  if (installed) { onProgress({ stage: 'java', percent: 100, message: `Java ${major} уже установлена.` }); return { ...installed, alreadyInstalled: true }; }
  const result = await ensureJavaForMinecraft(mcVersion, onProgress);
  onProgress({ stage: 'java', percent: 100, message: `Java ${major} готова к запуску.` });
  return { ...result, alreadyInstalled: false };
}

module.exports = { JAVA_MAJOR_BY_MC, requiredMajorForMinecraft, getInstalledJava, ensureJavaForMinecraft, installJavaForMinecraft };
