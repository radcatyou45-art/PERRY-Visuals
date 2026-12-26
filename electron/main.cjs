const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('node:path');
const fs = require('node:fs');
const { autoUpdater } = require('electron-updater');
const { launchMinecraft } = require('./minecraft-launch.cjs');
const { installJavaForMinecraft, getInstalledJava, requiredMajorForMinecraft } = require('./java-runtime.cjs');
const updateConfig = require('./update-config.cjs');
const { syncModForVersion } = require('./mod-sync.cjs');

const VERSIONS = new Set(['1.16.5', '1.21.4', '1.21.11']);
let mainWindow;
let launching = false;
let runningGame = null; // { version, pid }
const skinCache = new Map();

const dataFile = () => path.join(app.getPath('userData'), 'perry-data.json');
function readData() {
  try {
    const d = JSON.parse(fs.readFileSync(dataFile(), 'utf8'));
    return {
      accounts: Array.isArray(d.accounts) ? d.accounts : [],
      selectedAccountId: d.selectedAccountId || null,
      settings: {
        memory: Math.min(16, Math.max(2, Number(d.settings?.memory) || 4)),
        gameDirectory: d.settings?.gameDirectory || '',
        javaPath: d.settings?.javaPath || '',
        allowMultipleInstances: !!d.settings?.allowMultipleInstances
      }
    };
  } catch {
    return { accounts: [], selectedAccountId: null, settings: { memory: 4, gameDirectory: '', javaPath: '', allowMultipleInstances: false } };
  }
}
function writeData(data) { fs.mkdirSync(path.dirname(dataFile()), { recursive: true }); fs.writeFileSync(dataFile(), JSON.stringify(data, null, 2), 'utf8'); }
function versionRoot(version) {
  if (!VERSIONS.has(version)) throw new Error('Неподдерживаемая версия Minecraft.');
  const settings = readData().settings;
  return settings.gameDirectory ? path.join(settings.gameDirectory, version) : path.join(app.getPath('home'), '.perryvisuals', 'game', version);
}
function folder(version, kind) {
  if (!['mods', 'resourcepacks'].includes(kind)) throw new Error('Недопустимый тип папки.');
  const p = path.join(versionRoot(version), kind);
  fs.mkdirSync(p, { recursive: true });
  return p;
}
function sendUpdateStatus(status) {
  if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send('perry:update-status', status);
}
function sendLaunchState(state) {
  if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send('perry:launch-state', state);
}
function configureAppUpdater() {
  if (!app.isPackaged) return;
  autoUpdater.autoDownload = true;
  autoUpdater.autoInstallOnAppQuit = true;
  autoUpdater.allowPrerelease = false;
  autoUpdater.allowDowngrade = false;
  autoUpdater.setFeedURL({ provider: 'github', owner: updateConfig.githubOwner, repo: updateConfig.githubRepo, releaseType: 'release' });

  let incomingVersion = null;
  autoUpdater.on('checking-for-update', () => sendUpdateStatus({ state: 'checking' }));
  autoUpdater.on('update-available', info => { incomingVersion = info?.version || null; sendUpdateStatus({ state: 'available', version: incomingVersion, percent: 0 }); });
  autoUpdater.on('update-not-available', () => sendUpdateStatus({ state: 'not-available' }));
  autoUpdater.on('download-progress', progress => sendUpdateStatus({ state: 'downloading', version: incomingVersion, percent: Math.max(0, Math.min(100, Math.round(progress.percent || 0))), transferred: progress.transferred || 0, total: progress.total || 0 }));
  autoUpdater.on('update-downloaded', info => sendUpdateStatus({ state: 'downloaded', version: info?.version || incomingVersion, percent: 100 }));
  autoUpdater.on('error', error => { console.error('[PERRY updater]', error); sendUpdateStatus({ state: 'error', message: error?.message || 'Не удалось проверить обновление.' }); });

  setTimeout(() => autoUpdater.checkForUpdates().catch(error => { console.error('[PERRY updater] checkForUpdates failed:', error); }), 3000);
}

