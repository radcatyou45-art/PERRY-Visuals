import { useEffect, useMemo, useRef, useState } from "react";
import pkg from "../package.json";
import {
  Home, Layers3, Package, UserRound, Eye, Activity, Wrench, Settings,
  Play, ChevronRight, Plus, ShieldCheck, ExternalLink, Sparkles, Download,
  Gamepad2, CircleCheck, Copy, Check, Send, Zap, Trash2, Server, Wifi
} from "lucide-react";

const APP_VERSION = pkg.version || "1.3.12";

const navItems = [
  { label: "Главная", icon: Home },
  { label: "Версии", icon: Layers3 },
  { label: "Сборки", icon: Package },
  { label: "Аккаунт", icon: UserRound },
  { label: "Visuals", icon: Eye, divider: true },
  { label: "HUD", icon: Activity },
  { label: "Utilities", icon: Wrench },
  { label: "Настройки", icon: Settings, divider: true }
];

const versions = ["1.16.5", "1.21.4", "1.21.11"];

const quickServers = [
  { name: "FunTime", host: "funtime.su", online: "2 481", mode: "Анархия", version: "1.16.5", letter: "F", tone: "gold" },
  { name: "ReallyWorld", host: "reallyworld.ru", online: "1 904", mode: "Выживание", version: "1.21.4", letter: "R", tone: "amber" },
  { name: "HolyWorld", host: "holyworld.ru", online: "3 120", mode: "Гриферский", version: "1.21.4", letter: "H", tone: "green" },
  { name: "MineBlaze", host: "mineblaze.net", online: "876", mode: "Анархия", version: "1.21.11", letter: "M", tone: "red" }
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
    const particles = Array.from({ length: 32 }, () => ({
      x: Math.random(), y: Math.random(), r: 1.2 + Math.random() * 3,
      v: 0.00016 + Math.random() * 0.00032, a: 0.06 + Math.random() * 0.18, drift: (Math.random() - 0.5) * 0.0002
    }));
    const resize = () => {
      const p = canvas.parentElement;
      w = Math.max(1, p.clientWidth); h = Math.max(1, p.clientHeight);
      const scale = Math.min(window.devicePixelRatio || 1, 4);
      canvas.width = Math.round(w * scale); canvas.height = Math.round(h * scale);
      ctx.setTransform(scale, 0, 0, scale, 0, 0);
    };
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
        ctx.fillStyle = `rgba(255,225,140,${Math.min(0.7, p.a + 0.14)})`;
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

/* ------------------------------------------------------------------ */
/* Self-contained WebGL Minecraft skin viewer (64x64 classic skin)     */
/* ------------------------------------------------------------------ */

const M4 = {
  mul(a, b) {
    const o = new Float32Array(16);
    for (let c = 0; c < 4; c++) {
      for (let r = 0; r < 4; r++) {
        let sum = 0;
        for (let k = 0; k < 4; k++) sum += a[k * 4 + r] * b[c * 4 + k];
        o[c * 4 + r] = sum;
      }
    }
    return o;
  },
  perspective(fovy, aspect, near, far) {
    const f = 1 / Math.tan(fovy / 2);
    const nf = 1 / (near - far);
    return new Float32Array([
      f / aspect, 0, 0, 0,
      0, f, 0, 0,
      0, 0, (far + near) * nf, -1,
      0, 0, 2 * far * near * nf, 0
    ]);
  },
  translate(x, y, z) {
    return new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1]);
  },
  scale(s) {
    return new Float32Array([s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0, 0, 0, 0, 1]);
  },
  rotX(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Float32Array([1, 0, 0, 0, 0, c, s, 0, 0, -s, c, 0, 0, 0, 0, 1]);
  },
  rotY(a) {
    const c = Math.cos(a), s = Math.sin(a);
    return new Float32Array([c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, 0, 0, 0, 1]);
  }
};

const SKIN_PARTS = [
  // head, body, right arm, left arm, right leg, left leg
  { x: -4, y: 24, z: -4, w: 8, h: 8, d: 8, u: 0, v: 0, ou: 32, ov: 0, inflate: 0.5 },
  { x: -4, y: 12, z: -2, w: 8, h: 12, d: 4, u: 16, v: 16, ou: 16, ov: 32, inflate: 0.25 },
  { x: -8, y: 12, z: -2, w: 4, h: 12, d: 4, u: 40, v: 16, ou: 40, ov: 32, inflate: 0.25 },
  { x: 4, y: 12, z: -2, w: 4, h: 12, d: 4, u: 32, v: 48, ou: 48, ov: 48, inflate: 0.25 },
  { x: -4, y: 0, z: -2, w: 4, h: 12, d: 4, u: 0, v: 16, ou: 0, ov: 32, inflate: 0.25 },
  { x: 0, y: 0, z: -2, w: 4, h: 12, d: 4, u: 16, v: 48, ou: 0, ov: 48, inflate: 0.25 }
];

