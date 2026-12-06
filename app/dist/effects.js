/* =====================================================================
   Pulse RGB — effects.js
   This file is shared by the background app (PulseRGB.exe) and the settings page.
   Edit it freely: the app reloads it automatically within ~2 seconds.

   How to add an effect: add an entry to EFFECTS, for example
     myEffect: { name: 'اسم النمط', cat: 'ألوان', px: (x, y, t, p) => [r, g, b] },
   x: 0..20 (keyboard 0..16, mouse ~17..19), y: 0..5, t: time in seconds (scaled by speed)
   p.c1 / p.c2: the two chosen colors as [r, g, b], p.size, p.dir (1 or -1)
   Return [r, g, b] with values 0..255.
   Effects with "audio: true" or "screen: true" only work inside the browser page.
   ===================================================================== */
"use strict";
const GW = 40, GH = 13; // effect grid (lower = lighter on the CPU)
const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));
const lerp = (a, b, t) => a + (b - a) * t;
const hex2rgb = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
function hsv(h, s = 1, v = 1) {
  h = ((h % 1) + 1) % 1;
  const i = Math.floor(h * 6), f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
  const m = [[v, t, p], [q, v, p], [p, v, t], [p, q, v], [t, p, v], [v, p, q]][i % 6];
  return [m[0] * 255, m[1] * 255, m[2] * 255];
}
const mix = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
const scale = (c, k) => [c[0] * k, c[1] * k, c[2] * k];

/* ---------- Layout: AULA HERO 68 (16u wide, 5 rows) + G502 ---------- */
const KB_ROWS = [
  [['Escape', 'Esc', 1], ['Digit1', '1', 1], ['Digit2', '2', 1], ['Digit3', '3', 1], ['Digit4', '4', 1], ['Digit5', '5', 1], ['Digit6', '6', 1], ['Digit7', '7', 1], ['Digit8', '8', 1], ['Digit9', '9', 1], ['Digit0', '0', 1], ['Minus', '-', 1], ['Equal', '=', 1], ['Backspace', '⌫', 2], ['Home', 'Home', 1]],
  [['Tab', 'Tab', 1.5], ['KeyQ', 'Q', 1], ['KeyW', 'W', 1], ['KeyE', 'E', 1], ['KeyR', 'R', 1], ['KeyT', 'T', 1], ['KeyY', 'Y', 1], ['KeyU', 'U', 1], ['KeyI', 'I', 1], ['KeyO', 'O', 1], ['KeyP', 'P', 1], ['BracketLeft', '[', 1], ['BracketRight', ']', 1], ['Backslash', '\\', 1.5], ['Delete', 'Del', 1]],
  [['CapsLock', 'Caps', 1.75], ['KeyA', 'A', 1], ['KeyS', 'S', 1], ['KeyD', 'D', 1], ['KeyF', 'F', 1], ['KeyG', 'G', 1], ['KeyH', 'H', 1], ['KeyJ', 'J', 1], ['KeyK', 'K', 1], ['KeyL', 'L', 1], ['Semicolon', ';', 1], ['Quote', "'", 1], ['Enter', 'Enter', 2.25], ['PageUp', 'PgUp', 1]],
  [['ShiftLeft', 'Shift', 2.25], ['KeyZ', 'Z', 1], ['KeyX', 'X', 1], ['KeyC', 'C', 1], ['KeyV', 'V', 1], ['KeyB', 'B', 1], ['KeyN', 'N', 1], ['KeyM', 'M', 1], ['Comma', ',', 1], ['Period', '.', 1], ['Slash', '/', 1], ['ShiftRight', 'Shift', 1.75], ['ArrowUp', '↑', 1], ['PageDown', 'PgDn', 1]],
  [['ControlLeft', 'Ctrl', 1.25], ['MetaLeft', 'Win', 1.25], ['AltLeft', 'Alt', 1.25], ['Space', '', 6.25], ['AltRight', 'Alt', 1], ['Fn', 'Fn', 1], ['ControlRight', 'Ctrl', 1], ['ArrowLeft', '←', 1], ['ArrowDown', '↓', 1], ['ArrowRight', '→', 1]],
];
// Layout space: keyboard 0..16u x 0..5u ; mouse placed at x 17.2..19.6u. Total world 20u x 5u -> grid 80x25 (4 cells per unit horizontally, 5 vertically)
const WORLD_W = 20, WORLD_H = 5;
const keys = [];
const AULA_IDS = [
  [0x01, 0x0f, 0x10, 0x11, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19, 0x1a, 0x1b, 0x62],
  [0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x21, 0x22, 0x23, 0x24, 0x25, 0x26, 0x27, 0x28, 0x29, 0x63],
  [0x2a, 0x2b, 0x2c, 0x2d, 0x2e, 0x2f, 0x30, 0x31, 0x32, 0x33, 0x34, 0x35, 0x36, 0x66],
  [0x37, 0x38, 0x39, 0x3a, 0x3b, 0x3c, 0x3d, 0x3e, 0x3f, 0x40, 0x41, 0x42, 0x4a, 0x67],
  [0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49, 0x4c, 0x4b, 0x4d],
];
KB_ROWS.forEach((row, r) => {
  let x = 0;
  row.forEach(([code, label, w], c) => {
    keys.push({ code, label, aid: AULA_IDS[r][c], x, y: r, w, h: 1, cx: x + w / 2, cy: r + 0.5, color: [0, 0, 0], heat: 0 });
    x += w;
  });
});
const keyByCode = Object.fromEntries(keys.map((k, i) => [k.code, i]));
// G502 HERO has 2 RGB zones: logo (palm) and DPI indicator strip (left side)
const mouseZones = [
  { id: 'dpi', label: 'DPI', cx: 18.0, cy: 1.4, color: [0, 0, 0] },
  { id: 'logo', label: 'Logo', cx: 18.4, cy: 3.6, color: [0, 0, 0] },
];

