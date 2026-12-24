import { useEffect, useState } from "react";
import {
  Home, Layers3, Package, UserRound, Eye, Activity, Wrench, Settings,
  Crown, Play, ChevronDown, ChevronRight, Plus, Clock3, Newspaper,
  Users, Wifi, ShieldCheck, Zap, ExternalLink, MoreHorizontal,
  Monitor, Sparkles, Download, Gamepad2, CircleCheck, Server,
  ArrowUpRight, Search, Bell
} from "lucide-react";

const navItems = [
  { label: "Главная", icon: Home },
  { label: "Версии", icon: Layers3 },
  { label: "Сборки", icon: Package },
  { label: "Аккаунт", icon: UserRound },
  { label: "Visuals", icon: Eye, group: "НАСТРОЙКИ КЛИЕНТА" },
  { label: "HUD", icon: Activity },
  { label: "Utilities", icon: Wrench },
  { label: "Настройки", icon: Settings, group: "ПРИЛОЖЕНИЕ" }
];

const packs = [
  { name: "PERRY Visuals", version: "1.21.11", tag: "РЕКОМЕНДОВАНО", desc: "Основная сборка с полным набором визуальных функций.", color: "gold", icon: Sparkles },
  { name: "PERRY Visuals Legacy", version: "1.16.5", tag: "LEGACY", desc: "Классическая версия для старых серверов и сборок.", color: "slate", icon: Gamepad2 },
  { name: "PERRY Visuals", version: "1.21.4", tag: "STABLE", desc: "Стабильная сборка для актуальных серверов.", color: "green", icon: ShieldCheck }
];

function CrownMark({ small = false }) {
  return <div className={`crown-mark ${small ? "crown-small" : ""}`}><img src="/perry-logo.png" alt="PERRY Visuals" /></div>;
}

function Sidebar({ active, onChange }) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <CrownMark />
        <div><div className="brand-name">PERRY <span>VISUALS</span></div><div className="brand-caption">MINECRAFT CLIENT</div></div>
      </div>
      <div className="nav-scroll">
        {navItems.map((item, index) => {
          const Icon = item.icon;
          return <div key={item.label}>
            {item.group && <div className="nav-group">{item.group}</div>}
            <button onClick={() => onChange(item.label)} className={`nav-item ${active === item.label ? "active" : ""}`}>
              <Icon size={18} /><span>{item.label}</span>{active === item.label && <span className="nav-active-dot" />}
            </button>
          </div>;
        })}
      </div>
      <div className="sidebar-art">
        <div className="art-glow" />
        <div className="art-sparks">✦　·　✧</div>
        <div className="knight">
          <div className="helmet"><span /></div>
          <div className="armor"><i /><b /></div>
          <div className="sword" />
        </div>
        <div className="art-copy"><b>PLAY YOUR WAY</b><span>MAKE IT GOLD.</span></div>
      </div>
      <div className="sidebar-bottom"><span className="online-dot" /> Система готова <span className="version-label">v1.0.0</span></div>
    </aside>
  );
}

function Header({ active }) {
  return <div className="topbar">
    <div className="breadcrumbs"><span> PERRY VISUALS </span><ChevronRight size={14} /><b>{active}</b></div>
    <div className="top-actions"><div className="build-chip"><span className="online-dot" /> CLIENT BUILD 02</div><button className="icon-button" aria-label="Уведомления"><Bell size={17} /></button><div className="top-avatar">S</div></div>
  </div>;
}

function SelectBox({ children }) {
  return <button className="select-box">{children}<ChevronDown size={16} /></button>;
}