function buildSkinGeometry() {
  const out = [];

  const addFace = (p1, p2, p3, p4, n, rect) => {
    const [u, v, rw, rh] = rect;
    const u0 = u / 64, u1 = (u + rw) / 64;
    const vt = 1 - v / 64, vb = 1 - (v + rh) / 64;
    const pts = [p1, p2, p3, p4];
    const uvs = [[u0, vt], [u1, vt], [u1, vb], [u0, vb]];
    for (const i of [0, 1, 2, 0, 2, 3]) {
      out.push(pts[i][0], pts[i][1], pts[i][2], n[0], n[1], n[2], uvs[i][0], uvs[i][1]);
    }
  };

  const addBox = (part, u, v, inflate) => {
    const { w, h, d } = part;
    const x0 = part.x - inflate, x1 = part.x + w + inflate;
    const y0 = part.y - inflate, y1 = part.y + h + inflate;
    const z0 = part.z - inflate, z1 = part.z + d + inflate;

    // top +Y, bottom -Y
    addFace([x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1], [0, 1, 0], [u + d, v, w, d]);
    addFace([x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0], [0, -1, 0], [u + d + w, v, w, d]);
    // character right (-X), front (+Z), character left (+X), back (-Z)
    addFace([x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0], [-1, 0, 0], [u, v + d, d, h]);
    addFace([x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1], [0, 0, 1], [u + d, v + d, w, h]);
    addFace([x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1], [1, 0, 0], [u + d + w, v + d, d, h]);
    addFace([x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0], [0, 0, -1], [u + d + w + d, v + d, w, h]);
  };

  for (const part of SKIN_PARTS) {
    addBox(part, part.u, part.v, 0);
    addBox(part, part.ou, part.ov, part.inflate);
  }
  return new Float32Array(out);
}

function fillTexRect(ctx, color, x, y, w, h) {
  ctx.fillStyle = color;
  ctx.fillRect(x, y, w, h);
}

function paintBoxTex(ctx, u, v, w, h, d, painter) {
  painter(ctx, u + d, v, w, d, 'top');
  painter(ctx, u + d + w, v, w, d, 'bottom');
  painter(ctx, u, v + d, d, h, 'right');
  painter(ctx, u + d, v + d, w, h, 'front');
  painter(ctx, u + d + w, v + d, d, h, 'left');
  painter(ctx, u + d + w + d, v + d, w, h, 'back');
}

