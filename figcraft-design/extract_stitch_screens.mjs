import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('C:/Users/chand/Desktop/clausd/opencode-studio/tools/');
const { chromium } = require('playwright-core');

const OUT_DIR = path.resolve('C:/Users/chand/Desktop/clausd/studios/kineplot-studio-git/figcraft-design/stitch_screens');
fs.mkdirSync(OUT_DIR, { recursive: true });

async function extractStandaloneHtml(page, title, rootSelector, vw, vh) {
  return await page.evaluate(({ title, rootSelector, vw, vh }) => {
    const theme = document.documentElement.getAttribute('data-theme') || 'dark';
    const bodyClasses = document.body.className || '';
    const styles = Array.from(document.querySelectorAll('style'))
      .map(s => s.textContent || '')
      .join('\n');

    const srcRoot = rootSelector ? document.querySelector(rootSelector) : document.body;
    if (!srcRoot) return '<html><body>Missing root</body></html>';

    // Build a map of live canvas data URLs & live form values BEFORE cloning
    const srcCanvases = Array.from(srcRoot.querySelectorAll('canvas'));
    const canvasImgs = srcCanvases.map(c => {
      const r = c.getBoundingClientRect();
      const cs = getComputedStyle(c);
      if (r.width < 1 || r.height < 1 || cs.display === 'none') return null;
      let dataUrl = '';
      try {
        dataUrl = c.toDataURL('image/jpeg', 0.86);
      } catch {
        try { dataUrl = c.toDataURL('image/png'); } catch {}
      }
      return {
        dataUrl,
        w: Math.round(r.width),
        h: Math.round(r.height),
        id: c.id || '',
        cls: c.className || '',
        style: c.getAttribute('style') || '',
      };
    });

    // Also snapshot live input/select/textarea states and scrollTop/scrollLeft
    const srcInputs = Array.from(srcRoot.querySelectorAll('input, textarea, select'));
    const inputStates = srcInputs.map(el => ({
      tag: el.tagName.toLowerCase(),
      type: el.type || '',
      value: el.value,
      checked: el.checked,
      selectedIndex: el.selectedIndex,
      pct: el.type === 'range'
        ? (() => {
            const mn = parseFloat(el.min || '0'), mx = parseFloat(el.max || '100'), vl = parseFloat(el.value || '50');
            return (mx > mn ? Math.max(0, Math.min(100, ((vl - mn) / (mx - mn)) * 100)) : 50).toFixed(1) + '%';
          })()
        : null,
    }));

    // Mark hidden elements in source so we can prune completely display:none subtrees from clone
    const srcAll = Array.from(srcRoot.querySelectorAll('*'));
    const hiddenFlags = srcAll.map(el => {
      const tag = el.tagName.toLowerCase();
      if (tag === 'script' || tag === 'noscript') return true;
      const cs = getComputedStyle(el);
      return cs.display === 'none';
    });

    const clone = srcRoot.cloneNode(true);
    const cloneAll = Array.from(clone.querySelectorAll('*'));

    // Sync form controls into HTML attributes
    const cloneInputs = Array.from(clone.querySelectorAll('input, textarea, select'));
    for (let i = 0; i < Math.min(cloneInputs.length, inputStates.length); i++) {
      const st = inputStates[i];
      const cel = cloneInputs[i];
      if (st.tag === 'input') {
        if (st.type === 'checkbox' || st.type === 'radio') {
          if (st.checked) cel.setAttribute('checked', 'checked');
          else cel.removeAttribute('checked');
        } else {
          cel.setAttribute('value', st.value ?? '');
          if (st.pct) cel.style.setProperty('--pct', st.pct);
        }
      } else if (st.tag === 'textarea') {
        cel.textContent = st.value ?? '';
      } else if (st.tag === 'select') {
        Array.from(cel.options || []).forEach((opt, oi) => {
          if (oi === st.selectedIndex) opt.setAttribute('selected', 'selected');
          else opt.removeAttribute('selected');
        });
      }
    }

    // Replace visible canvases with <img>
    const cloneCanvases = Array.from(clone.querySelectorAll('canvas'));
    for (let i = 0; i < Math.min(cloneCanvases.length, canvasImgs.length); i++) {
      const info = canvasImgs[i];
      const cc = cloneCanvases[i];
      if (!info || !info.dataUrl) {
        cc.remove();
        continue;
      }
      const img = document.createElement('img');
      img.src = info.dataUrl;
      if (info.id) img.id = info.id;
      if (info.cls) img.className = info.cls;
      img.setAttribute('style', `${info.style};width:${info.w}px;height:${info.h}px;display:block;object-fit:cover;`);
      cc.replaceWith(img);
    }

    // Prune display:none subtrees (mark first, then remove)
    for (let i = 0; i < Math.min(cloneAll.length, hiddenFlags.length); i++) {
      if (hiddenFlags[i]) cloneAll[i].setAttribute('data-kp-prune', '1');
    }
    clone.querySelectorAll('[data-kp-prune="1"]').forEach(n => n.remove());

    // Keep clean viewport styling so the screen renders edge-to-edge in Stitch
    const extraCss = `
      html, body { width: 100%; height: 100%; margin: 0; padding: 0; overflow: hidden; }
      .stage, .kp-stage-shell { padding: 0 !important; background: var(--bg, var(--bg-0, #07080B)) !important; width: 100% !important; height: 100% !important; }
      .phone-shell, .kp-phone-shell { width: 100% !important; height: 100% !important; max-height: none !important; border-radius: 0 !important; padding: 0 !important; box-shadow: none !important; background: var(--bg, var(--bg-0, #07080B)) !important; }
      .phone-screen, .kp-phone-screen { width: 100% !important; height: 100% !important; border-radius: 0 !important; }
      .android-status, .android-gesture, .kp-desktop-panel, .desktop-panel, .exit-native-btn { display: none !important; }
      #kpOnboardOverlay { position: fixed !important; inset: 0 !important; display: flex !important; opacity: 1 !important; pointer-events: auto !important; }
    `;

    return `<!DOCTYPE html>
<html lang="en" data-theme="${theme}">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=${vw}, initial-scale=1.0" />
<title>${title}</title>
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=JetBrains+Mono:wght@500;600;700&family=Plus+Jakarta+Sans:wght@600;700;800&display=swap" rel="stylesheet" />
<style>
${styles}
${extraCss}
</style>
</head>
<body class="${bodyClasses}">
${clone.outerHTML}
</body>
</html>`;
  }, { title, rootSelector, vw, vh });
}