function registerIpcHandlers() {
  ipcMain.handle('perry:get-accounts', () => readData());
  ipcMain.handle('perry:add-account', (_e, username) => {
    const name = String(username || '').trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) throw new Error('Ник должен содержать 3-16 символов: латинские буквы, цифры или _.');
    const d = readData();
    if (d.accounts.some(a => a.username.toLowerCase() === name.toLowerCase())) throw new Error('Такой аккаунт уже добавлен.');
    const a = { id: require('node:crypto').randomUUID(), username: name, type: 'offline', createdAt: new Date().toISOString() };
    d.accounts.push(a);
    if (!d.selectedAccountId) d.selectedAccountId = a.id;
    writeData(d);
    return d;
  });
  ipcMain.handle('perry:select-account', (_e, id) => { const d = readData(); if (!d.accounts.some(a => a.id === id)) throw new Error('Аккаунт не найден.'); d.selectedAccountId = id; writeData(d); return d; });
  ipcMain.handle('perry:delete-account', (_e, id) => { const d = readData(); d.accounts = d.accounts.filter(a => a.id !== id); if (d.selectedAccountId === id) d.selectedAccountId = d.accounts[0]?.id || null; writeData(d); return d; });
  ipcMain.handle('perry:get-settings', () => readData().settings);
  ipcMain.handle('perry:save-settings', (_e, s) => {
    const d = readData();
    d.settings = {
      memory: Math.min(16, Math.max(2, Number(s.memory) || 4)),
      gameDirectory: String(s.gameDirectory || ''),
      javaPath: String(s.javaPath || '').trim(),
      allowMultipleInstances: !!s.allowMultipleInstances
    };
    writeData(d);
    return d.settings;
  });
  ipcMain.handle('perry:choose-game-directory', async () => { const r = await dialog.showOpenDialog(mainWindow, { properties: ['openDirectory', 'createDirectory'], title: 'Папка данных' }); return r.canceled ? null : r.filePaths[0]; });
  ipcMain.handle('perry:get-skin', async (_e, rawUsername) => {
    const username = String(rawUsername || '').trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(username)) return null;
    const cacheKey = username.toLowerCase();
    if (skinCache.has(cacheKey)) return skinCache.get(cacheKey);
    const sources = [
      `https://mc-heads.net/skin/${encodeURIComponent(username)}`,
      `https://minotar.net/skin/${encodeURIComponent(username)}`,
      `https://crafatar.com/skins/${encodeURIComponent(username)}`
    ];
    for (const url of sources) {
      try {
        const response = await fetch(url, { signal: AbortSignal.timeout(6000), redirect: 'follow' });
        if (!response.ok) continue;
        const bytes = Buffer.from(await response.arrayBuffer());
        if (bytes.length > 128 && bytes.length < 512 * 1024) {
          const dataUrl = `data:image/png;base64,${bytes.toString('base64')}`;
          skinCache.set(cacheKey, dataUrl);
          return dataUrl;
        }
      } catch {}
    }
    skinCache.set(cacheKey, null);
    return null;
  });
  ipcMain.handle('perry:open-external', async (_e, rawUrl) => {
    const url = String(rawUrl || '').trim();
    let parsed;
    try { parsed = new URL(url); } catch { throw new Error('Некорректная ссылка.'); }
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') throw new Error('Разрешены только http/https ссылки.');
    await shell.openExternal(parsed.toString());
    return true;
  });
  ipcMain.handle('perry:choose-java-path', async () => {
    const options = process.platform === 'win32'
      ? { properties: ['openFile'], title: 'Выбрать javaw.exe', filters: [{ name: 'Java executable', extensions: ['exe'] }] }
      : { properties: ['openFile'], title: 'Выбрать java' };
    const r = await dialog.showOpenDialog(mainWindow, options);
    return r.canceled ? null : r.filePaths[0];
  });
  ipcMain.handle('perry:install-java', async (e, version) => installJavaForMinecraft(version, p => e.sender.send('perry:java-progress', p)));
  ipcMain.handle('perry:get-java-status', async (_e, version) => { const major = requiredMajorForMinecraft(version); return getInstalledJava(major); });
  ipcMain.handle('perry:open-game-folder', async (_e, v, k) => { const p = folder(v, k); const err = await shell.openPath(p); if (err) throw new Error(err); return p; });
  ipcMain.handle('perry:list-files', (_e, v, k) => { const p = folder(v, k); return fs.readdirSync(p, { withFileTypes: true }).filter(x => x.isFile()).map(x => ({ name: x.name, size: fs.statSync(path.join(p, x.name)).size })); });
  ipcMain.handle('perry:import-files', async (_e, v, k, files) => {
    const dest = folder(v, k);
    const ext = k === 'mods' ? '.jar' : '.zip';
    const added = [];
    for (const src of (Array.isArray(files) ? files : [])) {
      const source = String(src || '');
      if (path.extname(source).toLowerCase() !== ext) continue;
      const name = path.basename(source);
      const target = path.join(dest, name);
      if (path.resolve(source) === path.resolve(target)) continue;
      await fs.promises.copyFile(source, target);
      added.push(name);
    }
    return { added, files: fs.readdirSync(dest) };
  });
  ipcMain.handle('perry:sync-mod', async (_e, v) => syncModForVersion(v, app.getPath('home')));
  ipcMain.handle('perry:install-update', () => {
    if (!app.isPackaged) return false;
    setImmediate(() => autoUpdater.quitAndInstall(true, true));
    return true;
  });
  ipcMain.handle('perry:launch-minecraft', async (e, options) => {
    const settings = readData().settings;
    if (launching) throw new Error('Minecraft уже запускается.');
    if (runningGame && !settings.allowMultipleInstances) {
      throw new Error('Minecraft уже запущен. Включите "Разрешить запуск нескольких окон" в настройках, чтобы открыть ещё одно окно.');
    }
    launching = true;
    sendLaunchState({ state: 'starting', version: options?.version });
    try {
      const result = await launchMinecraft({
        ...options,
        allowMultipleInstances: !!settings.allowMultipleInstances,
        onProgress: p => e.sender.send('perry:progress', p),
        onLog: line => e.sender.send('perry:launch-log', line),
        onExitError: message => e.sender.send('perry:launch-error', message),
        onExit: ({ code }) => {
          runningGame = null;
          launching = false;
          sendLaunchState({ state: 'idle', code });
          if (mainWindow && !mainWindow.isDestroyed()) {
            mainWindow.show();
            mainWindow.focus();
          }
        }
      });
      runningGame = { version: options?.version, startedAt: Date.now() };
      launching = false;
      sendLaunchState({ state: 'running', version: options?.version });
      // Hide launcher when the game has started, leaving only the game window.
      if (mainWindow && !mainWindow.isDestroyed()) mainWindow.hide();
      return result;
    } catch (err) {
      launching = false;
      runningGame = null;
      sendLaunchState({ state: 'idle', error: err?.message });
      throw err;
    }
  });
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 900,
    minWidth: 1120,
    minHeight: 720,
    backgroundColor: '#0D0E12',
    title: 'PERRY Visuals',
    ...(process.platform === 'darwin'
      ? { titleBarStyle: 'hiddenInset' }
      : { icon: path.join(__dirname, '../build/icon.ico') }),
    autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, 'preload.cjs'), contextIsolation: true, nodeIntegration: false, sandbox: true }
  });
  if (app.isPackaged) mainWindow.loadFile(path.join(__dirname, '../dist/index.html'));
  else mainWindow.loadURL('http://127.0.0.1:5173');
}

app.whenReady().then(() => {
  registerIpcHandlers();
  createWindow();
  configureAppUpdater();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
