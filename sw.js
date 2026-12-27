// Keeps a copy of the app's own files so it opens fast and offline. It never stores Google data.
// Change the number below with every release, so devices fetch the new files.
const CACHE = 'jarvis-shell-13';
const FILES = ['./', 'app.js', 'config.js', 'style.css', 'manifest.webmanifest', 'lib/ai.js', 'lib/chat.js', 'lib/claude.js', 'lib/dates.js', 'lib/files.js', 'lib/google.js', 'lib/learn.js', 'lib/lessons.js', 'lib/moodle.js', 'lib/spectrum.js', 'lib/store.js', 'lib/sync.js', 'fonts/onest.woff2', 'icons/core-180.png', 'icons/core-192.png', 'icons/core.svg'];
self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k.startsWith('jarvis-shell-') && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || new URL(e.request.url).origin !== location.origin) return;
  const key = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(caches.open(CACHE).then(c => c.match(key)).then(r => r || fetch(e.request)));
});