function Dashboard({ onNavigate, selectedVersion, setSelectedVersion, onPlay, playStatus, isSyncing }) {
  return <div className="dashboard">
    <section className="hero">
      <div className="hero-orb orb-one" /><div className="hero-orb orb-two" />
      <div className="hero-content">
        <div className="eyebrow"><span className="eyebrow-line" /> YOUR GAME. YOUR STYLE.</div>
        <h1>Время играть<br /><span>по-своему.</span></h1>
        <p>Твой Minecraft. Твои правила визуала.<br />Всё необходимое — в одном клиенте.</p>
        <button className="hero-button" onClick={() => onNavigate("Сборки")}>Изучить сборки <ArrowUpRight size={17} /></button>
      </div>
      <div className="hero-emblem"><div className="emblem-ring"><img src="/perry-logo.png" alt="PERRY Visuals" /></div><div className="emblem-caption">PERRY <b>VISUALS</b></div></div>
      <div className="hero-bottom-label">DESIGNED FOR MINECRAFT JAVA EDITION</div>
    </section>

    <section className="quick-launch panel">
      <div className="section-heading"><div><div className="section-kicker">БЫСТРЫЙ ДОСТУП</div><h2>Быстрый запуск</h2></div><span className="fabric-pill"><span className="online-dot" /> FABRIC LOADER</span></div>
      <div className="launch-row">
        <div className="launch-select"><label>ВЕРСИЯ ИГРЫ</label><SelectBox><span className="minecraft-cube">▦</span>{selectedVersion}</SelectBox></div>
        <div className="launch-select"><label>ЗАГРУЗЧИК</label><SelectBox><span className="fabric-icon">✳</span>Fabric <span className="muted-inline">· Latest</span></SelectBox></div>
        <div className="launch-spacer" />
        <button className="play-button" onClick={onPlay} disabled={isSyncing}><Play size={17} fill="currentColor" /> {isSyncing ? "Проверка модов…" : "Играть"}</button>
      </div>
      <div className="launch-foot"><span><ShieldCheck size={14} /> {playStatus || "Перед запуском проверяется актуальность мода"}</span><span>Fabric · {selectedVersion}</span></div>
    </section>

    <section className="section-block">
      <div className="section-heading compact"><div><div className="section-kicker">ТВОЙ НАБОР ИНСТРУМЕНТОВ</div><h2>Мои сборки</h2></div><button className="text-link" onClick={() => onNavigate("Сборки")}>Все сборки <ChevronRight size={15} /></button></div>
      <div className="pack-grid">
        {packs.map((pack, i) => {
          const Icon = pack.icon;
          return <article className={`pack-card ${i === 0 ? "featured" : ""}`} key={`${pack.name}-${pack.version}`}>
            <div className="pack-top"><div className={`pack-icon ${pack.color}`}><Icon size={19} /></div><span className={`pack-tag ${pack.color}`}>{pack.tag}</span><button className="more-button"><MoreHorizontal size={17} /></button></div>
            <h3>{pack.name}</h3><div className="pack-version">Minecraft Java · {pack.version}</div>
            <p>{pack.desc}</p>
            <div className="pack-footer"><span><span className="online-dot" /> Fabric</span><button onClick={() => setSelectedVersion(pack.version)}>Выбрать <ChevronRight size={14} /></button></div>
          </article>;
        })}
        <button className="add-pack" onClick={() => onNavigate("Сборки")}><span><Plus size={21} /></span><b>Добавить сборку</b><small>Создай свой игровой профиль</small></button>
      </div>
    </section>

    <div className="bottom-grid">
      <section className="panel mini-panel"><div className="mini-heading"><div><Clock3 size={17} /><h2>Недавние запуски</h2></div><button className="dots">···</button></div>
        <div className="recent-item"><div className="recent-game">▦</div><div className="recent-info"><b>Minecraft 1.21.11</b><span>Сегодня · Fabric</span></div><span className="recent-status"><CircleCheck size={14} /> Готово</span></div>
        <div className="recent-item"><div className="recent-game old">▦</div><div className="recent-info"><b>Minecraft 1.21.4</b><span>Вчера · Fabric</span></div><span className="recent-time">Вчера</span></div>
      </section>
      <section className="panel mini-panel news-panel"><div className="mini-heading"><div><Newspaper size={17} /><h2>Новости</h2></div><button className="text-link">Все новости <ChevronRight size={14} /></button></div>
        <div className="news-feature"><div className="news-symbol"><Zap size={21} /></div><div><span className="news-date">ОБНОВЛЕНИЕ · 24 ДЕК</span><b>Добро пожаловать в PERRY Visuals</b><p>Здесь появятся новости клиента и обновления сборок.</p></div><ExternalLink size={15} className="news-open" /></div>
      </section>
    </div>
  </div>;
}

