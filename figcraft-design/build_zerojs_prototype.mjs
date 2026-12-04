import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire('C:/Users/chand/Desktop/clausd/opencode-studio/tools/');
const { chromium } = require('playwright-core');

const WORK_DIR = path.resolve('C:/Users/chand/Desktop/clausd/studios/kineplot-studio-git/figcraft-design');
const SCREENS_DIR = path.join(WORK_DIR, 'stitch_screens');
const OUT_HTML = path.join(WORK_DIR, 'KinePlot-Instant-Prototype.html');

const manifest = JSON.parse(fs.readFileSync(path.join(SCREENS_DIR, 'manifest.json'), 'utf8'));

// Proper CSS selector scoper that handles @media, @keyframes, comma-separated selectors, :root, html, body, [data-theme="light"]
function scopeCssString(css, scopeSel, lightScopeSel) {
  let out = '';
  let i = 0;
  const n = css.length;

  function skipComment() {
    if (css[i] === '/' && css[i + 1] === '*') {
      const end = css.indexOf('*/', i + 2);
      i = end === -1 ? n : end + 2;
      return true;
    }
    return false;
  }

  function readBlock() {
    let depth = 1;
    let start = i;
    while (i < n && depth > 0) {
      if (skipComment()) continue;
      if (css[i] === '{') depth++;
      else if (css[i] === '}') depth--;
      i++;
    }
    return css.slice(start, i - 1);
  }

  function transformSelectorList(selStr) {
    return selStr
      .split(',')
      .map(s => s.trim())
      .filter(Boolean)
      .map(s => {
        // Rewrite :root, html, body, [data-theme="light"] cleanly
        if (s === ':root' || s === 'html' || s === 'body' || s === 'html, body') return scopeSel;
        if (s === '[data-theme="light"]' || s === 'html[data-theme="light"]') return lightScopeSel || `${scopeSel}.theme-light`;
        if (s.startsWith('[data-theme="light"]')) {
          return (lightScopeSel || `${scopeSel}.theme-light`) + s.slice('[data-theme="light"]'.length);
        }
        if (s.startsWith('body.')) {
          return `${scopeSel}${s.slice(4)}`;
        }
        if (s.startsWith('body ')) {
          return `${scopeSel} ${s.slice(5)}`;
        }
        if (s.startsWith('html ')) {
          return `${scopeSel} ${s.slice(5)}`;
        }
        if (s.startsWith('*')) {
          return `${scopeSel} ${s}`;
        }
        if (s.startsWith('::-webkit-scrollbar')) {
          return `${scopeSel} ${s}`;
        }
        return `${scopeSel} ${s}`;
      })
      .join(', ');
  }

  while (i < n) {
    if (skipComment()) continue;
    if (/\s/.test(css[i])) { out += css[i++]; continue; }

    if (css[i] === '@') {
      let atStart = i;
      while (i < n && css[i] !== '{' && css[i] !== ';') i++;
      if (css[i] === ';') {
        out += css.slice(atStart, ++i);
      } else if (css[i] === '{') {
        const header = css.slice(atStart, i).trim();
        i++;
        const inner = readBlock();
        if (/^@media\b|^@supports\b/i.test(header)) {
          out += `${header} {\n${scopeCssString(inner, scopeSel, lightScopeSel)}\n}\n`;
        } else {
          // @keyframes, @font-face, etc. — preserve verbatim!
          out += `${header} {${inner}}\n`;
        }
      }
      continue;
    }

    let selStart = i;
    while (i < n && css[i] !== '{' && css[i] !== '}') i++;
    if (css[i] === '{') {
      const selStr = css.slice(selStart, i).trim();
      i++;
      const body = readBlock();
      if (selStr) {
        out += `${transformSelectorList(selStr)} {${body}}\n`;
      }
    } else {
      i++;
    }
  }
  return out;
}

// Use Playwright headless DOM parser to cleanly transform every screen's HTML:
// 1. Deduplicate all data:image/* into CSS classes .kimg-N (so ZERO JS is needed AND zero duplicate bytes!)
// 2. Rewrite clickable buttons/cards/tabs into <label for="kp-s-TARGET"> preserving exact classes, styles, icons & layout!
// 3. Rewrite duplicate IDs to data-kp-id so all 22 screens coexist cleanly in one single HTML document!
const browser = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const page = await browser.newPage();

