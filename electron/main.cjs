const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('node:path');
const fs = require('node:fs');
const { autoUpdater } = require('electron-updater');
const { launchMinecraft } = require('./minecraft-launch.cjs');
const updateConfig = require('./update-config.cjs');
const { syncModForVersion } = require('./mod-sync.cjs');
const VERSIONS = new Set(['1.16.5','1.21.4','1.21.11']);
let mainWindow, launching = false;
const dataFile = () => path.join(app.getPath('userData'), 'perry-data.json');
function readData() {
  try { const d=JSON.parse(fs.readFileSync(dataFile(),'utf8')); return {accounts:Array.isArray(d.accounts)?d.accounts:[], selectedAccountId:d.selectedAccountId||null, settings:{memory:Math.min(16,Math.max(2,Number(d.settings?.memory)||4)),gameDirectory:d.settings?.gameDirectory||''}}; }
  catch { return {accounts:[],selectedAccountId:null,settings:{memory:4,gameDirectory:''}}; }
}
function writeData(data) { fs.mkdirSync(path.dirname(dataFile()),{recursive:true}); fs.writeFileSync(dataFile(),JSON.stringify(data,null,2),'utf8'); }
function versionRoot(version) {
  if(!VERSIONS.has(version)) throw new Error('Неподдерживаемая версия Minecraft.');
  const settings=readData().settings;
  return settings.gameDirectory ? path.join(settings.gameDirectory,version) : path.join(app.getPath('home'),'.perryvisuals','game',version);
}
function folder(version,kind) {
  if(!['mods','resourcepacks'].includes(kind)) throw new Error('Недопустимый тип папки.');
  const p=path.join(versionRoot(version),kind); fs.mkdirSync(p,{recursive:true}); return p;
}
function configureAppUpdater() {
 if(!app.isPackaged)return; autoUpdater.autoDownload=true; autoUpdater.autoInstallOnAppQuit=true;
 autoUpdater.on('update-downloaded',async info=>{const r=await dialog.showMessageBox(mainWindow,{type:'info',buttons:['Перезапустить сейчас','Позже'],defaultId:0,title:'PERRY Visuals обновлён',message:`Версия ${info.version} загружена.`});if(r.response===0)autoUpdater.quitAndInstall();});
 autoUpdater.on('error',e=>console.error(e)); setTimeout(()=>autoUpdater.checkForUpdates().catch(console.error),2500);
}
function registerIpcHandlers(){
 ipcMain.handle('perry:get-accounts',()=>readData());
 ipcMain.handle('perry:add-account',(_e,username)=>{
  const name=String(username||'').trim();
  if(!/^[A-Za-z0-9_]{3,16}$/.test(name)) throw new Error('Ник должен содержать 3–16 символов: латиницу, цифры или _.');
  const d=readData(); if(d.accounts.some(a=>a.username.toLowerCase()===name.toLowerCase())) throw new Error('Такой аккаунт уже добавлен.');
  const a={id:require('node:crypto').randomUUID(),username:name,type:'offline',createdAt:new Date().toISOString()};
  d.accounts.push(a); if(!d.selectedAccountId)d.selectedAccountId=a.id; writeData(d); return d;
 });
 ipcMain.handle('perry:select-account',(_e,id)=>{const d=readData();if(!d.accounts.some(a=>a.id===id))throw new Error('Аккаунт не найден.');d.selectedAccountId=id;writeData(d);return d;});
 ipcMain.handle('perry:delete-account',(_e,id)=>{const d=readData();d.accounts=d.accounts.filter(a=>a.id!==id);if(d.selectedAccountId===id)d.selectedAccountId=d.accounts[0]?.id||null;writeData(d);return d;});
 ipcMain.handle('perry:get-settings',()=>readData().settings);
 ipcMain.handle('perry:save-settings',(_e,s)=>{const d=readData();d.settings={memory:Math.min(16,Math.max(2,Number(s.memory)||4)),gameDirectory:String(s.gameDirectory||'')};writeData(d);return d.settings;});
 ipcMain.handle('perry:choose-game-directory',async()=>{const r=await dialog.showOpenDialog(mainWindow,{properties:['openDirectory','createDirectory'],title:'Папка игровых файлов'});return r.canceled?null:r.filePaths[0];});
 ipcMain.handle('perry:open-game-folder',async(_e,v,k)=>{const p=folder(v,k);const err=await shell.openPath(p);if(err)throw new Error(err);return p;});
 ipcMain.handle('perry:list-files',(_e,v,k)=>{const p=folder(v,k);return fs.readdirSync(p,{withFileTypes:true}).filter(x=>x.isFile()).map(x=>({name:x.name,size:fs.statSync(path.join(p,x.name)).size}));});
 ipcMain.handle('perry:import-files',async(_e,v,k,files)=>{
  const dest=folder(v,k),ext=k==='mods'?'.jar':'.zip';let added=[];
  for(const src of (Array.isArray(files)?files:[])){const source=String(src||'');if(path.extname(source).toLowerCase()!==ext)continue;const name=path.basename(source);const target=path.join(dest,name);if(path.resolve(source)===path.resolve(target))continue;await fs.promises.copyFile(source,target);added.push(name);}
  return {added,files:fs.readdirSync(dest)};
 });
 ipcMain.handle('perry:sync-mod',async(_e,v)=>syncModForVersion(v,app.getPath('home')));
 ipcMain.handle('perry:launch-minecraft',async(e,options)=>{if(launching)throw new Error('Minecraft уже запускается.');launching=true;try{return await launchMinecraft({...options,onProgress:p=>e.sender.send('perry:progress',p)});}finally{launching=false;}});
}
function createWindow(){
 mainWindow=new BrowserWindow({width:1440,height:900,minWidth:1120,minHeight:720,backgroundColor:'#0D0E12',title:'PERRY Visuals',icon:path.join(__dirname,'../build/icon.ico'),autoHideMenuBar:true,webPreferences:{preload:path.join(__dirname,'preload.cjs'),contextIsolation:true,nodeIntegration:false,sandbox:true}});
 if(app.isPackaged)mainWindow.loadFile(path.join(__dirname,'../dist/index.html'));else mainWindow.loadURL('http://127.0.0.1:5173');
}
app.whenReady().then(()=>{registerIpcHandlers();createWindow();configureAppUpdater();app.on('activate',()=>{if(BrowserWindow.getAllWindows().length===0)createWindow();});});
app.on('window-all-closed',()=>{if(process.platform!=='darwin')app.quit();});