function RightPanel({ onNavigate, account }) {
  return <aside className="right-panel">
    <div className="profile-card panel">
      <div className="right-title"><span>ПРОФИЛЬ</span><button className="dots" onClick={()=>onNavigate("Аккаунт")}>···</button></div>
      <div className="profile-main"><div className="skin-avatar"><div className="skin-head" /><div className="skin-body" /></div><div><b>{account?.username || "Нет аккаунта"}</b><span className="account-type">Offline · локальный профиль</span></div><button className="edit-profile" onClick={() => onNavigate("Аккаунт")}><ChevronRight size={16} /></button></div>
      <div className="account-switch"><button className="selected">Offline</button><button onClick={() => onNavigate("Аккаунт")}>Управление</button></div>
      <div className="profile-divider" /><div className="ready-line"><span className="ready-icon"><ShieldCheck size={16} /></span><div><b>{account ? "Готов к игре" : "Добавь аккаунт"}</b><small>{account ? "Offline-профиль выбран" : "Нужен игровой ник"}</small></div><span className="online-dot" /></div>
    </div>
    <div className="servers-section">
      <div className="right-section-title"><b>ПОСЛЕДНИЕ СЕРВЕРЫ</b><button className="dots">···</button></div>
      <div className="server-card"><div className="server-mark">P</div><div className="server-info"><b>PERRY SMP</b><span>perrysmp.ru-mc.ru</span></div><div className="server-online"><span className="online-dot" /> —</div></div>
      <div className="server-card"><div className="server-mark muted-mark">M</div><div className="server-info"><b>Minecraft Server</b><span>Не подключён</span></div><div className="server-online offline">—</div></div>
      <button className="add-server" onClick={() => onNavigate("Версии")}><Plus size={14} /> Управление версиями</button>
    </div>
    <div className="promo-card"><div className="promo-topline">PERRY VISUALS <span>✦</span></div><div className="promo-crown"><img src="/perry-logo.png" alt="PERRY Visuals" /></div><h3>Твой стиль.<br /><span>Твой визуал.</span></h3><p>Настрой игру так, как нравится именно тебе.</p><button onClick={() => onNavigate("Visuals")}>Настроить Visuals <ChevronRight size={15} /></button><div className="promo-decoration">PV</div></div>
    <div className="right-footer"><span><Wifi size={13} /> Подключение активно</span><span>Windows Desktop</span></div>
  </aside>;
}