let defaultSkinCanvas = null;
function getDefaultSkinCanvas() {
  if (defaultSkinCanvas) return defaultSkinCanvas;
  const canvas = document.createElement('canvas');
  canvas.width = 64; canvas.height = 64;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 64, 64);
  const SKIN = '#d7a37a', SKIN_DARK = '#b8835d', HAIR = '#2a1a12', INK = '#15171e', PANTS = '#1b1e27', GOLD = '#ffca28';

  // Head base
  paintBoxTex(ctx, 0, 0, 8, 8, 8, (c, x, y, w, h, face) => {
    fillTexRect(c, SKIN, x, y, w, h);
    if (face === 'top') {
      fillTexRect(c, HAIR, x, y, w, h);
      fillTexRect(c, GOLD, x + 1, y + 2, w - 2, 1);
    } else if (face === 'bottom') {
      fillTexRect(c, SKIN_DARK, x, y, w, h);
    } else {
      fillTexRect(c, HAIR, x, y, w, 2);
      if (face === 'front') {
        fillTexRect(c, '#f4f4f4', x + 1, y + 4, 2, 1);
        fillTexRect(c, '#f4f4f4', x + 5, y + 4, 2, 1);
        fillTexRect(c, '#1a1a1a', x + 2, y + 4, 1, 1);
        fillTexRect(c, '#1a1a1a', x + 5, y + 4, 1, 1);
        fillTexRect(c, '#8f5c46', x + 3, y + 6, 2, 1);
      }
      if (face === 'back') fillTexRect(c, HAIR, x, y, w, 4);
    }
  });
  // Head overlay: gold crown band
  paintBoxTex(ctx, 32, 0, 8, 8, 8, (c, x, y, w, h, face) => {
    if (face === 'front' || face === 'back' || face === 'left' || face === 'right') {
      fillTexRect(c, GOLD, x, y, w, 2);
      fillTexRect(c, '#ffe08a', x, y, w, 1);
    }
    if (face === 'front') {
      fillTexRect(c, GOLD, x + 1, y - 1, 1, 1);
      fillTexRect(c, GOLD, x + 4, y - 1, 1, 1);
      fillTexRect(c, GOLD, x + 6, y - 1, 1, 1);
      fillTexRect(c, '#ff4d4d', x + 3, y, 2, 1);
    }
    if (face === 'top') fillTexRect(c, '#e2b024', x, y, w, h);
  });
  // Body base: black hoodie with gold trim
  paintBoxTex(ctx, 16, 16, 8, 12, 4, (c, x, y, w, h, face) => {
    fillTexRect(c, INK, x, y, w, h);
    if (face === 'front') {
      fillTexRect(c, GOLD, x + 3, y, 2, h);
      fillTexRect(c, GOLD, x, y + h - 2, w, 2);
      fillTexRect(c, '#232833', x + 1, y + 1, 2, 2);
      fillTexRect(c, '#232833', x + 5, y + 1, 2, 2);
    }
    if (face === 'top') fillTexRect(c, '#232833', x, y, w, h);
    if (face === 'back') fillTexRect(c, GOLD, x, y + 3, w, 1);
  });
  // Arms: black sleeves + skin hands
  const armPainter = (c, x, y, w, h, face) => {
    if (face === 'top') { fillTexRect(c, INK, x, y, w, h); return; }
    if (face === 'bottom') { fillTexRect(c, SKIN_DARK, x, y, w, h); return; }
    fillTexRect(c, SKIN, x, y, w, h);
    fillTexRect(c, INK, x, y, w, Math.floor(h * 0.58));
    fillTexRect(c, GOLD, x, y + Math.floor(h * 0.58), w, 1);
  };
  paintBoxTex(ctx, 40, 16, 4, 12, 4, armPainter);
  paintBoxTex(ctx, 32, 48, 4, 12, 4, armPainter);
  // Legs: dark pants + black shoes with gold accent
  const legPainter = (c, x, y, w, h, face) => {
    if (face === 'top') { fillTexRect(c, PANTS, x, y, w, h); return; }
    if (face === 'bottom') { fillTexRect(c, '#0d0e12', x, y, w, h); return; }
    fillTexRect(c, PANTS, x, y, w, h);
    fillTexRect(c, '#0d0e12', x, y + h - 3, w, 3);
    if (face === 'front') fillTexRect(c, GOLD, x, y + h - 3, w, 1);
  };
  paintBoxTex(ctx, 0, 16, 4, 12, 4, legPainter);
  paintBoxTex(ctx, 16, 48, 4, 12, 4, legPainter);

  defaultSkinCanvas = canvas;
  return canvas;
}

