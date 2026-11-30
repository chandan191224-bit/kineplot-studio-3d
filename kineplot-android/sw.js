const CACHE_NAME = 'kineplot-shell-v20';
const APP_ASSETS = [
  './',
  './index.html',
  './studio.html',
  './manifest.json',
  './icon.svg',
  './icon-192.png',
  './icon-512.png',
  './icon-maskable-512.png',
  './vendor/mp4-muxer.js'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(APP_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  const isShellHtml =
    url.pathname.endsWith('/index.html') ||
    url.pathname.endsWith('/studio.html') ||
    url.pathname === '/' ||
    url.pathname.endsWith('/');

  if (isShellHtml) {
    // Network-first for HTML so updates appear immediately; fallback to cache offline
    event.respondWith(
      fetch(req).then((fresh) => {
        if (fresh && fresh.ok) {
          const copy = fresh.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req.url.split('?')[0], copy));
        }
        return fresh;
      }).catch(() => caches.match(req, { ignoreSearch: true })
        .then((cached) => cached || caches.match('./index.html', { ignoreSearch: true })))
    );
    return;
  }

  event.respondWith(
    caches.match(req).then((cached) => {
      if (cached) return cached;
      return fetch(req).then((resp) => {
        if (resp && resp.ok) {
          const copy = resp.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, copy));
        }
        return resp;
      });
    })
  );
});
