const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

const API = 'https://api.modrinth.com/v2';
const USER_AGENT = 'PERRY-Visuals/1.2.0 (Minecraft launcher)';
const OPTIMIZATION_MODS = [
  { slug: 'sodium', label: 'Sodium' },
  { slug: 'lithium', label: 'Lithium' },
  { slug: 'ferrite-core', label: 'FerriteCore' },
  { slug: 'entityculling', label: 'Entity Culling' }
];
const MAX_MOD_BYTES = 100 * 1024 * 1024;

async function getJson(url) {
  const response = await fetch(url, {
    headers: { 'User-Agent': USER_AGENT, 'Accept': 'application/json' },
    signal: AbortSignal.timeout(30000)
  });
  if (!response.ok) throw new Error(`Modrinth API: HTTP ${response.status} (${url})`);
  return response.json();
}

function versionQuery(slug, gameVersion) {
  const params = new URLSearchParams({
    loaders: JSON.stringify(['fabric']),
    game_versions: JSON.stringify([gameVersion])
  });
  return `${API}/project/${encodeURIComponent(slug)}/version?${params}`;
}

async function latestCompatibleVersion(slug, gameVersion) {
  const versions = await getJson(versionQuery(slug, gameVersion));
  const compatible = versions
    .filter(v => v.status === 'listed' && v.version_type === 'release' && v.loaders?.includes('fabric') && v.game_versions?.includes(gameVersion))
    .sort((a, b) => Date.parse(b.date_published || 0) - Date.parse(a.date_published || 0));
  return compatible[0] || null;
}

function primaryJar(version) {
  const files = Array.isArray(version?.files) ? version.files : [];
  return files.find(file => file.primary && file.filename?.toLowerCase().endsWith('.jar'))
    || files.find(file => file.filename?.toLowerCase().endsWith('.jar'))
    || null;
}

async function downloadVerified(file, destination) {
  if (!file?.url || !file?.filename || path.basename(file.filename) !== file.filename || !file.filename.toLowerCase().endsWith('.jar')) {
    throw new Error('Modrinth вернул некорректный JAR-файл.');
  }
  const url = new URL(file.url);
  if (url.protocol !== 'https:' || !['cdn.modrinth.com', 'cdn-raw.modrinth.com'].includes(url.hostname)) {
    throw new Error('Отклонена небезопасная ссылка на мод.');
  }
  const response = await fetch(url, { headers: { 'User-Agent': USER_AGENT }, signal: AbortSignal.timeout(120000), redirect: 'follow' });
  if (!response.ok) throw new Error(`Не удалось скачать ${file.filename}: HTTP ${response.status}.`);
  const finalUrl = new URL(response.url);
  if (finalUrl.protocol !== 'https:') throw new Error('Загрузка мода перенаправлена на небезопасный адрес.');
  const declared = Number(response.headers.get('content-length') || 0);
  if (declared > MAX_MOD_BYTES) throw new Error(`${file.filename} превышает лимит размера.`);
  const bytes = Buffer.from(await response.arrayBuffer());
  if (!bytes.length || bytes.length > MAX_MOD_BYTES) throw new Error(`${file.filename}: неверный размер файла.`);

  const hashes = file.hashes || {};
  const algorithm = hashes.sha512 ? 'sha512' : hashes.sha1 ? 'sha1' : null;
  if (!algorithm) throw new Error(`${file.filename}: Modrinth не предоставил контрольную сумму.`);
  const actual = crypto.createHash(algorithm).update(bytes).digest('hex');
  if (actual.toLowerCase() !== String(hashes[algorithm]).toLowerCase()) {
    throw new Error(`${file.filename}: контрольная сумма не совпала, файл отклонён.`);
  }

  const temp = `${destination}.download-${process.pid}`;
  await fs.promises.writeFile(temp, bytes);
  try { await fs.promises.rename(temp, destination); }
  catch (error) { await fs.promises.unlink(temp).catch(() => {}); throw error; }
}

