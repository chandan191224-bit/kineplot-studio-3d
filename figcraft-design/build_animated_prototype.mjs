import fs from 'node:fs';
import path from 'node:path';

const WORK_DIR = path.resolve('C:/Users/chand/Desktop/clausd/studios/kineplot-studio-git/figcraft-design');
const SCREENS_DIR = path.join(WORK_DIR, 'stitch_screens');
const OUT_HTML = path.join(WORK_DIR, 'KinePlot-Instant-Prototype.html');

const manifest = JSON.parse(fs.readFileSync(path.join(SCREENS_DIR, 'manifest.json'), 'utf8'));

// Deduplicate inline data:image URLs across all 22 HTML screens so total file stays ultra-lean & instant!
const imgPool = [];
const imgMap = new Map();

function dedupeImages(html) {
  return html.replace(/src="(data:image\/[^"]+)"/g, (full, dataUrl) => {
    let idx = imgMap.get(dataUrl);
    if (idx === undefined) {
      idx = imgPool.length;
      imgMap.set(dataUrl, idx);
      imgPool.push(dataUrl);
    }
    return `data-kp-img="${idx}" src=""`;
  });
}

// Parse each standalone screen HTML into { id, label, group, theme, isStudio, width, height, styles, bodyHtml, bodyClass }
let hubCss = '';
let studioCss = '';
const screenData = [];

for (const item of manifest) {
  const raw = fs.readFileSync(item.htmlPath, 'utf8');
  const isStudio = item.id.startsWith('11_') || item.id.startsWith('12_') || item.id.startsWith('13_') ||
                   item.id.startsWith('14') || item.id.startsWith('15_') || item.id.startsWith('16_') ||
                   item.id.startsWith('17_') || item.id.startsWith('18_') || item.id.startsWith('19_') ||
                   item.id.startsWith('20_') || item.id.startsWith('21_');
  const themeM = raw.match(/data-theme="([^"]+)"/);
  const theme = themeM ? themeM[1] : 'dark';
  const styleM = raw.match(/<style>([\s\S]*?)<\/style>/);
  const css = styleM ? styleM[1] : '';
  if (!isStudio && !hubCss) hubCss = css;
  if (isStudio && !studioCss) studioCss = css;

  const bodyM = raw.match(/<body(?:\s+class="([^"]*)")?>([\s\S]*?)<\/body>/);
  const bodyClass = bodyM?.[1] || '';
  let bodyHtml = bodyM?.[2] || '';
  // Strip any inline onclick/onchange handlers from original app so prototype engine handles every tap cleanly without errors
  bodyHtml = bodyHtml.replace(/\s+on(?:click|change|input|keydown|mousedown|touchstart)="[^"]*"/gi, '');
  bodyHtml = dedupeImages(bodyHtml);

  screenData.push({
    id: item.id,
    label: item.label,
    group: item.group,
    isStudio,
    theme,
    width: item.width,
    height: item.height,
    bodyClass,
    bodyHtml,
  });
}

// Scope CSS cleanly so Hub styles (.env-hub) and Studio styles (.env-studio) never clash,
// while preserving exact @keyframes, :root, and [data-theme="light"] rules!
function scopeCss(css, scopeClass) {
  // Rewrite :root -> .scopeClass and [data-theme="light"] -> .scopeClass[data-theme="light"]
  // Actually each screen lives inside its own Shadow DOM or isolated container — wait:
  // SHADOW DOM!! Using attachShadow({mode:'open'}) inside each screen slot gives 100.00%
  // ZERO CSS collision between Hub (Dark), Hub (Light), and Studio screens — AND keeps
  // every single original CSS selector (html, body, :root, #id, .class) working IDENTICALLY!!
  return css;
}

const payload = {
  hubCss,
  studioCss,
  imgPool,
  screens: screenData,
};

