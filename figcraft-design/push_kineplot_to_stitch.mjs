import fs from 'node:fs';
import path from 'node:path';

const KEY = process.env.STITCH_API_KEY;
if (!KEY) {
  console.error('Missing STITCH_API_KEY env var');
  process.exit(1);
}
const MCP_URL = 'https://stitch.googleapis.com/mcp';
const WORK_DIR = path.resolve('C:/Users/chand/Desktop/clausd/studios/kineplot-studio-git/figcraft-design');
const SCREENS_DIR = path.join(WORK_DIR, 'stitch_screens');
const STATE_PATH = path.join(WORK_DIR, 'stitch_state.json');

let rpcId = 1;
async function mcpCall(toolName, args, timeoutMs = 240000) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const res = await fetch(MCP_URL, {
      method: 'POST',
      signal: ctrl.signal,
      headers: {
        'Content-Type': 'application/json',
        'Accept': 'application/json, text/event-stream',
        'X-Goog-Api-Key': KEY,
      },
      body: JSON.stringify({
        jsonrpc: '2.0',
        id: rpcId++,
        method: 'tools/call',
        params: { name: toolName, arguments: args },
      }),
    });
    const txt = await res.text();
    if (!res.ok) throw new Error(`HTTP ${res.status} on ${toolName}: ${txt.slice(0, 400)}`);
    let msg;
    if ((res.headers.get('content-type') || '').includes('text/event-stream')) {
      const lines = txt.split('\n').filter(l => l.startsWith('data: '));
      msg = JSON.parse(lines[lines.length - 1].slice(6));
    } else {
      msg = JSON.parse(txt);
    }
    if (msg.error) throw new Error(`MCP error on ${toolName}: ${JSON.stringify(msg.error)}`);
    const result = msg.result;
    if (result?.isError) {
      throw new Error(`Tool error on ${toolName}: ${JSON.stringify(result.content).slice(0, 500)}`);
    }
    // Extract structuredContent or parsed text JSON
    if (result?.structuredContent) return result.structuredContent;
    const textPart = result?.content?.find(c => c.type === 'text')?.text;
    if (textPart) {
      try { return JSON.parse(textPart); } catch { return { rawText: textPart }; }
    }
    return result;
  } finally {
    clearTimeout(timer);
  }
}

function loadState() {
  if (fs.existsSync(STATE_PATH)) return JSON.parse(fs.readFileSync(STATE_PATH, 'utf8'));
  return { projectId: null, projectName: null, designSystemAsset: null, screens: {} };
}
function saveState(st) {
  fs.writeFileSync(STATE_PATH, JSON.stringify(st, null, 2), 'utf8');
}

const mode = process.argv[2] || 'all';
const state = loadState();
const manifest = JSON.parse(fs.readFileSync(path.join(SCREENS_DIR, 'manifest.json'), 'utf8'));

