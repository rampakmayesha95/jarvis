// Keeps a copy of the app's own files so it can open offline. Never stores Google data.
const CACHE = 'jarvis-shell-1';
const FILES = ['./', 'app.js', 'config.js', 'style.css', 'manifest.webmanifest', 'icons/icon-192.png'];
self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(
  caches.keys().then(ks => Promise.all(ks.filter(k => k.startsWith('jarvis-shell-') && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin) return;
  // The sign-in return address can hold private details, so only the plain page is cached.
  const key = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(fetch(e.request, { cache: 'no-cache' }).then(async r => {
    if (r.ok && !url.search) await (await caches.open(CACHE)).put(key, r.clone());
    return r;
  }).catch(async () => (await caches.match(key)) || Response.error()));
});