async function resolveRequiredDependencies(version, gameVersion, depth = 0) {
  if (depth > 2 || !Array.isArray(version.dependencies)) return [];
  const resolved = [];
  for (const dep of version.dependencies.filter(item => item.dependency_type === 'required')) {
    let depVersion = null;
    if (dep.version_id) {
      depVersion = await getJson(`${API}/version/${encodeURIComponent(dep.version_id)}`);
    } else if (dep.project_id) {
      const project = await getJson(`${API}/project/${encodeURIComponent(dep.project_id)}`);
      depVersion = await latestCompatibleVersion(project.slug, gameVersion);
    }
    if (!depVersion || !depVersion.game_versions?.includes(gameVersion) || !depVersion.loaders?.includes('fabric')) {
      throw new Error(`Не удалось подобрать обязательную зависимость для ${version.name || version.version_number}.`);
    }
    const file = primaryJar(depVersion);
    if (!file) throw new Error(`У обязательной зависимости ${depVersion.name || depVersion.version_number} нет JAR-файла.`);
    resolved.push({ version: depVersion, file, dependencies: await resolveRequiredDependencies(depVersion, gameVersion, depth + 1) });
  }
  return resolved;
}

async function prepareOptimizationMods(gameVersion, modsDirectory, onProgress = () => {}) {
  const manifestPath = path.join(modsDirectory, '.perry-optimization-mods.json');
  let previous = { files: [] };
  try { previous = JSON.parse(await fs.promises.readFile(manifestPath, 'utf8')); } catch {}
  const installed = [];
  const nextFiles = new Set();
  const total = OPTIMIZATION_MODS.length;

  for (let index = 0; index < total; index++) {
    const mod = OPTIMIZATION_MODS[index];
    onProgress({ stage: 'optimization', percent: 66 + Math.round(index / total * 10), message: `Подбираем ${mod.label} для Minecraft ${gameVersion}…` });
    const version = await latestCompatibleVersion(mod.slug, gameVersion);
    if (!version) throw new Error(`На Modrinth пока нет стабильной Fabric-версии ${mod.label} для Minecraft ${gameVersion}.`);
    const file = primaryJar(version);
    if (!file) throw new Error(`Для ${mod.label} не найден JAR-файл на Modrinth.`);

    const dependencyTree = await resolveRequiredDependencies(version, gameVersion);
    const queue = [...dependencyTree, { version, file, dependencies: [] }];
    while (queue.length) {
      const item = queue.shift();
      queue.push(...item.dependencies);
      const destination = path.join(modsDirectory, item.file.filename);
      nextFiles.add(item.file.filename);
      const existing = await fs.promises.readFile(destination).catch(() => null);
      const expected = item.file.hashes?.sha512 || item.file.hashes?.sha1;
      const algo = item.file.hashes?.sha512 ? 'sha512' : 'sha1';
      const existingHash = existing ? crypto.createHash(algo).update(existing).digest('hex') : null;
      if (existingHash !== expected) {
        await downloadVerified(item.file, destination);
      }
      if (!installed.some(entry => entry.filename === item.file.filename)) {
        installed.push({ filename: item.file.filename, project: item.version.project_id, version: item.version.version_number });
      }
    }
    onProgress({ stage: 'optimization', percent: 76 + Math.round((index + 1) / total * 10), message: `${mod.label}: ${version.version_number} готов.` });
  }

  // Remove only files previously managed by this optimizer; user-installed mods remain untouched.
  for (const oldName of Array.isArray(previous.files) ? previous.files : []) {
    if (typeof oldName === 'string' && oldName.endsWith('.jar') && !nextFiles.has(oldName)) {
      await fs.promises.unlink(path.join(modsDirectory, path.basename(oldName))).catch(() => {});
    }
  }
  await fs.promises.writeFile(manifestPath, JSON.stringify({ gameVersion, updatedAt: new Date().toISOString(), files: [...nextFiles], mods: installed }, null, 2), 'utf8');
  return { installed, count: installed.length };
}

module.exports = { prepareOptimizationMods };