/* ---------- host glue (browser or app) ---------- */
let __realT = 0;
function now() { return __realT; }
const ripples = [];
let analyser = null, freq = null;
const screenOn = false, vid = null;

/* =========================================================
   Effects. Two kinds:
   - px(x,y,t,p,st): per-pixel, x in [0,20] y in [0,5] world units
   - draw(buf,t,p,st): fills the whole buffer (stateful sims)
   ========================================================= */
function bandLevel(a, b) {
  if (!analyser) return 0;
  let s = 0; for (let i = a; i < b; i++) s += freq[i]; return s / ((b - a) * 255);
}
const EFFECTS = {
  static:      { name: 'ثابت', cat: 'أساسي', px: (x, y, t, p) => p.c1 },
  breathing:   { name: 'تنفّس', cat: 'أساسي', px: (x, y, t, p) => scale(p.c1, 0.5 - 0.5 * Math.cos(t * 2)) },
  dualBreath:  { name: 'تنفّس لونين', cat: 'أساسي', px: (x, y, t, p) => { const ph = (t * 0.6) % 2; const c = ph < 1 ? p.c1 : p.c2; return scale(c, Math.sin((ph % 1) * Math.PI)); } },
  spectrum:    { name: 'دورة الطيف', cat: 'أساسي', px: (x, y, t) => hsv(t * 0.1) },
  rainbowWave: { name: 'موجة قوس قزح', cat: 'قوس قزح', px: (x, y, t, p) => hsv(p.dir * x / (12 * p.size) - t * 0.25) },
  rainbowDiag: { name: 'قوس قزح مائل', cat: 'قوس قزح', px: (x, y, t, p) => hsv(p.dir * (x + y * 1.5) / (14 * p.size) - t * 0.25) },
  spiral:      { name: 'دوامة', cat: 'قوس قزح', px: (x, y, t, p) => hsv(Math.atan2(y - 2.5, x - 8) / (Math.PI * 2) * p.size + t * 0.3 * p.dir) },
  rings:       { name: 'حلقات', cat: 'قوس قزح', px: (x, y, t, p) => hsv(Math.hypot(x - 8, (y - 2.5) * 1.6) / (10 * p.size) - t * 0.3) },
  gradient:    { name: 'تدرج متحرك', cat: 'ألوان', px: (x, y, t, p) => mix(p.c1, p.c2, 0.5 + 0.5 * Math.sin(x / (3 * p.size) - t * 1.5 * p.dir)) },
  plasma:      { name: 'بلازما', cat: 'ألوان', px: (x, y, t, p) => { const s = p.size; const v = Math.sin(x / (2 * s) + t) + Math.sin((y / s + t) / 1.3) + Math.sin((x + y) / (3 * s) + t * 0.7) + Math.sin(Math.hypot(x - 10, y - 2.5) / (2 * s) - t); return hsv(v / 8 + t * 0.05); } },
  aurora:      { name: 'شفق قطبي', cat: 'طبيعة', px: (x, y, t, p) => { const n = Math.sin(x * 0.35 / p.size + t * 0.7) * 0.5 + Math.sin(x * 0.13 - t * 0.4) * 0.5; const band = Math.exp(-Math.pow((y - 2.5 - n * 1.6) / 1.1, 2)); return scale(mix([20, 255, 140], [150, 60, 255], 0.5 + 0.5 * Math.sin(x * 0.2 + t * 0.3)), band); } },
  ocean:       { name: 'محيط', cat: 'طبيعة', px: (x, y, t, p) => { const w = 0.5 + 0.5 * Math.sin(x / (2 * p.size) + Math.sin(y + t) + t * 1.2); return mix([0, 30, 120], [0, 220, 255], w * w); } },
  lava:        { name: 'حمم', cat: 'طبيعة', px: (x, y, t, p) => { const v = Math.sin(x / (2.5 * p.size) + t * 0.6) * Math.cos(y / 1.5 - t * 0.4) + Math.sin(Math.hypot(x - 10 + Math.sin(t) * 4, y - 2.5) / p.size - t); return mix([120, 0, 0], [255, 170, 0], clamp(0.5 + v * 0.4)); } },
  fire: {
    name: 'نار', cat: 'طبيعة', draw(buf, t, p, st) {
      st.h = st.h || new Float32Array(GW * (GH + 2));
      const h = st.h, W = GW;
      for (let x = 0; x < W; x++) h[(GH + 1) * W + x] = Math.random() < 0.35 * p.size ? 1 : Math.random() * 0.2;
      for (let y = 0; y <= GH; y++) for (let x = 0; x < W; x++) {
        const b = (y + 1) * W;
        const v = (h[b + x] + h[b + ((x - 1 + W) % W)] + h[b + ((x + 1) % W)] + h[Math.min(GH + 1, y + 2) * W + x]) / 4.25;
        h[y * W + x] = v;
      }
      for (let i = 0; i < GW * GH; i++) { const v = clamp(h[i] * 1.6); buf(i, [255 * clamp(v * 1.8), 255 * clamp(v * v * 1.3), 255 * clamp(v * v * v * 0.6)]); }
    }
  },
  matrix: {
    name: 'ماتريكس', cat: 'تقني', draw(buf, t, p, st) {
      st.cols = st.cols || Array.from({ length: GW }, () => ({ y: Math.random() * -30, v: 4 + Math.random() * 8 }));
      st.last = st.last || t; const dt = t - st.last; st.last = t;
      for (let x = 0; x < GW; x++) {
        const c = st.cols[x]; c.y += c.v * dt * 2 * GH / 25;
        if (c.y > GH * 1.5) { c.y = Math.random() * -GH; c.v = 4 + Math.random() * 8; }
        for (let y = 0; y < GH; y++) {
          const d = c.y - y; const k = d < 0 ? 0 : d < 0.8 ? 1 : Math.max(0, 1 - d / (8 * p.size));
          buf(y * GW + x, d >= 0 && d < 0.8 ? [200, 255, 200] : scale(p.c1, k));
        }
      }
    }
  },
  twinkle: {
    name: 'نجوم', cat: 'تقني', draw(buf, t, p, st) {
      st.s = st.s || []; st.last = st.last || t; const dt = t - st.last; st.last = t;
      if (Math.random() < 0.5 * p.size) st.s.push({ i: (Math.random() * GW * GH) | 0, t0: t, h: Math.random() });
      st.s = st.s.filter(s => t - s.t0 < 1.5);
      for (let i = 0; i < GW * GH; i++) buf(i, scale(p.c2, 0.06));
      for (const s of st.s) { const a = Math.sin((t - s.t0) / 1.5 * Math.PI); const c = scale(mix(p.c1, [255, 255, 255], 0.4), a); for (const o of [0, 1, -1, GW, -GW]) { const j = s.i + o; if (j >= 0 && j < GW * GH) buf(j, o ? scale(c, 0.5) : c); } }
    }
  },
  scanner:     { name: 'ماسح (KITT)', cat: 'تقني', px: (x, y, t, p) => { const pos = (Math.sin(t * 1.5) * 0.5 + 0.5) * 20; return scale(p.c1, Math.exp(-Math.pow((x - pos) / (1.2 * p.size), 2))); } },
  comet:       { name: 'مذنّب', cat: 'تقني', px: (x, y, t, p) => { const L = 22; let d = ((t * 8 * p.dir - (p.dir > 0 ? x : -x)) % L + L) % L; return scale(mix(p.c1, p.c2, d / 8), Math.max(0, 1 - d / (8 * p.size))); } },
  rain:        { name: 'مطر', cat: 'تقني', px: (x, y, t, p) => { const col = Math.floor(x * 2); const sp = 1 + (col * 7919 % 13) / 6; const ph = (t * sp * 1.4 + (col * 104729 % 97) / 10) % 3.5; const d = ph * 2 - y; return scale(p.c1, d > 0 && d < 1.5 * p.size ? 1 - d / (1.5 * p.size) : 0); } },
  heartbeat:   { name: 'نبض القلب', cat: 'تأثيرات', px: (x, y, t, p) => { const ph = (t * 1.1) % 1; const b = Math.max(Math.exp(-Math.pow((ph - 0.1) / 0.04, 2)), 0.7 * Math.exp(-Math.pow((ph - 0.28) / 0.05, 2))); return scale(p.c1, 0.08 + b * 0.92); } },
  police:      { name: 'شرطة', cat: 'تأثيرات', px: (x, y, t) => { const ph = Math.floor(t * 6) % 6; const left = x < 10; const on = ph < 3 ? (left && ph !== 1) : (!left && ph !== 4); return on ? (left ? [255, 0, 30] : [0, 60, 255]) : [0, 0, 0]; } },
  strobe:      { name: 'ستروب', cat: 'تأثيرات', px: (x, y, t, p) => (Math.floor(t * 10 * p.speedRaw) % 2 ? p.c1 : [0, 0, 0]) },
  candy:       { name: 'حلوى', cat: 'تأثيرات', px: (x, y, t, p) => (Math.floor((x + y - t * 4 * p.dir) / (1.5 * p.size)) % 2 === 0 ? p.c1 : p.c2) },
  ripple: {
    name: 'تموّج عند الكتابة', cat: 'تفاعلي', px: (x, y, t, p) => {
      let c = scale(p.c2, 0.05);
      for (const r of ripples) { const age = now() - r.t0; if (age > 2) continue; const d = Math.hypot(x - r.x, (y - r.y) * 1.2); const ring = Math.exp(-Math.pow((d - age * 9) / (0.8 * p.size), 2)) * (1 - age / 2); c = mix(c, hsv(r.hue), clamp(ring)); }
      return c;
    }
  },
  heatmap: {
    name: 'خريطة الكتابة', cat: 'تفاعلي', px: (x, y, t, p) => {
      let v = 0; for (const k of keys) if (k.heat > 0.01) { const d = Math.hypot(x - k.cx, y - k.cy); v += k.heat * Math.exp(-d * d / (0.6 * p.size)); }
      v = clamp(v); return v < 0.5 ? mix([0, 0, 60], [0, 255, 120], v * 2) : mix([0, 255, 120], [255, 40, 0], (v - 0.5) * 2);
    }
  },
  audioBars: {
    name: 'موسيقى: أعمدة', cat: 'صوت', audio: true, px: (x, y, t, p) => {
      if (!analyser) return hsv(x / 20 - t * 0.1, 1, 0.15);
      const bin = Math.floor((x / 20) * 48) + 1; const lvl = clamp(freq[bin] / 255 * 1.2 * p.size);
      return (5 - y) / 5 <= lvl ? hsv(x / 20 * 0.8 - (5 - y) * 0.03) : [0, 0, 0];
    }
  },
  audioPulse: {
    name: 'موسيقى: نبض البيس', cat: 'صوت', audio: true, px: (x, y, t, p) => {
      const bass = bandLevel(1, 6), hi = bandLevel(20, 60);
      const d = Math.hypot(x - 8, (y - 2.5) * 1.6);
      return scale(mix(p.c1, p.c2, clamp(hi * 2)), clamp(bass * 1.6 * p.size - d / 12));
    }
  },
  screen: {
    name: 'محيط الشاشة', cat: 'شاشة', screen: true, draw(buf, t, p, st) {
      if (!screenOn || vid.readyState < 2) { for (let i = 0; i < GW * GH; i++) buf(i, [10, 10, 20]); return; }
      st.c = st.c || document.createElement('canvas'); st.c.width = GW; st.c.height = GH;
      const c = st.c.getContext('2d', { willReadFrequently: true }); c.drawImage(vid, 0, 0, GW, GH);
      const d = c.getImageData(0, 0, GW, GH).data;
      for (let i = 0; i < GW * GH; i++) buf(i, [d[i * 4], d[i * 4 + 1], d[i * 4 + 2]]);
    }
  },
};