let hubRawCss = '';
let studioRawCss = '';
const imgPool = [];
const imgMap = new Map();
const processedScreens = [];

for (const item of manifest) {
  const rawHtml = fs.readFileSync(item.htmlPath, 'utf8');
  const isStudio = !/^0[1-9]|^10_/.test(item.id);
  const themeM = rawHtml.match(/data-theme="([^"]+)"/);
  const theme = themeM ? themeM[1] : 'dark';
  const styleM = rawHtml.match(/<style>([\s\S]*?)<\/style>/);
  const css = styleM ? styleM[1] : '';
  if (!isStudio && !hubRawCss) hubRawCss = css;
  if (isStudio && !studioRawCss) studioRawCss = css;

  // Compress & transform DOM inside headless browser
  await page.setContent(rawHtml, { waitUntil: 'load' });
  const transformed = await page.evaluate(({ screenId, isStudio, theme }) => {
    const bodyClass = document.body.className || '';
    const imgs = [];

    // Recompress large data:image URLs at crisp display size JPEG q=0.76 so total HTML stays super fast in Stitch!
    function shrinkDataImg(imgEl) {
      const src = imgEl.getAttribute('src') || '';
      if (!src.startsWith('data:image/')) return src;
      const w = imgEl.naturalWidth || 300;
      const h = imgEl.naturalHeight || 200;
      const maxDim = 480;
      const scale = Math.min(1, maxDim / Math.max(w, h));
      const tw = Math.max(1, Math.round(w * scale));
      const th = Math.max(1, Math.round(h * scale));
      try {
        const c = document.createElement('canvas');
        c.width = tw; c.height = th;
        const ctx = c.getContext('2d');
        ctx.drawImage(imgEl, 0, 0, tw, th);
        return c.toDataURL('image/jpeg', 0.78);
      } catch {
        return src;
      }
    }

    // Replace <img> data-URLs with clean styled <div data-kimg-idx="N"> so CSS background-image deduplicates them!
    document.querySelectorAll('img').forEach(img => {
      const src = img.getAttribute('src') || '';
      if (!src.startsWith('data:image/')) return;
      const compact = shrinkDataImg(img);
      const idx = imgs.push(compact) - 1;
      const div = document.createElement('div');
      div.className = (img.className || '') + ' kp-dimg';
      div.setAttribute('data-kimg-local', String(idx));
      if (img.id) div.setAttribute('data-orig-id', img.id);
      const st = img.getAttribute('style') || '';
      div.setAttribute('style', `${st};background-size:cover;background-position:center;background-repeat:no-repeat;`);
      img.replaceWith(div);
    });

    // Helper: turn any element into a <label for="kp-s-TARGET"> keeping 100% of its classes, styles, attributes & children!
    function linkTo(el, targetId) {
      if (!el || !el.parentNode || el.dataset.kpLinked) return;
      // Don't wrap/replace elements that already contain a linked label
      if (el.querySelector('[data-kp-linked="1"]')) return;
      const lbl = document.createElement('label');
      lbl.setAttribute('for', 'kp-s-' + targetId);
      lbl.setAttribute('data-kp-linked', '1');
      for (const attr of Array.from(el.attributes)) {
        if (['onclick', 'onchange', 'oninput', 'type', 'disabled', 'id'].includes(attr.name.toLowerCase())) continue;
        lbl.setAttribute(attr.name, attr.value);
      }
      if (el.id) lbl.setAttribute('data-kp-id', el.id);
      lbl.classList.add('kp-link');
      while (el.firstChild) lbl.appendChild(el.firstChild);
      el.replaceWith(lbl);
    }

    // Strip all inline event attributes
    document.querySelectorAll('*').forEach(el => {
      for (const attr of Array.from(el.attributes)) {
        if (attr.name.toLowerCase().startsWith('on')) el.removeAttribute(attr.name);
      }
    });

    // WIRE EVERY INTERACTIVE ELEMENT TO ITS EXACT TARGET SCREEN (PURE HTML <label for="kp-s-...">!)
    if (screenId === '01_onboarding') {
      const card = document.querySelector('#kpOnboardOverlay, .ob-card') || document.body.firstElementChild;
      linkTo(card, '02_home_dark');
    } else if (!isStudio) {
      // Bottom nav dock + topbar + buttons + cards
      const navBtns = Array.from(document.querySelectorAll('button, a, .nav-item, .qa, .qa-btn, .tpl-card, .recent-card, .proj-item, .proj-row, .sheet-close, .close-btn, .sw'));
      for (const el of navBtns) {
        if (!el.isConnected) continue;
        const txt = (el.textContent || '').trim().toLowerCase();
        const id = (el.id || '').toLowerCase();
        const aria = (el.getAttribute('aria-label') || el.getAttribute('title') || '').toLowerCase();
        const tab = el.getAttribute('data-tab') || '';
        const combined = `${txt} ${aria} ${id}`;

        if (tab === 'home' || txt === 'home') { linkTo(el, theme === 'light' ? '03_home_light' : '02_home_dark'); continue; }
        if (tab === 'templates' || txt === 'templates' || txt.startsWith('all 12')) { linkTo(el, '04_templates'); continue; }
        if (tab === 'projects' || txt === 'projects' || txt === 'see all') { linkTo(el, '05_projects_boards'); continue; }
        if (tab === 'settings' || txt === 'settings') { linkTo(el, '07_settings'); continue; }
        if (txt === 'my boards') { linkTo(el, '05_projects_boards'); continue; }
        if (txt === 'exports') { linkTo(el, '06_projects_exports'); continue; }
        if (txt === '×' || txt === '✕' || txt === 'done' || txt === 'cancel' || el.classList.contains('sheet-close')) {
          linkTo(el, '02_home_dark'); continue;
        }
        if (combined.includes('create & open') || combined.includes('use this template') || combined.includes('open studio')) {
          linkTo(el, '11_studio_timeline'); continue;
        }
        if (combined.includes('new project') || txt === '+' || el.classList.contains('fab') || el.classList.contains('dock-fab') || el.classList.contains('nav-fab')) {
          linkTo(el, '08_sheet_new_project'); continue;
        }
        if (txt === 'guide' || combined.includes('how kineplot')) {
          linkTo(el, '10_sheet_guide'); continue;
        }
        if (id === 'swdark' || combined.includes('theme')) {
          linkTo(el, screenId === '03_home_light' ? '02_home_dark' : '03_home_light'); continue;
        }
        if (txt === '3d cine' || txt === '9:16 reel') {
          linkTo(el, '11_studio_timeline'); continue;
        }
        if (el.classList.contains('tpl-card')) {
          linkTo(el, '09_sheet_template_preview'); continue;
        }
        if (el.classList.contains('recent-card') || el.classList.contains('proj-item') || el.classList.contains('proj-row')) {
          linkTo(el, '11_studio_timeline'); continue;
        }
      }
      // Topbar rightmost button = Dark/Light Theme switch!
      const topBtns = Array.from(document.querySelectorAll('#topbar button, .topbar button'));
      if (topBtns.length >= 2) {
        linkTo(topBtns[topBtns.length - 1], screenId === '03_home_light' ? '02_home_dark' : '03_home_light');
      }
    } else {
      // STUDIO SCREENS
      // Back to Home
      const backBtn = document.querySelector('.tb-left .tb-icon, button[title*="Home"]');
      if (backBtn) linkTo(backBtn, '02_home_dark');

      // Export CTA
      const expBtn = document.querySelector('#openExportBtn, .export-cta');
      if (expBtn) linkTo(expBtn, '19_modal_export');

      // 6-Tab Bottom Studio Dock
      const dockMap = {
        add: '13_deck_add',
        edit: screenId === '14_deck_edit_picker' ? '14b_deck_edit_inspector' : '14_deck_edit_picker',
        board: '15_deck_board',
        camera: '16_deck_camera',
        layers: '17_deck_layers',
        project: '18_deck_project',
      };
      document.querySelectorAll('[data-kp-tray], .tool-btn').forEach(btn => {
        const tray = btn.getAttribute('data-kp-tray') || '';
        const target = dockMap[tray];
        if (target) linkTo(btn, screenId === target ? '11_studio_timeline' : target);
      });

      // Cam Quick -> Quick Camera Sheet
      const camQ = document.querySelector('#kpPinchModeBtn');
      if (camQ) linkTo(camQ, '20_sheet_quick_cam');

      // Timeline bars -> 3D Scrub Dial
      document.querySelectorAll('.tl-bar').forEach(bar => {
        linkTo(bar, screenId === '12_studio_selected_dial' ? '11_studio_timeline' : '12_studio_selected_dial');
      });

      // Close deck / Timeline pill
      document.querySelectorAll('.kp-deck-tl-btn, .kp-deck-icon-btn[title*="Close"], .kp-deck-grab').forEach(el => {
        linkTo(el, '11_studio_timeline');
      });

      // Element Picker chips -> Element Inspector
      if (screenId === '14_deck_edit_picker') {
        document.querySelectorAll('#inspectorBody button, #kpQuickInspectChips button').forEach(el => {
          linkTo(el, '14b_deck_edit_inspector');
        });
      }
      // Add Assets tiles -> Element Inspector
      if (screenId === '13_deck_add') {
        document.querySelectorAll('.palette-item').forEach(el => {
          linkTo(el, '14b_deck_edit_inspector');
        });
      }
      // Remaining studio buttons (Cancel/Close/Render/Dial/Inspect/Expand)
      document.querySelectorAll('button').forEach(btn => {
        if (!btn.isConnected || btn.dataset.kpLinked) return;
        const txt = (btn.textContent || '').trim().toLowerCase();
        if (txt === '×' || txt === '✕' || txt === 'cancel') linkTo(btn, '11_studio_timeline');
        else if (txt.includes('render & save')) linkTo(btn, '06_projects_exports');
        else if (txt === 'dial') linkTo(btn, '12_studio_selected_dial');
        else if (txt === 'inspect') linkTo(btn, '14b_deck_edit_inspector');
        else if (txt === '⤢' || txt === '⇕') linkTo(btn, screenId === '21_studio_landscape' ? '11_studio_timeline' : '21_studio_landscape');
      });
    }

    // Remove all remaining duplicate IDs so 22 screens never clash on IDs in the same document!
    // Preserve important style-targeted IDs as class names (.id-xxx) handled via CSS rewrite below.
    document.querySelectorAll('[id]').forEach(el => {
      const oldId = el.getAttribute('id');
      el.classList.add('kpid-' + oldId);
      el.removeAttribute('id');
    });

    return { bodyClass, html: document.body.innerHTML, imgs };
  }, { screenId: item.id, isStudio, theme });

  // Deduplicate images into global imgPool and assign .kimg-N classes
  let finalHtml = transformed.html;
  finalHtml = finalHtml.replace(/data-kimg-local="(\d+)"/g, (_, localIdx) => {
    const dataUrl = transformed.imgs[Number(localIdx)];
    let gIdx = imgMap.get(dataUrl);
    if (gIdx === undefined) {
      gIdx = imgPool.length;
      imgMap.set(dataUrl, gIdx);
      imgPool.push(dataUrl);
    }
    return `data-kimg="${gIdx}"`;
  });
  // Add class kimg-N directly onto those divs
  finalHtml = finalHtml.replace(/class="([^"]*kp-dimg[^"]*)"\s+data-kimg="(\d+)"/g, 'class="$1 kimg-$2"');

  processedScreens.push({
    ...item,
    isStudio,
    theme,
    bodyClass: transformed.bodyClass,
    bodyHtml: finalHtml,
  });
}