function createSkinRenderer(canvas) {
  const gl = canvas.getContext('webgl', { alpha: true, antialias: true, premultipliedAlpha: false, powerPreference: 'high-performance' }) ||
    canvas.getContext('experimental-webgl', { alpha: true, antialias: true });
  if (!gl) return null;

  const compile = (type, source) => {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
      gl.deleteShader(shader);
      return null;
    }
    return shader;
  };
  const vsSource = `
    attribute vec3 aPos;
    attribute vec3 aNormal;
    attribute vec2 aUv;
    uniform mat4 uProj;
    uniform mat4 uModel;
    varying vec2 vUv;
    varying float vLight;
    void main() {
      gl_Position = uProj * uModel * vec4(aPos, 1.0);
      vUv = aUv;
      vec3 n = normalize(mat3(uModel) * aNormal);
      vec3 lightDir = normalize(vec3(-0.35, 0.75, 0.65));
      vLight = 0.68 + 0.32 * max(dot(n, lightDir), 0.0);
    }`;
  const fsSource = `
    precision mediump float;
    varying vec2 vUv;
    varying float vLight;
    uniform sampler2D uTex;
    uniform float uAlpha;
    void main() {
      vec4 c = texture2D(uTex, vUv);
      if (c.a < 0.06) discard;
      gl_FragColor = vec4(c.rgb * vLight, c.a * uAlpha);
    }`;
  const vs = compile(gl.VERTEX_SHADER, vsSource);
  const fs = compile(gl.FRAGMENT_SHADER, fsSource);
  if (!vs || !fs) return null;
  const program = gl.createProgram();
  gl.attachShader(program, vs);
  gl.attachShader(program, fs);
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return null;
  gl.useProgram(program);

  const geometry = buildSkinGeometry();
  const buffer = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
  gl.bufferData(gl.ARRAY_BUFFER, geometry, gl.STATIC_DRAW);
  const stride = 8 * 4;
  const aPos = gl.getAttribLocation(program, 'aPos');
  const aNormal = gl.getAttribLocation(program, 'aNormal');
  const aUv = gl.getAttribLocation(program, 'aUv');
  gl.enableVertexAttribArray(aPos); gl.vertexAttribPointer(aPos, 3, gl.FLOAT, false, stride, 0);
  gl.enableVertexAttribArray(aNormal); gl.vertexAttribPointer(aNormal, 3, gl.FLOAT, false, stride, 12);
  gl.enableVertexAttribArray(aUv); gl.vertexAttribPointer(aUv, 2, gl.FLOAT, false, stride, 24);

  const uProj = gl.getUniformLocation(program, 'uProj');
  const uModel = gl.getUniformLocation(program, 'uModel');
  const uTex = gl.getUniformLocation(program, 'uTex');
  const uAlpha = gl.getUniformLocation(program, 'uAlpha');
  gl.uniform1i(uTex, 0);

  const texture = gl.createTexture();
  gl.activeTexture(gl.TEXTURE0);
  gl.bindTexture(gl.TEXTURE_2D, texture);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);

  const setTexture = source => {
    if (!source) return;
    gl.bindTexture(gl.TEXTURE_2D, texture);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
  };
  setTexture(getDefaultSkinCanvas());

  gl.enable(gl.DEPTH_TEST);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
  gl.disable(gl.CULL_FACE);

  const state = {
    yaw: -0.48, pitch: 0.1, dragging: false, lastX: 0, lastY: 0, velYaw: 0,
    raf: 0, disposed: false, lastTime: performance.now(), width: 0, height: 0
  };

  const resize = () => {
    const rect = canvas.getBoundingClientRect();
    const dpr = Math.min(window.devicePixelRatio || 1, 4);
    const w = Math.max(1, Math.round(rect.width * dpr));
    const h = Math.max(1, Math.round(rect.height * dpr));
    if (w !== state.width || h !== state.height) {
      state.width = w; state.height = h;
      canvas.width = w; canvas.height = h;
    }
  };
  const observer = typeof ResizeObserver !== 'undefined' ? new ResizeObserver(resize) : null;
  observer?.observe(canvas);
  resize();

  const onPointerDown = e => {
    state.dragging = true;
    state.lastX = e.clientX; state.lastY = e.clientY;
    state.velYaw = 0;
    canvas.setPointerCapture?.(e.pointerId);
    canvas.classList.add('grabbing');
  };
  const onPointerMove = e => {
    if (!state.dragging) return;
    const dx = e.clientX - state.lastX;
    const dy = e.clientY - state.lastY;
    state.lastX = e.clientX; state.lastY = e.clientY;
    state.yaw += dx * 0.011;
    state.pitch = Math.max(-0.55, Math.min(0.55, state.pitch + dy * 0.008));
    state.velYaw = dx * 0.011;
  };
  const onPointerUp = e => {
    state.dragging = false;
    canvas.releasePointerCapture?.(e.pointerId);
    canvas.classList.remove('grabbing');
  };
  canvas.addEventListener('pointerdown', onPointerDown);
  canvas.addEventListener('pointermove', onPointerMove);
  canvas.addEventListener('pointerup', onPointerUp);
  canvas.addEventListener('pointercancel', onPointerUp);

  const frame = now => {
    if (state.disposed) return;
    const dt = Math.min(0.05, (now - state.lastTime) / 1000);
    state.lastTime = now;
    if (!state.dragging) {
      if (Math.abs(state.velYaw) > 0.0015) {
        state.yaw += state.velYaw;
        state.velYaw *= 0.93;
      } else {
        state.yaw += 0.34 * dt;
      }
    }
    resize();
    gl.viewport(0, 0, state.width, state.height);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    const aspect = state.width / Math.max(1, state.height);
    const proj = M4.perspective(28.5 * Math.PI / 180, aspect, 0.1, 250);
    // Smooth full-body idle animation: gentle breathing bob, shoulder sway and slight tilt.
    const bob = Math.sin(now / 860) * 0.72;
    const sway = Math.sin(now / 1450) * 0.06;
    const tilt = Math.sin(now / 1750) * 0.014;
    const drift = Math.sin(now / 1180) * 0.32;
    const view = M4.translate(0, 0, -69);
    const model = M4.mul(
      M4.mul(view, M4.mul(M4.rotX(state.pitch + tilt), M4.rotY(state.yaw + sway))),
      M4.translate(drift, -16 + bob, 0)
    );
    gl.uniformMatrix4fv(uProj, false, proj);
    gl.uniformMatrix4fv(uModel, false, model);
    gl.uniform1f(uAlpha, 1.0);
    gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
    gl.drawArrays(gl.TRIANGLES, 0, geometry.length / 8);
    state.raf = requestAnimationFrame(frame);
  };
  state.raf = requestAnimationFrame(frame);

  return {
    setTexture,
    dispose() {
      state.disposed = true;
      cancelAnimationFrame(state.raf);
      observer?.disconnect();
      canvas.removeEventListener('pointerdown', onPointerDown);
      canvas.removeEventListener('pointermove', onPointerMove);
      canvas.removeEventListener('pointerup', onPointerUp);
      canvas.removeEventListener('pointercancel', onPointerUp);
      gl.deleteBuffer(buffer);
      gl.deleteTexture(texture);
      gl.deleteProgram(program);
      gl.deleteShader(vs);
      gl.deleteShader(fs);
    }
  };
}

