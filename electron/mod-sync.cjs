const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const config = require("./update-config.cjs");

const SUPPORTED_VERSIONS = new Set(["1.16.5", "1.21.4", "1.21.11"]);
const MAX_MANIFEST_BYTES = 2 * 1024 * 1024;
const MAX_MOD_BYTES = 200 * 1024 * 1024;

function assertHttpsUrl(value, label) {
  let parsed;
  try { parsed = new URL(value); } catch { throw new Error(`${label}: некорректный URL.`); }
  if (parsed.protocol !== "https:") throw new Error(`${label}: разрешены только HTTPS-ссылки.`);
  return parsed;
}

async function fetchBuffer(url, maxBytes, label) {
  assertHttpsUrl(url, label);
  const response = await fetch(url, { signal: AbortSignal.timeout(45_000), redirect: "follow" });
  if (!response.ok) throw new Error(`${label}: сервер вернул HTTP ${response.status}.`);
  const finalUrl = response.url || url;
  assertHttpsUrl(finalUrl, label);
  const declaredLength = Number(response.headers.get("content-length") || 0);
  if (declaredLength > maxBytes) throw new Error(`${label}: файл превышает допустимый размер.`);
  const buffer = Buffer.from(await response.arrayBuffer());
  if (buffer.length > maxBytes) throw new Error(`${label}: файл превышает допустимый размер.`);
  return buffer;
}

function validateManifest(manifest, version) {
  if (!manifest || typeof manifest !== "object" || !manifest.mods || typeof manifest.mods !== "object") {
    throw new Error("manifest.json имеет неверную структуру.");
  }
  const entry = manifest.mods[version];
  if (!entry) return null;
  if (typeof entry.version !== "string" || !/^\d+\.\d+\.\d+[\w.-]*$/.test(entry.version)) {
    throw new Error(`Для Minecraft ${version} указана неверная версия мода.`);
  }
  if (typeof entry.fileName !== "string" || !/^PERRY-Visuals-[\w.-]+\.jar$/i.test(entry.fileName)) {
    throw new Error(`Для Minecraft ${version} указано небезопасное имя JAR-файла.`);
  }
  if (typeof entry.url !== "string") throw new Error(`Для Minecraft ${version} не указана ссылка на JAR.`);
  assertHttpsUrl(entry.url, "Ссылка на мод");
  if (typeof entry.sha256 !== "string" || !/^[a-f0-9]{64}$/i.test(entry.sha256)) {
    throw new Error(`Для Minecraft ${version} не указан корректный SHA-256.`);
  }
  return entry;
}

async function syncModForVersion(version, homeDirectory) {
  if (!SUPPORTED_VERSIONS.has(version)) throw new Error(`Версия Minecraft ${version} не поддерживается.`);
  if (config.githubOwner === "YOUR_GITHUB_USERNAME") {
    throw new Error("Сначала укажите свой GitHub owner/repo в electron/update-config.cjs и опубликуйте manifest.json.");
  }

  const manifestBuffer = await fetchBuffer(config.manifestUrl, MAX_MANIFEST_BYTES, "manifest.json");
  let manifest;
  try { manifest = JSON.parse(manifestBuffer.toString("utf8")); }
  catch { throw new Error("Не удалось прочитать JSON в manifest.json."); }

  const entry = validateManifest(manifest, version);
  if (!entry) return { status: "not-listed", version, message: `В manifest.json пока нет мода для Minecraft ${version}.` };

  const root = path.join(homeDirectory, ".perryvisuals", "mods", version);
  const target = path.join(root, entry.fileName);
  fs.mkdirSync(root, { recursive: true });

  if (fs.existsSync(target)) {
    const existingHash = crypto.createHash("sha256").update(fs.readFileSync(target)).digest("hex");
    if (existingHash.toLowerCase() === entry.sha256.toLowerCase()) {
      return { status: "up-to-date", version, modVersion: entry.version, filePath: target };
    }
  }

  const jarBuffer = await fetchBuffer(entry.url, MAX_MOD_BYTES, `Мод для Minecraft ${version}`);
  const actualHash = crypto.createHash("sha256").update(jarBuffer).digest("hex");
  if (actualHash.toLowerCase() !== entry.sha256.toLowerCase()) {
    throw new Error(`SHA-256 мода для Minecraft ${version} не совпадает. Файл не установлен.`);
  }

  const temporary = `${target}.download-${process.pid}`;
  const backup = `${target}.previous-${process.pid}`;
  let movedOldFile = false;
  try {
    await fs.promises.writeFile(temporary, jarBuffer, { flag: "w" });
    if (fs.existsSync(target)) {
      await fs.promises.rename(target, backup);
      movedOldFile = true;
    }
    await fs.promises.rename(temporary, target);
    if (movedOldFile) await fs.promises.unlink(backup).catch(() => {});
  } catch (error) {
    try { await fs.promises.unlink(temporary); } catch {}
    if (movedOldFile && !fs.existsSync(target)) {
      await fs.promises.rename(backup, target).catch(() => {});
    }
    throw error;
  }

  // Удаляем только старые JAR-файлы самого PERRY Visuals после успешной загрузки нового.
  for (const file of await fs.promises.readdir(root)) {
    if (file !== entry.fileName && /^PERRY-Visuals-[\w.-]+\.jar$/i.test(file)) {
      await fs.promises.unlink(path.join(root, file)).catch(() => {});
    }
  }

  return { status: "downloaded", version, modVersion: entry.version, filePath: target };
}

module.exports = { syncModForVersion };