await browser.close();

// Rewrite `#someId` selectors in CSS into `.kpid-someId` so every ID-based CSS rule works across all 22 screens without duplicate IDs!
function rewriteCssIds(css) {
  // Replace #ident when NOT inside a color value (i.e., before `{`, `,`, ` `, `.`, `:`, `>`, `+`, `~`, `[`)
  // Safer: only rewrite #ident inside selector portion before `{`!
  return css.replace(/(^|[}\s,>~+])#([A-Za-z_][A-Za-z0-9_-]*)(?=[\s,.:{>~+\[])/g, (m, pre, id) => {
    // Exclude hex colors just in case (colors follow `:` or spaces after `:`, never start a selector)
    if (/^[0-9a-fA-F]{3,8}$/.test(id) && pre === ' ') return m;
    return `${pre}.kpid-${id}`;
  });
}

// Actually let's rewrite `#id` ONLY inside selector lists inside our scoper!
function scopeAndRewriteCss(css, scopeSel, lightScopeSel) {
  let out = '';
  let i = 0;
  const n = css.length;
  function skipComment() {
    if (css[i] === '/' && css[i + 1] === '*') {
      const end = css.indexOf('*/', i + 2);
      i = end === -1 ? n : end + 2;
      return true;
    }
    return false;
  }
  function readBlock() {
    let depth = 1, start = i;
    while (i < n && depth > 0) {
      if (skipComment()) continue;
      if (css[i] === '{') depth++;
      else if (css[i] === '}') depth--;
      i++;
    }
    return css.slice(start, i - 1);
  }
  function transformSelList(selStr) {
    return selStr.split(',').map(s => s.trim()).filter(Boolean).map(s => {
      // Rewrite all #id selectors inside this selector to .kpid-id!
      s = s.replace(/#([A-Za-z_][A-Za-z0-9_-]*)/g, '.kpid-$1');
      if (s === ':root' || s === 'html' || s === 'body') return scopeSel;
      if (s === '[data-theme="light"]' || s === 'html[data-theme="light"]') return lightScopeSel || `${scopeSel}.theme-light`;
      if (s.startsWith('[data-theme="light"]')) return (lightScopeSel || `${scopeSel}.theme-light`) + s.slice('[data-theme="light"]'.length);
      if (s.startsWith('body.')) return `${scopeSel}${s.slice(4)}`;
      if (s.startsWith('body ')) return `${scopeSel} ${s.slice(5)}`;
      if (s.startsWith('html ')) return `${scopeSel} ${s.slice(5)}`;
      if (s.startsWith('*')) return `${scopeSel} ${s}`;
      if (s.startsWith('::-webkit-scrollbar')) return `${scopeSel} ${s}`;
      return `${scopeSel} ${s}`;
    }).join(', ');
  }
  while (i < n) {
    if (skipComment()) continue;
    if (/\s/.test(css[i])) { out += css[i++]; continue; }
    if (css[i] === '@') {
      let atStart = i;
      while (i < n && css[i] !== '{' && css[i] !== ';') i++;
      if (css[i] === ';') out += css.slice(atStart, ++i);
      else if (css[i] === '{') {
        const header = css.slice(atStart, i).trim();
        i++;
        const inner = readBlock();
        if (/^@media\b|^@supports\b/i.test(header)) out += `${header} {\n${scopeAndRewriteCss(inner, scopeSel, lightScopeSel)}\n}\n`;
        else out += `${header} {${inner}}\n`;
      }
      continue;
    }
    let selStart = i;
    while (i < n && css[i] !== '{' && css[i] !== '}') i++;
    if (css[i] === '{') {
      const selStr = css.slice(selStart, i).trim();
      i++;
      const body = readBlock();
      if (selStr) out += `${transformSelList(selStr)} {${body}}\n`;
    } else i++;
  }
  return out;
}

const scopedHubCss = scopeAndRewriteCss(hubRawCss, '.env-hub', '.env-hub.theme-light');
const scopedStudioCss = scopeAndRewriteCss(studioRawCss, '.env-studio', '.env-studio.theme-light');

// Deduplicated CSS background-image dictionary (zero JS needed!)
const imgCss = imgPool.map((url, idx) => `.kimg-${idx}{background-image:url("${url}");}`).join('\n');

// Pure-CSS screen switcher rules for all 22 screens!
const radioInputs = processedScreens.map(s =>
  `<input class="kp-r" type="radio" name="kp-nav" id="kp-s-${s.id}"${s.id === '02_home_dark' ? ' checked' : ''} />`
).join('\n');

const radioRules = processedScreens.map(s => `
#kp-s-${s.id}:checked ~ .proto-stage .proto-scr-${s.id} {
  opacity: 1; transform: translate3d(0, 0, 0) scale(1); pointer-events: auto; z-index: 30;
}
#kp-s-${s.id}:checked ~ .proto-stage .kp-dchip-${s.id} {
  border-color: #E5383B; background: rgba(229, 56, 59, 0.22); color: #fff;
}
#kp-s-${s.id}:checked ~ .proto-stage .kp-pill-lbl-${s.id} { display: inline; }
${s.isStudio ? `#kp-s-${s.id}:checked ~ .proto-stage .proto-hud-pill { top: 84px; left: auto; right: 8px; transform: none; }` : ''}
${s.id === '21_studio_landscape' ? `#kp-s-21_studio_landscape:checked ~ .proto-stage .proto-phone { width: min(868px, calc(100vw - 20px)); height: min(410px, calc(100vh - 20px)); }` : ''}
`).join('\n');

// Build each screen pane with native transition archetype
const screenPanes = processedScreens.map(s => {
  const animType =
    ['08_sheet_new_project', '09_sheet_template_preview', '10_sheet_guide', '19_modal_export', '20_sheet_quick_cam'].includes(s.id)
      ? 'anim-sheet'
      : ['13_deck_add', '14_deck_edit_picker', '14b_deck_edit_inspector', '15_deck_board', '16_deck_camera', '17_deck_layers', '18_deck_project'].includes(s.id)
      ? 'anim-deck'
      : ['11_studio_timeline', '12_studio_selected_dial', '21_studio_landscape'].includes(s.id)
      ? 'anim-push'
      : 'anim-fade';
  const envCls = s.isStudio ? 'env-studio' : (s.theme === 'light' ? 'env-hub theme-light' : 'env-hub');
  return `<div class="proto-scr proto-scr-${s.id} ${animType} ${envCls} ${s.bodyClass}" data-theme="${s.theme}">${s.bodyHtml}</div>`;
}).join('\n');

// Build pure-CSS drawer screen chips + live label spans
const groups = [...new Set(processedScreens.map(s => s.group))];
const drawerChipsHtml = groups.map(g => {
  const chips = processedScreens.filter(s => s.group === g).map(s =>
    `<label for="kp-s-${s.id}" class="proto-chip kp-dchip-${s.id}" onclick="document.getElementById('kp-drawer-cb').checked=false">${s.label}</label>`
  ).join('');
  return `<div><div class="proto-grp-lbl">${g}</div><div class="proto-chip-grid">${chips}</div></div>`;
}).join('');

const pillLabelsHtml = processedScreens.map(s =>
  `<span class="kp-pill-lbl kp-pill-lbl-${s.id}">${s.label.replace(/^\d+[a-z]?\s*·\s*/, '')}</span>`
).join('');

const finalHtml = `<!DOCTYPE html>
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
  background: #07080B; color: #F5F6F8;
  font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
  overflow: hidden; -webkit-font-smoothing: antialiased;
}
.kp-r { position: fixed; left: -9999px; opacity: 0; pointer-events: none; }

/* Responsive mobile viewport (edge-to-edge inside Stitch 392x850 preview & real phones; realistic Android bezel on wide desktop!) */
.proto-stage {
  width: 100%; height: 100%;
  display: flex; align-items: center; justify-content: center; gap: 28px;
  background: radial-gradient(circle at 28% 14%, #171B26 0%, #050609 74%);
}
.proto-phone {
  position: relative; width: 392px; height: 850px;
  max-width: 100vw; max-height: 100vh;
  border-radius: 44px; padding: 9px;
  background: linear-gradient(155deg, #2D3240 0%, #11131A 48%, #222633 100%);
  box-shadow: 0 36px 96px rgba(0,0,0,0.72), 0 0 0 1px rgba(255,255,255,0.13) inset, 0 0 0 2px #050608;
  transition: width 0.38s cubic-bezier(0.22,1,0.36,1), height 0.38s cubic-bezier(0.22,1,0.36,1);
  flex-shrink: 0;
}
.proto-viewport {
  position: relative; width: 100%; height: 100%;
  border-radius: 35px; overflow: hidden; background: #07080B;
}
@media (max-width: 540px), (max-height: 890px) and (max-width: 900px) {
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

/* 60fps Pure-CSS Hardware-Accelerated Screen Transitions (Works even with JS 100% disabled!) */
.proto-scr {
  position: absolute; inset: 0; width: 100%; height: 100%;
  overflow: hidden; display: flex; flex-direction: column;
  opacity: 0; pointer-events: none; z-index: 1;
  will-change: transform, opacity;
  transition: transform 0.36s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.proto-scr.anim-fade  { transform: scale(0.988); }
.proto-scr.anim-push  { transform: translate3d(24%, 0, 0); }
.proto-scr.anim-sheet { transform: translate3d(0, 12%, 0) scale(0.985); }
.proto-scr.anim-deck  { transform: translate3d(0, 22px, 0); }

.kp-link { cursor: pointer !important; user-select: none; }
.kp-link:active { transform: scale(0.965); transition: transform 0.08s ease; }

/* Subtle Top Micro-Pill to open 22-Screen Flow Drawer (Zero JS!) */
.proto-hud-pill {
  position: absolute; top: 14px; left: 54%; transform: translateX(-50%);
  z-index: 900; display: flex; align-items: center; gap: 5px;
  background: rgba(11, 13, 19, 0.88); backdrop-filter: blur(10px);
  border: 1px solid rgba(76, 194, 255, 0.4); border-radius: 999px;
  padding: 3px 9px 3px 7px; font-size: 9px; font-weight: 700; color: #E2E8F0;
  box-shadow: 0 6px 20px rgba(0,0,0,0.55); cursor: pointer;
  transition: all 0.25s cubic-bezier(0.22, 1, 0.36, 1); user-select: none;
}
.proto-dot { width: 6px; height: 6px; border-radius: 50%; background: #22C55E; box-shadow: 0 0 8px #22C55E; }
.kp-pill-lbl { display: none; max-width: 118px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-family: 'JetBrains Mono', monospace; font-size: 8.5px; }

/* Pure-CSS 22-Screen Jump Drawer */
.proto-drawer-bg {
  position: absolute; inset: 0; z-index: 950;
  background: rgba(4, 5, 8, 0.72); backdrop-filter: blur(6px);
  opacity: 0; pointer-events: none; transition: opacity 0.22s ease;
  display: flex; align-items: flex-end;
}
.proto-drawer {
  width: 100%; max-height: 78%; background: #10131A;
  border-top: 1px solid rgba(255,255,255,0.14); border-radius: 22px 22px 0 0;
  padding: 12px 14px 18px; display: flex; flex-direction: column; gap: 10px;
  transform: translateY(100%); transition: transform 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}
#kp-drawer-cb:checked ~ .proto-stage .proto-drawer-bg { opacity: 1; pointer-events: auto; }
#kp-drawer-cb:checked ~ .proto-stage .proto-drawer { transform: translateY(0); }

.proto-drawer-head { display: flex; align-items: center; justify-content: space-between; }
.proto-drawer-head h3 { margin: 0; font-family: 'Plus Jakarta Sans', sans-serif; font-size: 13px; font-weight: 800; color: #F5F6F8; }
.proto-close-x {
  border: 1px solid rgba(255,255,255,0.16); background: #191D28; color: #F5F6F8;
  border-radius: 8px; padding: 4px 9px; font-size: 10.5px; font-weight: 700; cursor: pointer;
}
.proto-drawer-list { overflow-y: auto; display: flex; flex-direction: column; gap: 10px; }
.proto-grp-lbl { font-family: 'JetBrains Mono', monospace; font-size: 9px; font-weight: 700; letter-spacing: 0.08em; text-transform: uppercase; color: #64748B; margin-bottom: 5px; }
.proto-chip-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.proto-chip {
  display: block; text-align: left; border: 1px solid rgba(255,255,255,0.09); background: #161A24;
  color: #E2E8F0; border-radius: 9px; padding: 7px 9px; font-size: 10px; font-weight: 600;
  cursor: pointer; transition: all 0.14s; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.proto-chip:hover { border-color: rgba(76,194,255,0.5); background: #1E2432; }

/* Hotspot Hint Toggle (Pure CSS!) */
#kp-hints-cb:checked ~ .proto-stage .kp-link {
  outline: 1.5px solid rgba(76, 194, 255, 0.85) !important;
  box-shadow: 0 0 0 3px rgba(76, 194, 255, 0.25) !important;
}

/* Desktop Companion Sidebar (hidden automatically on 392px phone/Stitch preview) */
.proto-side {
  width: 308px; max-height: calc(100vh - 36px); overflow-y: auto;
  background: #111318; border: 1px solid rgba(255,255,255,0.09); border-radius: 22px;
  padding: 18px; display: flex; flex-direction: column; gap: 12px;
  box-shadow: 0 24px 60px rgba(0,0,0,0.5);
}
.proto-side-badge { font-family: 'JetBrains Mono', monospace; font-size: 9px; font-weight: 700; letter-spacing: 0.08em; color: #4ADE80; background: rgba(34,197,94,0.14); padding: 4px 9px; border-radius: 99px; width: fit-content; }
.proto-side h1 { margin: 2px 0 0; font-family: 'Plus Jakarta Sans', sans-serif; font-size: 19px; font-weight: 800; }
.proto-side p { margin: 0; font-size: 11.5px; line-height: 1.5; color: #969EAD; }

/* Scoped KinePlot Hub & Studio Styles */
${scopedHubCss}
${scopedStudioCss}

/* Force clean full-bleed inside every screen pane */
.proto-scr .phone-screen, .proto-scr .kp-phone-screen { width: 100% !important; height: 100% !important; border-radius: 0 !important; }
.proto-scr .kpid-kpOnboardOverlay { position: absolute !important; inset: 0 !important; display: flex !important; opacity: 1 !important; }

/* Deduplicated Canvas/Thumb Images */
${imgCss}

/* Pure-CSS Radio Screen Routing */
${radioRules}
</style>
</head>
<body>
${radioInputs}
<input class="kp-r" type="checkbox" id="kp-drawer-cb" />
<input class="kp-r" type="checkbox" id="kp-hints-cb" />

<div class="proto-stage">
  <div class="proto-phone">
    <div class="proto-viewport">
      ${screenPanes}

      <label for="kp-drawer-cb" class="proto-hud-pill" title="Open 22-Screen Flow Navigator">
        <span class="proto-dot"></span>
        ${pillLabelsHtml}
        <span style="color:#4CC2FF">▾</span>
      </label>

      <div class="proto-drawer-bg">
        <div class="proto-drawer">
          <div class="proto-drawer-head">
            <h3>KinePlot Flow (22 Connected Screens)</h3>
            <div style="display:flex;gap:6px;align-items:center;">
              <label for="kp-hints-cb" class="proto-close-x" style="border-color:rgba(76,194,255,0.45);color:#BAE6FD;">Hints</label>
              <label for="kp-drawer-cb" class="proto-close-x">✕</label>
            </div>
          </div>
          <div class="proto-drawer-list">${drawerChipsHtml}</div>
        </div>
      </div>
    </div>
  </div>

  <aside class="proto-side">
    <div class="proto-side-badge">● ZERO-JS LIVE PROTOTYPE · 22 SCREENS</div>
    <h1>KinePlot Mobile</h1>
    <p>Every button, tab, bottom sheet, 3D split-deck, dark/light toggle, and modal works natively with 60fps CSS transitions — even inside sandboxed Stitch Preview.</p>
    <div style="display:flex;gap:6px;">
      <label for="kp-hints-cb" class="proto-close-x" style="flex:1;text-align:center;border-color:rgba(76,194,255,0.45);color:#BAE6FD;">✨ Toggle Hotspots</label>
      <label for="kp-s-01_onboarding" class="proto-close-x" style="flex:1;text-align:center;">▶ Onboarding</label>
    </div>
    <div style="display:flex;flex-direction:column;gap:10px;margin-top:4px;">${drawerChipsHtml}</div>
  </aside>
</div>
</body>
</html>`;

fs.writeFileSync(OUT_HTML, finalHtml, 'utf8');
console.log(`BUILT ZERO-JS PURE-CSS PROTOTYPE: ${OUT_HTML}`);
console.log(`Size: ${(Buffer.byteLength(finalHtml, 'utf8') / 1024).toFixed(1)} KB (${imgPool.length} deduped images, ZERO <script> required!)`);
