import { useEffect, useMemo, useRef, useState } from "react";
import {
  Home, Layers3, Package, UserRound, Eye, Activity, Wrench, Settings,
  Play, ChevronDown, ChevronRight, Plus, Clock3, Newspaper, Wifi, ShieldCheck,
  Zap, ExternalLink, MoreHorizontal, Sparkles, Download, Gamepad2, CircleCheck,
  ArrowUpRight, Search, Bell, Check
} from "lucide-react";

const navItems = [
  { label: "Главная", icon: Home },
  { label: "Версии", icon: Layers3 },
  { label: "Сборки", icon: Package },
  { label: "Аккаунт", icon: UserRound },
  { label: "Visuals", icon: Eye, group: "МОДУЛИ PERRY" },
  { label: "HUD", icon: Activity },
  { label: "Utilities", icon: Wrench },
  { label: "Настройки", icon: Settings, group: "СИСТЕМА" }
];

const versions = ["1.16.5", "1.21.4", "1.21.11"];
const loaders = ["Fabric"];

const packs = [
  { name: "PERRY Visuals", version: "1.21.11", tag: "НОВЕЙШАЯ", desc: "Основная сборка с полным набором визуальных функций.", tone: "gold", icon: Sparkles },
  { name: "PERRY Visuals Legacy", version: "1.16.5", tag: "LEGACY", desc: "Классическая версия для старых серверов и привычного PvP.", tone: "slate", icon: Gamepad2 },
  { name: "PERRY Visuals", version: "1.21.4", tag: "STABLE", desc: "Стабильная сборка для актуальной игры.", tone: "green", icon: ShieldCheck }
];

function PerryCrown({ size = 38, className = "" }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" fill="none" className={className} aria-label="PERRY crown">
      <defs>
        <linearGradient id="crownG" x1="10" y1="10" x2="54" y2="54" gradientUnits="userSpaceOnUse">
          <stop stopColor="#FFE58A" />
          <stop offset="1" stopColor="#D79A18" />
        </linearGradient>
      </defs>
      <path d="M10 24l9 8 13-20 13 20 9-8-4 24H14l-4-24z" fill="url(#crownG)" stroke="#FFCA28" strokeWidth="1.5" />
      <path d="M14 48h36v5H14z" fill="#B47A10" />
      <circle cx="32" cy="14" r="2.5" fill="#FFF2B0" />
      <circle cx="13" cy="24" r="2" fill="#FFF2B0" />
      <circle cx="51" cy="24" r="2" fill="#FFF2B0" />
      <path d="M21 40h22" stroke="#7A4D0A" strokeWidth="2" strokeLinecap="round" />
    </svg>
  );
}

function PerryMascot({ className = "", style }) {
  // Stylized agent platypus in black/gold.
  return (
    <svg viewBox="0 0 180 180" className={className} style={style} aria-label="Perry the platypus mascot">
      <defs>
        <linearGradient id="hatG" x1="60" y1="20" x2="130" y2="95" gradientUnits="userSpaceOnUse">
          <stop stopColor="#3A3428" /><stop offset="1" stopColor="#141414" />
        </linearGradient>
        <linearGradient id="bodyG" x1="50" y1="70" x2="140" y2="160" gradientUnits="userSpaceOnUse">
          <stop stopColor="#4FC7A1" /><stop offset="1" stopColor="#2A8C72" />
        </linearGradient>
        <linearGradient id="billG" x1="90" y1="85" x2="150" y2="120" gradientUnits="userSpaceOnUse">
          <stop stopColor="#FFCC6A" /><stop offset="1" stopColor="#E59A2A" />
        </linearGradient>
      </defs>
      <ellipse cx="92" cy="158" rx="52" ry="10" fill="#000" opacity=".28" />
      <path d="M45 118c0-30 18-52 52-52s52 20 52 50c0 24-18 38-52 38s-52-14-52-36z" fill="url(#bodyG)" />
      <path d="M58 132c10 10 24 14 40 14 18 0 33-5 42-16" stroke="#1F6E59" strokeWidth="3" fill="none" />
      <ellipse cx="94" cy="82" rx="38" ry="24" fill="#45B996" />
      <path d="M118 86c10 0 30 2 40 10-10 10-28 14-42 12-8-2-10-16 2-22z" fill="url(#billG)" />
      <ellipse cx="80" cy="78" rx="4.5" ry="5.5" fill="#141414" />
      <ellipse cx="101" cy="78" rx="4.5" ry="5.5" fill="#141414" />
      <ellipse cx="81.5" cy="76.5" rx="1.4" ry="1.6" fill="#fff" />
      <ellipse cx="102.5" cy="76.5" rx="1.4" ry="1.6" fill="#fff" />
      <path d="M73 90c6 4 14 4 20 0" stroke="#1F6E59" strokeWidth="2" fill="none" />
      <path d="M52 56h78l-8 18H60l-8-18z" fill="url(#hatG)" />
      <rect x="44" y="52" width="94" height="10" rx="3" fill="#1A1A1A" />
      <rect x="72" y="56" width="36" height="4" rx="2" fill="#FFCA28" opacity=".9" />
      <path d="M52 140l-18 10 18 2" fill="#FFB95F" />
      <path d="M132 140l18 10-18 2" fill="#FFB95F" />
      <path d="M110 122c10 8 20 10 32 8-6 10-18 16-34 14l2-22z" fill="#2E9A7E" opacity=".9" />
    </svg>
  );
}

