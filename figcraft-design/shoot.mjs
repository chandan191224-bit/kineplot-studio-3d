import { createRequire } from 'node:module'; const require=createRequire('C:/Users/chand/Desktop/clausd/opencode-studio/tools/'); const { chromium } = require('playwright-core');
const b = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const targets = [['hub-desktop','http://127.0.0.1:7490/index.html',1440,900],['hub-mobile','http://127.0.0.1:7490/index.html',392,850],['studio-mobile','http://127.0.0.1:7490/studio.html',392,850],['studio-desktop','http://127.0.0.1:7490/studio.html',1440,900]];
for (const [n,u,w,h] of targets){
  const c = await b.newContext({ viewport:{width:w,height:h}, hasTouch:n.includes('mobile') });
  const p = await c.newPage(); const errs=[]; p.on('pageerror',e=>errs.push(String(e)));
  await p.goto(u); await p.waitForTimeout(3000);
  await p.screenshot({path:`shots/${n}.png`});
  console.log(n, errs.slice(0,3));
  await c.close();
}
await b.close();