/* ---------- More effects ---------- */
const hash = (a, b = 0) => { let h = (a * 374761393 + b * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
Object.assign(EFFECTS, {
  rainbowBreath: { name: 'تنفّس قوس قزح', cat: 'أساسي', px: (x, y, t) => hsv(t * 0.05, 1, 0.5 - 0.5 * Math.cos(t * 2)) },
  colorWipe:     { name: 'مسح لوني', cat: 'أساسي', px: (x, y, t, p) => { const ph = (t * 0.35) % 2, edge = (ph % 1) * 21 - 0.5, X = p.dir > 0 ? x : 20 - x; const on = X < edge; return ph < 1 ? (on ? p.c1 : p.c2) : (on ? p.c2 : p.c1); } },
  sunset:        { name: 'غروب', cat: 'ألوان', px: (x, y, t, p) => { const v = y / 5 + 0.15 * Math.sin(x / (3 * p.size) + t); return v < 0.5 ? mix([255, 90, 20], [255, 30, 90], v * 2) : mix([255, 30, 90], [70, 0, 140], (v - 0.5) * 2); } },
  synthwave:     { name: 'سينثويف', cat: 'ألوان', px: (x, y, t, p) => { const line = Math.abs(((y + t * 2 * p.dir) % 1.25 + 1.25) % 1.25 - 0.62) < 0.18; return line ? [0, 230, 255] : mix([255, 0, 160], [60, 0, 120], y / 5); } },
  neon:          { name: 'نيون', cat: 'ألوان', px: (x, y, t, p) => { const d = Math.abs(Math.sin(x / (2 * p.size) + Math.sin(y * 1.3 + t) * 1.5 - t * 1.2)); return scale(mix(p.c1, p.c2, 0.5 + 0.5 * Math.sin(t * 0.7)), Math.pow(1 - d, 3)); } },
  vortex:        { name: 'إعصار', cat: 'قوس قزح', px: (x, y, t, p) => { const dx = x - 8, dy = (y - 2.5) * 1.6, r = Math.hypot(dx, dy); return hsv(Math.atan2(dy, dx) / (Math.PI * 2) + r / (6 * p.size) - t * 0.4 * p.dir, 1, clamp(1.2 - r / 12)); } },
  helix:         { name: 'حمض نووي DNA', cat: 'تقني', px: (x, y, t, p) => { const a = 2.5 + 1.8 * Math.sin(x / (1.5 * p.size) - t * 2), b = 2.5 - 1.8 * Math.sin(x / (1.5 * p.size) - t * 2); const da = Math.exp(-((y - a) ** 2) * 3), db = Math.exp(-((y - b) ** 2) * 3); return [p.c1[0] * da + p.c2[0] * db, p.c1[1] * da + p.c2[1] * db, p.c1[2] * da + p.c2[2] * db]; } },
  snake:         { name: 'ثعبان', cat: 'تقني', px: (x, y, t, p) => { const row = Math.floor(y), col = row % 2 ? 16 - x : x, idx = row * 16 + col, head = (t * 12) % 80, d = head - idx; return d >= 0 && d < 10 * p.size ? hsv(t * 0.1 + d / 30, 1, 1 - d / (10 * p.size)) : [0, 0, 0]; } },
  bounce:        { name: 'كرة نطاطة', cat: 'تقني', px: (x, y, t, p) => { const bx = 8 + 8 * Math.sin(t * 1.3), by = 0.5 + 4 * Math.abs(Math.sin(t * 2.1)); return scale(hsv(t * 0.1), clamp(1.4 - Math.hypot(x - bx, y - by) / (1.3 * p.size))); } },
  checker:       { name: 'شطرنج', cat: 'تأثيرات', px: (x, y, t, p) => ((Math.floor(x / (2 * p.size)) + Math.floor(y / p.size) + Math.floor(t * 2)) % 2 ? p.c1 : p.c2) },
  glitch:        { name: 'جلتش', cat: 'تأثيرات', px: (x, y, t, p) => { const f = Math.floor(t * 8), r = hash(Math.floor(y), f); const sh = r > 0.7 ? (hash(f, 9) - 0.5) * 8 : 0; const base = hsv((x + sh) / 20 + f * 0.01); return hash(Math.floor(x * 2), f * 7 + Math.floor(y)) > 0.97 ? [255, 255, 255] : (r > 0.85 ? [base[2], base[0], base[1]] : scale(base, 0.6)); } },
  lightning:     { name: 'برق', cat: 'طبيعة', px: (x, y, t, p) => { const f = Math.floor(t * 3), on = hash(f, 3) > 0.6, age = (t * 3) % 1; const bx = 2 + hash(f, 5) * 16, path = bx + Math.sin(y * 3 + f) * 1.2; const bolt = on && Math.abs(x - path) < 0.6 * p.size ? 1 : 0; const flash = on ? Math.max(0, 0.35 - age) : 0; return mix([5, 5, 25], [200, 220, 255], clamp(bolt * (1 - age) + flash)); } },
  snow:          { name: 'ثلج', cat: 'طبيعة', px: (x, y, t, p) => { const c = Math.floor(x * 1.5), sp = 0.4 + hash(c) * 0.6, ph = (t * sp + hash(c, 1) * 7) % 6.5, d = Math.abs(ph - y); return mix([5, 15, 45], [255, 255, 255], clamp((1 - d / (0.6 * p.size)) * (hash(c, 2) > 0.35 ? 1 : 0))); } },
  sakura:        { name: 'ساكورا', cat: 'طبيعة', px: (x, y, t, p) => { const c = Math.floor(x * 1.2), ph = (t * (0.3 + hash(c) * 0.4) + hash(c, 4) * 9) % 7, px2 = x + Math.sin(t + c) * 0.6, d = Math.hypot((ph - 1) - y, (px2 - c / 1.2) * 2); return mix([40, 0, 25], [255, 150, 200], clamp(1 - d / (0.8 * p.size))); } },
  fireworks: {
    name: 'ألعاب نارية', cat: 'تأثيرات', px: (x, y, t, p) => {
      let c = [0, 0, 0];
      for (let n = 0; n < 4; n++) { const f = Math.floor(t * 0.8 + n * 0.25), age = (t * 0.8 + n * 0.25) % 1; const cx = 2 + hash(f, n) * 16, cy = 1 + hash(f, n + 9) * 3; const r = age * 5 * p.size, d = Math.hypot(x - cx, (y - cy) * 1.4); const ring = Math.exp(-((d - r) ** 2) * 2) * (1 - age); c = mix(c, hsv(hash(f, n + 3)), clamp(ring)); }
      return c;
    }
  },
  pulseRainbowRipple: {
    name: 'نبضة ملونة عند الكتابة', cat: 'تفاعلي', px: (x, y, t, p) => {
      let c = hsv(x / 40 + t * 0.03, 1, 0.12);
      for (const r of ripples) { const age = now() - r.t0; if (age > 1.2) continue; const d = Math.hypot(x - r.x, (y - r.y) * 1.2); c = mix(c, hsv(r.hue + d / 10), clamp(Math.exp(-d * d / (2 * p.size)) * (1 - age / 1.2) * 1.5)); }
      return c;
    }
  },
  audioMirror: {
    name: 'موسيقى: مرآة', cat: 'صوت', audio: true, px: (x, y, t, p) => {
      if (!analyser) return hsv(t * 0.05, 1, 0.12);
      const bin = Math.floor(Math.abs(x - 8) / 12 * 40) + 1, lvl = clamp(freq[bin] / 255 * 1.2 * p.size);
      return Math.abs(y - 2.5) / 2.5 <= lvl ? hsv(0.6 - lvl * 0.6) : [0, 0, 0];
    }
  },
  audioFlash: {
    name: 'موسيقى: ومضات', cat: 'صوت', audio: true, px: (x, y, t, p) => {
      const bass = bandLevel(1, 5), mid = bandLevel(6, 30);
      return hsv(t * 0.05 + mid, 1, clamp(Math.pow(bass, 2) * 2 * p.size));
    }
  },
});


/* =====================================================================
   Engine API used by the app (and the page preview)
   ===================================================================== */
let __simT = 0, __fxId = null, __state = {};
const __grid = new Float32Array(GW * GH * 3);
function __params(cfg) {
  return { c1: hex2rgb(cfg.c1 || '#7c5cff'), c2: hex2rgb(cfg.c2 || '#00e5ff'), size: +cfg.size || 1, dir: +cfg.dir || 1, speedRaw: +cfg.speed || 1 };
}
// one frame -> { keys: [r,g,b, ...] (68 keys in layout order), mouse: [r,g,b, r,g,b] (dpi, logo) }
function pulseFrame(dt, cfg) {
  __realT += dt; __simT += dt * (+cfg.speed || 1);
  if (cfg.fx !== __fxId) { __fxId = cfg.fx; __state = {}; }
  const fx = EFFECTS[cfg.fx] || EFFECTS.rainbowWave;
  const p = __params(cfg), b = cfg.bright === undefined ? 1 : +cfg.bright;
  let at;
  if (fx.draw) {
    fx.draw((i, c) => { __grid[i * 3] = c[0]; __grid[i * 3 + 1] = c[1]; __grid[i * 3 + 2] = c[2]; }, __simT, p, __state);
    at = (x, y) => { const gx = Math.min(GW - 1, Math.max(0, Math.floor(x / WORLD_W * GW))), gy = Math.min(GH - 1, Math.max(0, Math.floor(y / WORLD_H * GH))), i = (gy * GW + gx) * 3; return [__grid[i], __grid[i + 1], __grid[i + 2]]; };
  } else at = (x, y) => fx.px(x, y, __simT, p, __state);
  const decay = Math.pow(0.35, dt);
  const out = new Array(keys.length * 3), m = new Array(6);
  keys.forEach((k, i) => {
    const c = at(k.cx, k.cy);
    for (let j = 0; j < 3; j++) out[i * 3 + j] = Math.round(clamp((c[j] || 0) * b, 0, 255));
    k.color = [out[i * 3], out[i * 3 + 1], out[i * 3 + 2]];
    k.heat *= decay;
  });
  mouseZones.forEach((z, i) => {
    const c = at(z.cx, z.cy);
    for (let j = 0; j < 3; j++) m[i * 3 + j] = Math.round(clamp((c[j] || 0) * b, 0, 255));
    z.color = [m[i * 3], m[i * 3 + 1], m[i * 3 + 2]];
  });
  while (ripples.length && __realT - ripples[0].t0 > 3) ripples.shift();
  return { keys: out, mouse: m };
}
// a key was pressed (for the typing-reactive effects)
function pulseKey(code) {
  const i = keyByCode[code]; if (i === undefined) return;
  const k = keys[i];
  ripples.push({ x: k.cx, y: k.cy, t0: __realT, hue: Math.random() });
  if (ripples.length > 40) ripples.shift();
  k.heat = Math.min(1, k.heat + 0.35);
}
// side strip setting that matches the current effect (when "follow keyboard" is on)
// returns { mode 0..5, mix bool, color '#rrggbb' } — brightness/speed come from the user's settings
function pulseSideFor(cfg) {
  const id = cfg.fx, fx = EFFECTS[id] || {}, c1 = cfg.c1;
  if (id === 'static') return { mode: 3, mix: false, color: c1 };
  if (id === 'breathing' || id === 'heartbeat') return { mode: 4, mix: false, color: c1 };
  if (id === 'spectrum' || id === 'rainbowBreath') return { mode: 2, mix: true, color: c1 };
  if (fx.cat === 'قوس قزح' || ['plasma', 'audioBars', 'snake', 'glitch', 'fireworks'].includes(id)) return { mode: 1, mix: true, color: c1 };
  if (id === 'scanner' || id === 'comet' || id === 'bounce') return { mode: 5, mix: false, color: c1 };
  let r = 0, g = 0, bl = 0; for (const k of keys) { r += k.color[0]; g += k.color[1]; bl += k.color[2]; }
  const n = keys.length, mx = Math.max(r, g, bl) / n || 1, f = 255 / mx;
  return { mode: 3, mix: false, color: '#' + [r, g, bl].map(v => Math.round(clamp(v / n * f, 0, 255)).toString(16).padStart(2, '0')).join('') };
}
// list for the settings page
function pulseEffectList() {
  return Object.keys(EFFECTS).map(id => ({ id, name: EFFECTS[id].name, cat: EFFECTS[id].cat, browserOnly: !!(EFFECTS[id].audio || EFFECTS[id].screen) }));
}
// render a whole 80x25 RGBA picture of an effect (thumbnails in the page)
function pulseRenderGrid(id, t, cfg, st, data) {
  const fx = EFFECTS[id], p = __params(cfg);
  const put = (i, c) => { data[i * 4] = c[0]; data[i * 4 + 1] = c[1]; data[i * 4 + 2] = c[2]; data[i * 4 + 3] = 255; };
  if (fx.draw) { fx.draw(put, t, p, st); return; }
  for (let gy = 0; gy < GH; gy++) for (let gx = 0; gx < GW; gx++) put(gy * GW + gx, fx.px((gx + 0.5) * WORLD_W / GW, (gy + 0.5) * WORLD_H / GH, t, p, st));
}