function SkinStage({ username }) {
  const canvasRef = useRef(null);
  const rendererRef = useRef(null);
  const [failed, setFailed] = useState(false);
  const [loadingSkin, setLoadingSkin] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    let renderer = null;
    try { renderer = createSkinRenderer(canvas); } catch { renderer = null; }
    if (!renderer) { setFailed(true); return; }
    rendererRef.current = renderer;
    setFailed(false);

    let cancelled = false;
    const safeName = String(username || "");
    if (window.perryDesktop?.getSkin && /^[A-Za-z0-9_]{3,16}$/.test(safeName)) {
      setLoadingSkin(true);
      window.perryDesktop.getSkin(safeName).then(dataUrl => {
        if (cancelled || !dataUrl) { if (!cancelled) setLoadingSkin(false); return; }
        const img = new Image();
        img.onload = () => {
          if (cancelled) return;
          rendererRef.current?.setTexture(img);
          setLoadingSkin(false);
        };
        img.onerror = () => { if (!cancelled) setLoadingSkin(false); };
        img.src = dataUrl;
      }).catch(() => { if (!cancelled) setLoadingSkin(false); });
    }
    return () => {
      cancelled = true;
      renderer.dispose();
      rendererRef.current = null;
    };
  }, [username]);

  return (
    <div className="skin-stage">
      {!failed ? (
        <canvas ref={canvasRef} className="skin-canvas" aria-label={`3D скин ${username}`} />
      ) : (
        <div className="skin-fallback">
          <div className="skin-fallback-avatar">{(username || "P").slice(0, 1).toUpperCase()}</div>
          <span>3D недоступно</span>
        </div>
      )}
      <div className="skin-hint">
        <span>{loadingSkin ? "Загрузка скина..." : "Потяни мышкой, чтобы вращать"}</span>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Sidebar / Header / Right panel                                      */
/* ------------------------------------------------------------------ */

function Sidebar({ active, onChange }) {
  const openTelegram = async () => {
    const url = 'https://t.me/suvik0';
    try {
      if (window.perryDesktop?.openExternal) { await window.perryDesktop.openExternal(url); return; }
    } catch {}
    window.open(url, '_blank', 'noopener,noreferrer');
  };
  return (
    <aside className="sidebar">
      <button className="sidebar-logo" onClick={() => onChange("Главная")} title="PERRY Visuals">
        <div className="crown-mark"><PerryCrown size={34} /></div>
      </button>
      <nav className="side-nav" aria-label="Разделы">
        {navItems.map(item => {
          const Icon = item.icon;
          return (
            <div key={item.label} className={item.divider ? "side-nav-sep" : ""}>
              <button
                type="button"
                onClick={() => onChange(item.label)}
                className={`side-item ${active === item.label ? "active" : ""}`}
                aria-label={item.label}
              >
                <Icon size={19} />
                <span className="side-tip">{item.label}</span>
              </button>
            </div>
          );
        })}
      </nav>
      <div className="sidebar-bottom">
        <button type="button" className="side-item side-tg" onClick={openTelegram} aria-label="Telegram @suvik0">
          <Send size={17} />
          <span className="side-tip">Telegram @suvik0</span>
        </button>
        <div className="sidebar-mascot-wrap">
          <PerryMascot className="sidebar-mascot" />
        </div>
        <span className="sidebar-version">v{APP_VERSION}</span>
      </div>
    </aside>
  );
}

function Header({ active }) {
  return (
    <div className="topbar">
      <div className="breadcrumbs">
        <span>PERRY VISUALS</span><ChevronRight size={13} /><b>{active}</b>
      </div>
      <div className="top-actions">
        <div className="build-chip"><span className="online-dot" /> FABRIC READY</div>
        <div className="top-avatar">P</div>
      </div>
    </div>
  );
}

function RightPanel({ onNavigate, account, accounts, setAccounts }) {
  const [nick, setNick] = useState("");
  const [message, setMessage] = useState("");
  const [copied, setCopied] = useState(false);
  const [busy, setBusy] = useState(false);
  const list = accounts?.accounts || [];
  const selectedId = accounts?.selectedAccountId;

  const openTelegram = async () => {
    const url = 'https://t.me/suvik0';
    try {
      if (window.perryDesktop?.openExternal) { await window.perryDesktop.openExternal(url); return; }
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
        ta.value = text; ta.style.position = 'fixed'; ta.style.opacity = '0';
        document.body.appendChild(ta); ta.select(); document.execCommand('copy'); document.body.removeChild(ta);
      } catch { return; }
    }
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const quickAdd = async () => {
    const name = nick.trim();
    if (!window.perryDesktop?.addAccount) { setMessage("Доступно в desktop-приложении."); return; }
    if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) { setMessage("Ник: 3-16 символов (A-Z, 0-9, _)."); return; }
    try {
      setBusy(true);
      const data = await window.perryDesktop.addAccount(name);
      setAccounts(data);
      setNick("");
      setMessage("Аккаунт добавлен.");
    } catch (e) {
      setMessage(e?.message || "Не удалось добавить аккаунт.");
    } finally { setBusy(false); }
  };

  const quickSelect = async id => {
    try { setAccounts(await window.perryDesktop.selectAccount(id)); setMessage(""); } catch (e) { setMessage(e?.message || "Ошибка выбора."); }
  };

  const quickDelete = async id => {
    try { setAccounts(await window.perryDesktop.deleteAccount(id)); } catch (e) { setMessage(e?.message || "Ошибка удаления."); }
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
        <div className="profile-divider" />
        <div className="ready-line">
          <span className="ready-icon"><ShieldCheck size={16} /></span>
          <div><b>{account ? "Готов к игре" : "Добавь аккаунт"}</b><small>{account ? "Offline-аккаунт выбран" : "Нужен ник для запуска"}</small></div>
          <span className="online-dot" />
        </div>
      </div>

      <div className="accounts-quick panel">
        <div className="right-title"><span>ОФЛАЙН-АККАУНТЫ</span><span className="count-pill">{list.length}</span></div>
        <div className="quick-add">
          <input
            value={nick}
            maxLength={16}
            placeholder="Новый ник"
            onChange={e => { setNick(e.target.value); if (message) setMessage(""); }}
            onKeyDown={e => { if (e.key === "Enter") quickAdd(); }}
          />
          <button className="gold-icon-btn" onClick={quickAdd} disabled={busy} aria-label="Добавить аккаунт"><Plus size={16} /></button>
        </div>
        <div className="accounts-list">
          {!list.length && <div className="accounts-empty">Аккаунтов пока нет. Добавь первый ник выше.</div>}
          {list.map(a => (
            <div key={a.id} className={`account-chip ${a.id === selectedId ? "chosen" : ""}`} onClick={() => quickSelect(a.id)} role="button" tabIndex={0}>
              <div className="account-chip-avatar">{a.username.slice(0, 1).toUpperCase()}</div>
              <div className="account-chip-meta"><b>{a.username}</b><span>{a.id === selectedId ? "Выбран • Offline" : "Offline"}</span></div>
              {a.id === selectedId && <CircleCheck size={15} className="chosen-check" />}
              <button
                type="button"
                className="chip-delete"
                title="Удалить"
                onClick={e => { e.stopPropagation(); quickDelete(a.id); }}
              ><Trash2 size={13} /></button>
            </div>
          ))}
        </div>
        {message && <div className="quick-message">{message}</div>}
        <button className="manage-accounts" onClick={() => onNavigate("Аккаунт")}>Управление аккаунтами <ChevronRight size={14} /></button>
      </div>

      <div className="ad-card">
        <div className="ad-badge">РЕКЛАМА</div>
        <div className="ad-glow" />
        <h3>Здесь могла быть реклама твоего сервера!</h3>
        <p>Пиши в Telegram:{" "}
          <button type="button" className="ad-handle" onClick={openTelegram} title="Открыть https://t.me/suvik0">
            @suvik0 <ExternalLink size={12} />
          </button>
        </p>
        <div className="ad-actions">
          <button className="ad-tg" onClick={openTelegram}><Send size={13} /> Написать</button>
          <button className={`ad-copy ${copied ? "copied" : ""}`} onClick={copyTelegram}>
            {copied ? <><Check size={13} /> Скопировано!</> : <><Copy size={13} /> Копировать ник</>}
          </button>
        </div>
      </div>
      <div className="right-footer"><span><Wifi size={13} /> Онлайн-режим лаунчера</span><span>Windows Desktop</span></div>
    </aside>
  );
}