const browser = await chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
});

const manifest = [];

async function saveScreen(meta, page, rootSel, vw, vh) {
  const pngPath = path.join(OUT_DIR, `${meta.id}.png`);
  const htmlPath = path.join(OUT_DIR, `${meta.id}.html`);
  await page.screenshot({ path: pngPath });
  const html = await extractStandaloneHtml(page, meta.label, rootSel, vw, vh);
  fs.writeFileSync(htmlPath, html, 'utf8');
  const pngSize = fs.statSync(pngPath).size;
  const htmlSize = Buffer.byteLength(html, 'utf8');
  manifest.push({ ...meta, width: vw, height: vh, pngPath, htmlPath, pngSize, htmlSize });
  console.log(`Captured ${meta.id}: HTML=${(htmlSize / 1024).toFixed(1)}KB, PNG=${(pngSize / 1024).toFixed(1)}KB`);
}

// Portrait mobile context (1x scale for exact 392x850 crisp Stitch PNGs, fast upload!)
const ctxMob = await browser.newContext({ viewport: { width: 392, height: 850 }, hasTouch: true, deviceScaleFactor: 2 });

// 1. Onboarding
{
  const p = await ctxMob.newPage();
  await p.goto('http://127.0.0.1:7490/index.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(900);
  await saveScreen({
    id: '01_onboarding',
    label: '01 · Onboarding Optimizer',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot Studio mobile onboarding screen in Quiet Luxury dark obsidian theme with gradient KP logo badge, Welcome to KinePlot Studio heading, hardware encoder optimization progress bar at 72%.',
  }, p, '#kpOnboardOverlay', 392, 850);
  await p.close();
}

// 2 - 10 Hub Screens & Sheets
{
  const p = await ctxMob.newPage();
  await p.addInitScript(() => { try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {} });
  await p.goto('http://127.0.0.1:7490/index.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(1600);
  await p.evaluate(() => {
    const ob = document.getElementById('kpOnboardOverlay'); if (ob) ob.classList.remove('show');
    const sp = document.getElementById('splash'); if (sp) sp.style.display = 'none';
  });
  await p.waitForTimeout(450);

  await saveScreen({
    id: '02_home_dark',
    label: '02 · Home Hub (Dark)',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Home Hub screen in dark obsidian mode with KinePlot topbar, Start a 3D board hero card, 3D Cinema / 2D Canvas toggle, aspect ratio pills, New Project button, Recent Boards rail, Featured Templates grid, and floating bottom navigation dock.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => typeof setTheme === 'function' && setTheme('light'));
  await p.waitForTimeout(350);
  await saveScreen({
    id: '03_home_light',
    label: '03 · Home Hub (Light)',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Home Hub screen in Quiet Luxury Light Mode with crisp white surfaces, dark charcoal hero card, Recent Boards rail, Featured Templates, and floating bottom navigation dock.',
  }, p, '.phone-screen', 392, 850);
  await p.evaluate(() => typeof setTheme === 'function' && setTheme('dark'));
  await p.waitForTimeout(250);

  await p.evaluate(() => switchTab('templates'));
  await p.waitForTimeout(500);
  await saveScreen({
    id: '04_templates',
    label: '04 · Templates Gallery',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Templates Gallery screen with search bar, category filter pills (All, 3D Cinema, True Crime, Editorial), and visual template preview cards.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => switchTab('projects'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '05_projects_boards',
    label: '05 · Projects — My Boards',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile My Boards library screen with My Boards / Exports tabs, search input, All/3D/2D filters, Import JSON button, and saved documentary board list items.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => typeof setLibPane === 'function' && setLibPane('exports'));
  await p.waitForTimeout(350);
  await saveScreen({
    id: '06_projects_exports',
    label: '06 · Projects — Exports Vault',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Exports Vault screen showing Exported Files empty state card and Open Studio & Export button.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => switchTab('settings'));
  await p.waitForTimeout(400);
  await saveScreen({
    id: '07_settings',
    label: '07 · App Settings',
    group: 'App Hub & Navigation',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Settings screen with project defaults (2D/3D engine, aspect ratio, 1080p/4K), crimson toggle switches for Dark Appearance, Dynamic Template Previews, Auto-Save Drafts, and Workspace Backup actions.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => { switchTab('home'); openNewSheet(); });
  await p.waitForTimeout(450);
  await saveScreen({
    id: '08_sheet_new_project',
    label: '08 · New Project Sheet',
    group: 'Hub Sheets & Modals',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile New KinePlot Project bottom sheet modal with project name input, 3D Cinema / 2D Canvas cards, canvas aspect ratio selector, board material swatches, resolution/fps pills, and crimson Create & Open Studio CTA.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show', 'open'));
    const c = document.querySelector('#homeTplGrid .tpl-card, #allTplGrid .tpl-card');
    if (c) c.click();
  });
  await p.waitForTimeout(500);
  await saveScreen({
    id: '09_sheet_template_preview',
    label: '09 · Template Preview Sheet',
    group: 'Hub Sheets & Modals',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Template Preview bottom sheet showing live board preview with scrubber bar, tags, description, and crimson Use This Template button.',
  }, p, '.phone-screen', 392, 850);

  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show', 'open'));
    if (typeof openSheet === 'function') openSheet('guideSheet');
  });
  await p.waitForTimeout(450);
  await saveScreen({
    id: '10_sheet_guide',
    label: '10 · How KinePlot Works',
    group: 'Hub Sheets & Modals',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile How KinePlot Works guide modal with 3 numbered onboarding steps and white Done CTA button.',
  }, p, '.phone-screen', 392, 850);

  await p.close();
}

// 11 - 20 Studio Screens
{
  const p = await ctxMob.newPage();
  await p.addInitScript(() => { try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {} });
  await p.goto('http://127.0.0.1:7490/studio.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(2300);
  await p.evaluate(() => {
    const t = document.getElementById('stageToast'); if (t) t.classList.remove('show');
  });
  await p.waitForTimeout(300);

  await saveScreen({
    id: '11_studio_timeline',
    label: '11 · Studio — Timeline View',
    group: 'Studio Workspace',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio Editor main screen with topbar (KinePlot Board, 2D/3D, Undo/Redo, Export), live dark documentary board canvas with floating HUD pills, multi-track NLE timeline with keyframe diamonds and red playhead, and 6-tab bottom dock.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => {
    const bar = document.querySelector('.tl-bar');
    if (bar) bar.click();
    if (typeof kpToggleDial === 'function') kpToggleDial(true);
  });
  await p.waitForTimeout(400);
  await saveScreen({
    id: '12_studio_selected_dial',
    label: '12 · Studio — 3D Scrub Dial',
    group: 'Studio Workspace',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio Editor with active on-stage 3D transform scrub dial bar (Z-Depth, Pitch X, Yaw Y, Roll Z, Scale %) and cyan range slider above timeline.',
  }, p, '.kp-phone-screen', 392, 850);
  await p.evaluate(() => { if (typeof kpToggleDial === 'function') kpToggleDial(false); });

  await p.evaluate(() => kpOpenTray('add'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '13_deck_add',
    label: '13 · Deck — Add Studio Assets',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with non-occluding Add Studio Assets split-deck showing category sub-tabs and 3-column asset tile grid (Polaroid, Suspect, Dossier, Press Clip, Map Intel, Clean Image, Video Clip, Wiretap, Kinetic Text, Sticky Note, Ink Stamp, Red Marker, 3D Shapes, Connector, Yarn Thread).',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => kpOpenTray('edit'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '14_deck_edit_picker',
    label: '14 · Deck — Element Picker',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with Element Studio split-deck displaying quick-select chips for every card and thread on the board.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => {
    const chip = document.querySelector('#inspectorBody button, #kpQuickInspectChips button');
    if (chip) chip.click();
  });
  await p.waitForTimeout(500);
  await saveScreen({
    id: '14b_deck_edit_inspector',
    label: '14b · Deck — Element Inspector',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with Element Studio Inspector actively editing a selected documentary card with sub-tabs, coordinate inputs, and cyan property sliders.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => kpOpenTray('board'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '15_deck_board',
    label: '15 · Deck — Board & Cinema FX',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with Board & Cinema FX split-deck showing Surface, Spotlight, Grade & FX tabs and visual board material swatch grid (Noir Slate, Corkboard, Tac Felt, Parchment, Blueprint, Birthday, Gold Gala, Pastel, Neon Party, Rose Gold, Aurora Live, Embers Live).',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => kpOpenTray('camera'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '16_deck_camera',
    label: '16 · Deck — 3D Camera & Audio',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with 3D Camera & Audio split-deck showing Lens & XYZ, Focus & DOF, Presets & KF, Motion & SFX sub-tabs and Cam X/Y/Z + Z-Axis Depth sliders.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => kpOpenTray('layers'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '17_deck_layers',
    label: '17 · Deck — Scene Stack Layers',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with Scene Stack Layers split-deck showing All Stack / Cards / Threads / Music filter tabs, search input, + Add Layer button, and color-coded scene layer rows.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => kpOpenTray('project'));
  await p.waitForTimeout(450);
  await saveScreen({
    id: '18_deck_project',
    label: '18 · Deck — Project & Specs',
    group: 'Studio Split-Decks',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Studio with Project & Specs split-deck showing Canvas Specs, Templates, Save & Backup sub-tabs, Aspect Ratio framing cards, Output Resolution, Frame Rate, and Viewport Quality segmented controls.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => {
    if (typeof kpCloseTray === 'function') kpCloseTray();
    document.getElementById('openExportBtn')?.click();
  });
  await p.waitForTimeout(500);
  await saveScreen({
    id: '19_modal_export',
    label: '19 · Export Master Video Modal',
    group: 'Studio Modals & Pickers',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Export Master Video modal showing WebCodecs H.264 hardware engine badge, Render Space, Format, Resolution (720p–4K), Frame Rate, Audio Bus, Bitrate, Thermal pacing, Timeline Range, Crash-Safe Checkpoint toggle, and crimson Render & Save CTA.',
  }, p, '.kp-phone-screen', 392, 850);

  await p.evaluate(() => {
    document.getElementById('exportModal')?.classList.remove('show');
    if (typeof kpOpenQuickCamSheet === 'function') kpOpenQuickCamSheet();
  });
  await p.waitForTimeout(450);
  await saveScreen({
    id: '20_sheet_quick_cam',
    label: '20 · Quick Camera Sheet',
    group: 'Studio Modals & Pickers',
    deviceType: 'MOBILE',
    prompt: 'KinePlot mobile Quick Camera Settings bottom sheet with Save KF, Pinch: Zoom, Focus, Reset buttons and 7 live cyan camera sliders (Pos X, Pos Y, Depth Z, Zoom, Spin Z, Yaw Y, Pitch X).',
  }, p, '.kp-phone-screen', 392, 850);

  await p.close();
}

// 21 Landscape Studio
{
  const ctxLand = await browser.newContext({ viewport: { width: 850, height: 392 }, hasTouch: true, deviceScaleFactor: 2 });
  const p = await ctxLand.newPage();
  await p.addInitScript(() => { try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {} });
  await p.goto('http://127.0.0.1:7490/studio.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(2200);
  await p.evaluate(() => {
    const t = document.getElementById('stageToast'); if (t) t.classList.remove('show');
  });
  await p.waitForTimeout(300);
  await saveScreen({
    id: '21_studio_landscape',
    label: '21 · Studio — Landscape Mode',
    group: 'Studio Workspace',
    deviceType: 'TABLET',
    prompt: 'KinePlot mobile Studio Editor in horizontal Landscape mode (850x392) showing wide board canvas, compact HUD, multi-track timeline, and bottom dock.',
  }, p, '.kp-phone-screen', 850, 392);
  await ctxLand.close();
}

await ctxMob.close();
await browser.close();

fs.writeFileSync(path.join(OUT_DIR, 'manifest.json'), JSON.stringify(manifest, null, 2), 'utf8');
console.log(`ALL DONE: ${manifest.length} standalone HTML + PNG screens saved to ${OUT_DIR}`);
