import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('C:/Users/chand/Desktop/clausd/opencode-studio/tools/');
const { chromium } = require('playwright-core');

const OUT_DIR = path.resolve('C:/Users/chand/Desktop/clausd/studios/kineplot-studio-git/figcraft-design');
const ASSETS_DIR = path.join(OUT_DIR, 'assets');
fs.mkdirSync(ASSETS_DIR, { recursive: true });
fs.mkdirSync(path.join(OUT_DIR, 'ref_shots'), { recursive: true });

// In-page DOM tree extractor that walks visible DOM + pseudo-elements + SVGs + canvases + form controls
async function extractScreenDOM(page, screenId, rootSelector, vw, vh) {
  const result = await page.evaluate(({ rootSelector, vw, vh }) => {
    const rootEl = rootSelector ? document.querySelector(rootSelector) : document.body;
    const rootRect = rootEl ? rootEl.getBoundingClientRect() : { left: 0, top: 0, width: vw, height: vh };
    const W = rootRect.width || vw;
    const H = rootRect.height || vh;
    const OX = rootRect.left;
    const OY = rootRect.top;

    let assetCounter = 0;
    const canvasDataUrls = [];

    function parsePx(v) {
      const n = parseFloat(v);
      return Number.isFinite(n) ? n : 0;
    }

    function isTransparentColor(c) {
      if (!c || c === 'transparent' || c === 'none') return true;
      const m = c.match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/);
      if (!m) return false;
      return m[4] !== undefined && parseFloat(m[4]) <= 0.002;
    }

    function hasVisibleBorder(cs) {
      const sides = ['Top', 'Right', 'Bottom', 'Left'];
      for (const s of sides) {
        const w = parsePx(cs['border' + s + 'Width']);
        const st = cs['border' + s + 'Style'];
        const col = cs['border' + s + 'Color'];
        if (w > 0.05 && st !== 'none' && st !== 'hidden' && !isTransparentColor(col)) return true;
      }
      return false;
    }

    function getCleanName(el) {
      const tag = el.tagName.toLowerCase();
      if (el.id) return `${tag}#${el.id}`;
      const cls = typeof el.className === 'string' ? el.className.trim().split(/\s+/).filter(Boolean).slice(0, 2).join('.') : '';
      if (cls) return `${tag}.${cls}`;
      return tag;
    }

    function isClippedOut(r, clip) {
      if (!clip) return false;
      return r.right <= clip.left + 0.5 || r.left >= clip.right - 0.5 ||
             r.bottom <= clip.top + 0.5 || r.top >= clip.bottom - 0.5;
    }

    function intersectClip(a, b) {
      if (!a) return b;
      if (!b) return a;
      return {
        left: Math.max(a.left, b.left),
        top: Math.max(a.top, b.top),
        right: Math.min(a.right, b.right),
        bottom: Math.min(a.bottom, b.bottom),
      };
    }

    function extractPseudo(el, which, parentRect, clipRect) {
      const ps = getComputedStyle(el, which);
      const content = ps.content;
      if (!content || content === 'none' || content === 'normal') return null;
      const cleanContent = content.replace(/^["']|["']$/g, '');
      const elRect = el.getBoundingClientRect();
      const pw = parsePx(ps.width);
      const ph = parsePx(ps.height);
      const bg = ps.backgroundColor;
      const bgImg = ps.backgroundImage;
      const hasVisual = (!isTransparentColor(bg) || (bgImg && bgImg !== 'none')) && pw > 0.5 && ph > 0.5;

      // Special cases we care deeply about:
      // 1) Pure text pseudo (e.g. .tl-track-label.cam-row::after, .tl-ruler-label::after)
      if (cleanContent && cleanContent.trim().length > 0) {
        return {
          kind: 'pseudoText',
          name: `${getCleanName(el)}${which}`,
          text: cleanContent,
          x: elRect.left - parentRect.left,
          y: elRect.top - parentRect.top,
          width: elRect.width,
          height: elRect.height,
          fontSize: parsePx(ps.fontSize) || 11,
          fontFamily: ps.fontFamily,
          fontWeight: ps.fontWeight,
          color: ps.color,
          textAlign: 'center',
          vAlign: 'center',
        };
      }

      // 2) Decorative box pseudo (e.g. .kp-deck-grab::after, .playhead::before, .tl-handle::after, .sw::after, .punch-hole, checkbox::after)
      if (hasVisual) {
        let x = 0, y = 0;
        const pos = ps.position;
        if (pos === 'absolute' || pos === 'fixed') {
          const left = ps.left !== 'auto' ? parsePx(ps.left) : null;
          const right = ps.right !== 'auto' ? parsePx(ps.right) : null;
          const top = ps.top !== 'auto' ? parsePx(ps.top) : null;
          const bottom = ps.bottom !== 'auto' ? parsePx(ps.bottom) : null;
          x = left !== null ? left : (right !== null ? elRect.width - right - pw : (elRect.width - pw) / 2);
          y = top !== null ? top : (bottom !== null ? elRect.height - bottom - ph : (elRect.height - ph) / 2);
          // Account for translateX in transform
          const tf = ps.transform;
          if (tf && tf !== 'none' && tf.startsWith('matrix(')) {
            const parts = tf.slice(7, -1).split(',').map(Number);
            if (parts.length === 6) {
              x += parts[4];
              y += parts[5];
            }
          }
        } else {
          // Flex-centered pseudo like .kp-deck-grab::after
          x = (elRect.width - pw) / 2;
          y = (elRect.height - ph) / 2;
        }
        return {
          kind: 'pseudoBox',
          name: `${getCleanName(el)}${which}`,
          x: (elRect.left - parentRect.left) + x,
          y: (elRect.top - parentRect.top) + y,
          width: pw,
          height: ph,
          backgroundColor: bg,
          backgroundImage: bgImg,
          borderRadius: [
            parsePx(ps.borderTopLeftRadius),
            parsePx(ps.borderTopRightRadius),
            parsePx(ps.borderBottomRightRadius),
            parsePx(ps.borderBottomLeftRadius),
          ],
          clipPath: ps.clipPath && ps.clipPath !== 'none' ? ps.clipPath : null,
          boxShadow: ps.boxShadow !== 'none' ? ps.boxShadow : null,
          opacity: parseFloat(ps.opacity || '1'),
        };
      }
      return null;
    }

    function serializeSvg(svgEl) {
      const clone = svgEl.cloneNode(true);
      const cs = getComputedStyle(svgEl);
      const r = svgEl.getBoundingClientRect();
      clone.setAttribute('xmlns', 'http://www.w3.org/2000/svg');
      clone.setAttribute('width', String(Math.max(1, r.width)));
      clone.setAttribute('height', String(Math.max(1, r.height)));
      if (!clone.getAttribute('viewBox')) {
        const wAttr = parseFloat(svgEl.getAttribute('width')) || r.width || 24;
        const hAttr = parseFloat(svgEl.getAttribute('height')) || r.height || 24;
        clone.setAttribute('viewBox', `0 0 ${wAttr} ${hAttr}`);
      }
      // Resolve currentColor on root and all descendants
      function resolveColors(src, dst) {
        const scs = getComputedStyle(src);
        const col = scs.color || cs.color || '#ffffff';
        const stroke = dst.getAttribute('stroke');
        const fill = dst.getAttribute('fill');
        if (stroke === 'currentColor') dst.setAttribute('stroke', col);
        if (fill === 'currentColor') dst.setAttribute('fill', col);
        // If neither attribute set on root, inherit computed stroke/fill
        if (src === svgEl) {
          if (!fill && scs.fill && scs.fill !== 'rgb(0, 0, 0)' && !isTransparentColor(scs.fill)) {
            dst.setAttribute('fill', scs.fill);
          }
          if (!stroke && scs.stroke && scs.stroke !== 'none' && !isTransparentColor(scs.stroke)) {
            dst.setAttribute('stroke', scs.stroke);
          }
        }
        const sKids = src.children || [];
        const dKids = dst.children || [];
        for (let i = 0; i < Math.min(sKids.length, dKids.length); i++) {
          resolveColors(sKids[i], dKids[i]);
        }
      }
      resolveColors(svgEl, clone);
      return new XMLSerializer().serializeToString(clone);
    }

    function walk(el, parentRect, clipRect, depth) {
      if (!el || el.nodeType !== 1 || depth > 28) return null;
      const tag = el.tagName.toLowerCase();
      if (['script', 'style', 'link', 'meta', 'title', 'head', 'noscript', 'defs'].includes(tag)) return null;

      const cs = getComputedStyle(el);
      if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity) <= 0.005) return null;

      const rect = el.getBoundingClientRect();
      // Ignore zero-size elements unless they have visible non-clipped children
      const hasSize = rect.width > 0.3 && rect.height > 0.3;
      if (hasSize && isClippedOut(rect, clipRect)) return null;

      const relX = rect.left - parentRect.left;
      const relY = rect.top - parentRect.top;

      // 1. Inline SVG
      if (tag === 'svg') {
        if (!hasSize) return null;
        return {
          kind: 'svg',
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          opacity: parseFloat(cs.opacity || '1'),
          svgMarkup: serializeSvg(el),
        };
      }

      // 2. Canvas or Image
      if (tag === 'canvas' || tag === 'img') {
        if (!hasSize) return null;
        let dataUrl = null;
        if (tag === 'canvas') {
          try { dataUrl = el.toDataURL('image/png'); } catch {}
        } else if (tag === 'img' && el.complete && el.naturalWidth > 0) {
          try {
            const c = document.createElement('canvas');
            c.width = el.naturalWidth; c.height = el.naturalHeight;
            c.getContext('2d').drawImage(el, 0, 0);
            dataUrl = c.toDataURL('image/png');
          } catch {}
        }
        const assetIdx = dataUrl ? (canvasDataUrls.push(dataUrl) - 1) : -1;
        return {
          kind: 'image',
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          opacity: parseFloat(cs.opacity || '1'),
          borderRadius: [
            parsePx(cs.borderTopLeftRadius),
            parsePx(cs.borderTopRightRadius),
            parsePx(cs.borderBottomRightRadius),
            parsePx(cs.borderBottomLeftRadius),
          ],
          borders: {
            top: { w: parsePx(cs.borderTopWidth), c: cs.borderTopColor, s: cs.borderTopStyle },
            right: { w: parsePx(cs.borderRightWidth), c: cs.borderRightColor, s: cs.borderRightStyle },
            bottom: { w: parsePx(cs.borderBottomWidth), c: cs.borderBottomColor, s: cs.borderBottomStyle },
            left: { w: parsePx(cs.borderLeftWidth), c: cs.borderLeftColor, s: cs.borderLeftStyle },
          },
          boxShadow: cs.boxShadow !== 'none' ? cs.boxShadow : null,
          assetIdx,
        };
      }

      // 3. Range slider input
      if (tag === 'input' && el.type === 'range') {
        if (!hasSize) return null;
        const min = parseFloat(el.min || '0');
        const max = parseFloat(el.max || '100');
        const val = parseFloat(el.value || '50');
        const pct = max > min ? Math.max(0, Math.min(1, (val - min) / (max - min))) : 0.5;
        return {
          kind: 'range',
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          pct,
          opacity: parseFloat(cs.opacity || '1'),
        };
      }

      // 4. Checkbox toggle switch
      if (tag === 'input' && el.type === 'checkbox') {
        if (!hasSize) return null;
        return {
          kind: 'checkbox',
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          checked: !!el.checked,
          backgroundColor: cs.backgroundColor,
          borderColor: cs.borderTopColor,
          opacity: parseFloat(cs.opacity || '1'),
        };
      }

      // 5. Text/Number/Search input, textarea, select
      if ((tag === 'input' && !['hidden', 'file', 'color', 'range', 'checkbox', 'radio'].includes(el.type)) || tag === 'textarea' || tag === 'select') {
        if (!hasSize) return null;
        let displayText = '';
        let isPlaceholder = false;
        if (tag === 'select') {
          const opt = el.options && el.options[el.selectedIndex];
          displayText = opt ? opt.text : '';
        } else {
          if (el.value) displayText = el.value;
          else if (el.placeholder) { displayText = el.placeholder; isPlaceholder = true; }
        }
        return {
          kind: 'field',
          tag,
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          backgroundColor: cs.backgroundColor,
          backgroundImage: cs.backgroundImage,
          borderRadius: [
            parsePx(cs.borderTopLeftRadius),
            parsePx(cs.borderTopRightRadius),
            parsePx(cs.borderBottomRightRadius),
            parsePx(cs.borderBottomLeftRadius),
          ],
          borders: {
            top: { w: parsePx(cs.borderTopWidth), c: cs.borderTopColor, s: cs.borderTopStyle },
            right: { w: parsePx(cs.borderRightWidth), c: cs.borderRightColor, s: cs.borderRightStyle },
            bottom: { w: parsePx(cs.borderBottomWidth), c: cs.borderBottomColor, s: cs.borderBottomStyle },
            left: { w: parsePx(cs.borderLeftWidth), c: cs.borderLeftColor, s: cs.borderLeftStyle },
          },
          text: displayText,
          isPlaceholder,
          fontSize: parsePx(cs.fontSize) || 11,
          fontFamily: cs.fontFamily,
          fontWeight: cs.fontWeight,
          color: isPlaceholder ? 'rgba(150, 158, 173, 0.72)' : cs.color,
          textAlign: cs.textAlign,
          padL: parsePx(cs.paddingLeft),
          padR: parsePx(cs.paddingRight),
          padT: parsePx(cs.paddingTop),
          opacity: parseFloat(cs.opacity || '1'),
        };
      }

      // 6. Color input swatch
      if (tag === 'input' && el.type === 'color') {
        if (!hasSize) return null;
        return {
          kind: 'colorSwatch',
          name: getCleanName(el),
          x: relX,
          y: relY,
          width: rect.width,
          height: rect.height,
          value: el.value || '#E5383B',
          borderRadius: [parsePx(cs.borderTopLeftRadius), parsePx(cs.borderTopRightRadius), parsePx(cs.borderBottomRightRadius), parsePx(cs.borderBottomLeftRadius)],
        };
      }

      // Determine whether this element clips children
      const ovX = cs.overflowX;
      const ovY = cs.overflowY;
      const clips = hasSize && (
        ['hidden', 'clip', 'scroll', 'auto'].includes(ovX) ||
        ['hidden', 'clip', 'scroll', 'auto'].includes(ovY)
      );
      const nextClip = clips ? intersectClip(clipRect, rect) : clipRect;

      // Check rotation (e.g. keyframe diamonds rotate(45deg))
      let rotation = 0;
      if (cs.transform && cs.transform !== 'none' && cs.transform.startsWith('matrix(')) {
        const m = cs.transform.slice(7, -1).split(',').map(Number);
        if (m.length === 6) {
          const ang = Math.round(Math.atan2(m[1], m[0]) * 180 / Math.PI);
          if (Math.abs(ang) > 1 && Math.abs(ang) < 179) rotation = ang;
        }
      }

      // If rotated (e.g. 45deg diamond), getBoundingClientRect returns the AABB; use offsetWidth/offsetHeight + center!
      let boxX = relX, boxY = relY, boxW = rect.width, boxH = rect.height;
      if (rotation !== 0 && el.offsetWidth > 0 && el.offsetHeight > 0) {
        const cx = rect.left + rect.width / 2;
        const cy = rect.top + rect.height / 2;
        boxW = el.offsetWidth;
        boxH = el.offsetHeight;
        boxX = (cx - boxW / 2) - parentRect.left;
        boxY = (cy - boxH / 2) - parentRect.top;
      }

      const hasBg = !isTransparentColor(cs.backgroundColor) || (cs.backgroundImage && cs.backgroundImage !== 'none');
      const hasBorder = hasVisibleBorder(cs);
      const hasShadow = cs.boxShadow && cs.boxShadow !== 'none';
      const hasOutline = parsePx(cs.outlineWidth) > 0.2 && cs.outlineStyle !== 'none' && !isTransparentColor(cs.outlineColor);

      const node = {
        kind: 'box',
        tag,
        name: getCleanName(el),
        x: boxX,
        y: boxY,
        width: boxW,
        height: boxH,
        clips,
        rotation,
        opacity: parseFloat(cs.opacity || '1'),
        hasVisual: hasSize && (hasBg || hasBorder || hasShadow || hasOutline),
        backgroundColor: cs.backgroundColor,
        backgroundImage: cs.backgroundImage,
        borderRadius: [
          parsePx(cs.borderTopLeftRadius),
          parsePx(cs.borderTopRightRadius),
          parsePx(cs.borderBottomRightRadius),
          parsePx(cs.borderBottomLeftRadius),
        ],
        borders: {
          top: { w: parsePx(cs.borderTopWidth), c: cs.borderTopColor, s: cs.borderTopStyle },
          right: { w: parsePx(cs.borderRightWidth), c: cs.borderRightColor, s: cs.borderRightStyle },
          bottom: { w: parsePx(cs.borderBottomWidth), c: cs.borderBottomColor, s: cs.borderBottomStyle },
          left: { w: parsePx(cs.borderLeftWidth), c: cs.borderLeftColor, s: cs.borderLeftStyle },
        },
        outline: hasOutline ? { w: parsePx(cs.outlineWidth), c: cs.outlineColor } : null,
        boxShadow: hasShadow ? cs.boxShadow : null,
        children: [],
      };

      const childParentRect = hasSize ? rect : parentRect;

      // Check ::before
      const beforeP = extractPseudo(el, '::before', childParentRect, nextClip);
      if (beforeP) node.children.push(beforeP);

      // Walk child nodes (elements + text nodes)
      for (const child of el.childNodes) {
        if (child.nodeType === 3) {
          const rawTxt = child.textContent || '';
          const txt = rawTxt.replace(/\s+/g, ' ').trim();
          if (!txt) continue;
          const fsPx = parsePx(cs.fontSize);
          if (fsPx <= 1) continue;
          const range = document.createRange();
          range.selectNodeContents(child);
          const rects = Array.from(range.getClientRects()).filter(rr => rr.width > 0.2 && rr.height > 0.2);
          if (!rects.length) continue;
          const bb = range.getBoundingClientRect();
          if (isClippedOut(bb, nextClip)) continue;
          // Apply text-transform
          let finalTxt = txt;
          if (cs.textTransform === 'uppercase') finalTxt = finalTxt.toUpperCase();
          else if (cs.textTransform === 'lowercase') finalTxt = finalTxt.toLowerCase();
          node.children.push({
            kind: 'text',
            name: finalTxt.slice(0, 28),
            text: finalTxt,
            x: bb.left - childParentRect.left,
            y: bb.top - childParentRect.top,
            width: bb.width,
            height: bb.height,
            lineCount: rects.length,
            containerWidth: Math.max(bb.width, rect.width - parsePx(cs.paddingLeft) - parsePx(cs.paddingRight)),
            fontSize: fsPx,
            fontFamily: cs.fontFamily,
            fontWeight: cs.fontWeight,
            lineHeight: cs.lineHeight,
            letterSpacing: cs.letterSpacing,
            color: cs.color,
            textAlign: cs.textAlign,
            opacity: parseFloat(cs.opacity || '1'),
          });
        } else if (child.nodeType === 1) {
          const cNode = walk(child, childParentRect, nextClip, depth + 1);
          if (cNode) node.children.push(cNode);
        }
      }

      // Check ::after
      const afterP = extractPseudo(el, '::after', childParentRect, nextClip);
      if (afterP) node.children.push(afterP);

      // Prune completely empty non-visual containers
      if (!node.hasVisual && node.children.length === 0) return null;
      return node;
    }

    const rootClip = { left: OX, top: OY, right: OX + W, bottom: OY + H };
    const tree = walk(rootEl, { left: OX, top: OY, width: W, height: H }, rootClip, 0);
    return {
      width: W,
      height: H,
      bg: getComputedStyle(document.body).backgroundColor,
      tree,
      canvasDataUrls,
    };
  }, { rootSelector, vw, vh });

  // Save extracted canvas/img data URLs as PNG files
  const assetPaths = [];
  for (let i = 0; i < result.canvasDataUrls.length; i++) {
    const durl = result.canvasDataUrls[i];
    const m = durl && durl.match(/^data:image\/png;base64,(.+)$/);
    if (m) {
      const fn = `${screenId}_asset_${i}.png`;
      const fp = path.join(ASSETS_DIR, fn);
      fs.writeFileSync(fp, Buffer.from(m[1], 'base64'));
      assetPaths.push(fp);
    } else {
      assetPaths.push(null);
    }
  }
  delete result.canvasDataUrls;
  result.assetPaths = assetPaths;
  return result;
}

