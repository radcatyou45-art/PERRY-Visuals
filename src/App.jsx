import { useState } from "react";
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
  return <div className={`crown-mark ${small ? "crown-small" : ""}`}><Crown size={small ? 18 : 23} strokeWidth={2.5} /></div>;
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
    <div className="top-actions"><div className="build-chip"><span className="online-dot" /> CLIENT BUILD 01</div><button className="icon-button" aria-label="Уведомления"><Bell size={17} /></button><div className="top-avatar">S</div></div>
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
      <div className="hero-emblem"><div className="emblem-ring"><Crown size={92} strokeWidth={1.1} /></div><div className="emblem-caption">PERRY <b>VISUALS</b></div></div>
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

function RightPanel({ onNavigate }) {
  return <aside className="right-panel">
    <div className="profile-card panel">
      <div className="right-title"><span>ПРОФИЛЬ</span><button className="dots">···</button></div>
      <div className="profile-main"><div className="skin-avatar"><div className="skin-head" /><div className="skin-body" /></div><div><b>suvik</b><span className="account-type">Локальный профиль</span></div><button className="edit-profile" onClick={() => onNavigate("Аккаунт")}><ChevronRight size={16} /></button></div>
      <div className="account-switch"><button className="selected">Offline</button><button onClick={() => onNavigate("Аккаунт")}>Лицензия</button></div>
      <div className="profile-divider" />
      <div className="ready-line"><span className="ready-icon"><ShieldCheck size={16} /></span><div><b>Готов к игре</b><small>Все системы работают</small></div><span className="online-dot" /></div>
    </div>

    <div className="servers-section">
      <div className="right-section-title"><b>ПОСЛЕДНИЕ СЕРВЕРЫ</b><button className="dots">···</button></div>
      <div className="server-card"><div className="server-mark">P</div><div className="server-info"><b>PERRY SMP</b><span>perrysmp.ru-mc.ru</span></div><div className="server-online"><span className="online-dot" /> —</div></div>
      <div className="server-card"><div className="server-mark muted-mark">M</div><div className="server-info"><b>Minecraft Server</b><span>Не подключён</span></div><div className="server-online offline">—</div></div>
      <button className="add-server" onClick={() => onNavigate("Версии")}><Plus size={14} /> Добавить сервер</button>
    </div>

    <div className="promo-card">
      <div className="promo-topline">PERRY VISUALS <span>✦</span></div>
      <div className="promo-crown"><Crown size={36} /></div>
      <h3>Твой стиль.<br /><span>Твой визуал.</span></h3>
      <p>Настрой игру так, как нравится именно тебе.</p>
      <button onClick={() => onNavigate("Visuals")}>Настроить Visuals <ChevronRight size={15} /></button>
      <div className="promo-decoration">PV</div>
    </div>
    <div className="right-footer"><span><Wifi size={13} /> Подключение активно</span><span>Windows Desktop</span></div>
  </aside>;
}

function SecondaryPage({ active }) {
  const descriptions = {
    "Версии": "Управляй установленными версиями Minecraft и загрузчиками.",
    "Сборки": "Твои игровые профили и установленные сборки клиента.",
    "Аккаунт": "Настрой профиль и способ авторизации Minecraft.",
    "Visuals": "Визуальные функции клиента PERRY Visuals.",
    "HUD": "Настрой элементы интерфейса прямо в игре.",
    "Utilities": "Дополнительные инструменты и удобные функции.",
    "Настройки": "Параметры приложения PERRY Visuals."
  };
  return <div className="secondary-page panel"><div className="section-kicker">PERRY VISUALS / WORKSPACE</div><h1>{active}</h1><p>{descriptions[active] || "Раздел PERRY Visuals."}</p><div className="coming-card"><div className="coming-icon"><Settings size={22} /></div><div><b>Этот раздел будет настроен на следующем этапе</b><span>Сейчас мы завершаем основу интерфейса и главного экрана.</span></div></div></div>;
}

export default function App() {
  const [active, setActive] = useState("Главная");
  const [selectedVersion, setSelectedVersion] = useState("1.21.11");
  const [playStatus, setPlayStatus] = useState("");
  const [isSyncing, setIsSyncing] = useState(false);
  const handlePlay = async () => {
    if (!window.perryDesktop?.launchMinecraft) {
      setPlayStatus("Синхронизация доступна в desktop-сборке.");
      return;
    }
    setIsSyncing(true);
    setPlayStatus("Проверяем мод, устанавливаем Fabric и запускаем Minecraft…");
    try {
      const result = await window.perryDesktop.launchMinecraft({
        version: selectedVersion,
        username: "suvik",
        memory: 4096
      });
      setPlayStatus(result.message || `Minecraft ${selectedVersion} запущен.`);
    } catch (error) {
      const message = error?.message || "Неизвестная ошибка запуска.";
      setPlayStatus(`Ошибка запуска: ${message}`);
      window.alert(`Не удалось запустить Minecraft ${selectedVersion}.\n\n${message}\n\nПроверь Java, подключение к интернету и manifest.json.`);
    } finally {
      setIsSyncing(false);
    }
  };
  return <div className="app-shell">
    <Sidebar active={active} onChange={setActive} />
    <main className="main-area"><Header active={active} />{active === "Главная" ? <Dashboard onNavigate={setActive} selectedVersion={selectedVersion} setSelectedVersion={setSelectedVersion} onPlay={handlePlay} playStatus={playStatus} isSyncing={isSyncing} /> : <SecondaryPage active={active} />}</main>
    <RightPanel onNavigate={setActive} />
  </div>;
}