// STEP 1: Create Project & Design System
if (!state.projectId) {
  console.log('1. Creating Stitch project...');
  const proj = await mcpCall('create_project', {
    title: 'KinePlot — 2D & 3D Board Studio (Complete UI/UX)',
  });
  console.log('Created project:', JSON.stringify(proj).slice(0, 400));
  state.projectName = proj.name;
  state.projectId = (proj.name || '').replace(/^projects\//, '');
  saveState(state);
}
console.log(`Project: ${state.projectName} (ID: ${state.projectId})`);

// STEP 2: Upload DESIGN.md & Create Design System
if (!state.designSystemAsset) {
  console.log('2. Uploading KinePlot DESIGN.md...');
  const designMd = fs.readFileSync(path.join(WORK_DIR, 'DESIGN.md'));
  const up = await mcpCall('upload_design_md', {
    projectId: state.projectId,
    designMdBase64: designMd.toString('base64'),
  });
  console.log('upload_design_md result:', JSON.stringify(up).slice(0, 500));

  // Fetch project to find the uploaded DESIGN.md screen instance
  const projInfo = await mcpCall('get_project', { name: state.projectName });
  const instances = projInfo.screenInstances || [];
  console.log('Project instances after upload_design_md:', JSON.stringify(instances).slice(0, 600));
  const dsInst = instances.find(i => i.sourceAsset || i.type === 'DESIGN_SYSTEM_INSTANCE') || instances[0];
  if (dsInst) {
    try {
      const dsRes = await mcpCall('create_design_system_from_design_md', {
        projectId: state.projectId,
        deviceType: 'MOBILE',
        selectedScreenInstance: {
          id: dsInst.id,
          ...(dsInst.sourceScreen ? { sourceScreen: dsInst.sourceScreen } : {}),
          ...(dsInst.sourceAsset ? { sourceAsset: dsInst.sourceAsset } : {}),
        },
      });
      console.log('create_design_system_from_design_md:', JSON.stringify(dsRes).slice(0, 500));
      state.designSystemAsset = dsRes?.asset?.name || dsRes?.designSystem?.name || dsInst.sourceAsset || 'created';
      saveState(state);
    } catch (e) {
      console.warn('create_design_system_from_design_md warning:', e.message);
      state.designSystemAsset = dsInst.sourceAsset || 'uploaded';
      saveState(state);
    }
  }
}

// Helper to create + exact-overwrite one screen
async function buildOneScreen(item) {
  if (state.screens[item.id]?.updated) {
    console.log(`[SKIP] ${item.id} already created & updated`);
    return;
  }
  let screenResource = state.screens[item.id]?.screenName || null;
  if (!screenResource) {
    console.log(`[GEN] Creating Stitch screen slot for ${item.id} (${item.label})...`);
    const gen = await mcpCall('generate_screen_from_text', {
      projectId: state.projectId,
      prompt: item.prompt,
      deviceType: item.deviceType || 'MOBILE',
      modelId: 'GEMINI_3_5_FLASH_LITE',
    }, 300000);
    // Find created screen resource name in output
    const str = JSON.stringify(gen);
    const m = str.match(/projects\/[0-9a-zA-Z_-]+\/screens\/[0-9a-zA-Z_-]+/);
    if (!m) {
      console.error(`Could not find screen name in generate response for ${item.id}:`, str.slice(0, 600));
      throw new Error(`No screen name returned for ${item.id}`);
    }
    screenResource = m[0];
    state.screens[item.id] = { screenName: screenResource, updated: false };
    saveState(state);
    console.log(`[GEN OK] ${item.id} -> ${screenResource}`);
  }

  // Now push the EXACT standalone KinePlot HTML + exact crisp PNG screenshot!
  const htmlB64 = fs.readFileSync(item.htmlPath).toString('base64');
  const pngB64 = fs.readFileSync(item.pngPath).toString('base64');
  console.log(`[UPDATE] Pushing exact KinePlot HTML (${(htmlB64.length / 1024).toFixed(0)}KB b64) + PNG (${(pngB64.length / 1024).toFixed(0)}KB b64) to ${item.id}...`);
  const upd = await mcpCall('update_screen', {
    name: screenResource,
    htmlCodeBase64: htmlB64,
    screenshotBase64: pngB64,
    updateMask: ['html_code', 'screenshot'],
  }, 120000);
  state.screens[item.id].updated = true;
  state.screens[item.id].updateResp = JSON.stringify(upd).slice(0, 200);
  saveState(state);
  console.log(`[EXACT OK] ${item.id} updated pixel-exact in Stitch!`);
}

if (mode === 'test1') {
  const first = manifest.find(m => m.id === '02_home_dark') || manifest[0];
  await buildOneScreen(first);
  console.log('TEST1 COMPLETE! Check state:', STATE_PATH);
  process.exit(0);
}

// Run all remaining screens in clean parallel batches of 4
const remaining = manifest.filter(m => !state.screens[m.id]?.updated);
console.log(`Building ${remaining.length} / ${manifest.length} screens...`);
const CONCURRENCY = 4;
let idx = 0;
async function worker() {
  while (idx < remaining.length) {
    const item = remaining[idx++];
    try {
      await buildOneScreen(item);
    } catch (e) {
      console.error(`[FAIL] ${item.id}:`, e.message);
      // One retry after brief pause if transient
      await new Promise(r => setTimeout(r, 4000));
      try {
        await buildOneScreen(item);
      } catch (e2) {
        console.error(`[FAIL-2] ${item.id}:`, e2.message);
      }
    }
  }
}
await Promise.all(Array.from({ length: CONCURRENCY }, () => worker()));

// STEP 4: Organize the entire Stitch canvas cleanly!
console.log('4. Organizing all KinePlot screens on Stitch canvas...');
const projFull = await mcpCall('get_project', { name: state.projectName });
const existingInstances = projFull.screenInstances || [];
console.log(`Found ${existingInstances.length} existing screenInstances on project.`);

// Map sourceScreen -> manifest item
const byScreenName = new Map();
for (const item of manifest) {
  const sn = state.screens[item.id]?.screenName;
  if (sn) byScreenName.set(sn, item);
}

// Organized museum-grade grid layout by section rows
const GROUP_ORDER = [
  'App Hub & Navigation',
  'Hub Sheets & Modals',
  'Studio Workspace',
  'Studio Split-Decks',
  'Studio Modals & Pickers',
];
const GAP_X = 64;
const ROW_H = 1040;
const START_X = 0;
const START_Y = 0;

// Compute exact (x, y) for each manifest item
const coordsById = new Map();
let curY = START_Y;
for (let gIdx = 0; gIdx < GROUP_ORDER.length; gIdx++) {
  const gName = GROUP_ORDER[gIdx];
  const items = manifest.filter(m => m.group === gName);
  let curX = START_X;
  let maxH = 0;
  for (const it of items) {
    coordsById.set(it.id, { x: curX, y: curY, width: it.width, height: it.height, groupId: `grp_${gIdx + 1}`, groupName: gName });
    curX += it.width + GAP_X;
    maxH = Math.max(maxH, it.height);
  }
  curY += maxH + 220;
}

// Build updated screenInstances preserving design system instance & updating every KinePlot screen
const updatedInstances = [];
const seenScreenNames = new Set();

for (const inst of existingInstances) {
  const item = inst.sourceScreen ? byScreenName.get(inst.sourceScreen) : null;
  if (item) {
    seenScreenNames.add(inst.sourceScreen);
    const pos = coordsById.get(item.id);
    updatedInstances.push({
      ...inst,
      label: item.label,
      x: pos.x,
      y: pos.y,
      width: pos.width,
      height: pos.height,
      groupId: pos.groupId,
      groupName: pos.groupName,
      hidden: false,
      needsLayout: false,
    });
  } else {
    // Keep DESIGN.md / Design System card neatly to the left of Row 1
    updatedInstances.push({
      ...inst,
      label: inst.label || 'KinePlot Design System (DESIGN.md)',
      x: -520,
      y: 0,
      hidden: false,
      needsLayout: false,
    });
  }
}

// Add any created screens that weren't in existingInstances yet
for (const item of manifest) {
  const sn = state.screens[item.id]?.screenName;
  if (sn && !seenScreenNames.has(sn)) {
    const pos = coordsById.get(item.id);
    updatedInstances.push({
      id: `kp_${item.id}`,
      type: 'SCREEN_INSTANCE',
      sourceScreen: sn,
      label: item.label,
      x: pos.x,
      y: pos.y,
      width: pos.width,
      height: pos.height,
      groupId: pos.groupId,
      groupName: pos.groupName,
      hidden: false,
      needsLayout: false,
    });
  }
}

const updProj = await mcpCall('update_project', {
  name: state.projectName,
  title: 'KinePlot — 2D & 3D Board Studio (Complete UI/UX)',
  screenInstances: updatedInstances,
  updateMask: ['title', 'screen_instances'],
});
console.log('Organized Stitch canvas! Instances:', updatedInstances.length);
console.log(`OPEN IN STITCH: https://stitch.google.com/projects/${state.projectId}`);