function SecondaryPage({ active, selectedVersion, setSelectedVersion, accounts, setAccounts, settings, setSettings }) {
 const [nick,setNick]=useState(""); const [notice,setNotice]=useState(""); const [files,setFiles]=useState([]); const [javaBusy,setJavaBusy]=useState(false);
 const desktop=window.perryDesktop;
 const selected=accounts.accounts?.find(a=>a.id===accounts.selectedAccountId);
 const refreshFiles=async()=>{if(desktop?.listFiles){try{setFiles(await desktop.listFiles(selectedVersion,'mods'));}catch{setFiles([]);}}};
 useEffect(()=>{if(active==="Сборки")refreshFiles();},[active,selectedVersion]);
 const add=async()=>{try{const d=await desktop.addAccount(nick);setAccounts(d);setNick("");setNotice("Аккаунт добавлен.");}catch(e){setNotice(e.message);}};
 const select=async id=>{try{setAccounts(await desktop.selectAccount(id));setNotice("Аккаунт выбран.");}catch(e){setNotice(e.message);}};
 const remove=async id=>{if(!confirm("Удалить этот Offline-аккаунт?"))return;setAccounts(await desktop.deleteAccount(id));setNotice("Аккаунт удалён.");};
 const chooseDir=async()=>{const dir=await desktop?.chooseGameDirectory();if(dir){const next={...settings,gameDirectory:dir};setSettings(await desktop.saveSettings(next));}};
 const chooseJava=async()=>{const javaPath=await desktop?.chooseJavaPath();if(javaPath){const next={...settings,javaPath};setSettings(await desktop.saveSettings(next));setNotice("Путь к Java сохранён.");}};
 const installJava=async()=>{try{setJavaBusy(true);setNotice(`Устанавливаем Temurin Java ${selectedVersion==="1.16.5"?8:21}…`);const result=await desktop?.installJava(selectedVersion);setNotice(result?.alreadyInstalled?`Java ${result.major} уже установлена.`:`Java ${result.major} установлена: ${result.javawPath}`);}catch(e){setNotice(`Ошибка установки Java: ${e.message}`);}finally{setJavaBusy(false);}};
 const importDropped=async(e,kind)=>{e.preventDefault();const paths=[...e.dataTransfer.files].map(f=>f.path).filter(Boolean);try{const r=await desktop.importFiles(selectedVersion,kind,paths);setNotice(`Добавлено файлов: ${r.added.length}`);refreshFiles();}catch(err){setNotice(err.message);}};
 const open=async kind=>{try{await desktop.openGameFolder(selectedVersion,kind);}catch(e){setNotice(e.message);}};
 const desc={"Версии":"Управление поддерживаемыми версиями Minecraft и их игровыми папками.","Сборки":"Моды и ресурспаки отдельно для каждой версии Minecraft.","Аккаунт":"Создавай и переключай локальные Offline-профили.","Настройки":"Параметры запуска и расположение игровых файлов."};
 return <div className="secondary-page panel"><div className="section-kicker">PERRY VISUALS / WORKSPACE</div><h1>{active}</h1><p>{desc[active]||"Раздел PERRY Visuals."}</p>
 {active==="Аккаунт"&&<div className="workspace-grid"><section className="workspace-card"><h3>Добавить Offline-аккаунт</h3><p>Введи игровой ник (3–16 символов, латиница, цифры и _).</p><div className="inline-form"><input value={nick} maxLength={16} placeholder="Например, suvik" onChange={e=>setNick(e.target.value)} onKeyDown={e=>e.key==="Enter"&&add()}/><button className="gold-button" onClick={add}><Plus size={15}/> Добавить</button></div></section><section className="workspace-card"><h3>Мои аккаунты ({accounts.accounts?.length||0})</h3>{!accounts.accounts?.length&&<div className="empty-state">Аккаунтов пока нет. Добавь первый ник выше.</div>}{accounts.accounts?.map(a=><div className={`account-row ${a.id===accounts.selectedAccountId?"chosen":""}`} key={a.id}><div className="account-avatar">{a.username.slice(0,1).toUpperCase()}</div><div className="account-meta"><b>{a.username}</b><span>Offline-аккаунт</span></div><button className="small-action" onClick={()=>select(a.id)}>{a.id===accounts.selectedAccountId?"Выбран":"Выбрать"}</button><button className="delete-action" title="Удалить" onClick={()=>remove(a.id)}>×</button></div>)}</section></div>}
 {active==="Настройки"&&<div className="workspace-card settings-card"><h3>Параметры запуска</h3><div className="setting-line"><div><b>Оперативная память</b><span>Максимальный объём RAM для Minecraft</span></div><strong>{settings.memory} ГБ</strong></div><input className="ram-slider" type="range" min="2" max="16" step="1" value={settings.memory} onChange={async e=>{const s={...settings,memory:Number(e.target.value)};setSettings(s);await desktop?.saveSettings(s);}}/><div className="range-labels"><span>2 ГБ</span><span>16 ГБ</span></div><div className="setting-line folder-setting"><div><b>Папка игры</b><span>{settings.gameDirectory||"По умолчанию: %USERPROFILE%/.perryvisuals/game"}</span></div><button className="gold-button" onClick={chooseDir}>Выбрать папку</button></div><div className="java-setting"><div className="setting-line"><div><b>Java для Minecraft</b><span>{settings.javaPath||`Автоматически: Temurin Java ${selectedVersion==="1.16.5"?8:21} (Windows x64)`}</span></div></div><input className="java-path-input" value={settings.javaPath||""} placeholder="Путь к javaw.exe (оставь пустым для автоустановки)" onChange={async e=>{const next={...settings,javaPath:e.target.value};setSettings(next);}}/><div className="java-actions"><button className="outline-button" onClick={chooseJava}>Выбрать javaw.exe</button><button className="gold-button" disabled={javaBusy} onClick={installJava}>{javaBusy?"Установка…":"Автоматически установить Java"}</button></div><small>Для Minecraft 1.16.5 используется Java 8, для 1.21.4 и 1.21.11 — Java 21. Автоустановка сохраняет файлы в %USERPROFILE%\.perryvisuals\java\.</small></div><button className="outline-button" onClick={()=>desktop?.saveSettings(settings).then(()=>setNotice("Настройки сохранены."))}>Сохранить настройки</button></div>}
 {active==="Сборки"&&<><div className="version-tabs">{["1.16.5","1.21.4","1.21.11"].map(v=><button key={v} className={selectedVersion===v?"active":""} onClick={()=>setSelectedVersion(v)}>Minecraft {v}</button>)}</div><div className="workspace-grid"><section className="workspace-card"><h3>Моды · {selectedVersion}</h3><p>Перетащи .jar сюда или открой папку вручную.</p><div className="drop-zone" onDragOver={e=>e.preventDefault()} onDrop={e=>importDropped(e,"mods")}><Package size={25}/><b>Перетащи .jar моды</b><span>Файлы будут скопированы в mods выбранной версии</span></div><button className="outline-button" onClick={()=>open("mods")}>Открыть папку mods</button></section><section className="workspace-card"><h3>Ресурспаки · {selectedVersion}</h3><p>Поддерживаются ZIP-архивы ресурспаков.</p><div className="drop-zone" onDragOver={e=>e.preventDefault()} onDrop={e=>importDropped(e,"resourcepacks")}><Download size={25}/><b>Перетащи .zip ресурспаки</b><span>Файлы попадут в resourcepacks выбранной версии</span></div><button className="outline-button" onClick={()=>open("resourcepacks")}>Открыть папку resourcepacks</button></section></div><section className="workspace-card file-list"><h3>Файлы в папке mods</h3>{files.length?files.map(f=><div className="file-row" key={f.name}><Package size={15}/>{f.name}<span>{(f.size/1024/1024).toFixed(2)} MB</span></div>):<div className="empty-state">Папка mods пока пуста.</div>}</section></>}
 {active==="Версии"&&<div className="version-list">{["1.16.5","1.21.4","1.21.11"].map(v=><button key={v} className={`version-row ${selectedVersion===v?"chosen":""}`} onClick={()=>setSelectedVersion(v)}><span className="version-cube">▦</span><span><b>Minecraft Java {v}</b><small>Fabric Loader · поддерживается PERRY Visuals</small></span><strong>{selectedVersion===v?"Выбрана":"Выбрать"}</strong></button>)}</div>}
 {notice&&<div className="notice-line">{notice}</div>}
 </div>;
}
function UpdateBanner({ status, onInstall }) {
 if (!status || ['not-available', 'checking'].includes(status.state)) return null;
 if (status.state === 'error') return null;
 const downloading = status.state === 'downloading' || status.state === 'available';
 const downloaded = status.state === 'downloaded';
 return <div className={`update-banner ${downloaded ? 'ready' : ''}`}>
   <div className="update-banner-copy">
     <b>{downloaded ? `Обновление ${status.version || ''} готово` : 'Доступно обновление PERRY Visuals'}</b>
     <span>{downloaded ? 'Перезапусти лаунчер, чтобы установить новую версию.' : `Загрузка обновления… ${status.percent || 0}%`}</span>
     {downloading && <div className="update-progress"><div style={{ width: `${status.percent || 0}%` }} /></div>}
   </div>
   {downloaded && <button className="update-restart" onClick={onInstall}>Перезапустить <ArrowUpRight size={14}/></button>}
 </div>;
}

