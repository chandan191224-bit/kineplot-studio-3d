/**
 * build_mobile_studio.mjs
 * Builds studios/kineplot-android/studio.html by combining:
 *  - KinePlot's Pro Cinema Split-Deck Mobile Studio Architecture (Non-occluding Editing Deck + Drag-to-Expand)
 *  - Sub-Tabbed Multi-Pane Inspector, Visual Ratio/Material/LUT/Template Grids, Segmented Pill Controls,
 *    Universal Custom Mobile Option Picker Sheet (ZERO native browser <select> popups!), Pro Progress Sliders,
 *    and iOS/Android Pill Switches
 *  - The 100% REAL latest Detective Board Studio PRO 3D V4 engine (unmodified source file)
 *  - Mobile-first touch engines: Stage 1-finger/2-finger pinch+pan+twist+long-press, NLE Timeline
 *    scroll-vs-drag classifier, Floating Selection Pill Bar, On-Stage 3D/Transform Scrub Dial,
 *    Material Rename Dialog (zero prompt/confirm/alert), Exports Vault + Android Share Sheet,
 *    and Android Hardware Back Stack.
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SOURCE_CANDIDATES = [
  process.env.KINEPLOT_SOURCE_HTML,
  path.resolve(__dirname, '../detective-board-studio/Detective Board Studio PRO 3D V4 Cloud.html'),
  path.resolve(__dirname, 'Detective Board Studio PRO 3D V4 Cloud.html'),
  path.resolve(__dirname, '../detective-board-studio/Detective Board Studio PRO 3D V4 (Web Local Edition).html')
].filter(Boolean);
const SOURCE_HTML = SOURCE_CANDIDATES.find((p) => fs.existsSync(p));
const OUT_HTML = path.resolve(__dirname, 'studio.html');

if (!SOURCE_HTML) {
  console.error('Source 3D V4 studio not found. Checked:', SOURCE_CANDIDATES);
  process.exit(1);
}

const raw = fs.readFileSync(SOURCE_HTML, 'utf8');

function replaceExact(src, needleLF, replacement, label, allowCRLF = true) {
  const candidates = [needleLF];
  if (allowCRLF) candidates.push(needleLF.replace(/\n/g, '\r\n'));
  for (const n of candidates) {
    if (src.includes(n)) {
      return src.replace(n, replacement);
    }
  }
  console.error(`PATCH FAILED [${label}]: could not locate exact needle in 3D V4 source.`);
  process.exit(1);
}

// Extract the main engine <script> block (starts right after exportModal)
const scriptAnchor = raw.indexOf('<script>\r\n(() => {') !== -1
  ? raw.indexOf('<script>\r\n(() => {')
  : raw.indexOf('<script>\n(() => {');
if (scriptAnchor === -1) {
  console.error('Could not locate main engine <script> in 3D V4 studio HTML.');
  process.exit(1);
}
const scriptEnd = raw.lastIndexOf('</script>');
let engineJs = raw.slice(scriptAnchor + '<script>'.length, scriptEnd);

// ============================================================
// 1. EXACT ENGINE PATCHES (IN MEMORY ONLY — SOURCE NEVER EDITED)
// ============================================================

// 1. Mobile stage padding + minimum fit bounds
engineJs = replaceExact(
  engineJs,
  "const pad = 28;",
  "const pad = window.innerWidth <= 820 ? 10 : 12;",
  'stagePadding'
);
engineJs = replaceExact(
  engineJs,
  "const maxW = Math.max(200, wrap.clientWidth - pad);\n    const maxH = Math.max(150, wrap.clientHeight - pad);",
  "const maxW = Math.max(120, wrap.clientWidth - pad);\n    const maxH = Math.max(96, wrap.clientHeight - pad);",
  'stageMinSize'
);

// 2. Shared IndexedDB v2 + 'exports' store + versionchange close guard
engineJs = replaceExact(
  engineJs,
  "const IDB_VER = 1;",
  "const IDB_VER = 2;",
  'idbVersion'
);
engineJs = replaceExact(
  engineJs,
  `        const req = indexedDB.open(IDB_NAME, IDB_VER);
        req.onupgradeneeded = (e) => {
          const db = e.target.result;
          if (!db.objectStoreNames.contains('projects')) db.createObjectStore('projects');
          if (!db.objectStoreNames.contains('media')) db.createObjectStore('media');
        };
        req.onsuccess = () => resolve(req.result);`,
  `        const req = indexedDB.open(IDB_NAME, IDB_VER);
        req.onupgradeneeded = (e) => {
          const db = e.target.result;
          if (!db.objectStoreNames.contains('projects')) db.createObjectStore('projects');
          if (!db.objectStoreNames.contains('media')) db.createObjectStore('media');
          if (!db.objectStoreNames.contains('exports')) db.createObjectStore('exports');
        };
        req.onblocked = () => console.warn('KinePlot IDB upgrade waiting for another open tab.');
        req.onsuccess = () => {
          const db = req.result;
          db.onversionchange = () => { try { db.close(); } catch (_) {} };
          resolve(db);
        };`,
  'openStudioDB'
);

// 3. Per-project IndexedDB key scoping
engineJs = engineJs.replaceAll(
  "idbGet('projects', 'autosave')",
  "idbGet('projects', window.__KP_SAVE_KEY || 'autosave')"
);
engineJs = engineJs.replaceAll(
  "idbPut('projects', 'autosave',",
  "idbPut('projects', window.__KP_SAVE_KEY || 'autosave',"
);

// 4. Save Video & PNG Exports to IndexedDB 'exports' Vault + Broadcast Share Event
engineJs = replaceExact(
  engineJs,
  `  function downloadBlob(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 5000);
  }`,
  `  async function saveExportToVault(blob, filename, kind) {
    try {
      const id = 'exp_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6);
      const kp = window.__KP_PARAMS || {};
      const rec = {
        id,
        projectId: kp.projectId || '',
        projectTitle: kp.title || 'KinePlot Board',
        filename,
        kind: kind || (String(blob.type || '').startsWith('image/') ? 'image' : 'video'),
        mime: blob.type || (kind === 'image' ? 'image/png' : 'video/mp4'),
        size: blob.size || 0,
        createdAt: Date.now(),
        blob
      };
      const isTooBigForIdb = window.KinePlotAndroid && (blob.size || 0) > 35 * 1024 * 1024;
      if (!isTooBigForIdb) {
        await idbPut('exports', id, rec);
      }
      const url = URL.createObjectURL(blob);
      window.__KP_LAST_EXPORT = { ...rec, url };
      window.dispatchEvent(new CustomEvent('kineplot-export-ready', { detail: window.__KP_LAST_EXPORT }));
    } catch (e) { console.warn('Vault save skipped:', e); }
  }
  function kpNativeSaveBlob(blob, filename, shareMode = false) {
    if (!window.KinePlotAndroid || !blob) return false;
    try {
      const mime = blob.type || (filename.endsWith('.png') ? 'image/png' : filename.endsWith('.json') ? 'application/json' : 'video/mp4');
      if (window.KinePlotAndroid.supportsStreamingSave && window.KinePlotAndroid.supportsStreamingSave() && location.hostname === '127.0.0.1') {
        const endpoint = '/__kp_save?name=' + encodeURIComponent(filename) + '&mime=' + encodeURIComponent(mime) + '&share=' + (shareMode ? '1' : '0');
        fetch(endpoint, { method: 'POST', body: blob }).catch((err) => {
          console.warn('Streaming save error:', err);
        });
        return true;
      }
      if (blob.size > 8 * 1024 * 1024) return false;
      const r = new FileReader();
      r.onload = () => {
        try {
          const dataUrl = String(r.result || '');
          const b64 = dataUrl.includes(',') ? dataUrl.split(',')[1] : dataUrl;
          if (shareMode && window.KinePlotAndroid.shareFile) window.KinePlotAndroid.shareFile(b64, filename, mime);
          else if (window.KinePlotAndroid.saveFile) window.KinePlotAndroid.saveFile(b64, filename, mime);
        } catch (err) { console.warn('Native bridge error:', err); }
      };
      r.readAsDataURL(blob);
      return true;
    } catch (_) { return false; }
  }
  window.__KP_NATIVE_SAVE_BLOB = kpNativeSaveBlob;
  function downloadBlob(blob, filename) {
    saveExportToVault(blob, filename, String(blob.type || '').startsWith('image/') ? 'image' : 'video');
    if (kpNativeSaveBlob(blob, filename, false)) return;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 12000);
  }`,
  'downloadBlobVault'
);

engineJs = replaceExact(
  engineJs,
  `    const a = document.createElement('a');
    a.href = c.toDataURL('image/png');
    a.download = \`detective-board-still-\${w}x\${h}.png\`;
    a.click();`,
  `    const pngName = \`kineplot-still-\${w}x\${h}.png\`;
    if (c.toBlob) {
      c.toBlob((blob) => {
        if (blob) {
          saveExportToVault(blob, pngName, 'image');
          if (kpNativeSaveBlob(blob, pngName, false)) {
            showToast('Saved to Downloads/KinePlot');
          } else {
            showToast('Still saved to Exports Vault');
          }
        }
      }, 'image/png');
    }
    if (!window.KinePlotAndroid) {
      const a = document.createElement('a');
      a.href = c.toDataURL('image/png');
      a.download = pngName;
      a.click();
    }`,
  'exportPNGVault'
);

// 5. Finger-Sized Mobile Selection Handles, Separated Rotate / 3D Spin, 3D Gizmo & Subtools
engineJs = replaceExact(
  engineJs,
  "const hitR = 20 / Math.max(0.35, cam.zoom);",
  "const hitR = 34 / Math.max(0.35, cam.zoom);",
  'hitTest3DGizmoRadius'
);

engineJs = replaceExact(
  engineJs,
  `    // 6. Top 2D Roll / Rotate Stem & Handle (constant 30px stem, 9px radius amber knob)
    const rotY = by - 30 * u;
    ctx.strokeStyle = 'rgba(6, 10, 18, 0.9)';
    ctx.lineWidth = 4.4 * u;
    ctx.beginPath(); ctx.moveTo(0, by); ctx.lineTo(0, rotY); ctx.stroke();
    ctx.strokeStyle = '#f4a261';
    ctx.lineWidth = 2.2 * u;
    ctx.beginPath(); ctx.moveTo(0, by); ctx.lineTo(0, rotY); ctx.stroke();

    ctx.fillStyle = '#f4a261';
    ctx.strokeStyle = '#ffffff';
    ctx.lineWidth = 2.2 * u;
    ctx.beginPath(); ctx.arc(0, rotY, 8.5 * u, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
    ctx.strokeStyle = '#090d16';
    ctx.lineWidth = 1.2 * u;
    ctx.beginPath(); ctx.arc(0, rotY, 9.8 * u, 0, Math.PI * 2); ctx.stroke();

    // 7. 3D Trackball Spin Handle (3D Studio)
    if (has3DSpin) {
      const s3x = 38 * u, s3y = by - 30 * u;
      ctx.strokeStyle = 'rgba(6, 10, 18, 0.9)';
      ctx.lineWidth = 4.2 * u;
      ctx.beginPath(); ctx.moveTo(16 * u, by); ctx.lineTo(s3x, s3y); ctx.stroke();
      ctx.strokeStyle = '#38bdf8';
      ctx.lineWidth = 2.2 * u;
      ctx.beginPath(); ctx.moveTo(16 * u, by); ctx.lineTo(s3x, s3y); ctx.stroke();

      ctx.fillStyle = '#0ea5e9';
      ctx.strokeStyle = '#ffffff';
      ctx.lineWidth = 2.2 * u;
      ctx.beginPath(); ctx.arc(s3x, s3y, 10.5 * u, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
      ctx.fillStyle = '#ffffff';
      ctx.font = \`800 \${Math.max(8, Math.round(9.5 * u))}px "JetBrains Mono", monospace\`;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText('3D', s3x, s3y + 0.5 * u);
      ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic';
    }`,
  `    // 6. Separated Left-Top Amber 2D Rotate Handle (-28px — thumb-safe 56px gap from 3D Spin)
    const rotX = -28 * u, rotY = by - 34 * u;
    ctx.strokeStyle = 'rgba(6, 10, 18, 0.9)';
    ctx.lineWidth = 4.4 * u;
    ctx.beginPath(); ctx.moveTo(-12 * u, by); ctx.lineTo(rotX, rotY); ctx.stroke();
    ctx.strokeStyle = '#f4a261';
    ctx.lineWidth = 2.2 * u;
    ctx.beginPath(); ctx.moveTo(-12 * u, by); ctx.lineTo(rotX, rotY); ctx.stroke();

    ctx.fillStyle = '#f4a261';
    ctx.strokeStyle = '#ffffff';
    ctx.lineWidth = 2.2 * u;
    ctx.beginPath(); ctx.arc(rotX, rotY, 11.5 * u, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#08090C';
    ctx.font = \`900 \${Math.max(10, Math.round(11 * u))}px "Inter", sans-serif\`;
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    ctx.fillText('↻', rotX, rotY + 0.5 * u);

    // 7. Separated Right-Top Cyan 3D Trackball Spin Handle (+28px)
    if (has3DSpin) {
      const s3x = 28 * u, s3y = by - 34 * u;
      ctx.strokeStyle = 'rgba(6, 10, 18, 0.9)';
      ctx.lineWidth = 4.4 * u;
      ctx.beginPath(); ctx.moveTo(12 * u, by); ctx.lineTo(s3x, s3y); ctx.stroke();
      ctx.strokeStyle = '#38bdf8';
      ctx.lineWidth = 2.2 * u;
      ctx.beginPath(); ctx.moveTo(12 * u, by); ctx.lineTo(s3x, s3y); ctx.stroke();

      ctx.fillStyle = '#0ea5e9';
      ctx.strokeStyle = '#ffffff';
      ctx.lineWidth = 2.2 * u;
      ctx.beginPath(); ctx.arc(s3x, s3y, 11.5 * u, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
      ctx.fillStyle = '#ffffff';
      ctx.font = \`800 \${Math.max(8, Math.round(9.5 * u))}px "JetBrains Mono", monospace\`;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText('3D', s3x, s3y + 0.5 * u);
      ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic';
    }`,
  'drawElementMobileHandles'
);

engineJs = replaceExact(
  engineJs,
  `      if (el.type === 'connector') {
        const nodes = getSmartConnectorNodes(el, state.currentTime);
        const pA = nodes[0], pB = nodes[nodes.length - 1];
        if (Math.hypot(wx - pA.x, wy - pA.y) < 18) return { el, part: 'connEndA' };
        if (Math.hypot(wx - pB.x, wy - pB.y) < 18) return { el, part: 'connEndB' };
        for (let s = 0; s < nodes.length - 1; s++) {
          const n0 = nodes[s], n1 = nodes[s + 1];
          const vx = n1.x - n0.x, vy = n1.y - n0.y;
          const l2 = vx * vx + vy * vy || 1;
          const u = Math.max(0, Math.min(1, ((wx - n0.x) * vx + (wy - n0.y) * vy) / l2));
          const px = n0.x + u * vx, py = n0.y + u * vy;
          if (Math.hypot(wx - px, wy - py) < 16) return { el, part: 'move' };
        }
        continue;
      }`,
  `      if (el.type === 'connector') {
        const nodes = getSmartConnectorNodes(el, state.currentTime);
        const pA = nodes[0], pB = nodes[nodes.length - 1];
        if (Math.hypot(wx - pA.x, wy - pA.y) < 30) return { el, part: 'connEndA' };
        if (Math.hypot(wx - pB.x, wy - pB.y) < 30) return { el, part: 'connEndB' };
        for (let s = 0; s < nodes.length - 1; s++) {
          const n0 = nodes[s], n1 = nodes[s + 1];
          const vx = n1.x - n0.x, vy = n1.y - n0.y;
          const l2 = vx * vx + vy * vy || 1;
          const u = Math.max(0, Math.min(1, ((wx - n0.x) * vx + (wy - n0.y) * vy) / l2));
          const px = n0.x + u * vx, py = n0.y + u * vy;
          if (Math.hypot(wx - px, wy - py) < 24) return { el, part: 'move' };
        }
        continue;
      }`,
  'hitTestConnectorFingerRadius'
);

engineJs = replaceExact(
  engineJs,
  `        if (Math.hypot(_rx - 38 * _u, _ry - (_by - 30 * _u)) <= 16 * _u) return { el, part: 'spin3d' };
        if (Math.hypot(_rx - 0, _ry - (_by - 30 * _u)) <= 15 * _u) return { el, part: 'rotate' };
        const _cHit = 15 * _u;
        if (
          Math.hypot(Math.abs(_rx) - (_shw + _pad), Math.abs(_ry) - (_shh + _pad)) <= _cHit ||
          Math.hypot(lx - (hw + 5), ly - (hh + 5)) <= Math.max(16, 16 * _u / Math.max(0.1, sc))
        ) {
          const diagSame = (_rx * _ry) >= 0;
          return { el, part: 'resize', cursor: diagSame ? 'nwse-resize' : 'nesw-resize' };
        }
        if (!is2DLocked()) {
          if (Math.abs(Math.abs(_rx) - (_shw + _pad)) <= 11 * _u && Math.abs(_ry) <= 14 * _u) return { el, part: 'resizeX', cursor: 'ew-resize' };
          if (Math.abs(Math.abs(_ry) - (_shh + _pad)) <= 11 * _u && Math.abs(_rx) <= 14 * _u) return { el, part: 'resizeY', cursor: 'ns-resize' };
        }`,
  `        if (Math.hypot(_rx - 28 * _u, _ry - (_by - 34 * _u)) <= 24 * _u) return { el, part: 'spin3d' };
        if (Math.hypot(_rx - (-28 * _u), _ry - (_by - 34 * _u)) <= 24 * _u) return { el, part: 'rotate' };
        const _cHit = 24 * _u;
        if (
          Math.hypot(Math.abs(_rx) - (_shw + _pad), Math.abs(_ry) - (_shh + _pad)) <= _cHit ||
          Math.hypot(lx - (hw + 5), ly - (hh + 5)) <= Math.max(24, 24 * _u / Math.max(0.1, sc))
        ) {
          const diagSame = (_rx * _ry) >= 0;
          return { el, part: 'resize', cursor: diagSame ? 'nwse-resize' : 'nesw-resize' };
        }
        if (!is2DLocked()) {
          if (Math.abs(Math.abs(_rx) - (_shw + _pad)) <= 18 * _u && Math.abs(_ry) <= 20 * _u) return { el, part: 'resizeX', cursor: 'ew-resize' };
          if (Math.abs(Math.abs(_ry) - (_shh + _pad)) <= 18 * _u && Math.abs(_rx) <= 20 * _u) return { el, part: 'resizeY', cursor: 'ns-resize' };
        }`,
  'hitTestElementFingerHandles'
);

engineJs = replaceExact(
  engineJs,
  "if (Math.hypot(wx - px, wy - py) < 16) return c;",
  "if (Math.hypot(wx - px, wy - py) < 26) return c;",
  'hitTestConnectionFingerRadius'
);

engineJs = replaceExact(
  engineJs,
  `    if (ev.button === 1 || (ev.altKey && !ev.ctrlKey)) {
      drag = { mode: 'pan', startX: sx, startY: sy, origCam: { ...cam }, histPushed: false };
      return;
    }`,
  `    if (ev.button === 1 || (ev.altKey && !ev.ctrlKey) || window.__KP_CANVAS_SUBTOOL === 'pan') {
      drag = { mode: 'pan', startX: sx, startY: sy, origCam: { ...cam }, histPushed: false };
      return;
    }
    if (window.__KP_CANVAS_SUBTOOL === 'lasso') {
      drag = { mode: 'marquee', startW: wpt, curW: wpt };
      return;
    }`,
  'stagePanAndLassoSubtools'
);

engineJs = replaceExact(
  engineJs,
  "if (ev.shiftKey && state.selectedType === 'group' && state.selectedGroupId) {",
  "if ((ev.shiftKey || window.__KP_MOVE_GROUP_MODE) && state.selectedType === 'group' && state.selectedGroupId) {",
  'mobileMoveGroupFlag'
);

// 6. Quick Edit Bottom Sheet Positioning, Tappable Banner, Inspector/Layers/Anim Hooks & Zero Native Prompt
engineJs = replaceExact(
  engineJs,
  `  function positionQuickEditMenu(clientX, clientY) {
    qeMenu.classList.add('show');
    const pad = 10;
    const rect = qeMenu.getBoundingClientRect();
    let x = clientX + 4;
    let y = clientY + 4;
    if (x + rect.width + pad > window.innerWidth) x = Math.max(pad, window.innerWidth - rect.width - pad);
    if (y + rect.height + pad > window.innerHeight) y = Math.max(pad, window.innerHeight - rect.height - pad);
    qeMenu.style.left = \`\${x}px\`;
    qeMenu.style.top = \`\${y}px\`;
  }`,
  `  function positionQuickEditMenu(clientX, clientY) {
    qeMenu.classList.add('show');
    if (window.__KP_MOBILE_SHELL) {
      qeMenu.style.left = '';
      qeMenu.style.top = '';
      return;
    }
    const pad = 10;
    const rect = qeMenu.getBoundingClientRect();
    let x = clientX + 4;
    let y = clientY + 4;
    if (x + rect.width + pad > window.innerWidth) x = Math.max(pad, window.innerWidth - rect.width - pad);
    if (y + rect.height + pad > window.innerHeight) y = Math.max(pad, window.innerHeight - rect.height - pad);
    qeMenu.style.left = \`\${x}px\`;
    qeMenu.style.top = \`\${y}px\`;
  }`,
  'positionQuickEditMobileSheet'
);

engineJs = replaceExact(
  engineJs,
  `    const banner = document.getElementById('toolBanner');
    if (tool === 'link') {
      banner.textContent = '🧶 YARN LINK MODE: Click Source Card → Click Target Card (Esc to exit)';
      banner.classList.add('show');
    } else if (tool === 'orbit') {
      banner.textContent = '🌐 3D ORBIT MODE: Drag anywhere to Pitch & Yaw 3D Camera (Esc to exit)';
      banner.classList.add('show');
    } else {
      banner.classList.remove('show');
    }`,
  `    const banner = document.getElementById('toolBanner');
    if (tool === 'link') {
      banner.innerHTML = '<span>YARN LINK: Tap Source → Tap Target</span><button type="button" class="tb-done" onclick="kpSetToolMode(\\'select\\')">Done</button>';
      banner.classList.add('show');
    } else if (tool === 'orbit') {
      banner.innerHTML = '<span>3D ORBIT: 1-Finger Drag to Pitch &amp; Yaw</span><button type="button" class="tb-done" onclick="kpSetToolMode(\\'select\\')">Done</button>';
      banner.classList.add('show');
    } else {
      banner.classList.remove('show');
    }
    window.dispatchEvent(new CustomEvent('kineplot-tool-changed', { detail: { tool } }));`,
  'setToolMobileBanner'
);

engineJs = replaceExact(
  engineJs,
  "document.getElementById('toggleEditModeBtn').textContent = isCam ? '🎥 Camera View' : '🗺️ Board Overview';",
  "const _teb = document.getElementById('toggleEditModeBtn'); if (_teb) _teb.textContent = isCam ? 'Cam View' : 'Free View';",
  'compactToggleEditModeLabel'
);

engineJs = replaceExact(
  engineJs,
  "function renderInspector() {",
  "function renderInspector() { if (window.__KP_ON_INSPECTOR) window.__KP_ON_INSPECTOR();",
  'renderInspectorSyncHook'
);
engineJs = replaceExact(
  engineJs,
  "function renderLayers() {",
  "function renderLayers() { if (window.__KP_ON_LAYERS) window.__KP_ON_LAYERS();",
  'renderLayersSyncHook'
);
engineJs = replaceExact(
  engineJs,
  "function syncInspectorAnimatedValues() {",
  "function syncInspectorAnimatedValues() { if (window.__KP_ON_ANIM_SYNC) window.__KP_ON_ANIM_SYNC();",
  'syncInspectorAnimHook'
);

engineJs = replaceExact(
  engineJs,
  `      mLbl.ondblclick = () => {
        const nn = prompt('Rename Music Layer:', tr.name);
        if (nn && nn.trim()) { pushHistory(); tr.name = nn.trim().slice(0, 24); refreshAllUI(); }
      };`,
  `      mLbl.ondblclick = async () => {
        const nn = window.__KP_PROMPT ? await window.__KP_PROMPT('Rename Music Layer', tr.name) : null;
        if (nn && nn.trim()) { pushHistory(); tr.name = nn.trim().slice(0, 24); refreshAllUI(); }
      };`,
  'musicTrackMaterialRename'
);

// 6B. V4 Timeline Marker Rename/Color/Delete via Material Dialog (Zero native prompt()) + Mobile Double-Tap
engineJs = replaceExact(
  engineJs,
  `      flag.oncontextmenu = (ev) => {
        ev.preventDefault();
        ev.stopPropagation();
        const action = prompt(
          \`Marker "\${mk.label}" @ \${(mk.time || 0).toFixed(2)}s\\n• Type a new name to rename\\n• Type "color" to cycle color\\n• Type "del" (or empty) to delete:\`,
          mk.label
        );
        if (action === null) return;
        const trimmed = action.trim();
        pushHistory();
        if (!trimmed || trimmed.toLowerCase() === 'del' || trimmed.toLowerCase() === 'delete') {
          state.markers = state.markers.filter(x => x.id !== mk.id);
          showToast('Deleted marker');
        } else if (trimmed.toLowerCase() === 'color') {
          const ci = (MARKER_COLORS.indexOf(mk.color) + 1) % MARKER_COLORS.length;
          mk.color = MARKER_COLORS[ci];
        } else {
          mk.label = trimmed.slice(0, 28);
        }
        renderTimeline();
        scheduleAutoSave();
      };`,
  `      const editMarkerDialog = async (ev) => {
        ev.preventDefault();
        ev.stopPropagation();
        const action = window.__KP_PROMPT
          ? await window.__KP_PROMPT(\`Marker @ \${(mk.time || 0).toFixed(2)}s (rename / "color" / "del")\`, mk.label)
          : null;
        if (action === null) return;
        const trimmed = action.trim();
        pushHistory();
        if (!trimmed || trimmed.toLowerCase() === 'del' || trimmed.toLowerCase() === 'delete') {
          state.markers = state.markers.filter(x => x.id !== mk.id);
          showToast('Deleted marker');
        } else if (trimmed.toLowerCase() === 'color') {
          const ci = (MARKER_COLORS.indexOf(mk.color) + 1) % MARKER_COLORS.length;
          mk.color = MARKER_COLORS[ci];
        } else {
          mk.label = trimmed.slice(0, 28);
        }
        renderTimeline();
        scheduleAutoSave();
      };
      flag.oncontextmenu = editMarkerDialog;
      flag.ondblclick = editMarkerDialog;`,
  'timelineMarkerMaterialDialog'
);

// 6C. Guard desktop-only Shortcuts modal buttons so mobile boot never throws
engineJs = replaceExact(
  engineJs,
  `  document.getElementById('shortcutsHelpBtn').onclick = openScModal;
  document.getElementById('closeShortcutsBtn').onclick = closeScModal;
  document.getElementById('okShortcutsBtn').onclick = closeScModal;`,
  `  const _scOpen = document.getElementById('shortcutsHelpBtn'); if (_scOpen) _scOpen.onclick = openScModal;
  const _scClose = document.getElementById('closeShortcutsBtn'); if (_scClose) _scClose.onclick = closeScModal;
  const _scOk = document.getElementById('okShortcutsBtn'); if (_scOk) _scOk.onclick = closeScModal;`,
  'guardDesktopShortcutsModal'
);

// 7. Layout guard + Boot params + Comprehensive window.__KP_ENGINE Handle
engineJs = replaceExact(
  engineJs,
  "function applyLayout(save = true) {",
  "function applyLayout(save = true) { if (window.__KP_MOBILE_SHELL) { requestAnimationFrame(() => resizeStageCanvas()); return; }",
  'applyLayoutMobileGuard'
);

// 8. MOBILE SMOOTHNESS, ZERO-IDLE-HEAT & ANDROID HARDWARE EXPORT ENGINE PATCHES

// 8A. Mobile-tuned 512px procedural surface texture (4x faster init, 4x less GPU RAM)
engineJs = replaceExact(
  engineJs,
  "    const size = 1024;",
  "    const size = window.__KP_MOBILE_SHELL ? 512 : 1024;",
  'mobileSurfaceTileSize'
);
engineJs = replaceExact(
  engineJs,
  "    const count = key === 'cork' ? 42000 : 18000;",
  "    const count = key === 'cork' ? (window.__KP_MOBILE_SHELL ? 10500 : 42000) : (window.__KP_MOBILE_SHELL ? 4500 : 18000);",
  'mobileSurfaceDensity'
);

// 8B. Mobile-capped DPR preview scaling (prevents 3x/4x Android displays from over-rendering)
engineJs = replaceExact(
  engineJs,
  `  function getPreviewScaleFactor() {
    const q = state.previewQuality || 'auto';
    if (q === 'smooth') return 0.62;
    if (q === 'original') return Math.min(window.devicePixelRatio || 1, 2);
    // Auto: balanced 1.0x when idle/fast, 0.72x when actively playing heavy scenes
    return (state.autoDownshift && state.playing) ? 0.72 : 1.0;
  }`,
  `  function getPreviewScaleFactor() {
    const q = state.previewQuality || 'auto';
    if (q === 'smooth') return 0.62;
    if (q === 'original') return Math.min(window.devicePixelRatio || 1, window.__KP_MOBILE_SHELL ? 1.5 : 2);
    if (window.__KP_MOBILE_SHELL) {
      if (state.autoDownshift && state.playing) return 0.68;
      return state.playing ? 0.85 : 1.0;
    }
    return (state.autoDownshift && state.playing) ? 0.72 : 1.0;
  }`,
  'mobilePreviewDprCap'
);

// 8C. Enable LRU Static Card Offscreen Caching during LIVE preview & playback too (huge FPS boost, safe mobile RAM cap)
engineJs = replaceExact(
  engineJs,
  `    const _canCacheStatic = state.exporting && !isSelected && !_hasSizeKfs && extraShadow < 0.5 && (
      ['photo', 'image', 'suspect', 'newspaper', 'sticky', 'stamp'].includes(el.type) ||
      (el.type === 'dossier' && time >= (el.startTime || 0) + 1.65)
    );
    let _cacheOrigCtx = null, _cacheOrigAlpha = alpha, _cacheKey = '', _cachePad = 56, _cacheDpr = 2, _cacheHit = null;`,
  `    const _canCacheStatic = (state.exporting || window.__KP_MOBILE_SHELL) && !isSelected && !_hasSizeKfs && extraShadow < 0.5 && (
      ['photo', 'image', 'suspect', 'newspaper', 'sticky', 'stamp'].includes(el.type) ||
      (el.type === 'dossier' && time >= (el.startTime || 0) + 1.65)
    );
    let _cacheOrigCtx = null, _cacheOrigAlpha = alpha, _cacheKey = '', _cachePad = 56, _cacheDpr = state.exporting ? (window.__KP_MOBILE_SHELL ? 1.0 : 2) : 1.15, _cacheHit = null;`,
  'liveStaticCardCaching'
);

engineJs = replaceExact(
  engineJs,
  "        if (window.__DBS_CARD_CACHE__.size > 160) window.__DBS_CARD_CACHE__.clear();",
  `        const _maxCards = window.__KP_MOBILE_SHELL ? (state.exporting ? (w >= 3840 ? 4 : (w >= 2560 ? 8 : 12)) : 28) : 140;
        if (window.__DBS_CARD_CACHE__.size >= _maxCards) {
          for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
          window.__DBS_CARD_CACHE__.clear();
        }`,
  'mobileCardCacheGpuLimit'
);

// 8D. Wake renderer automatically when any uploaded/cached image finishes decoding
engineJs = replaceExact(
  engineJs,
  `    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.src = src;
    imageCache.set(src, img);`,
  `    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => { if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(); };
    img.src = src;
    imageCache.set(src, img);`,
  'imageLoadWakeRender'
);

// 8E. Cached offscreen Vignette (eliminates per-frame full-screen radial gradient allocation)
engineJs = replaceExact(
  engineJs,
  `    if (state.board.vignette > 0 && state.board.surface !== 'transparent' && state.board.surface !== 'chroma') {
      const vg = ctx.createRadialGradient(W/2, H/2, Math.min(W, H) * 0.34, W/2, H/2, Math.max(W, H) * 0.72);
      vg.addColorStop(0, 'rgba(0,0,0,0)');
      vg.addColorStop(1, \`rgba(0,0,0,\${state.board.vignette * 0.85})\`);
      ctx.fillStyle = vg;
      ctx.fillRect(0, 0, W, H);
    }`,
  `    if (state.board.vignette > 0 && state.board.surface !== 'transparent' && state.board.surface !== 'chroma') {
      const _vk = state.board.vignette.toFixed(2);
      if (!window.__KP_VIG_CACHE__ || window.__KP_VIG_CACHE__.k !== _vk) {
        const vc = window.__KP_VIG_CACHE__ ? window.__KP_VIG_CACHE__.c : document.createElement('canvas');
        vc.width = 512; vc.height = 512;
        const vctx = vc.getContext('2d');
        vctx.clearRect(0, 0, 512, 512);
        const vg = vctx.createRadialGradient(256, 256, 512 * 0.34, 256, 256, 512 * 0.72);
        vg.addColorStop(0, 'rgba(0,0,0,0)');
        vg.addColorStop(1, \`rgba(0,0,0,\${state.board.vignette * 0.85})\`);
        vctx.fillStyle = vg;
        vctx.fillRect(0, 0, 512, 512);
        window.__KP_VIG_CACHE__ = { k: _vk, c: vc };
      }
      ctx.drawImage(window.__KP_VIG_CACHE__.c, 0, 0, W, H);
    }`,
  'cachedVignetteCanvas'
);

// 8F. Cached DOM refs & throttled Inspector sync inside updatePlayheadUI (zero DOM thrash when tray closed)
engineJs = replaceExact(
  engineJs,
  `  function updatePlayheadUI() {
    document.getElementById('playhead').style.left = \`\${state.currentTime * PX_PER_SEC}px\`;
    const fmt = (s) => {
      const m = Math.floor(s / 60);
      const sec = Math.floor(s % 60);
      const cs = Math.floor((s % 1) * 100);
      return \`\${String(m).padStart(2,'0')}:\${String(sec).padStart(2,'0')}.\${String(cs).padStart(2,'0')}\`;
    };
    document.getElementById('timecodeDisplay').textContent = \`\${fmt(state.currentTime)} / \${fmt(state.duration)}\`;
    syncInspectorAnimatedValues();
  }`,
  `  let _kpPhEl = null, _kpTcEl = null, _kpHudEl = null, _kpTrayEl = null, _kpLastInspSync = 0;
  function updatePlayheadUI() {
    if (!_kpPhEl) _kpPhEl = document.getElementById('playhead');
    if (!_kpTcEl) _kpTcEl = document.getElementById('timecodeDisplay');
    if (_kpPhEl) _kpPhEl.style.left = \`\${state.currentTime * PX_PER_SEC}px\`;
    const fmt = (s) => {
      const m = Math.floor(s / 60);
      const sec = Math.floor(s % 60);
      const cs = Math.floor((s % 1) * 100);
      return \`\${String(m).padStart(2,'0')}:\${String(sec).padStart(2,'0')}.\${String(cs).padStart(2,'0')}\`;
    };
    if (_kpTcEl) _kpTcEl.textContent = fmt(state.currentTime);
    if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER();
    if (!_kpTrayEl) _kpTrayEl = document.getElementById('kpTray');
    const trayOpen = !_kpTrayEl || _kpTrayEl.classList.contains('open');
    if (!trayOpen && window.__KP_MOBILE_SHELL) return;
    const now = performance.now();
    if (state.playing && now - _kpLastInspSync < 100) return;
    _kpLastInspSync = now;
    syncInspectorAnimatedValues();
  }`,
  'throttledUpdatePlayheadUI'
);

// 8G. On-Demand Zero-Idle-Heat Render Loop (0% CPU/GPU when idle or backgrounded!)
engineJs = replaceExact(
  engineJs,
  `  function mainLoop(ts) {
    const rawDt = (ts - lastFrameTs) / 1000;
    const dt = Math.min(0.1, rawDt);
    lastFrameTs = ts;
    if (state.previewQuality === 'auto' && !state.exporting) {
      if (state.playing) {
        if (rawDt > 0.046) {
          slowFrameStreak++; fastFrameStreak = 0;
          if (slowFrameStreak >= 4 && !state.autoDownshift) {
            state.autoDownshift = true;
            resizeStageCanvas();
          }
        } else if (rawDt < 0.028) {
          fastFrameStreak++; slowFrameStreak = 0;
          if (fastFrameStreak >= 25 && state.autoDownshift) {
            state.autoDownshift = false;
            resizeStageCanvas();
          }
        }
      } else if (state.autoDownshift) {
        state.autoDownshift = false;
        slowFrameStreak = 0; fastFrameStreak = 0;
        resizeStageCanvas();
      }
    }

    if (state.playing && !state.exporting) {
      const prevT = state.currentTime;
      state.currentTime += dt;
      if (state.currentTime >= state.duration) {
        if (state.loop) {
          state.currentTime = 0;
          VOAudio.syncPlay(0);
        } else {
          state.currentTime = state.duration;
          state.playing = false;
          VOAudio.stopAll();
          document.getElementById('playBtn').textContent = '▶ Play';
        }
      } else {
        triggerCrossedSFX(prevT, state.currentTime);
      }
      updatePlayheadUI();
    }

    if (state.exporting) {
      requestAnimationFrame(mainLoop);
      return;
    }
    syncVideosToTime(state.currentTime, state.playing);
    const cam = getActiveCamera();
    const is3d = isScene3DActive(cam);
    document.getElementById('hudCamStats').textContent = is3d
      ? \`3D Z:\${Math.round(cam.z != null ? cam.z : 500)} • FOCUS:\${Math.round(cam.focusRange || 800)} • P:\${(cam.pitch || 0).toFixed(0)}° Y:\${(cam.yaw || 0).toFixed(0)}°\`
      : \`2D • ZOOM \${cam.zoom.toFixed(2)}x • \${Math.round(cam.x)},\${Math.round(cam.y)}\`;
    renderFrame(stageCtx, stageCanvas.width, stageCanvas.height, state.currentTime, cam, false);
    requestAnimationFrame(mainLoop);
  }`,
  `  let _kpRafId = 0;
  let _kpInLoop = false;
  let _kpRenderUntil = performance.now() + 900;
  let _kpLastHudTxt = '';
  let _kpLastHudTs = 0;
  function _kpWakeRender(ms = 600) {
    const target = performance.now() + ms;
    if (target > _kpRenderUntil) _kpRenderUntil = target;
    if (!_kpRafId && !_kpInLoop && !document.hidden) {
      lastFrameTs = performance.now();
      _kpRafId = requestAnimationFrame(mainLoop);
    }
  }
  window.__KP_WAKE_RENDER = _kpWakeRender;
  const _isUiScrollTarget = (t) => Boolean(t && t.closest && t.closest('.kp-tray-body, #layerList, #inspectorBody, .modal, .kp-picker-list, .qe-panel'));
  ['touchstart','touchmove','touchend','mousemove','wheel'].forEach(evName => {
    window.addEventListener(evName, (ev) => {
      if (_isUiScrollTarget(ev.target)) return;
      _kpWakeRender(500);
    }, { passive: true, capture: true });
  });
  ['mousedown','mouseup','click','input','change','keydown','resize'].forEach(evName => {
    window.addEventListener(evName, () => _kpWakeRender(550), { passive: true, capture: true });
  });
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) _kpWakeRender(700);
  });

  function mainLoop(ts) {
    _kpRafId = 0;
    if (document.hidden) return;
    _kpInLoop = true;
    try {
    const rawDt = (ts - lastFrameTs) / 1000;
    const dt = Math.min(0.1, Math.max(0, rawDt));
    lastFrameTs = ts;

    if (state.exporting) return;

    if (state.previewQuality === 'auto') {
      if (state.playing) {
        if (rawDt > 0.044) {
          slowFrameStreak++; fastFrameStreak = 0;
          if (slowFrameStreak >= 4 && !state.autoDownshift) {
            state.autoDownshift = true;
            resizeStageCanvas();
          }
        } else if (rawDt < 0.026) {
          fastFrameStreak++; slowFrameStreak = 0;
          if (fastFrameStreak >= 25 && state.autoDownshift) {
            state.autoDownshift = false;
            resizeStageCanvas();
          }
        }
      } else if (state.autoDownshift) {
        state.autoDownshift = false;
        slowFrameStreak = 0; fastFrameStreak = 0;
        resizeStageCanvas();
      }
    }

    if (state.playing) {
      const prevT = state.currentTime;
      state.currentTime += dt;
      if (state.currentTime >= state.duration) {
        if (state.loop) {
          state.currentTime = 0;
          VOAudio.syncPlay(0);
        } else {
          state.currentTime = state.duration;
          state.playing = false;
          VOAudio.stopAll();
          document.getElementById('playBtn').textContent = '▶ Play';
        }
      } else {
        triggerCrossedSFX(prevT, state.currentTime);
      }
      updatePlayheadUI();
    }

    const activeNeed = state.playing || !!drag || !!videoScrubPreview || ts < _kpRenderUntil;
    if (!activeNeed) return;

    syncVideosToTime(state.currentTime, state.playing);
    const cam = getActiveCamera();
    const is3d = isScene3DActive(cam);
    if (ts - _kpLastHudTs > 90 || !state.playing) {
      _kpLastHudTs = ts;
      const hudTxt = is3d
        ? \`3D Z:\${Math.round(cam.z != null ? cam.z : 500)} • FOCUS:\${Math.round(cam.focusRange || 800)} • P:\${(cam.pitch || 0).toFixed(0)}° Y:\${(cam.yaw || 0).toFixed(0)}°\`
        : \`2D • ZOOM \${cam.zoom.toFixed(2)}x • \${Math.round(cam.x)},\${Math.round(cam.y)}\`;
      if (hudTxt !== _kpLastHudTxt) {
        _kpLastHudTxt = hudTxt;
        if (!_kpHudEl) _kpHudEl = document.getElementById('hudCamStats');
        if (_kpHudEl) _kpHudEl.textContent = hudTxt;
      }
    }
    renderFrame(stageCtx, stageCanvas.width, stageCanvas.height, state.currentTime, cam, false);
    } finally {
      _kpInLoop = false;
    }
    if (!state.exporting && (state.playing || !!drag || !!videoScrubPreview || performance.now() < _kpRenderUntil)) {
      _kpRafId = requestAnimationFrame(mainLoop);
    }
  }`,
  'zeroIdleHeatMainLoop'
);

// Clean up GPU canvases & wake renderer after MediaRecorder fallback stops too
engineJs = replaceExact(
  engineJs,
  `      VOAudio.stopAll();
      state.exporting = false;
      state.exportRenderMode = null;
      activeRecorder = null;
      document.getElementById('startRenderBtn').disabled = false;`,
  `      VOAudio.stopAll();
      try { expCanvas.width = 0; expCanvas.height = 0; } catch (_) {}
      if (window.__DBS_CARD_CACHE__) {
        for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
        window.__DBS_CARD_CACHE__.clear();
      }
      restoreMediaAfterExport();
      state.exporting = false;
      state.exportRenderMode = null;
      activeRecorder = null;
      document.getElementById('startRenderBtn').disabled = false;
      if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(750);`,
  'mediaRecorderGpuCleanup'
);

// Strict Device Hardware Max Resolution Clamp inside getExportDims (prevents 4K hangs/OOM!)
engineJs = replaceExact(
  engineJs,
  "    const base = parseInt(resOverride || state.resHeight, 10) || 1080;",
  "    const _maxDevRes = (window.__KP_DEVICE_PROFILE && window.__KP_DEVICE_PROFILE.maxExportRes) ? window.__KP_DEVICE_PROFILE.maxExportRes : 2160;\n    const base = Math.min(_maxDevRes, parseInt(resOverride || state.resHeight, 10) || 1080);",
  'strictMaxExportResClamp'
);

// Non-blocking Background 4K Image Auto-Optimizer hook inside handleImageFileUpload
engineJs = replaceExact(
  engineJs,
  `      state.elements.push(el);
      selectSingleItem('element', el.id);
      refreshAllUI();
    };
    reader.readAsDataURL(file);`,
  `      state.elements.push(el);
      selectSingleItem('element', el.id);
      refreshAllUI();
      if (window.__KP_OPTIMIZE_IMAGE_BG) window.__KP_OPTIMIZE_IMAGE_BG(el, reader.result, file.name);
    };
    reader.readAsDataURL(file);`,
  'bgOptimizeUploadedPhoto'
);

engineJs = replaceExact(
  engineJs,
  `        if (el && (el.type === 'photo' || el.type === 'suspect' || el.type === 'image')) {
          el.photoSrc = reader.result;
          refreshAllUI();
          return;
        }`,
  `        if (el && (el.type === 'photo' || el.type === 'suspect' || el.type === 'image')) {
          el.photoSrc = reader.result;
          refreshAllUI();
          if (window.__KP_OPTIMIZE_IMAGE_BG) window.__KP_OPTIMIZE_IMAGE_BG(el, reader.result, file.name);
          return;
        }`,
  'bgOptimizeAttachedPhoto'
);

// Non-blocking Background 4K Video Proxy Auto-Optimizer hook inside handleVideoFileUpload
engineJs = replaceExact(
  engineJs,
  `      const targetEl = state.elements.find(e => e.type === 'video' && e.videoKey === vKey);
      if (targetEl && entry.duration > 0 && !(attachToSelected && Number.isFinite(targetEl.clipDuration) && targetEl.clipDuration > 0)) {
        targetEl.clipDuration = +Math.min(MAX_TIMELINE_SEC, Math.max(0.5, entry.duration)).toFixed(2);
        ensureDurationCovers((targetEl.startTime || 0) + targetEl.clipDuration);
        renderTimeline();
      }
      renderInspector();`,
  `      const targetEl = state.elements.find(e => e.type === 'video' && e.videoKey === vKey);
      if (targetEl && entry.duration > 0 && !(attachToSelected && Number.isFinite(targetEl.clipDuration) && targetEl.clipDuration > 0)) {
        targetEl.clipDuration = +Math.min(MAX_TIMELINE_SEC, Math.max(0.5, entry.duration)).toFixed(2);
        ensureDurationCovers((targetEl.startTime || 0) + targetEl.clipDuration);
        renderTimeline();
      }
      renderInspector();
      if (targetEl && window.__KP_OPTIMIZE_VIDEO_BG) {
        window.__KP_OPTIMIZE_VIDEO_BG(targetEl, vKey, v, entry, file);
      }`,
  'bgOptimizeUploadedVideo'
);


// === V4.2 PATCHES: DEEP ZOOM (25x), PIXEL-EXACT YARN ATTACHMENT, DUAL-TIER PROXY/EXPORT ===

// 3A. Raise engine camera zoom limits to 25x (0.05..25)
engineJs = replaceExact(
  engineJs,
  "      state.editCam.zoom = Math.max(0.08, Math.min(5, state.editCam.zoom * factor));\r\n    } else {\r\n      const cur = getCameraAt(state.currentTime, false);\r\n      const nz = Math.max(0.1, Math.min(5, cur.zoom * factor));",
  "      state.editCam.zoom = Math.max(0.05, Math.min(25, state.editCam.zoom * factor));\n    } else {\n      const cur = getCameraAt(state.currentTime, false);\n      const nz = Math.max(0.05, Math.min(25, cur.zoom * factor));",
  'engineWheelZoomMax25'
);

engineJs = replaceExact(
  engineJs,
  "      zoom: +Math.max(0.1, Math.min(5, pick('zoom', 1))).toFixed(2),",
  "      zoom: +Math.max(0.05, Math.min(25, pick('zoom', 1))).toFixed(2),",
  'camKfZoomMax25'
);

engineJs = replaceExact(
  engineJs,
  "          if (k === 'zoom') kf[k] = +Math.max(0.1, Math.min(5, nv)).toFixed(2);",
  "          if (k === 'zoom') kf[k] = +Math.max(0.05, Math.min(25, nv)).toFixed(2);",
  'camKfDeltaZoomMax25'
);

engineJs = replaceExact(
  engineJs,
  '<div class="field"><label>Zoom <input type="number" class="insp-num" id="c_zoomN" min="0.1" max="5" step="0.05" value="${cam.zoom.toFixed(2)}"/></label><input type="range" id="c_zoom" min="0.1" max="5" step="0.05" value="${cam.zoom}"/></div>',
  '<div class="field"><label>Zoom <input type="number" class="insp-num" id="c_zoomN" min="0.05" max="25" step="0.05" value="${cam.zoom.toFixed(2)}"/></label><input type="range" id="c_zoom" min="0.05" max="25" step="0.05" value="${cam.zoom}"/></div>',
  'camInspectorZoomMax25'
);

// 3B. Pixel-Exact Element Local Point Projection (mirrors drawElement 1:1 in 2D & 3D for yarn + smart connectors)
engineJs = replaceExact(
  engineJs,
  "  function getPinPoint(el, time = state.currentTime, cam = null) {\r\n    const pose = getElementPoseAt(el, time);\r\n    const rad = (pose.rot || 0) * Math.PI / 180;\r\n    const sc = pose.scale != null ? pose.scale : 1;\r\n    const curH = pose.h || el.h;\r\n    let localY = (-curH / 2 + 14) * sc;\r\n    if (el.pinType && el.pinType.startsWith('tape')) {\r\n      localY = (-curH / 2 + 3) * sc;\r\n    } else if (el.pinType === 'none') {\r\n      localY = (el.type === 'stamp' || el.type === 'marker') ? 0 : ((-curH / 2 + 10) * sc);\r\n    }\r\n    const wx = pose.x - localY * Math.sin(rad);\r\n    const wy = pose.y + localY * Math.cos(rad);\r\n    const wz = pose.z || 0;\r\n    if (cam && isScene3DActive(cam)) {\r\n      const p = project3DToCamWorld(wx, wy, wz, cam);\r\n      return { x: p.x, y: p.y };\r\n    }\r\n    return { x: wx, y: wy };\r\n  }",
  `  function projectElementLocalPoint(el, lx, ly, time = state.currentTime, cam = null) {
    const pose = getElementPoseAt(el, time);
    const activeCam = cam || getActiveCamera();
    const use3D = !!(activeCam && isScene3DActive(activeCam));
    let drawX = pose.x, drawY = pose.y;
    let scaleX = pose.scale != null ? pose.scale : 1;
    let scaleY = scaleX;
    let skewXDeg = pose.skewX || 0;
    let p3Scale = 1, clipped = false, rangeFade = 1, rangeBlur = 0;
    const netPitch = (pose.rotX || 0) + (pose.tiltY || 0) - (use3D ? (activeCam.pitch || 0) : 0);
    const netYaw = (pose.rotY || 0) - (use3D ? (activeCam.yaw || 0) : 0);

    if (use3D) {
      const cullByFocus = state.viewMode === 'camera' || state.exporting;
      const p3 = project3DToCamWorld(drawX, drawY, pose.z || 0, activeCam, cullByFocus);
      drawX = p3.x; drawY = p3.y; p3Scale = p3.scale;
      clipped = p3.clipped; rangeFade = p3.rangeFade; rangeBlur = p3.rangeBlur;
      scaleX *= p3.scale; scaleY *= p3.scale;
    }
    if (el.type !== 'shape3d') {
      if (Math.abs(netYaw) > 0.1) {
        scaleX *= Math.max(0.06, Math.abs(Math.cos((netYaw * Math.PI) / 180)));
        skewXDeg += Math.sin((netYaw * Math.PI) / 180) * 6;
      }
      if (Math.abs(netPitch) > 0.1) {
        scaleY *= Math.max(0.06, Math.abs(Math.cos((netPitch * Math.PI) / 180)));
      }
    }
    const skewTan = Math.abs(skewXDeg) > 0.1 ? Math.tan((skewXDeg * Math.PI) / 180) : 0;
    const sx = lx * scaleX + ly * skewTan * scaleY;
    const sy = ly * scaleY;
    const rad = (pose.rot || 0) * Math.PI / 180;
    return {
      x: drawX + sx * Math.cos(rad) - sy * Math.sin(rad),
      y: drawY + sx * Math.sin(rad) + sy * Math.cos(rad),
      scale: p3Scale,
      pinScale: Math.max(0.15, (pose.scale != null ? pose.scale : 1) * p3Scale),
      clipped,
      rangeFade,
      rangeBlur
    };
  }

  function getPinPoint(el, time = state.currentTime, cam = null) {
    const pose = getElementPoseAt(el, time);
    const curH = Math.max(30, Math.round(pose.h || el.h));
    let localY = -curH / 2 + 14;
    if (el.pinType && el.pinType.startsWith('tape')) {
      localY = -curH / 2 + 3;
    } else if (el.pinType === 'none') {
      localY = (el.type === 'stamp' || el.type === 'marker' || el.type === 'shape3d') ? 0 : (-curH / 2 + 10);
    }
    return projectElementLocalPoint(el, 0, localY, time, cam);
  }`,
  'exactProjectElementLocalPoint'
);

// 3C. Update drawConnection to anchor p0 and p2 directly to getPinPoint (0.0px drift on resize/3D!)
engineJs = replaceExact(
  engineJs,
  "    const get3DPinWorld = (el) => {\r\n      const pose = getElementPoseAt(el, time);\r\n      const rad = (pose.rot || 0) * Math.PI / 180;\r\n      const sc = pose.scale != null ? pose.scale : 1;\r\n      const curH = pose.h || el.h;\r\n      let localY = (-curH / 2 + 14) * sc;\r\n      if (el.pinType && el.pinType.startsWith('tape')) localY = (-curH / 2 + 3) * sc;\r\n      else if (el.pinType === 'none') localY = (el.type === 'stamp' || el.type === 'marker' || el.type === 'shape3d') ? 0 : ((-curH / 2 + 10) * sc);\r\n      return {\r\n        x: pose.x - localY * Math.sin(rad),\r\n        y: pose.y + localY * Math.cos(rad),\r\n        z: pose.z || 0\r\n      };\r\n    };\r\n\r\n    const w0 = get3DPinWorld(a);\r\n    const w2 = get3DPinWorld(b);\r\n    const dist3 = Math.hypot(w2.x - w0.x, w2.y - w0.y, w2.z - w0.z);\r\n    const sway = Math.sin(time * 1.8 + dist3 * 0.01) * 4 * conn.sag;\r\n    const w1 = {\r\n      x: (w0.x + w2.x) / 2,\r\n      y: (w0.y + w2.y) / 2 + dist3 * 0.24 * conn.sag + sway,\r\n      z: (w0.z + w2.z) / 2\r\n    };\r\n\r\n    const qPt3D = (u) => {\r\n      const inv = 1 - u;\r\n      const wx = inv*inv*w0.x + 2*inv*u*w1.x + u*u*w2.x;\r\n      const wy = inv*inv*w0.y + 2*inv*u*w1.y + u*u*w2.y;\r\n      const wz = inv*inv*w0.z + 2*inv*u*w1.z + u*u*w2.z;\r\n      if (!use3DConn) return { x: wx, y: wy, scale: 1, clipped: false, rangeFade: 1, rangeBlur: 0 };\r\n      return project3DToCamWorld(wx, wy, wz, cam, cull3DConn);\r\n    };\r\n\r\n    // In 3D mode, check that at least part of the yarn is visible in front of the camera & focus range\r\n    let connAlpha = 1;\r\n    let connScale = 1;\r\n    if (use3DConn) {\r\n      let visCount = 0, sumAlpha = 0, sumScale = 0;\r\n      for (let i = 0; i <= 16; i++) {\r\n        const sp = qPt3D((i / 16) * prog);\r\n        if (!sp.clipped && sp.rangeFade > 0.01) {\r\n          visCount++; sumAlpha += sp.rangeFade; sumScale += sp.scale;\r\n        }\r\n      }\r\n      if (visCount === 0) return;\r\n      connAlpha = Math.max(0.08, Math.min(1, sumAlpha / visCount));\r\n      connScale = Math.max(0.25, Math.min(3.5, sumScale / visCount));\r\n    }\r\n\r\n    const p0 = qPt3D(0);\r\n    const p2 = qPt3D(1);\r\n    const dist = Math.hypot(p2.x - p0.x, p2.y - p0.y);\r\n    const qPt = (u) => qPt3D(u);",
  `    const p0 = getPinPoint(a, time, cam);
    const p2 = getPinPoint(b, time, cam);
    if (use3DConn && p0.clipped && p2.clipped) return;
    if (use3DConn && p0.rangeFade <= 0.01 && p2.rangeFade <= 0.01) return;

    const dist = Math.hypot(p2.x - p0.x, p2.y - p0.y);
    const sway = Math.sin(time * 1.8 + dist * 0.01) * 4 * conn.sag;
    const p1 = {
      x: (p0.x + p2.x) / 2,
      y: (p0.y + p2.y) / 2 + dist * 0.24 * conn.sag + sway
    };

    const connAlpha = use3DConn ? Math.max(0.08, Math.min(1, ((p0.rangeFade || 1) + (p2.rangeFade || 1)) * 0.5)) : 1;
    const connScale = use3DConn ? Math.max(0.25, Math.min(3.5, ((p0.scale || 1) + (p2.scale || 1)) * 0.5)) : 1;

    const qPt = (u) => {
      const inv = 1 - u;
      return {
        x: inv * inv * p0.x + 2 * inv * u * p1.x + u * u * p2.x,
        y: inv * inv * p0.y + 2 * inv * u * p1.y + u * u * p2.y,
        scale: connScale,
        clipped: false,
        rangeFade: connAlpha,
        rangeBlur: 0
      };
    };`,
  'drawConnectionExactPins'
);

engineJs = replaceExact(
  engineJs,
  "    if (a.pinType === 'pushpin' && !p0.clipped) drawPushpin(ctx, p0.x, p0.y, a.pinColor || '#e63946');\r\n    if (b.pinType === 'pushpin' && prog >= 0.96 && !p2.clipped) drawPushpin(ctx, p2.x, p2.y, b.pinColor || '#e63946');",
  `    if (a.pinType === 'pushpin' && !p0.clipped) {
      ctx.save(); ctx.translate(p0.x, p0.y); ctx.scale(p0.pinScale || 1, p0.pinScale || 1);
      drawPushpin(ctx, 0, 0, a.pinColor || '#e63946'); ctx.restore();
    }
    if (b.pinType === 'pushpin' && prog >= 0.96 && !p2.clipped) {
      ctx.save(); ctx.translate(p2.x, p2.y); ctx.scale(p2.pinScale || 1, p2.pinScale || 1);
      drawPushpin(ctx, 0, 0, b.pinColor || '#e63946'); ctx.restore();
    }`,
  'drawConnectionScaledPushpin'
);

// 3D. Update Smart Connector endpoints (getConnectorWorldEndpoints) to use projectElementLocalPoint
engineJs = replaceExact(
  engineJs,
  "    const resolveAttach = (att) => {\r\n      if (!att || !att.elId) return null;\r\n      const target = state.elements.find(e => e.id === att.elId && e.visible !== false);\r\n      if (!target) return null;\r\n      const tPose = getElementPoseAt(target, time);\r\n      const rad = (tPose.rot || 0) * Math.PI / 180;\r\n      const sc = tPose.scale != null ? tPose.scale : 1;\r\n      const lx = (att.rx || 0) * (tPose.w || target.w) * sc;\r\n      const ly = (att.ry || 0) * (tPose.h || target.h) * sc;\r\n      return {\r\n        x: tPose.x + lx * Math.cos(rad) - ly * Math.sin(rad),\r\n        y: tPose.y + lx * Math.sin(rad) + ly * Math.cos(rad),\r\n        z: tPose.z || 0\r\n      };\r\n    };\r\n    const rA = resolveAttach(el.attachA);\r\n    const rB = resolveAttach(el.attachB);\r\n    if (rA) pA = rA;\r\n    if (rB) pB = rB;\r\n    if (cam && isScene3DActive(cam)) {\r\n      const cull = state.viewMode === 'camera' || state.exporting;\r\n      const pa3 = project3DToCamWorld(pA.x, pA.y, pA.z || 0, cam, cull);\r\n      const pb3 = project3DToCamWorld(pB.x, pB.y, pB.z || 0, cam, cull);\r\n      pA = { x: pa3.x, y: pa3.y, z: pA.z, clipped: pa3.clipped };\r\n      pB = { x: pb3.x, y: pb3.y, z: pB.z, clipped: pb3.clipped };\r\n    }",
  `    const resolveAttach = (att) => {
      if (!att || !att.elId) return null;
      const target = state.elements.find(e => e.id === att.elId && e.visible !== false);
      if (!target) return null;
      const tPose = getElementPoseAt(target, time);
      const tw = Math.max(40, Math.round(tPose.w || target.w));
      const th = Math.max(30, Math.round(tPose.h || target.h));
      const pt = projectElementLocalPoint(target, (att.rx || 0) * tw, (att.ry || 0) * th, time, cam);
      return { x: pt.x, y: pt.y, z: tPose.z || 0, clipped: pt.clipped, _projected: true };
    };
    const rA = resolveAttach(el.attachA);
    const rB = resolveAttach(el.attachB);
    if (rA) pA = rA;
    if (rB) pB = rB;
    if (cam && isScene3DActive(cam)) {
      const cull = state.viewMode === 'camera' || state.exporting;
      if (!pA._projected) {
        const pa3 = project3DToCamWorld(pA.x, pA.y, pA.z || 0, cam, cull);
        pA = { x: pa3.x, y: pa3.y, z: pA.z, clipped: pa3.clipped };
      }
      if (!pB._projected) {
        const pb3 = project3DToCamWorld(pB.x, pB.y, pB.z || 0, cam, cull);
        pB = { x: pb3.x, y: pb3.y, z: pB.z, clipped: pb3.clipped };
      }
    }`,
  'smartConnectorExactAttach'
);

// 3E. Dual-Tier Proxy Editing vs Best-Quality Phone Export (Images & Videos)
engineJs = replaceExact(
  engineJs,
  "  async function prepareMediaForExport() {\r\n    // 1. Ensure all photo images are fully decoded before frame 0\r\n    const imgTasks = [];\r\n    for (const el of state.elements) {\r\n      if (!el.photoSrc) continue;\r\n      if (!imageCache.has(el.photoSrc)) getLoadedImage(el.photoSrc);\r\n      const img = imageCache.get(el.photoSrc);",
  `  function restoreMediaAfterExport() {
    for (const el of state.elements) {
      if (el._exportPhotoSrc && el._exportPhotoSrc !== el.photoSrc) {
        imageCache.delete(el._exportPhotoSrc);
      }
    }
    for (const [, entry] of videoCache.entries()) {
      if (entry && entry.proxyUrl && entry.el && entry.el.src !== entry.proxyUrl) {
        const curT = entry.el.currentTime || 0;
        entry.url = entry.proxyUrl;
        entry.el.src = entry.proxyUrl;
        entry.el.addEventListener('loadedmetadata', () => {
          try { entry.el.currentTime = Math.min(entry.el.duration || curT, curT); } catch (_) {}
        }, { once: true });
      }
    }
  }

  async function prepareMediaForExport() {
    const imgTasks = [];
    for (const el of state.elements) {
      const expSrc = el._exportPhotoSrc || el.photoSrc;
      if (!expSrc) continue;
      if (!imageCache.has(expSrc)) getLoadedImage(expSrc);
      const img = imageCache.get(expSrc);`,
  'prepareExportMasterImages'
);

engineJs = replaceExact(
  engineJs,
  "    // 2. Ensure all video elements have loaded metadata and decoded initial frame (readyState >= 2)\r\n    const vidTasks = [];\r\n    for (const el of state.elements) {\r\n      if (el.type !== 'video' || !el.videoKey) continue;\r\n      const entry = videoCache.get(el.videoKey);\r\n      if (!entry || !entry.el) continue;\r\n      const v = entry.el;",
  `    // 2. Swap video elements to original/export-master URL for best quality render, then decode frame 0
    const vidTasks = [];
    for (const el of state.elements) {
      if (el.type !== 'video' || !el.videoKey) continue;
      const entry = videoCache.get(el.videoKey);
      if (!entry || !entry.el) continue;
      const v = entry.el;
      if (entry.exportUrl && v.src !== entry.exportUrl) {
        entry.url = entry.exportUrl;
        v.src = entry.exportUrl;
      }`,
  'prepareExportMasterVideos'
);

engineJs = replaceExact(
  engineJs,
  "      const _pTag = el.photoSrc ? `${el.photoSrc.length}:${el.photoSrc.slice(-20)}:${getLoadedImage(el.photoSrc) ? 1 : 0}` : '';",
  "      const _activePhotoSrc = (forExport && el._exportPhotoSrc) ? el._exportPhotoSrc : el.photoSrc;\n      const _pTag = _activePhotoSrc ? `${_activePhotoSrc.length}:${_activePhotoSrc.slice(-20)}:${getLoadedImage(_activePhotoSrc) ? 1 : 0}` : '';",
  'cardCachePhotoSrcTier'
);

engineJs = replaceExact(
  engineJs,
  "    } else if (el.type === 'image') {\r\n      const img = getLoadedImage(el.photoSrc);",
  "    } else if (el.type === 'image') {\n      const img = getLoadedImage((forExport && el._exportPhotoSrc) ? el._exportPhotoSrc : el.photoSrc);",
  'drawImagePhotoSrcTier'
);

engineJs = replaceExact(
  engineJs,
  "      const pad = 14, imgH = h - 62;\r\n      const img = getLoadedImage(el.photoSrc);",
  "      const pad = 14, imgH = h - 62;\n      const img = getLoadedImage((forExport && el._exportPhotoSrc) ? el._exportPhotoSrc : el.photoSrc);",
  'drawPhotoPhotoSrcTier'
);

engineJs = replaceExact(
  engineJs,
  "      const img = getLoadedImage(el.photoSrc);\r\n      const px = -hw + 14, py = -hh + 38, pw = w - 28, ph = h * 0.48;",
  "      const img = getLoadedImage((forExport && el._exportPhotoSrc) ? el._exportPhotoSrc : el.photoSrc);\n      const px = -hw + 14, py = -hh + 38, pw = w - 28, ph = h * 0.48;",
  'drawSuspectPhotoSrcTier'
);



engineJs = replaceExact(
  engineJs,
  "  function exportPNG() {\r\n    const { w, h } = getExportDims();\r\n    const c = document.createElement('canvas');\r\n    c.width = w; c.height = h;\r\n    const ctx = c.getContext('2d');\r\n    const prevMode = state.viewMode;\r\n    const prevExporting = state.exporting;\r\n    state.exporting = true;\r\n    state.viewMode = 'camera';\r\n    try {\r\n      const cam = getCameraAt(state.currentTime, false);\r\n      renderFrame(ctx, w, h, state.currentTime, cam, true);\r\n    } finally {\r\n      state.exporting = prevExporting;\r\n      state.viewMode = prevMode;\r\n    }",
  `  async function exportPNG() {
    const { w, h } = getExportDims();
    const c = document.createElement('canvas');
    c.width = w; c.height = h;
    const ctx = c.getContext('2d');
    const prevMode = state.viewMode;
    const prevExporting = state.exporting;
    state.exporting = true;
    state.viewMode = 'camera';
    try {
      await prepareMediaForExport();
      const cam = getCameraAt(state.currentTime, false);
      renderFrame(ctx, w, h, state.currentTime, cam, true);
    } finally {
      restoreMediaAfterExport();
      state.viewMode = prevMode;
      state.exporting = prevExporting;
    }`,
  'exportPNGDualTier'
);


// V4.9 Drag Reliability Patch: protect element center from handle overlap + forgiving mobile hit margin + locked-layer toast
engineJs = replaceExact(
  engineJs,
  "        const _cHit = 24 * _u;\n        if (\n          Math.hypot(Math.abs(_rx) - (_shw + _pad), Math.abs(_ry) - (_shh + _pad)) <= _cHit ||\n          Math.hypot(lx - (hw + 5), ly - (hh + 5)) <= Math.max(24, 24 * _u / Math.max(0.1, sc))\n        ) {\n          const diagSame = (_rx * _ry) >= 0;\n          return { el, part: 'resize', cursor: diagSame ? 'nwse-resize' : 'nesw-resize' };\n        }\n        if (!is2DLocked()) {\n          if (Math.abs(Math.abs(_rx) - (_shw + _pad)) <= 18 * _u && Math.abs(_ry) <= 20 * _u) return { el, part: 'resizeX', cursor: 'ew-resize' };\n          if (Math.abs(Math.abs(_ry) - (_shh + _pad)) <= 18 * _u && Math.abs(_rx) <= 20 * _u) return { el, part: 'resizeY', cursor: 'ns-resize' };\n        }\r\n      }\r\n      if (Math.abs(lx) <= hw && Math.abs(ly) <= hh) return { el, part: 'move' };",
  `        // Always keep inner 45% of element reserved for dragging ('move') even on small/zoomed-out cards!
        const _inCenterSafe = Math.abs(_rx) <= _shw * 0.45 && Math.abs(_ry) <= _shh * 0.45;
        if (!_inCenterSafe) {
          const _cHit = Math.min(24 * _u, Math.max(10 * _u, Math.min(_shw, _shh) * 0.45));
          if (Math.hypot(Math.abs(_rx) - (_shw + _pad), Math.abs(_ry) - (_shh + _pad)) <= _cHit) {
            const diagSame = (_rx * _ry) >= 0;
            return { el, part: 'resize', cursor: diagSame ? 'nwse-resize' : 'nesw-resize' };
          }
          if (!is2DLocked()) {
            const _eHit = Math.min(16 * _u, Math.max(8 * _u, Math.min(_shw, _shh) * 0.35));
            if (Math.abs(Math.abs(_rx) - (_shw + _pad)) <= _eHit && Math.abs(_ry) <= _eHit * 1.15) return { el, part: 'resizeX', cursor: 'ew-resize' };
            if (Math.abs(Math.abs(_ry) - (_shh + _pad)) <= _eHit && Math.abs(_rx) <= _eHit * 1.15) return { el, part: 'resizeY', cursor: 'ns-resize' };
          }
        }
      }
      const _mobMargin = window.__KP_MOBILE_SHELL ? (8 * getStageWorldUnitsPerCssPx(activeCam) / Math.max(0.15, sc)) : 0;
      if (Math.abs(lx) <= hw + _mobMargin && Math.abs(ly) <= hh + _mobMargin) return { el, part: 'move' };`,
  'reliableMobileHitTestDrag'
);

engineJs = replaceExact(
  engineJs,
  "      } else if (!hit.el.locked) {",
  "      } else if (hit.el.locked) {\n        showToast('🔒 Layer is locked — unlock it in Layers to move');\n      } else if (!hit.el.locked) {",
  'lockedLayerMoveHint'
);


// V4.10 Same-Layer Split: split clips stay in the exact same timeline track row & z-order slot!
engineJs = replaceExact(
  engineJs,
  "      partitionElementKeyframesAtSplit(el, rightEl, t);\r\n      el.clipDuration = splitOffset;\r\n      state.elements.push(rightEl);",
  `      if (!el.trackLaneId) el.trackLaneId = 'lane_' + el.id;
      rightEl.trackLaneId = el.trackLaneId;
      partitionElementKeyframesAtSplit(el, rightEl, t);
      el.clipDuration = splitOffset;
      const _origElIdx = state.elements.indexOf(el);
      if (_origElIdx >= 0) state.elements.splice(_origElIdx + 1, 0, rightEl);
      else state.elements.push(rightEl);`,
  'splitElementSameLayer'
);

engineJs = replaceExact(
  engineJs,
  "      c.clipDuration = splitOffset;\r\n      state.connections.push(rightC);",
  `      if (!c.trackLaneId) c.trackLaneId = 'clane_' + c.id;
      rightC.trackLaneId = c.trackLaneId;
      c.clipDuration = splitOffset;
      const _origCIdx = state.connections.indexOf(c);
      if (_origCIdx >= 0) state.connections.splice(_origCIdx + 1, 0, rightC);
      else state.connections.push(rightC);`,
  'splitConnectionSameLayer'
);

engineJs = replaceExact(
  engineJs,
  "    items.forEach(({ kind, item, groupMembers, name, dispIdx, inGroup }) => {",
  "    const laneRowMap = new Map();\n    items.forEach(({ kind, item, groupMembers, name, dispIdx, inGroup }) => {",
  'initTimelineLaneRowMap'
);

engineJs = replaceExact(
  engineJs,
  "      const isSel = isItemSelected(kind, item.id);\r\n      const lbl = document.createElement('div');",
  `      const isSel = isItemSelected(kind, item.id);
      const _laneKey = ((kind === 'element' || kind === 'connection') && item.trackLaneId)
        ? (kind + ':' + (inGroup ? inGroup.id : '') + ':' + item.trackLaneId)
        : null;
      const _existingLane = _laneKey ? laneRowMap.get(_laneKey) : null;
      let lbl = _existingLane ? _existingLane.lbl : null;
      let row = _existingLane ? _existingLane.row : null;
      if (_existingLane) {
        if (isSel && lbl) lbl.classList.add('selected');
      } else {
      lbl = document.createElement('div');`,
  'reuseTimelineLaneRowStart'
);

engineJs = replaceExact(
  engineJs,
  "      const row = document.createElement('div');\r\n      row.className = 'tl-row';\r\n      if (kind === 'element') {\r\n        elLblRefs[dispIdx] = lbl;\r\n        elRowRefs[dispIdx] = row;\r\n      }",
  `      row = document.createElement('div');
      row.className = 'tl-row';
      if (_laneKey) laneRowMap.set(_laneKey, { row, lbl });
      }
      if (kind === 'element') {
        elLblRefs[dispIdx] = lbl;
        elRowRefs[dispIdx] = row;
      }`,
  'reuseTimelineLaneRowEnd'
);

engineJs = replaceExact(
  engineJs,
  "          row.appendChild(kd);\r\n        });\r\n      }\r\n      rows.appendChild(row);",
  `          row.appendChild(kd);
        });
      }
      if (!_existingLane) rows.appendChild(row);`,
  'skipDuplicateLaneAppend'
);

engineJs = replaceExact(
  engineJs,
  "      } else {\r\n        lbl.textContent = name;",
  "      } else {\n        lbl.textContent = kind === 'connection' ? '🧶' : (kind === 'voiceover' ? '🎙' : '⋮⋮');",
  'iconOnlyNonElTrackLabel'
);


// V4.20 Independent Split-Clip Layer Shifting: dragging an individual split clip vertically moves ONLY that clip!
engineJs = replaceExact(
  engineJs,
  "            if (targetDispIdx !== dispIdx && elLblRefs[targetDispIdx] && elRowRefs[targetDispIdx]) {\r\n              const cls = targetDispIdx < dispIdx ? 'drop-above' : 'drop-below';\r\n              elLblRefs[targetDispIdx].classList.add(cls);\r\n              elRowRefs[targetDispIdx].classList.add(cls);\r\n            }\r\n          }\r\n        };\r\n        const onUp = () => {\r\n          window.removeEventListener('mousemove', onMove);\r\n          window.removeEventListener('mouseup', onUp);\r\n          clearDropIndicators();\r\n          if (kind === 'element' && verticalMoved && targetDispIdx !== dispIdx) {\r\n            reorderElementByDisplayIndex(dispIdx, targetDispIdx);\r\n          } else {\r\n            refreshAllUI();\r\n          }\r\n        };",
  `            if (targetDispIdx !== dispIdx && elRowRefs[targetDispIdx] && elRowRefs[targetDispIdx] !== row && elLblRefs[targetDispIdx]) {
              const cls = targetDispIdx < dispIdx ? 'drop-above' : 'drop-below';
              elLblRefs[targetDispIdx].classList.add(cls);
              elRowRefs[targetDispIdx].classList.add(cls);
            }
          }
        };
        const onUp = () => {
          window.removeEventListener('mousemove', onMove);
          window.removeEventListener('mouseup', onUp);
          clearDropIndicators();
          if (kind === 'element' && verticalMoved && targetDispIdx !== dispIdx && elRowRefs[targetDispIdx] !== row) {
            const targetEl = revElements[targetDispIdx];
            if (targetEl) {
              const myStart = item.startTime || 0, myEnd = getElementEndTime(item);
              const targetLane = targetEl.trackLaneId || ('lane_' + targetEl.id);
              const lanePeers = state.elements.filter(e => e.id !== item.id && (e.id === targetEl.id || (e.trackLaneId && e.trackLaneId === targetLane)));
              const overlapsTarget = lanePeers.some(p => {
                const ps = p.startTime || 0, pe = getElementEndTime(p);
                return myStart < pe - 0.05 && myEnd > ps + 0.05;
              });
              if (!overlapsTarget && (targetEl.groupId || null) === (item.groupId || null)) {
                targetEl.trackLaneId = targetLane;
                item.trackLaneId = targetLane;
              } else {
                item.trackLaneId = 'lane_' + item.id + '_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 5);
              }
            } else {
              item.trackLaneId = 'lane_' + item.id + '_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 5);
            }
            reorderElementByDisplayIndex(dispIdx, targetDispIdx);
          } else {
            refreshAllUI();
          }
        };`,
  'independentSplitClipVerticalShift'
);


// V4.22 Same-Layer Zero-Overlap Enforcement (Horizontal Drag + Left/Right Trim)
engineJs = replaceExact(
  engineJs,
  "    const laneRowMap = new Map();\n    items.forEach(({ kind, item, groupMembers, name, dispIdx, inGroup }) => {",
  `    const getSameLanePeers = (k, it) => {
      if (!it || !it.trackLaneId) return [];
      const arr = k === 'element' ? state.elements : (k === 'connection' ? state.connections : []);
      return arr
        .filter(p => p.id !== it.id && p.trackLaneId === it.trackLaneId && (p.groupId || null) === (it.groupId || null))
        .map(p => ({ id: p.id, s: p.startTime || 0, e: getElementEndTime(p) }))
        .sort((a, b) => a.s - b.s);
    };
    const resolveNoOverlapStart = (k, it, wantS, dur) => {
      const peers = getSameLanePeers(k, it);
      if (!peers.length) return +Math.max(0, Math.min(MAX_TIMELINE_SEC - dur, wantS)).toFixed(2);
      const fits = (st) => st >= 0 && st + dur <= MAX_TIMELINE_SEC && !peers.some(p => st < p.e - 0.005 && st + dur > p.s + 0.005);
      const clamped = Math.max(0, Math.min(MAX_TIMELINE_SEC - dur, wantS));
      if (fits(clamped)) return +clamped.toFixed(2);
      const cands = [];
      for (const p of peers) {
        if (fits(p.s - dur)) cands.push(p.s - dur);
        if (fits(p.e)) cands.push(p.e);
      }
      if (fits(0)) cands.push(0);
      if (cands.length) {
        cands.sort((a, b) => Math.abs(a - clamped) - Math.abs(b - clamped));
        return +cands[0].toFixed(2);
      }
      return +(it.startTime || 0).toFixed(2);
    };
    const laneRowMap = new Map();
    items.forEach(({ kind, item, groupMembers, name, dispIdx, inGroup }) => {`,
  'addSameLaneCollisionHelpers'
);

// Clamp Left Trim (hLeft) so it cannot cross previous peer's end on the same layer
engineJs = replaceExact(
  engineJs,
  "            const snappedS = snapTimelineTime(origStart + dt, m, item.id);\r\n            dt = Math.max(isVid ? -origOff : -origStart, Math.min(origEnd - origStart - 0.2, snappedS - origStart));",
  `            const snappedS = snapTimelineTime(origStart + dt, m, item.id);
            const _prevPeers = getSameLanePeers(kind, item).filter(p => p.e <= origStart + 0.05);
            const _minLaneS = _prevPeers.length ? _prevPeers[_prevPeers.length - 1].e : 0;
            const _minDt = Math.max(isVid ? -origOff : -origStart, _minLaneS - origStart);
            dt = Math.max(_minDt, Math.min(origEnd - origStart - 0.2, snappedS - origStart));`,
  'clampLeftTrimNoOverlap'
);

// Clamp Right Trim (hRight) so it cannot cross next peer's start on the same layer
engineJs = replaceExact(
  engineJs,
  "            const rawEnd = Math.max(sT + 0.2, Math.min(MAX_TIMELINE_SEC, sT + origDur + dt));\r\n            const snappedEnd = snapTimelineTime(rawEnd, m, item.id);\r\n            item.clipDuration = +Math.max(0.2, snappedEnd - sT).toFixed(2);",
  `            const _nextPeers = getSameLanePeers(kind, item).filter(p => p.s >= sT + 0.15);
            const _maxLaneE = _nextPeers.length ? _nextPeers[0].s : MAX_TIMELINE_SEC;
            const rawEnd = Math.max(sT + 0.2, Math.min(_maxLaneE, sT + origDur + dt));
            const snappedEnd = Math.min(_maxLaneE, snapTimelineTime(rawEnd, m, item.id));
            item.clipDuration = +Math.max(0.2, snappedEnd - sT).toFixed(2);`,
  'clampRightTrimNoOverlap'
);

// Clamp Horizontal Bar Drag on the same layer (only when not dragging vertically onto another row!)
engineJs = replaceExact(
  engineJs,
  "            const rawBarT = Math.max(0, Math.min(MAX_TIMELINE_SEC - 0.3, origT + dt));\r\n            item.startTime = snapTimelineTime(rawBarT, m, item.id);",
  `            const rawBarT = Math.max(0, Math.min(MAX_TIMELINE_SEC - 0.3, origT + dt));
            const snappedBarT = snapTimelineTime(rawBarT, m, item.id);
            const barDur = isBoardItem ? Math.max(0.2, getElementEndTime(item) - (item.startTime || 0)) : (item.duration || 1);
            item.startTime = (isBoardItem && !verticalMoved)
              ? resolveNoOverlapStart(kind, item, snappedBarT, barDur)
              : snappedBarT;`,
  'clampHorizontalDragNoOverlap'
);


// V4.23A. Zero-Hang Video Element Seek for Android Export (fixes 30MB video 1.8s/frame MediaCodec stall & heat!)
engineJs = replaceExact(
  engineJs,
  "      const needsSeek = v.readyState < 2 || Math.abs(v.currentTime - vt) > 0.015;\r\n      if (needsSeek) {\r\n        promises.push(new Promise((resolve) => {\r\n          let done = false;\r\n          const finish = () => {\r\n            if (done) return;\r\n            done = true;\r\n            v.removeEventListener('seeked', onSeeked);\r\n            v.removeEventListener('canplay', onSeeked);\r\n            resolve();\r\n          };\r\n          const onSeeked = () => {\r\n            if (v.readyState >= 2) {\r\n              requestAnimationFrame(() => finish());\r\n            }\r\n          };\r\n          v.addEventListener('seeked', onSeeked);\r\n          v.addEventListener('canplay', onSeeked);\r\n          try { v.currentTime = vt; } catch (_) { finish(); }\r\n          setTimeout(finish, 1800);\r\n        }));\r\n      }",
  `      const _seekTol = Math.max(0.014, 0.45 / Math.max(24, state.fps || 30));
      const needsSeek = v.readyState < 2 || Math.abs(v.currentTime - vt) > _seekTol;
      if (needsSeek) {
        promises.push(new Promise((resolve) => {
          let done = false;
          const finish = () => {
            if (done) return;
            done = true;
            v.removeEventListener('seeked', onSeeked);
            v.removeEventListener('canplay', onSeeked);
            resolve();
          };
          const onSeeked = () => {
            if (v.readyState >= 2) finish();
          };
          v.addEventListener('seeked', onSeeked);
          v.addEventListener('canplay', onSeeked);
          try { v.currentTime = vt; } catch (_) { finish(); }
          setTimeout(finish, 550);
        }));
      }`,
  'zeroHangVideoSeekForExport'
);

// V6.2. SPECIAL BIRTHDAY CELEBRATION BOARD SURFACE + PROCEDURAL CONFETTI/BOKEH TEXTURE + BIRTHDAY 3D TEMPLATE!
engineJs = replaceExact(
  engineJs,
  "      felt:      { base: '#1e2722', dark: '#141b17', light: '#2a362f' }\r\n    };",
  "      felt:      { base: '#1e2722', dark: '#141b17', light: '#2a362f' },\r\n      birthday:    { base: '#210d30', dark: '#140620', light: '#3b1654' },\r\n      bday_gold:   { base: '#110f0b', dark: '#080705', light: '#262014' },\r\n      bday_pastel: { base: '#f5ecf7', dark: '#e6d5ee', light: '#ffffff' },\r\n      bday_neon:   { base: '#0a0a22', dark: '#050514', light: '#1a1545' },\r\n      bday_floral: { base: '#2a121d', dark: '#1a0a12', light: '#451d2f' },\r\n      live_aurora: { base: '#060e18', dark: '#030810', light: '#0c1c2e' },\r\n      live_embers: { base: '#120806', dark: '#090302', light: '#24100a' },\r\n      live_matrix: { base: '#040d0c', dark: '#020706', light: '#081b18' },\r\n      live_cosmos: { base: '#050612', dark: '#020309', light: '#0d102b' },\r\n      live_ocean:  { base: '#041420', dark: '#020b14', light: '#082538' },\r\n      bday_fiesta:    { base: '#1a0c2e', dark: '#10061e', light: '#2d164d' },\r\n      bday_sprinkles: { base: '#fff7f0', dark: '#f7e6d8', light: '#ffffff' },\r\n      bday_carnival:  { base: '#0b1838', dark: '#060e24', light: '#162b5c' },\r\n      bday_fireworks: { base: '#090b1a', dark: '#04050e', light: '#151936' },\r\n      bday_rainbow:   { base: '#191438', dark: '#100c26', light: '#2b225c' },\r\n      bday_disco:     { base: '#12081f', dark: '#080310', light: '#24113d' },\r\n      exp_whiteboard: { base: '#f7f9fc', dark: '#edf1f7', light: '#ffffff' },\r\n      exp_chalkboard: { base: '#1a2e25', dark: '#112019', light: '#243d32' },\r\n      exp_paper:      { base: '#f5efe2', dark: '#e9dfc9', light: '#fbf8f1' },\r\n      exp_notebook:   { base: '#faf9f5', dark: '#efede4', light: '#ffffff' },\r\n      exp_graph:      { base: '#f3f7fa', dark: '#e6eef4', light: '#fbfdff' },\r\n      exp_dotgrid:    { base: '#f6f3ec', dark: '#eae4d7', light: '#fcfaf6' },\r\n      exp_kraft:      { base: '#b89468', dark: '#9e7a4f', light: '#cca97d' },\r\n      exp_newsprint:  { base: '#ebe4d5', dark: '#dcd3c0', light: '#f4efe3' }\r\n    };",
  'birthdayBoardPalette'
);

engineJs = replaceExact(
  engineJs,
  "    if (key === 'felt') {",
  `    // Birthday & Live Dynamic boards use non-repeating world-space renderDynamicLiveBoard() so zero tile grid ever appears!
    if (key === 'felt') {`,
  'birthdayBoardProceduralTexture'
);

engineJs = replaceExact(
  engineJs,
  `<option value="blueprint" \${b.surface==='blueprint'?'selected':''}>Technical Blueprint Grid</option>`,
  `<option value="blueprint" \${b.surface==='blueprint'?'selected':''}>Technical Blueprint Grid</option>\r\n              <option value="birthday" \${b.surface==='birthday'?'selected':''}>🎂 Birthday Velvet Party</option>\r\n              <option value="bday_gold" \${b.surface==='bday_gold'?'selected':''}>✨ Birthday Royal Black &amp; Gold</option>\r\n              <option value="bday_pastel" \${b.surface==='bday_pastel'?'selected':''}>🎈 Birthday Pastel Dream</option>\r\n              <option value="bday_neon" \${b.surface==='bday_neon'?'selected':''}>🪩 Birthday Neon Night Party</option>\r\n              <option value="bday_floral" \${b.surface==='bday_floral'?'selected':''}>🌸 Birthday Rose Gold Botanical (Live)</option>\r\n              <option value="live_aurora" \${b.surface==='live_aurora'?'selected':''}>🌌 Northern Aurora (Live)</option>\r\n              <option value="live_embers" \${b.surface==='live_embers'?'selected':''}>🔥 Cinema Embers (Live)</option>\r\n              <option value="live_matrix" \${b.surface==='live_matrix'?'selected':''}>💻 Cyber Data Rain (Live)</option>\r\n              <option value="live_cosmos" \${b.surface==='live_cosmos'?'selected':''}>🌠 Deep Cosmos &amp; Comets (Live)</option>\r\n              <option value="live_ocean" \${b.surface==='live_ocean'?'selected':''}>🌊 Midnight Ocean Caustics (Live)</option>\r\n              <option value="bday_fiesta" \${b.surface==='bday_fiesta'?'selected':''}>🎉 Fiesta Balloons &amp; Sprinkles (Live)</option>\r\n              <option value="bday_sprinkles" \${b.surface==='bday_sprinkles'?'selected':''}>🧁 Cupcake Sprinkles &amp; Balloons (Live)</option>\r\n              <option value="bday_carnival" \${b.surface==='bday_carnival'?'selected':''}>🎪 Carnival Streamers &amp; Balloons (Live)</option>\r\n              <option value="bday_fireworks" \${b.surface==='bday_fireworks'?'selected':''}>🎆 Fireworks &amp; Balloons Gala (Live)</option>\r\n              <option value="bday_rainbow" \${b.surface==='bday_rainbow'?'selected':''}>🌈 Rainbow Pop Party (Live)</option>\r\n              <option value="bday_disco" \${b.surface==='bday_disco'?'selected':''}>✨ Glitter Balloons &amp; Stars (Live)</option>\r\n              <option value="exp_whiteboard" \${b.surface==='exp_whiteboard'?'selected':''}>⬜ Clean Studio Whiteboard</option>\r\n              <option value="exp_chalkboard" \${b.surface==='exp_chalkboard'?'selected':''}>🖍️ Classroom Chalkboard</option>\r\n              <option value="exp_paper" \${b.surface==='exp_paper'?'selected':''}>📄 Textured Cream Paper</option>\r\n              <option value="exp_notebook" \${b.surface==='exp_notebook'?'selected':''}>📓 Ruled Explainer Notebook</option>\r\n              <option value="exp_graph" \${b.surface==='exp_graph'?'selected':''}>📐 Explainer Graph Paper</option>\r\n              <option value="exp_dotgrid" \${b.surface==='exp_dotgrid'?'selected':''}>⚪ Minimal Dot Grid Paper</option>\r\n              <option value="exp_kraft" \${b.surface==='exp_kraft'?'selected':''}>📦 Vintage Kraft Paper</option>\r\n              <option value="exp_newsprint" \${b.surface==='exp_newsprint'?'selected':''}>📰 Editorial Newsprint</option>`,
  'birthdayBoardInspectorOption'
);

engineJs = replaceExact(
  engineJs,
  "    } else if (name === 'editorial') {",
  `    } else if (name === 'birthday' || name.startsWith('bday_')) {
      const _bSurf = name;
      const _bAccent1 = name === 'bday_neon' ? '#22d3ee' : (name === 'bday_floral' ? '#fda4af' : '#ffd54f');
      const _bAccent2 = name === 'bday_gold' ? '#f59e0b' : (name === 'bday_pastel' ? '#a78bfa' : '#ff6b9d');
      state.aspect = '16:9'; state.duration = 14;
      Object.assign(state.board, { surface: _bSurf, spotX: 960, spotY: 420, spotIntensity: (_bSurf === 'bday_pastel' || _bSurf === 'bday_sprinkles') ? 0.35 : 0.72, spotWarmth: (_bSurf === 'bday_neon' || _bSurf === 'bday_disco') ? 0.25 : 0.78, vignette: (_bSurf === 'bday_pastel' || _bSurf === 'bday_sprinkles') ? 0.20 : 0.48, grain: 0.10, dust: 0.35 });
      const b1 = createElement('polaroid', { x: 460, y: 420, rot: -5, title: 'BEST MEMORIES ✨', subtitle: 'UNFORGETTABLE DAY', startTime: 0.2 });
      const b2 = createElement('sticky',   { x: 760, y: 270, rot: 4,  title: 'HAPPY BIRTHDAY! 🎂', body: 'Wishing you endless joy,\\nlaughter, and an amazing\\nyear ahead!', color: '#fde047', startTime: 0.6 });
      const b3 = createElement('dossier',  { x: 1090, y: 380, rot: -2, title: 'CELEBRATION HIGHLIGHTS', subtitle: 'VIP EDITION • PARTY TIME', body: '• Cake Cutting & Wishes\\n• Favorite Throwback Photos\\n• Cheers to Another Year!', startTime: 1.2 });
      const b4 = createElement('polaroid', { x: 1420, y: 450, rot: 5,  title: 'CHEERS TO YOU! 🥂', subtitle: 'MAKE A WISH', startTime: 1.8 });
      const b5 = createElement('audio',    { x: 860, y: 610, rot: -1, title: 'BIRTHDAY ANTHEM 🎵', body: '"Happy Birthday to you! Wishing you the brightest year ever!"', startTime: 2.2 });
      state.elements.push(b1, b2, b3, b4, b5);
      state.connections.push(
        createConnection(b1.id, b2.id, { color: _bAccent1, label: 'MEMORIES' }),
        createConnection(b2.id, b3.id, { color: _bAccent2, label: 'MAKE A WISH' }),
        createConnection(b3.id, b4.id, { color: _bAccent1, label: 'CELEBRATE' }),
        createConnection(b2.id, b5.id, { color: '#4cc2ff', label: 'PARTY VIBES', dashed: true })
      );
      autoChoreograph(false);
    } else if (name === 'editorial') {`,
  'birthdayStarterTemplate'
);

// V6.4. WORLD-SPACE NON-REPEATING RANDOM + DYNAMIC LIVE BOARDS RENDERER (ZERO TILE GRID!)
engineJs = replaceExact(
  engineJs,
  "    if (state.board.surface !== 'transparent') {\r\n      const surf = buildSurfaceCache();\r\n      ctx.fillStyle = getCachedPattern(ctx, 'surf_' + state.board.surface, surf);\r\n      ctx.fillRect(visX, visY, visW, visH);\r\n    }",
  `    if (state.board.surface !== 'transparent') {
      const surf = buildSurfaceCache();
      ctx.fillStyle = getCachedPattern(ctx, 'surf_' + state.board.surface, surf);
      ctx.fillRect(visX, visY, visW, visH);
      const _sf = state.board.surface;
      if (_sf === 'birthday' || _sf.startsWith('bday_') || _sf.startsWith('live_') || _sf.startsWith('exp_')) {
        renderDynamicLiveBoard(ctx, _sf, visX, visY, visW, visH, time);
      }
    }`,
  'injectWorldSpaceLiveBoardRenderer'
);

engineJs = replaceExact(
  engineJs,
  "  function draw3DReferenceGrid(",
  `  function kpRand01(seed) {
    let x = Math.imul(seed ^ 0x9e3779b9, 0x85ebca6b);
    x = Math.imul(x ^ (x >>> 13), 0xc2b2ae35);
    return ((x ^ (x >>> 16)) >>> 0) / 4294967296;
  }

  function renderDynamicLiveBoard(ctx, surf, vx, vy, vw, vh, t) {
    ctx.save();
    // Deterministic non-repeating random coordinates across full world viewport (zero tile grid!)
    const wrap = (val, min, span) => min + ((((val - min) % span) + span) % span);

    if (surf === 'birthday' || surf === 'bday_gold' || surf === 'bday_pastel' || surf === 'bday_neon' || surf === 'bday_floral') {
      const isPastel = surf === 'bday_pastel';
      const isGold = surf === 'bday_gold';
      const isNeon = surf === 'bday_neon';
      const isFloral = surf === 'bday_floral';

      // 1. Soft non-repeating organic ambient bokeh clouds (drifting smoothly with t)
      const bokehPal = isGold
        ? ['rgba(253,230,138,0.16)', 'rgba(245,158,11,0.13)', 'rgba(255,251,235,0.09)']
        : isPastel
          ? ['rgba(244,114,182,0.22)', 'rgba(167,139,250,0.22)', 'rgba(56,189,248,0.18)', 'rgba(251,191,36,0.18)']
          : isNeon
            ? ['rgba(236,72,153,0.26)', 'rgba(34,211,238,0.24)', 'rgba(168,85,247,0.24)']
            : isFloral
              ? ['rgba(251,113,133,0.20)', 'rgba(253,224,71,0.14)', 'rgba(251,207,232,0.18)']
              : ['rgba(255,213,79,0.18)', 'rgba(255,107,157,0.18)', 'rgba(76,194,255,0.14)', 'rgba(192,132,252,0.16)'];

      for (let i = 0; i < 22; i++) {
        const bx0 = vx + kpRand01(i * 17 + 3) * vw;
        const by0 = vy + kpRand01(i * 29 + 7) * vh;
        const spdX = (kpRand01(i * 41 + 11) - 0.5) * 32;
        const spdY = (kpRand01(i * 53 + 13) - 0.5) * 28;
        const bx = wrap(bx0 + t * spdX + Math.sin(t * 0.6 + i) * 24, vx - 180, vw + 360);
        const by = wrap(by0 + t * spdY + Math.cos(t * 0.5 + i * 1.3) * 24, vy - 180, vh + 360);
        const br = (70 + kpRand01(i * 71 + 19) * 190) * (0.9 + 0.14 * Math.sin(t * 1.1 + i));
        const g = ctx.createRadialGradient(bx, by, 4, bx, by, br);
        g.addColorStop(0, bokehPal[i % bokehPal.length]);
        g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = g;
        ctx.beginPath(); ctx.arc(bx, by, br, 0, Math.PI * 2); ctx.fill();
      }

      // 2. Pastel Rising Balloons (for bday_pastel)
      if (isPastel) {
        const bCols = ['rgba(244,114,182,0.42)', 'rgba(167,139,250,0.42)', 'rgba(56,189,248,0.40)', 'rgba(251,191,36,0.42)', 'rgba(52,211,153,0.40)'];
        for (let i = 0; i < 16; i++) {
          const x0 = vx + kpRand01(i * 97 + 5) * vw;
          const y0 = vy + kpRand01(i * 83 + 9) * vh;
          const bx = x0 + Math.sin(t * 0.9 + i * 2.1) * 26;
          const by = wrap(y0 - t * (28 + kpRand01(i * 19) * 24), vy - 120, vh + 240);
          const rx = 24 + kpRand01(i * 37) * 24, ry = rx * 1.24;
          ctx.fillStyle = bCols[i % bCols.length];
          ctx.beginPath(); ctx.ellipse(bx, by, rx, ry, 0, 0, Math.PI * 2); ctx.fill();
          ctx.strokeStyle = 'rgba(120,100,140,0.32)'; ctx.lineWidth = 1.5;
          ctx.beginPath(); ctx.moveTo(bx, by + ry); ctx.quadraticCurveTo(bx + Math.sin(t * 2 + i) * 10, by + ry + 32, bx, by + ry + 64); ctx.stroke();
        }
      }

      // 3. Random Organic Drifting Confetti / Gold Foil / Rose Petals
      const pCols = isGold
        ? ['#fde68a', '#f59e0b', '#fbbf24', '#fffbeb', '#d97706']
        : isPastel
          ? ['#f472b6', '#a78bfa', '#38bdf8', '#fbbf24', '#34d399', '#fb7185']
          : isNeon
            ? ['#ec4899', '#22d3ee', '#a855f7', '#facc15', '#4ade80']
            : isFloral
              ? ['#fda4af', '#fbcfe8', '#fde68a', '#fb7185', '#fff1f2']
              : ['#ffd54f', '#ff6b9d', '#4cc2ff', '#ff8a65', '#c084fc', '#fde68a'];

      const count = 95;
      for (let i = 0; i < count; i++) {
        const x0 = vx + kpRand01(i * 131 + 1) * vw;
        const y0 = vy + kpRand01(i * 157 + 2) * vh;
        const fallSpd = 24 + kpRand01(i * 173 + 4) * 58;
        const sway = Math.sin(t * (1.2 + kpRand01(i * 191) * 1.6) + i * 3.1) * (18 + kpRand01(i * 211) * 28);
        const px = wrap(x0 + sway + (isFloral ? t * 18 : 0), vx - 40, vw + 80);
        const py = wrap(y0 + t * fallSpd, vy - 40, vh + 80);
        const rot = t * (1.1 + kpRand01(i * 223) * 2.4) * (i % 2 ? 1 : -1) + kpRand01(i * 239) * 6.28;
        const flip = Math.cos(t * 3.1 + i * 1.7);
        const cw = (isNeon ? 14 : 9) + kpRand01(i * 251) * 9;
        const ch = (isNeon ? 3.2 : 4.5) + kpRand01(i * 263) * 4;
        ctx.save();
        ctx.translate(px, py);
        ctx.rotate(rot);
        ctx.scale(1, Math.max(0.22, Math.abs(flip)));
        ctx.fillStyle = pCols[i % pCols.length];
        ctx.globalAlpha = isPastel ? 0.62 : 0.72;
        if (isFloral) {
          ctx.beginPath(); ctx.ellipse(0, 0, cw * 0.65, ch * 0.6, 0, 0, Math.PI * 2); ctx.fill();
        } else {
          ctx.fillRect(-cw * 0.5, -ch * 0.5, cw, ch);
        }
        ctx.restore();
      }

      // 4. Twinkling Starlight Glints
      ctx.fillStyle = isPastel ? '#ffffff' : '#fff8d6';
      for (let i = 0; i < 42; i++) {
        const sx = vx + kpRand01(i * 307 + 9) * vw;
        const sy = vy + kpRand01(i * 331 + 17) * vh;
        const tw = 0.2 + 0.8 * Math.pow(0.5 + 0.5 * Math.sin(t * (2.2 + kpRand01(i * 353) * 3) + i * 4.7), 2);
        const sr = 1.6 + kpRand01(i * 373) * 3.2;
        ctx.globalAlpha = tw * 0.78;
        ctx.beginPath(); ctx.arc(sx, sy, sr, 0, Math.PI * 2); ctx.fill();
      }
    } else if (surf === 'live_aurora') {
      // Flowing Northern Aurora light curtains + random deep stars
      ctx.fillStyle = '#e2f1ff';
      for (let i = 0; i < 85; i++) {
        const sx = vx + kpRand01(i * 101 + 3) * vw, sy = vy + kpRand01(i * 149 + 7) * vh;
        ctx.globalAlpha = 0.25 + 0.65 * Math.abs(Math.sin(t * 1.8 + i * 2.3));
        ctx.beginPath(); ctx.arc(sx, sy, 1.2 + kpRand01(i * 193) * 2.2, 0, Math.PI * 2); ctx.fill();
      }
      ctx.globalAlpha = 1;
      const bands = [
        { col: 'rgba(16,185,129,0.28)', yOff: 0.28, freq: 0.0018, spd: 0.7 },
        { col: 'rgba(56,189,248,0.24)', yOff: 0.44, freq: 0.0014, spd: -0.55 },
        { col: 'rgba(139,92,246,0.22)', yOff: 0.58, freq: 0.0021, spd: 0.45 }
      ];
      for (const b of bands) {
        const baseY = vy + vh * b.yOff;
        const grad = ctx.createLinearGradient(0, baseY - 220, 0, baseY + 220);
        grad.addColorStop(0, 'rgba(0,0,0,0)'); grad.addColorStop(0.5, b.col); grad.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = grad;
        ctx.beginPath(); ctx.moveTo(vx, baseY + 240);
        for (let x = vx; x <= vx + vw + 80; x += 80) {
          const y = baseY + Math.sin(x * b.freq + t * b.spd) * 110 + Math.cos(x * b.freq * 1.7 - t * b.spd * 0.8) * 55;
          ctx.lineTo(x, y);
        }
        ctx.lineTo(vx + vw + 80, baseY + 260); ctx.closePath(); ctx.fill();
      }
    } else if (surf === 'live_embers') {
      // Dramatic Rising Fire Embers & Warm Thriller Glow
      const glow = ctx.createLinearGradient(0, vy + vh, 0, vy + vh * 0.35);
      glow.addColorStop(0, 'rgba(234,88,12,0.28)'); glow.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = glow; ctx.fillRect(vx, vy, vw, vh);
      for (let i = 0; i < 85; i++) {
        const x0 = vx + kpRand01(i * 113 + 5) * vw, y0 = vy + kpRand01(i * 137 + 11) * vh;
        const spd = 45 + kpRand01(i * 167) * 95;
        const ex = wrap(x0 + Math.sin(t * 2.1 + i * 2.7) * 38, vx - 30, vw + 60);
        const ey = wrap(y0 - t * spd, vy - 30, vh + 60);
        const r = 1.6 + kpRand01(i * 227) * 4.4;
        ctx.fillStyle = (i % 3 === 0) ? '#fde047' : ((i % 2 === 0) ? '#fb923c' : '#ef4444');
        ctx.globalAlpha = 0.45 + 0.55 * Math.abs(Math.sin(t * 3.4 + i));
        ctx.beginPath(); ctx.arc(ex, ey, r, 0, Math.PI * 2); ctx.fill();
      }
    } else if (surf === 'live_matrix') {
      // Cyber Data Rain Streaks (non-repeating random columns)
      for (let i = 0; i < 64; i++) {
        const cx = vx + kpRand01(i * 199 + 7) * vw;
        const y0 = vy + kpRand01(i * 241 + 13) * vh;
        const spd = 85 + kpRand01(i * 277) * 140;
        const len = 70 + kpRand01(i * 313) * 170;
        const cy = wrap(y0 + t * spd, vy - len, vh + len * 2);
        const g = ctx.createLinearGradient(cx, cy - len, cx, cy);
        g.addColorStop(0, 'rgba(6,182,212,0)');
        g.addColorStop(0.85, i % 3 === 0 ? 'rgba(34,197,94,0.34)' : 'rgba(6,182,212,0.34)');
        g.addColorStop(1, 'rgba(207,250,254,0.72)');
        ctx.strokeStyle = g; ctx.lineWidth = 2.2;
        ctx.beginPath(); ctx.moveTo(cx, cy - len); ctx.lineTo(cx, cy); ctx.stroke();
      }
    } else if (surf === 'live_cosmos') {
      // Deep Space Nebula + Twinkling Starfield + Shooting Comets
      const neb = ['rgba(59,130,246,0.16)', 'rgba(168,85,247,0.16)', 'rgba(236,72,153,0.10)'];
      for (let i = 0; i < 10; i++) {
        const nx = vx + kpRand01(i * 79 + 2) * vw, ny = vy + kpRand01(i * 89 + 5) * vh;
        const nr = 180 + kpRand01(i * 107) * 280;
        const g = ctx.createRadialGradient(nx, ny, 10, nx, ny, nr);
        g.addColorStop(0, neb[i % neb.length]); g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = g; ctx.beginPath(); ctx.arc(nx, ny, nr, 0, Math.PI * 2); ctx.fill();
      }
      ctx.fillStyle = '#ffffff';
      for (let i = 0; i < 110; i++) {
        const sx = vx + kpRand01(i * 151 + 1) * vw, sy = vy + kpRand01(i * 181 + 3) * vh;
        ctx.globalAlpha = 0.25 + 0.75 * Math.abs(Math.sin(t * (1.4 + kpRand01(i * 211) * 2.5) + i));
        ctx.beginPath(); ctx.arc(sx, sy, 1.0 + kpRand01(i * 233) * 2.4, 0, Math.PI * 2); ctx.fill();
      }
      // Shooting comet every ~3.5s
      const cPhase = (t * 0.28) % 1;
      if (cPhase < 0.35) {
        const u = cPhase / 0.35;
        const sx = vx + vw * (0.15 + u * 0.75), sy = vy + vh * (0.12 + u * 0.38);
        const cg = ctx.createLinearGradient(sx - 140, sy - 70, sx, sy);
        cg.addColorStop(0, 'rgba(255,255,255,0)'); cg.addColorStop(1, 'rgba(224,242,254,0.88)');
        ctx.globalAlpha = 1 - Math.abs(u - 0.5) * 1.8;
        ctx.strokeStyle = cg; ctx.lineWidth = 2.6;
        ctx.beginPath(); ctx.moveTo(sx - 140, sy - 70); ctx.lineTo(sx, sy); ctx.stroke();
      }
    } else if (surf === 'live_ocean') {
      // Midnight Ocean Caustics + Rising Micro-Bubbles
      for (let i = 0; i < 14; i++) {
        const ox = vx + kpRand01(i * 67 + 4) * vw + Math.sin(t * 0.8 + i) * 65;
        const oy = vy + kpRand01(i * 97 + 8) * vh + Math.cos(t * 0.65 + i) * 45;
        const or = 120 + kpRand01(i * 127) * 220;
        const g = ctx.createRadialGradient(ox, oy, 8, ox, oy, or);
        g.addColorStop(0, 'rgba(34,211,238,0.16)'); g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = g; ctx.beginPath(); ctx.arc(ox, oy, or, 0, Math.PI * 2); ctx.fill();
      }
      ctx.strokeStyle = 'rgba(165,243,252,0.36)'; ctx.lineWidth = 1.4;
      for (let i = 0; i < 48; i++) {
        const bx = wrap(vx + kpRand01(i * 149) * vw + Math.sin(t * 1.5 + i) * 18, vx - 20, vw + 40);
        const by = wrap(vy + kpRand01(i * 179) * vh - t * (26 + kpRand01(i * 229) * 34), vy - 20, vh + 40);
        ctx.beginPath(); ctx.arc(bx, by, 2.5 + kpRand01(i * 257) * 6.5, 0, Math.PI * 2); ctx.stroke();
      }
    } else if (surf === 'bday_fiesta' || surf === 'bday_sprinkles' || surf === 'bday_carnival' || surf === 'bday_fireworks' || surf === 'bday_rainbow' || surf === 'bday_disco') {
      // V6.5 Combined Party Live Boards: Glossy Balloons + Rounded Sprinkles + Streamers + Fireworks + 4-pt Sparkles!
      const isLight = surf === 'bday_sprinkles';
      const drawGlossyBalloon = (bx, by, rx, ry, col, strCol, phase, alpha) => {
        ctx.save();
        ctx.globalAlpha = alpha;
        // Swaying string
        ctx.strokeStyle = strCol;
        ctx.lineWidth = 1.5;
        ctx.beginPath();
        ctx.moveTo(bx, by + ry + 3);
        ctx.bezierCurveTo(
          bx + Math.sin(t * 2.1 + phase) * 14, by + ry + 26,
          bx - Math.sin(t * 1.8 + phase) * 14, by + ry + 52,
          bx + Math.sin(t * 1.5 + phase) * 10, by + ry + 78
        );
        ctx.stroke();
        // Balloon body with subtle radial shading
        const g = ctx.createRadialGradient(bx - rx * 0.32, by - ry * 0.32, rx * 0.1, bx, by, ry * 1.15);
        g.addColorStop(0, 'rgba(255,255,255,0.65)');
        g.addColorStop(0.28, col);
        g.addColorStop(1, col);
        ctx.fillStyle = g;
        ctx.beginPath();
        ctx.ellipse(bx, by, rx, ry, 0, 0, Math.PI * 2);
        ctx.fill();
        // Balloon knot
        ctx.fillStyle = col;
        ctx.beginPath();
        ctx.moveTo(bx - 4, by + ry + 3);
        ctx.lineTo(bx + 4, by + ry + 3);
        ctx.lineTo(bx, by + ry - 2);
        ctx.closePath();
        ctx.fill();
        // Glossy specular crescent
        ctx.fillStyle = 'rgba(255,255,255,0.45)';
        ctx.beginPath();
        ctx.ellipse(bx - rx * 0.35, by - ry * 0.3, rx * 0.18, ry * 0.32, -0.35, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      };
      const drawSprinkle = (px, py, len, thick, rot, col, alpha) => {
        ctx.save();
        ctx.translate(px, py);
        ctx.rotate(rot);
        ctx.globalAlpha = alpha;
        ctx.strokeStyle = col;
        ctx.lineWidth = thick;
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(-len * 0.5, 0);
        ctx.lineTo(len * 0.5, 0);
        ctx.stroke();
        ctx.restore();
      };
      const drawSparkle4 = (sx, sy, r, col, alpha) => {
        ctx.save();
        ctx.translate(sx, sy);
        ctx.globalAlpha = alpha;
        ctx.fillStyle = col;
        ctx.beginPath();
        ctx.moveTo(0, -r); ctx.quadraticCurveTo(r * 0.18, -r * 0.18, r, 0);
        ctx.quadraticCurveTo(r * 0.18, r * 0.18, 0, r);
        ctx.quadraticCurveTo(-r * 0.18, r * 0.18, -r, 0);
        ctx.quadraticCurveTo(-r * 0.18, -r * 0.18, 0, -r);
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      };
      const drawStreamer = (sx, sy, len, phase, col, alpha) => {
        ctx.save();
        ctx.globalAlpha = alpha;
        ctx.strokeStyle = col;
        ctx.lineWidth = 3.2;
        ctx.lineCap = 'round';
        ctx.beginPath();
        for (let k = 0; k <= 6; k++) {
          const u = k / 6;
          const x = sx + Math.sin(u * 5.2 + phase + t * 2.4) * 11;
          const y = sy + u * len;
          if (k === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
        }
        ctx.stroke();
        ctx.restore();
      };

      // Theme palettes
      const bPal = surf === 'bday_fireworks'
        ? ['#f59e0b', '#ef4444', '#fde047', '#fb7185', '#c084fc']
        : surf === 'bday_disco'
          ? ['#ec4899', '#22d3ee', '#a855f7', '#facc15', '#f43f5e']
          : surf === 'bday_sprinkles'
            ? ['#f472b6', '#60a5fa', '#fbbf24', '#34d399', '#c084fc', '#fb7185']
            : surf === 'bday_carnival'
              ? ['#ef4444', '#facc15', '#3b82f6', '#22c55e', '#f97316', '#ec4899']
              : surf === 'bday_rainbow'
                ? ['#ff5e7e', '#ff9f43', '#feca57', '#1dd1a1', '#48dbfb', '#a29bfe']
                : ['#ff4d8d', '#ffd54f', '#38bdf8', '#a855f7', '#34d399', '#fb923c'];

      // 1. Soft non-repeating ambient bokeh glow
      for (let i = 0; i < 16; i++) {
        const bx = wrap(vx + kpRand01(i * 19 + 5) * vw + Math.sin(t * 0.55 + i) * 32, vx - 180, vw + 360);
        const by = wrap(vy + kpRand01(i * 31 + 9) * vh + Math.cos(t * 0.45 + i) * 28, vy - 180, vh + 360);
        const br = 80 + kpRand01(i * 59) * 170;
        const g = ctx.createRadialGradient(bx, by, 4, bx, by, br);
        g.addColorStop(0, bPal[i % bPal.length]);
        g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.save();
        ctx.globalAlpha = isLight ? 0.16 : 0.14;
        ctx.fillStyle = g;
        ctx.beginPath(); ctx.arc(bx, by, br, 0, Math.PI * 2); ctx.fill();
        ctx.restore();
      }

      // 2. Fireworks bursts (for bday_fireworks) or Disco light rays (for bday_disco)
      if (surf === 'bday_fireworks') {
        for (let fw = 0; fw < 4; fw++) {
          const cycle = (t * 0.42 + fw * 0.27) % 1;
          const seedBase = Math.floor(t * 0.42 + fw * 0.27) * 37 + fw * 97;
          const fx = vx + (0.14 + kpRand01(seedBase + 1) * 0.72) * vw;
          const fy = vy + (0.14 + kpRand01(seedBase + 2) * 0.55) * vh;
          const fwCol = bPal[(fw + Math.floor(seedBase)) % bPal.length];
          const maxR = 75 + kpRand01(seedBase + 3) * 85;
          const curR = maxR * Math.pow(cycle, 0.55);
          const fade = Math.max(0, 1 - cycle * 1.12);
          if (fade > 0.02) {
            for (let sp = 0; sp < 18; sp++) {
              const ang = (sp / 18) * Math.PI * 2 + kpRand01(seedBase + sp * 7) * 0.22;
              const r0 = Math.max(0, curR - 26);
              const r1 = curR;
              ctx.save();
              ctx.globalAlpha = fade * 0.85;
              ctx.strokeStyle = sp % 3 === 0 ? '#ffffff' : fwCol;
              ctx.lineWidth = 2.2;
              ctx.lineCap = 'round';
              ctx.beginPath();
              ctx.moveTo(fx + Math.cos(ang) * r0, fy + Math.sin(ang) * r0 + cycle * cycle * 24);
              ctx.lineTo(fx + Math.cos(ang) * r1, fy + Math.sin(ang) * r1 + cycle * cycle * 32);
              ctx.stroke();
              ctx.restore();
            }
          }
        }
      } else if (surf === 'bday_disco') {
        for (let ray = 0; ray < 5; ray++) {
          const rx = vx + vw * (0.12 + ray * 0.19);
          const ang = Math.sin(t * 0.7 + ray * 1.4) * 0.35;
          ctx.save();
          ctx.translate(rx, vy - 40);
          ctx.rotate(ang);
          const rg = ctx.createLinearGradient(0, 0, 0, vh * 1.1);
          rg.addColorStop(0, bPal[ray % bPal.length]);
          rg.addColorStop(1, 'rgba(0,0,0,0)');
          ctx.globalAlpha = 0.11;
          ctx.fillStyle = rg;
          ctx.beginPath();
          ctx.moveTo(-18, 0); ctx.lineTo(18, 0); ctx.lineTo(120, vh * 1.15); ctx.lineTo(-120, vh * 1.15);
          ctx.closePath(); ctx.fill();
          ctx.restore();
        }
      }

      // 3. Curling Streamers / Ribbons (for carnival, fiesta, rainbow)
      if (surf === 'bday_carnival' || surf === 'bday_fiesta' || surf === 'bday_rainbow') {
        const stCount = surf === 'bday_carnival' ? 32 : 18;
        for (let i = 0; i < stCount; i++) {
          const x0 = vx + kpRand01(i * 137 + 11) * vw;
          const y0 = vy + kpRand01(i * 163 + 17) * vh;
          const spd = 28 + kpRand01(i * 197) * 44;
          const sx = wrap(x0 + Math.sin(t * 1.1 + i * 2.2) * 24, vx - 40, vw + 80);
          const sy = wrap(y0 + t * spd, vy - 90, vh + 180);
          const len = 34 + kpRand01(i * 223) * 42;
          drawStreamer(sx, sy, len, i * 1.7, bPal[i % bPal.length], isLight ? 0.65 : 0.72);
        }
      }

      // 4. Rounded Cake Sprinkles + Confetti Mix (all 6 boards!)
      const sprCount = surf === 'bday_sprinkles' ? 145 : 95;
      for (let i = 0; i < sprCount; i++) {
        const x0 = vx + kpRand01(i * 127 + 3) * vw;
        const y0 = vy + kpRand01(i * 151 + 7) * vh;
        const spd = 18 + kpRand01(i * 181) * 46;
        const sway = Math.sin(t * (1.1 + kpRand01(i * 211) * 1.4) + i * 2.7) * 20;
        const px = wrap(x0 + sway, vx - 30, vw + 60);
        const py = wrap(y0 + t * spd, vy - 30, vh + 60);
        const rot = t * (0.9 + kpRand01(i * 239) * 1.8) * (i % 2 ? 1 : -1) + kpRand01(i * 269) * 6.28;
        const col = bPal[i % bPal.length];
        if (i % 3 !== 0 || surf === 'bday_sprinkles') {
          // Rounded pill cake sprinkle
          const len = 8 + kpRand01(i * 283) * 9;
          const thick = 3.2 + kpRand01(i * 311) * 2.4;
          drawSprinkle(px, py, len, thick, rot, col, isLight ? 0.78 : 0.76);
        } else {
          // 3D-flipping square confetti
          ctx.save();
          ctx.translate(px, py);
          ctx.rotate(rot);
          ctx.scale(1, Math.max(0.22, Math.abs(Math.cos(t * 3.0 + i))));
          ctx.globalAlpha = 0.74;
          ctx.fillStyle = col;
          ctx.fillRect(-5, -3.5, 10, 7);
          ctx.restore();
        }
      }

      // 5. Rising Glossy 3D Balloons with Swaying Strings (all 6 boards!)
      const bCount = surf === 'bday_sprinkles' ? 14 : (surf === 'bday_fireworks' ? 12 : 18);
      for (let i = 0; i < bCount; i++) {
        const x0 = vx + kpRand01(i * 89 + 4) * vw;
        const y0 = vy + kpRand01(i * 107 + 8) * vh;
        const bx = wrap(x0 + Math.sin(t * (0.7 + kpRand01(i * 43) * 0.5) + i * 2.3) * 28, vx - 90, vw + 180);
        const by = wrap(y0 - t * (22 + kpRand01(i * 53) * 30), vy - 150, vh + 300);
        const rx = 20 + kpRand01(i * 67) * 24;
        const ry = rx * 1.24;
        const col = bPal[i % bPal.length];
        const strCol = isLight ? 'rgba(120,100,130,0.42)' : 'rgba(255,255,255,0.34)';
        drawGlossyBalloon(bx, by, rx, ry, col, strCol, i * 1.9, isLight ? 0.62 : 0.56);
      }

      // 6. Twinkling 4-Point Sparkle Stars
      const spkCount = surf === 'bday_disco' ? 56 : 36;
      const spkCol = isLight ? '#f59e0b' : '#fff8d6';
      for (let i = 0; i < spkCount; i++) {
        const sx = vx + kpRand01(i * 337 + 5) * vw;
        const sy = vy + kpRand01(i * 367 + 13) * vh;
        const tw = Math.pow(0.5 + 0.5 * Math.sin(t * (2.4 + kpRand01(i * 389) * 2.8) + i * 4.1), 2);
        const r = (4 + kpRand01(i * 409) * 8) * (0.45 + 0.65 * tw);
        drawSparkle4(sx, sy, r, (surf === 'bday_disco' && i % 2) ? bPal[i % bPal.length] : spkCol, tw * 0.85);
      }
    } else if (surf.startsWith('exp_')) {
      // V6.6 World-Locked Explainer, Paper, Whiteboard, Chalkboard, Notebook & Editorial Boards
      const cellHash = (cx, cy, k) => kpRand01((cx * 73856093) ^ (cy * 19349663) ^ (k * 83492791));

      // Helper: world-locked non-repeating paper fibers & pulp flecks
      const drawPaperFibers = (fiberCol, fleckCol, fiberCount, fleckCount, alpha) => {
        const cell = 380;
        const c0x = Math.floor(vx / cell) - 1, c1x = Math.ceil((vx + vw) / cell) + 1;
        const c0y = Math.floor(vy / cell) - 1, c1y = Math.ceil((vy + vh) / cell) + 1;
        ctx.save();
        ctx.lineCap = 'round';
        for (let cy = c0y; cy <= c1y; cy++) {
          for (let cx = c0x; cx <= c1x; cx++) {
            // Subtle organic tonal paper cloud per cell
            const tx = (cx + cellHash(cx, cy, 1)) * cell;
            const ty = (cy + cellHash(cx, cy, 2)) * cell;
            const tr = 130 + cellHash(cx, cy, 3) * 180;
            const tg = ctx.createRadialGradient(tx, ty, 6, tx, ty, tr);
            tg.addColorStop(0, fiberCol);
            tg.addColorStop(1, 'rgba(0,0,0,0)');
            ctx.globalAlpha = alpha * 0.22;
            ctx.fillStyle = tg;
            ctx.beginPath(); ctx.arc(tx, ty, tr, 0, Math.PI * 2); ctx.fill();

            // Fine organic fibers
            ctx.strokeStyle = fiberCol;
            ctx.lineWidth = 0.9;
            ctx.globalAlpha = alpha;
            for (let i = 0; i < fiberCount; i++) {
              const fx = (cx + cellHash(cx, cy, 10 + i * 4)) * cell;
              const fy = (cy + cellHash(cx, cy, 11 + i * 4)) * cell;
              const len = 7 + cellHash(cx, cy, 12 + i * 4) * 18;
              const ang = cellHash(cx, cy, 13 + i * 4) * Math.PI * 2;
              ctx.beginPath();
              ctx.moveTo(fx, fy);
              ctx.quadraticCurveTo(fx + Math.cos(ang + 0.4) * len * 0.5, fy + Math.sin(ang + 0.4) * len * 0.5, fx + Math.cos(ang) * len, fy + Math.sin(ang) * len);
              ctx.stroke();
            }

            // Tiny pulp specks
            ctx.fillStyle = fleckCol;
            ctx.globalAlpha = alpha * 1.15;
            for (let i = 0; i < fleckCount; i++) {
              const px = (cx + cellHash(cx, cy, 80 + i * 3)) * cell;
              const py = (cy + cellHash(cx, cy, 81 + i * 3)) * cell;
              const pr = 0.7 + cellHash(cx, cy, 82 + i * 3) * 1.4;
              ctx.beginPath(); ctx.arc(px, py, pr, 0, Math.PI * 2); ctx.fill();
            }
          }
        }
        ctx.restore();
      };

      if (surf === 'exp_whiteboard') {
        // Soft glossy dry-erase studio sheen
        const sheen = ctx.createLinearGradient(vx, vy, vx + vw, vy + vh);
        sheen.addColorStop(0, 'rgba(255,255,255,0.55)');
        sheen.addColorStop(0.45, 'rgba(226,232,240,0.12)');
        sheen.addColorStop(0.65, 'rgba(255,255,255,0.42)');
        sheen.addColorStop(1, 'rgba(203,213,225,0.22)');
        ctx.fillStyle = sheen;
        ctx.fillRect(vx, vy, vw, vh);
        // Ultra-faint alignment micro-dots (world-locked 64px)
        const step = 64;
        const sx0 = Math.floor(vx / step) * step, sy0 = Math.floor(vy / step) * step;
        ctx.fillStyle = 'rgba(148,163,184,0.28)';
        for (let y = sy0; y <= vy + vh + step; y += step) {
          for (let x = sx0; x <= vx + vw + step; x += step) {
            ctx.fillRect(x - 1, y - 1, 2, 2);
          }
        }
      } else if (surf === 'exp_chalkboard') {
        // Organic non-repeating chalk eraser smudges (world-locked)
        const cell = 420;
        const c0x = Math.floor(vx / cell) - 1, c1x = Math.ceil((vx + vw) / cell) + 1;
        const c0y = Math.floor(vy / cell) - 1, c1y = Math.ceil((vy + vh) / cell) + 1;
        for (let cy = c0y; cy <= c1y; cy++) {
          for (let cx = c0x; cx <= c1x; cx++) {
            for (let k = 0; k < 3; k++) {
              const sx = (cx + cellHash(cx, cy, k * 5 + 1)) * cell;
              const sy = (cy + cellHash(cx, cy, k * 5 + 2)) * cell;
              const sr = 90 + cellHash(cx, cy, k * 5 + 3) * 180;
              const g = ctx.createRadialGradient(sx, sy, 8, sx, sy, sr);
              g.addColorStop(0, 'rgba(235,245,238,0.065)');
              g.addColorStop(1, 'rgba(0,0,0,0)');
              ctx.fillStyle = g;
              ctx.beginPath(); ctx.arc(sx, sy, sr, 0, Math.PI * 2); ctx.fill();
            }
          }
        }
        // Subtle drifting chalk dust motes
        ctx.fillStyle = 'rgba(241,245,249,0.24)';
        for (let i = 0; i < 42; i++) {
          const dx = wrap(vx + kpRand01(i * 113 + 3) * vw + Math.sin(t * 0.6 + i) * 20, vx - 20, vw + 40);
          const dy = wrap(vy + kpRand01(i * 139 + 7) * vh + t * (6 + kpRand01(i * 173) * 10), vy - 20, vh + 40);
          ctx.beginPath(); ctx.arc(dx, dy, 0.9 + kpRand01(i * 197) * 1.6, 0, Math.PI * 2); ctx.fill();
        }
      } else if (surf === 'exp_paper') {
        drawPaperFibers('rgba(160,138,104,0.34)', 'rgba(130,108,78,0.32)', 10, 12, 0.42);
      } else if (surf === 'exp_notebook') {
        drawPaperFibers('rgba(165,155,135,0.24)', 'rgba(140,130,115,0.22)', 6, 6, 0.30);
        // World-locked college-ruled horizontal lines (44px)
        const lineStep = 44;
        const y0 = Math.floor(vy / lineStep) * lineStep;
        ctx.strokeStyle = 'rgba(56,189,248,0.32)';
        ctx.lineWidth = 1.25;
        ctx.beginPath();
        for (let y = y0; y <= vy + vh + lineStep; y += lineStep) {
          ctx.moveTo(vx, y); ctx.lineTo(vx + vw, y);
        }
        ctx.stroke();
        // Vertical red margin line at world x = 220 (plus subtle double rule)
        if (vx <= 230 && vx + vw >= 210) {
          ctx.strokeStyle = 'rgba(239,68,68,0.42)';
          ctx.lineWidth = 1.6;
          ctx.beginPath();
          ctx.moveTo(220, vy); ctx.lineTo(220, vy + vh);
          ctx.moveTo(226, vy); ctx.lineTo(226, vy + vh);
          ctx.stroke();
        }
      } else if (surf === 'exp_graph') {
        drawPaperFibers('rgba(100,130,155,0.16)', 'rgba(100,130,155,0.16)', 4, 4, 0.22);
        // Minor grid (32px)
        const minor = 32, major = 160;
        const x0 = Math.floor(vx / minor) * minor, y0 = Math.floor(vy / minor) * minor;
        ctx.strokeStyle = 'rgba(14,116,144,0.14)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        for (let x = x0; x <= vx + vw + minor; x += minor) { ctx.moveTo(x, vy); ctx.lineTo(x, vy + vh); }
        for (let y = y0; y <= vy + vh + minor; y += minor) { ctx.moveTo(vx, y); ctx.lineTo(vx + vw, y); }
        ctx.stroke();
        // Major grid (160px)
        const mx0 = Math.floor(vx / major) * major, my0 = Math.floor(vy / major) * major;
        ctx.strokeStyle = 'rgba(14,116,144,0.30)';
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        for (let x = mx0; x <= vx + vw + major; x += major) { ctx.moveTo(x, vy); ctx.lineTo(x, vy + vh); }
        for (let y = my0; y <= vy + vh + major; y += major) { ctx.moveTo(vx, y); ctx.lineTo(vx + vw, y); }
        ctx.stroke();
      } else if (surf === 'exp_dotgrid') {
        drawPaperFibers('rgba(155,142,118,0.22)', 'rgba(140,126,102,0.22)', 6, 6, 0.28);
        const step = 40;
        const x0 = Math.floor(vx / step) * step, y0 = Math.floor(vy / step) * step;
        ctx.fillStyle = 'rgba(100,116,139,0.36)';
        for (let y = y0; y <= vy + vh + step; y += step) {
          for (let x = x0; x <= vx + vw + step; x += step) {
            ctx.beginPath(); ctx.arc(x, y, 1.85, 0, Math.PI * 2); ctx.fill();
          }
        }
      } else if (surf === 'exp_kraft') {
        drawPaperFibers('rgba(82,52,24,0.42)', 'rgba(58,36,16,0.44)', 16, 18, 0.50);
        drawPaperFibers('rgba(245,222,185,0.32)', 'rgba(240,218,180,0.30)', 7, 8, 0.34);
      } else if (surf === 'exp_newsprint') {
        drawPaperFibers('rgba(90,82,68,0.32)', 'rgba(72,66,54,0.34)', 12, 16, 0.40);
        // Subtle editorial column rules (every 360px)
        const colW = 360;
        const cx0 = Math.floor(vx / colW) * colW;
        ctx.strokeStyle = 'rgba(71,65,56,0.16)';
        ctx.lineWidth = 1.2;
        ctx.beginPath();
        for (let x = cx0; x <= vx + vw + colW; x += colW) {
          ctx.moveTo(x, vy); ctx.lineTo(x, vy + vh);
        }
        ctx.stroke();
      }
    }
    ctx.restore();
  }

  function draw3DReferenceGrid(`,
  'defineWorldSpaceLiveBoardRenderer'
);

// V6.1. HYBRID UI + 100% NATIVE ANDROID MEDIACODEC/MEDIAMUXER EXPORT ENGINE!
engineJs = replaceExact(
  engineJs,
  "    const saveCheckpoints = getExportResumeEnabled();",
  `    if (window.KinePlotAndroid && window.KinePlotAndroid.supportsNativeExport && window.KinePlotAndroid.supportsNativeExport() && location.hostname === '127.0.0.1') {
      const rngN = rangeOverride || getActiveExportRange();
      const rStart = rngN.start, rDur = rngN.dur;
      const totalF = Math.max(1, Math.round(rDur * fps));
      const fnameN = \`detective-board-\${w}x\${h}-\${fps}fps.mp4\`;
      const thermalN = document.getElementById('exportThermalMode')?.value || 'balanced';
      let natSid = null;
      const expCanvasN = document.createElement('canvas');
      expCanvasN.width = w; expCanvasN.height = h;
      const expCtxN = expCanvasN.getContext('2d', { alpha: false });
      expCtxN.imageSmoothingEnabled = true; expCtxN.imageSmoothingQuality = 'high';
      let _wl = null;
      try { if (navigator.wakeLock) _wl = await navigator.wakeLock.request('screen'); } catch (_) {}
      try {
        statusEl.textContent = \`Starting Native HW H.264 (\${w}×\${h} @ \${fps}fps)...\`;
        const openR = await fetch('/__kp_native_export/open?w=' + w + '&h=' + h + '&fps=' + fps + '&bitrate=' + bitrate + '&name=' + encodeURIComponent(fnameN), { method: 'POST' });
        const openJ = await openR.json();
        if (!openR.ok || !openJ.ok || !openJ.id) {
          const e = new Error('Native HW encoder could not open session'); e._kpNoRetry = true; throw e;
        }
        natSid = openJ.id;

        const hasVOs = !state.cameraFX.voTrackMuted && state.voiceovers.some(v => !v.muted && voiceoverAudioCache.has(v.audioKey));
        const hasMus = hasAudibleMusics();
        const hasVidA = hasAudibleVideoClips();
        if (includeAudio && (state.cameraFX.sfxEnabled || hasVOs || hasMus || hasVidA)) {
          statusEl.textContent = 'Mixing SFX, Voiceover & Music into Native AAC...';
          try {
            const aBuf = await SFX.renderOfflineMix(rDur, 48000, rStart);
            if (aBuf && aBuf.length > 0) {
              const c0 = aBuf.getChannelData(0);
              const c1 = aBuf.numberOfChannels > 1 ? aBuf.getChannelData(1) : c0;
              const nS = aBuf.length;
              const pcm16 = new Int16Array(nS * 2);
              for (let si = 0; si < nS; si++) {
                let s0 = c0[si]; if (s0 > 1) s0 = 1; else if (s0 < -1) s0 = -1;
                let s1 = c1[si]; if (s1 > 1) s1 = 1; else if (s1 < -1) s1 = -1;
                pcm16[si * 2] = (s0 * 32767) | 0;
                pcm16[si * 2 + 1] = (s1 * 32767) | 0;
              }
              await fetch('/__kp_native_export/audio?id=' + encodeURIComponent(natSid) + '&sr=48000&ch=2', {
                method: 'POST', body: new Uint8Array(pcm16.buffer)
              });
            }
          } catch (aErr) { console.warn('Native AAC audio skipped:', aErr); }
        }

        statusEl.textContent = 'Preparing images & video clips...';
        await prepareMediaForExport();
        state.exporting = true;
        state.viewMode = 'cam';
        const hasExpVids = state.elements.some(e => e.type === 'video' && e.visible !== false && e.videoKey && videoCache.has(e.videoKey));
        const tWall0 = performance.now();
        let lastUi = 0;

        for (let i = 0; i < totalF; i++) {
          if (exportAborted) {
            statusEl.textContent = '⚠️ Export cancelled.';
            return;
          }
          const t = Math.min(rStart + rDur, rStart + i / fps);
          if (hasExpVids) await seekVideosForExport(t);
          if (window.__DBS_CARD_CACHE__ && i > 0 && (i % 45 === 0) && window.__DBS_CARD_CACHE__.size > 10) {
            for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
            window.__DBS_CARD_CACHE__.clear();
          }
          const cam = getCameraAt(t, true);
          renderFrame(expCtxN, w, h, t, cam, true);

          const jpgBlob = await new Promise(res => expCanvasN.toBlob(res, 'image/jpeg', 0.92));
          if (!jpgBlob) { const e = new Error('Frame capture failed'); e._kpNoRetry = true; throw e; }
          const frRes = await fetch('/__kp_native_export/frame?id=' + encodeURIComponent(natSid) + '&idx=' + i, {
            method: 'POST', body: jpgBlob
          });
          if (!frRes.ok) { const e = new Error('Native HW frame encode failed'); e._kpNoRetry = true; throw e; }

          const nowW = performance.now();
          if (nowW - lastUi >= 140 || i === totalF - 1) {
            lastUi = nowW;
            const pct = Math.min(98, Math.round(((i + 1) / totalF) * 100));
            const elap = Math.max(0.1, (nowW - tWall0) / 1000);
            const spd = (((i + 1) / elap) / fps).toFixed(1);
            const eta = Math.max(0, (totalF - (i + 1)) / Math.max(0.5, (i + 1) / elap)).toFixed(1);
            barEl.style.width = pct + '%';
            statusEl.textContent = \`⚡ Native HW H.264 (\${w}×\${h}) • \${pct}% • \${spd}× • ETA \${eta}s\`;
          }
          if (thermalN === 'cool') await new Promise(r => setTimeout(r, 8));
          else if (thermalN === 'balanced') await new Promise(r => setTimeout(r, 2));
        }

        statusEl.textContent = 'Finalizing Native MP4 to Downloads/KinePlot/...';
        for (const [, _ve] of videoCache.entries()) { try { if (_ve && _ve.el && !_ve.el.paused) _ve.el.pause(); } catch (_) {} }
        try { expCanvasN.width = 0; expCanvasN.height = 0; } catch (_) {}
        if (window.__DBS_CARD_CACHE__) {
          for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
          window.__DBS_CARD_CACHE__.clear();
        }
        const clRes = await fetch('/__kp_native_export/close?id=' + encodeURIComponent(natSid), { method: 'POST' });
        const clJson = await clRes.json().catch(() => ({}));
        natSid = null;
        if (!clRes.ok || !clJson.ok) {
          const e = new Error('Native MP4 finalize failed'); e._kpNoRetry = true; throw e;
        }
        const finalBytes = clJson.size || 0;
        barEl.style.width = '100%';
        statusEl.textContent = \`✅ MP4 Saved (Native HW)! \${totalF}/\${totalF} frames • \${fnameN} (\${(finalBytes / 1048576).toFixed(1)} MB)\`;
        window.__KP_LAST_EXPORT = { filename: fnameN, size: finalBytes, mime: 'video/mp4', kind: 'video', streamed: true };
        window.dispatchEvent(new CustomEvent('kineplot-export-ready', { detail: window.__KP_LAST_EXPORT }));
        document.getElementById('exportResumePrompt').style.display = 'none';
        return;
      } finally {
        try { if (natSid) { fetch('/__kp_native_export/abort?id=' + encodeURIComponent(natSid), { method: 'POST' }).catch(() => {}); natSid = null; } } catch (_) {}
        try { if (_wl) await _wl.release(); } catch (_) {}
        try { expCanvasN.width = 0; expCanvasN.height = 0; } catch (_) {}
        state.viewMode = prevMode;
        state.exporting = false;
        document.getElementById('startRenderBtn').disabled = false;
        setTimeout(() => {
          try { restoreMediaAfterExport(); } catch (_) {}
          if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(450);
        }, 400);
      }
    }
    const saveCheckpoints = window.__KP_MOBILE_SHELL ? false : getExportResumeEnabled();`,
  'v61HybridNativeMediaCodecExport'
);

// V4.24B. Never blindly re-launch a 2nd/3rd full export if finalization/save threw or user aborted
engineJs = replaceExact(
  engineJs,
  "          } catch (err) {\r\n            console.warn('Hardware WebCodecs MP4 error, auto-retrying with safe Software H.264:', err);",
  "          } catch (err) {\r\n            if (exportAborted || (err && err._kpNoRetry)) { document.getElementById('exportStatus').textContent = '⚠️ Export stopped: ' + (err && err.message ? err.message : 'Save error'); return; }\r\n            console.warn('Hardware WebCodecs MP4 error, auto-retrying with safe Software H.264:', err);",
  'noBlindRetryAfterFinalize'
);

// V4.23B. Native Constant-RAM Disk-Streaming MP4 Muxer (handles 10MB -> 2GB+ / multi-hour exports using ~4MB flat RAM!)
engineJs = replaceExact(
  engineJs,
  "    const target = new window.Mp4Muxer.ArrayBufferTarget();\r\n    const muxerOpts = {\r\n      target,\r\n      video: { codec: 'avc', width: w, height: h },\r\n      fastStart: 'in-memory',\r\n      firstTimestampBehavior: 'offset'\r\n    };",
  `    const _fnameOut = \`detective-board-\${w}x\${h}-\${fps}fps.mp4\`;
    let _diskStreamId = null;
    let _diskWriteChain = Promise.resolve();
    let _diskStreamErr = null;
    let _diskBytesWritten = 0;
    const _canDiskStream = Boolean(
      window.KinePlotAndroid && window.KinePlotAndroid.supportsDiskStream &&
      window.KinePlotAndroid.supportsDiskStream() && location.hostname === '127.0.0.1' &&
      window.Mp4Muxer && window.Mp4Muxer.StreamTarget
    );
    if (_canDiskStream) {
      try {
        const openRes = await fetch('/__kp_stream/open?name=' + encodeURIComponent(_fnameOut) + '&mime=video%2Fmp4', { method: 'POST' });
        const openJson = await openRes.json();
        if (openJson && openJson.ok && openJson.id) _diskStreamId = openJson.id;
      } catch (_) { _diskStreamId = null; }
    }
    const target = _diskStreamId
      ? new window.Mp4Muxer.StreamTarget({
          chunked: true,
          chunkSize: 1024 * 1024,
          onData: (data, position) => {
            if (_diskStreamErr || !_diskStreamId) return;
            const chunkCopy = new Uint8Array(data.buffer, data.byteOffset, data.byteLength).slice();
            _diskBytesWritten = Math.max(_diskBytesWritten, position + chunkCopy.byteLength);
            _diskWriteChain = _diskWriteChain.then(async () => {
              if (_diskStreamErr || !_diskStreamId) return;
              const resp = await fetch('/__kp_stream/write?id=' + encodeURIComponent(_diskStreamId) + '&pos=' + position, {
                method: 'POST',
                body: chunkCopy
              });
              if (!resp.ok) throw new Error('Disk stream write failed');
            }).catch((err) => { _diskStreamErr = err; });
          }
        })
      : new window.Mp4Muxer.ArrayBufferTarget();
    const muxerOpts = {
      target,
      video: { codec: 'avc', width: w, height: h },
      fastStart: _diskStreamId ? false : 'in-memory',
      firstTimestampBehavior: 'offset'
    };`,
  'nativeDiskStreamingMuxerTarget'
);

// V4.24C. Anti-Freeze Watchdogged MediaCodec Flush + Disk Stream Finalize (fixes 100% hang/freeze/crash on Android!)
engineJs = replaceExact(
  engineJs,
  "      statusEl.textContent = `Finalizing MP4 (${encodedVideoFrames}/${totalFrames} frames)...`;\r\n      videoEncoder.ondequeue = null;\r\n      await videoEncoder.flush();\r\n      try { if (videoEncoder.state !== 'closed') videoEncoder.close(); } catch (_) {}\r\n      muxer.finalize();\r\n\r\n      // Deliver & download MP4 IMMEDIATELY before any background IndexedDB cleanup!\r\n      const blob = new Blob([target.buffer], { type: 'video/mp4' });\r\n      const fname = `detective-board-${w}x${h}-${fps}fps.mp4`;\r\n      downloadBlob(blob, fname);\r\n      barEl.style.width = '100%';\r\n      statusEl.textContent = `✅ MP4 Complete! ${encodedVideoFrames}/${totalFrames} frames • ${fname} (${(blob.size / 1024 / 1024).toFixed(1)} MB)`;",
  `      statusEl.textContent = \`Finalizing MP4 (\${encodedVideoFrames}/\${totalFrames} frames)...\`;
      // 1. Pause all video decoders before MediaCodec EOS so hardware decoder & encoder never deadlock
      for (const [, _ve] of videoCache.entries()) {
        try { if (_ve && _ve.el && !_ve.el.paused) _ve.el.pause(); } catch (_) {}
      }
      videoEncoder.ondequeue = null;
      // 2. Drain remaining encodeQueue gently (up to 4s) before calling flush()
      const _drainStart = performance.now();
      while (videoEncoder.state === 'configured' && videoEncoder.encodeQueueSize > 0 && (performance.now() - _drainStart) < 4000) {
        await new Promise(r => setTimeout(r, 25));
      }
      // 3. Guard videoEncoder.flush() with a 10s watchdog so buggy Android MediaCodec EOS never hangs the phone
      if (videoEncoder.state === 'configured') {
        await Promise.race([
          videoEncoder.flush().catch(() => {}),
          new Promise(r => setTimeout(r, 10000))
        ]);
      }
      try { if (videoEncoder.state !== 'closed') videoEncoder.close(); } catch (_) {}
      // 4. Release export canvas & GPU card cache BEFORE mux/save so Android has maximum free RAM
      try { expCanvas.width = 0; expCanvas.height = 0; } catch (_) {}
      if (window.__DBS_CARD_CACHE__) {
        for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
        window.__DBS_CARD_CACHE__.clear();
      }
      await new Promise(r => setTimeout(r, 120));
      muxer.finalize();
      if (_diskStreamId) {
        statusEl.textContent = \`Saving MP4 to Downloads/KinePlot/...\`;
        await _diskWriteChain;
        if (_diskStreamErr) { _diskStreamErr._kpNoRetry = true; throw _diskStreamErr; }
        const closeRes = await fetch('/__kp_stream/close?id=' + encodeURIComponent(_diskStreamId) + '&name=' + encodeURIComponent(_fnameOut), { method: 'POST' });
        const closeJson = await closeRes.json().catch(() => ({}));
        if (!closeRes.ok || !closeJson.ok) {
          const e = new Error('Could not finalize MP4 in Downloads/KinePlot');
          e._kpNoRetry = true;
          throw e;
        }
        const finalBytes = (closeJson && closeJson.size > 0) ? closeJson.size : _diskBytesWritten;
        _diskStreamId = null;
        barEl.style.width = '100%';
        statusEl.textContent = \`✅ MP4 Saved! \${encodedVideoFrames}/\${totalFrames} frames • \${_fnameOut} (\${(finalBytes / 1024 / 1024).toFixed(1)} MB)\`;
        window.__KP_LAST_EXPORT = { filename: _fnameOut, size: finalBytes, mime: 'video/mp4', kind: 'video', streamed: true };
        window.dispatchEvent(new CustomEvent('kineplot-export-ready', { detail: window.__KP_LAST_EXPORT }));
      } else {
        const blob = new Blob([target.buffer], { type: 'video/mp4' });
        const fname = _fnameOut;
        downloadBlob(blob, fname);
        barEl.style.width = '100%';
        statusEl.textContent = \`✅ MP4 Complete! \${encodedVideoFrames}/\${totalFrames} frames • \${fname} (\${(blob.size / 1024 / 1024).toFixed(1)} MB)\`;
      }`,
  'finalizeNativeDiskStream'
);

// Native Android bridge for Save Project JSON
engineJs = replaceExact(
  engineJs,
  `    const blob = new Blob([JSON.stringify(data)], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'detective-board-project.json';
    a.click();`,
  `    const blob = new Blob([JSON.stringify(data)], { type: 'application/json' });
    if (kpNativeSaveBlob(blob, 'kineplot-project.json', false)) { showToast('Project saved to Downloads/KinePlot'); return; }
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'kineplot-project.json';
    a.click();`,
  'nativeBridgeSaveProjectJson'
);

// Wake renderer when refreshAllUI runs
engineJs = replaceExact(
  engineJs,
  "    scheduleAutoSave();\n  }\n\n  function setTool(tool)",
  "    scheduleAutoSave();\n    if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(750);\n  }\n\n  function setTool(tool)",
  'wakeOnRefreshAllUI'
);

// 8H. Android Hardware MediaCodec First Config + Safe Thermal-Paced WebCodecs Export + WakeLock + GPU Disposal
engineJs = replaceExact(
  engineJs,
  `  async function pickSupportedAvcConfig(w, h, fps, bitrate, forceSoftware = false, speedMode = 'fast') {
    // Fast mode prefers Baseline/Main profiles (no slow B-frames, 0 dropped frames);
    // Quality mode prefers High Profile. ALWAYS uses latencyMode:'quality' so WebCodecs NEVER drops frames!
    const highCodecs = [
      'avc1.640034', 'avc1.640033', 'avc1.640032', 'avc1.64002a', 'avc1.640028',
      'avc1.4d0033', 'avc1.4d002a', 'avc1.420033', 'avc1.42002a', 'avc1.42001f'
    ];
    const fastCodecs = w > 1920
      ? ['avc1.420033', 'avc1.4d0033', 'avc1.640033', 'avc1.640034', 'avc1.640032']
      : ['avc1.42002a', 'avc1.4d002a', 'avc1.64002a', 'avc1.640028', 'avc1.42001f'];
    const codecs = speedMode === 'quality' ? highCodecs : fastCodecs;
    for (const codec of codecs) {
      if (!forceSoftware) {
        const cfg = {
          codec,
          width: w,
          height: h,
          bitrate,
          bitrateMode: 'variable',
          latencyMode: 'quality',
          framerate: fps,
          hardwareAcceleration: 'prefer-hardware'
        };
        try {
          const sup = await VideoEncoder.isConfigSupported(cfg);
          if (sup && sup.supported) return sup.config || cfg;
        } catch (_) {}
      }
      const swCfg = {
        codec,
        width: w,
        height: h,
        bitrate,
        latencyMode: 'quality',
        framerate: fps,
        hardwareAcceleration: forceSoftware ? 'prefer-software' : 'no-preference'
      };
      try {
        const sup = await VideoEncoder.isConfigSupported(swCfg);
        if (sup && sup.supported) return sup.config || swCfg;
      } catch (_) {}
    }
    return null;
  }`,
  `  async function pickSupportedAvcConfig(w, h, fps, bitrate, forceSoftware = false, speedMode = 'fast') {
    const isMob = !!window.__KP_MOBILE_SHELL;
    const highCodecs = [
      'avc1.640034', 'avc1.640033', 'avc1.640032', 'avc1.64002a', 'avc1.640028',
      'avc1.4d0033', 'avc1.4d002a', 'avc1.420033', 'avc1.42002a', 'avc1.42001f'
    ];
    const fastCodecs = w > 1920
      ? ['avc1.420033', 'avc1.4d0033', 'avc1.640033', 'avc1.640034', 'avc1.640032']
      : ['avc1.42002a', 'avc1.4d002a', 'avc1.42001f', 'avc1.4d001f', 'avc1.64002a', 'avc1.640028'];
    const _prof = window.__KP_DEVICE_PROFILE || {};
    const _proven = w >= 3840 ? _prof.hwCodec4k : (w >= 2560 ? _prof.hwCodec2k : _prof.hwCodec1080);
    const baseList = (speedMode === 'quality' && !isMob) ? highCodecs : fastCodecs;
    const codecs = _proven ? [_proven, ...baseList.filter(c => c !== _proven)] : baseList;
    if (isMob) {
      const safeCap = w >= 3840 ? 22000000 : (w >= 2560 ? 14000000 : 12000000);
      bitrate = Math.min(bitrate, safeCap);
    }
    for (const codec of codecs) {
      if (!forceSoftware) {
        const hwCandidates = [
          { codec, width: w, height: h, bitrate, framerate: fps, latencyMode: 'quality', hardwareAcceleration: 'prefer-hardware' },
          { codec, width: w, height: h, bitrate, bitrateMode: 'variable', framerate: fps, hardwareAcceleration: 'prefer-hardware' }
        ];
        for (const cfg of hwCandidates) {
          try {
            const sup = await VideoEncoder.isConfigSupported(cfg);
            if (sup && sup.supported) return sup.config || cfg;
          } catch (_) {}
        }
      }
      const swCfg = {
        codec,
        width: w,
        height: h,
        bitrate,
        latencyMode: 'quality',
        framerate: fps,
        hardwareAcceleration: forceSoftware ? 'prefer-software' : 'no-preference'
      };
      try {
        const sup = await VideoEncoder.isConfigSupported(swCfg);
        if (sup && sup.supported) return sup.config || swCfg;
      } catch (_) {}
    }
    return null;
  }`,
  'androidHwMediaCodecAvcConfig'
);

// Cooperative yield inside AudioEncoder loop (prevents Android UI freeze on long audio tracks)
engineJs = replaceExact(
  engineJs,
  `            audioEncoder.encode(ad);
            ad.close();
          }
          await audioEncoder.flush();`,
  `            audioEncoder.encode(ad);
            ad.close();
            if (((offset / frameSize) & 31) === 31) {
              if (exportAborted) break;
              await new Promise(r => setTimeout(r, 0));
            }
          }
          await audioEncoder.flush();`,
  'cooperativeAudioEncodeYield'
);

// Mobile-safe MediaCodec queue depth + Screen WakeLock + Thermal-Paced Frame Loop + GPU Cleanup
engineJs = replaceExact(
  engineJs,
  `    const hasExportVideos = state.elements.some(e => e.type === 'video' && e.visible !== false && e.videoKey);
    const ckptInterval = keyInterval * 4; // Checkpoint every ~8s (4x fewer GPU pipeline flushes!)
    const maxQueueDepth = w >= 3840 ? 4 : 6; // Safe for NVENC / Intel QuickSync / VideoToolbox surface pools`,
  `    const hasExportVideos = state.elements.some(e => e.type === 'video' && e.visible !== false && e.videoKey);
    const ckptInterval = keyInterval * 4;
    const isMobExp = !!window.__KP_MOBILE_SHELL;
    const thermalMode = document.getElementById('exportThermalMode')?.value || (isMobExp ? 'balanced' : 'turbo');
    const maxQueueDepth = isMobExp ? ((w >= 2560 || hasExportVideos) ? 1 : 2) : (w >= 3840 ? 4 : 6); // Strict stall-free MediaCodec queue cap
    let _wakeLock = null;
    try { if (navigator.wakeLock && navigator.wakeLock.request) _wakeLock = await navigator.wakeLock.request('screen'); } catch (_) {}`,
  'androidExportQueueAndWakeLock'
);

engineJs = replaceExact(
  engineJs,
  `      for (let i = startFrame; i < totalFrames; i++) {
        if (exportAborted || encErr) break;
        const t = rangeStart + (i / fps);
        if (hasExportVideos) await seekVideosForExport(t);
        const cam = getCameraAt(t, true);
        renderFrame(expCtx, w, h, t, cam, true);`,
  `      for (let i = startFrame; i < totalFrames; i++) {
        if (exportAborted || encErr) break;
        // Anti-Freeze MediaCodec Queue Drain + 5s Stall Watchdog
        if (isMobExp && encoder.encodeQueueSize >= maxQueueDepth) {
          const _qWait0 = performance.now();
          while (!exportAborted && !encErr && encoder.encodeQueueSize >= maxQueueDepth) {
            await new Promise(r => setTimeout(r, 16));
            if (performance.now() - _qWait0 > 5000) {
              encErr = new Error('Hardware encoder stalled — try a lower resolution or Cool thermal mode');
              break;
            }
          }
          if (exportAborted || encErr) break;
        }
        // Periodic GPU card cache flush during 2K/4K or video-layer mobile export so RAM stays rock-flat
        if (isMobExp && (w >= 2560 || hasExportVideos) && i > startFrame && (i % 30 === 0) && window.__DBS_CARD_CACHE__) {
          for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
          window.__DBS_CARD_CACHE__.clear();
        }
        const _fT0 = performance.now();
        const t = rangeStart + (i / fps);
        if (hasExportVideos) await seekVideosForExport(t);
        const cam = getCameraAt(t, true);
        renderFrame(expCtx, w, h, t, cam, true);`,
  'exportFrameTimerStart'
);

engineJs = replaceExact(
  engineJs,
  `        const nowWall = performance.now();
        if (nowWall - lastUiUpdate >= 220 || i === totalFrames - 1) {
          lastUiUpdate = nowWall;
          const doneFrames = (i + 1) - startFrame;
          const elapsedSec = Math.max(0.05, (nowWall - renderWallStart) / 1000);
          const encFps = doneFrames / elapsedSec;
          const speedX = (encFps / fps).toFixed(1);
          const remSec = Math.max(0, (totalFrames - (i + 1)) / Math.max(1, encFps));
          const pct = Math.min(99, Math.round(((i + 1) / totalFrames) * 100));
          barEl.style.width = \`\${pct}%\`;
          statusEl.textContent = \`⚡ Encoding H.264 MP4 (\${w}×\${h}) • \${pct}% • \${speedX}× speed • ETA \${remSec.toFixed(1)}s\`;
          await new Promise(r => setTimeout(r, 0));
        }`,
  `        const nowWall = performance.now();
        const _fMs = nowWall - _fT0;
        const _needUi = (nowWall - lastUiUpdate >= 160 || i === totalFrames - 1);
        if (_needUi) {
          lastUiUpdate = nowWall;
          const doneFrames = (i + 1) - startFrame;
          const elapsedSec = Math.max(0.05, (nowWall - renderWallStart) / 1000);
          const encFps = doneFrames / elapsedSec;
          const speedX = (encFps / fps).toFixed(1);
          const remSec = Math.max(0, (totalFrames - (i + 1)) / Math.max(1, encFps));
          const pct = Math.min(99, Math.round(((i + 1) / totalFrames) * 100));
          barEl.style.width = \`\${pct}%\`;
          const encTag = forceSoftware ? 'SW H.264' : 'HW H.264';
          statusEl.textContent = \`⚡ \${encTag} (\${w}×\${h}) • \${pct}% • \${speedX}× • ETA \${remSec.toFixed(1)}s\`;
        }
        // Anti-Freeze Adaptive Thermal Governor: keeps phone cool & responsive even on 2GB / multi-hour video renders
        if (isMobExp) {
          const vidPad = hasExportVideos ? 10 : 0;
          const slowExtra = _fMs > 32 ? Math.min(48, Math.round(_fMs * 0.45)) : 0;
          if (thermalMode === 'cool') {
            await new Promise(r => setTimeout(r, Math.max(20, Math.min(64, Math.round(_fMs * 0.55) + vidPad + slowExtra))));
          } else if (thermalMode === 'balanced') {
            await new Promise(r => setTimeout(r, Math.max(10 + vidPad, Math.min(52, 10 + vidPad + slowExtra))));
          } else {
            await new Promise(r => setTimeout(r, Math.max(6 + Math.round(vidPad * 0.5), slowExtra)));
          }
          // Backpressure on 4MB disk stream writes so JS heap never grows above 4MB
          if (_diskStreamId && (i % 15 === 0)) { await _diskWriteChain; }
        } else if (_needUi) {
          await new Promise(r => setTimeout(r, 0));
        }`,
  'exportThermalPacingLoop'
);

engineJs = replaceExact(
  engineJs,
  `    } finally {
      state.viewMode = prevMode;
      state.exporting = false;
      document.getElementById('startRenderBtn').disabled = false;
    }`,
  `    } finally {
      try { if (_diskStreamId) { fetch('/__kp_stream/abort?id=' + encodeURIComponent(_diskStreamId), { method: 'POST' }).catch(() => {}); _diskStreamId = null; } } catch (_) {}
      try { if (_wakeLock) await _wakeLock.release(); } catch (_) {}
      try { expCanvas.width = 0; expCanvas.height = 0; } catch (_) {}
      if (window.__DBS_CARD_CACHE__) {
        for (const _v of window.__DBS_CARD_CACHE__.values()) { try { _v.canvas.width = 0; _v.canvas.height = 0; } catch (_) {} }
        window.__DBS_CARD_CACHE__.clear();
      }
      state.viewMode = prevMode;
      state.exporting = false;
      document.getElementById('startRenderBtn').disabled = false;
      setTimeout(() => {
        try { restoreMediaAfterExport(); } catch (_) {}
        if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(450);
      }, 450);
    }`,
  'exportGpuCleanupAndWake'
);

const bootNeedle = "if (!resumed) {\n      loadTemplate('truecrime');\n    }\n    setStudioMode(state.studioMode || '2d');";
const bootReplacement = `const kp = window.__KP_PARAMS || {};
    if (!resumed || kp.forceNew) {
      const wantTpl = kp.template && kp.template !== 'blank' ? kp.template : (kp.forceNew ? 'blank' : 'truecrime');
      loadTemplate(wantTpl);
      if (kp.ratio && ASPECTS[kp.ratio]) {
        state.aspect = kp.ratio;
        const aSel = document.getElementById('aspectSelect');
        if (aSel) aSel.value = kp.ratio;
      }
      if (kp.res) {
        const rh = parseInt(String(kp.res).replace(/[^0-9]/g, ''), 10);
        if ([720, 1080, 1440, 2160].includes(rh)) {
          state.resHeight = rh;
          const rSel = document.getElementById('resSelect');
          if (rSel) rSel.value = String(rh);
        }
      }
      if (kp.fps) {
        const fv = parseInt(kp.fps, 10);
        if ([24, 30, 60].includes(fv)) {
          state.fps = fv;
          const fSel = document.getElementById('fpsSelect');
          if (fSel) fSel.value = String(fv);
        }
      }
      if (kp.surface && !kp.template) {
        state.board.surface = kp.surface;
        surfaceCacheKey = '';
      }
      if (kp.engine === '3D' || kp.engine === '2D') {
        state.studioMode = kp.engine.toLowerCase();
      }
      if (wantTpl && wantTpl !== 'blank' && state.currentTime === 0) {
        state.currentTime = +Math.min(3.0, state.duration * 0.25).toFixed(2);
      }
      refreshAllUI();
      updatePlayheadUI();
      resizeStageCanvas();
    }
    setStudioMode(state.studioMode || (kp.engine === '2D' ? '2d' : '3d'));
    window.__KP_ENGINE = {
      saveNow: () => { try { saveAutoSaveNow(); } catch (_) {} },
      resize: () => { try { resizeStageCanvas(); } catch (_) {} },
      getState: () => state,
      setTab: (tabName) => {
        state.activeTab = tabName;
        document.querySelectorAll('.tab').forEach(t => t.classList.toggle('active', t.dataset.tab === tabName));
        renderInspector();
      },
      selectSingleItem,
      selectSingleElement,
      focusCameraOnSelected,
      splitSelectedAtPlayhead,
      duplicateSelected,
      deleteSelected,
      deleteSelectedOrKf: () => {
        const hasKf = Boolean(state.selectedElKfId || state.selectedMusicKfId || state.selectedKfId ||
          (state.selectedElKfs && state.selectedElKfs.length) ||
          (state.selectedMusicKfs && state.selectedMusicKfs.length));
        if (hasKf) {
          window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Backspace', code: 'Backspace', bubbles: true }));
        } else {
          deleteSelected();
        }
      },
      groupSelectedElements,
      ungroupSelected,
      alignGroupMemberEnds,
      autoChoreograph,
      getSelectedElementsList,
      getSelectedItemsList,
      upsertElementKeyframe,
      applyElementAnimatedProp,
      getElementPoseAt,
      setTool,
      openQuickEditMenu,
      closeQuickEditMenu,
      undo,
      redo,
      refreshAllUI,
      renderTimeline,
      renderLayers,
      renderInspector,
      getCameraAt,
      upsertCameraKeyframeAtCurrent,
      getActiveCamera,
      getTimelineZoom: () => PX_PER_SEC,
      setTimelineZoom: (px) => { PX_PER_SEC = Math.max(0.25, Math.min(420, px)); renderTimeline(); },
      addTimelineMarker,
      jumpTimelineMarker,
      invalidateSurface: () => { surfaceCacheKey = ''; },
      showToast,
      swapOptimizedVideo: (vKey, proxyBlob, proxyUrl, newName, origFile) => {
        const entry = videoCache.get(vKey);
        if (!entry) return;
        if (!entry.exportUrl) {
          entry.exportUrl = entry.url;
          entry.exportBlob = origFile || (mediaBlobCache.get(vKey)?.blob) || null;
        }
        entry.proxyBlob = proxyBlob;
        entry.proxyUrl = proxyUrl;
        entry.url = proxyUrl;
        if (entry.el && !state.exporting) {
          const curT = entry.el.currentTime || 0;
          entry.el.src = proxyUrl;
          entry.el.addEventListener('loadedmetadata', () => {
            try { entry.el.currentTime = Math.min(entry.el.duration || curT, curT); } catch (_) {}
            if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(600);
          }, { once: true });
        }
      },
      resetCamera: () => {
        if (state.viewMode === 'edit') {
          Object.assign(state.editCam, { x: 960, y: 540, z: 500, pitch: 0, yaw: 0, rot: 0, zoom: 0.96 });
        } else {
          upsertCameraKeyframeAtCurrent({ x: 960, y: 540, z: 500, focusRange: 800, fadeRange: 300, pitch: 0, yaw: 0, zoom: 0.96, rot: 0, fov: 500, ease: 'easeInOutCubic' }, true, false);
        }
        refreshAllUI();
        showToast('↺ Camera Reset');
      }
    };
    window.dispatchEvent(new CustomEvent('kineplot-engine-ready'));`;

engineJs = replaceExact(engineJs, bootNeedle, bootReplacement, 'bootStudioParamsAndAPI');

// ============================================================
// 2. PRO STUDIO MOBILE SHELL HTML & DESIGN SYSTEM
// ============================================================
const mobileHtml = `<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover" />
<meta name="theme-color" content="#08090C" id="metaThemeColor" />
<meta name="mobile-web-app-capable" content="yes" />
<meta name="apple-mobile-web-app-capable" content="yes" />
<title>KinePlot Studio — 2D & 3D Board Editor</title>
<link rel="manifest" href="manifest.json" />
<link rel="icon" type="image/png" sizes="192x192" href="icon-192.png" />
<link rel="apple-touch-icon" href="icon-192.png" />
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Bebas+Neue&family=Caveat:wght@600;700&family=Cinzel:wght@700;900&family=Inter:wght@400;500;600;700;800&family=JetBrains+Mono:wght@400;600;700&family=Noto+Sans+Devanagari:wght@600;800&family=Oswald:wght@600;700&family=Playfair+Display:ital,wght@0,700;0,900;1,700&family=Plus+Jakarta+Sans:wght@600;700;800&family=Space+Grotesk:wght@600;700&family=Special+Elite&display=swap" rel="stylesheet" media="print" onload="this.media='all'" />
<script src="vendor/mp4-muxer.js"></script>
<style>
  :root {
    --bg-0: #07080B;
    --bg-1: #0D0F14;
    --bg-2: #141820;
    --bg-3: #1C212C;
    --bg-elev: #191D27;
    --border: rgba(255, 255, 255, 0.08);
    --border-hi: rgba(255, 255, 255, 0.16);
    --text-0: #F4F6FA;
    --text-1: #9DA6B8;
    --text-2: #646D80;
    --accent: #E5383B;
    --accent-hi: #F24C4F;
    --accent-soft: rgba(229, 56, 59, 0.16);
    --amber: #E9A84C;
    --cyan: #4CC2FF;
    --cyan-soft: rgba(76, 194, 255, 0.15);
    --green: #22C55E;
    --purple: #A855F7;
    --invert-bg: #F4F6FA;
    --invert-fg: #07080B;
    --radius: 10px;
    --stage-bg: radial-gradient(circle at 28% 15%, #161922 0%, #050609 72%);
    --font-display: 'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, sans-serif;
    --font-body: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
    --font-mono: 'JetBrains Mono', ui-monospace, monospace;
    --safe-top: env(safe-area-inset-top, 0px);
    --safe-bottom: env(safe-area-inset-bottom, 0px);
  }

  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; user-select: none; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overscroll-behavior: none;
    background: var(--bg-0); color: var(--text-0);
    font-family: var(--font-body); font-size: 11.5px;
    overflow: hidden; -webkit-font-smoothing: antialiased;
  }
  input, textarea, select { user-select: text; font-family: inherit; color: var(--text-0); }

  /* Subtle Pro Dark Scrollbars Everywhere (Zero White OS Bars!) */
  ::-webkit-scrollbar { width: 4px; height: 4px; }
  ::-webkit-scrollbar-track { background: transparent; }
  ::-webkit-scrollbar-thumb { background: rgba(255,255,255,0.14); border-radius: 99px; }
  ::-webkit-scrollbar-thumb:hover { background: rgba(255,255,255,0.26); }

  /* =========================================================
     DESKTOP PHONE FRAME + NATIVE ANDROID FULLSCREEN SHELL
     ========================================================= */
  .kp-stage-shell {
    width: 100%; height: 100%;
    display: flex; align-items: center; justify-content: center; gap: 32px;
    background: var(--stage-bg); padding: 14px;
  }
  .kp-phone-shell {
    position: relative;
    width: 394px; height: min(856px, calc(100vh - 24px));
    border-radius: 46px; padding: 9px;
    background: linear-gradient(155deg, #2D313D 0%, #13151C 48%, #232732 100%);
    box-shadow: 0 36px 90px rgba(0,0,0,0.62), 0 0 0 1px rgba(255,255,255,0.12) inset, 0 0 0 2px #050608;
    flex-shrink: 0; transition: width 0.24s ease, height 0.24s ease;
  }
  .kp-phone-shell.landscape {
    width: min(890px, calc(100vw - 332px));
    height: min(440px, calc(100vh - 28px));
  }
  .kp-phone-screen {
    position: relative; width: 100%; height: 100%;
    border-radius: 37px; overflow: hidden;
    background: var(--bg-0); display: flex; flex-direction: column;
  }

  .android-status {
    height: 28px; padding: 0 22px;
    display: flex; align-items: center; justify-content: space-between;
    font-size: 11px; font-weight: 600; color: var(--text-0);
    background: var(--bg-0); flex-shrink: 0; position: relative; z-index: 20;
  }
  .punch-hole {
    position: absolute; left: 50%; top: 7px; transform: translateX(-50%);
    width: 12px; height: 12px; border-radius: 50%; background: #020305;
  }
  .status-right { display: flex; align-items: center; gap: 5px; opacity: 0.8; }
  .status-right svg { width: 12px; height: 12px; }

  body.mobile-native .kp-stage-shell { padding: 0; background: var(--bg-0); }
  body.mobile-native .kp-desktop-panel { display: none !important; }
  body.mobile-native .kp-phone-shell {
    width: 100vw !important; height: 100dvh !important; max-height: none;
    border-radius: 0 !important; padding: 0 !important; box-shadow: none !important; background: var(--bg-0) !important;
  }
  body.mobile-native .kp-phone-screen { border-radius: 0 !important; }
  body.mobile-native .android-status, body.mobile-native .android-gesture { display: none; }
  body.mobile-native .studio-topbar { padding-top: calc(5px + var(--safe-top)); }

  @media (max-width: 820px), ((orientation: landscape) and (max-height: 540px)) {
    .kp-stage-shell { padding: 0; background: var(--bg-0); }
    .kp-desktop-panel { display: none !important; }
    .kp-phone-shell {
      width: 100vw !important; height: 100dvh !important; max-height: none;
      border-radius: 0 !important; padding: 0 !important; box-shadow: none !important; background: var(--bg-0) !important;
    }
    .kp-phone-screen { border-radius: 0 !important; }
    .android-status, .android-gesture { display: none; }
    .studio-topbar { padding-top: calc(4px + var(--safe-top)); }
  }

  .exit-native-btn {
    position: fixed; bottom: calc(64px + var(--safe-bottom)); right: 12px; z-index: 260; display: none;
    background: rgba(12,14,20,0.92); color: #fff; border: 1px solid rgba(255,255,255,0.22);
    padding: 6px 11px; border-radius: 99px; font-size: 10.5px; font-weight: 600; cursor: pointer;
    box-shadow: 0 8px 24px rgba(0,0,0,0.5);
  }
  body.mobile-native.desktop-override .exit-native-btn { display: inline-flex; }

  /* Desktop Companion Panel */
  .kp-desktop-panel {
    width: 296px; max-height: calc(100vh - 36px);
    overflow-y: auto;
    background: var(--bg-1); border: 1px solid var(--border);
    border-radius: 22px; padding: 17px;
    display: flex; flex-direction: column; gap: 12px;
    box-shadow: 0 24px 60px rgba(0,0,0,0.4);
  }
  .dp-pill {
    font-family: var(--font-mono); font-size: 9px; font-weight: 700;
    letter-spacing: 0.1em; text-transform: uppercase;
    color: var(--green); background: rgba(34,197,94,0.14);
    padding: 4px 9px; border-radius: 99px; width: fit-content;
  }
  .dp-h { margin: 6px 0 3px; font-family: var(--font-display); font-size: 18px; font-weight: 800; letter-spacing: -0.025em; }
  .dp-p { margin: 0; font-size: 11.5px; line-height: 1.5; color: var(--text-1); }
  .dp-lbl { font-family: var(--font-mono); font-size: 9px; font-weight: 600; letter-spacing: 0.1em; text-transform: uppercase; color: var(--text-2); margin-bottom: 5px; }
  .dp-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
  .dp-btn {
    border: 1px solid var(--border); background: var(--bg-2); color: var(--text-0);
    border-radius: 9px; padding: 8px; font-size: 11px; font-weight: 600;
    cursor: pointer; text-decoration: none; text-align: center;
  }
  .dp-btn:hover { border-color: var(--border-hi); background: var(--bg-3); }
  .dp-btn.active { border-color: var(--accent); background: var(--accent-soft); color: #FCA5A5; }
  .dp-btn.solid { width: 100%; background: var(--invert-bg); color: var(--invert-fg); border-color: transparent; font-weight: 700; display: block; }
  .dp-note { font-size: 11px; line-height: 1.5; color: var(--text-1); background: var(--bg-2); border: 1px solid var(--border); border-radius: 11px; padding: 10px 11px; }

  /* =========================================================
     PRO STUDIO CONTROLS: BUTTONS, SELECTS, SLIDERS, SWITCHES
     ========================================================= */
  .app {
    flex: 1; min-height: 0; width: 100%;
    display: flex; flex-direction: column;
    position: relative; overflow: hidden;
  }

  .btn {
    background: var(--bg-2); color: var(--text-0);
    border: 1px solid var(--border); border-radius: 8px;
    padding: 6px 10px; font-size: 10.5px; font-weight: 600;
    cursor: pointer; display: inline-flex; align-items: center; gap: 5px;
    white-space: nowrap; transition: all 0.14s ease; flex-shrink: 0;
  }
  .btn:hover { background: var(--bg-3); border-color: var(--border-hi); }
  .btn:active { transform: scale(0.96); }
  .btn.sm { padding: 4.5px 8px; font-size: 10px; border-radius: 7px; }
  .btn.primary { background: var(--accent); border-color: var(--accent); color: #fff; font-weight: 700; box-shadow: 0 4px 14px rgba(229,56,59,0.28); }
  .btn.amber { background: rgba(233,168,76,0.14); border-color: rgba(233,168,76,0.42); color: #FCD34D; }
  .btn.cyan { background: var(--cyan-soft); border-color: rgba(76,194,255,0.42); color: #BAE6FD; }
  .btn.active { background: var(--invert-bg); border-color: transparent; color: var(--invert-fg); font-weight: 700; }
  .btn.rec-active { background: rgba(229,56,59,0.28); border-color: rgba(229,56,59,0.75); color: #fff; box-shadow: 0 0 10px rgba(229,56,59,0.45); }
  .btn.lock2d-active { background: rgba(245,158,11,0.28) !important; border-color: #fbbf24 !important; color: #fef08a !important; box-shadow: 0 0 10px rgba(245,158,11,0.45); }

  /* Crisp Obsidian Text & Number Inputs */
  input[type="text"], input[type="number"], textarea {
    background: #0B0D12; color: var(--text-0);
    border: 1px solid var(--border-hi); border-radius: 9px;
    padding: 7px 9px; font-size: 11px; font-weight: 500; outline: none;
    transition: border-color 0.15s, box-shadow 0.15s;
  }
  input[type="text"]:focus, input[type="number"]:focus, textarea:focus {
    border-color: var(--cyan); box-shadow: 0 0 0 2px rgba(76,194,255,0.15);
  }
  textarea { width: 100%; min-height: 52px; resize: vertical; line-height: 1.45; }

  /* Custom Obsidian Pill Trigger for ALL <select> (Intercepted — Never Opens OS Dropdown!) */
  select {
    appearance: none; -webkit-appearance: none;
    background-color: #131720;
    background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='14' height='14' viewBox='0 0 24 24' fill='none' stroke='%239DA6B8' stroke-width='2.4' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpolyline points='6 9 12 15 18 9'/%3E%3C/svg%3E");
    background-repeat: no-repeat;
    background-position: right 9px center;
    color: var(--text-0);
    border: 1px solid var(--border-hi);
    border-radius: 9px;
    padding: 7px 28px 7px 10px;
    font-size: 11px; font-weight: 600;
    cursor: pointer; outline: none;
    white-space: nowrap; text-overflow: ellipsis; overflow: hidden;
    transition: border-color 0.14s, background-color 0.14s;
  }
  select:hover, select:active { background-color: var(--bg-3); border-color: rgba(76,194,255,0.45); }

  /* Pro NLE Filled-Track Range Sliders */
  input[type="range"] {
    -webkit-appearance: none; appearance: none;
    width: 100%; height: 22px; background: transparent; cursor: pointer; margin: 0;
    --pct: 50%;
  }
  input[type="range"]::-webkit-slider-runnable-track {
    height: 5px; border-radius: 99px;
    background: linear-gradient(90deg, var(--cyan) 0%, var(--cyan) var(--pct), rgba(255,255,255,0.12) var(--pct), rgba(255,255,255,0.12) 100%);
  }
  input[type="range"]::-webkit-slider-thumb {
    -webkit-appearance: none; appearance: none;
    width: 16px; height: 16px; border-radius: 50%;
    background: #FFFFFF; border: 2px solid #0B0D12;
    box-shadow: 0 2px 7px rgba(0,0,0,0.6), 0 0 0 1px rgba(76,194,255,0.5);
    margin-top: -5.5px; transition: transform 0.1s;
  }
  input[type="range"]:active::-webkit-slider-thumb { transform: scale(1.18); background: var(--cyan); }

  /* True Animated Pill Toggle Switches for All Checkboxes */
  input[type="checkbox"] {
    -webkit-appearance: none; appearance: none;
    width: 34px; height: 19px; border-radius: 99px;
    background: rgba(255,255,255,0.14); border: 1px solid rgba(255,255,255,0.16);
    position: relative; cursor: pointer; flex-shrink: 0;
    transition: background 0.18s ease, border-color 0.18s ease; margin: 0;
  }
  input[type="checkbox"]::after {
    content: ""; position: absolute; top: 2px; left: 2px;
    width: 13px; height: 13px; border-radius: 50%;
    background: #CBD5E1; transition: transform 0.18s cubic-bezier(0.2, 0.9, 0.3, 1), background 0.18s;
    box-shadow: 0 1px 3px rgba(0,0,0,0.45);
  }
  input[type="checkbox"]:checked {
    background: var(--cyan); border-color: var(--cyan);
  }
  input[type="checkbox"]:checked::after {
    transform: translateX(15px); background: #06080B;
  }

  /* Sleek Studio Color Swatch Inputs */
  input[type="color"] {
    -webkit-appearance: none; appearance: none;
    width: 100%; height: 31px; border: 1px solid var(--border-hi);
    background: #131720; border-radius: 9px; padding: 3px; cursor: pointer;
  }
  input[type="color"]::-webkit-color-swatch-wrapper { padding: 0; }
  input[type="color"]::-webkit-color-swatch { border: none; border-radius: 6px; }

  /* Segmented Pill Controls (Project & Export) */
  .kp-seg {
    display: flex; background: #0A0C10; border: 1px solid var(--border);
    border-radius: 10px; padding: 3px; gap: 3px; width: 100%;
  }
  .kp-seg-btn {
    flex: 1; min-width: 0; border: none; background: transparent; color: var(--text-1);
    font-family: var(--font-body); font-size: 10.5px; font-weight: 600;
    padding: 6.5px 4px; border-radius: 7px; cursor: pointer;
    text-align: center; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    transition: all 0.15s ease;
  }
  .kp-seg-btn:hover { color: var(--text-0); }
  .kp-seg-btn.active {
    background: var(--bg-3); color: #FFFFFF; font-weight: 700;
    box-shadow: 0 2px 8px rgba(0,0,0,0.45), inset 0 0 0 1px rgba(255,255,255,0.12);
  }
  .kp-seg-btn.active.accent {
    background: var(--cyan-soft); color: #BAE6FD;
    box-shadow: inset 0 0 0 1px rgba(76,194,255,0.45);
  }

  /* 1. TOP BAR */
  .studio-topbar {
    height: 44px; padding: 0 9px;
    background: var(--bg-0); border-bottom: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between; gap: 4px;
    flex-shrink: 0; z-index: 25;
  }
  .tb-left, .tb-right { display: flex; align-items: center; gap: 4px; min-width: 0; }
  .tb-icon {
    width: 30px; height: 30px; border-radius: 8px;
    border: 1px solid var(--border); background: var(--bg-1);
    color: var(--text-0); display: inline-flex; align-items: center; justify-content: center;
    cursor: pointer; flex-shrink: 0; font-size: 13px; padding: 0;
  }
  .tb-icon svg { width: 16px; height: 16px; }
  .proj-title-btn {
    background: transparent; border: none; padding: 3px 5px; border-radius: 7px;
    text-align: left; cursor: pointer; min-width: 0; max-width: 145px; color: var(--text-0);
  }
  .proj-title-txt { font-family: var(--font-display); font-size: 12.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; line-height: 1.15; }
  .proj-sub-txt { font-family: var(--font-mono); font-size: 8.5px; color: var(--text-2); white-space: nowrap; }

  .mode-mini {
    display: inline-flex; background: var(--bg-2);
    border: 1px solid var(--border); border-radius: 8px; padding: 2px; gap: 1px;
  }
  .mode-mini .btn.sm { border: none; background: transparent; color: var(--text-2); padding: 3px 6px; font-family: var(--font-mono); font-size: 9px; font-weight: 700; border-radius: 6px; }
  .mode-mini .btn.sm.active { background: var(--bg-1); color: var(--amber); }
  #mode2dBtn.active { color: var(--cyan); }

  .export-cta {
    height: 30px; padding: 0 10px; border-radius: 8px; border: none;
    background: var(--invert-bg); color: var(--invert-fg);
    font-family: var(--font-display); font-size: 11px; font-weight: 700;
    display: inline-flex; align-items: center; gap: 4px; cursor: pointer; flex-shrink: 0;
  }

  /* 2. CENTER REAL ENGINE STAGE (ALWAYS VISIBLE ABOVE LOWER DECK!) */
  .stage-wrap {
    flex: 1; min-height: 148px;
    position: relative; overflow: hidden;
    background: #050608;
    display: flex; align-items: center; justify-content: center;
  }
  #stageCanvas {
    box-shadow: 0 12px 36px rgba(0,0,0,0.65);
    border: 1px solid rgba(255,255,255,0.1);
    border-radius: 4px;
    touch-action: none;
    display: block;
  }

  .stage-hud-top {
    position: absolute; top: 6px; left: 6px; right: 6px; z-index: 12;
    display: flex; align-items: center; justify-content: space-between; gap: 4px;
    overflow-x: auto; scrollbar-width: none; pointer-events: none;
  }
  .stage-hud-top::-webkit-scrollbar { display: none; }
  .stage-hud-top > * { pointer-events: auto; flex-shrink: 0; }
  .hud-pill {
    display: inline-flex; align-items: center; gap: 1.5px;
    background: rgba(10,12,17,0.82); /* blur disabled for 120fps Android scroll */
    border: 1px solid rgba(255,255,255,0.12); border-radius: 9px; padding: 2px;
  }
  .hud-pill .btn.sm { background: transparent; border-color: transparent; padding: 3px 5px; font-size: 8.5px; color: rgba(245,246,248,0.8); border-radius: 6px; }
  .hud-pill .btn.sm.active { background: rgba(255,255,255,0.18); color: #fff; }
  .hud-pill .btn.sm.cyan { background: rgba(76,194,255,0.18); color: #BAE6FD; }
  .hud-pill .btn.sm.multi-on { background: rgba(233,168,76,0.28); color: #FDE68A; border-color: rgba(233,168,76,0.55); }

  .stage-hud-bottom {
    position: absolute; bottom: 6px; left: 6px; right: 6px; z-index: 12;
    display: flex; align-items: center; justify-content: space-between; gap: 4px;
    overflow-x: auto; scrollbar-width: none; pointer-events: none;
  }
  .stage-hud-bottom::-webkit-scrollbar { display: none; }
  .stage-hud-bottom > * { pointer-events: auto; flex-shrink: 0; }
  .stage-hud-bottom .btn.sm {
    background: rgba(10,12,17,0.84); /* blur disabled for 120fps Android scroll */
    border: 1px solid rgba(255,255,255,0.13); font-size: 9px; padding: 4px 7px; border-radius: 7px;
  }
  .stage-hud-bottom .btn.sm.rec-active { background: rgba(229,56,59,0.34); border-color: rgba(229,56,59,0.75); color: #fff; }
  .stage-hud-bottom .btn.sm.cyan { background: rgba(76,194,255,0.18); border-color: rgba(76,194,255,0.45); color: #BAE6FD; }
  #hudCamStats {
    display: inline-block; max-width: 78px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
    vertical-align: bottom; font-family: var(--font-mono); font-size: 8.5px;
  }

  /* Floating Contextual Selection Bar & On-Stage 3D/Transform Dial */
  .kp-context-bar {
    position: absolute; left: 6px; right: 6px; bottom: 38px; z-index: 14;
    display: none; align-items: center; gap: 4px; padding: 4px 6px;
    background: rgba(12,14,20,0.92); /* blur disabled for 120fps Android scroll */
    border: 1px solid rgba(76,194,255,0.34); border-radius: 12px;
    overflow-x: auto; scrollbar-width: none;
    box-shadow: 0 8px 24px rgba(0,0,0,0.5);
  }
  .kp-context-bar.show { display: flex; }
  .kp-context-bar::-webkit-scrollbar { display: none; }
  .kp-ctx-tag {
    font-family: var(--font-mono); font-size: 8.5px; font-weight: 700;
    color: var(--cyan); background: rgba(76,194,255,0.14); border: 1px solid rgba(76,194,255,0.35);
    padding: 3px 6px; border-radius: 6px; white-space: nowrap; flex-shrink: 0;
  }
  .kp-context-bar .btn.sm { padding: 4px 7px; font-size: 9.5px; border-radius: 7px; }

  .kp-dial-bar {
    position: absolute; left: 6px; right: 6px; bottom: 78px; z-index: 15;
    display: none; flex-direction: column; gap: 5px; padding: 7px 9px;
    background: rgba(12,14,20,0.94); /* blur disabled for 120fps Android scroll */
    border: 1px solid rgba(255,255,255,0.18); border-radius: 13px;
    box-shadow: 0 12px 30px rgba(0,0,0,0.62);
  }
  .kp-dial-bar.show { display: flex; }
  .kp-dial-top { display: flex; align-items: center; gap: 4px; overflow-x: auto; scrollbar-width: none; }
  .kp-dial-top::-webkit-scrollbar { display: none; }
  .kp-dial-tab {
    border: 1px solid var(--border); background: var(--bg-2); color: var(--text-1);
    font-size: 9px; font-weight: 700; padding: 3px 7px; border-radius: 6px; cursor: pointer; flex-shrink: 0;
  }
  .kp-dial-tab.active { background: var(--cyan); border-color: transparent; color: #050608; }
  .kp-dial-row { display: flex; align-items: center; gap: 6px; }
  .kp-dial-val {
    min-width: 48px; text-align: center; font-family: var(--font-mono); font-size: 10px;
    font-weight: 700; color: var(--amber); background: var(--bg-0); padding: 3px 5px;
    border-radius: 6px; border: 1px solid var(--border);
  }

  .tool-banner {
    position: absolute; top: 38px; left: 50%; transform: translateX(-50%);
    z-index: 16; display: none; align-items: center; gap: 7px;
    background: rgba(229,56,59,0.95); color: #fff;
    padding: 4px 9px 4px 11px; border-radius: 99px; font-size: 10px; font-weight: 700; white-space: nowrap;
    box-shadow: 0 6px 20px rgba(0,0,0,0.5);
  }
  .tool-banner.show { display: inline-flex; }
  .tool-banner .tb-done {
    border: none; background: rgba(0,0,0,0.34); color: #fff; border-radius: 99px;
    padding: 2px 8px; font-size: 9.5px; font-weight: 800; cursor: pointer;
  }

  .stage-toast {
    position: absolute; top: 42px; left: 50%; transform: translateX(-50%) translateY(-6px);
    z-index: 40; background: rgba(14,16,22,0.94); color: #F5F6F8;
    border: 1px solid rgba(76,194,255,0.45); border-radius: 9px;
    padding: 6px 12px; font-size: 10.5px; font-weight: 600;
    opacity: 0; pointer-events: none; transition: all 0.18s; white-space: nowrap;
  }
  .stage-toast.show { opacity: 1; transform: translateX(-50%) translateY(0); }

  /* =========================================================
     3. REAL 3D V3 MULTI-TRACK TIMELINE
     ========================================================= */
  .timeline-panel {
    background: var(--bg-1); border-top: 1px solid var(--border);
    flex-shrink: 0; display: flex; flex-direction: column;
  }
  /* In Portrait: when Editing Deck is open, Timeline swaps out cleanly so Stage stays 100% uncovered! */
  body.kp-deck-open .kp-phone-shell:not(.landscape) .timeline-panel {
    display: none;
  }
  .tl-transport {
    height: 36px; padding: 0 7px; border-bottom: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between; gap: 4px;
    overflow-x: auto; scrollbar-width: none;
  }
  .tl-transport::-webkit-scrollbar { display: none; }
  .tl-grp { display: flex; align-items: center; gap: 3px; flex-shrink: 0; }
  #playBtn {
    background: var(--invert-bg); color: var(--invert-fg); border-color: transparent;
    border-radius: 99px; padding: 4px 10px; font-size: 10px; font-weight: 700;
  }
  .timecode {
    font-family: var(--font-mono); font-size: 9.5px; font-weight: 600;
    color: var(--text-0); padding: 0 3px; white-space: nowrap;
  }
  #durationInput {
    width: 40px; padding: 2px 4px; font-family: var(--font-mono); font-size: 9.5px;
    text-align: center; height: 22px; border-radius: 6px;
  }
  .tl-ribbon {
    height: 32px; padding: 0 7px; border-bottom: 1px solid var(--border);
    background: var(--bg-0); display: flex; align-items: center; gap: 4px;
    overflow-x: auto; scrollbar-width: none;
  }
  .tl-ribbon::-webkit-scrollbar { display: none; }
  .tl-ribbon .btn.sm { flex-shrink: 0; height: 24px; padding: 0 8px; font-size: 9.5px; border-radius: 6px; }

  .tl-body {
    height: 156px; display: grid; grid-template-columns: 34px 1fr;
    overflow: hidden; background: var(--bg-0); position: relative;
  }
  .tl-body.compact-tl { height: 84px; }
  .tl-labels {
    background: var(--bg-1); border-right: 1px solid var(--border);
    overflow-y: hidden; overflow-x: hidden; padding-top: 0; position: relative;
    touch-action: none;
  }
  .tl-ruler-label {
    height: 24px; border-bottom: 1px solid var(--border);
    padding: 0 7px; display: flex; align-items: center; justify-content: space-between;
    font-family: var(--font-mono); font-size: 8.5px; font-weight: 700;
    color: var(--text-2); text-transform: uppercase; white-space: nowrap;
    position: sticky; top: 0; z-index: 6; background: var(--bg-1);
  }
  .tl-track-label {
    height: 30px; border-bottom: 1px solid var(--border);
    padding: 0 2px; display: flex; align-items: center; justify-content: center; gap: 0;
    font-size: 10px; color: var(--text-1); white-space: nowrap; overflow: hidden;
    cursor: grab;
  }
  .tl-track-label > span:not(.tl-grip) { display: none !important; }
  .tl-track-label.grp-row > span:first-child { display: flex !important; justify-content: center; }
  .tl-track-label.grp-row > span:first-child > span { display: none !important; }
  .tl-track-label.grp-row > span:last-child { display: none !important; }
  .tl-track-label.cam-row, .tl-track-label.vo-row, .tl-track-label.music-row, .tl-track-label.music-add-row {
    font-size: 11px; padding: 0; justify-content: center;
  }
  .tl-track-label.cam-row *, .tl-track-label.vo-row *, .tl-track-label.music-row * { font-size: 0; }
  .tl-track-label.cam-row::after { content: "🎥"; font-size: 12px; }
  .tl-track-label.vo-row::after { content: "🎙"; font-size: 12px; }
  .tl-track-label.music-row::after { content: "🎵"; font-size: 12px; }
  .tl-track-label.music-add-row { font-size: 13px; }
  .tl-ruler-label { justify-content: center !important; padding: 0 !important; font-size: 0 !important; }
  .tl-ruler-label::after { content: "⋮⋮"; font-size: 11px; color: var(--text-2); }
  .tl-track-label.cam-row { background: rgba(76,194,255,0.08); color: #BAE6FD; font-weight: 700; }
  .tl-track-label.vo-row { background: rgba(34,197,94,0.08); color: #86EFAC; font-weight: 600; justify-content: space-between; }
  .tl-track-label.grp-row { background: rgba(245,158,11,0.10); color: #fcd34d; font-weight: 700; justify-content: space-between; }
  .tl-track-label.grp-child { padding-left: 2px; background: rgba(245,158,11,0.03); border-left: 2px solid rgba(245,158,11,0.55); }
  .tl-track-label.music-row { background: rgba(168,85,247,0.10); color: #d8b4fe; font-weight: 600; justify-content: space-between; border-top: 1px solid rgba(168,85,247,0.18); }
  .tl-track-label.music-row.selected { background: rgba(168,85,247,0.26); color: #fff; }
  .tl-track-label.music-row.solo { box-shadow: inset 3px 0 0 #fbbf24; }
  .tl-track-label.music-add-row { background: rgba(168,85,247,0.06); color: #c084fc; font-weight: 700; font-size: 9px; justify-content: center; border-top: 1px dashed rgba(168,85,247,0.32); }
  .tl-track-label.selected { background: var(--accent-soft); color: #fff; }
  .tl-track-label.drag-src, .tl-row.drag-src { opacity: 0.45; }
  .tl-track-label.drop-above, .tl-row.drop-above { box-shadow: inset 0 2px 0 var(--cyan); }
  .tl-track-label.drop-below, .tl-row.drop-below { box-shadow: inset 0 -2px 0 var(--cyan); }
  .tl-grip { color: var(--text-1); cursor: grab; font-size: 13px; width: 100%; text-align: center; padding: 4px 0; flex-shrink: 0; }

  .tl-tracks {
    position: relative; overflow: auto; background: var(--bg-0);
    -webkit-overflow-scrolling: touch;
  }
  .tl-inner { position: relative; min-width: 100%; min-height: 100%; }
  .tl-ruler {
    height: 24px; position: sticky; top: 0; z-index: 8;
    background: var(--bg-1); border-bottom: 1px solid var(--border);
    cursor: ew-resize; touch-action: none;
  }
  .tl-range-bar {
    position: absolute; top: 0; height: 4px; background: linear-gradient(90deg, var(--cyan), var(--green));
    border-radius: 2px; pointer-events: none; z-index: 3;
  }
  .tl-tick {
    position: absolute; top: 0; bottom: 0; border-left: 1px solid var(--border);
    padding-left: 3px; font-family: var(--font-mono); font-size: 8px; color: var(--text-2); line-height: 24px; pointer-events: none;
  }
  .tl-row { height: 30px; position: relative; border-bottom: 1px solid var(--border); }
  .tl-row.cam-row { background: rgba(76,194,255,0.04); }
  .tl-row.vo-row { background: rgba(34,197,94,0.04); }
  .tl-row.grp-row { background: rgba(245,158,11,0.05); }
  .tl-row.music-row { background: rgba(168,85,247,0.045); }
  .tl-row.music-row.music-drop-target { background: rgba(168,85,247,0.22); box-shadow: inset 0 0 0 1px #c084fc; }
  .tl-row.music-add-row { background: rgba(168,85,247,0.02); }

  .tl-bar {
    position: absolute; top: 3px; height: 24px; border-radius: 5px;
    background: linear-gradient(90deg, #991B1B, #DC2626);
    border: 1px solid rgba(255,255,255,0.2);
    color: #fff; font-size: 9px; font-weight: 600;
    padding: 0 10px; display: flex; align-items: center;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: grab;
  }
  .tl-bar.selected { outline: 2px solid #fff; z-index: 3; }
  .tl-bar.multi-selected { outline: 2px solid var(--amber); }
  .tl-bar.marquee-hit, .kf-diamond.marquee-hit { outline: 2px solid var(--cyan) !important; box-shadow: 0 0 10px rgba(76,194,255,0.75); }
  .tl-bar.conn { background: linear-gradient(90deg, #9A3412, #EA580C); }
  .tl-bar.vid { background: linear-gradient(90deg, #4F46E5, #7C3AED); border-color: rgba(196,181,253,0.45); }
  .tl-bar.grp { background: linear-gradient(90deg, #B45309, #F59E0B); border-color: rgba(253,230,138,0.55); }
  .tl-bar.vo { background: linear-gradient(90deg, #0F766E, #16A34A); border-color: rgba(134,239,172,0.45); }
  .tl-bar.vo.muted { opacity: 0.42; }
  .tl-bar.vo canvas.vo-wave, .tl-bar.music canvas.music-wave { position: absolute; inset: 0; width: 100%; height: 100%; pointer-events: none; opacity: 0.65; }
  .tl-bar.vo .vo-text, .tl-bar.music .music-text { position: relative; z-index: 2; text-shadow: 0 1px 2px rgba(0,0,0,0.8); pointer-events: none; display: inline-flex; align-items: center; gap: 4px; }
  .tl-bar.music { background: linear-gradient(90deg, #581C87, #7E22CE, #6D28D9); border-color: rgba(216,180,254,0.52); }
  .tl-bar.music.muted { opacity: 0.42; filter: grayscale(0.45); }

  .tl-handle {
    position: absolute; top: 0; bottom: 0; width: 14px; cursor: ew-resize; z-index: 5;
    background: rgba(255,255,255,0.2); opacity: 0.25; transition: opacity 0.12s; touch-action: none;
  }
  .tl-handle::after {
    content: ""; position: absolute; top: 6px; bottom: 6px; left: 5px; right: 5px;
    border-radius: 2px; background: rgba(255,255,255,0.82);
  }
  .tl-handle.left { left: 0; border-radius: 5px 0 0 5px; }
  .tl-handle.right { right: 0; border-radius: 0 5px 5px 0; }
  .tl-bar.selected .tl-handle { opacity: 1; background: rgba(76,194,255,0.42); }

  .kf-diamond {
    position: absolute; top: 8px; width: 12px; height: 12px;
    background: var(--cyan); border: 2px solid #fff;
    transform: translateX(-6px) rotate(45deg); cursor: pointer; z-index: 6; touch-action: none;
  }
  .kf-diamond.active { background: var(--amber); transform: translateX(-6px) rotate(45deg) scale(1.25); }
  .ekf-diamond {
    position: absolute; top: 8px; width: 10px; height: 10px;
    background: #fbbf24; border: 1.5px solid #08090C;
    transform: translateX(-5px) rotate(45deg); cursor: pointer; z-index: 7; touch-action: none;
  }
  .ekf-diamond.active { background: var(--cyan); border-color: #fff; transform: translateX(-5px) rotate(45deg) scale(1.3); }
  .mkf-diamond {
    position: absolute; top: 9px; width: 10px; height: 10px;
    background: #e879f9; border: 1.5px solid #fff;
    transform: translateX(-5px) rotate(45deg); cursor: pointer; z-index: 7; touch-action: none;
  }
  .mkf-diamond.active { background: #fbbf24; transform: translateX(-5px) rotate(45deg) scale(1.35); }
  .playhead {
    position: absolute; top: 0; bottom: 0; left: 0; width: 2px;
    background: var(--accent-hi); z-index: 14; pointer-events: none;
  }
  .playhead::before {
    content: ""; position: absolute; top: 0; left: -6px;
    width: 13px; height: 11px; background: var(--accent-hi);
    clip-path: polygon(0 0, 100% 0, 50% 100%);
  }
  .tl-marquee { position: absolute; display: none; border: 1.5px dashed var(--cyan); background: rgba(76,194,255,0.16); pointer-events: none; z-index: 15; }

  /* =========================================================
     4. PRO SPLIT-DECK EDITING WORKSPACE (NON-OCCLUDING STUDIO DECK)
     ========================================================= */
  .kp-tray {
    display: none; flex-direction: column; flex-shrink: 0;
    height: 344px; background: var(--bg-1);
    border-top: 1px solid var(--border-hi);
    position: relative; z-index: 35;
  }
  .kp-tray.open { display: flex; }
  /* Optional Full-Height Sheet Mode when user taps Expand or swipes handle up */
  .kp-tray.open.expanded {
    position: absolute; left: 0; right: 0; bottom: calc(56px + var(--safe-bottom));
    height: 75%; z-index: 46;
    border-radius: 22px 22px 0 0;
    box-shadow: 0 -24px 60px rgba(0,0,0,0.78);
  }

  .kp-deck-grab {
    height: 14px; display: flex; align-items: center; justify-content: center;
    cursor: ns-resize; flex-shrink: 0; touch-action: none;
  }
  .kp-deck-grab::after {
    content: ""; width: 34px; height: 4px; border-radius: 99px;
    background: rgba(255,255,255,0.2);
  }
  .kp-tray-head {
    padding: 2px 11px 8px;
    display: flex; align-items: center; justify-content: space-between; gap: 6px; flex-shrink: 0;
  }
  .kp-tray-title-wrap { display: flex; align-items: center; gap: 7px; min-width: 0; }
  .kp-tray-ico {
    width: 22px; height: 22px; border-radius: 7px;
    background: var(--cyan-soft); border: 1px solid rgba(76,194,255,0.32); color: var(--cyan);
    display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0;
  }
  .kp-tray-ico svg { width: 13px; height: 13px; }
  .kp-tray-title {
    font-family: var(--font-display); font-size: 13px; font-weight: 800;
    letter-spacing: -0.015em; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .kp-tray-actions { display: flex; align-items: center; gap: 5px; flex-shrink: 0; }
  .kp-deck-play {
    height: 25px; padding: 0 8px; border-radius: 99px;
    border: 1px solid var(--border-hi); background: #0A0C10; color: var(--text-0);
    font-family: var(--font-mono); font-size: 9.5px; font-weight: 700;
    display: inline-flex; align-items: center; gap: 5px; cursor: pointer;
  }
  .kp-deck-play.playing { border-color: var(--accent); background: var(--accent-soft); color: #FCA5A5; }
  .kp-deck-tl-btn {
    height: 25px; padding: 0 8px; border-radius: 7px;
    border: 1px solid var(--border); background: var(--bg-2); color: var(--text-1);
    font-size: 9.5px; font-weight: 600; cursor: pointer; display: inline-flex; align-items: center; gap: 4px;
  }
  .kp-deck-icon-btn {
    width: 25px; height: 25px; border-radius: 7px; border: 1px solid var(--border);
    background: var(--bg-2); color: var(--text-1); font-size: 13px;
    display: inline-flex; align-items: center; justify-content: center; cursor: pointer; padding: 0;
  }

  /* Sub-Tab Pill Ribbon inside Editing Deck */
  .kp-subtab-bar {
    display: flex; align-items: center; gap: 5px;
    padding: 0 11px 8px; border-bottom: 1px solid var(--border);
    overflow-x: auto; scrollbar-width: none; flex-shrink: 0;
  }
  .kp-subtab-bar:empty { display: none; }
  .kp-subtab-bar::-webkit-scrollbar { display: none; }
  .kp-subtab {
    border: 1px solid transparent; background: rgba(255,255,255,0.045); color: var(--text-1);
    font-family: var(--font-body); font-size: 10.5px; font-weight: 600;
    padding: 5px 11px; border-radius: 99px; cursor: pointer; white-space: nowrap; flex-shrink: 0;
    transition: all 0.14s ease;
  }
  .kp-subtab:hover { color: var(--text-0); background: rgba(255,255,255,0.08); }
  .kp-subtab.active {
    background: var(--invert-bg); color: var(--invert-fg); font-weight: 700;
    box-shadow: 0 2px 10px rgba(0,0,0,0.35);
  }

  .kp-tray-body {
    padding: 9px 12px 12px; overflow-y: auto; flex: 1; min-height: 0;
  }
  .kp-pane { display: none; }
  .kp-pane.active { display: block; }
  .kp-sec-hidden { display: none !important; }

  /* Pro Asset Tiles inside Add Deck */
  .palette-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 7px; margin-bottom: 10px; }
  .palette-item {
    background: linear-gradient(180deg, #161A24 0%, #10131B 100%);
    border: 1px solid var(--border); border-radius: 12px;
    padding: 9px 7px 8px; text-align: left; cursor: pointer;
    display: flex; align-items: center; gap: 8px;
    transition: transform 0.12s, border-color 0.14s, background 0.14s;
  }
  .palette-item:hover { border-color: var(--border-hi); }
  .palette-item:active { transform: scale(0.96); border-color: var(--cyan); }
  .palette-item.kp-cat-hidden { display: none !important; }
  .palette-item .kp-tile-ico {
    width: 30px; height: 30px; border-radius: 8px;
    background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08);
    display: flex; align-items: center; justify-content: center; flex-shrink: 0; color: var(--cyan);
  }
  .palette-item .kp-tile-ico svg { width: 15px; height: 15px; }
  .palette-item .kp-tile-ico.crimson { color: #F87171; background: rgba(229,56,59,0.13); border-color: rgba(229,56,59,0.28); }
  .palette-item .kp-tile-ico.amber { color: #FBBF24; background: rgba(233,168,76,0.13); border-color: rgba(233,168,76,0.28); }
  .palette-item .kp-tile-ico.emerald { color: #4ADE80; background: rgba(34,197,94,0.13); border-color: rgba(34,197,94,0.28); }
  .palette-item .kp-tile-meta { min-width: 0; display: flex; flex-direction: column; gap: 1px; }
  .palette-item .kp-tile-meta b { font-size: 10.5px; font-weight: 700; color: var(--text-0); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .palette-item .kp-tile-meta small { font-size: 8.5px; color: var(--text-2); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

  .kp-import-bar { display: grid; grid-template-columns: repeat(3, 1fr); gap: 6px; }
  .kp-import-card {
    background: #11151E; border: 1px dashed var(--border-hi); border-radius: 10px;
    padding: 8px 6px; display: flex; flex-direction: column; align-items: center; gap: 4px;
    color: var(--text-0); font-size: 9.5px; font-weight: 700; cursor: pointer; text-align: center;
  }
  .kp-import-card svg { width: 15px; height: 15px; color: var(--cyan); }
  .kp-import-card:active { transform: scale(0.97); border-color: var(--cyan); }

  /* Clean Flat Studio Inspector Layout (Inside Active Sub-Tab) */
  .tabs { display: none; }
  .sec {
    background: transparent; border: none; border-radius: 0;
    padding: 0; margin-bottom: 4px;
  }
  .sec-title {
    display: flex; align-items: center; justify-content: space-between;
    font-family: var(--font-mono); font-size: 9.5px; font-weight: 700;
    letter-spacing: 0.06em; text-transform: uppercase;
    color: var(--text-2); margin-bottom: 9px; padding-bottom: 5px;
    border-bottom: 1px solid rgba(255,255,255,0.05);
  }
  .field {
    margin-bottom: 9px; background: #11141C;
    border: 1px solid rgba(255,255,255,0.055); border-radius: 10px;
    padding: 7px 9px;
  }
  .row2 > .field, .row3 > .field { margin-bottom: 0; }
  .row2, .row3 { margin-bottom: 8px; }
  .field label {
    display: flex; align-items: center; justify-content: space-between;
    font-size: 10px; font-weight: 600; color: var(--text-1); margin-bottom: 5px;
  }
  .field .val {
    font-family: var(--font-mono); font-size: 9.5px; font-weight: 700;
    color: var(--cyan); background: rgba(76,194,255,0.1);
    padding: 1px 5px; border-radius: 4px;
  }
  .field.locked-2d label { opacity: 0.65; }
  .field.locked-2d input, .field.locked-2d select { opacity: 0.38; pointer-events: none; }
  .lock2d-banner { display: flex; align-items: center; justify-content: space-between; gap: 6px; background: rgba(245,158,11,0.14); border: 1px solid rgba(251,191,36,0.48); color: #fde68a; border-radius: 9px; padding: 6px 9px; font-size: 10px; margin-bottom: 8px; font-weight: 600; }
  .insp-num { width: 54px; padding: 2px 5px; font-family: var(--font-mono); font-size: 10px; text-align: right; color: var(--cyan); }
  .row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 7px; }
  .row3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 6px; }
  .align-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 5px; margin-bottom: 8px; }
  .checkbox-row {
    display: flex; align-items: center; justify-content: space-between;
    padding: 8px 10px; border-radius: 10px; background: #11141C;
    border: 1px solid rgba(255,255,255,0.06); font-size: 11px; font-weight: 600; color: var(--text-0);
    margin-bottom: 7px;
  }

  /* Visual Swatch Grids (Board Surface, LUTs, Aspect Ratios, Templates) */
  .kp-swatch-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; margin-bottom: 10px; }
  .kp-swatch-card {
    background: #11141C; border: 1px solid var(--border); border-radius: 10px;
    padding: 6px; cursor: pointer; display: flex; flex-direction: column; align-items: center; gap: 5px;
    transition: all 0.14s;
  }
  .kp-swatch-card.active { border-color: var(--cyan); background: rgba(76,194,255,0.1); box-shadow: 0 0 0 1px rgba(76,194,255,0.35); }
  .kp-swatch-preview { width: 100%; height: 26px; border-radius: 6px; border: 1px solid rgba(255,255,255,0.14); position: relative; overflow: hidden; }
  .kp-swatch-card span { font-size: 9px; font-weight: 700; color: var(--text-1); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 100%; }
  .kp-swatch-card.active span { color: #FFF; }

  /* Aspect Ratio Wireframe Cards */
  .kp-ratio-row { display: grid; grid-template-columns: repeat(5, 1fr); gap: 6px; margin-bottom: 7px; }
  .kp-ratio-card {
    background: #11141C; border: 1px solid var(--border); border-radius: 10px;
    padding: 6px 4px 5px; cursor: pointer; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; gap: 4px;
    height: 52px; transition: all 0.14s;
  }
  .kp-ratio-card .kp-rbox {
    border: 1.8px solid var(--text-2); border-radius: 3px; background: rgba(255,255,255,0.04);
    transition: all 0.14s;
  }
  .kp-ratio-card b { font-family: var(--font-mono); font-size: 9.5px; color: var(--text-1); }
  .kp-ratio-card.active { border-color: var(--cyan); background: rgba(76,194,255,0.11); }
  .kp-ratio-card.active .kp-rbox { border-color: var(--cyan); background: rgba(76,194,255,0.22); }
  .kp-ratio-card.active b { color: #FFF; }

  /* Documentary Template Visual Grid in Project Deck */
  .kp-tpl-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 7px; }
  .kp-tpl-card {
    background: linear-gradient(180deg, #151923 0%, #0F1219 100%);
    border: 1px solid var(--border); border-radius: 11px; padding: 9px 10px;
    cursor: pointer; display: flex; flex-direction: column; gap: 5px; text-align: left;
    position: relative; overflow: hidden; transition: all 0.14s;
  }
  .kp-tpl-card::before { content: ""; position: absolute; top: 0; left: 0; right: 0; height: 2.5px; background: var(--tpl-col, var(--accent)); }
  .kp-tpl-card:hover { border-color: var(--border-hi); }
  .kp-tpl-card:active, .kp-tpl-card.active { border-color: var(--cyan); background: rgba(76,194,255,0.1); }
  .kp-tpl-top { display: flex; align-items: center; justify-content: space-between; gap: 4px; }
  .kp-tpl-badge { font-family: var(--font-mono); font-size: 8px; font-weight: 800; padding: 1.5px 5px; border-radius: 4px; background: rgba(255,255,255,0.08); color: var(--text-1); }
  .kp-tpl-badge.b3d { background: rgba(233,168,76,0.18); color: #FCD34D; }
  .kp-tpl-name { font-family: var(--font-display); font-size: 11px; font-weight: 700; color: var(--text-0); line-height: 1.25; }
  .kp-tpl-sub { font-size: 9px; color: var(--text-2); }

  /* Pro Action List Cards (Save / Backup / Stills) */
  .kp-act-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 7px; margin-bottom: 8px; }
  .kp-act-card {
    background: #121620; border: 1px solid var(--border); border-radius: 11px;
    padding: 10px; display: flex; align-items: center; gap: 9px;
    cursor: pointer; color: var(--text-0); text-align: left; transition: all 0.14s;
  }
  .kp-act-card:hover { border-color: var(--border-hi); background: var(--bg-3); }
  .kp-act-card:active { transform: scale(0.97); }
  .kp-act-card svg { width: 17px; height: 17px; color: var(--cyan); flex-shrink: 0; }
  .kp-act-card b { display: block; font-size: 11px; font-weight: 700; }
  .kp-act-card small { display: block; font-size: 9px; color: var(--text-2); margin-top: 1px; }

  /* Empty Inspector Quick-Picker */
  .kp-empty-insp {
    background: #11141C; border: 1px solid var(--border); border-radius: 13px;
    padding: 12px; text-align: left;
  }
  .kp-empty-chips { display: flex; flex-wrap: wrap; gap: 5px; margin: 9px 0 10px; }
  .kp-empty-chip {
    background: var(--bg-2); border: 1px solid var(--border-hi); color: var(--text-0);
    border-radius: 8px; padding: 5px 9px; font-size: 10px; font-weight: 600; cursor: pointer;
    display: inline-flex; align-items: center; gap: 5px; max-width: 100%;
  }
  .kp-empty-chip span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 140px; }
  .kp-empty-chip small { font-family: var(--font-mono); font-size: 8px; color: var(--cyan); text-transform: uppercase; }

  /* Real Layer List inside Layers Deck */
  .layer-list { display: flex; flex-direction: column; gap: 5px; }
  .layer-item {
    display: flex; align-items: center; justify-content: space-between; gap: 6px;
    padding: 8px 10px; border-radius: 10px; background: #11151E; border: 1px solid var(--border); cursor: pointer;
    transition: border-color 0.12s, background 0.12s;
  }
  .layer-item.kp-filter-hidden { display: none !important; }
  .layer-item.selected { border-color: var(--cyan); background: rgba(76,194,255,0.12); }
  .layer-item.music-item { border-left: 3px solid var(--purple); background: rgba(168,85,247,0.08); }
  .layer-item.music-item.selected { background: rgba(168,85,247,0.22); border-color: #e879f9; }
  .layer-music-header { margin-top: 8px; padding: 6px 9px; border-radius: 8px; background: rgba(168,85,247,0.12); border: 1px solid rgba(168,85,247,0.3); color: #d8b4fe; font-size: 9.5px; font-weight: 800; display: flex; align-items: center; justify-content: space-between; }
  .music-pill { padding: 1px 5px; border-radius: 4px; font-size: 8.5px; font-weight: 700; background: rgba(251,191,36,0.22); color: #fde68a; border: 1px solid rgba(251,191,36,0.4); }
  .music-solo-on { color: #fbbf24 !important; font-weight: 800 !important; }
  .layer-tag { font-family: var(--font-mono); font-size: 8.5px; font-weight: 700; padding: 2px 5px; border-radius: 4px; background: var(--bg-0); color: var(--cyan); text-transform: uppercase; flex-shrink: 0; }
  .layer-name { font-size: 11px; font-weight: 600; flex: 1; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .layer-act { background: rgba(255,255,255,0.04); border: 1px solid transparent; border-radius: 6px; color: var(--text-1); cursor: pointer; padding: 3px 6px; font-size: 11px; flex-shrink: 0; }
  .layer-act:hover { color: #fff; border-color: var(--border-hi); }

  /* Solid Opaque Non-Covering Quick-Edit Bottom Sheet (Zero Layout Shift, Zero Transparency!) */
  .qe-backdrop {
    position: absolute; inset: 0; z-index: 94; background: transparent;
    display: none;
  }
  .qe-backdrop.show { display: block; }
  .qe-panel {
    position: absolute; left: 0; right: 0; bottom: 0; z-index: 96; display: none;
    width: 100%; max-height: 44dvh; overflow-y: auto;
    -webkit-overflow-scrolling: touch; overscroll-behavior: contain;
    background: #10131A; opacity: 1 !important; border-top: 1px solid var(--border-hi);
    border-radius: 20px 20px 0 0; padding: 10px 13px calc(16px + var(--safe-bottom));
    box-shadow: 0 -14px 36px rgba(0,0,0,0.75);
    color: var(--text-0); font-size: 11px;
  }
  .qe-panel::before {
    content: ""; display: block; width: 36px; height: 4px; border-radius: 99px;
    background: rgba(255,255,255,0.22); margin: 0 auto 8px;
  }
  .qe-panel.show { display: block; }
  .qe-head { display: flex; align-items: center; gap: 6px; margin-bottom: 9px; padding-bottom: 7px; border-bottom: 1px solid var(--border); }
  .qe-badge { font-family: var(--font-mono); font-size: 9px; font-weight: 800; padding: 2px 6px; border-radius: 5px; background: var(--accent-soft); border: 1px solid rgba(229,56,59,0.5); color: #FCA5A5; text-transform: uppercase; flex-shrink: 0; }
  .qe-title-inp { flex: 1; min-width: 0; padding: 6px 8px; font-size: 11.5px; font-weight: 600; }
  .qe-sec { padding-top: 8px; margin-top: 8px; border-top: 1px solid var(--border); }
  .qe-slider-row { display: grid; grid-template-columns: 62px 1fr 54px; align-items: center; gap: 6px; margin-bottom: 6px; font-size: 10px; color: var(--text-1); }
  .qe-num { width: 100%; padding: 4px 5px; font-family: var(--font-mono); font-size: 10px; text-align: right; color: var(--cyan); }
  .qe-panel .btn.sm { min-height: 31px; justify-content: center; font-size: 10px; }
  .qe-grid-4 { display: grid; grid-template-columns: repeat(4, 1fr); gap: 5px; margin-bottom: 7px; }
  .qe-grid-3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 5px; margin-bottom: 7px; }
  .qe-grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 6px; margin-bottom: 7px; }

  /* 5. BOTTOM 6-TOOL STUDIO DOCK */
  .studio-dock {
    height: calc(56px + var(--safe-bottom));
    padding: 4px 5px calc(5px + var(--safe-bottom));
    background: var(--bg-0); border-top: 1px solid var(--border);
    display: grid; grid-template-columns: repeat(6, 1fr);
    align-items: center; flex-shrink: 0; z-index: 50;
  }
  .tool-btn {
    border: none; background: transparent; color: var(--text-2);
    height: 44px; border-radius: 11px;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px;
    cursor: pointer; transition: all 0.14s;
  }
  .tool-btn svg { width: 16px; height: 16px; }
  .tool-btn span { font-size: 9px; font-weight: 600; }
  .tool-btn.active { color: #FFFFFF; background: var(--bg-2); box-shadow: inset 0 0 0 1px rgba(255,255,255,0.08); }
  .tool-btn.active svg { color: var(--cyan); }

  .android-gesture {
    height: 11px; background: var(--bg-0);
    display: flex; align-items: center; justify-content: center; flex-shrink: 0; z-index: 50;
  }
  .android-gesture::after { content: ""; width: 104px; height: 4px; border-radius: 99px; background: var(--text-2); opacity: 0.35; }

  /* 6. EXPORT BOTTOM SHEET + SEGMENTED PRO CONTROLS */
  .modal-backdrop {
    position: absolute; inset: 0; z-index: 95;
    background: rgba(4,5,8,0.8); /* blur disabled for 120fps Android scroll */
    display: none; align-items: flex-end; justify-content: center;
  }
  .modal-backdrop.show, .modal-backdrop.open { display: flex; }
  .modal {
    width: 100%; max-height: 92%; overflow-y: auto;
    background: var(--bg-1); border-top: 1px solid var(--border-hi);
    border-radius: 24px 24px 0 0; padding: 15px 15px calc(20px + var(--safe-bottom));
    box-shadow: 0 -20px 50px rgba(0,0,0,0.7);
  }
  .modal h3 { margin: 0 0 10px; font-family: var(--font-display); font-size: 15px; display: flex; align-items: center; justify-content: space-between; }
  .export-badge {
    font-family: var(--font-mono); font-size: 10px; font-weight: 700;
    color: var(--green); background: rgba(34,197,94,0.12);
    border: 1px solid rgba(34,197,94,0.35); padding: 5px 9px; border-radius: 8px; margin-bottom: 9px;
  }
  .progress-wrap { height: 6px; border-radius: 99px; background: var(--bg-2); overflow: hidden; margin: 8px 0 6px; }
  .progress-bar { height: 100%; width: 0%; background: var(--accent); transition: width 0.12s; }
  .export-share-bar {
    display: none; align-items: center; justify-content: space-between; gap: 6px; flex-wrap: wrap;
    background: rgba(34,197,94,0.1); border: 1px solid rgba(34,197,94,0.38);
    border-radius: 10px; padding: 8px 10px; margin-bottom: 10px;
  }
  .export-share-bar.show { display: flex; }

  /* 7. UNIVERSAL CUSTOM MOBILE OPTION PICKER SHEET (REPLACES OS <SELECT>!) */
  .kp-picker-bg {
    position: absolute; inset: 0; z-index: 140;
    background: rgba(4,5,9,0.72); /* blur disabled for 120fps Android scroll */
    display: none; align-items: flex-end; justify-content: center;
  }
  .kp-picker-bg.show { display: flex; }
  .kp-picker-sheet {
    width: 100%; max-height: 76%; display: flex; flex-direction: column;
    background: var(--bg-1); border-top: 1px solid var(--border-hi);
    border-radius: 22px 22px 0 0; padding: 12px 13px calc(18px + var(--safe-bottom));
    box-shadow: 0 -24px 60px rgba(0,0,0,0.82);
    animation: kpSlideUp 0.18s cubic-bezier(0.2, 0.9, 0.25, 1);
  }
  @keyframes kpSlideUp { from { transform: translateY(28px); opacity: 0.5; } to { transform: translateY(0); opacity: 1; } }
  .kp-picker-head {
    display: flex; align-items: center; justify-content: space-between; gap: 8px;
    padding-bottom: 9px; border-bottom: 1px solid var(--border);
  }
  .kp-picker-title { font-family: var(--font-display); font-size: 13.5px; font-weight: 800; }
  .kp-picker-search { margin-top: 9px; width: 100%; }
  .kp-picker-grid {
    margin-top: 9px; overflow-y: auto; display: grid; grid-template-columns: 1fr 1fr; gap: 6px;
    padding-bottom: 4px;
  }
  .kp-picker-grid.single-col { grid-template-columns: 1fr; }
  .kp-picker-opt {
    background: #131722; border: 1px solid var(--border); border-radius: 10px;
    padding: 9px 10px; color: var(--text-0); font-size: 11px; font-weight: 600;
    cursor: pointer; display: flex; align-items: center; justify-content: space-between; gap: 6px;
    text-align: left; transition: all 0.12s;
  }
  .kp-picker-opt:hover { border-color: var(--border-hi); background: var(--bg-3); }
  .kp-picker-opt.active {
    background: var(--cyan-soft); border-color: rgba(76,194,255,0.55); color: #FFFFFF; font-weight: 700;
  }
  .kp-picker-chk {
    width: 16px; height: 16px; border-radius: 50%; flex-shrink: 0;
    border: 1.5px solid var(--border-hi); display: inline-flex; align-items: center; justify-content: center;
    font-size: 10px; color: transparent;
  }
  .kp-picker-opt.active .kp-picker-chk {
    background: var(--cyan); border-color: var(--cyan); color: #05070A; font-weight: 900;
  }

  /* ANDROID MATERIAL DIALOG */
  .kp-dialog-bg {
    position: absolute; inset: 0; z-index: 150;
    background: rgba(4,5,8,0.72); /* blur disabled for 120fps Android scroll */
    display: none; align-items: center; justify-content: center; padding: 18px;
  }
  .kp-dialog-bg.show { display: flex; }
  .kp-dialog {
    width: 100%; max-width: 330px; background: var(--bg-1);
    border: 1px solid var(--border-hi); border-radius: 18px;
    padding: 15px; box-shadow: 0 24px 60px rgba(0,0,0,0.7);
  }
  .kp-dialog h4 { margin: 0 0 10px; font-family: var(--font-display); font-size: 14px; }
  .kp-dialog-acts { display: flex; justify-content: flex-end; gap: 7px; margin-top: 12px; }

  /* =========================================================
     TRUE LANDSCAPE MOBILE PRO DRAWER LAYOUT (SIMULTANEOUS TIMELINE + RIGHT DECK!)
     ========================================================= */
  .kp-phone-shell.landscape .studio-topbar { height: 38px; }
  .kp-phone-shell.landscape .app {
    display: grid;
    grid-template-columns: 1fr auto;
    grid-template-rows: 38px minmax(0, 1fr) auto 44px;
  }
  .kp-phone-shell.landscape .studio-topbar { grid-column: 1 / -1; grid-row: 1; }
  .kp-phone-shell.landscape .stage-wrap { grid-column: 1; grid-row: 2; min-height: 0; }
  .kp-phone-shell.landscape .timeline-panel { grid-column: 1; grid-row: 3; display: flex !important; }
  .kp-phone-shell.landscape .tl-body { height: 92px; }
  .kp-phone-shell.landscape .studio-dock { grid-column: 1 / -1; grid-row: 4; height: 44px; padding: 2px 8px; }
  .kp-phone-shell.landscape .android-gesture,
  .kp-phone-shell.landscape .kp-deck-grab,
  .kp-phone-shell.landscape #kpDeckExpandBtn,
  .kp-phone-shell.landscape .kp-deck-tl-btn { display: none !important; }
  .kp-phone-shell.landscape .kp-tray {
    position: static !important; grid-column: 2; grid-row: 2 / 4;
    width: 0; height: auto !important; max-height: none; overflow: hidden; border-radius: 0 !important;
    border-top: none; border-left: 0 solid transparent; box-shadow: none !important;
  }
  .kp-phone-shell.landscape .kp-tray.open {
    display: flex; width: 288px; border-left: 1px solid var(--border-hi);
  }

  @media (orientation: landscape) and (max-height: 540px) {
    .studio-topbar { height: 38px; }
    .app {
      display: grid;
      grid-template-columns: 1fr auto;
      grid-template-rows: 38px minmax(0, 1fr) auto 44px;
    }
    .studio-topbar { grid-column: 1 / -1; grid-row: 1; }
    .stage-wrap { grid-column: 1; grid-row: 2; min-height: 0; }
    .timeline-panel { grid-column: 1; grid-row: 3; display: flex !important; }
    .tl-body { height: 92px; }
    .studio-dock { grid-column: 1 / -1; grid-row: 4; height: 44px; padding: 2px 8px; }
    .kp-deck-grab, #kpDeckExpandBtn, .kp-deck-tl-btn { display: none !important; }
    .kp-tray {
      position: static !important; grid-column: 2; grid-row: 2 / 4;
      width: 0; height: auto !important; max-height: none; overflow: hidden; border-radius: 0 !important;
      border-top: none; border-left: 0 solid transparent;
    }
    .kp-tray.open { display: flex; width: 288px; border-left: 1px solid var(--border-hi); }
  }

  .kp-hidden-compat { position: absolute; width: 0; height: 0; overflow: hidden; opacity: 0; pointer-events: none; }

  /* === V4 PRO STUDIO MOBILE ADDITIONS (MARKERS, SNAP, LAYER LOCK/SEARCH, EASING GRAPH) === */
  .tl-snap-line {
    position: absolute; top: 0; bottom: 0; width: 1.5px;
    background: linear-gradient(180deg, #fbbf24 0%, #38bdf8 100%);
    box-shadow: 0 0 8px rgba(251, 191, 36, 0.85);
    pointer-events: none; z-index: 28; display: none;
  }
  .tl-marker-flag {
    position: absolute; top: 1px; width: 16px; height: 18px;
    transform: translateX(-3px);
    display: inline-flex; align-items: center; justify-content: center;
    padding: 0; background: transparent; border: none;
    cursor: ew-resize; z-index: 19; user-select: none;
    filter: drop-shadow(0 1px 2px rgba(0,0,0,0.88));
  }
  .tl-marker-stem {
    position: absolute; top: 20px; bottom: 0; width: 1px;
    border-left: 1px dashed rgba(251, 191, 36, 0.35);
    pointer-events: none; z-index: 5;
  }
  .layer-search-bar {
    display: flex; align-items: center; gap: 5px;
    margin-bottom: 8px;
  }
  .layer-search-inp {
    flex: 1; min-width: 0; background: var(--bg-0);
    border: 1px solid var(--border); border-radius: 9px;
    color: var(--text-0); font-size: 11px; padding: 6px 9px; outline: none;
  }
  .layer-search-inp:focus { border-color: var(--cyan); }
  .layer-act.lock-on {
    color: #fbbf24 !important;
    background: rgba(251, 191, 36, 0.18);
    border-radius: 5px;
  }
  .layer-item.is-locked {
    border-color: rgba(251, 191, 36, 0.35);
  }
  .ease-mini-wrap {
    display: flex; align-items: center; gap: 6px; margin-top: 6px;
  }
  .ease-mini-canvas {
    width: 100%; height: 40px; background: var(--bg-0);
    border: 1px solid var(--border); border-radius: 8px; display: block;
  }


  /* === ANDROID 120FPS SCROLL CONTAINMENT & BACKGROUND 4K OPTIMIZER PILL === */
  .kp-tray-body, .tl-tracks, .layer-list, .modal, .kp-picker-list, .qe-panel {
    -webkit-overflow-scrolling: touch;
    overscroll-behavior: contain;
  }
  .kp-tray-body, .layer-list, .tl-tracks {
    contain: layout style;
  }
  .sec, .layer-item, .palette-item {
    contain: layout style;
  }
  .kp-seg-btn.kp-res-locked {
    opacity: 0.36 !important;
    color: var(--text-2) !important;
    cursor: not-allowed !important;
  }
  .kp-media-opt-pill {
    position: absolute; top: 8px; left: 50%; transform: translateX(-50%);
    z-index: 32; pointer-events: none;
    background: rgba(13, 17, 26, 0.94); border: 1px solid rgba(56, 189, 248, 0.55);
    color: #bae6fd; border-radius: 20px; padding: 4px 12px;
    font-family: var(--font-mono); font-size: 10px; font-weight: 700;
    display: none; align-items: center; gap: 7px;
    box-shadow: 0 6px 22px rgba(0, 0, 0, 0.65); white-space: nowrap;
  }
  .kp-media-opt-pill.show { display: inline-flex; }
  .kp-opt-dot {
    width: 7px; height: 7px; border-radius: 50%; background: #38bdf8;
    animation: kpPulseOpt 1s ease-in-out infinite;
  }
  @keyframes kpPulseOpt { 0%,100% { opacity: 0.35; transform: scale(0.85); } 50% { opacity: 1; transform: scale(1.2); } }
  .kp-dev-card {
    background: var(--bg-0); border: 1px solid var(--border); border-radius: 10px;
    padding: 8px 10px; margin-top: 8px; display: flex; align-items: center;
    justify-content: space-between; gap: 8px; font-size: 10px; color: var(--text-1);
  }


  .kp-risk-card {
    display: none;
    border-radius: 11px; padding: 9px 11px; margin-bottom: 10px;
    font-size: 10.5px; line-height: 1.45; border: 1px solid rgba(251,191,36,0.45);
    background: rgba(120,53,15,0.28); color: #FEF3C7;
  }
  .kp-risk-card.warn, .kp-risk-card.danger { display: block; }
  .kp-risk-card.warn {
    border-color: rgba(251,191,36,0.45); background: rgba(120,53,15,0.28); color: #FEF3C7;
  }
  .kp-risk-card.danger {
    border-color: rgba(248,113,113,0.58); background: rgba(127,29,29,0.34); color: #FEE2E2;
  }
  .kp-risk-head { font-weight: 800; font-size: 11px; display: flex; justify-content: space-between; align-items: center; gap: 6px; margin-bottom: 3px; }
  .kp-risk-rec { margin-top: 5px; padding-top: 5px; border-top: 1px solid rgba(255,255,255,0.1); font-size: 10px; color: #E2E8F0; }
  .kp-risk-actions { display: flex; gap: 6px; margin-top: 7px; }
  .kp-risk-apply {
    flex: 1; padding: 7px 10px; border-radius: 8px; border: none; cursor: pointer;
    background: linear-gradient(135deg, #38BDF8, #22C55E); color: #061018;
    font-weight: 800; font-size: 10.5px;
  }
  .kp-risk-anyway {
    padding: 7px 10px; border-radius: 8px; border: 1px solid rgba(255,255,255,0.22);
    background: rgba(15,23,42,0.7); color: #FCA5A5; font-weight: 700; font-size: 10px; cursor: pointer;
  }

</style>
</head>
<body>

<button class="exit-native-btn" onclick="kpSetNative(false)">← Phone Frame</button>

<div class="kp-stage-shell">
  <div class="kp-phone-shell" id="kpPhoneShell">
    <div class="kp-phone-screen">

      <div class="android-status">
        <span id="kpClock">9:41</span>
        <div class="punch-hole"></div>
        <div class="status-right">
          <svg viewBox="0 0 24 24" fill="currentColor"><path d="M2 20h3v-5H2v5zm5 0h3v-9H7v9zm5 0h3V7h-3v13zm5 0h3V3h-3v17z"/></svg>
          <svg viewBox="0 0 24 24" fill="currentColor"><path d="M16 7H4c-1.1 0-2 .9-2 2v6c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2v-1h2v-4h-2V9c0-1.1-.9-2-2-2zm0 8H4V9h12v6z"/><rect x="5.5" y="10.5" width="8.5" height="3" rx="0.8"/></svg>
        </div>
      </div>

      <div class="app" id="appRoot">
        <!-- 1. STUDIO TOP BAR -->
        <header class="studio-topbar">
          <div class="tb-left">
            <button class="tb-icon" title="Back to KinePlot Home" onclick="kpBackHome()">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><polyline points="15 18 9 12 15 6"/></svg>
            </button>
            <button class="proj-title-btn" onclick="kpRenameProject()">
              <div class="proj-title-txt" id="kpTitleTxt">KinePlot Board</div>
              <div class="proj-sub-txt" id="kpMetaTxt">16:9 · 1080p · 3D V3</div>
            </button>
          </div>
          <div class="tb-right">
            <div class="mode-mini">
              <button class="btn sm" id="mode2dBtn">2D</button>
              <button class="btn sm active" id="mode3dBtn">3D</button>
            </div>
            <button class="tb-icon" id="undoBtn" title="Undo">↶</button>
            <button class="tb-icon" id="redoBtn" title="Redo">↷</button>
            <button class="export-cta" id="openExportBtn">Export ↑</button>
          </div>
        </header>

        <!-- 2. CENTER LIVE ENGINE STAGE -->
        <main class="stage-wrap" id="stageWrap">
          <div class="stage-hud-top">
            <div class="hud-pill">
              <button class="btn sm cyan" id="toggleEditModeBtn">Cam View</button>
              <button class="btn sm" id="lock2dBtn" title="2D Lock (Z-Depth + Camera Only)">2D Lock</button>
              <button class="btn sm" id="guidesBtn">Guides</button>
              <button class="btn sm" id="kpMultiBtn" onclick="kpToggleMulti()">Multi</button>
            </div>
            <div class="hud-pill">
              <button class="btn sm active" id="toolSelectBtn" onclick="kpSetToolMode('select')">Select</button>
              <button class="btn sm" id="toolPanBtn" onclick="kpSetToolMode('pan')">Pan</button>
              <button class="btn sm" id="toolLinkBtn" onclick="kpSetToolMode('link')">Yarn</button>
              <button class="btn sm" id="toolOrbitBtn" onclick="kpSetToolMode('orbit')">Orbit</button>
              <button class="btn sm" id="toolLassoBtn" onclick="kpSetToolMode('lasso')">Lasso</button>
            </div>
          </div>

          <div class="tool-banner" id="toolBanner"><span>YARN LINK: Tap Source → Tap Target</span><button type="button" class="tb-done" onclick="kpSetToolMode('select')">Done</button></div>
          <canvas id="stageCanvas"></canvas>
          <div class="kp-media-opt-pill" id="kpMediaOptPill"><span class="kp-opt-dot"></span><span id="kpMediaOptText">Optimizing 4K media...</span></div>
          <div class="stage-toast" id="stageToast"></div>

          <!-- ON-STAGE 3D & TRANSFORM SCRUB DIAL -->
          <div class="kp-dial-bar" id="kpDialBar">
            <div class="kp-dial-top">
              <span style="font-family:var(--font-mono);font-size:8.5px;color:var(--text-2);flex-shrink:0" id="kpDialTargetLbl">CAM</span>
              <button class="kp-dial-tab active" data-dial="z" onclick="kpSetDialAxis('z')">Z-Depth</button>
              <button class="kp-dial-tab" data-dial="rotX" onclick="kpSetDialAxis('rotX')">Pitch X°</button>
              <button class="kp-dial-tab" data-dial="rotY" onclick="kpSetDialAxis('rotY')">Yaw Y°</button>
              <button class="kp-dial-tab" data-dial="rot" onclick="kpSetDialAxis('rot')">Roll Z°</button>
              <button class="kp-dial-tab" data-dial="scale" onclick="kpSetDialAxis('scale')">Scale %</button>
              <button class="btn sm cyan" style="margin-left:auto" onclick="kpDialKeyframe()">◆ KF</button>
              <button class="btn sm" onclick="kpDialResetAxis()">↺ 0</button>
              <button class="btn sm" onclick="kpToggleDial(false)">✕</button>
            </div>
            <div class="kp-dial-row">
              <button class="btn sm" onclick="kpDialStep(-1)">−</button>
              <input type="range" id="kpDialRange" min="-1200" max="1200" step="1" value="0" />
              <button class="btn sm" onclick="kpDialStep(1)">+</button>
              <span class="kp-dial-val" id="kpDialVal">0</span>
            </div>
          </div>

          <!-- CONTEXTUAL SELECTION PILL BAR -->
          <div class="kp-context-bar" id="kpContextBar">
            <span class="kp-ctx-tag" id="kpCtxTag">1 Selected</span>
            <button class="btn sm cyan" onclick="kpOpenSelectionQuickEdit()">Quick</button>
            <button class="btn sm" onclick="kpToggleDial()">Dial</button>
            <button class="btn sm amber" id="kpCtxGroupBtn" style="display:none" onclick="kpCtxAction('group')">Group</button>
            <button class="btn sm" id="kpCtxUngroupBtn" style="display:none" onclick="kpCtxAction('ungroup')">Ungroup</button>
            <button class="btn sm" id="kpCtxAlignBtn" style="display:none" onclick="kpCtxAction('alignEnds')">Align</button>
            <button class="btn sm" id="kpCtxMoveGrpBtn" style="display:none" onclick="kpToggleMoveGroup()">Move Grp</button>
            <button class="btn sm amber" id="kpCtxSplitBtn" onclick="kpCtxAction('split')">Split</button>
            <button class="btn sm" id="kpCtxDupBtn" onclick="kpCtxAction('dup')">Dup</button>
            <button class="btn sm" onclick="kpOpenTray('edit')">Inspect</button>
            <button class="btn sm" style="color:#FCA5A5" onclick="kpCtxAction('del')">Del</button>
          </div>

          <div class="stage-hud-bottom">
            <div style="display:flex;gap:4px;">
              <button class="btn sm cyan" id="addKfQuickBtn">◆ Cam</button>
              <button class="btn sm" id="addElKfQuickBtn">◆ El</button>
              <button class="btn sm" id="autoKfBtn">● Auto</button>
              <button class="btn sm cyan" id="kpPinchModeBtn" onclick="kpOpenQuickCamSheet()">🎥 Cam Quick</button>
              <button class="btn sm" id="kpDialToggleBtn" onclick="kpToggleDial()" style="display:none">3D Dial</button>
            </div>
            <div style="display:flex;gap:4px;align-items:center;">
              <button class="btn sm" id="frameSelectedBtn" title="Focus Selected">Focus</button>
              <button class="btn sm" id="resetCamBtn" title="Wide Shot" style="display:none"><span id="hudCamStats">1.00×</span></button>
            </div>
          </div>
        </main>

        <!-- 3. REAL 3D V4 MULTI-TRACK TIMELINE -->
        <section class="timeline-panel">
          <div class="tl-transport">
            <div class="tl-grp">
              <button class="btn sm primary" id="playBtn">▶</button>
              <button class="btn sm" id="stopBtn" title="0:00" style="display:none">⏮</button>
              <button class="btn sm" id="stepBackBtn">◀</button>
              <button class="btn sm" id="stepFwdBtn">▶</button>
              <div class="timecode" id="timecodeDisplay">00:00.00</div>
              <input type="number" id="durationInput" value="12" min="3" max="3600" step="1" title="Duration (seconds)" style="display:none" />
            </div>
            <div class="tl-grp">
              <button class="btn sm active" id="loopBtn" title="Loop" aria-label="Loop" style="padding:0 7px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="17 1 21 5 17 9"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 23 3 19 7 15"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/></svg></button>
              <button class="btn sm" id="liveEditBtn" title="Live Edit">Live</button>
              <button class="btn sm active" id="tlSnapBtn" title="Magnetic Timeline Snap">🧲</button>
              <button class="btn sm" id="tlAddMarkerBtn" style="border-color:rgba(251,191,36,0.45);color:#fde047" title="Add Marker Flag">🚩</button>
              <button class="btn sm" id="tlZoomOutBtn">−</button>
              <button class="btn sm" id="tlZoomFitBtn">Fit</button>
              <button class="btn sm" id="tlZoomInBtn">+</button>
              <button class="btn sm" onclick="document.querySelector('.tl-body').classList.toggle('compact-tl')" title="Compact Timeline">⇕</button>
            </div>
          </div>

          <div class="tl-ribbon">
            <button class="btn sm" id="tlAddVoBtn" style="display:none">+ VO</button>
            <input type="file" id="voFileInput" accept="audio/*" style="display:none" />
            <button class="btn sm" id="tlAddMusicBtn" style="display:none">+ Music</button>
            <button class="btn sm" id="tlAddMusicTrackBtn" style="display:none">+ Track</button>
            <input type="file" id="musicFileInput" accept="audio/*" multiple style="display:none" />
            <button class="btn sm" id="kpTlLassoBtn" onclick="kpToggleTlLasso()" style="display:none">Box</button>
            <button class="btn sm amber" id="tlSplitBtn" title="Split" aria-label="Split" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="3" x2="12" y2="21"/><path d="M8 7H5a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h3"/><path d="M16 7h3a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-3"/></svg></button>
            <button class="btn sm" id="tlCutBtn" title="Cut" aria-label="Cut" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="6" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><line x1="20" y1="4" x2="8.12" y2="15.88"/><line x1="14.47" y1="14.48" x2="20" y2="20"/><line x1="8.12" y1="8.12" x2="12" y2="12"/></svg></button>
            <button class="btn sm" id="tlCopyBtn" title="Copy" aria-label="Copy" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg></button>
            <button class="btn sm" id="tlPasteBtn" title="Paste" aria-label="Paste" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><rect x="8" y="2" width="8" height="4" rx="1" ry="1"/></svg></button>
            <button class="btn sm amber" id="tlGroupBtn">Group</button>
            <button class="btn sm" id="tlUngroupBtn">Ungroup</button>
            <button class="btn sm" id="kpTlLayerUpBtn" onclick="kpShiftSelectedLayer(1)" title="Move Layer Up" aria-label="Move Layer Up" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="19" x2="12" y2="5"/><polyline points="5 12 12 5 19 12"/></svg></button>
            <button class="btn sm" id="kpTlLayerDownBtn" onclick="kpShiftSelectedLayer(-1)" title="Move Layer Down" aria-label="Move Layer Down" style="padding:0 8px"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="5" x2="12" y2="19"/><polyline points="19 12 12 19 5 12"/></svg></button>
            <button class="btn sm" id="kpTlDelBtn" onclick="kpCtxAction('del')" title="Delete Selected" aria-label="Delete Selected" style="padding:0 8px;color:#FCA5A5;border-color:rgba(248,113,113,0.35)"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg></button>
            <button class="btn sm cyan" id="tlAddKfBtn" style="display:none">◆ +Cam KF</button>
            <button class="btn sm" id="tlDelKfBtn" style="display:none">✕ Del KF</button>
            <button class="btn sm amber" id="choreographBtn" style="display:none">Auto Seq</button>
          </div>

          <div class="tl-body">
            <div class="tl-labels" id="tlLabels"></div>
            <div class="tl-tracks" id="tlTracks">
              <div class="tl-inner" id="tlInner">
                <div class="tl-ruler" id="tlRuler"></div>
                <div id="tlRows"></div>
                <div class="tl-marquee" id="tlMarquee"></div>
                <div class="tl-snap-line" id="tlSnapLine"></div>
                <div class="playhead" id="playhead"></div>
              </div>
            </div>
          </div>
        </section>

        <!-- 4. PRO NON-OCCLUDING SPLIT-DECK EDITING STUDIO -->
        <div class="kp-tray" id="kpTray">
          <div class="kp-deck-grab" id="kpDeckGrab" title="Swipe up to expand / down for Timeline"></div>
          <div class="kp-tray-head">
            <div class="kp-tray-title-wrap">
              <span class="kp-tray-ico" id="kpTrayIco">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1"><rect x="3" y="3" width="18" height="18" rx="4"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/></svg>
              </span>
              <div class="kp-tray-title" id="kpTrayTitle">Element Studio</div>
            </div>
            <div class="kp-tray-actions">
              <button class="kp-deck-play" id="kpDeckPlayBtn" onclick="document.getElementById('playBtn')?.click()" title="Play / Pause Preview">
                <span id="kpDeckPlayGlyph">▶</span>
                <span id="kpDeckTime">00:00.0</span>
              </button>
              <button class="kp-deck-tl-btn" onclick="kpCloseTray()" title="Switch back to Timeline">Timeline</button>
              <button class="kp-deck-icon-btn" id="kpDeckExpandBtn" onclick="kpToggleDeckExpand()" title="Expand / Split Height">⤢</button>
              <button class="kp-deck-icon-btn" onclick="kpCloseTray()" title="Close Deck">×</button>
            </div>
          </div>

          <!-- CONTEXTUAL SUB-TAB PILL RIBBON -->
          <div class="kp-subtab-bar" id="kpSubtabBar"></div>

          <div class="kp-tray-body" id="kpTrayBody">

            <!-- PANE A: PRO CATEGORIZED ASSET & MEDIA BROWSER -->
            <div class="kp-pane" id="kpPane-add">
              <div class="palette-grid" id="kpPaletteGrid">
                <div class="palette-item" data-add="photo" data-cat="evidence">
                  <div class="kp-tile-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg></div>
                  <div class="kp-tile-meta"><b>Polaroid</b><small>Framed photo</small></div>
                </div>
                <div class="palette-item" data-add="suspect" data-cat="evidence">
                  <div class="kp-tile-ico crimson"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg></div>
                  <div class="kp-tile-meta"><b>Suspect</b><small>Profile card</small></div>
                </div>
                <div class="palette-item" data-add="dossier" data-cat="evidence">
                  <div class="kp-tile-ico amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg></div>
                  <div class="kp-tile-meta"><b>Dossier</b><small>Case report</small></div>
                </div>
                <div class="palette-item" data-add="newspaper" data-cat="evidence">
                  <div class="kp-tile-ico amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9c0-1.1.9-2 2-2h2"/><path d="M10 6h8"/><path d="M10 10h8"/><path d="M10 14h4"/></svg></div>
                  <div class="kp-tile-meta"><b>Press Clip</b><small>Headline tear</small></div>
                </div>
                <div class="palette-item" data-add="map" data-cat="evidence">
                  <div class="kp-tile-ico emerald"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="1 6 1 22 8 18 16 22 23 18 23 2 16 6 8 2 1 6"/><line x1="8" y1="2" x2="8" y2="18"/><line x1="16" y1="6" x2="16" y2="22"/></svg></div>
                  <div class="kp-tile-meta"><b>Map Intel</b><small>GPS sector</small></div>
                </div>
                <div class="palette-item" data-add="image" data-cat="media">
                  <div class="kp-tile-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="3"/><path d="m3 16 5-5 4 4 5-6 4 5"/></svg></div>
                  <div class="kp-tile-meta"><b>Clean Image</b><small>Borderless PNG</small></div>
                </div>
                <div class="palette-item" data-add="video" data-cat="media">
                  <div class="kp-tile-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="15" height="16" rx="2.5"/><polygon points="17 9 22 6 22 18 17 15 17 9"/></svg></div>
                  <div class="kp-tile-meta"><b>Video Clip</b><small>Motion footage</small></div>
                </div>
                <div class="palette-item" data-add="wiretap" data-cat="media">
                  <div class="kp-tile-ico emerald"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M2 12h3l2-6 4 12 3-8 2 4h6"/></svg></div>
                  <div class="kp-tile-meta"><b>Wiretap</b><small>Waveform card</small></div>
                </div>
                <div class="palette-item" data-add="text" data-cat="markup">
                  <div class="kp-tile-ico amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><polyline points="4 7 4 4 20 4 20 7"/><line x1="9" y1="20" x2="15" y2="20"/><line x1="12" y1="4" x2="12" y2="20"/></svg></div>
                  <div class="kp-tile-meta"><b>Kinetic Text</b><small>25 title styles</small></div>
                </div>
                <div class="palette-item" data-add="sticky" data-cat="markup">
                  <div class="kp-tile-ico amber"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15.5 3H5a2 2 0 0 0-2 2v14c0 1.1.9 2 2 2h14a2 2 0 0 0 2-2V8.5L15.5 3Z"/><polyline points="15 3 15 9 21 9"/></svg></div>
                  <div class="kp-tile-meta"><b>Sticky Note</b><small>Handwritten</small></div>
                </div>
                <div class="palette-item" data-add="stamp" data-cat="markup">
                  <div class="kp-tile-ico crimson"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="14" width="18" height="6" rx="1.5"/><path d="M9 14V8a3 3 0 0 1 6 0v6"/></svg></div>
                  <div class="kp-tile-meta"><b>Ink Stamp</b><small>Classified seal</small></div>
                </div>
                <div class="palette-item" data-add="marker" data-cat="markup">
                  <div class="kp-tile-ico crimson"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M8 12h8"/></svg></div>
                  <div class="kp-tile-meta"><b>Red Marker</b><small>Circle / arrow</small></div>
                </div>
                <div class="palette-item" data-add="shape3d" data-cat="3d">
                  <div class="kp-tile-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2 2 7l10 5 10-5-10-5Z"/><path d="m2 17 10 5 10-5"/><path d="M2 7v10"/><path d="M22 7v10"/><path d="M12 12v10"/></svg></div>
                  <div class="kp-tile-meta"><b>3D Shapes</b><small>20 meshes</small></div>
                </div>
                <div class="palette-item" data-add="connector" data-cat="3d">
                  <div class="kp-tile-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="6" cy="18" r="3"/><circle cx="18" cy="6" r="3"/><path d="M8.5 15.5 15.5 8.5"/></svg></div>
                  <div class="kp-tile-meta"><b>Connector</b><small>Smart snap line</small></div>
                </div>
                <div class="palette-item" id="quickLinkBtn" data-cat="3d">
                  <div class="kp-tile-ico crimson"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6c4 8 12-4 16 12"/><circle cx="4" cy="6" r="2.5"/><circle cx="20" cy="18" r="2.5"/></svg></div>
                  <div class="kp-tile-meta"><b>Yarn Thread</b><small>Physics string</small></div>
                </div>
              </div>

              <div class="kp-import-bar">
                <div class="kp-import-card" id="photoUploadZone">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
                  <span>Import Photo</span>
                  <input type="file" id="quickImgInput" accept="image/*" style="display:none" />
                </div>
                <div class="kp-import-card" onclick="kpCloseTray();document.getElementById('voFileInput').click()">
                  <svg viewBox="0 0 24 24" fill="none" stroke="#4ADE80" stroke-width="2"><path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><line x1="12" y1="19" x2="12" y2="23"/></svg>
                  <span>Voiceover</span>
                </div>
                <div class="kp-import-card" onclick="kpCloseTray();document.getElementById('musicFileInput').click()">
                  <svg viewBox="0 0 24 24" fill="none" stroke="#C084FC" stroke-width="2"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg>
                  <span>Music Track</span>
                </div>
              </div>
            </div>

            <!-- PANE B: REAL ENGINE INSPECTOR (AUTOMATICALLY SUB-TABBED & ENHANCED!) -->
            <div class="kp-pane" id="kpPane-inspector">
              <div class="tabs">
                <div class="tab active" data-tab="element">Element</div>
                <div class="tab" data-tab="board">Board & FX</div>
                <div class="tab" data-tab="camera">Camera & SFX</div>
              </div>
              <div id="inspectorBody"></div>
            </div>

            <!-- PANE C: REAL SCENE LAYERS -->
            <div class="kp-pane" id="kpPane-layers">
              <div style="display:flex;align-items:center;justify-content:space-between;font-family:var(--font-mono);font-size:9.5px;color:var(--text-2);margin-bottom:8px;">
                <span>SCENE STACK (<span id="layerCount">0</span>)</span>
                <button class="btn sm cyan" onclick="kpOpenTray('add')">+ Add Layer</button>
              </div>
              <div class="layer-search-bar">
                <input type="search" class="layer-search-inp" id="layerSearchInput" placeholder="Filter layers..." />
                <button class="btn sm" id="layerShowAllBtn" title="Show all hidden layers">👁</button>
                <button class="btn sm" id="layerUnlockAllBtn" title="Unlock all locked layers">🔓</button>
              </div>
              <div class="layer-list" id="layerList"></div>
            </div>

            <!-- PANE D: PRO STUDIO PROJECT, SPECS & TEMPLATES (ZERO NATIVE DROPDOWNS!) -->
            <div class="kp-pane" id="kpPane-project">
              <!-- Hidden real engine controls kept 100% wired underneath -->
              <div style="display:none">
                <select id="templateSelect">
                  <option value="truecrime">1. True Crime Conspiracy Web</option>
                  <option value="heist">2. Follow The Money (Heist)</option>
                  <option value="coldwar">3. Cold War Classified Dossier</option>
                  <option value="editorial">4. Documentary Essay (Vox Style)</option>
                  <option value="viral916">5. 9:16 Viral Hook (Shorts/Reels)</option>
                  <option value="fraud">6. Tech Startup Fraud & Leak</option>
                  <option value="coldcase">7. Unsolved Cold Case File</option>
                  <option value="cyber">8. Cyber Espionage / Darknet</option>
                  <option value="archive">9. 1924 Historical Secret Archive</option>
                  <option value="monopoly">10. Corporate Monopoly Power Web</option>
                  <option value="showcase3d">11. 3D Master Showcase (10s All-FX)</option>
                  <option value="trailer">12. Official Studio Trailer (15s Epic 3D)</option>
                  <option value="blank">Blank Canvas</option>
                </select>
                <button id="loadTemplateBtn">Load</button>
                <select id="aspectSelect">
                  <option value="16:9">16:9 Doc</option>
                  <option value="9:16">9:16 Reels</option>
                  <option value="1:1">1:1 Square</option>
                  <option value="21:9">21:9 Cinema</option>
                  <option value="4:5">4:5 Portrait</option>
                </select>
                <select id="resSelect">
                  <option value="720">720p HD</option>
                  <option value="1080" selected>1080p HD</option>
                  <option value="1440">1440p 2K</option>
                  <option value="2160">4K UHD</option>
                </select>
                <select id="fpsSelect">
                  <option value="24">24 fps</option>
                  <option value="30" selected>30 fps</option>
                  <option value="60">60 fps</option>
                </select>
                <select id="previewQualSelect">
                  <option value="auto" selected>Auto</option>
                  <option value="smooth">Smooth</option>
                  <option value="original">Original</option>
                </select>
              </div>

              <!-- SUB-PANE 1: CANVAS & OUTPUT SPECS -->
              <div class="kp-proj-sub" id="kpProjSub-specs">
                <div class="sec-title"><span>Aspect Ratio Framing</span><span id="kpProjRatioReadout" style="color:var(--cyan)">16:9</span></div>
                <div class="kp-ratio-row" id="kpRatioCards">
                  <button type="button" class="kp-ratio-card active" data-val="16:9" onclick="kpPickSelect('aspectSelect','16:9')">
                    <div class="kp-rbox" style="width:28px;height:16px"></div><b>16:9</b>
                  </button>
                  <button type="button" class="kp-ratio-card" data-val="9:16" onclick="kpPickSelect('aspectSelect','9:16')">
                    <div class="kp-rbox" style="width:14px;height:25px"></div><b>9:16</b>
                  </button>
                  <button type="button" class="kp-ratio-card" data-val="1:1" onclick="kpPickSelect('aspectSelect','1:1')">
                    <div class="kp-rbox" style="width:20px;height:20px"></div><b>1:1</b>
                  </button>
                  <button type="button" class="kp-ratio-card" data-val="21:9" onclick="kpPickSelect('aspectSelect','21:9')">
                    <div class="kp-rbox" style="width:32px;height:14px"></div><b>21:9</b>
                  </button>
                  <button type="button" class="kp-ratio-card" data-val="4:5" onclick="kpPickSelect('aspectSelect','4:5')">
                    <div class="kp-rbox" style="width:18px;height:23px"></div><b>4:5</b>
                  </button>
                </div>

                <div class="field">
                  <label>Master Output Resolution <span class="val" id="kpProjResReadout">1080p FHD</span></label>
                  <div class="kp-seg" data-sync-select="resSelect">
                    <button type="button" class="kp-seg-btn" data-val="720" onclick="kpPickSelect('resSelect','720')">720p HD</button>
                    <button type="button" class="kp-seg-btn active accent" data-val="1080" onclick="kpPickSelect('resSelect','1080')">1080p FHD</button>
                    <button type="button" class="kp-seg-btn" data-val="1440" onclick="kpPickSelect('resSelect','1440')">1440p 2K</button>
                    <button type="button" class="kp-seg-btn" data-val="2160" onclick="kpPickSelect('resSelect','2160')">2160p 4K</button>
                  </div>
                </div>

                <div class="row2">
                  <div class="field">
                    <label>Frame Rate</label>
                    <div class="kp-seg" data-sync-select="fpsSelect">
                      <button type="button" class="kp-seg-btn" data-val="24" onclick="kpPickSelect('fpsSelect','24')">24</button>
                      <button type="button" class="kp-seg-btn active accent" data-val="30" onclick="kpPickSelect('fpsSelect','30')">30 fps</button>
                      <button type="button" class="kp-seg-btn" data-val="60" onclick="kpPickSelect('fpsSelect','60')">60</button>
                    </div>
                  </div>
                  <div class="field">
                    <label>Viewport Quality</label>
                    <div class="kp-seg" data-sync-select="previewQualSelect">
                      <button type="button" class="kp-seg-btn active" data-val="auto" onclick="kpPickSelect('previewQualSelect','auto')">Auto</button>
                      <button type="button" class="kp-seg-btn" data-val="smooth" onclick="kpPickSelect('previewQualSelect','smooth')">Fast</button>
                      <button type="button" class="kp-seg-btn" data-val="original" onclick="kpPickSelect('previewQualSelect','original')">Full</button>
                    </div>
                  </div>
                </div>
                <div class="kp-dev-card">
                  <div>
                    <div style="font-weight:700;color:var(--text-0);font-size:10.5px" id="kpDevTitle">Device Hardware Profile</div>
                    <div style="font-family:var(--font-mono);font-size:9.5px;color:var(--cyan)" id="kpDevMeta">Scanning hardware...</div>
                  </div>
                  <button type="button" class="btn sm cyan" onclick="window.__KP_RESCAN_DEVICE && window.__KP_RESCAN_DEVICE()">↻ Re-Scan</button>
                </div>
              </div>

              <!-- SUB-PANE 2: VISUAL DOCUMENTARY TEMPLATES -->
              <div class="kp-proj-sub kp-sec-hidden" id="kpProjSub-templates">
                <div class="kp-tpl-grid" id="kpProjTplGrid"></div>
              </div>

              <!-- SUB-PANE 3: SAVE, BACKUP & FRAME CAPTURE -->
              <div class="kp-proj-sub kp-sec-hidden" id="kpProjSub-backup">
                <div class="kp-act-grid">
                  <button type="button" class="kp-act-card" id="autoSaveBtn">
                    <svg viewBox="0 0 24 24" fill="none" stroke="#4ADE80" stroke-width="2.1"><path d="M12 22c5.523 0 10-4.477 10-10S17.523 2 12 2 2 6.477 2 12s4.477 10 10 10z"/><polyline points="9 12 11 14 15 10"/></svg>
                    <div><b>Auto-Save</b><small>Device IndexedDB</small></div>
                  </button>
                  <button type="button" class="kp-act-card" id="exportPngBtn">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="12" cy="13" r="4"/><line x1="8" y1="6" x2="8.01" y2="6"/></svg>
                    <div><b>PNG Still</b><small>Full-res frame</small></div>
                  </button>
                  <button type="button" class="kp-act-card" id="saveProjBtn">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                    <div><b>Export .json</b><small>Portable backup</small></div>
                  </button>
                  <button type="button" class="kp-act-card" id="loadProjBtn">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
                    <div><b>Import .json</b><small>Restore board</small></div>
                  </button>
                </div>
                <input type="file" id="projFileInput" accept=".json" style="display:none" />
                <button type="button" class="btn" style="width:100%;justify-content:center;padding:9px;" onclick="kpBackHome()">← Save &amp; Return to KinePlot Hub</button>
              </div>
            </div>

          </div>
        </div>

        <!-- 5. 6-TOOL BOTTOM DOCK -->
        <nav class="studio-dock" aria-label="Studio Tools">
          <button class="tool-btn" data-kp-tray="add" onclick="kpToggleTray('add')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1"><rect x="3" y="3" width="18" height="18" rx="4"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/></svg>
            <span>Add</span>
          </button>
          <button class="tool-btn" data-kp-tray="edit" onclick="kpToggleTray('edit')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/><line x1="1" y1="14" x2="7" y2="14"/><line x1="9" y1="8" x2="15" y2="8"/><line x1="17" y1="16" x2="23" y2="16"/></svg>
            <span>Edit</span>
          </button>
          <button class="tool-btn" data-kp-tray="board" onclick="kpToggleTray('board')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 3v18"/><path d="M12 8l6.5-3.5"/><path d="M12 13l7.5-4"/></svg>
            <span>Board FX</span>
          </button>
          <button class="tool-btn" data-kp-tray="camera" onclick="kpToggleTray('camera')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2.5"/></svg>
            <span>Camera</span>
          </button>
          <button class="tool-btn" data-kp-tray="layers" onclick="kpToggleTray('layers')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>
            <span>Layers</span>
          </button>
          <button class="tool-btn" data-kp-tray="project" onclick="kpToggleTray('project')">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/></svg>
            <span>Project</span>
          </button>
        </nav>
        <div class="android-gesture"></div>

        <!-- 6. PRO BROADCAST EXPORT SHEET (SEGMENTED PILLS — ZERO DROPDOWNS!) -->
        <div class="modal-backdrop" id="exportModal">
          <div class="modal">
            <h3><span>Export Master Video</span><button class="btn sm" id="closeExportBtn">✕</button></h3>
            <div class="export-badge" id="exportEngineBadge">⚡ Engine Ready</div>

            <!-- Hidden real selects synced 100% with segmented pills -->
            <div style="display:none">
              <select id="exportRenderMode"><option value="2d">2D Flat</option><option value="3d">3D Camera</option></select>
              <select id="exportSpeedMode"><option value="fast" selected>Fast</option><option value="quality">Quality</option></select>
              <select id="exportFormat"><option value="mp4" selected>MP4</option><option value="webm">WebM</option></select>
              <select id="exportRes"><option value="720">720</option><option value="1080" selected>1080</option><option value="1440">1440</option><option value="2160">2160</option></select>
              <select id="exportFps"><option value="24">24</option><option value="30" selected>30</option><option value="60">60</option></select>
              <select id="exportBitrate">
                <option value="80000000">80M</option><option value="50000000">50M</option><option value="30000000">30M</option>
                <option value="18000000" selected>18M</option><option value="10000000">10M</option><option value="5000000">5M</option>
              </select>
              <select id="exportThermalMode">
                <option value="cool">Cool (No Heat)</option>
                <option value="balanced" selected>Balanced</option>
                <option value="turbo">Turbo</option>
              </select>
              <select id="exportAudioMode"><option value="sfx">SFX + VO + Music</option><option value="silent">Silent</option></select>
              <select id="exportRangeMode"><option value="full">Full</option><option value="section">Section</option></select>
            </div>

            <div id="exportSummary" style="background:#0A0C10;padding:8px 10px;border-radius:9px;border:1px solid var(--border);font-family:var(--font-mono);color:var(--cyan);font-size:10px;margin-bottom:8px"></div>
            <div id="kpExportRiskCard" class="kp-risk-card"></div>

            <div class="row2">
              <div class="field">
                <label>Render Space</label>
                <div class="kp-seg" data-sync-select="exportRenderMode">
                  <button type="button" class="kp-seg-btn" data-val="2d" onclick="kpPickSelect('exportRenderMode','2d')">2D Flat</button>
                  <button type="button" class="kp-seg-btn active accent" data-val="3d" onclick="kpPickSelect('exportRenderMode','3d')">3D Camera</button>
                </div>
              </div>
              <div class="field">
                <label>Format</label>
                <div class="kp-seg" data-sync-select="exportFormat">
                  <button type="button" class="kp-seg-btn active accent" data-val="mp4" onclick="kpPickSelect('exportFormat','mp4')">MP4 H.264</button>
                  <button type="button" class="kp-seg-btn" data-val="webm" onclick="kpPickSelect('exportFormat','webm')">WebM VP9</button>
                </div>
              </div>
            </div>

            <div class="field">
              <label>Resolution</label>
              <div class="kp-seg" data-sync-select="exportRes">
                <button type="button" class="kp-seg-btn" data-val="720" onclick="kpPickSelect('exportRes','720')">720p</button>
                <button type="button" class="kp-seg-btn active accent" data-val="1080" onclick="kpPickSelect('exportRes','1080')">1080p FHD</button>
                <button type="button" class="kp-seg-btn" data-val="1440" onclick="kpPickSelect('exportRes','1440')">1440p 2K</button>
                <button type="button" class="kp-seg-btn" data-val="2160" onclick="kpPickSelect('exportRes','2160')">4K UHD</button>
              </div>
            </div>

            <div class="row2">
              <div class="field">
                <label>Frame Rate</label>
                <div class="kp-seg" data-sync-select="exportFps">
                  <button type="button" class="kp-seg-btn" data-val="24" onclick="kpPickSelect('exportFps','24')">24</button>
                  <button type="button" class="kp-seg-btn active accent" data-val="30" onclick="kpPickSelect('exportFps','30')">30 fps</button>
                  <button type="button" class="kp-seg-btn" data-val="60" onclick="kpPickSelect('exportFps','60')">60</button>
                </div>
              </div>
              <div class="field">
                <label>Audio Bus</label>
                <div class="kp-seg" data-sync-select="exportAudioMode">
                  <button type="button" class="kp-seg-btn active accent" data-val="sfx" onclick="kpPickSelect('exportAudioMode','sfx')">Full Mix</button>
                  <button type="button" class="kp-seg-btn" data-val="silent" onclick="kpPickSelect('exportAudioMode','silent')">Silent</button>
                </div>
              </div>
            </div>

            <div class="field">
              <label>Target Bitrate &amp; Encoder Profile</label>
              <div class="kp-seg" data-sync-select="exportBitrate" style="margin-bottom:6px">
                <button type="button" class="kp-seg-btn" data-val="5000000" onclick="kpPickSelect('exportBitrate','5000000')">5M</button>
                <button type="button" class="kp-seg-btn active accent" data-val="10000000" onclick="kpPickSelect('exportBitrate','10000000')">10M</button>
                <button type="button" class="kp-seg-btn" data-val="18000000" onclick="kpPickSelect('exportBitrate','18000000')">18M</button>
                <button type="button" class="kp-seg-btn" data-val="30000000" onclick="kpPickSelect('exportBitrate','30000000')">30M</button>
                <button type="button" class="kp-seg-btn" data-val="50000000" onclick="kpPickSelect('exportBitrate','50000000')">50M</button>
                <button type="button" class="kp-seg-btn" data-val="80000000" onclick="kpPickSelect('exportBitrate','80000000')">80M</button>
              </div>
              <div class="kp-seg" data-sync-select="exportSpeedMode" style="margin-bottom:6px">
                <button type="button" class="kp-seg-btn active" data-val="fast" onclick="kpPickSelect('exportSpeedMode','fast')">HW Zero-Drop H.264</button>
                <button type="button" class="kp-seg-btn" data-val="quality" onclick="kpPickSelect('exportSpeedMode','quality')">High Profile Master</button>
              </div>
              <label style="margin-top:4px">Phone Thermal &amp; Smoothness Pacing</label>
              <div class="kp-seg" data-sync-select="exportThermalMode">
                <button type="button" class="kp-seg-btn" data-val="cool" onclick="kpPickSelect('exportThermalMode','cool')">❄️ Cool (No Heat)</button>
                <button type="button" class="kp-seg-btn active accent" data-val="balanced" onclick="kpPickSelect('exportThermalMode','balanced')">⚡ Balanced</button>
                <button type="button" class="kp-seg-btn" data-val="turbo" onclick="kpPickSelect('exportThermalMode','turbo')">🚀 Turbo</button>
              </div>
            </div>

            <div class="field">
              <label>Timeline Range</label>
              <div class="row3" style="margin-bottom:6px">
                <div class="kp-seg" data-sync-select="exportRangeMode">
                  <button type="button" class="kp-seg-btn active" data-val="full" onclick="kpPickSelect('exportRangeMode','full')">Full</button>
                  <button type="button" class="kp-seg-btn" data-val="section" onclick="kpPickSelect('exportRangeMode','section')">Range</button>
                </div>
                <input type="number" id="exportInSec" min="0" max="3600" step="0.1" value="0" placeholder="In (s)" style="width:100%" />
                <input type="number" id="exportOutSec" min="0.2" max="3600" step="0.1" value="12" placeholder="Out (s)" style="width:100%" />
              </div>
              <div id="exportRangeQuickRow" style="display:flex;gap:5px;flex-wrap:wrap">
                <button class="btn sm" id="expSetInPlayhead">[ In = Playhead</button>
                <button class="btn sm" id="expSetOutPlayhead">Out = Playhead ]</button>
                <button class="btn sm cyan" id="expMatchSelected">Match Selected</button>
              </div>
            </div>

            <div class="checkbox-row">
              <span>Crash-Safe Checkpoint Resume (5+ min)</span>
              <input type="checkbox" id="exportResumeEnabled" />
            </div>
            <div id="exportResumePrompt" style="display:none;background:rgba(244,162,97,0.12);border:1px solid rgba(244,162,97,0.5);border-radius:8px;padding:8px;margin:8px 0;font-size:10px;color:#ffd0a6">
              <div id="exportResumePromptText" style="margin-bottom:6px;"></div>
              <div style="display:flex;gap:6px;flex-wrap:wrap">
                <button class="btn sm amber" id="resumeCrashedBtn">Resume</button>
                <button class="btn sm cyan" id="startFreshBtn">Fresh</button>
                <button class="btn sm" id="clearCkptBtn" style="margin-left:auto;color:#fca5a5">Discard</button>
              </div>
            </div>
            <div class="progress-wrap"><div class="progress-bar" id="exportProgressBar"></div></div>
            <div id="exportStatus" style="font-size:10px;color:var(--text-1);min-height:16px;margin-bottom:8px">Ready to render full timeline sequence.</div>
            <div class="export-share-bar" id="exportShareBar">
              <div style="font-size:10px;color:#86EFAC;font-weight:700" id="exportShareName">Saved to Exports Vault</div>
              <div style="display:flex;gap:6px;">
                <button class="btn sm cyan" id="exportShareNativeBtn" onclick="kpShareLastExport()">Share</button>
                <button class="btn sm" id="exportSaveCopyBtn" onclick="kpSaveCopyLastExport()">Save Copy</button>
              </div>
            </div>
            <div style="display:flex;justify-content:flex-end;gap:8px">
              <button class="btn" id="cancelExportBtn">Cancel</button>
              <button class="btn primary" id="startRenderBtn">● Render &amp; Save to Vault</button>
            </div>
          </div>
        </div>

        <!-- 7. QUICK EDIT BOTTOM SHEET BACKDROP & PANEL -->
        <div class="qe-backdrop" id="quickEditBackdrop" onclick="window.__KP_ENGINE?.closeQuickEditMenu?.()"></div>
        <div class="qe-panel" id="quickEditMenu"></div>

        <!-- 8. CUSTOM PRO OPTION PICKER BOTTOM SHEET (ZERO NATIVE <SELECT> POPUPS!) -->
        <div class="kp-picker-bg" id="kpPickerBg">
          <div class="kp-picker-sheet">
            <div class="kp-picker-head">
              <div class="kp-picker-title" id="kpPickerTitle">Choose Option</div>
              <button class="kp-deck-icon-btn" onclick="kpCloseSelectPicker()">✕</button>
            </div>
            <input type="text" class="kp-picker-search" id="kpPickerSearch" placeholder="Filter options..." style="display:none" />
            <div class="kp-picker-grid" id="kpPickerGrid"></div>
          </div>
        </div>

        <!-- 9. ANDROID MATERIAL PROMPT DIALOG -->
        <div class="kp-dialog-bg" id="kpDialogBg">
          <div class="kp-dialog">
            <h4 id="kpDialogTitle">Rename Board</h4>
            <input type="text" id="kpDialogInput" style="width:100%" />
            <div class="kp-dialog-acts">
              <button class="btn" id="kpDialogCancel">Cancel</button>
              <button class="btn primary" id="kpDialogOk">Save</button>
            </div>
          </div>
        </div>

        <div class="kp-hidden-compat">
          <div id="leftTopPane"></div>
          <div id="splitLeft"></div><div id="splitRight"></div><div id="splitBottom"></div><div id="splitLeftInner"></div>
          <button id="resetLayoutBtn"></button>
          <div id="modeDot"></div><span id="modeLabel"></span>
        </div>
      </div>

    </div>
  </div>

  <!-- DESKTOP COMPANION PANEL -->
  <aside class="kp-desktop-panel">
    <div>
      <div class="dp-pill">● Pro Split-Deck Studio</div>
      <h2 class="dp-h">KinePlot Studio</h2>
      <p class="dp-p">Non-occluding Split-Deck Editing Studio with sub-tabbed inspectors, custom option sheets, tactile pill controls, and live uncovered 3D stage.</p>
    </div>
    <div>
      <div class="dp-lbl">Device View</div>
      <div class="dp-grid">
        <button class="dp-btn active" id="kpSzPort" onclick="kpSetSize('port')">Portrait 394px</button>
        <button class="dp-btn" id="kpSzLand" onclick="kpSetSize('land')">Landscape Pro</button>
      </div>
      <button class="dp-btn solid" style="margin-top:6px;" onclick="kpSetNative(true)">⛶ Full-Screen Mobile App</button>
    </div>
    <div>
      <div class="dp-lbl">Studio Decks</div>
      <div class="dp-grid">
        <button class="dp-btn" onclick="kpOpenTray('add')">+ Add Assets</button>
        <button class="dp-btn" onclick="kpOpenTray('edit')">Element Studio</button>
        <button class="dp-btn" onclick="kpOpenTray('board')">Board &amp; Optics</button>
        <button class="dp-btn" onclick="kpOpenTray('camera')">3D Camera Rig</button>
        <button class="dp-btn" onclick="kpOpenTray('layers')">Scene Stack</button>
        <button class="dp-btn" onclick="kpOpenTray('project')">Project &amp; Specs</button>
      </div>
    </div>
    <div>
      <button class="dp-btn solid" onclick="kpBackHome()">← Save &amp; Back to Outer Hub</button>
    </div>
    <div class="dp-note">
      <strong>Pro Studio UX:</strong> Opening any deck docks cleanly in the lower workspace so 100% of the live board stays visible above. Swipe the deck handle up to expand, or tap Timeline to switch back.
    </div>
  </aside>
</div>

<!-- KINEPLOT PRO STUDIO CONTROLLER + TOUCH ENGINES (RUNS BEFORE ENGINE) -->
<script>
window.__KP_MOBILE_SHELL = true;
window.__KP_CANVAS_SUBTOOL = 'select';
window.__KP_MOVE_GROUP_MODE = false;

function haptic(ms = 12) {
  try { if (navigator.vibrate) navigator.vibrate(ms); } catch (_) {}
}

(function initKinePlotParams() {
  const sp = new URLSearchParams(location.search);
  const pid = sp.get('projectId') || '';
  const surfaceMap = { cork: 'cork', noir: 'slate', kraft: 'parchment', editorial: 'parchment', cyber: 'blueprint', slate: 'slate', felt: 'felt', parchment: 'parchment', blueprint: 'blueprint', birthday: 'birthday', bday_gold: 'bday_gold', bday_pastel: 'bday_pastel', bday_neon: 'bday_neon', bday_floral: 'bday_floral', live_aurora: 'live_aurora', live_embers: 'live_embers', live_matrix: 'live_matrix', live_cosmos: 'live_cosmos', live_ocean: 'live_ocean', bday_fiesta: 'bday_fiesta', bday_sprinkles: 'bday_sprinkles', bday_carnival: 'bday_carnival', bday_fireworks: 'bday_fireworks', bday_rainbow: 'bday_rainbow', bday_disco: 'bday_disco', exp_whiteboard: 'exp_whiteboard', exp_chalkboard: 'exp_chalkboard', exp_paper: 'exp_paper', exp_notebook: 'exp_notebook', exp_graph: 'exp_graph', exp_dotgrid: 'exp_dotgrid', exp_kraft: 'exp_kraft', exp_newsprint: 'exp_newsprint' };
  window.__KP_PARAMS = {
    projectId: pid,
    title: sp.get('title') || 'KinePlot Board',
    engine: sp.get('engine') || '',
    ratio: sp.get('ratio') || '',
    res: sp.get('res') || '',
    fps: sp.get('fps') || '',
    template: sp.get('template') || '',
    surface: surfaceMap[sp.get('theme') || ''] || '',
    forceNew: sp.get('isNew') === '1'
  };
  window.__KP_SAVE_KEY = pid ? ('kp_' + pid) : 'autosave';
  if (sp.get('app') === '1') document.body.classList.add('mobile-native');
  const now = new Date();
  const clk = document.getElementById('kpClock');
  if (clk) clk.textContent = (now.getHours() % 12 || 12) + ':' + String(now.getMinutes()).padStart(2, '0');
  const tEl = document.getElementById('kpTitleTxt');
  if (tEl) tEl.textContent = window.__KP_PARAMS.title;
})();

/* =========================================================
   ANDROID MATERIAL DIALOG (REPLACES PROMPT/CONFIRM)
   ========================================================= */
window.__KP_PROMPT = function kpPromptModal(title, initialVal = '') {
  return new Promise((resolve) => {
    const bg = document.getElementById('kpDialogBg');
    const tit = document.getElementById('kpDialogTitle');
    const inp = document.getElementById('kpDialogInput');
    const btnOk = document.getElementById('kpDialogOk');
    const btnCan = document.getElementById('kpDialogCancel');
    if (!bg || !inp) { resolve(null); return; }
    tit.textContent = title || 'Edit Value';
    inp.value = initialVal || '';
    bg.classList.add('show');
    kpPushBackState('dialog');
    setTimeout(() => { inp.focus(); inp.select(); }, 30);

    const cleanup = (val) => {
      bg.classList.remove('show');
      btnOk.onclick = null; btnCan.onclick = null; inp.onkeydown = null; bg.onclick = null;
      resolve(val);
    };
    btnOk.onclick = () => cleanup(inp.value);
    btnCan.onclick = () => cleanup(null);
    bg.onclick = (e) => { if (e.target === bg) cleanup(null); };
    inp.onkeydown = (e) => {
      if (e.key === 'Enter') cleanup(inp.value);
      else if (e.key === 'Escape') cleanup(null);
    };
  });
};

async function kpRenameProject() {
  const cur = document.getElementById('kpTitleTxt').textContent;
  const next = await window.__KP_PROMPT('Rename KinePlot Project', cur);
  if (next && next.trim()) {
    document.getElementById('kpTitleTxt').textContent = next.trim();
    window.__KP_PARAMS.title = next.trim();
    kpSyncHubMetadata();
  }
}

/* =========================================================
   UNIVERSAL PRO OPTION PICKER SHEET (ZERO NATIVE <SELECT>!)
   ========================================================= */
let kpActiveSelectEl = null;

function kpCleanLabel(txt) {
  return String(txt || '').replace(/^[\\u{1F300}-\\u{1FAFF}\\u{2600}-\\u{27BF}\\u{FE0F}\\s•—-]+/u, '').trim() || String(txt || '').trim();
}

function kpOpenSelectPicker(sel) {
  if (!sel || sel.disabled) return;
  kpActiveSelectEl = sel;
  haptic(10);
  const bg = document.getElementById('kpPickerBg');
  const titleEl = document.getElementById('kpPickerTitle');
  const searchEl = document.getElementById('kpPickerSearch');
  const grid = document.getElementById('kpPickerGrid');
  if (!bg || !grid) return;

  const fieldLbl = sel.closest('.field')?.querySelector('label')?.childNodes[0]?.textContent?.trim()
    || sel.getAttribute('title')
    || 'Choose Option';
  titleEl.textContent = kpCleanLabel(fieldLbl);

  const opts = Array.from(sel.options).filter(o => o.value !== '' || o.textContent.trim() !== '');
  const longText = opts.some(o => o.textContent.trim().length > 22);
  grid.classList.toggle('single-col', longText || opts.length <= 4);

  const renderOpts = (query = '') => {
    const q = query.trim().toLowerCase();
    grid.innerHTML = '';
    opts.forEach(opt => {
      const rawTxt = opt.textContent.trim();
      if (q && !rawTxt.toLowerCase().includes(q)) return;
      const btn = document.createElement('button');
      btn.type = 'button';
      const isAct = sel.value === opt.value;
      btn.className = 'kp-picker-opt' + (isAct ? ' active' : '');
      const labelSpan = document.createElement('span');
      labelSpan.style.overflow = 'hidden';
      labelSpan.style.textOverflow = 'ellipsis';
      labelSpan.textContent = rawTxt;
      const chk = document.createElement('span');
      chk.className = 'kp-picker-chk';
      chk.textContent = '✓';
      btn.appendChild(labelSpan);
      btn.appendChild(chk);
      btn.onclick = () => {
        haptic(10);
        sel.value = opt.value;
        sel.dispatchEvent(new Event('input', { bubbles: true }));
        sel.dispatchEvent(new Event('change', { bubbles: true }));
        kpCloseSelectPicker();
        kpSyncProjectPills();
        kpSyncExportPills();
      };
      grid.appendChild(btn);
    });
  };

  if (opts.length > 8) {
    searchEl.style.display = 'block';
    searchEl.value = '';
    searchEl.oninput = () => renderOpts(searchEl.value);
  } else {
    searchEl.style.display = 'none';
    searchEl.oninput = null;
  }

  renderOpts('');
  bg.classList.add('show');
  kpPushBackState('picker');
}

function kpCloseSelectPicker() {
  kpActiveSelectEl = null;
  document.getElementById('kpPickerBg')?.classList.remove('show');
}

function kpPickSelect(selectId, val) {
  const sel = document.getElementById(selectId);
  if (!sel) return;
  const _dp = window.__KP_DEVICE_PROFILE;
  if (_dp) {
    const _toast = (m) => { if (window.__KP_ENGINE && window.__KP_ENGINE.showToast) window.__KP_ENGINE.showToast(m); };
    if (selectId === 'exportRes' || selectId === 'resSelect') {
      const reqRes = parseInt(val, 10), maxRes = _dp.maxExportRes || 1080;
      if (Number.isFinite(reqRes) && reqRes > maxRes) {
        _toast(\`🔒 \${reqRes >= 2160 ? '4K' : reqRes + 'p'} locked — safe max for this phone is \${maxRes >= 2160 ? '4K' : maxRes + 'p'}\`);
        return;
      }
    } else if (selectId === 'exportFps' || selectId === 'fpsSelect') {
      const reqF = parseInt(val, 10), maxF = _dp.maxFps || 30;
      if (Number.isFinite(reqF) && reqF > maxF) {
        _toast(\`🔒 \${reqF} fps locked to prevent heating/crashes on this phone (max \${maxF} fps)\`);
        return;
      }
    } else if (selectId === 'exportBitrate') {
      const reqB = parseInt(val, 10), maxB = _dp.maxBitrate || 18000000;
      if (Number.isFinite(reqB) && reqB > maxB) {
        _toast(\`🔒 \${Math.round(reqB / 1e6)}M bitrate locked to keep exports crash-free (max \${Math.round(maxB / 1e6)}M)\`);
        return;
      }
    } else if (selectId === 'exportThermalMode' && val === 'turbo' && _dp.allowTurbo === false) {
      _toast('🔒 Turbo mode locked to prevent overheating on this phone');
      return;
    }
  }
  haptic(10);
  sel.value = String(val);
  sel.dispatchEvent(new Event('input', { bubbles: true }));
  sel.dispatchEvent(new Event('change', { bubbles: true }));
  kpSyncProjectPills();
  kpSyncExportPills();
  if (window.__KP_ENGINE) {
    const es = window.__KP_ENGINE.getState();
    const m = document.getElementById('kpMetaTxt');
    if (m && es) m.textContent = es.aspect + ' · ' + es.resHeight + 'p · ' + (es.studioMode || '3d').toUpperCase();
  }
}

/* =========================================================
   PRO STUDIO DECKS, SUB-TABS & INSPECTOR ENHANCER
   ========================================================= */
let kpActiveTray = null;
let kpDeckExpanded = false;
let kpMultiMode = false;
let kpTlLassoMode = false;
let kpPinchMode = 'zoom';
let kpDialOpen = false;
let kpDialAxis = 'z';
let kpDialBaselinePose = null;

const kpSubTabState = {
  add: 'all',
  layers: 'all',
  project: 'specs',
  element: 0,
  music: 0,
  group: 0,
  connection: 0,
  board: 0,
  camera: 0
};

const TRAY_ICONS = {
  add: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="3" y="3" width="18" height="18" rx="4"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/></svg>',
  edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/><line x1="1" y1="14" x2="7" y2="14"/><line x1="9" y1="8" x2="15" y2="8"/><line x1="17" y1="16" x2="23" y2="16"/></svg>',
  board: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 3v18"/><path d="M12 8l6.5-3.5"/><path d="M12 13l7.5-4"/></svg>',
  camera: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2.5"/></svg>',
  layers: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>',
  project: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/></svg>'
};

function kpPushBackState(tag) {
  try { history.pushState({ kpOverlay: tag, t: Date.now() }, ''); } catch (_) {}
}

function kpToggleDeckExpand(force) {
  kpDeckExpanded = typeof force === 'boolean' ? force : !kpDeckExpanded;
  haptic(8);
  const tray = document.getElementById('kpTray');
  const btn = document.getElementById('kpDeckExpandBtn');
  if (tray) tray.classList.toggle('expanded', kpDeckExpanded);
  if (btn) btn.textContent = kpDeckExpanded ? '⤡' : '⤢';
  requestAnimationFrame(() => window.__KP_ENGINE?.resize());
}

function kpOpenTray(name) {
  kpActiveTray = name;
  haptic(10);
  document.body.classList.add('kp-deck-open');
  document.querySelectorAll('.tool-btn').forEach(b => b.classList.toggle('active', b.dataset.kpTray === name));
  document.querySelectorAll('.kp-pane').forEach(p => p.classList.remove('active'));
  const titleMap = {
    add: 'Add Studio Assets',
    edit: 'Element Studio',
    board: 'Board & Cinema FX',
    camera: '3D Camera & Audio',
    layers: 'Scene Stack',
    project: 'Project & Specs'
  };
  document.getElementById('kpTrayTitle').textContent = titleMap[name] || 'Studio';
  const icoEl = document.getElementById('kpTrayIco');
  if (icoEl && TRAY_ICONS[name]) icoEl.innerHTML = TRAY_ICONS[name];

  if (name === 'edit' || name === 'board' || name === 'camera') {
    document.getElementById('kpPane-inspector').classList.add('active');
    const tabMap = { edit: 'element', board: 'board', camera: 'camera' };
    if (window.__KP_ENGINE) window.__KP_ENGINE.setTab(tabMap[name]);
  } else {
    document.getElementById('kpPane-' + name)?.classList.add('active');
    kpRenderStaticSubtabs(name);
  }
  if (name === 'project') kpSyncProjectPills();
  if (name === 'layers') kpApplyLayerFilter();

  document.getElementById('kpTray').classList.add('open');
  kpPushBackState('tray:' + name);
  requestAnimationFrame(() => window.__KP_ENGINE?.resize());
  setTimeout(() => window.__KP_ENGINE?.resize(), 220);
}

function kpCloseTray() {
  kpActiveTray = null;
  kpDeckExpanded = false;
  document.body.classList.remove('kp-deck-open');
  document.querySelectorAll('.tool-btn').forEach(b => b.classList.remove('active'));
  const tray = document.getElementById('kpTray');
  if (tray) tray.classList.remove('open', 'expanded');
  const btn = document.getElementById('kpDeckExpandBtn');
  if (btn) btn.textContent = '⤢';
  requestAnimationFrame(() => window.__KP_ENGINE?.resize());
  setTimeout(() => window.__KP_ENGINE?.resize(), 200);
}
function kpToggleTray(name) { if (kpActiveTray === name) kpCloseTray(); else kpOpenTray(name); }

function kpRenderSubtabButtons(items, activeVal, onSelect) {
  const bar = document.getElementById('kpSubtabBar');
  if (!bar) return;
  bar.innerHTML = '';
  if (!items || items.length <= 1) return;
  items.forEach(it => {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'kp-subtab' + (it.id === activeVal ? ' active' : '');
    b.textContent = it.label;
    b.onclick = () => {
      haptic(8);
      onSelect(it.id);
    };
    bar.appendChild(b);
  });
}

function kpRenderStaticSubtabs(trayName) {
  if (trayName === 'add') {
    const cats = [
      { id: 'all', label: 'All (15)' },
      { id: 'evidence', label: 'Evidence' },
      { id: 'media', label: 'Media & Audio' },
      { id: 'markup', label: 'Text & Markup' },
      { id: '3d', label: '3D & Threads' }
    ];
    kpRenderSubtabButtons(cats, kpSubTabState.add, (cid) => {
      kpSubTabState.add = cid;
      document.querySelectorAll('#kpPaletteGrid .palette-item').forEach(tile => {
        tile.classList.toggle('kp-cat-hidden', cid !== 'all' && tile.dataset.cat !== cid);
      });
      kpRenderStaticSubtabs('add');
    });
    document.querySelectorAll('#kpPaletteGrid .palette-item').forEach(tile => {
      tile.classList.toggle('kp-cat-hidden', kpSubTabState.add !== 'all' && tile.dataset.cat !== kpSubTabState.add);
    });
  } else if (trayName === 'layers') {
    const cats = [
      { id: 'all', label: 'All Stack' },
      { id: 'card', label: 'Cards' },
      { id: 'yarn', label: 'Threads' },
      { id: 'music', label: 'Music' }
    ];
    kpRenderSubtabButtons(cats, kpSubTabState.layers, (cid) => {
      kpSubTabState.layers = cid;
      kpApplyLayerFilter();
      kpRenderStaticSubtabs('layers');
    });
  } else if (trayName === 'project') {
    const tabs = [
      { id: 'specs', label: 'Canvas Specs' },
      { id: 'templates', label: 'Templates (12)' },
      { id: 'backup', label: 'Save & Backup' }
    ];
    kpRenderSubtabButtons(tabs, kpSubTabState.project, (tid) => {
      kpSubTabState.project = tid;
      ['specs', 'templates', 'backup'].forEach(k => {
        document.getElementById('kpProjSub-' + k)?.classList.toggle('kp-sec-hidden', k !== tid);
      });
      kpRenderStaticSubtabs('project');
    });
    ['specs', 'templates', 'backup'].forEach(k => {
      document.getElementById('kpProjSub-' + k)?.classList.toggle('kp-sec-hidden', k !== kpSubTabState.project);
    });
  }
}

/* Sync Range Slider --pct Progress Fill */
function kpSyncSliderPct(r) {
  if (!r) return;
  const min = parseFloat(r.min) || 0;
  const max = parseFloat(r.max);
  const hi = Number.isFinite(max) ? max : 100;
  const val = parseFloat(r.value) || 0;
  const pct = Math.max(0, Math.min(100, ((val - min) / Math.max(0.0001, hi - min)) * 100));
  r.style.setProperty('--pct', pct.toFixed(1) + '%');
}

function kpUpgradeAllSliders(root) {
  if (!root) return;
  root.querySelectorAll('input[type="range"]').forEach(r => {
    kpSyncSliderPct(r);
    if (!r._kpPctWired) {
      r._kpPctWired = true;
      r.addEventListener('input', () => kpSyncSliderPct(r));
    }
  });
}

/* Enhance Real Engine Inspector Into Crisp Sub-Tabbed Studio Cards */
function kpEnhanceInspectorDOM() {
  const eng = window.__KP_ENGINE;
  const body = document.getElementById('inspectorBody');
  if (!eng || !body) return;
  const st = eng.getState();

  // Strip noisy leading emojis from .sec-title spans for a clean pro look
  body.querySelectorAll('.sec-title > span:first-child').forEach(sp => {
    sp.textContent = kpCleanLabel(sp.textContent);
  });

  let secs = Array.from(body.querySelectorAll(':scope > .sec'));

  // 1. Replace desktop-oriented "No Element Selected" help text with Interactive Mobile Layer Picker!
  if (secs.length === 0 && st.activeTab === 'element') {
    const chips = [];
    (st.elements || []).slice().reverse().slice(0, 12).forEach(el => {
      chips.push({ kind: 'element', id: el.id, tag: el.type.slice(0, 4), name: el.title || el.type });
    });
    (st.connections || []).slice(0, 4).forEach(c => {
      chips.push({ kind: 'connection', id: c.id, tag: 'YARN', name: c.label || 'Yarn Link' });
    });
    (st.musics || []).slice(0, 4).forEach(m => {
      chips.push({ kind: 'music', id: m.id, tag: 'MUS', name: m.name || 'Music Clip' });
    });

    body.innerHTML = \`
      <div class="kp-empty-insp">
        <div style="font-family:var(--font-display);font-size:13px;font-weight:800;margin-bottom:3px">Select an Item to Inspect</div>
        <div style="font-size:10.5px;color:var(--text-1)">Tap any card on the live stage above, or pick a scene layer below:</div>
        <div class="kp-empty-chips" id="kpQuickInspectChips"></div>
        <div class="row2" style="margin:0">
          <button type="button" class="btn cyan" style="justify-content:center" onclick="kpOpenTray('add')">+ Add Element</button>
          <button type="button" class="btn" style="justify-content:center" onclick="kpOpenTray('board')">Board &amp; FX</button>
        </div>
      </div>
    \`;
    const chipBox = document.getElementById('kpQuickInspectChips');
    if (chipBox) {
      if (!chips.length) {
        chipBox.innerHTML = '<span style="font-size:10px;color:var(--text-2)">Board is empty — tap + Add Element to start.</span>';
      } else {
        chips.forEach(ch => {
          const b = document.createElement('button');
          b.type = 'button';
          b.className = 'kp-empty-chip';
          b.innerHTML = \`<small>\${ch.tag}</small><span></span>\`;
          b.querySelector('span').textContent = ch.name;
          b.onclick = () => {
            haptic(10);
            eng.selectSingleItem(ch.kind, ch.id);
            eng.refreshAllUI();
          };
          chipBox.appendChild(b);
        });
      }
    }
    if (kpActiveTray === 'edit') kpRenderSubtabButtons([], 0, () => {});
    return;
  }

  // 2. If Camera tab: cleanly split the 18-control Camera .sec into 3 focused sub-sections (preserving live DOM nodes & listeners!)
  if (st.activeTab === 'camera' && secs.length === 2 && !body._kpCamSplitDone) {
    const mainCamSec = secs[0];
    const sfxSec = secs[1];
    const zReadout = document.getElementById('c_zWindowReadout');
    const nbRow = document.getElementById('c_nblur')?.closest('.row3');
    const nbSl = document.getElementById('c_nblurSlider')?.closest('.field');
    const frSl = document.getElementById('c_frngSlider')?.closest('.field');
    const fdSl = document.getElementById('c_fadeSlider')?.closest('.field');
    const dofSl = document.getElementById('c_dof')?.closest('.field');

    const pRow1 = document.getElementById('c_pFlat')?.closest('.row3');
    const pRow2 = document.getElementById('c_pSideR')?.closest('.row2');
    const gridRow = document.getElementById('c_3dgrid')?.closest('.checkbox-row');
    const easeFld = document.getElementById('c_ease')?.closest('.field');
    const kfRow = document.getElementById('c_saveKf')?.closest('.row2');

    const focusSec = document.createElement('div');
    focusSec.className = 'sec';
    focusSec.innerHTML = '<div class="sec-title"><span>Optical Depth &amp; Focus Window</span></div>';
    [zReadout, nbRow, nbSl, frSl, fdSl, dofSl].forEach(n => { if (n) focusSec.appendChild(n); });

    const presetSec = document.createElement('div');
    presetSec.className = 'sec';
    presetSec.innerHTML = '<div class="sec-title"><span>3D Camera Angles &amp; Keyframes</span></div>';
    [pRow1, pRow2, gridRow, easeFld, kfRow].forEach(n => { if (n) presetSec.appendChild(n); });

    body.insertBefore(focusSec, sfxSec);
    body.insertBefore(presetSec, sfxSec);
    secs = Array.from(body.querySelectorAll(':scope > .sec'));
  }

  // 3. If Board & FX tab: inject tactile Visual Material Swatches, Spotlight Rigs & LUT Swatches!
  if (st.activeTab === 'board' && secs.length >= 3) {
    const surfSel = document.getElementById('b_surf');
    if (surfSel && !document.getElementById('kpSurfSwatches')) {
      const swatches = [
        { id: 'slate', label: 'Noir Slate', bg: 'linear-gradient(135deg,#181c24,#0f1218)' },
        { id: 'cork', label: 'Corkboard', bg: 'linear-gradient(135deg,#9b6b45,#6a4428)' },
        { id: 'felt', label: 'Tac Felt', bg: 'linear-gradient(135deg,#1f3128,#121d17)' },
        { id: 'parchment', label: 'Parchment', bg: 'linear-gradient(135deg,#d8c5a3,#b29a72)' },
        { id: 'blueprint', label: 'Blueprint', bg: 'linear-gradient(135deg,#13385e,#0a1f36)' },
        { id: 'birthday', label: '🎂 Birthday', bg: 'linear-gradient(135deg,#3b1254,#c2185b 52%,#f59e0b)' },
        { id: 'bday_gold', label: '✨ Gold Gala', bg: 'linear-gradient(135deg,#12100c,#b8860b 55%,#fde68a)' },
        { id: 'bday_pastel', label: '🎈 Pastel', bg: 'linear-gradient(135deg,#f9d5e5,#d8b4fe 50%,#bae6fd)' },
        { id: 'bday_neon', label: '🪩 Neon Party', bg: 'linear-gradient(135deg,#0d0d2b,#ec4899 52%,#22d3ee)' },
        { id: 'bday_floral', label: '🌸 Rose Gold', bg: 'linear-gradient(135deg,#3b1524,#e11d48 55%,#fbcfe8)' },
        { id: 'live_aurora', label: '🌌 Aurora Live', bg: 'linear-gradient(135deg,#071320,#10b981 52%,#7c3aed)' },
        { id: 'live_embers', label: '🔥 Embers Live', bg: 'linear-gradient(135deg,#180907,#ea580c 55%,#fbbf24)' },
        { id: 'live_matrix', label: '💻 Cyber Live', bg: 'linear-gradient(135deg,#041410,#06b6d4 52%,#22c55e)' },
        { id: 'live_cosmos', label: '🌠 Cosmos Live', bg: 'linear-gradient(135deg,#050614,#3b82f6 52%,#a855f7)' },
        { id: 'live_ocean', label: '🌊 Ocean Live', bg: 'linear-gradient(135deg,#041824,#0891b2 55%,#67e8f9)' },
        { id: 'bday_fiesta', label: '🎉 Fiesta Mix', bg: 'linear-gradient(135deg,#250d42,#ff4d8d 50%,#ffd54f)' },
        { id: 'bday_sprinkles', label: '🧁 Sprinkles', bg: 'linear-gradient(135deg,#fff5eb,#f472b6 55%,#60a5fa)' },
        { id: 'bday_carnival', label: '🎪 Carnival', bg: 'linear-gradient(135deg,#0c1c45,#ef4444 50%,#facc15)' },
        { id: 'bday_fireworks', label: '🎆 Fireworks', bg: 'linear-gradient(135deg,#090b1a,#f59e0b 52%,#ef4444)' },
        { id: 'bday_rainbow', label: '🌈 Rainbow Pop', bg: 'linear-gradient(135deg,#ff5e7e,#feca57 48%,#48dbfb)' },
        { id: 'bday_disco', label: '✨ Disco Stars', bg: 'linear-gradient(135deg,#12081f,#ec4899 52%,#22d3ee)' },
        { id: 'exp_whiteboard', label: '⬜ Whiteboard', bg: 'linear-gradient(135deg,#ffffff,#e2e8f0)' },
        { id: 'exp_chalkboard', label: '🖍️ Chalkboard', bg: 'linear-gradient(135deg,#1f382c,#112119)' },
        { id: 'exp_paper', label: '📄 Paper Board', bg: 'linear-gradient(135deg,#faf4e6,#e4d5b7)' },
        { id: 'exp_notebook', label: '📓 Notebook', bg: 'repeating-linear-gradient(#faf9f5 0px,#faf9f5 6px,#93c5fd 6px,#93c5fd 7px)' },
        { id: 'exp_graph', label: '📐 Graph Grid', bg: 'linear-gradient(135deg,#f0f9ff,#bae6fd)' },
        { id: 'exp_dotgrid', label: '⚪ Dot Grid', bg: 'radial-gradient(#94a3b8 1px,#f6f3ec 1px) 0 0 / 8px 8px' },
        { id: 'exp_kraft', label: '📦 Kraft Paper', bg: 'linear-gradient(135deg,#c7a274,#8f6b41)' },
        { id: 'exp_newsprint', label: '📰 Newsprint', bg: 'linear-gradient(135deg,#f2ece0,#cfc4ae)' },
        { id: 'chroma', label: 'Chroma', bg: '#00b140' },
        { id: 'transparent', label: 'Alpha PNG', bg: 'repeating-conic-gradient(#2a2f3a 0% 25%, #171a22 0% 50%) 50% / 10px 10px' }
      ];
      const grid = document.createElement('div');
      grid.id = 'kpSurfSwatches';
      grid.className = 'kp-swatch-grid';
      swatches.forEach(sw => {
        const c = document.createElement('button');
        c.type = 'button';
        c.className = 'kp-swatch-card' + (surfSel.value === sw.id ? ' active' : '');
        c.innerHTML = \`<div class="kp-swatch-preview" style="background:\${sw.bg}"></div><span>\${sw.label}</span>\`;
        c.onclick = () => {
          haptic(10);
          surfSel.value = sw.id;
          surfSel.dispatchEvent(new Event('change', { bubbles: true }));
          grid.querySelectorAll('.kp-swatch-card').forEach(x => x.classList.remove('active'));
          c.classList.add('active');
        };
        grid.appendChild(c);
      });
      surfSel.closest('.field').style.display = 'none';
      secs[0].appendChild(grid);
    }

    // Quick Spotlight Rig Presets in Sec 1
    if (secs[1] && !document.getElementById('kpLightPresets')) {
      const bar = document.createElement('div');
      bar.id = 'kpLightPresets';
      bar.className = 'kp-seg';
      bar.style.marginBottom = '9px';
      const rigs = [
        { lbl: 'Center', si: 0.75, sx: 960, sy: 380, sw: 0.1 },
        { lbl: 'Noir Corner', si: 0.95, sx: 380, sy: 220, sw: -0.25 },
        { lbl: 'Warm Desk', si: 0.85, sx: 1280, sy: 300, sw: 0.65 },
        { lbl: 'Flat Studio', si: 0.15, sx: 960, sy: 540, sw: 0 }
      ];
      rigs.forEach(rg => {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'kp-seg-btn';
        b.textContent = rg.lbl;
        b.onclick = () => {
          haptic(10);
          const setR = (id, v) => { const n = document.getElementById(id); if (n) { n.value = v; n.dispatchEvent(new Event('input', { bubbles: true })); } };
          setR('b_si', rg.si); setR('b_sx', rg.sx); setR('b_sy', rg.sy); setR('b_sw', rg.sw);
        };
        bar.appendChild(b);
      });
      secs[1].insertBefore(bar, secs[1].children[1]);
    }

    // Visual LUT Color Grade Swatches in Sec 2
    const gradeSel = document.getElementById('b_grade');
    if (gradeSel && !document.getElementById('kpGradeSwatches')) {
      const luts = [
        { id: 'none', label: 'Natural', bg: 'linear-gradient(135deg,#334155,#64748b)' },
        { id: 'noir', label: 'Noir', bg: 'linear-gradient(135deg,#090b10,#475569)' },
        { id: 'tealOrange', label: 'Teal/Org', bg: 'linear-gradient(135deg,#0d9488,#ea580c)' },
        { id: 'coldCrime', label: 'Cold Lab', bg: 'linear-gradient(135deg,#1e3a8a,#38bdf8)' },
        { id: 'vintage70s', label: '70s Film', bg: 'linear-gradient(135deg,#78350f,#d97706)' },
        { id: 'cyber', label: 'Cyber', bg: 'linear-gradient(135deg,#581c87,#06b6d4)' },
        { id: 'highContrastBW', label: 'Hi-B&W', bg: 'linear-gradient(135deg,#000000,#f8fafc)' },
        { id: 'bleachBypass', label: 'Bleach', bg: 'linear-gradient(135deg,#27272a,#a1a1aa)' }
      ];
      const grid = document.createElement('div');
      grid.id = 'kpGradeSwatches';
      grid.className = 'kp-swatch-grid';
      luts.forEach(lt => {
        const c = document.createElement('button');
        c.type = 'button';
        c.className = 'kp-swatch-card' + (gradeSel.value === lt.id ? ' active' : '');
        c.innerHTML = \`<div class="kp-swatch-preview" style="background:\${lt.bg}"></div><span>\${lt.label}</span>\`;
        c.onclick = () => {
          haptic(10);
          gradeSel.value = lt.id;
          gradeSel.dispatchEvent(new Event('change', { bubbles: true }));
          grid.querySelectorAll('.kp-swatch-card').forEach(x => x.classList.remove('active'));
          c.classList.add('active');
        };
        grid.appendChild(c);
      });
      secs[2].insertBefore(grid, secs[2].children[1]);
    }
  }

  // 4. Compute Sub-Tab Category Key & Labels for Active Inspector Mode
  let modeKey = st.activeTab;
  let tabLabels = [];
  if (st.activeTab === 'element') {
    if (st.selectedType === 'music') {
      modeKey = 'music';
      tabLabels = ['Clip & Vol', 'Keyframes', 'Ducking', 'Fades', 'EQ & Filter', 'Master'];
    } else if (st.selectedType === 'group' || st.selectedType === 'multi') {
      modeKey = 'group';
      tabLabels = ['Group', 'Batch & Align', 'Members'];
    } else if (st.selectedType === 'connection') {
      modeKey = 'connection';
      tabLabels = ['Yarn Style', 'Timing'];
    } else {
      modeKey = 'element';
      tabLabels = ['Content', '3D & Pose', 'Motion', 'Keyframes', 'Look & FX'];
    }
  } else if (st.activeTab === 'board') {
    modeKey = 'board';
    tabLabels = ['Surface', 'Spotlight', 'Grade & FX'];
  } else if (st.activeTab === 'camera') {
    modeKey = 'camera';
    tabLabels = ['Lens & XYZ', 'Focus & DOF', 'Presets & KF', 'Motion & SFX'];
  }

  if (secs.length > 1) {
    let activeIdx = kpSubTabState[modeKey] || 0;
    if (activeIdx >= secs.length) activeIdx = 0;
    kpSubTabState[modeKey] = activeIdx;

    secs.forEach((s, idx) => s.classList.toggle('kp-sec-hidden', idx !== activeIdx));

    if (kpActiveTray === 'edit' || kpActiveTray === 'board' || kpActiveTray === 'camera') {
      const items = secs.map((s, idx) => ({
        id: idx,
        label: tabLabels[idx] || kpCleanLabel(s.querySelector('.sec-title')?.textContent || ('Tab ' + (idx + 1))).slice(0, 14)
      }));
      kpRenderSubtabButtons(items, activeIdx, (pickedIdx) => {
        kpSubTabState[modeKey] = pickedIdx;
        secs.forEach((s, idx) => s.classList.toggle('kp-sec-hidden', idx !== pickedIdx));
        kpEnhanceInspectorDOM();
        document.getElementById('kpTrayBody')?.scrollTo({ top: 0 });
      });
    }
  } else if (kpActiveTray === 'edit' || kpActiveTray === 'board' || kpActiveTray === 'camera') {
    kpRenderSubtabButtons([], 0, () => {});
  }

  kpUpgradeAllSliders(body);
}

/* Layer Stack Filtering + Quick Inspect Button */
function kpApplyLayerFilter() {
  const list = document.getElementById('layerList');
  if (!list) return;
  const f = kpSubTabState.layers || 'all';
  list.querySelectorAll('.layer-item').forEach(row => {
    const isMus = row.classList.contains('music-item');
    const tagTxt = (row.querySelector('.layer-tag')?.textContent || '').trim().toLowerCase();
    const isYarn = tagTxt === 'yarn' || tagTxt === 'conn';
    let show = true;
    if (f === 'music') show = isMus;
    else if (f === 'yarn') show = isYarn;
    else if (f === 'card') show = !isMus && !isYarn;
    row.classList.toggle('kp-filter-hidden', !show);
  });
  const mHdr = list.querySelector('.layer-music-header');
  if (mHdr) mHdr.style.display = (f === 'card' || f === 'yarn') ? 'none' : '';
}

/* Sync Project & Export Segmented Pills With Real Hidden Selects */
function kpSyncSegmentedControl(selectId) {
  const sel = document.getElementById(selectId);
  if (!sel) return;
  document.querySelectorAll(\`[data-sync-select="\${selectId}"] .kp-seg-btn\`).forEach(btn => {
    const match = String(btn.dataset.val) === String(sel.value);
    btn.classList.toggle('active', match);
  });
}

function kpSyncProjectPills() {
  const aSel = document.getElementById('aspectSelect');
  if (aSel) {
    document.querySelectorAll('#kpRatioCards .kp-ratio-card').forEach(c => {
      c.classList.toggle('active', c.dataset.val === aSel.value);
    });
    const rOut = document.getElementById('kpProjRatioReadout');
    if (rOut) rOut.textContent = aSel.value;
  }
  const rSel = document.getElementById('resSelect');
  if (rSel) {
    const map = { '720': '720p HD', '1080': '1080p FHD', '1440': '1440p 2K', '2160': '2160p 4K' };
    const rLbl = document.getElementById('kpProjResReadout');
    if (rLbl) rLbl.textContent = map[rSel.value] || (rSel.value + 'p');
  }
  ['resSelect', 'fpsSelect', 'previewQualSelect'].forEach(kpSyncSegmentedControl);
}

function kpSyncExportPills() {
  ['exportRenderMode', 'exportFormat', 'exportRes', 'exportFps', 'exportAudioMode', 'exportBitrate', 'exportSpeedMode', 'exportThermalMode', 'exportRangeMode'].forEach(kpSyncSegmentedControl);
}

function kpBuildProjectTemplateCards() {
  const grid = document.getElementById('kpProjTplGrid');
  const sel = document.getElementById('templateSelect');
  const loadBtn = document.getElementById('loadTemplateBtn');
  if (!grid || !sel || !loadBtn) return;
  const meta = [
    { id: 'truecrime', name: 'True Crime Web', sub: 'Cork · Red Thread', mode: '3D', col: '#E5383B' },
    { id: 'heist', name: 'Follow The Money', sub: 'Financial Trail', mode: '3D', col: '#E9A84C' },
    { id: 'coldwar', name: 'Cold War Dossier', sub: 'Classified Redact', mode: '2D', col: '#F87171' },
    { id: 'editorial', name: 'Vox Essay Board', sub: 'Clean Editorial', mode: '2D', col: '#4CC2FF' },
    { id: 'viral916', name: '9:16 Viral Hook', sub: 'Reels & Shorts', mode: '3D', col: '#A855F7' },
    { id: 'fraud', name: 'Startup Fraud Leak', sub: 'Wiretap & Ledger', mode: '3D', col: '#22C55E' },
    { id: 'coldcase', name: 'Unsolved Cold Case', sub: 'Evidence Archive', mode: '3D', col: '#F59E0B' },
    { id: 'cyber', name: 'Cyber Darknet', sub: 'Neon Blueprint', mode: '3D', col: '#06B6D4' },
    { id: 'archive', name: '1924 Secret Archive', sub: 'Aged Parchment', mode: '2D', col: '#D97706' },
    { id: 'monopoly', name: 'Corporate Web', sub: 'Network Graph', mode: '3D', col: '#6366F1' },
    { id: 'showcase3d', name: '3D Master Showcase', sub: 'All 3D Objects', mode: '3D', col: '#38BDF8' },
    { id: 'trailer', name: 'Studio 3D Trailer', sub: '15s Cinema Flyby', mode: '3D', col: '#EC4899' },
    { id: 'blank', name: 'Blank Studio Board', sub: 'Start From Scratch', mode: '3D', col: '#64748B' }
  ];
  grid.innerHTML = '';
  meta.forEach(t => {
    const card = document.createElement('button');
    card.type = 'button';
    card.className = 'kp-tpl-card';
    card.style.setProperty('--tpl-col', t.col);
    card.innerHTML = \`
      <div class="kp-tpl-top">
        <span class="kp-tpl-badge \${t.mode === '3D' ? 'b3d' : ''}">\${t.mode}</span>
        <span style="font-size:9px;color:var(--cyan);font-weight:700">Load →</span>
      </div>
      <div class="kp-tpl-name">\${t.name}</div>
      <div class="kp-tpl-sub">\${t.sub}</div>
    \`;
    card.onclick = () => {
      haptic(14);
      sel.value = t.id;
      loadBtn.click();
      kpSyncProjectPills();
    };
    grid.appendChild(card);
  });
}

/* =========================================================
   TOOL MODES, CONTEXT BAR & ON-STAGE 3D DIAL
   ========================================================= */
function kpSetToolMode(mode) {
  window.__KP_CANVAS_SUBTOOL = mode;
  const eng = window.__KP_ENGINE;
  if (eng) {
    if (mode === 'link' || mode === 'orbit' || mode === 'select') eng.setTool(mode);
    else eng.setTool('select');
  }
  const map = { select: 'toolSelectBtn', pan: 'toolPanBtn', link: 'toolLinkBtn', orbit: 'toolOrbitBtn', lasso: 'toolLassoBtn' };
  Object.entries(map).forEach(([k, id]) => {
    const el = document.getElementById(id);
    if (el) el.classList.toggle('active', k === mode);
  });
  const banner = document.getElementById('toolBanner');
  if (mode === 'pan') {
    banner.innerHTML = '<span>PAN CAMERA: 1-Finger Drag to Move View</span><button type="button" class="tb-done" onclick="kpSetToolMode(\\'select\\')">Done</button>';
    banner.classList.add('show');
  } else if (mode === 'lasso') {
    banner.innerHTML = '<span>LASSO SELECT: Drag Box to Multi-Select</span><button type="button" class="tb-done" onclick="kpSetToolMode(\\'select\\')">Done</button>';
    banner.classList.add('show');
  } else if (mode === 'select') {
    banner.classList.remove('show');
  }
  if (mode !== 'select') kpPushBackState('tool:' + mode);
}

window.addEventListener('kineplot-tool-changed', (e) => {
  const t = e.detail?.tool || 'select';
  if (window.__KP_CANVAS_SUBTOOL !== 'pan' && window.__KP_CANVAS_SUBTOOL !== 'lasso') {
    const map = { select: 'toolSelectBtn', pan: 'toolPanBtn', link: 'toolLinkBtn', orbit: 'toolOrbitBtn', lasso: 'toolLassoBtn' };
    Object.entries(map).forEach(([k, id]) => {
      const el = document.getElementById(id);
      if (el) el.classList.toggle('active', k === t);
    });
  }
});

function kpToggleMulti() {
  kpMultiMode = !kpMultiMode;
  haptic(10);
  document.getElementById('kpMultiBtn')?.classList.toggle('multi-on', kpMultiMode);
}
function kpToggleTlLasso() {
  kpTlLassoMode = !kpTlLassoMode;
  haptic(10);
  document.getElementById('kpTlLassoBtn')?.classList.toggle('cyan', kpTlLassoMode);
}
function kpToggleMoveGroup() {
  window.__KP_MOVE_GROUP_MODE = !window.__KP_MOVE_GROUP_MODE;
  haptic(10);
  document.getElementById('kpCtxMoveGrpBtn')?.classList.toggle('amber', window.__KP_MOVE_GROUP_MODE);
}
function kpShiftSelectedLayer(dir) {
  const eng = window.__KP_ENGINE;
  const st = eng ? eng.getState() : null;
  if (!eng || !st || st.selectedType !== 'element' || !st.selectedId) {
    if (eng && eng.showToast) eng.showToast('Select a clip or layer first');
    return;
  }
  const idx = st.elements.findIndex(e => e.id === st.selectedId);
  if (idx < 0) return;
  const targetIdx = idx + (dir > 0 ? 1 : -1);
  if (targetIdx < 0 || targetIdx >= st.elements.length) {
    eng.showToast(dir > 0 ? 'Already at top layer' : 'Already at bottom layer');
    return;
  }
  haptic(10);
  const el = st.elements[idx];
  // Give moved split clip its own unique lane so shifting layer moves cleanly without dragging sibling
  el.trackLaneId = 'lane_' + el.id + '_' + Date.now().toString(36);
  const [moved] = st.elements.splice(idx, 1);
  st.elements.splice(targetIdx, 0, moved);
  eng.refreshAllUI();
  eng.showToast(dir > 0 ? '↑ Moved Layer Up' : '↓ Moved Layer Down');
}

function kpCyclePinchMode() {
  kpPinchMode = kpPinchMode === 'zoom' ? 'dolly' : 'zoom';
  haptic(10);
  const b = document.getElementById('kpQcamPinchBtn');
  if (b) {
    b.textContent = kpPinchMode === 'dolly' ? 'Pinch: Dolly Z' : 'Pinch: Zoom';
    b.classList.toggle('cyan', kpPinchMode === 'dolly');
  }
  if (window.__KP_ENGINE && window.__KP_ENGINE.showToast) {
    window.__KP_ENGINE.showToast(kpPinchMode === 'dolly' ? '🤏 2-Finger Pinch: 3D Depth (Dolly Z)' : '🤏 2-Finger Pinch: Camera Zoom');
  }
}

function kpOpenQuickCamSheet() {
  const eng = window.__KP_ENGINE;
  const st = eng ? eng.getState() : null;
  const qe = document.getElementById('quickEditMenu');
  const bd = document.getElementById('quickEditBackdrop');
  if (!eng || !st || !qe) return;
  haptic(10);
  const cam = eng.getCameraAt(st.currentTime, false) || { x: 960, y: 540, z: 500, zoom: 1, pitch: 0, yaw: 0, rot: 0, focusRange: 800, fov: 500 };

  const row = (id, label, min, max, step, val) => \`
    <div class="qe-slider-row">
      <span>\${label}</span>
      <input type="range" id="qcam_r_\${id}" min="\${min}" max="\${max}" step="\${step}" value="\${val}" />
      <input type="number" class="qe-num" id="qcam_n_\${id}" step="\${step}" value="\${val}" />
    </div>\`;

  qe.innerHTML = \`
    <div class="qe-head">
      <span class="qe-badge" style="background:rgba(76,194,255,0.18);border-color:rgba(76,194,255,0.5);color:#BAE6FD">CAMERA</span>
      <div style="flex:1;font-weight:700;font-size:12px;color:#F8FAFC">Quick Camera Settings</div>
      <button class="btn sm" id="kpQcamCloseBtn" style="min-width:30px;padding:0 8px">✕</button>
    </div>
    <div class="qe-grid-4">
      <button class="btn sm cyan" id="kpQcamKfBtn">◆ Save KF</button>
      <button class="btn sm \${kpPinchMode === 'dolly' ? 'cyan' : ''}" id="kpQcamPinchBtn" onclick="kpCyclePinchMode()">\${kpPinchMode === 'dolly' ? 'Pinch: Dolly Z' : 'Pinch: Zoom'}</button>
      <button class="btn sm" id="kpQcamFocusBtn">🎯 Focus</button>
      <button class="btn sm" id="kpQcamResetBtn" style="color:#FCA5A5">↺ Reset</button>
    </div>
    <div class="qe-sec">
      \${row('x', 'Pos X', -2500, 4420, 10, Math.round(cam.x || 960))}
      \${row('y', 'Pos Y', -1800, 2880, 10, Math.round(cam.y || 540))}
      \${row('z', 'Depth Z', -3000, 4000, 10, Math.round(cam.z != null ? cam.z : 500))}
      \${row('zoom', 'Zoom ×', 0.1, 25, 0.05, +(cam.zoom || 1).toFixed(2))}
      \${row('rot', 'Spin Z°', -180, 180, 1, +(cam.rot || 0).toFixed(1))}
      \${row('yaw', 'Yaw Y°', -65, 65, 1, +(cam.yaw || 0).toFixed(1))}
      \${row('pitch', 'Pitch X°', -65, 65, 1, +(cam.pitch || 0).toFixed(1))}
      \${row('focusRange', 'Focus D', 80, 2000, 10, Math.round(cam.focusRange || 800))}
    </div>
  \`;

  if (bd) bd.classList.add('show');
  qe.classList.add('show');

  const applyCamPatch = (patch, recordHist = false) => {
    const cur = eng.getCameraAt(st.currentTime, false) || { x: 960, y: 540, z: 500, zoom: 1, pitch: 0, yaw: 0, rot: 0, focusRange: 800, fov: 500 };
    const next = { ...cur, ...patch };
    // Always modify ONLY the recording camera (never st.editCam), so board & elements stay 100% still in Free View!
    eng.upsertCameraKeyframeAtCurrent(next, recordHist, false);
    if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(600);
  };

  ['x', 'y', 'z', 'zoom', 'rot', 'yaw', 'pitch', 'focusRange'].forEach(k => {
    const r = document.getElementById('qcam_r_' + k);
    const n = document.getElementById('qcam_n_' + k);
    if (!r || !n) return;
    r.addEventListener('input', () => {
      const v = parseFloat(r.value);
      if (!Number.isFinite(v)) return;
      n.value = k === 'zoom' ? v.toFixed(2) : String(v);
      applyCamPatch({ [k]: v }, false);
    });
    r.addEventListener('change', () => {
      const v = parseFloat(r.value);
      if (Number.isFinite(v)) applyCamPatch({ [k]: v }, true);
    });
    n.addEventListener('input', () => {
      const v = parseFloat(n.value);
      if (!Number.isFinite(v)) return;
      r.value = String(v);
      applyCamPatch({ [k]: v }, false);
    });
  });

  document.getElementById('kpQcamCloseBtn')?.addEventListener('click', () => eng.closeQuickEditMenu());
  document.getElementById('kpQcamKfBtn')?.addEventListener('click', () => {
    eng.upsertCameraKeyframeAtCurrent(eng.getCameraAt(st.currentTime, false), true, true);
    eng.showToast('◆ Camera Keyframe Saved');
  });
  document.getElementById('kpQcamFocusBtn')?.addEventListener('click', () => {
    document.getElementById('frameSelectedBtn')?.click();
    setTimeout(kpOpenQuickCamSheet, 40);
  });
  document.getElementById('kpQcamResetBtn')?.addEventListener('click', () => {
    eng.upsertCameraKeyframeAtCurrent({ x: 960, y: 540, z: 500, focusRange: 800, fadeRange: 300, pitch: 0, yaw: 0, zoom: 1, rot: 0, fov: 500, ease: 'easeInOutCubic' }, true, false);
    eng.refreshAllUI();
    eng.showToast('↺ Camera Reset');
    setTimeout(kpOpenQuickCamSheet, 40);
  });
}

/* Microtask-scheduled Inspector & Selection Sync (Zero Flash!) */
let kpInspMicroPending = false;
window.__KP_ON_INSPECTOR = () => {
  if (kpInspMicroPending) return;
  kpInspMicroPending = true;
  queueMicrotask(() => {
    kpInspMicroPending = false;
    kpEnhanceInspectorDOM();
    kpSyncSelectionUI();
    kpSyncProjectPills();
  });
};

let kpLayersMicroPending = false;
window.__KP_ON_LAYERS = () => {
  if (kpLayersMicroPending) return;
  kpLayersMicroPending = true;
  queueMicrotask(() => {
    kpLayersMicroPending = false;
    kpApplyLayerFilter();
  });
};

let kpAnimRaf = null;
window.__KP_ON_ANIM_SYNC = () => {
  if (kpAnimRaf) return;
  kpAnimRaf = requestAnimationFrame(() => {
    kpAnimRaf = null;
    const body = document.getElementById('inspectorBody');
    if (body && kpActiveTray) body.querySelectorAll('input[type="range"]').forEach(kpSyncSliderPct);
    kpSyncDeckTransport();
  });
};

function kpSyncDeckTransport() {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  const st = eng.getState();
  const tEl = document.getElementById('kpDeckTime');
  const gEl = document.getElementById('kpDeckPlayGlyph');
  const pBtn = document.getElementById('kpDeckPlayBtn');
  if (tEl) {
    const cur = st.currentTime || 0;
    const mins = String(Math.floor(cur / 60)).padStart(2, '0');
    const secs = (cur % 60).toFixed(1).padStart(4, '0');
    tEl.textContent = \`\${mins}:\${secs}\`;
  }
  if (gEl) gEl.textContent = st.playing ? '⏸' : '▶';
  if (pBtn) pBtn.classList.toggle('playing', Boolean(st.playing));
}

function kpSyncSelectionUI() {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  const st = eng.getState();
  const bar = document.getElementById('kpContextBar');
  const tag = document.getElementById('kpCtxTag');
  if (!bar || !tag) return;

  const items = eng.getSelectedItemsList ? eng.getSelectedItemsList() : [];
  const hasSel = items.length > 0 || Boolean(st.selectedKfId || st.selectedElKfId || st.selectedMusicKfId || st.selectedGroupId);
  bar.classList.toggle('show', hasSel);

  if (!hasSel) {
    window.__KP_MOVE_GROUP_MODE = false;
    document.getElementById('kpCtxMoveGrpBtn')?.classList.remove('amber');
  } else {
    const isGrp = st.selectedType === 'group' && st.selectedGroupId;
    const isMulti = items.length > 1 || st.selectedType === 'multi';
    if (isGrp) tag.textContent = \`Group (\${items.length})\`;
    else if (isMulti) tag.textContent = \`\${items.length} Selected\`;
    else if (st.selectedElKfId || st.selectedKfId || st.selectedMusicKfId) tag.textContent = '◆ Keyframe';
    else if (items[0]) tag.textContent = items[0].item?.title || items[0].item?.name || items[0].kind || 'Selected';

    const show = (id, cond) => { const n = document.getElementById(id); if (n) n.style.display = cond ? '' : 'none'; };
    show('kpCtxGroupBtn', items.length >= 2 && !isGrp);
    show('kpCtxUngroupBtn', isGrp);
    show('kpCtxAlignBtn', isGrp);
    show('kpCtxMoveGrpBtn', isGrp);
    const canSplit = items.some(x => x.kind === 'element' || x.kind === 'voiceover' || x.kind === 'music');
    show('kpCtxSplitBtn', canSplit || isGrp);
    show('kpCtxDupBtn', !st.selectedElKfId && !st.selectedKfId && !st.selectedMusicKfId);
  }
  if (kpDialOpen) kpRefreshDialReadout();
}

function kpCtxAction(act) {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  haptic(12);
  if (act === 'group') eng.groupSelectedElements();
  else if (act === 'ungroup') eng.ungroupSelected();
  else if (act === 'alignEnds') {
    const st = eng.getState();
    if (st.selectedGroupId) eng.alignGroupMemberEnds(st.selectedGroupId);
  }
  else if (act === 'split') eng.splitSelectedAtPlayhead();
  else if (act === 'dup') eng.duplicateSelected();
  else if (act === 'del') eng.deleteSelectedOrKf();
  kpSyncSelectionUI();
}

function kpOpenSelectionQuickEdit() {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  const st = eng.getState();
  let target = null;
  if (st.selectedType === 'element' && st.selectedId) target = { kind: 'element', id: st.selectedId };
  else if (st.selectedType === 'connection' && st.selectedId) target = { kind: 'connection', id: st.selectedId };
  else if (st.selectedType === 'voiceover' && st.selectedId) target = { kind: 'voiceover', id: st.selectedId };
  else if (st.selectedType === 'music' && st.selectedId) target = { kind: 'music', id: st.selectedId };
  else if (st.selectedType === 'group' && st.selectedGroupId) target = { kind: 'group', id: st.selectedGroupId };
  else target = { kind: 'timeline', cursorTime: st.currentTime || 0 };
  haptic(14);
  eng.openQuickEditMenu(window.innerWidth / 2, window.innerHeight - 120, target);
}

/* On-Stage 3D & Transform Scrub Dial */
const KP_DIAL_SPECS = {
  z:     { min: -1200, max: 1800, step: 5,  defEl: 0,   defCam: 500, fmt: v => Math.round(v) },
  rotX:  { min: -85,   max: 85,   step: 1,  defEl: 0,   defCam: 0,   fmt: v => Math.round(v) + '°', camKey: 'pitch' },
  rotY:  { min: -85,   max: 85,   step: 1,  defEl: 0,   defCam: 0,   fmt: v => Math.round(v) + '°', camKey: 'yaw' },
  rot:   { min: -180,  max: 180,  step: 1,  defEl: 0,   defCam: 0,   fmt: v => Math.round(v) + '°', camKey: 'rot' },
  scale: { min: 5,     max: 2500, step: 1,  defEl: 100, defCam: 100, fmt: v => Math.round(v) + '%', camKey: 'zoom' }
};

function kpToggleDial(force) {
  kpDialOpen = typeof force === 'boolean' ? force : !kpDialOpen;
  haptic(10);
  document.getElementById('kpDialBar')?.classList.toggle('show', kpDialOpen);
  document.getElementById('kpDialToggleBtn')?.classList.toggle('cyan', kpDialOpen);
  if (kpDialOpen) {
    kpRefreshDialReadout();
    kpPushBackState('dial');
  }
}

function kpSetDialAxis(ax) {
  kpDialAxis = ax;
  document.querySelectorAll('.kp-dial-tab').forEach(b => b.classList.toggle('active', b.dataset.dial === ax));
  kpRefreshDialReadout();
}

function kpGetDialTarget() {
  const eng = window.__KP_ENGINE;
  if (!eng) return null;
  const st = eng.getState();
  const els = eng.getSelectedElementsList ? eng.getSelectedElementsList() : [];
  if (els.length > 0) {
    const el = els[0];
    const pose = eng.getElementPoseAt(el, st.currentTime);
    return { mode: 'el', el, pose, state: st };
  }
  const cam = eng.getActiveCamera();
  return { mode: 'cam', cam, state: st };
}

function kpRefreshDialReadout() {
  const info = kpGetDialTarget();
  const slider = document.getElementById('kpDialRange');
  const valEl = document.getElementById('kpDialVal');
  const lblEl = document.getElementById('kpDialTargetLbl');
  if (!info || !slider || !valEl) return;
  const spec = KP_DIAL_SPECS[kpDialAxis] || KP_DIAL_SPECS.z;
  slider.min = spec.min; slider.max = spec.max; slider.step = spec.step;
  let curVal = 0;
  if (info.mode === 'el') {
    lblEl.textContent = (info.el.title || info.el.type || 'EL').slice(0, 8).toUpperCase();
    if (kpDialAxis === 'scale') curVal = Math.round((info.pose.scale ?? 1) * 100);
    else curVal = Number(info.pose[kpDialAxis] || 0);
  } else {
    lblEl.textContent = info.state.viewMode === 'edit' ? 'EDIT CAM' : '3D CAM';
    const cKey = spec.camKey || kpDialAxis;
    if (kpDialAxis === 'scale') curVal = Math.round((info.cam.zoom ?? 1) * 100);
    else curVal = Number(info.cam[cKey] ?? (kpDialAxis === 'z' ? 500 : 0));
  }
  slider.value = curVal;
  kpSyncSliderPct(slider);
  valEl.textContent = spec.fmt(curVal);
}

function kpApplyDialValue(rawNum, recordHistory = false) {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  const info = kpGetDialTarget();
  if (!info) return;
  const spec = KP_DIAL_SPECS[kpDialAxis] || KP_DIAL_SPECS.z;
  const val = Math.max(spec.min, Math.min(spec.max, Number(rawNum)));
  document.getElementById('kpDialVal').textContent = spec.fmt(val);
  kpSyncSliderPct(document.getElementById('kpDialRange'));
  if (info.mode === 'el') {
    const patch = kpDialAxis === 'scale' ? { scale: +(val / 100).toFixed(2) } : { [kpDialAxis]: Math.round(val) };
    const base = kpDialBaselinePose || info.pose;
    eng.applyElementAnimatedProp(info.el, patch, { baselinePose: base, recordHistory });
    if (recordHistory) eng.refreshAllUI();
  } else {
    const cKey = spec.camKey || kpDialAxis;
    const camVal = kpDialAxis === 'scale' ? +(val / 100).toFixed(3) : Math.round(val);
    if (info.state.viewMode === 'edit') {
      info.state.editCam[cKey] = camVal;
    } else {
      eng.upsertCameraKeyframeAtCurrent({ ...info.cam, [cKey]: camVal }, recordHistory, false);
    }
    if (recordHistory) eng.saveNow();
  }
}

function kpDialStep(dir) {
  const slider = document.getElementById('kpDialRange');
  if (!slider) return;
  const step = kpDialAxis === 'z' ? 25 : 5;
  const next = Number(slider.value) + dir * step;
  slider.value = next;
  kpDialBaselinePose = null;
  kpApplyDialValue(next, true);
  haptic(8);
}

function kpDialResetAxis() {
  const info = kpGetDialTarget();
  if (!info) return;
  const spec = KP_DIAL_SPECS[kpDialAxis] || KP_DIAL_SPECS.z;
  const defVal = info.mode === 'el' ? spec.defEl : spec.defCam;
  document.getElementById('kpDialRange').value = defVal;
  kpDialBaselinePose = null;
  kpApplyDialValue(defVal, true);
  haptic(12);
}

function kpDialKeyframe() {
  const eng = window.__KP_ENGINE;
  if (!eng) return;
  const info = kpGetDialTarget();
  if (!info) return;
  haptic(14);
  if (info.mode === 'el') eng.upsertElementKeyframe(info.el, null, true, info.pose);
  else eng.upsertCameraKeyframeAtCurrent(info.cam, true, true);
  eng.refreshAllUI();
}

/* =========================================================
   HUB METADATA SYNC, EXPORT SHARE SHEET & DEVICE SIZING
   ========================================================= */
function kpSyncHubMetadata() {
  try {
    const pid = window.__KP_PARAMS.projectId;
    if (!pid) return;
    const raw = localStorage.getItem('kineplot_android_outer_v3');
    if (!raw) return;
    const st = JSON.parse(raw);
    const proj = (st.projects || []).find(p => p.id === pid);
    if (proj && window.__KP_ENGINE) {
      const es = window.__KP_ENGINE.getState();
      proj.title = window.__KP_PARAMS.title || proj.title;
      proj.engine = (es.studioMode || '3d').toUpperCase();
      proj.ratio = es.aspect || proj.ratio;
      proj.res = (es.resHeight || 1080) + 'p';
      const dur = Math.round(es.duration || 12);
      proj.duration = '00:' + String(dur).padStart(2, '0');
      proj.edited = 'Just now';
      localStorage.setItem('kineplot_android_outer_v3', JSON.stringify(st));
    }
  } catch (_) {}
}

async function kpShareLastExport() {
  const ex = window.__KP_LAST_EXPORT;
  if (!ex || !ex.blob) return;
  if (window.__KP_NATIVE_SAVE_BLOB && window.__KP_NATIVE_SAVE_BLOB(ex.blob, ex.filename || 'kineplot-export.mp4', true)) return;
  try {
    const file = new File([ex.blob], ex.filename || 'kineplot-export.mp4', { type: ex.mime || 'video/mp4' });
    if (navigator.share && (!navigator.canShare || navigator.canShare({ files: [file] }))) {
      await navigator.share({ title: window.__KP_PARAMS.title || 'KinePlot Export', files: [file] });
      return;
    }
  } catch (err) {
    if (err && err.name === 'AbortError') return;
  }
  kpSaveCopyLastExport();
}

function kpSaveCopyLastExport() {
  const ex = window.__KP_LAST_EXPORT;
  if (!ex || !ex.blob) return;
  if (window.__KP_NATIVE_SAVE_BLOB && window.__KP_NATIVE_SAVE_BLOB(ex.blob, ex.filename || 'kineplot-export.mp4', false)) return;
  const url = URL.createObjectURL(ex.blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = ex.filename || 'kineplot-export.mp4';
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 8000);
}

function kpBackHome() {
  if (window.__KP_ENGINE) window.__KP_ENGINE.saveNow();
  kpSyncHubMetadata();
  const suffix = document.body.classList.contains('mobile-native') ? '?app=1' : '';
  location.href = 'index.html' + suffix;
}

function kpSetSize(sz) {
  document.getElementById('kpPhoneShell').classList.toggle('landscape', sz === 'land');
  document.getElementById('kpSzPort')?.classList.toggle('active', sz === 'port');
  document.getElementById('kpSzLand')?.classList.toggle('active', sz === 'land');
  setTimeout(() => window.__KP_ENGINE && window.__KP_ENGINE.resize(), 260);
}
function kpSetNative(on) {
  document.body.classList.toggle('mobile-native', on);
  document.body.classList.toggle('desktop-override', on);
  setTimeout(() => window.__KP_ENGINE && window.__KP_ENGINE.resize(), 180);
}

/* =========================================================
   BOOT WIRING, SELECT INTERCEPTOR & TOUCH GESTURE ENGINES
   ========================================================= */
window.addEventListener('DOMContentLoaded', () => {
  if ('serviceWorker' in navigator) {
    navigator.serviceWorker.register('./sw.js', { scope: './' }).catch(() => {});
  }

  kpBuildProjectTemplateCards();
  kpUpgradeAllSliders(document.body);

  // Global Capture-Phase <select> Interceptor -> Opens Custom Pro Picker Sheet!
  const interceptSelect = (e) => {
    const sel = e.target && e.target.closest ? e.target.closest('select') : null;
    if (!sel || sel.disabled) return;
    if (e.type === 'keydown' && ![' ', 'Enter', 'ArrowDown', 'ArrowUp'].includes(e.key)) return;
    e.preventDefault();
    e.stopPropagation();
    sel.blur();
    kpOpenSelectPicker(sel);
  };
  document.addEventListener('mousedown', interceptSelect, true);
  document.addEventListener('touchstart', interceptSelect, { capture: true, passive: false });
  document.addEventListener('keydown', interceptSelect, true);

  document.getElementById('kpPickerBg')?.addEventListener('click', (e) => {
    if (e.target.id === 'kpPickerBg') kpCloseSelectPicker();
  });

  // Swipe-to-Expand / Collapse Gesture on Editing Deck Handle (#kpDeckGrab)
  const grab = document.getElementById('kpDeckGrab');
  if (grab) {
    let gy0 = null;
    grab.addEventListener('touchstart', (e) => {
      if (e.touches.length === 1) gy0 = e.touches[0].clientY;
    }, { passive: true });
    grab.addEventListener('touchend', (e) => {
      if (gy0 == null) return;
      const dy = (e.changedTouches[0]?.clientY ?? gy0) - gy0;
      gy0 = null;
      if (dy < -24) kpToggleDeckExpand(true);
      else if (dy > 28) {
        if (kpDeckExpanded) kpToggleDeckExpand(false);
        else kpCloseTray();
      } else {
        kpToggleDeckExpand();
      }
    }, { passive: true });
    grab.addEventListener('click', () => kpToggleDeckExpand());
  }

  // Dial Slider Events
  const dialRange = document.getElementById('kpDialRange');
  if (dialRange) {
    const captureBase = () => {
      const info = kpGetDialTarget();
      kpDialBaselinePose = info && info.mode === 'el' ? { ...info.pose } : null;
    };
    dialRange.addEventListener('pointerdown', captureBase);
    dialRange.addEventListener('touchstart', captureBase, { passive: true });
    dialRange.addEventListener('input', () => kpApplyDialValue(dialRange.value, false));
    dialRange.addEventListener('change', () => { kpApplyDialValue(dialRange.value, true); kpDialBaselinePose = null; });
  }

  // Export Share Bar Listener
  window.addEventListener('kineplot-export-ready', (e) => {
    const d = e.detail;
    const bar = document.getElementById('exportShareBar');
    const lbl = document.getElementById('exportShareName');
    if (bar && d) {
      bar.classList.add('show');
      if (lbl) lbl.textContent = \`Saved: \${d.filename} (\${((d.size || 0) / 1048576).toFixed(1)} MB)\`;
    }
  });

  // Sync Quick-Edit Backdrop, Sliders & Back History
  const qeMenuEl = document.getElementById('quickEditMenu');
  const qeBgEl = document.getElementById('quickEditBackdrop');
  if (qeMenuEl && qeBgEl) {
    new MutationObserver(() => {
      const open = qeMenuEl.classList.contains('show');
      qeBgEl.classList.toggle('show', open);
      if (open) {
        kpUpgradeAllSliders(qeMenuEl);
        kpPushBackState('qe');
      }
    }).observe(qeMenuEl, { attributes: true, attributeFilter: ['class'] });
  }

  const expModalEl = document.getElementById('exportModal');
  if (expModalEl) {
    new MutationObserver(() => {
      if (expModalEl.classList.contains('show')) {
        kpSyncExportPills();
        kpPushBackState('export');
      }
    }).observe(expModalEl, { attributes: true, attributeFilter: ['class'] });
  }

  // Live Deck Play/Timecode Ticker (~10fps lightweight sync while a deck is open)
  setInterval(() => {
    if (kpActiveTray) kpSyncDeckTransport();
  }, 120);

  // Android Hardware Back Button Handler
  window.addEventListener('popstate', () => {
    const dlg = document.getElementById('kpDialogBg');
    if (dlg && dlg.classList.contains('show')) { document.getElementById('kpDialogCancel')?.click(); return; }
    const pkr = document.getElementById('kpPickerBg');
    if (pkr && pkr.classList.contains('show')) { kpCloseSelectPicker(); return; }
    if (qeMenuEl && qeMenuEl.classList.contains('show')) { window.__KP_ENGINE?.closeQuickEditMenu(); return; }
    if (expModalEl && expModalEl.classList.contains('show')) { document.getElementById('closeExportBtn')?.click(); return; }
    if (kpDialOpen) { kpToggleDial(false); return; }
    if (kpDeckExpanded) { kpToggleDeckExpand(false); return; }
    if (kpActiveTray) { kpCloseTray(); return; }
    if (window.__KP_CANVAS_SUBTOOL && window.__KP_CANVAS_SUBTOOL !== 'select') { kpSetToolMode('select'); return; }
  });

  // Auto-close Add tray after spawning an asset so user immediately sees it on board & timeline
  document.querySelectorAll('#kpPane-add .palette-item').forEach(item => {
    item.addEventListener('click', () => setTimeout(kpCloseTray, 60));
  });

  window.addEventListener('kineplot-engine-ready', () => {
    const es = window.__KP_ENGINE?.getState();
    if (es) {
      const m = document.getElementById('kpMetaTxt');
      if (m) m.textContent = es.aspect + ' · ' + es.resHeight + 'p · ' + (es.studioMode || '3d').toUpperCase();
    }
    kpSyncProjectPills();
    kpSyncSelectionUI();
    kpEnhanceInspectorDOM();
  });

  /* ---------------------------------------------------------
     1. STAGE TOUCH ENGINE (1-FINGER DRAG / LONG-PRESS / DBL-TAP + 2-FINGER PINCH/PAN/TWIST)
     --------------------------------------------------------- */
  const canvas = document.getElementById('stageCanvas');
  if (canvas) {
    let stageMode = 'idle';
    let lpTimer = null;
    let startX = 0, startY = 0, startTs = 0, movedPx = 0;
    let lastTapTs = 0, lastTapX = 0, lastTapY = 0;
    let two0 = null;

    const clearLp = () => { if (lpTimer) { clearTimeout(lpTimer); lpTimer = null; } };
    const dispatchStage = (type, x, y, extra = {}) => {
      const target = type === 'mousedown' || type === 'dblclick' || type === 'contextmenu' ? canvas : window;
      target.dispatchEvent(new MouseEvent(type, { bubbles: true, cancelable: true, clientX: x, clientY: y, button: 0, ...extra }));
    };

    canvas.addEventListener('touchstart', (e) => {
      // Prevent Android WebView ghost mousedown/mouseup & native scroll hijacking!
      if (e.cancelable) e.preventDefault();
      if (e.touches.length === 2) {
        clearLp();
        if (stageMode === 'one') dispatchStage('mouseup', startX, startY);
        stageMode = 'two';
        const t0 = e.touches[0], t1 = e.touches[1];
        const eng = window.__KP_ENGINE;
        const cam = eng ? eng.getActiveCamera() : null;
        two0 = {
          dist: Math.max(10, Math.hypot(t0.clientX - t1.clientX, t0.clientY - t1.clientY)),
          midX: (t0.clientX + t1.clientX) / 2,
          midY: (t0.clientY + t1.clientY) / 2,
          ang: Math.atan2(t1.clientY - t0.clientY, t1.clientX - t0.clientX),
          cam: cam ? { ...cam } : null,
          changed: false
        };
        return;
      }
      if (e.touches.length !== 1) return;
      const t = e.touches[0];
      stageMode = 'one';
      startX = t.clientX; startY = t.clientY; startTs = performance.now(); movedPx = 0;

      const sub = window.__KP_CANVAS_SUBTOOL || 'select';
      if (sub !== 'pan' && sub !== 'link' && sub !== 'orbit' && sub !== 'lasso') {
        lpTimer = setTimeout(() => {
          lpTimer = null;
          if (stageMode !== 'one' || movedPx > 6) return;
          dispatchStage('mouseup', startX, startY);
          stageMode = 'cancel';
          haptic(14);
          dispatchStage('contextmenu', startX, startY, { button: 2 });
        }, 650);
      }

      const opts = sub === 'pan' ? { button: 1 }
        : sub === 'lasso' ? { shiftKey: true }
        : kpMultiMode ? { ctrlKey: true }
        : {};
      if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(600);
      dispatchStage('mousedown', t.clientX, t.clientY, opts);
    }, { passive: false });

    canvas.addEventListener('touchmove', (e) => {
      if (e.touches.length === 2 && stageMode === 'two' && two0 && two0.cam) {
        e.preventDefault();
        const t0 = e.touches[0], t1 = e.touches[1];
        const dist = Math.max(10, Math.hypot(t0.clientX - t1.clientX, t0.clientY - t1.clientY));
        const midX = (t0.clientX + t1.clientX) / 2;
        const midY = (t0.clientY + t1.clientY) / 2;
        const ang = Math.atan2(t1.clientY - t0.clientY, t1.clientX - t0.clientX);

        const ratio = dist / two0.dist;
        const dMidX = midX - two0.midX;
        const dMidY = midY - two0.midY;
        let dAngDeg = ((ang - two0.ang) * 180 / Math.PI);
        while (dAngDeg > 180) dAngDeg -= 360;
        while (dAngDeg < -180) dAngDeg += 360;

        const eng = window.__KP_ENGINE;
        const st = eng?.getState();
        if (eng && st) {
          const rect = canvas.getBoundingClientRect();
          const scaleBase = Math.max(0.1, (rect.width / 1920) * (two0.cam.zoom || 1));
          const rad = -(two0.cam.rot || 0) * Math.PI / 180;
          const bdx = dMidX / scaleBase;
          const bdy = dMidY / scaleBase;
          const nx = two0.cam.x - (bdx * Math.cos(rad) - bdy * Math.sin(rad));
          const ny = two0.cam.y - (bdx * Math.sin(rad) + bdy * Math.cos(rad));

          let nz = two0.cam.z != null ? two0.cam.z : 500;
          let nZoom = two0.cam.zoom || 1;
          if (kpPinchMode === 'dolly' && st.studioMode === '3d') {
            nz = Math.max(-4000, Math.min(5000, Math.round(nz + (ratio - 1) * 520)));
          } else {
            nZoom = Math.max(0.05, Math.min(25, +(nZoom * ratio).toFixed(3)));
          }
          let nRot = two0.cam.rot || 0;
          if (Math.abs(dAngDeg) > 6) {
            const adj = dAngDeg > 0 ? dAngDeg - 6 : dAngDeg + 6;
            nRot = Math.round(nRot + adj);
          }

          two0.changed = true;
          two0.latest = { ...two0.cam, x: nx, y: ny, z: nz, zoom: nZoom, rot: nRot };
          if (st.viewMode === 'edit') {
            Object.assign(st.editCam, { x: nx, y: ny, z: nz, zoom: nZoom, rot: nRot });
          } else {
            eng.upsertCameraKeyframeAtCurrent(two0.latest, false, false);
          }
        }
        return;
      }

      if (e.touches.length === 1 && stageMode === 'one') {
        if (e.cancelable) e.preventDefault();
        const t = e.touches[0];
        movedPx = Math.max(movedPx, Math.hypot(t.clientX - startX, t.clientY - startY));
        if (movedPx > 6) clearLp();
        const sub = window.__KP_CANVAS_SUBTOOL || 'select';
        const opts = sub === 'lasso' ? { shiftKey: true } : kpMultiMode ? { ctrlKey: true } : {};
        if (window.__KP_WAKE_RENDER) window.__KP_WAKE_RENDER(500);
        dispatchStage('mousemove', t.clientX, t.clientY, opts);
      }
    }, { passive: false });

    canvas.addEventListener('touchend', (e) => {
      clearLp();
      // Immediately exit pinch mode as soon as <2 fingers remain so subsequent 1-finger drag is NEVER blocked!
      if (stageMode === 'two' && e.touches.length < 2) {
        if (two0 && two0.changed && two0.latest && window.__KP_ENGINE) {
          const eng = window.__KP_ENGINE;
          const st = eng.getState();
          if (st.viewMode !== 'edit') eng.upsertCameraKeyframeAtCurrent(two0.latest, true, false);
          eng.saveNow();
        }
        two0 = null; stageMode = 'idle';
        return;
      }
      if (stageMode === 'one' && e.touches.length === 0) {
        const t = e.changedTouches[0];
        const ex = t ? t.clientX : startX;
        const ey = t ? t.clientY : startY;
        const sub = window.__KP_CANVAS_SUBTOOL || 'select';
        const opts = sub === 'lasso' ? { shiftKey: true } : kpMultiMode ? { ctrlKey: true } : {};
        dispatchStage('mouseup', ex, ey, opts);
        stageMode = 'idle';
        kpSyncSelectionUI();
        // Trigger dblclick ONLY on a true quick tap (never interrupts tap-then-drag!)
        const now = performance.now();
        if (movedPx < 8 && (now - startTs) < 240) {
          if (now - lastTapTs < 300 && Math.hypot(ex - lastTapX, ey - lastTapY) < 28) {
            lastTapTs = 0;
            dispatchStage('dblclick', ex, ey);
          } else {
            lastTapTs = now; lastTapX = ex; lastTapY = ey;
          }
        } else {
          lastTapTs = 0;
        }
      } else if (e.touches.length === 0) {
        stageMode = 'idle';
      }
    }, { passive: true });
    canvas.addEventListener('touchcancel', () => {
      clearLp();
      if (stageMode === 'one') dispatchStage('mouseup', startX, startY);
      stageMode = 'idle'; two0 = null;
    });
  }

  /* ---------------------------------------------------------
     2. NLE TIMELINE SCROLL-VS-DRAG CLASSIFIER + LABELS REORDER
     --------------------------------------------------------- */
  const tlTracks = document.getElementById('tlTracks');
  const tlLabels = document.getElementById('tlLabels');
  if (tlTracks && tlLabels) {
    tlTracks.addEventListener('scroll', () => { tlLabels.scrollTop = tlTracks.scrollTop; });

    let tlMode = 'idle';
    let tlLp = null;
    let tlStart = null;
    let tlZoom0 = null;
    const clearTlLp = () => { if (tlLp) { clearTimeout(tlLp); tlLp = null; } };

    tlTracks.addEventListener('touchstart', (e) => {
      if (e.touches.length === 2) {
        clearTlLp();
        if (tlMode === 'drag' && tlStart) window.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, clientX: tlStart.x, clientY: tlStart.y }));
        tlMode = 'pinch';
        const d0 = Math.max(12, Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY));
        tlZoom0 = { dist: d0, px: window.__KP_ENGINE ? window.__KP_ENGINE.getTimelineZoom() : 48 };
        e.preventDefault();
        return;
      }
      if (e.touches.length !== 1) return;
      const t = e.touches[0];
      const target = e.target;
      const isImmediate = Boolean(target.closest('#tlRuler, .tl-handle, .kf-diamond, .ekf-diamond, .mkf-diamond'));
      const barEl = target.closest('.tl-bar');

      tlStart = { x: t.clientX, y: t.clientY, target, barEl };
      if (isImmediate || (kpTlLassoMode && !barEl)) {
        tlMode = 'drag';
        e.preventDefault();
        target.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY, ctrlKey: kpMultiMode }));
        return;
      }

      tlMode = 'pending';
      tlLp = setTimeout(() => {
        tlLp = null;
        if (tlMode !== 'pending') return;
        tlMode = 'cancel';
        haptic(14);
        target.dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: tlStart.x, clientY: tlStart.y, button: 2 }));
      }, 430);
    }, { passive: false });

    tlTracks.addEventListener('touchmove', (e) => {
      if (e.touches.length === 2 && tlMode === 'pinch' && tlZoom0 && window.__KP_ENGINE) {
        e.preventDefault();
        const d = Math.max(12, Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY));
        window.__KP_ENGINE.setTimelineZoom(tlZoom0.px * (d / tlZoom0.dist));
        return;
      }
      if (e.touches.length !== 1 || !tlStart) return;
      const t = e.touches[0];
      const dx = t.clientX - tlStart.x;
      const dy = t.clientY - tlStart.y;
      const dist = Math.hypot(dx, dy);

      if (tlMode === 'pending' && dist > 7) {
        clearTlLp();
        if (tlStart.barEl) {
          const isSelectedBar = tlStart.barEl.classList.contains('selected');
          if (Math.abs(dx) >= Math.abs(dy) * 0.9 || isSelectedBar) {
            tlMode = 'drag';
            tlStart.target.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: tlStart.x, clientY: tlStart.y, ctrlKey: kpMultiMode }));
          } else {
            tlMode = 'scroll';
          }
        } else {
          tlMode = 'scroll';
        }
      }

      if (tlMode === 'drag') {
        e.preventDefault();
        window.dispatchEvent(new MouseEvent('mousemove', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY, ctrlKey: kpMultiMode }));
      }
    }, { passive: false });

    tlTracks.addEventListener('touchend', (e) => {
      clearTlLp();
      if (tlMode === 'pinch' && e.touches.length === 0) { tlMode = 'idle'; tlZoom0 = null; return; }
      if (e.touches.length === 0 && tlStart) {
        const t = e.changedTouches[0];
        const cx = t ? t.clientX : tlStart.x;
        const cy = t ? t.clientY : tlStart.y;
        if (tlMode === 'pending') {
          tlStart.target.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: tlStart.x, clientY: tlStart.y, ctrlKey: kpMultiMode }));
          window.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true, clientX: cx, clientY: cy, ctrlKey: kpMultiMode }));
        } else if (tlMode === 'drag') {
          window.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true, clientX: cx, clientY: cy, ctrlKey: kpMultiMode }));
        }
        tlMode = 'idle'; tlStart = null;
        kpSyncSelectionUI();
      }
    }, { passive: true });
    tlTracks.addEventListener('touchcancel', () => { clearTlLp(); tlMode = 'idle'; tlStart = null; tlZoom0 = null; });

    let lblMode = 'idle';
    let lblY0 = 0, lblScroll0 = 0, lblTarget = null, lblLastTap = 0;
    tlLabels.addEventListener('touchstart', (e) => {
      if (e.touches.length !== 1) return;
      if (e.target.closest('button')) return;
      const t = e.touches[0];
      lblY0 = t.clientY; lblScroll0 = tlTracks.scrollTop; lblTarget = e.target;
      const mRow = e.target.closest('.tl-track-label.music-row');
      const now = performance.now();
      if (mRow && now - lblLastTap < 290) {
        lblLastTap = 0;
        lblMode = 'cancel';
        mRow.dispatchEvent(new MouseEvent('dblclick', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY }));
        return;
      }
      lblLastTap = now;
      if (e.target.closest('.tl-grip')) {
        lblMode = 'reorder';
        e.preventDefault();
        e.target.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY }));
      } else {
        lblMode = 'scroll';
      }
    }, { passive: false });
    tlLabels.addEventListener('touchmove', (e) => {
      if (e.touches.length !== 1) return;
      const t = e.touches[0];
      if (lblMode === 'reorder') {
        e.preventDefault();
        window.dispatchEvent(new MouseEvent('mousemove', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY }));
      } else if (lblMode === 'scroll') {
        e.preventDefault();
        tlTracks.scrollTop = Math.max(0, lblScroll0 - (t.clientY - lblY0));
        tlLabels.scrollTop = tlTracks.scrollTop;
      }
    }, { passive: false });
    tlLabels.addEventListener('touchend', (e) => {
      if (lblMode === 'reorder') {
        const t = e.changedTouches[0];
        window.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true, clientX: t ? t.clientX : 0, clientY: t ? t.clientY : lblY0 }));
      } else if (lblMode === 'scroll' && lblTarget && !lblTarget.closest('button')) {
        const rowLbl = lblTarget.closest('.tl-track-label');
        const t = e.changedTouches[0];
        if (rowLbl && t && Math.abs(t.clientY - lblY0) < 6) {
          rowLbl.click();
          rowLbl.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY, ctrlKey: kpMultiMode }));
          window.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true, clientX: t.clientX, clientY: t.clientY, ctrlKey: kpMultiMode }));
        }
      }
      lblMode = 'idle'; lblTarget = null;
    }, { passive: true });
  }
});

/* =========================================================
   FIRST-LAUNCH DEVICE SCANNER, STRICT 4K LOCK & BACKGROUND 4K MEDIA OPTIMIZER
   ========================================================= */
const KP_DEV_PROF_KEY = 'kineplot_device_profile_v7';

async function kpProbeWebCodecsRes(w, h) {
  if (typeof VideoEncoder === 'undefined') return false;
  const codecs = ['avc1.420033', 'avc1.4d0033', 'avc1.640033', 'avc1.42002a'];
  for (const codec of codecs) {
    try {
      const sup = await VideoEncoder.isConfigSupported({
        codec, width: w, height: h, bitrate: 12000000, framerate: 30,
        latencyMode: 'quality', hardwareAcceleration: 'prefer-hardware'
      });
      if (sup && sup.supported) return true;
    } catch (_) {}
  }
  return false;
}

function kpQuickCanvasBenchMs() {
  try {
    const c = document.createElement('canvas');
    c.width = 640; c.height = 360;
    const ctx = c.getContext('2d');
    const t0 = performance.now();
    for (let i = 0; i < 12; i++) {
      ctx.fillStyle = '#181c23';
      ctx.fillRect(0, 0, 640, 360);
      ctx.shadowColor = 'rgba(0,0,0,0.5)';
      ctx.shadowBlur = 12;
      ctx.fillStyle = '#f5f0e1';
      ctx.fillRect(40 + i * 8, 40, 220, 180);
      ctx.shadowBlur = 0;
    }
    const ms = (performance.now() - t0) / 12;
    c.width = 0; c.height = 0;
    return +ms.toFixed(2);
  } catch (_) { return 12; }
}

function kpApplyDeviceProfileToUI(prof, isFirstScan = false) {
  if (!prof) return;
  window.__KP_DEVICE_PROFILE = prof;
  const maxRes = prof.maxExportRes || 1080;

  const tEl = document.getElementById('kpDevTitle');
  const mEl = document.getElementById('kpDevMeta');
  if (tEl) tEl.textContent = \`\${prof.model || 'Android'} (\${(prof.tier || 'mid').toUpperCase()} TIER)\`;
  if (mEl) {
    const ramGb = (prof.totalRamMB / 1024).toFixed(1);
    mEl.textContent = \`\${ramGb}GB RAM • \${prof.cpuCores} Cores • Max \${maxRes >= 2160 ? '4K' : maxRes + 'p'}\${maxRes < 2160 ? ' (4K Locked)' : ''}\`;
  }

  ['exportRes', 'resSelect'].forEach(selId => {
    const sel = document.getElementById(selId);
    if (sel && parseInt(sel.value, 10) > maxRes) {
      sel.value = String(maxRes);
      sel.dispatchEvent(new Event('change', { bubbles: true }));
    }
    document.querySelectorAll(\`[data-sync-select="\${selId}"] .kp-seg-btn\`).forEach(btn => {
      const v = parseInt(btn.dataset.val, 10);
      const locked = v > maxRes;
      btn.classList.toggle('kp-res-locked', locked);
      if (locked) {
        if (!btn.dataset.origLbl) btn.dataset.origLbl = btn.textContent;
        btn.textContent = '🔒 ' + btn.dataset.origLbl.replace(/^🔒\\s*/, '');
        btn.title = \`Locked: this phone hardware supports up to \${maxRes}p smoothly\`;
      } else if (btn.dataset.origLbl) {
        btn.textContent = btn.dataset.origLbl;
      }
    });
  });

  const maxFps = prof.maxFps || ((prof.tier === 'high' || prof.tier === 'flagship') ? 60 : 30);
  const maxBr = prof.maxBitrate || (prof.tier === 'low' ? 10000000 : (prof.tier === 'mid' ? 18000000 : 30000000));
  const allowTurbo = prof.allowTurbo !== undefined ? prof.allowTurbo : (prof.tier === 'high' || prof.tier === 'flagship');

  const _lockSeg = (selId, isLockedFn) => {
    document.querySelectorAll(\`.kp-seg[data-sync-select="\${selId}"] .kp-seg-btn\`).forEach(btn => {
      const v = btn.dataset.val;
      if (!btn.dataset.origTxt) btn.dataset.origTxt = btn.textContent.trim();
      const locked = isLockedFn(v);
      btn.classList.toggle('kp-locked', locked);
      btn.setAttribute('aria-disabled', locked ? 'true' : 'false');
      btn.textContent = locked ? ('🔒 ' + btn.dataset.origTxt.replace(/^🔒\s*/, '')) : btn.dataset.origTxt;
    });
  };
  _lockSeg('exportFps', (v) => parseInt(v, 10) > maxFps);
  _lockSeg('fpsSelect', (v) => parseInt(v, 10) > maxFps);
  _lockSeg('exportBitrate', (v) => parseInt(v, 10) > maxBr);
  _lockSeg('exportThermalMode', (v) => v === 'turbo' && !allowTurbo);

  if (parseInt(document.getElementById('exportFps')?.value || '30', 10) > maxFps) kpPickSelect('exportFps', String(maxFps));
  if (parseInt(document.getElementById('exportBitrate')?.value || '10000000', 10) > maxBr) kpPickSelect('exportBitrate', String(Math.min(10000000, maxBr)));
  if (!allowTurbo && document.getElementById('exportThermalMode')?.value === 'turbo') kpPickSelect('exportThermalMode', 'cool');

  const _appliedDefaultsKey = 'kineplot_defaults_applied_v7';
  const shouldApplyDefaults = isFirstScan || !localStorage.getItem(_appliedDefaultsKey);
  if (shouldApplyDefaults) {
    const bestRes = String(prof.defaultRes || Math.min(1080, maxRes));
    const bestFps = String(prof.defaultFps || 30);
    const bestBr = String(prof.defaultBitrate || (maxRes <= 720 ? 10000000 : 18000000));
    const bestTh = prof.defaultThermal || (prof.tier === 'low' ? 'cool' : 'balanced');
    kpPickSelect('resSelect', bestRes);
    kpPickSelect('exportRes', bestRes);
    kpPickSelect('previewQualSelect', prof.tier === 'low' ? 'smooth' : 'auto');
    kpPickSelect('exportThermalMode', bestTh);
    kpPickSelect('exportBitrate', bestBr);
    kpPickSelect('fpsSelect', bestFps);
    kpPickSelect('exportFps', bestFps);
    try { localStorage.setItem(_appliedDefaultsKey, '1'); } catch (_) {}
    if (window.__KP_ENGINE && window.__KP_ENGINE.showToast) {
      window.__KP_ENGINE.showToast(\`✅ Optimized for your phone: Max \${maxRes >= 2160 ? '4K' : maxRes + 'p'} • \${prof.tier === 'low' || prof.tier === 'mid' ? 'Cool Mode' : 'Balanced'}\`);
    }
  }
}

async function kpRunDeviceScanAndOptimize(forceRescan = false) {
  let saved = null;
  if (!forceRescan) {
    try {
      const raw = localStorage.getItem(KP_DEV_PROF_KEY);
      if (raw) saved = JSON.parse(raw);
    } catch (_) {}
  }
  if (saved && saved.maxExportRes && !forceRescan) {
    kpApplyDeviceProfileToUI(saved, false);
    return saved;
  }

  let nativeCap = null;
  try {
    if (window.KinePlotAndroid && window.KinePlotAndroid.getDeviceCapabilities) {
      nativeCap = JSON.parse(window.KinePlotAndroid.getDeviceCapabilities());
    }
  } catch (_) {}

  const totalRamMB = nativeCap?.totalRamMB || ((navigator.deviceMemory || 4) * 1024);
  const availRamMB = nativeCap?.availRamMB || Math.round(totalRamMB * 0.42);
  const lowRam = Boolean(nativeCap?.lowRam || totalRamMB < 3400);
  const cpuCores = nativeCap?.cpuCores || navigator.hardwareConcurrency || 4;
  const benchMs = kpQuickCanvasBenchMs();

  async function kpStressHardwareCodec(w, h) {
    if (typeof VideoEncoder === 'undefined' || typeof VideoFrame === 'undefined') return null;
    const candidates = w >= 3840
      ? ['avc1.420033', 'avc1.4d0033', 'avc1.640033', 'avc1.640034']
      : (w >= 2560
          ? ['avc1.420032', 'avc1.4d0032', 'avc1.640032', 'avc1.420033', 'avc1.640033']
          : ['avc1.42002a', 'avc1.4d002a', 'avc1.64002a']);
    const bitrate = w >= 3840 ? 18000000 : (w >= 2560 ? 12000000 : 8000000);
    const maxAvgMs = w >= 3840 ? 220 : (w >= 2560 ? 160 : 120);
    for (const codec of candidates) {
      const cfg = { codec, width: w, height: h, bitrate, framerate: 30, latencyMode: 'quality', hardwareAcceleration: 'prefer-hardware' };
      let supportedCfg = null;
      try {
        const sup = await VideoEncoder.isConfigSupported(cfg);
        if (sup && sup.supported) supportedCfg = sup.config || cfg;
      } catch (_) {}
      if (!supportedCfg) continue;
      const ok = await new Promise((resolve) => {
        let doneFlag = false, outs = 0, enc = null;
        const c = document.createElement('canvas'); c.width = w; c.height = h;
        const ctx = c.getContext('2d', { alpha: false });
        const fin = (v) => {
          if (doneFlag) return;
          doneFlag = true; clearTimeout(tm);
          try { if (enc && enc.state !== 'closed') enc.close(); } catch (_) {}
          try { c.width = 0; c.height = 0; } catch (_) {}
          resolve(v);
        };
        const tm = setTimeout(() => fin(false), 2600);
        try {
          enc = new VideoEncoder({ output: () => { outs++; }, error: () => fin(false) });
          enc.configure(supportedCfg);
          const t0 = performance.now();
          (async () => {
            for (let i = 0; i < 4; i++) {
              if (doneFlag) return;
              ctx.fillStyle = i % 2 ? '#121826' : '#1e293b'; ctx.fillRect(0, 0, w, h);
              const vf = new VideoFrame(c, { timestamp: i * 33333, duration: 33333 });
              enc.encode(vf, { keyFrame: i === 0 }); vf.close();
              await new Promise(r => setTimeout(r, 12));
            }
            await enc.flush();
            fin(outs >= 3 && ((performance.now() - t0) / 4) <= maxAvgMs);
          })().catch(() => fin(false));
        } catch (_) { fin(false); }
      });
      if (ok) return codec;
    }
    return null;
  }

  let hwCodec4k = null, hwCodec2k = null, hwCodec1080 = null;
  if (!lowRam && totalRamMB >= 3600 && (!nativeCap || nativeCap.hw4k)) {
    hwCodec4k = await kpStressHardwareCodec(3840, 2160);
  }
  if (!lowRam && totalRamMB >= 3600 && (!nativeCap || nativeCap.hw2k || nativeCap.hw4k)) {
    hwCodec2k = hwCodec4k ? hwCodec4k : await kpStressHardwareCodec(2560, 1440);
  }
  if (!lowRam) hwCodec1080 = await kpStressHardwareCodec(1920, 1080);
  const hw4k = Boolean(hwCodec4k);
  const hw2k = Boolean(hwCodec2k || hwCodec4k);

  let maxExportRes = 1080;
  if (hwCodec4k) maxExportRes = 2160;
  else if (hwCodec2k) maxExportRes = 1440;
  else if (lowRam || totalRamMB < 3400) maxExportRes = 720;

  const tier = maxExportRes >= 2160 ? 'flagship' : (maxExportRes >= 1440 ? 'high' : (maxExportRes >= 1080 ? 'mid' : 'low'));
  const prof = {
    scannedAt: Date.now(),
    model: nativeCap?.model || 'Android Phone',
    totalRamMB: Math.round(totalRamMB),
    lowRam,
    cpuCores,
    hw4k,
    hw2k,
    hwCodec4k: hwCodec4k || '',
    hwCodec2k: hwCodec2k || '',
    hwCodec1080: hwCodec1080 || '',
    benchMs,
    maxExportRes,
    maxMediaDim: maxExportRes >= 2160 ? 2560 : (maxExportRes <= 720 ? 1280 : 1920),
    maxVideoH: maxExportRes >= 2160 ? 2160 : (maxExportRes <= 720 ? 720 : 1080),
    maxFps: (tier === 'high' || tier === 'flagship') && benchMs <= 16 && totalRamMB >= 5500 ? 60 : 30,
    maxBitrate: tier === 'low' ? 10000000 : (tier === 'mid' ? 18000000 : 30000000),
    allowTurbo: (tier === 'high' || tier === 'flagship') && totalRamMB >= 5500,
    safeMaxFileMB: Math.max(55, Math.min(360, Math.round(availRamMB * 0.18))),
    warnFileMB: Math.max(35, Math.min(240, Math.round(availRamMB * 0.12))),
    safeMaxDurationSec: tier === 'low' ? 120 : (tier === 'mid' ? 240 : (tier === 'high' ? 360 : 480)),
    defaultRes: Math.min(1080, maxExportRes),
    defaultFps: 30,
    defaultBitrate: maxExportRes <= 720 ? 10000000 : 18000000,
    defaultThermal: tier === 'low' ? 'cool' : 'balanced',
    tier
  };
  try { localStorage.setItem(KP_DEV_PROF_KEY, JSON.stringify(prof)); } catch (_) {}
  kpApplyDeviceProfileToUI(prof, true);
  return prof;
}

window.__KP_RESCAN_DEVICE = () => kpRunDeviceScanAndOptimize(true);
window.addEventListener('kineplot-engine-ready', () => {
  setTimeout(() => kpRunDeviceScanAndOptimize(false), 120);
});

let _kpBgOptCount = 0;
function kpSetOptPill(text) {
  const pill = document.getElementById('kpMediaOptPill');
  const txt = document.getElementById('kpMediaOptText');
  if (!pill || !txt) return;
  if (!text) {
    pill.classList.remove('show');
  } else {
    txt.textContent = text;
    pill.classList.add('show');
  }
}

window.__KP_OPTIMIZE_IMAGE_BG = function(el, dataUrl, fileName) {
  const prof = window.__KP_DEVICE_PROFILE || { tier: 'mid', maxExportRes: 1080, maxMediaDim: 1920 };
  const editDim = prof.tier === 'low' ? 960 : (prof.tier === 'mid' ? 1280 : 1600);
  const exportDim = prof.maxExportRes >= 2160 ? 3840 : (prof.maxExportRes >= 1440 ? 2560 : (prof.maxExportRes >= 1080 ? 1920 : 1280));
  setTimeout(() => {
    const img = new Image();
    img.onload = () => {
      const iw = img.naturalWidth || 0, ih = img.naturalHeight || 0;
      const maxSide = Math.max(iw, ih);
      if (maxSide <= editDim) return;
      _kpBgOptCount++;
      kpSetOptPill(\`Creating smooth proxy for \${iw}×\${ih} photo...\`);
      setTimeout(() => {
        try {
          const isPng = String(fileName || '').toLowerCase().endsWith('.png') || String(dataUrl).startsWith('data:image/png');
          const downscale = (targetMax, q) => {
            const sc = targetMax / maxSide;
            const nw = Math.max(64, Math.round(iw * sc));
            const nh = Math.max(64, Math.round(ih * sc));
            const oc = document.createElement('canvas');
            oc.width = nw; oc.height = nh;
            const octx = oc.getContext('2d');
            octx.imageSmoothingEnabled = true;
            octx.imageSmoothingQuality = 'high';
            octx.drawImage(img, 0, 0, nw, nh);
            const out = isPng ? oc.toDataURL('image/png') : oc.toDataURL('image/jpeg', q);
            oc.width = 0; oc.height = 0;
            return { out, nw, nh };
          };
          if (maxSide > exportDim) {
            const exp = downscale(exportDim, 0.94);
            el._exportPhotoSrc = exp.out;
          } else {
            el._exportPhotoSrc = dataUrl;
          }
          const proxy = downscale(editDim, 0.84);
          el.photoSrc = proxy.out;
          if (window.__KP_ENGINE) {
            window.__KP_ENGINE.refreshAllUI();
            window.__KP_ENGINE.showToast(\`✅ Smooth \${proxy.nw}×\${proxy.nh} edit proxy ready (full quality on export)\`);
          }
        } catch (err) {
          console.warn('BG photo optimize skipped:', err);
        } finally {
          _kpBgOptCount = Math.max(0, _kpBgOptCount - 1);
          if (_kpBgOptCount === 0) kpSetOptPill(null);
        }
      }, 30);
    };
    img.src = dataUrl;
  }, 40);
};

window.__KP_OPTIMIZE_VIDEO_BG = function(el, vKey, origVideoEl, entry, file) {
  const prof = window.__KP_DEVICE_PROFILE || { maxVideoH: 1080 };
  const maxH = prof.maxVideoH || 1080;
  const vw = origVideoEl.videoWidth || 0;
  const vh = origVideoEl.videoHeight || 0;
  const dur = entry.duration || origVideoEl.duration || 0;
  if (!vw || !vh || Math.min(vw, vh) <= maxH || dur <= 0.1 || dur > 180) return;

  if (typeof VideoEncoder === 'undefined' || typeof VideoFrame === 'undefined' || typeof window.Mp4Muxer === 'undefined') return;
  _kpBgOptCount++;
  const scale = maxH / Math.min(vw, vh);
  const tw = Math.max(128, Math.round((vw * scale) / 2) * 2);
  const th = Math.max(128, Math.round((vh * scale) / 2) * 2);
  const proxyFps = 24;
  kpSetOptPill(\`Optimizing 4K video → \${tw}×\${th} (0%)\`);

  (async () => {
    const decVid = document.createElement('video');
    const decUrl = URL.createObjectURL(file);
    decVid.src = decUrl;
    decVid.muted = true;
    decVid.playsInline = true;
    decVid.preload = 'auto';
    const c = document.createElement('canvas');
    c.width = tw; c.height = th;
    const ctx = c.getContext('2d', { alpha: false });
    try {
      await new Promise((res, rej) => {
        decVid.onloadeddata = res;
        decVid.onerror = rej;
        setTimeout(res, 4000);
      });
      const cfg = {
        codec: 'avc1.42002a', width: tw, height: th,
        bitrate: maxH <= 720 ? 3500000 : 6500000,
        framerate: proxyFps, latencyMode: 'quality', hardwareAcceleration: 'prefer-hardware'
      };
      const sup = await VideoEncoder.isConfigSupported(cfg);
      if (!sup || !sup.supported) return;

      const target = new window.Mp4Muxer.ArrayBufferTarget();
      const muxer = new window.Mp4Muxer.Muxer({
        target, video: { codec: 'avc', width: tw, height: th }, fastStart: 'in-memory'
      });
      const enc = new VideoEncoder({
        output: (chunk, meta) => muxer.addVideoChunk(chunk, meta),
        error: () => {}
      });
      enc.configure(sup.config || cfg);

      const totalFrames = Math.max(1, Math.round(dur * proxyFps));
      const frameDurUs = Math.round(1_000_000 / proxyFps);
      for (let i = 0; i < totalFrames; i++) {
        const t = Math.min(dur - 0.02, i / proxyFps);
        await new Promise((resolve) => {
          let done = false;
          const fin = () => { if (!done) { done = true; decVid.onseeked = null; resolve(); } };
          decVid.onseeked = fin;
          try { decVid.currentTime = t; } catch (_) { fin(); }
          setTimeout(fin, 400);
        });
        ctx.drawImage(decVid, 0, 0, tw, th);
        const vf = new VideoFrame(c, { timestamp: i * frameDurUs, duration: frameDurUs });
        enc.encode(vf, { keyFrame: i % (proxyFps * 2) === 0 });
        vf.close();
        if (enc.encodeQueueSize > 2) {
          await new Promise(r => setTimeout(r, 14));
        } else {
          await new Promise(r => setTimeout(r, 8));
        }
        if (i % 6 === 0 || i === totalFrames - 1) {
          const pct = Math.min(99, Math.round(((i + 1) / totalFrames) * 100));
          kpSetOptPill(\`Optimizing 4K video → \${tw}×\${th} (\${pct}%)\`);
        }
      }
      await enc.flush();
      enc.close();
      muxer.finalize();
      const optBlob = new Blob([target.buffer], { type: 'video/mp4' });
      const optUrl = URL.createObjectURL(optBlob);
      if (window.__KP_ENGINE && window.__KP_ENGINE.swapOptimizedVideo) {
        window.__KP_ENGINE.swapOptimizedVideo(vKey, optBlob, optUrl, file.name, file);
        window.__KP_ENGINE.showToast(\`✅ Smooth \${tw}×\${th} video proxy ready (best quality on export)\`);
      }
    } catch (err) {
      console.warn('BG video optimize skipped:', err);
    } finally {
      try { c.width = 0; c.height = 0; } catch (_) {}
      try { URL.revokeObjectURL(decUrl); } catch (_) {}
      _kpBgOptCount = Math.max(0, _kpBgOptCount - 1);
      if (_kpBgOptCount === 0) kpSetOptPill(null);
    }
  })();
};


/* === KINEPLOT REAL-TIME EXPORT RISK ANALYZER & SMART SAFE SUGGESTIONS === */
let _kpLastRiskReport = null;
let _kpAllowRiskyOnce = false;

function kpAnalyzeExportRisk() {
  const card = document.getElementById('kpExportRiskCard');
  if (!card) return null;
  const eng = window.__KP_ENGINE;
  const st = eng ? eng.getState() : null;
  const prof = window.__KP_DEVICE_PROFILE || {
    tier: 'mid', totalRamMB: 4096, availRamMB: 1600, maxExportRes: 1080,
    maxFps: 30, maxBitrate: 18000000, allowTurbo: false,
    safeMaxFileMB: 160, warnFileMB: 100, safeMaxDurationSec: 240
  };

  const res = parseInt(document.getElementById('exportRes')?.value || '1080', 10);
  const fps = parseInt(document.getElementById('exportFps')?.value || '30', 10);
  const bitrate = parseInt(document.getElementById('exportBitrate')?.value || '10000000', 10);
  const thermal = document.getElementById('exportThermalMode')?.value || 'balanced';
  const rangeMode = document.getElementById('exportRangeMode')?.value || 'full';
  const totalDur = st ? (st.duration || 12) : 12;
  let durSec = totalDur;
  if (rangeMode === 'section') {
    const inS = Math.max(0, parseFloat(document.getElementById('exportInSec')?.value || '0') || 0);
    const outS = Math.min(totalDur, parseFloat(document.getElementById('exportOutSec')?.value || String(totalDur)) || totalDur);
    durSec = Math.max(0.5, outS - inS);
  }

  const audioMode = document.getElementById('exportAudioMode')?.value || 'sfx';
  const audioBps = audioMode === 'silent' ? 0 : 192000;
  const calcMB = (br, sec) => +(((sec * (br + audioBps)) / 8) / (1024 * 1024)).toFixed(1);
  const estMB = calcMB(bitrate, durSec);

  const _hasDiskStream = Boolean(window.KinePlotAndroid && window.KinePlotAndroid.supportsDiskStream && window.KinePlotAndroid.supportsDiskStream());
  const safeMaxMB = _hasDiskStream ? 2048 : (prof.safeMaxFileMB || 160);
  const warnMB = prof.warnFileMB || Math.round(safeMaxMB * 0.62);
  const safeDur = prof.safeMaxDurationSec || 240;
  const vidCount = st ? st.elements.filter(e => e.type === 'video' && e.visible !== false).length : 0;

  const issues = [];
  let level = 'safe';

  if (estMB >= safeMaxMB) {
    level = 'danger';
    issues.push(\`Estimated file size (~\${estMB} MB) exceeds your phone's safe \${safeMaxMB} MB memory budget — high risk of freeze, overheating, or crash.\`);
  } else if (estMB >= warnMB) {
    level = 'warn';
    issues.push(\`Large file (~\${estMB} MB, safe limit \${safeMaxMB} MB) may cause phone heating or slower export.\`);
  }

  if (durSec > safeDur) {
    if (level === 'safe') level = 'warn';
    issues.push(\`Long export (\${Math.round(durSec)}s > \${safeDur}s safe continuous run) can trigger thermal throttling.\`);
  }
  if (res >= 2160 && durSec > 90) {
    level = 'danger';
    issues.push('Long 4K export on mobile can overheat and stall the hardware encoder.');
  } else if (res >= 1440 && durSec > 180 && prof.tier !== 'flagship') {
    level = 'danger';
    issues.push('Long 2K export on this device risks memory pressure and lag.');
  }
  if (fps >= 60 && durSec > 90 && level === 'safe') {
    level = 'warn';
    issues.push('60 fps doubles GPU heat on exports longer than 90 seconds.');
  }
  if (vidCount >= 3 && thermal === 'turbo') {
    if (level === 'safe') level = 'warn';
    issues.push(\`\${vidCount} video layers in Turbo mode may heat up your phone.\`);
  }

  const rec = { res, fps, bitrate, thermal, suggestSectionSec: 0 };
  if (level !== 'safe') {
    rec.thermal = 'cool';
    if (rec.fps > 30) rec.fps = 30;
    if (calcMB(rec.bitrate, durSec) > warnMB || durSec > safeDur) {
      if (rec.fps > 24 && (durSec > safeDur || calcMB(rec.bitrate, durSec) > safeMaxMB)) rec.fps = 24;
      const brLadder = [30000000, 18000000, 10000000, 5000000].filter(b => b <= (prof.maxBitrate || 18000000));
      for (const b of brLadder) {
        if (b <= rec.bitrate) {
          rec.bitrate = b;
          if (calcMB(rec.bitrate, durSec) <= warnMB) break;
        }
      }
    }
    if (calcMB(rec.bitrate, durSec) > safeMaxMB || (rec.res >= 2160 && durSec > 90) || (rec.res >= 1440 && durSec > 180)) {
      if (rec.res >= 2160) rec.res = 1080;
      else if (rec.res >= 1440) rec.res = 1080;
      else if (rec.res >= 1080 && calcMB(rec.bitrate, durSec) > safeMaxMB) rec.res = 720;
    }
    const recMB = calcMB(rec.bitrate, durSec);
    if (recMB > safeMaxMB) {
      rec.suggestSectionSec = Math.max(30, Math.floor((safeMaxMB * 0.8 * 1024 * 1024 * 8) / (rec.bitrate + audioBps)));
    }
    rec.estMB = recMB;
  } else {
    rec.estMB = estMB;
  }

  _kpLastRiskReport = { level, estMB, safeMaxMB, warnMB, durSec, issues, rec };

  card.className = 'kp-risk-card' + (level === 'danger' ? ' danger' : (level === 'warn' ? ' warn' : ''));
  if (level === 'safe') {
    card.innerHTML = '';
    card.style.display = 'none';
  } else {
    card.style.display = 'block';
    const icon = level === 'danger' ? '🔴 High Crash / Heat Risk' : '🟡 Heat / Lag Caution';
    const changes = [];
    if (rec.res !== res) changes.push(\`\${rec.res >= 2160 ? '4K' : rec.res + 'p'}\`);
    if (rec.fps !== fps) changes.push(\`\${rec.fps} fps\`);
    if (rec.bitrate !== bitrate) changes.push(\`\${Math.round(rec.bitrate / 1e6)}M Bitrate\`);
    if (rec.thermal !== thermal) changes.push('Cool Mode');
    const secTip = rec.suggestSectionSec ? \` • Export in ~\${Math.round(rec.suggestSectionSec / 60 * 10) / 10} min sections (Range: Section)\` : '';
    const recLine = changes.length
      ? \`Recommended: <b>\${changes.join(' • ')}</b> → ~\${rec.estMB} MB\${secTip}\`
      : \`Recommended: <b>Cool Mode\${secTip || ' • keep phone cool'}</b>\`;
    card.innerHTML = \`
      <div class="kp-risk-head"><span>\${icon}</span><span>~\${estMB} MB / \${safeMaxMB} MB</span></div>
      <div>\${issues[0]}</div>
      <div class="kp-risk-rec">\${recLine}</div>
      <div class="kp-risk-actions">
        <button type="button" class="kp-risk-apply" onclick="kpApplyRecommendedSafeSettings()">✨ Apply Safe Settings</button>
        \${level === 'danger' ? '<button type="button" class="kp-risk-anyway" onclick="kpProceedRiskyExport()">Export Anyway</button>' : ''}
      </div>\`;
  }
  return _kpLastRiskReport;
}

window.kpAnalyzeExportRisk = kpAnalyzeExportRisk;

window.kpApplyRecommendedSafeSettings = function() {
  if (!_kpLastRiskReport || !_kpLastRiskReport.rec) return;
  const r = _kpLastRiskReport.rec;
  kpPickSelect('exportRes', String(r.res));
  kpPickSelect('exportFps', String(r.fps));
  kpPickSelect('exportBitrate', String(r.bitrate));
  kpPickSelect('exportThermalMode', r.thermal);
  if (r.suggestSectionSec > 0) {
    kpPickSelect('exportRangeMode', 'section');
    const inEl = document.getElementById('exportInSec');
    const outEl = document.getElementById('exportOutSec');
    if (inEl) inEl.value = '0';
    if (outEl) {
      outEl.value = String(r.suggestSectionSec);
      outEl.dispatchEvent(new Event('change', { bubbles: true }));
    }
  }
  kpAnalyzeExportRisk();
  if (window.__KP_ENGINE && window.__KP_ENGINE.showToast) {
    window.__KP_ENGINE.showToast(\`✅ Applied safe settings (~\${r.estMB} MB)\`);
  }
};

window.kpProceedRiskyExport = function() {
  _kpAllowRiskyOnce = true;
  document.getElementById('startRenderBtn')?.click();
};

window.addEventListener('kineplot-engine-ready', () => {
  const openBtn = document.getElementById('openExportBtn');
  if (openBtn) openBtn.addEventListener('click', () => setTimeout(kpAnalyzeExportRisk, 40));
  ['exportRes', 'exportFps', 'exportBitrate', 'exportThermalMode', 'exportAudioMode', 'exportRangeMode', 'exportInSec', 'exportOutSec'].forEach(id => {
    const el = document.getElementById(id);
    if (el) {
      el.addEventListener('change', () => setTimeout(kpAnalyzeExportRisk, 20));
      el.addEventListener('input', () => setTimeout(kpAnalyzeExportRisk, 20));
    }
  });
  const startBtn = document.getElementById('startRenderBtn');
  if (startBtn) {
    startBtn.addEventListener('click', (ev) => {
      if (_kpAllowRiskyOnce) { _kpAllowRiskyOnce = false; return; }
      const rep = kpAnalyzeExportRisk();
      if (rep && rep.level === 'danger') {
        ev.preventDefault();
        ev.stopImmediatePropagation();
        document.getElementById('kpExportRiskCard')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
        if (window.__KP_ENGINE && window.__KP_ENGINE.showToast) {
          window.__KP_ENGINE.showToast('⚠️ High crash/heat risk — tap Apply Safe Settings or Export Anyway');
        }
      }
    }, true);
  }
});


/* === QUICK-EDIT SWIPE-DOWN DISMISS === */
window.addEventListener('kineplot-engine-ready', () => {
  const qe = document.getElementById('quickEditMenu') || document.querySelector('.qe-panel');
  if (!qe) return;
  // Swipe down from top of Quick Edit when scrolled to top -> smoothly dismiss
  let qeY0 = null;
  qe.addEventListener('touchstart', (e) => {
    if (e.touches.length === 1 && qe.scrollTop <= 2 && !(e.target && e.target.type === 'range')) {
      qeY0 = e.touches[0].clientY;
    } else { qeY0 = null; }
  }, { passive: true });
  qe.addEventListener('touchend', (e) => {
    if (qeY0 == null) return;
    const dy = (e.changedTouches[0]?.clientY ?? qeY0) - qeY0;
    qeY0 = null;
    if (dy > 72 && window.__KP_ENGINE && window.__KP_ENGINE.closeQuickEditMenu) {
      window.__KP_ENGINE.closeQuickEditMenu();
    }
  }, { passive: true });
});

</script>

<!-- REAL LATEST DETECTIVE BOARD STUDIO PRO 3D V4 ENGINE -->
<script>
${engineJs}
</script>
</body>
</html>`;

fs.writeFileSync(OUT_HTML, mobileHtml, 'utf8');
console.log('Built Pro Split-Deck KinePlot Mobile Studio (3D V4 Engine):', OUT_HTML, `(${Math.round(mobileHtml.length / 1024)} KB)`);