function ParticleField() {
  const ref = useRef(null);
  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    let w = 0, h = 0, raf = 0;
    const particles = Array.from({ length: 34 }, () => ({
      x: Math.random(), y: Math.random(), r: 1.5 + Math.random() * 3.5,
      v: 0.00018 + Math.random() * 0.00035, a: 0.08 + Math.random() * 0.22, drift: (Math.random() - 0.5) * 0.0002
    }));
    const resize = () => { const p = canvas.parentElement; w = p.clientWidth; h = p.clientHeight; canvas.width = w; canvas.height = h; };
    resize();
    const draw = () => {
      ctx.clearRect(0, 0, w, h);
      for (const p of particles) {
        p.y -= p.v; p.x += p.drift;
        if (p.y < -0.05) { p.y = 1.05; p.x = Math.random(); }
        if (p.x < -0.05) p.x = 1.05; if (p.x > 1.05) p.x = -0.05;
        const x = p.x * w, y = p.y * h;
        const g = ctx.createRadialGradient(x, y, 0, x, y, p.r * 8);
        g.addColorStop(0, `rgba(255,202,40,${p.a})`);
        g.addColorStop(1, 'rgba(255,202,40,0)');
        ctx.fillStyle = g;
        ctx.beginPath(); ctx.arc(x, y, p.r * 8, 0, Math.PI * 2); ctx.fill();
        ctx.fillStyle = `rgba(255,225,140,${Math.min(0.8, p.a + 0.15)})`;
        ctx.beginPath(); ctx.arc(x, y, p.r, 0, Math.PI * 2); ctx.fill();
      }
      raf = requestAnimationFrame(draw);
    };
    raf = requestAnimationFrame(draw);
    window.addEventListener('resize', resize);
    return () => { cancelAnimationFrame(raf); window.removeEventListener('resize', resize); };
  }, []);
  return <canvas ref={ref} className="particle-field" aria-hidden="true" />;
}