/* ------------------------------------------------------------------ */
/* Home scene                                                          */
/* ------------------------------------------------------------------ */

function HomeScene({ account, selectedVersion, setSelectedVersion, onPlay, playStatus, isSyncing, launchState, progress }) {
  const playing = launchState?.state === 'running' || launchState?.state === 'starting' || isSyncing;
  const playLabel = launchState?.state === 'running' ? 'Игра запущена' : (isSyncing ? 'Запуск...' : 'Играть');
  const username = account?.username || "Player";

  return (
    <div className="home-scene">
      <section className="stage">
        <div className="sunburst" aria-hidden="true" />
        <div className="stage-vignette" aria-hidden="true" />
        <div className="stage-top">
          <div className="stage-brand">PERRY <span>VISUALS</span></div>
          <div className="stage-chip"><span className="online-dot" /> {selectedVersion} • FABRIC</div>
        </div>

        <div className="nick-plate" title="Сменить ник в игре можно на главном экране Minecraft">
          <PerryCrown size={17} />
          <span className="nick-label">ТЕКУЩИЙ НИК</span>
          <b>{username}</b>
          <span className="nick-badge">Offline</span>
        </div>

        <div className="skin-stage-wrap">
          <div className="stage-ring ring-a" aria-hidden="true" />
          <div className="stage-ring ring-b" aria-hidden="true" />
          <div className="stage-floor" aria-hidden="true" />
          <SkinStage username={username} />
        </div>

        <div className="stage-controls">
          <div className="version-switch" role="group" aria-label="Версия Minecraft">
            {versions.map(v => (
              <button
                type="button"
                key={v}
                className={`version-pill ${selectedVersion === v ? "active" : ""}`}
                onClick={() => setSelectedVersion(v)}
              >
                {v}
              </button>
            ))}
          </div>
          <button className={`hero-play ${playing ? "is-busy" : ""}`} onClick={() => onPlay()} disabled={playing}>
            <Play size={21} fill="currentColor" /> {playLabel}
          </button>
        </div>

        <div className="stage-status">
          <ShieldCheck size={14} />
          <span>{progress?.message || playStatus || "Java, Fabric и моды проверяются автоматически при запуске."}</span>
        </div>
      </section>

      <section className="quick-play">
        <div className="quick-play-head">
          <div>
            <div className="section-kicker">БЫСТРАЯ ИГРА</div>
            <h2>Популярные серверы</h2>
          </div>
          <span className="quick-note">Запуск с выбранной версией и подключением к серверу</span>
        </div>
        <div className="server-grid">
          {quickServers.map(s => (
            <article className={`server-tile tone-${s.tone}`} key={s.name}>
              <div className="server-logo">{s.letter}</div>
              <div className="server-meta">
                <b>{s.name}</b>
                <span className="server-host">{s.host}</span>
                <span className="server-online"><span className="online-dot" /> {s.online} онлайн • {s.mode}</span>
              </div>
              <button
                type="button"
                className="server-play"
                title={`Играть на ${s.name} (${s.version})`}
                disabled={playing}
                onClick={() => { setSelectedVersion(s.version); onPlay(s.version, s.host); }}
              >
                <Play size={14} fill="currentColor" />
                <span>Play</span>
              </button>
            </article>
          ))}
        </div>
      </section>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Secondary pages (versions, builds, accounts, settings, client info) */
/* ------------------------------------------------------------------ */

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
          <p>Откройте Minecraft, зайдите в мир/меню и нажмите <b>Right Shift</b>. В PERRY Visuals меню есть поиск, русские описания, тумблеры, настройки по ПКМ, конфиги с числовыми кодами и смена ника через кнопку на главном экране.</p>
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
      {downloaded && <button className="update-restart" onClick={onInstall}>Перезапустить <ChevronRight size={14} /></button>}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* App                                                                 */
/* ------------------------------------------------------------------ */

export default function App() {
  const [active, setActive] = useState("Главная");
  const [selectedVersion, setSelectedVersion] = useState("1.21.11");
  const [playStatus, setPlayStatus] = useState("");
  const [isSyncing, setIsSyncing] = useState(false);
  const [progress, setProgress] = useState(null);
  const [accounts, setAccounts] = useState({ accounts: [], selectedAccountId: null });
  const [settings, setSettings] = useState({ memory: 4, gameDirectory: "", javaPath: "", allowMultipleInstances: false });
  const [updateStatus, setUpdateStatus] = useState(null);
  const [launchState, setLaunchState] = useState({ state: 'idle' });
  const account = useMemo(
    () => accounts.accounts?.find(a => a.id === accounts.selectedAccountId),
    [accounts]
  );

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

  const handlePlay = async (versionOverride, serverAddress) => {
    const version = typeof versionOverride === 'string' && versions.includes(versionOverride) ? versionOverride : selectedVersion;
    if (!account) { setActive("Аккаунт"); setPlayStatus("Сначала добавьте Offline-аккаунт."); return; }
    if (!window.perryDesktop?.launchMinecraft) { setPlayStatus("Запуск доступен только в desktop-приложении."); return; }
    if (isSyncing || launchState?.state === 'running' || launchState?.state === 'starting') return;
    setIsSyncing(true);
    setProgress({ percent: 2, message: serverAddress ? `Подготовка запуска на ${serverAddress}...` : "Подготовка запуска..." });
    try {
      const result = await window.perryDesktop.launchMinecraft({
        version,
        username: account.username,
        memory: settings.memory * 1024,
        gameDirectory: settings.gameDirectory,
        javaPath: settings.javaPath,
        serverAddress: serverAddress || undefined
      });
      setPlayStatus(result.message || "Minecraft запущен.");
    } catch (error) {
      const message = error?.message || "Неизвестная ошибка";
      setPlayStatus(`Ошибка запуска: ${message}`);
      window.alert(`Не удалось запустить Minecraft ${version}.\n\n${message}`);
      setIsSyncing(false);
    } finally {
      setTimeout(() => { setProgress(null); }, 1200);
    }
  };

  return (
    <div className="app-shell">
      <div className="app-bg" aria-hidden="true" />
      <ParticleField />
      <Sidebar active={active} onChange={setActive} />
      <main className="main-area">
        <Header active={active} />
        <UpdateBanner status={updateStatus} onInstall={() => window.perryDesktop?.installUpdate()} />
        {active === "Главная"
          ? <HomeScene
              account={account}
              selectedVersion={selectedVersion}
              setSelectedVersion={setSelectedVersion}
              onPlay={handlePlay}
              playStatus={playStatus}
              isSyncing={isSyncing}
              launchState={launchState}
              progress={progress}
            />
          : <SecondaryPage
              active={active}
              selectedVersion={selectedVersion}
              setSelectedVersion={setSelectedVersion}
              accounts={accounts}
              setAccounts={setAccounts}
              settings={settings}
              setSettings={setSettings}
            />}
      </main>
      <RightPanel
        onNavigate={setActive}
        account={account}
        accounts={accounts}
        setAccounts={setAccounts}
      />
      {progress && (
        <div className="download-toast">
          <div className="download-top"><b>{progress.message || "Запуск Minecraft..."}</b><span>{progress.percent || 0}%</span></div>
          <div className="progress-track"><div style={{ width: `${progress.percent || 0}%` }} /></div>
        </div>
      )}
    </div>
  );
}
