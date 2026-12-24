const { app, BrowserWindow, ipcMain, dialog } = require('electron');
const path = require('node:path');
const { autoUpdater } = require('electron-updater');
const { launchMinecraft } = require('./minecraft-launch.cjs');
const updateConfig = require('./update-config.cjs');
const { syncModForVersion } = require('./mod-sync.cjs');

let mainWindow;
let launching = false;

function configureAppUpdater() {
  if (!app.isPackaged) return;
  autoUpdater.autoDownload = true;
  autoUpdater.autoInstallOnAppQuit = true;
  autoUpdater.allowPrerelease = false;
  autoUpdater.allowDowngrade = false;
  autoUpdater.logger = console;
  autoUpdater.on('update-available', info => console.log(`Доступно обновление PERRY Visuals: ${info.version}`));
  autoUpdater.on('update-downloaded', async info => {
    const result = await dialog.showMessageBox(mainWindow, {
      type: 'info', buttons: ['Перезапустить сейчас', 'Позже'], defaultId: 0, cancelId: 1,
      title: 'PERRY Visuals обновлён', message: `Версия ${info.version} загружена.`,
      detail: 'Обновление будет установлено после перезапуска лаунчера.'
    });
    if (result.response === 0) autoUpdater.quitAndInstall();
  });
  autoUpdater.on('error', error => console.error('Ошибка автообновления:', error));
  setTimeout(() => autoUpdater.checkForUpdates().catch(error => console.error('Проверка обновлений:', error)), 2500);
}

function registerIpcHandlers() {
  ipcMain.handle('perry:sync-mod', async (_event, version) => syncModForVersion(version, app.getPath('home')));
  ipcMain.handle('perry:launch-minecraft', async (_event, options) => {
    if (launching) throw new Error('Minecraft уже запускается.');
    launching = true;
    try { return await launchMinecraft(options || {}); }
    finally { launching = false; }
  });
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1440, height: 900, minWidth: 1120, minHeight: 720,
    backgroundColor: '#0D0E12', title: 'PERRY Visuals', autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'), contextIsolation: true,
      nodeIntegration: false, sandbox: true
    }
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
