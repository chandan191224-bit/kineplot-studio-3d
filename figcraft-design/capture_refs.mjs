import { createRequire } from 'node:module';
const require = createRequire('C:/Users/chand/Desktop/clausd/opencode-studio/tools/');
const { chromium } = require('playwright-core');
import fs from 'node:fs';

fs.mkdirSync('ref_shots', { recursive: true });
const browser = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const ctx = await browser.newContext({ viewport: { width: 392, height: 850 }, hasTouch: true, deviceScaleFactor: 2 });

// 1. Hub Onboarding
{
  const p = await ctx.newPage();
  await p.goto('http://127.0.0.1:7490/index.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(800);
  await p.screenshot({ path: 'ref_shots/01_onboarding.png' });
  await p.close();
}

// 2. Hub screens (with onboarded flag set + sample project seeded if empty)
{
  const p = await ctx.newPage();
  await p.addInitScript(() => {
    try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {}
  });
  await p.goto('http://127.0.0.1:7490/index.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(1500);
  await p.evaluate(() => {
    const ob = document.getElementById('kpOnboardOverlay'); if (ob) ob.classList.remove('show');
    const sp = document.getElementById('splash'); if (sp) sp.style.display = 'none';
  });
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/02_home_dark.png' });

  // Light theme
  await p.evaluate(() => typeof setTheme === 'function' && setTheme('light'));
  await p.waitForTimeout(300);
  await p.screenshot({ path: 'ref_shots/03_home_light.png' });
  await p.evaluate(() => typeof setTheme === 'function' && setTheme('dark'));
  await p.waitForTimeout(200);

  // Templates tab
  await p.evaluate(() => switchTab('templates'));
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/04_templates.png' });

  // Projects tab - Boards
  await p.evaluate(() => switchTab('projects'));
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/05_projects_boards.png' });

  // Projects tab - Exports
  await p.evaluate(() => typeof setLibPane === 'function' && setLibPane('exports'));
  await p.waitForTimeout(300);
  await p.screenshot({ path: 'ref_shots/06_projects_exports.png' });

  // Settings tab
  await p.evaluate(() => switchTab('settings'));
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/07_settings.png' });

  // New Project Sheet
  await p.evaluate(() => { switchTab('home'); openNewSheet(); });
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/08_sheet_new_project.png' });

  // Template Preview Sheet
  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show','open'));
    const firstCard = document.querySelector('#homeTplGrid .tpl-card, #allTplGrid .tpl-card');
    if (firstCard) firstCard.click();
  });
  await p.waitForTimeout(500);
  await p.screenshot({ path: 'ref_shots/09_sheet_template_preview.png' });

  // Guide sheet
  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show','open'));
    if (typeof openSheet === 'function') openSheet('guideSheet');
  });
  await p.waitForTimeout(400);
  await p.screenshot({ path: 'ref_shots/10_sheet_guide.png' });

  await p.close();
}

// 3. Studio screens
{
  const p = await ctx.newPage();
  await p.addInitScript(() => {
    try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {}
  });
  await p.goto('http://127.0.0.1:7490/studio.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(2200);
  // Dismiss toast so clean
  await p.evaluate(() => {
    const t = document.getElementById('stageToast'); if (t) t.classList.remove('show');
  });
  await p.waitForTimeout(300);
  await p.screenshot({ path: 'ref_shots/11_studio_timeline.png' });

  // Select an element to show context bar & dial
  await p.evaluate(() => {
    const firstRow = document.querySelector('.tl-bar');
    if (firstRow) firstRow.click();
    if (typeof kpToggleDial === 'function') kpToggleDial(true);
  });
  await p.waitForTimeout(350);
  await p.screenshot({ path: 'ref_shots/12_studio_selected_dial.png' });
  await p.evaluate(() => { if (typeof kpToggleDial === 'function') kpToggleDial(false); });

  // Each split-deck tray
  for (const [idx, tray] of [['13','add'],['14','edit'],['15','board'],['16','camera'],['17','layers'],['18','project']]) {
    await p.evaluate((t) => kpOpenTray(t), tray);
    await p.waitForTimeout(450);
    await p.screenshot({ path: `ref_shots/${idx}_deck_${tray}.png` });
  }

  // Export Modal
  await p.evaluate(() => {
    if (typeof kpCloseTray === 'function') kpCloseTray();
    document.getElementById('openExportBtn')?.click();
  });
  await p.waitForTimeout(500);
  await p.screenshot({ path: 'ref_shots/19_modal_export.png' });

  // Quick Camera Sheet
  await p.evaluate(() => {
    document.getElementById('exportModal')?.classList.remove('show');
    if (typeof kpOpenQuickCamSheet === 'function') kpOpenQuickCamSheet();
  });
  await p.waitForTimeout(450);
  await p.screenshot({ path: 'ref_shots/20_sheet_quick_cam.png' });

  await p.close();
}

await browser.close();
console.log('Captured all 20 reference screens!');
