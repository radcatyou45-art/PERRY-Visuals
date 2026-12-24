const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('perryDesktop', {
  platform: process.platform, appName: 'PERRY Visuals',
  syncModForVersion: version => ipcRenderer.invoke('perry:sync-mod', version),
  launchMinecraft: options => ipcRenderer.invoke('perry:launch-minecraft', options),
  getAccounts: () => ipcRenderer.invoke('perry:get-accounts'),
  addAccount: username => ipcRenderer.invoke('perry:add-account', username),
  selectAccount: id => ipcRenderer.invoke('perry:select-account', id),
  deleteAccount: id => ipcRenderer.invoke('perry:delete-account', id),
  getSettings: () => ipcRenderer.invoke('perry:get-settings'),
  saveSettings: settings => ipcRenderer.invoke('perry:save-settings', settings),
  chooseGameDirectory: () => ipcRenderer.invoke('perry:choose-game-directory'),
  openGameFolder: (version, kind) => ipcRenderer.invoke('perry:open-game-folder', version, kind),
  importFiles: (version, kind, files) => ipcRenderer.invoke('perry:import-files', version, kind, files),
  listFiles: (version, kind) => ipcRenderer.invoke('perry:list-files', version, kind),
  installUpdate: () => ipcRenderer.invoke('perry:install-update'),
  onUpdateStatus: callback => {
    const listener = (_event, data) => callback(data);
    ipcRenderer.on('perry:update-status', listener);
    return () => ipcRenderer.removeListener('perry:update-status', listener);
  },
  onProgress: callback => { const listener = (_event, data) => callback(data); ipcRenderer.on('perry:progress', listener); return () => ipcRenderer.removeListener('perry:progress', listener); }
});
