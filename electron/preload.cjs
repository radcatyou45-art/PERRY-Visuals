const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('perryDesktop', {
  platform: process.platform,
  appName: 'PERRY Visuals',
  syncModForVersion: version => ipcRenderer.invoke('perry:sync-mod', version),
  launchMinecraft: options => ipcRenderer.invoke('perry:launch-minecraft', options)
});