const browser = await chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
});

const screens = [];

async function capture(meta, page, rootSel, vw, vh) {
  await page.screenshot({ path: path.join(OUT_DIR, 'ref_shots', `${meta.id}.png`) });
  const dom = await extractScreenDOM(page, meta.id, rootSel, vw, vh);
  screens.push({ ...meta, dom });
  console.log(`Extracted ${meta.id} (${dom.width}x${dom.height}, assets=${dom.assetPaths.length})`);
}

// ======================================================
// A. HUB SCREENS (index.html — 392x850)
// ======================================================
const ctxMob = await browser.newContext({ viewport: { width: 392, height: 850 }, hasTouch: true, deviceScaleFactor: 2 });

// 01 Onboarding
{
  const p = await ctxMob.newPage();
  await p.goto('http://127.0.0.1:7490/index.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(900);
  await capture({ id: '01_onboarding', title: '01 · Onboarding Optimizer', pageGroup: '01 · App Hub & Navigation' }, p, '#kpOnboardOverlay', 392, 850);
  await p.close();
}

// 02 - 10 Hub Screens & Sheets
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

  await capture({ id: '02_home_dark', title: '02 · Home Hub (Dark)', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);

  // Light theme
  await p.evaluate(() => typeof setTheme === 'function' && setTheme('light'));
  await p.waitForTimeout(350);
  await capture({ id: '03_home_light', title: '03 · Home Hub (Light)', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);
  await p.evaluate(() => typeof setTheme === 'function' && setTheme('dark'));
  await p.waitForTimeout(250);

  // Templates
  await p.evaluate(() => switchTab('templates'));
  await p.waitForTimeout(500);
  await capture({ id: '04_templates', title: '04 · Templates Gallery', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);

  // Projects - Boards
  await p.evaluate(() => switchTab('projects'));
  await p.waitForTimeout(450);
  await capture({ id: '05_projects_boards', title: '05 · Projects — My Boards', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);

  // Projects - Exports
  await p.evaluate(() => typeof setLibPane === 'function' && setLibPane('exports'));
  await p.waitForTimeout(350);
  await capture({ id: '06_projects_exports', title: '06 · Projects — Exports Vault', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);

  // Settings
  await p.evaluate(() => switchTab('settings'));
  await p.waitForTimeout(400);
  await capture({ id: '07_settings', title: '07 · Settings', pageGroup: '01 · App Hub & Navigation' }, p, '.phone-screen', 392, 850);

  // New Project Sheet
  await p.evaluate(() => { switchTab('home'); openNewSheet(); });
  await p.waitForTimeout(450);
  await capture({ id: '08_sheet_new_project', title: '08 · New Project Sheet', pageGroup: '02 · Hub Sheets & Modals' }, p, '.phone-screen', 392, 850);

  // Template Preview Sheet
  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show', 'open'));
    const c = document.querySelector('#homeTplGrid .tpl-card, #allTplGrid .tpl-card');
    if (c) c.click();
  });
  await p.waitForTimeout(500);
  await capture({ id: '09_sheet_template_preview', title: '09 · Template Preview Sheet', pageGroup: '02 · Hub Sheets & Modals' }, p, '.phone-screen', 392, 850);

  // Guide Sheet
  await p.evaluate(() => {
    document.querySelectorAll('.sheet-bg.show, .sheet.open').forEach(el => el.classList.remove('show', 'open'));
    if (typeof openSheet === 'function') openSheet('guideSheet');
  });
  await p.waitForTimeout(450);
  await capture({ id: '10_sheet_guide', title: '10 · How KinePlot Works Guide', pageGroup: '02 · Hub Sheets & Modals' }, p, '.phone-screen', 392, 850);

  await p.close();
}

// ======================================================
// B. STUDIO SCREENS (studio.html — 392x850)
// ======================================================
{
  const p = await ctxMob.newPage();
  await p.addInitScript(() => { try { localStorage.setItem('kineplot_onboarded_v7', '1'); } catch {} });
  await p.goto('http://127.0.0.1:7490/studio.html', { waitUntil: 'networkidle' });
  await p.waitForTimeout(2300);
  await p.evaluate(() => {
    const t = document.getElementById('stageToast'); if (t) t.classList.remove('show');
  });
  await p.waitForTimeout(300);

  // 11 Main Studio Timeline
  await capture({ id: '11_studio_timeline', title: '11 · Studio — Multi-Track Timeline', pageGroup: '03 · Studio Workspace' }, p, '.kp-phone-screen', 392, 850);

  // 12 Selected Element + 3D Scrub Dial
  await p.evaluate(() => {
    const bar = document.querySelector('.tl-bar');
    if (bar) bar.click();
    if (typeof kpToggleDial === 'function') kpToggleDial(true);
  });
  await p.waitForTimeout(400);
  await capture({ id: '12_studio_selected_dial', title: '12 · Studio — 3D Scrub Dial & Selection', pageGroup: '03 · Studio Workspace' }, p, '.kp-phone-screen', 392, 850);
  await p.evaluate(() => { if (typeof kpToggleDial === 'function') kpToggleDial(false); });

  // 13 Add Assets Deck
  await p.evaluate(() => kpOpenTray('add'));
  await p.waitForTimeout(450);
  await capture({ id: '13_deck_add', title: '13 · Deck — Add Studio Assets', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 14 Element Studio (No selection picker)
  await p.evaluate(() => {
    // Clear selection by tapping empty canvas corner or clicking edit deck
    kpOpenTray('edit');
  });
  await p.waitForTimeout(450);
  await capture({ id: '14_deck_edit_picker', title: '14 · Deck — Element Picker', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 14b Element Studio WITH an element actively selected (full inspector sliders!)
  await p.evaluate(() => {
    const firstChip = document.querySelector('#inspectorBody button, #kpQuickInspectChips button');
    if (firstChip) firstChip.click();
  });
  await p.waitForTimeout(500);
  await capture({ id: '14b_deck_edit_inspector', title: '14b · Deck — Element Inspector (Selected)', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 15 Board & Cinema FX
  await p.evaluate(() => kpOpenTray('board'));
  await p.waitForTimeout(450);
  await capture({ id: '15_deck_board', title: '15 · Deck — Board & Cinema FX', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 16 3D Camera & Audio
  await p.evaluate(() => kpOpenTray('camera'));
  await p.waitForTimeout(450);
  await capture({ id: '16_deck_camera', title: '16 · Deck — 3D Camera & Audio', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 17 Scene Stack Layers
  await p.evaluate(() => kpOpenTray('layers'));
  await p.waitForTimeout(450);
  await capture({ id: '17_deck_layers', title: '17 · Deck — Scene Stack Layers', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 18 Project & Specs
  await p.evaluate(() => kpOpenTray('project'));
  await p.waitForTimeout(450);
  await capture({ id: '18_deck_project', title: '18 · Deck — Project & Specs', pageGroup: '04 · Studio Split-Decks' }, p, '.kp-phone-screen', 392, 850);

  // 19 Export Master Video Modal
  await p.evaluate(() => {
    if (typeof kpCloseTray === 'function') kpCloseTray();
    document.getElementById('openExportBtn')?.click();
  });
  await p.waitForTimeout(500);
  await capture({ id: '19_modal_export', title: '19 · Export Master Video Modal', pageGroup: '05 · Studio Modals & Pickers' }, p, '.kp-phone-screen', 392, 850);

  // 20 Quick Camera Settings Sheet
  await p.evaluate(() => {
    document.getElementById('exportModal')?.classList.remove('show');
    if (typeof kpOpenQuickCamSheet === 'function') kpOpenQuickCamSheet();
  });
  await p.waitForTimeout(450);
  await capture({ id: '20_sheet_quick_cam', title: '20 · Quick Camera Settings Sheet', pageGroup: '05 · Studio Modals & Pickers' }, p, '.kp-phone-screen', 392, 850);

  await p.close();
}

// ======================================================
// C. STUDIO LANDSCAPE MODE (850x392)
// ======================================================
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
  await capture({ id: '21_studio_landscape', title: '21 · Studio — Landscape Mode', pageGroup: '03 · Studio Workspace' }, p, '.kp-phone-screen', 850, 392);
  await ctxLand.close();
}

await ctxMob.close();
await browser.close();

fs.writeFileSync(path.join(OUT_DIR, 'dom_dump.json'), JSON.stringify(screens));
console.log(`SUCCESS: Extracted ${screens.length} screens into dom_dump.json`);