function SelectBox({ label, icon, value, options, onChange }) {
  const [open, setOpen] = useState(false);
  const rootRef = useRef(null);
  useEffect(() => {
    const onDoc = (e) => { if (rootRef.current && !rootRef.current.contains(e.target)) setOpen(false); };
    document.addEventListener('mousedown', onDoc);
    return () => document.removeEventListener('mousedown', onDoc);
  }, []);
  return (
    <div className={`launch-select custom-select ${open ? 'open' : ''}`} ref={rootRef}>
      <label>{label}</label>
      <button type="button" className="select-box" onClick={() => setOpen(v => !v)} aria-expanded={open}>
        <span className="select-icon">{icon}</span>
        <span className="select-value">{value}</span>
        <ChevronDown size={16} className={`select-caret ${open ? 'rot' : ''}`} />
      </button>
      {open && (
        <div className="select-menu">
          {options.map(opt => (
            <button type="button" key={opt} className={`select-option ${opt === value ? 'selected' : ''}`}
              onClick={() => { onChange(opt); setOpen(false); }}>
              <span>{opt}</span>
              {opt === value && <Check size={14} />}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
function Sidebar({ active, onChange }) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="crown-mark"><PerryCrown size={40} /></div>
        <div><div className="brand-name">PERRY <span>VISUALS</span></div><div className="brand-caption">MINECRAFT CLIENT</div></div>
      </div>
      <div className="nav-scroll">
        {navItems.map((item) => {
          const Icon = item.icon;
          return (
            <div key={item.label}>
              {item.group && <div className="nav-group">{item.group}</div>}
              <button onClick={() => onChange(item.label)} className={`nav-item ${active === item.label ? "active" : ""}`}>
                <Icon size={18} /><span>{item.label}</span>{active === item.label && <span className="nav-active-dot" />}
              </button>
            </div>
          );
        })}
      </div>
      <div className="sidebar-art">
        <div className="art-glow" />
        <PerryMascot className="sidebar-mascot" />
        <div className="art-copy"><b>AGENT PERRY</b><span>ЧЁРНО-ЗОЛОТОЙ СТИЛЬ</span></div>
      </div>
      <div className="sidebar-bottom"><span className="online-dot" /> Сеть активна <span className="version-label">v1.3.2</span></div>
    </aside>
  );
}

function Header({ active }) {
  return (
    <div className="topbar">
      <div className="breadcrumbs"><span>PERRY VISUALS</span><ChevronRight size={14} /><b>{active}</b></div>
      <div className="top-actions">
        <div className="build-chip"><span className="online-dot" /> FABRIC READY</div>
        <button className="icon-button" aria-label="Уведомления"><Bell size={17} /></button>
        <div className="top-avatar">P</div>
      </div>
    </div>
  );
}

function Dashboard({ onNavigate, selectedVersion, setSelectedVersion, selectedLoader, setSelectedLoader, onPlay, playStatus, isSyncing, launchState }) {
  const playing = launchState?.state === 'running' || launchState?.state === 'starting' || isSyncing;
  const playLabel = launchState?.state === 'running' ? 'Игра запущена' : (isSyncing ? 'Запуск...' : 'Играть');
  return (
    <div className="dashboard">
      <section className="hero tilt-card">
        <ParticleField />
        <div className="hero-orb orb-one" /><div className="hero-orb orb-two" />
        <div className="hero-content">
          <div className="eyebrow"><span className="eyebrow-line" /> YOUR GAME. YOUR STYLE.</div>
          <h1>Выбери свой<br /><span>PERRY-стиль.</span></h1>
          <p>Лаунчер, моды и визуал в одной чёрно-золотой экосистеме.<br />Запускай Minecraft быстро и красиво.</p>
          <button className="hero-button" onClick={() => onNavigate("Сборки")}>Открыть сборки <ArrowUpRight size={17} /></button>
        </div>
        <div className="hero-emblem">
          <div className="emblem-ring"><PerryCrown size={112} className="hero-crown" /></div>
          <div className="emblem-caption">PERRY <b>VISUALS</b></div>
        </div>
        <PerryMascot className="hero-mascot" />
        <div className="hero-bottom-label">DESIGNED FOR MINECRAFT JAVA EDITION</div>
      </section>

      <section className="quick-launch panel">
        <div className="section-heading">
          <div><div className="section-kicker">БЫСТРЫЙ ЗАПУСК</div><h2>Быстрый запуск</h2></div>
          <span className="fabric-pill"><span className="online-dot" /> FABRIC LOADER</span>
        </div>
        <div className="launch-row">
          <SelectBox label="ВЕРСИЯ ИГРЫ" icon={<span className="minecraft-cube">■</span>} value={selectedVersion} options={versions} onChange={setSelectedVersion} />
          <SelectBox label="ЗАГРУЗЧИК" icon={<span className="fabric-icon">◈</span>} value={selectedLoader} options={loaders} onChange={setSelectedLoader} />
          <div className="launch-spacer" />
          <button className={`play-button ${playing ? 'is-busy' : ''}`} onClick={onPlay} disabled={playing}>
            <Play size={17} fill="currentColor" /> {playLabel}
          </button>
        </div>
        <div className="launch-foot">
          <span><ShieldCheck size={14} /> {playStatus || "Готов к запуску. Аккаунт, версия и Java проверяются автоматически."}</span>
          <span>{selectedLoader} • {selectedVersion}</span>
        </div>
      </section>

      <section className="section-block">
        <div className="section-heading compact">
          <div><div className="section-kicker">ТВОИ СБОРКИ</div><h2>Мои сборки</h2></div>
          <button className="text-link" onClick={() => onNavigate("Сборки")}>Все сборки <ChevronRight size={15} /></button>
        </div>
        <div className="pack-grid">
          {packs.map((pack, i) => {
            const Icon = pack.icon;
            return (
              <article className={`pack-card tilt-card ${i === 0 ? "featured" : ""}`} key={`${pack.name}-${pack.version}`}>
                <div className="pack-top">
                  <div className={`pack-icon ${pack.tone}`}><Icon size={19} /></div>
                  <span className={`pack-tag ${pack.tone}`}>{pack.tag}</span>
                  <button className="more-button" aria-label="Подробнее"><MoreHorizontal size={17} /></button>
                </div>
                <h3>{pack.name}</h3>
                <div className="pack-version">Minecraft Java • {pack.version}</div>
                <p>{pack.desc}</p>
                <div className="pack-footer">
                  <span><span className="online-dot" /> Fabric</span>
                  <button onClick={() => { setSelectedVersion(pack.version); }}>Выбрать <ChevronRight size={14} /></button>
                </div>
              </article>
            );
          })}
          <button className="add-pack tilt-card" onClick={() => onNavigate("Сборки")}>
            <span><Plus size={21} /></span><b>Добавить сборку</b><small>Импортируй свой мод/ресурспак</small>
          </button>
        </div>
      </section>

      <div className="bottom-grid">
        <section className="panel mini-panel">
          <div className="mini-heading"><div><Clock3 size={17} /><h2>Последний запуск</h2></div><button className="dots">•••</button></div>
          <div className="recent-item"><div className="recent-game">■</div><div className="recent-info"><b>Minecraft 1.21.11</b><span>Запуск через Fabric</span></div><span className="recent-status"><CircleCheck size={14} /> Готово</span></div>
          <div className="recent-item"><div className="recent-game old">■</div><div className="recent-info"><b>Minecraft 1.21.4</b><span>Стабильная сборка</span></div><span className="recent-time">Ранее</span></div>
        </section>
        <section className="panel mini-panel news-panel">
          <div className="mini-heading"><div><Newspaper size={17} /><h2>Новости</h2></div><button className="text-link">Все новости <ChevronRight size={14} /></button></div>
          <div className="news-feature"><div className="news-symbol"><Zap size={21} /></div>
            <div><span className="news-date">ОБНОВЛЕНИЕ</span><b>Новый интерфейс PERRY Visuals</b><p>Плавные анимации, частицы и удобный запуск игры.</p></div>
            <ExternalLink size={15} className="news-open" />
          </div>
        </section>
      </div>
    </div>
  );
}
function RightPanel({ onNavigate, account }) {
  const [copied, setCopied] = useState(false);
  const openTelegram = async () => {
    const url = 'https://t.me/suvik0';
    try {
      if (window.perryDesktop?.openExternal) {
        await window.perryDesktop.openExternal(url);
        return;
      }
    } catch {}
    window.open(url, '_blank', 'noopener,noreferrer');
  };
  const copyTelegram = async () => {
    const text = '@suvik0';
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      try {
        const ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
      } catch { return; }
    }
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };
  return (
    <aside className="right-panel">
      <div className="profile-card panel">
        <div className="right-title"><span>ПРОФИЛЬ</span><button className="dots" onClick={() => onNavigate("Аккаунт")}>•••</button></div>
        <div className="profile-main">
          <div className="skin-avatar"><div className="skin-head" /><div className="skin-body" /></div>
          <div><b>{account?.username || "Нет аккаунта"}</b><span className="account-type">Offline • локальный профиль</span></div>
          <button className="edit-profile" onClick={() => onNavigate("Аккаунт")} aria-label="Открыть аккаунт"><ChevronRight size={16} /></button>
        </div>
        <div className="account-switch">
          <button className="selected">Offline</button>
          <button onClick={() => onNavigate("Аккаунт")}>Управление</button>
        </div>
        <div className="profile-divider" />
        <div className="ready-line">
          <span className="ready-icon"><ShieldCheck size={16} /></span>
          <div><b>{account ? "Готов к игре" : "Добавь аккаунт"}</b><small>{account ? "Offline-аккаунт выбран" : "Нужен ник для запуска"}</small></div>
          <span className="online-dot" />
        </div>
      </div>
      <div className="ad-card panel">
        <div className="ad-badge">РЕКЛАМА</div>
        <div className="ad-glow" />
        <h3>Здесь могла быть реклама<br /><span>твоего сервера!</span></h3>
        <p>Пиши в Telegram для размещения.</p>
        <div className="ad-actions">
          <button className="ad-tg" onClick={openTelegram}>@suvik0 <ExternalLink size={13} /></button>
          <button className={`ad-copy ${copied ? 'copied' : ''}`} onClick={copyTelegram}>{copied ? 'Скопировано!' : 'Копировать'}</button>
        </div>
      </div>
      <div className="promo-card panel">
        <div className="promo-topline">PERRY VISUALS <span>★</span></div>
        <PerryMascot className="promo-mascot" />
        <h3>Твой стиль.<br /><span>Твой PERRY.</span></h3>
        <p>Настрой визуал так, как удобно тебе.</p>
        <button onClick={() => onNavigate("Visuals")}>Открыть Visuals <ChevronRight size={15} /></button>
        <div className="promo-decoration">PV</div>
      </div>
      <div className="right-footer"><span><Wifi size={13} /> Онлайн-режим лаунчера</span><span>Windows Desktop</span></div>
    </aside>
  );
}

function SecondaryPage({ active, selectedVersion, setSelectedVersion, accounts, setAccounts, settings, setSettings }) {
  const [nick, setNick] = useState("");
  const [notice, setNotice] = useState("");
  const [files, setFiles] = useState([]);
  const [javaBusy, setJavaBusy] = useState(false);
  const desktop = window.perryDesktop;

  const refreshFiles = async () => { if (desktop?.listFiles) { try { setFiles(await desktop.listFiles(selectedVersion, 'mods')); } catch { setFiles([]); } } };
  useEffect(() => { if (active === "Сборки") refreshFiles(); }, [active, selectedVersion]);

  const add = async () => { try { const d = await desktop.addAccount(nick); setAccounts(d); setNick(""); setNotice("Аккаунт добавлен."); } catch (e) { setNotice(e.message); } };
  const select = async (id) => { try { setAccounts(await desktop.selectAccount(id)); setNotice("Аккаунт выбран."); } catch (e) { setNotice(e.message); } };
  const remove = async (id) => { if (!confirm("Удалить этот Offline-аккаунт?")) return; setAccounts(await desktop.deleteAccount(id)); setNotice("Аккаунт удалён."); };
  const chooseDir = async () => { const dir = await desktop?.chooseGameDirectory(); if (dir) { const next = { ...settings, gameDirectory: dir }; setSettings(await desktop.saveSettings(next)); } };
  const chooseJava = async () => { const javaPath = await desktop?.chooseJavaPath(); if (javaPath) { const next = { ...settings, javaPath }; setSettings(await desktop.saveSettings(next)); setNotice("Путь к Java сохранён."); } };
  const installJava = async () => {
    try {
      setJavaBusy(true);
      setNotice(`Установка Temurin Java ${selectedVersion === "1.16.5" ? 8 : 21}...`);
      const result = await desktop?.installJava(selectedVersion);
      setNotice(result?.alreadyInstalled ? `Java ${result.major} уже установлена.` : `Java ${result.major} установлена: ${result.javawPath}`);
    } catch (e) { setNotice(`Ошибка установки Java: ${e.message}`); } finally { setJavaBusy(false); }
  };
  const importDropped = async (e, kind) => {
    e.preventDefault();
    const paths = [...e.dataTransfer.files].map(f => f.path).filter(Boolean);
    try { const r = await desktop.importFiles(selectedVersion, kind, paths); setNotice(`Добавлено файлов: ${r.added.length}`); refreshFiles(); } catch (err) { setNotice(err.message); }
  };
  const open = async (kind) => { try { await desktop.openGameFolder(selectedVersion, kind); } catch (e) { setNotice(e.message); } };
  const saveSettings = async (next) => { setSettings(next); await desktop?.saveSettings(next); };

  const desc = {
    "Версии": "Управляй версиями Minecraft и выбирай нужную для запуска.",
    "Сборки": "Моды и ресурспаки для каждой версии Minecraft.",
    "Аккаунт": "Создай и выбери локальный Offline-аккаунт.",
    "Настройки": "Память, папка игры, Java и поведение лаунчера.",
    "Visuals": "Функции Visuals настраиваются в игре через меню Right Shift.",
    "HUD": "HUD настраивается в игре через меню Right Shift.",
    "Utilities": "Утилиты настраиваются в игре через меню Right Shift."
  };

  return (
    <div className="secondary-page panel">
      <div className="section-kicker">PERRY VISUALS / WORKSPACE</div>
      <h1>{active}</h1>
      <p>{desc[active] || "Раздел PERRY Visuals."}</p>

      {active === "Аккаунт" && (
        <div className="workspace-grid">
          <section className="workspace-card">
            <h3>Добавить Offline-аккаунт</h3>
            <p>Введите ник (3-16 символов: латинские буквы, цифры или _).</p>
            <div className="inline-form">
              <input value={nick} maxLength={16} placeholder="Например, PerryPlayer" onChange={e => setNick(e.target.value)} onKeyDown={e => e.key === "Enter" && add()} />
              <button className="gold-button" onClick={add}><Plus size={15} /> Добавить</button>
            </div>
          </section>
          <section className="workspace-card">
            <h3>Мои аккаунты ({accounts.accounts?.length || 0})</h3>
            {!accounts.accounts?.length && <div className="empty-state">Аккаунтов нет. Добавьте первый ник выше.</div>}
            {accounts.accounts?.map(a => (
              <div className={`account-row ${a.id === accounts.selectedAccountId ? "chosen" : ""}`} key={a.id}>
                <div className="account-avatar">{a.username.slice(0, 1).toUpperCase()}</div>
                <div className="account-meta"><b>{a.username}</b><span>Offline-аккаунт</span></div>
                <button className="small-action" onClick={() => select(a.id)}>{a.id === accounts.selectedAccountId ? "Выбран" : "Выбрать"}</button>
                <button className="delete-action" title="Удалить" onClick={() => remove(a.id)}>×</button>
              </div>
            ))}
          </section>
        </div>
      )}

      {active === "Настройки" && (
        <div className="workspace-card settings-card">
          <h3>Настройки запуска</h3>
          <div className="setting-line"><div><b>Память (RAM)</b><span>Максимальный объём RAM для Minecraft</span></div><strong>{settings.memory} ГБ</strong></div>
          <input className="ram-slider" type="range" min="2" max="16" step="1" value={settings.memory} onChange={e => saveSettings({ ...settings, memory: Number(e.target.value) })} />
          <div className="range-labels"><span>2 ГБ</span><span>16 ГБ</span></div>

          <div className="setting-line folder-setting">
            <div><b>Папка игры</b><span>{settings.gameDirectory || "По умолчанию: %USERPROFILE%/.perryvisuals/game"}</span></div>
            <button className="gold-button" onClick={chooseDir}>Выбрать папку</button>
          </div>

          <div className="java-setting">
            <div className="setting-line"><div><b>Java для Minecraft</b><span>{settings.javaPath || `Автоматически: Temurin Java ${selectedVersion === "1.16.5" ? 8 : 21} (Windows x64)`}</span></div></div>
            <input className="java-path-input" value={settings.javaPath || ""} placeholder="Путь к javaw.exe (оставьте пустым для автоустановки)" onChange={e => setSettings({ ...settings, javaPath: e.target.value })} />
            <div className="java-actions">
              <button className="outline-button" onClick={chooseJava}>Выбрать javaw.exe</button>
              <button className="gold-button" disabled={javaBusy} onClick={installJava}>{javaBusy ? "Установка..." : "Установить Java автоматически"}</button>
              <button className="outline-button" onClick={() => saveSettings(settings)}>Сохранить путь</button>
            </div>
            <small>Для Minecraft 1.16.5 используется Java 8, для 1.21.4 и 1.21.11 — Java 21. Автоматическая Java ставится в %USERPROFILE%\.perryvisuals\java\.</small>
          </div>

          <div className="setting-line toggle-setting">
            <div><b>Разрешить запуск нескольких окон</b><span>По умолчанию выключено. Если включить — лаунчер не будет блокировать повторный запуск Minecraft.</span></div>
            <button className={`toggle ${settings.allowMultipleInstances ? 'on' : ''}`} onClick={() => saveSettings({ ...settings, allowMultipleInstances: !settings.allowMultipleInstances })} aria-pressed={!!settings.allowMultipleInstances}>
              <span className="toggle-knob" />
            </button>
          </div>
        </div>
      )}

      {active === "Сборки" && (
        <>
          <div className="version-tabs">{versions.map(v => <button key={v} className={selectedVersion === v ? "active" : ""} onClick={() => setSelectedVersion(v)}>Minecraft {v}</button>)}</div>
          <div className="workspace-grid">
            <section className="workspace-card">
              <h3>Моды для {selectedVersion}</h3>
              <p>Перетащите .jar сюда или откройте папку mods.</p>
              <div className="drop-zone" onDragOver={e => e.preventDefault()} onDrop={e => importDropped(e, "mods")}><Package size={25} /><b>Перетащите .jar моды</b><span>Файлы будут скопированы в mods выбранной версии</span></div>
              <button className="outline-button" onClick={() => open("mods")}>Открыть папку mods</button>
            </section>
            <section className="workspace-card">
              <h3>Ресурспаки для {selectedVersion}</h3>
              <p>Перетащите ZIP-архивы ресурспаков.</p>
              <div className="drop-zone" onDragOver={e => e.preventDefault()} onDrop={e => importDropped(e, "resourcepacks")}><Download size={25} /><b>Перетащите .zip ресурспаки</b><span>Файлы будут скопированы в resourcepacks</span></div>
              <button className="outline-button" onClick={() => open("resourcepacks")}>Открыть папку resourcepacks</button>
            </section>
          </div>
          <section className="workspace-card file-list">
            <h3>Файлы в папке mods</h3>
            {files.length ? files.map(f => <div className="file-row" key={f.name}><Package size={15} />{f.name}<span>{(f.size / 1024 / 1024).toFixed(2)} MB</span></div>) : <div className="empty-state">Папка mods пуста.</div>}
          </section>
        </>
      )}

      {active === "Версии" && (
        <div className="version-list">
          {versions.map(v => (
            <button key={v} className={`version-row ${selectedVersion === v ? "chosen" : ""}`} onClick={() => setSelectedVersion(v)}>
              <span className="version-cube">■</span>
              <span><b>Minecraft Java {v}</b><small>Fabric Loader • поддерживается PERRY Visuals</small></span>
              <strong>{selectedVersion === v ? "Выбрана" : "Выбрать"}</strong>
            </button>
          ))}
        </div>
      )}

      {(active === "Visuals" || active === "HUD" || active === "Utilities") && (
        <div className="workspace-card">
          <h3>Настройка в игре</h3>
          <p>Откройте Minecraft, зайдите в мир/меню и нажмите <b>Right Shift</b>. В PERRY Visuals меню есть поиск, русские описания, тумблеры, настройки по ПКМ и смена ника через кнопку на главном экране.</p>
        </div>
      )}

      {notice && <div className="notice-line">{notice}</div>}
    </div>
  );
}
function UpdateBanner({ status, onInstall }) {
  if (!status || ['not-available', 'checking'].includes(status.state)) return null;
  if (status.state === 'error') return null;
  const downloading = status.state === 'downloading' || status.state === 'available';
  const downloaded = status.state === 'downloaded';
  return (
    <div className={`update-banner ${downloaded ? 'ready' : ''}`}>
      <div className="update-banner-copy">
        <b>{downloaded ? `Обновление ${status.version || ''} готово` : 'Загрузка обновления PERRY Visuals'}</b>
        <span>{downloaded ? 'Перезапустите лаунчер, чтобы установить новую версию.' : `Скачивание ${status.percent || 0}%`}</span>
        {downloading && <div className="update-progress"><div style={{ width: `${status.percent || 0}%` }} /></div>}
      </div>
      {downloaded && <button className="update-restart" onClick={onInstall}>Перезапустить <ArrowUpRight size={14} /></button>}
    </div>
  );
}

export default function App() {
  const [active, setActive] = useState("Главная");
  const [selectedVersion, setSelectedVersion] = useState("1.21.11");
  const [selectedLoader, setSelectedLoader] = useState("Fabric");
  const [playStatus, setPlayStatus] = useState("");
  const [isSyncing, setIsSyncing] = useState(false);
  const [progress, setProgress] = useState(null);
  const [accounts, setAccounts] = useState({ accounts: [], selectedAccountId: null });
  const [settings, setSettings] = useState({ memory: 4, gameDirectory: "", javaPath: "", allowMultipleInstances: false });
  const [updateStatus, setUpdateStatus] = useState(null);
  const [launchState, setLaunchState] = useState({ state: 'idle' });
  const account = accounts.accounts?.find(a => a.id === accounts.selectedAccountId);

  useEffect(() => {
    if (window.perryDesktop) {
      window.perryDesktop.getAccounts().then(setAccounts).catch(console.error);
      window.perryDesktop.getSettings().then(setSettings).catch(console.error);
      const offProgress = window.perryDesktop.onProgress(setProgress);
      const offJavaProgress = window.perryDesktop.onJavaProgress?.(setProgress);
      const offLaunchError = window.perryDesktop.onLaunchError?.(message => window.alert(`Minecraft завершился с ошибкой.\n\n${message}`));
      const offUpdates = window.perryDesktop.onUpdateStatus?.(setUpdateStatus);
      const offLaunchState = window.perryDesktop.onLaunchState?.(s => {
        setLaunchState(s);
        if (s.state === 'running') { setPlayStatus('Minecraft запущен. Лаунчер появится снова после закрытия игры.'); setIsSyncing(false); }
        if (s.state === 'idle') { setIsSyncing(false); if (s.error) setPlayStatus(`Ошибка запуска: ${s.error}`); }
        if (s.state === 'starting') { setIsSyncing(true); setPlayStatus('Запуск Minecraft...'); }
      });
      return () => { offProgress?.(); offJavaProgress?.(); offLaunchError?.(); offUpdates?.(); offLaunchState?.(); };
    }
  }, []);

  const handlePlay = async () => {
    if (!account) { setActive("Аккаунт"); setPlayStatus("Сначала добавьте Offline-аккаунт."); return; }
    if (!window.perryDesktop?.launchMinecraft) { setPlayStatus("Запуск доступен только в desktop-приложении."); return; }
    if (isSyncing || launchState?.state === 'running' || launchState?.state === 'starting') return;
    setIsSyncing(true);
    setProgress({ percent: 2, message: "Подготовка запуска..." });
    try {
      const result = await window.perryDesktop.launchMinecraft({
        version: selectedVersion,
        username: account.username,
        memory: settings.memory * 1024,
        gameDirectory: settings.gameDirectory,
        javaPath: settings.javaPath
      });
      setPlayStatus(result.message || "Minecraft запущен.");
    } catch (error) {
      const message = error?.message || "Неизвестная ошибка";
      setPlayStatus(`Ошибка запуска: ${message}`);
      window.alert(`Не удалось запустить Minecraft ${selectedVersion}.\n\n${message}`);
    } finally {
      // isSyncing will also be cleared by launch-state events; keep safe fallback
      setTimeout(() => { setProgress(null); }, 1200);
    }
  };

  return (
    <div className="app-shell">
      <ParticleField />
      <div className="ambient-glow glow-a" />
      <div className="ambient-glow glow-b" />
      <Sidebar active={active} onChange={setActive} />
      <main className="main-area">
        <Header active={active} />
        <UpdateBanner status={updateStatus} onInstall={() => window.perryDesktop?.installUpdate()} />
        {active === "Главная"
          ? <Dashboard onNavigate={setActive} selectedVersion={selectedVersion} setSelectedVersion={setSelectedVersion} selectedLoader={selectedLoader} setSelectedLoader={setSelectedLoader} onPlay={handlePlay} playStatus={playStatus} isSyncing={isSyncing} launchState={launchState} />
          : <SecondaryPage active={active} selectedVersion={selectedVersion} setSelectedVersion={setSelectedVersion} accounts={accounts} setAccounts={setAccounts} settings={settings} setSettings={setSettings} />}
      </main>
      <RightPanel onNavigate={setActive} account={account} />
      {progress && (
        <div className="download-toast">
          <div className="download-top"><b>{progress.message || "Запуск Minecraft..."}</b><span>{progress.percent || 0}%</span></div>
          <div className="progress-track"><div style={{ width: `${progress.percent || 0}%` }} /></div>
        </div>
      )}
    </div>
  );
}
