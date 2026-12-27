// The old web version of LastStats installed a service worker that serves its pages from cache.
// Browsers that still have it load this file, which empties those caches and removes itself.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    for (const key of await caches.keys()) {
      if (key.startsWith('laststats-') || key.startsWith('flutter-')) await caches.delete(key);
    }
    await self.registration.unregister();
    for (const page of await self.clients.matchAll({ type: 'window' })) page.navigate(page.url);
  })());
});
