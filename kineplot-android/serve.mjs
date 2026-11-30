import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const isLan = process.argv.includes('--lan');
const port = Number(process.env.PORT || 7490);
const host = isLan ? '0.0.0.0' : '127.0.0.1';

const MIME = {
  '.html':        'text/html; charset=utf-8',
  '.json':        'application/json; charset=utf-8',
  '.webmanifest': 'application/manifest+json; charset=utf-8',
  '.svg':         'image/svg+xml',
  '.js':          'application/javascript; charset=utf-8',
  '.mjs':         'application/javascript; charset=utf-8',
  '.css':         'text/css; charset=utf-8',
  '.png':         'image/png',
  '.jpg':         'image/jpeg',
  '.jpeg':        'image/jpeg',
  '.webp':        'image/webp',
  '.mp4':         'video/mp4',
  '.webm':        'video/webm',
  '.woff2':       'font/woff2',
  '.ico':         'image/x-icon'
};

const server = http.createServer((req, res) => {
  const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
  const rel = urlPath === '/' ? 'index.html' : urlPath.replace(/^\/+/, '');
  const full = path.resolve(__dirname, rel);
  if (!full.startsWith(__dirname) || !fs.existsSync(full) || fs.statSync(full).isDirectory()) {
    res.writeHead(404);
    res.end('Not found');
    return;
  }
  const ext = path.extname(full).toLowerCase();
  const headers = {
    'Content-Type': MIME[ext] || 'application/octet-stream',
    'Cache-Control': 'no-cache'
  };
  if (rel === 'sw.js') {
    headers['Service-Worker-Allowed'] = '/';
  }
  res.writeHead(200, headers);
  fs.createReadStream(full).pipe(res);
});

server.listen(port, host, () => {
  console.log(`\n  KinePlot Android App running!`);
  console.log(`  PC:    http://127.0.0.1:${port}/`);
  if (isLan) {
    const nets = os.networkInterfaces();
    for (const addrs of Object.values(nets)) {
      for (const a of addrs || []) {
        if (a.family === 'IPv4' && !a.internal) {
          console.log(`  Phone: http://${a.address}:${port}/?app=1`);
        }
      }
    }
  }
  console.log(`\n  Press Ctrl+C or close this window to stop.\n`);
});