// Build ultra-clean, 60fps spring-animated Instant Mobile Prototype HTML!
const protoHtml = `<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover" />
<title>KinePlot — Live Animated Instant Prototype (All 22 Screens)</title>
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=JetBrains+Mono:wght@500;600;700&family=Plus+Jakarta+Sans:wght@600;700;800&display=swap" rel="stylesheet" />
<style>
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    background: #06070A; color: #F5F6F8;
    font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
    overflow: hidden; -webkit-font-smoothing: antialiased;
  }

  /* Responsive stage: fullscreen inside Stitch's 392x850 mobile preview OR phone bezel on wide desktop */
  .proto-stage {
    width: 100%; height: 100%;
    display: flex; align-items: center; justify-content: center; gap: 28px;
    background: radial-gradient(circle at 28% 14%, #171B26 0%, #050609 74%);
  }
  .proto-phone {
    position: relative;
    width: 392px; height: 850px;
    max-width: 100vw; max-height: 100vh;
    border-radius: 44px; padding: 9px;
    background: linear-gradient(155deg, #2D3240 0%, #11131A 48%, #222633 100%);
    box-shadow: 0 36px 96px rgba(0,0,0,0.72), 0 0 0 1px rgba(255,255,255,0.13) inset, 0 0 0 2px #050608;
    transition: width 0.42s cubic-bezier(0.22, 1, 0.36, 1), height 0.42s cubic-bezier(0.22, 1, 0.36, 1), border-radius 0.35s ease;
    flex-shrink: 0;
  }
  .proto-phone.landscape {
    width: min(868px, calc(100vw - 24px));
    height: min(410px, calc(100vh - 24px));
    border-radius: 34px;
  }
  .proto-viewport {
    position: relative; width: 100%; height: 100%;
    border-radius: 35px; overflow: hidden;
    background: #07080B;
  }
  .proto-phone.landscape .proto-viewport { border-radius: 26px; }

  /* Full-bleed inside mobile / Stitch 392x850 preview iframe! */
  @media (max-width: 520px), (max-height: 865px) and (max-width: 900px) {
    .proto-stage { background: #07080B; padding: 0; }
    .proto-side { display: none !important; }
    .proto-phone {
      width: 100vw !important; height: 100dvh !important;
      max-width: none !important; max-height: none !important;
      border-radius: 0 !important; padding: 0 !important;
      background: #07080B !important; box-shadow: none !important;
    }
    .proto-viewport { border-radius: 0 !important; }
  }

  /* Screen layer stack with silky 60fps GPU spring transitions */
  .kp-screen-slot {
    position: absolute; inset: 0;
    width: 100%; height: 100%;
    background: #07080B;
    will-change: transform, opacity;
    overflow: hidden;
  }
  .kp-screen-slot.anim {
    transition: transform 0.36s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1);
  }
  .kp-screen-slot.enter-push { transform: translate3d(100%, 0, 0); opacity: 0.92; }
  .kp-screen-slot.exit-push  { transform: translate3d(-26%, 0, 0) scale(0.97); opacity: 0.45; }
  .kp-screen-slot.enter-pop  { transform: translate3d(-26%, 0, 0) scale(0.97); opacity: 0.65; }
  .kp-screen-slot.exit-pop   { transform: translate3d(100%, 0, 0); opacity: 0.95; }
  .kp-screen-slot.enter-sheet { transform: translate3d(0, 14%, 0) scale(0.985); opacity: 0; }
  .kp-screen-slot.exit-sheet  { transform: translate3d(0, 10%, 0) scale(0.985); opacity: 0; }
  .kp-screen-slot.enter-fade { opacity: 0; transform: scale(0.992); }
  .kp-screen-slot.exit-fade  { opacity: 0; }
  .kp-screen-slot.enter-deck { opacity: 0.35; transform: translate3d(0, 18px, 0); }
  .kp-screen-slot.active     { transform: translate3d(0, 0, 0) scale(1); opacity: 1; }

  /* Subtle Prototype Floating Pill — never overlaps Topbar logo or buttons! */
  .proto-hud-pill {
    position: absolute; top: 14px; left: 54%; transform: translateX(-50%);
    z-index: 900; display: flex; align-items: center; gap: 5px;
    background: rgba(11, 13, 19, 0.88); backdrop-filter: blur(10px);
    border: 1px solid rgba(76, 194, 255, 0.38); border-radius: 999px;
    padding: 3px 8px 3px 7px; font-size: 9px; font-weight: 700; color: #E2E8F0;
    box-shadow: 0 6px 20px rgba(0,0,0,0.55); cursor: pointer;
    opacity: 0.85; transition: all 0.25s cubic-bezier(0.22, 1, 0.36, 1);
    user-select: none;
  }
  .proto-hud-pill.studio-pos {
    top: 84px; left: auto; right: 8px; transform: none;
  }
  .proto-hud-pill:hover { opacity: 1; }
  .proto-dot { width: 6px; height: 6px; border-radius: 50%; background: #22C55E; box-shadow: 0 0 8px #22C55E; }
  .proto-hud-pill .lbl { max-width: 112px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-family: 'JetBrains Mono', monospace; font-size: 8.5px; }

  /* Quick Screen Jump Drawer (opens when tapping the top micro-pill) */
  .proto-drawer-bg {
    position: absolute; inset: 0; z-index: 950;
    background: rgba(4, 5, 8, 0.72); backdrop-filter: blur(6px);
    opacity: 0; pointer-events: none; transition: opacity 0.22s ease;
    display: flex; align-items: flex-end;
  }
  .proto-drawer-bg.open { opacity: 1; pointer-events: auto; }
  .proto-drawer {
    width: 100%; max-height: 78%; background: #10131A;
    border-top: 1px solid rgba(255,255,255,0.14); border-radius: 22px 22px 0 0;
    padding: 12px 14px 18px; display: flex; flex-direction: column; gap: 10px;
    transform: translateY(100%); transition: transform 0.32s cubic-bezier(0.22, 1, 0.36, 1);
  }
  .proto-drawer-bg.open .proto-drawer { transform: translateY(0); }
  .proto-drawer-head { display: flex; align-items: center; justify-content: space-between; }
  .proto-drawer-head h3 { margin: 0; font-family: 'Plus Jakarta Sans', sans-serif; font-size: 13.5px; font-weight: 800; }
  .proto-drawer-actions { display: flex; gap: 6px; }
  .proto-mini-btn {
    border: 1px solid rgba(255,255,255,0.14); background: #191D28; color: #F5F6F8;
    border-radius: 8px; padding: 4px 8px; font-size: 10px; font-weight: 700; cursor: pointer;
  }
  .proto-mini-btn.cyan { border-color: rgba(76,194,255,0.45); background: rgba(76,194,255,0.16); color: #BAE6FD; }
  .proto-drawer-list { overflow-y: auto; display: flex; flex-direction: column; gap: 10px; padding-right: 2px; }
  .proto-grp-lbl { font-family: 'JetBrains Mono', monospace; font-size: 9px; font-weight: 700; letter-spacing: 0.08em; text-transform: uppercase; color: #64748B; margin-bottom: 5px; }
  .proto-chip-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
  .proto-chip {
    text-align: left; border: 1px solid rgba(255,255,255,0.09); background: #161A24;
    color: #E2E8F0; border-radius: 9px; padding: 7px 9px; font-size: 10.5px; font-weight: 600;
    cursor: pointer; transition: all 0.14s; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .proto-chip:hover { border-color: rgba(76,194,255,0.45); background: #1E2432; }
  .proto-chip.current { border-color: #E5383B; background: rgba(229,56,59,0.18); color: #fff; }

  /* Tap Ripple & Toast Feedback */
  .proto-ripple {
    position: absolute; z-index: 980; pointer-events: none;
    width: 34px; height: 34px; margin: -17px 0 0 -17px; border-radius: 50%;
    border: 2px solid rgba(76, 194, 255, 0.85); background: rgba(76, 194, 255, 0.22);
    animation: kpRipple 0.42s cubic-bezier(0.22, 1, 0.36, 1) forwards;
  }
  @keyframes kpRipple {
    from { transform: scale(0.35); opacity: 1; }
    to   { transform: scale(1.9); opacity: 0; }
  }
  .proto-toast {
    position: absolute; bottom: 72px; left: 50%; transform: translateX(-50%) translateY(8px);
    z-index: 960; background: rgba(14, 17, 24, 0.94); color: #F5F6F8;
    border: 1px solid rgba(76, 194, 255, 0.45); border-radius: 999px;
    padding: 6px 13px; font-size: 10.5px; font-weight: 600; white-space: nowrap;
    opacity: 0; pointer-events: none; transition: all 0.22s ease;
    box-shadow: 0 10px 28px rgba(0,0,0,0.6);
  }
  .proto-toast.show { opacity: 1; transform: translateX(-50%) translateY(0); }

  /* Desktop companion panel (hidden automatically on mobile/Stitch 392px width) */
  .proto-side {
    width: 300px; max-height: calc(100vh - 36px); overflow-y: auto;
    background: #111318; border: 1px solid rgba(255,255,255,0.09); border-radius: 22px;
    padding: 18px; display: flex; flex-direction: column; gap: 12px;
    box-shadow: 0 24px 60px rgba(0,0,0,0.5);
  }
  .proto-side-badge {
    font-family: 'JetBrains Mono', monospace; font-size: 9px; font-weight: 700;
    letter-spacing: 0.08em; text-transform: uppercase;
    color: #4ADE80; background: rgba(34,197,94,0.14); padding: 4px 9px; border-radius: 99px; width: fit-content;
  }
  .proto-side h1 { margin: 2px 0 0; font-family: 'Plus Jakarta Sans', sans-serif; font-size: 19px; font-weight: 800; letter-spacing: -0.02em; }
  .proto-side p { margin: 0; font-size: 11.5px; line-height: 1.5; color: #969EAD; }
  .proto-side-btns { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
</style>
</head>
<body>
<div class="proto-stage">
  <div class="proto-phone" id="protoPhone">
    <div class="proto-viewport" id="protoViewport">
      <div id="screenHost"></div>

      <!-- Subtle live flow pill (tap to open 22-screen navigator / Hotspot hints) -->
      <div class="proto-hud-pill" id="protoHudPill" title="Tap to jump to any of the 22 screens or toggle hints">
        <span class="proto-dot"></span>
        <span class="lbl" id="protoCurLbl">02 · Home Hub (Dark)</span>
        <span style="color:#4CC2FF">▾</span>
      </div>

      <div class="proto-toast" id="protoToast"></div>

      <!-- Quick 22-Screen Navigator Drawer -->
      <div class="proto-drawer-bg" id="protoDrawerBg">
        <div class="proto-drawer">
          <div class="proto-drawer-head">
            <h3>KinePlot Flow (22 Connected Screens)</h3>
            <div class="proto-drawer-actions">
              <button class="proto-mini-btn cyan" id="protoHintBtn">Hints</button>
              <button class="proto-mini-btn" id="protoTourBtn">▶ Auto Tour</button>
              <button class="proto-mini-btn" id="protoCloseDrawer">✕</button>
            </div>
          </div>
          <div class="proto-drawer-list" id="protoDrawerList"></div>
        </div>
      </div>
    </div>
  </div>

  <!-- Desktop Companion Panel (auto-hidden on 392px Stitch/Phone viewports) -->
  <aside class="proto-side">
    <div class="proto-side-badge">● LIVE PROTOTYPE · 22 SCREENS</div>
    <h1>KinePlot Mobile</h1>
    <p>Tap directly inside the phone screen — every bottom tab, sheet, 3D split-deck, dark/light toggle, timeline playhead, slider, and modal transitions with native spring motion.</p>
    <div class="proto-side-btns">
      <button class="proto-mini-btn cyan" onclick="window.__kpProto.go('01_onboarding','fade')">▶ Start Onboarding</button>
      <button class="proto-mini-btn" onclick="window.__kpProto.go('11_studio_timeline','push')">🎬 Jump to Studio</button>
      <button class="proto-mini-btn" onclick="window.__kpProto.toggleHints()">✨ Pulse Hotspots</button>
      <button class="proto-mini-btn" onclick="window.__kpProto.toggleTour()">⚡ Auto Tour</button>
    </div>
    <div id="desktopScreenList" style="display:flex;flex-direction:column;gap:8px;margin-top:4px;"></div>
  </aside>
</div>

<script id="kp-proto-data" type="application/json">${JSON.stringify(payload).replace(/<\/script>/gi, '<\\/script>')}</script>
<script>
(() => {
  const DATA = JSON.parse(document.getElementById('kp-proto-data').textContent);
  const byId = new Map(DATA.screens.map(s => [s.id, s]));
  const host = document.getElementById('screenHost');
  const phoneEl = document.getElementById('protoPhone');
  const vpEl = document.getElementById('protoViewport');
  const curLbl = document.getElementById('protoCurLbl');
  const toastEl = document.getElementById('protoToast');
  const drawerBg = document.getElementById('protoDrawerBg');
  const drawerList = document.getElementById('protoDrawerList');
  const desktopList = document.getElementById('desktopScreenList');

  let currentId = null;
  let currentSlot = null;
  let historyStack = [];
  let playTimer = null;
  let playSec = 3.0;
  let tourTimer = null;
  let hintsVisible = false;
  let toastTimer = null;

  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), 1800);
  }

  function spawnRipple(clientX, clientY) {
    const r = vpEl.getBoundingClientRect();
    const dot = document.createElement('div');
    dot.className = 'proto-ripple';
    dot.style.left = (clientX - r.left) + 'px';
    dot.style.top = (clientY - r.top) + 'px';
    vpEl.appendChild(dot);
    setTimeout(() => dot.remove(), 450);
  }

  // Build isolated Shadow DOM screen slot so Hub Dark, Hub Light & Studio CSS stay 100% pixel-exact!
  function mountScreenSlot(screen) {
    const slot = document.createElement('div');
    slot.className = 'kp-screen-slot';
    const shadow = slot.attachShadow({ mode: 'open' });

    const baseCss = screen.isStudio ? DATA.studioCss : DATA.hubCss;
    const style = document.createElement('style');
    style.textContent = \`
      :host { display: block; width: 100%; height: 100%; overflow: hidden; }
      .kp-root-wrap { width: 100%; height: 100%; position: relative; overflow: hidden; display: flex; flex-direction: column; }
      \${baseCss.replace(/:root\\b/g, ':host, .kp-root-wrap').replace(/\\[data-theme="light"\\]/g, ':host([data-theme="light"]), .kp-root-wrap[data-theme="light"]')}
      .kp-root-wrap, .kp-root-wrap * { box-sizing: border-box; }
      .kp-hotspot-pulse {
        outline: 1.5px solid rgba(76, 194, 255, 0.85) !important;
        box-shadow: 0 0 0 3px rgba(76, 194, 255, 0.28) !important;
        transition: box-shadow 0.25s ease !important;
      }
      @keyframes kpObFill {
        0% { width: 18%; }
        60% { width: 78%; }
        100% { width: 100%; }
      }
      .kp-ob-anim { animation: kpObFill 1.5s cubic-bezier(0.22, 1, 0.36, 1) forwards !important; }
      button, [role="button"], .nav-item, .dock-btn, .tpl-card, .proj-row, .recent-card, .qa-card, .palette-item, .tl-bar, .sw, .kp-subtab, .kp-seg-btn {
        cursor: pointer !important;
      }
    \`;
    shadow.appendChild(style);

    const wrap = document.createElement('div');
    wrap.className = 'kp-root-wrap ' + (screen.bodyClass || '');
    wrap.setAttribute('data-theme', screen.theme);
    slot.setAttribute('data-theme', screen.theme);
    wrap.innerHTML = screen.bodyHtml;

    // Hydrate deduplicated canvas/img assets instantaneously
    wrap.querySelectorAll('img[data-kp-img]').forEach(img => {
      const idx = Number(img.getAttribute('data-kp-img'));
      if (DATA.imgPool[idx]) img.src = DATA.imgPool[idx];
    });

    // Special live polish for Onboarding progress bar
    if (screen.id === '01_onboarding') {
      const bar = wrap.querySelector('#kpObBar, .ob-fill, [style*="width"]');
      if (bar) bar.classList.add('kp-ob-anim');
    }

    shadow.appendChild(wrap);
    wireInteractions(shadow, wrap, screen);
    return slot;
  }

  // Wire EVERY clickable element inside each screen to its exact KinePlot target screen + transition!
  function wireInteractions(shadow, root, screen) {
    const clickableSelectors = [];

    function bind(selector, handler) {
      clickableSelectors.push(selector);
      root.querySelectorAll(selector).forEach(el => {
        el.dataset.kpWired = '1';
        el.addEventListener('click', (e) => {
          e.stopPropagation();
          spawnRipple(e.clientX, e.clientY);
          handler(el, e);
        });
      });
    }

    // 1. Live interactive sliders & switches work for real inside the prototype!
    root.querySelectorAll('input[type="range"]').forEach(rng => {
      rng.dataset.kpWired = '1';
      rng.addEventListener('input', () => {
        const mn = parseFloat(rng.min || '0'), mx = parseFloat(rng.max || '100'), vl = parseFloat(rng.value || '50');
        const pct = mx > mn ? ((vl - mn) / (mx - mn)) * 100 : 50;
        rng.style.setProperty('--pct', pct.toFixed(1) + '%');
        const valSpan = rng.closest('.field, .kp-dial-row, .qcam-row')?.querySelector('.val, .kp-dial-val, span:last-child');
        if (valSpan && !valSpan.querySelector('input')) valSpan.textContent = String(rng.value);
      });
    });
    root.querySelectorAll('input[type="checkbox"]').forEach(cb => {
      cb.dataset.kpWired = '1';
      cb.addEventListener('click', (e) => { e.stopPropagation(); spawnRipple(e.clientX, e.clientY); });
    });

    if (screen.id === '01_onboarding') {
      bind('#kpOnboardOverlay, .ob-card', () => go('02_home_dark', 'fade'));
      return;
    }

    // 2. HUB SCREENS & HUB SHEETS
    if (!screen.isStudio) {
      // Bottom Dock navigation (Home, Templates, +, Projects, Settings)
      bind('[data-tab="home"], .nav-btn:nth-child(1), .dock-item:nth-child(1)', () => go(screen.theme === 'light' ? '03_home_light' : '02_home_dark', 'fade'));
      bind('[data-tab="templates"], .nav-btn:nth-child(2), .dock-item:nth-child(2)', () => go('04_templates', 'fade'));
      bind('.dock-fab, .fab, .nav-fab, .plus-btn, button[aria-label*="New"], button[title*="New"]', () => go('08_sheet_new_project', 'sheet-up'));
      bind('[data-tab="projects"], .nav-btn:nth-child(4), .dock-item:nth-child(4)', () => go('05_projects_boards', 'fade'));
      bind('[data-tab="settings"], .nav-btn:nth-child(5), .dock-item:nth-child(5)', () => go('07_settings', 'fade'));

      // Match nav items & buttons by visible text cleanly (100% resilient!)
      root.querySelectorAll('button, a, .nav-item, .qa, .qa-btn, .tab-pill, .seg-btn, .sw, .tpl-card, .recent-card, .proj-item, .proj-row, .sheet-close, .close-btn').forEach(el => {
        if (el.dataset.kpWired) return;
        const txt = (el.textContent || '').trim().toLowerCase();
        const aria = (el.getAttribute('aria-label') || el.getAttribute('title') || '').toLowerCase();
        const combined = txt + ' ' + aria;

        const wire = (fn) => {
          el.dataset.kpWired = '1';
          el.addEventListener('click', (e) => { e.stopPropagation(); spawnRipple(e.clientX, e.clientY); fn(); });
        };

        // Sheet close / backdrop / Done
        if (txt === '×' || txt === '✕' || txt === 'done' || txt === 'cancel' || el.classList.contains('sheet-close')) {
          wire(() => go('02_home_dark', 'sheet-down'));
          return;
        }
        // Create & Open Studio / Use This Template / Open Studio & Export
        if (combined.includes('create & open') || combined.includes('use this template') || combined.includes('open studio')) {
          wire(() => go('11_studio_timeline', 'push'));
          return;
        }
        // New Project CTA or + button
        if (combined.includes('new project') || txt === '+') {
          wire(() => go('08_sheet_new_project', 'sheet-up'));
          return;
        }
        // Guide
        if (txt === 'guide' || combined.includes('how kineplot')) {
          wire(() => go('10_sheet_guide', 'sheet-up'));
          return;
        }
        // Theme switch (sun/moon or Dark Appearance)
        if (combined.includes('theme') || combined.includes('dark') || el.id === 'swDark' || el.classList.contains('sw')) {
          if (el.id === 'swDark' || combined.includes('theme') || (el.closest('#topbar') && el.matches('button:last-child'))) {
            wire(() => {
              const next = screen.id === '03_home_light' ? '02_home_dark' : '03_home_light';
              go(next, 'fade');
              showToast(next === '03_home_light' ? 'Switched to Quiet Luxury Light' : 'Switched to Obsidian Dark');
            });
            return;
          }
          // Generic settings toggle switch
          if (el.classList.contains('sw')) {
            wire(() => { el.classList.toggle('on'); showToast('Preference updated'); });
            return;
          }
        }
        // Hub tabs by label
        if (txt === 'home') { wire(() => go(screen.theme === 'light' ? '03_home_light' : '02_home_dark', 'fade')); return; }
        if (txt === 'templates' || txt.startsWith('all 12')) { wire(() => go('04_templates', 'fade')); return; }
        if (txt === 'projects' || txt === 'see all') { wire(() => go('05_projects_boards', 'fade')); return; }
        if (txt === 'settings') { wire(() => go('07_settings', 'fade')); return; }
        if (txt === 'my boards') { wire(() => go('05_projects_boards', 'fade')); return; }
        if (txt === 'exports') { wire(() => go('06_projects_exports', 'fade')); return; }
        if (txt === '3d cine' || txt === '9:16 reel') { wire(() => go('11_studio_timeline', 'push')); return; }

        // Template cards -> Template Preview Sheet
        if (el.classList.contains('tpl-card')) {
          wire(() => go('09_sheet_template_preview', 'sheet-up'));
          return;
        }
        // Recent boards / project items -> Studio!
        if (el.classList.contains('recent-card') || el.classList.contains('proj-item') || el.classList.contains('proj-row')) {
          wire(() => go('11_studio_timeline', 'push'));
          return;
        }
      });

      // Topbar theme toggle icon fallback (rightmost icon button in #topbar)
      const topBtns = root.querySelectorAll('#topbar button, .topbar button');
      if (topBtns.length >= 2) {
        const themeBtn = topBtns[topBtns.length - 1];
        if (!themeBtn.dataset.kpWired) {
          themeBtn.dataset.kpWired = '1';
          themeBtn.addEventListener('click', (e) => {
            e.stopPropagation(); spawnRipple(e.clientX, e.clientY);
            const next = screen.id === '03_home_light' ? '02_home_dark' : '03_home_light';
            go(next, 'fade');
            showToast(next === '03_home_light' ? 'Light Appearance' : 'Dark Appearance');
          });
        }
      }
      // Sheet backdrop tap closes sheet
      root.querySelectorAll('.sheet-bg, .modal-bg').forEach(bg => {
        bg.addEventListener('click', (e) => {
          if (e.target === bg) { spawnRipple(e.clientX, e.clientY); go('02_home_dark', 'sheet-down'); }
        });
      });
    }

    // 3. STUDIO SCREENS, SPLIT-DECKS & STUDIO MODALS
    if (screen.isStudio) {
      // Back to Home button
      const backBtn = root.querySelector('.tb-left .tb-icon, button[title*="Home"]');
      if (backBtn) {
        backBtn.dataset.kpWired = '1';
        backBtn.addEventListener('click', (e) => {
          e.stopPropagation(); spawnRipple(e.clientX, e.clientY);
          go('02_home_dark', 'pop');
        });
      }

      // Export CTA -> Export Master Video Modal
      bind('#openExportBtn, .export-cta', () => go('19_modal_export', 'sheet-up'));

      // 6-Tab Bottom Studio Dock
      const dockMap = {
        add: '13_deck_add',
        edit: screen.id === '14_deck_edit_picker' ? '14b_deck_edit_inspector' : '14_deck_edit_picker',
        board: '15_deck_board',
        camera: '16_deck_camera',
        layers: '17_deck_layers',
        project: '18_deck_project',
      };
      root.querySelectorAll('[data-kp-tray], [data-tray], .tool-btn, .kp-dock-btn, .kp-nav-btn, nav button').forEach(btn => {
        const tray = btn.getAttribute('data-kp-tray') || btn.getAttribute('data-tray') || '';
        const txt = (btn.textContent || '').trim().toLowerCase();
        let target = dockMap[tray];
        if (!target) {
          if (txt.includes('add')) target = '13_deck_add';
          else if (txt.includes('edit')) target = screen.id === '14_deck_edit_picker' ? '14b_deck_edit_inspector' : '14_deck_edit_picker';
          else if (txt.includes('board')) target = '15_deck_board';
          else if (txt.includes('camera')) target = '16_deck_camera';
          else if (txt.includes('layers')) target = '17_deck_layers';
          else if (txt.includes('project')) target = '18_deck_project';
        }
        if (target) {
          btn.dataset.kpWired = '1';
          btn.addEventListener('click', (e) => {
            e.stopPropagation(); spawnRipple(e.clientX, e.clientY);
            // Tapping active deck tab collapses back to Timeline!
            if (screen.id === target) go('11_studio_timeline', 'deck');
            else go(target, 'deck');
          });
        }
      });

      // Cam Quick button -> Quick Camera Sheet
      bind('#kpPinchModeBtn', () => go('20_sheet_quick_cam', 'sheet-up'));

      // Timeline clip bar or Dial button -> 3D Scrub Dial screen
      bind('.tl-bar', () => go(screen.id === '12_studio_selected_dial' ? '11_studio_timeline' : '12_studio_selected_dial', 'fade'));

      // Close Deck / Timeline button -> Studio Timeline
      bind('.kp-deck-tl-btn, .kp-deck-icon-btn[title*="Close"], .kp-deck-grab', () => go('11_studio_timeline', 'deck'));

      // Element Picker chips -> Element Inspector!
      if (screen.id === '14_deck_edit_picker') {
        bind('#inspectorBody button, #kpQuickInspectChips button', (el) => {
          const nm = (el.textContent || '').trim().slice(0, 22);
          go('14b_deck_edit_inspector', 'deck');
          showToast('Inspecting: ' + nm);
        });
      }

      // Add Studio Assets tiles -> Toast + jump to Timeline!
      if (screen.id === '13_deck_add') {
        bind('.palette-item', (el) => {
          const nm = el.querySelector('b')?.textContent || 'Asset';
          showToast('Added ' + nm + ' to Board');
          setTimeout(() => go('14b_deck_edit_inspector', 'deck'), 320);
        });
      }

      // Live Play button animates playhead right on the timeline!
      bind('#playBtn, #kpDeckPlayBtn', (btn) => {
        if (playTimer) {
          clearInterval(playTimer); playTimer = null;
          showToast('Paused at ' + formatTc(playSec));
        } else {
          showToast('Playing preview...');
          const ph = root.querySelector('#playhead');
          const tc = root.querySelector('#timecodeDisplay, #kpDeckTime');
          playTimer = setInterval(() => {
            playSec = (playSec + 0.05) % 12;
            if (ph) ph.style.left = (playSec * 44).toFixed(1) + 'px';
            if (tc) tc.textContent = formatTc(playSec);
          }, 50);
        }
      });

      // Studio Modals (Export Modal & Quick Cam Sheet) close / render actions
      root.querySelectorAll('button').forEach(btn => {
        if (btn.dataset.kpWired) return;
        const txt = (btn.textContent || '').trim().toLowerCase();
        const wire = (fn) => {
          btn.dataset.kpWired = '1';
          btn.addEventListener('click', (e) => { e.stopPropagation(); spawnRipple(e.clientX, e.clientY); fn(); });
        };
        if (txt === '×' || txt === '✕' || txt === 'cancel') {
          wire(() => go('11_studio_timeline', 'sheet-down'));
        } else if (txt.includes('render & save')) {
          wire(() => {
            showToast('Exporting 1080p H.264 Master...');
            setTimeout(() => { showToast('Saved to Exports Vault!'); go('06_projects_exports', 'pop'); }, 1100);
          });
        } else if (txt === 'dial') {
          wire(() => go('12_studio_selected_dial', 'fade'));
        } else if (txt === 'inspect') {
          wire(() => go('14b_deck_edit_inspector', 'deck'));
        } else if (txt === '2d' || txt === '3d') {
          wire(() => {
            btn.parentElement?.querySelectorAll('button').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            showToast('Engine switched to ' + txt.toUpperCase());
          });
        } else if (btn.classList.contains('kp-seg-btn') || btn.classList.contains('kp-subtab') || btn.classList.contains('kp-dial-tab')) {
          wire(() => {
            btn.parentElement?.querySelectorAll('button').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
          });
        } else if (txt === '⤢' || txt === '⇕') {
          wire(() => go(screen.id === '21_studio_landscape' ? '11_studio_timeline' : '21_studio_landscape', 'fade'));
        }
      });
    }

    // Clicking empty non-wired space gently flashes interactive hotspots (Figma/Stitch style!)
    root.addEventListener('click', (e) => {
      spawnRipple(e.clientX, e.clientY);
      pulseHotspots(root);
    });
  }

  function pulseHotspots(root) {
    const els = root.querySelectorAll('[data-kp-wired="1"]');
    els.forEach(el => el.classList.add('kp-hotspot-pulse'));
    setTimeout(() => els.forEach(el => el.classList.remove('kp-hotspot-pulse')), 650);
  }

  function formatTc(s) {
    const m = Math.floor(s / 60);
    const sec = (s % 60).toFixed(2).padStart(5, '0');
    return String(m).padStart(2, '0') + ':' + sec;
  }

  function go(targetId, anim = 'fade') {
    const screen = byId.get(targetId);
    if (!screen || targetId === currentId) return;

    if (playTimer) { clearInterval(playTimer); playTimer = null; }
    drawerBg.classList.remove('open');

    // Toggle phone landscape aspect smoothly when entering/leaving 21_studio_landscape
    phoneEl.classList.toggle('landscape', screen.id === '21_studio_landscape');

    const prevSlot = currentSlot;
    const nextSlot = mountScreenSlot(screen);

    const enterClass =
      anim === 'push' ? 'enter-push' :
      anim === 'pop' ? 'enter-pop' :
      anim === 'sheet-up' ? 'enter-sheet' :
      anim === 'deck' ? 'enter-deck' : 'enter-fade';
    const exitClass =
      anim === 'push' ? 'exit-push' :
      anim === 'pop' ? 'exit-pop' :
      anim === 'sheet-down' ? 'exit-sheet' : 'exit-fade';

    nextSlot.classList.add(enterClass);
    host.appendChild(nextSlot);

    // Force layout flush then animate smoothly at 60fps
    void nextSlot.offsetWidth;
    nextSlot.classList.add('anim');
    if (prevSlot) prevSlot.classList.add('anim');

    requestAnimationFrame(() => {
      nextSlot.classList.remove(enterClass);
      nextSlot.classList.add('active');
      if (prevSlot) {
        prevSlot.classList.remove('active');
        prevSlot.classList.add(exitClass);
        setTimeout(() => prevSlot.remove(), 390);
      }
    });

    if (currentId) historyStack.push(currentId);
    currentId = targetId;
    currentSlot = nextSlot;
    curLbl.textContent = screen.label.replace(/^\d+[a-z]?\s*·\s*/, '');
    document.getElementById('protoHudPill').classList.toggle('studio-pos', !!screen.isStudio);
    syncActiveChips();

    // Auto-advance Onboarding -> Home Hub smoothly after 1.75s (like real phone boot!)
    if (targetId === '01_onboarding') {
      setTimeout(() => {
        if (currentId === '01_onboarding') go('02_home_dark', 'fade');
      }, 1750);
    }
  }

  // Build 22-Screen Drawer & Desktop Navigator
  const groups = [...new Set(DATA.screens.map(s => s.group))];
  function buildMenu(container) {
    container.innerHTML = '';
    for (const g of groups) {
      const sec = document.createElement('div');
      sec.innerHTML = '<div class="proto-grp-lbl">' + g + '</div><div class="proto-chip-grid"></div>';
      const grid = sec.querySelector('.proto-chip-grid');
      for (const s of DATA.screens.filter(x => x.group === g)) {
        const b = document.createElement('button');
        b.className = 'proto-chip';
        b.dataset.sid = s.id;
        b.textContent = s.label;
        b.addEventListener('click', () => go(s.id, s.isStudio ? 'push' : 'fade'));
        grid.appendChild(b);
      }
      container.appendChild(sec);
    }
  }
  buildMenu(drawerList);
  buildMenu(desktopList);

  function syncActiveChips() {
    document.querySelectorAll('.proto-chip').forEach(c => {
      c.classList.toggle('current', c.dataset.sid === currentId);
    });
  }

  document.getElementById('protoHudPill').addEventListener('click', (e) => {
    e.stopPropagation();
    drawerBg.classList.toggle('open');
  });
  document.getElementById('protoCloseDrawer').addEventListener('click', () => drawerBg.classList.remove('open'));
  drawerBg.addEventListener('click', (e) => { if (e.target === drawerBg) drawerBg.classList.remove('open'); });

  function toggleHints() {
    drawerBg.classList.remove('open');
    if (currentSlot?.shadowRoot) {
      pulseHotspots(currentSlot.shadowRoot);
      showToast('Cyan rings show interactive hotspots');
    }
  }
  document.getElementById('protoHintBtn').addEventListener('click', toggleHints);

  function toggleTour() {
    drawerBg.classList.remove('open');
    if (tourTimer) {
      clearInterval(tourTimer); tourTimer = null;
      showToast('Auto Tour stopped');
      return;
    }
    const order = [
      ['01_onboarding','fade'], ['02_home_dark','fade'], ['03_home_light','fade'],
      ['04_templates','fade'], ['09_sheet_template_preview','sheet-up'],
      ['08_sheet_new_project','sheet-up'], ['11_studio_timeline','push'],
      ['12_studio_selected_dial','fade'], ['13_deck_add','deck'],
      ['14_deck_edit_picker','deck'], ['14b_deck_edit_inspector','deck'],
      ['15_deck_board','deck'], ['16_deck_camera','deck'],
      ['17_deck_layers','deck'], ['18_deck_project','deck'],
      ['20_sheet_quick_cam','sheet-up'], ['19_modal_export','sheet-up'],
      ['05_projects_boards','pop'], ['07_settings','fade'], ['02_home_dark','fade'],
    ];
    let step = 0;
    showToast('Auto Tour started (tap pill to stop)');
    go(order[0][0], order[0][1]);
    step = 1;
    tourTimer = setInterval(() => {
      if (step >= order.length) { clearInterval(tourTimer); tourTimer = null; showToast('Auto Tour complete!'); return; }
      go(order[step][0], order[step][1]);
      step++;
    }, 2200);
  }
  document.getElementById('protoTourBtn').addEventListener('click', toggleTour);

  window.__kpProto = { go, toggleHints, toggleTour };

  // Boot smoothly on Home Hub (Dark) so static preview looks instantly stunning,
  // with Onboarding & all 22 screens 1 tap away!
  go('02_home_dark', 'fade');
})();
</script>
</body>
</html>`;

fs.writeFileSync(OUT_HTML, protoHtml, 'utf8');
console.log(`Built KinePlot Instant Animated Prototype: ${OUT_HTML}`);
console.log(`Total size: ${(Buffer.byteLength(protoHtml, 'utf8') / 1024).toFixed(1)} KB (deduplicated ${imgPool.length} unique images across ${screenData.length} screens)`);
