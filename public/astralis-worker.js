const offlineCache = 'astralis-offline-v1';
const offlinePath = '/offline.html';

self.addEventListener('install', event => {
  event.waitUntil(caches.open(offlineCache)
    .then(cache => cache.add(new Request(offlinePath, { cache: 'reload' })))
    .then(() => self.skipWaiting()));
});

self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys
    .filter(key => (key.startsWith('astralis-offline-') || key.startsWith('goodtime-offline-')) && key !== offlineCache)
    .map(key => caches.delete(key)))).then(() => self.clients.claim()));
});

self.addEventListener('fetch', event => {
  const url = new URL(event.request.url);
  if (event.request.mode !== 'navigate' || event.request.method !== 'GET'
      || url.origin !== self.location.origin || url.pathname !== '/') return;
  event.respondWith(fetch(event.request).catch(async () =>
    await caches.match(offlinePath) || Response.error()));
});