export default function App() {
 const [active,setActive]=useState("Главная"),[selectedVersion,setSelectedVersion]=useState("1.21.11");
 const [playStatus,setPlayStatus]=useState(""),[isSyncing,setIsSyncing]=useState(false),[progress,setProgress]=useState(null);
 const [accounts,setAccounts]=useState({accounts:[],selectedAccountId:null}),[settings,setSettings]=useState({memory:4,gameDirectory:"",javaPath:""});
 const [updateStatus,setUpdateStatus]=useState(null);
 const account=accounts.accounts?.find(a=>a.id===accounts.selectedAccountId);
 useEffect(()=>{if(window.perryDesktop){
  window.perryDesktop.getAccounts().then(setAccounts).catch(console.error);
  window.perryDesktop.getSettings().then(setSettings).catch(console.error);
  const offProgress=window.perryDesktop.onProgress(setProgress);
  const offJavaProgress=window.perryDesktop.onJavaProgress?.(setProgress);
  const offLaunchError=window.perryDesktop.onLaunchError?.(message=>window.alert(`Minecraft завершился с ошибкой.\n\n${message}`));
  const offUpdates=window.perryDesktop.onUpdateStatus?.(setUpdateStatus);
  return ()=>{offProgress?.();offJavaProgress?.();offLaunchError?.();offUpdates?.();};
 }},[]);
 const handlePlay=async()=>{
  if(!account){setActive("Аккаунт");setPlayStatus("Сначала добавь Offline-аккаунт.");return;}
  if(!window.perryDesktop?.launchMinecraft){setPlayStatus("Запуск доступен в desktop-сборке.");return;}
  setIsSyncing(true);setProgress({percent:2,message:"Подготовка запуска…"});
  try{const result=await window.perryDesktop.launchMinecraft({version:selectedVersion,username:account.username,memory:settings.memory*1024,gameDirectory:settings.gameDirectory,javaPath:settings.javaPath});setPlayStatus(result.message||"Minecraft запущен.");}
  catch(error){const message=error?.message||"Неизвестная ошибка";setPlayStatus(`Ошибка запуска: ${message}`);window.alert(`Не удалось запустить Minecraft ${selectedVersion}.\n\n${message}`);}
  finally{setIsSyncing(false);setTimeout(()=>setProgress(null),1800);}
 };
 return <div className="app-shell"><Sidebar active={active} onChange={setActive}/><main className="main-area"><Header active={active}/><UpdateBanner status={updateStatus} onInstall={()=>window.perryDesktop?.installUpdate()}/>{active==="Главная"?<Dashboard onNavigate={setActive} selectedVersion={selectedVersion} setSelectedVersion={setSelectedVersion} onPlay={handlePlay} playStatus={playStatus} isSyncing={isSyncing}/>:<SecondaryPage active={active} selectedVersion={selectedVersion} setSelectedVersion={setSelectedVersion} accounts={accounts} setAccounts={setAccounts} settings={settings} setSettings={setSettings}/>}</main><RightPanel onNavigate={setActive} account={account}/>{progress&&<div className="download-toast"><div className="download-top"><b>{progress.message||"Загрузка Minecraft…"}</b><span>{progress.percent||0}%</span></div><div className="progress-track"><div style={{width:`${progress.percent||0}%`}}/></div></div>}</div>;
}
