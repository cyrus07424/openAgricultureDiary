// Service worker for Open Agriculture Diary.
//
// Scope of this first step: cache the fingerprinted static assets
// under /assets/ (their URLs change whenever the content changes, so
// cache-first is safe) to make repeat visits fast and resilient on
// weak field connections. HTML pages and API-style requests are never
// cached here: they carry per-user data and are always fetched from
// the network. Offline page viewing is a separate, later step.
var CACHE_NAME = 'oad-assets-v1';

self.addEventListener('install', function (event) {
  self.skipWaiting();
});

self.addEventListener('activate', function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(keys.map(function (key) {
        if (key !== CACHE_NAME) {
          return caches.delete(key);
        }
        return null;
      }));
    }).then(function () {
      return self.clients.claim();
    })
  );
});

self.addEventListener('fetch', function (event) {
  var request = event.request;
  if (request.method !== 'GET') {
    return;
  }
  var url = new URL(request.url);
  if (url.origin !== self.location.origin || url.pathname.indexOf('/assets/') !== 0) {
    return;
  }
  event.respondWith(
    caches.open(CACHE_NAME).then(function (cache) {
      return cache.match(request).then(function (cached) {
        if (cached) {
          return cached;
        }
        return fetch(request).then(function (response) {
          if (response && response.status === 200) {
            cache.put(request, response.clone());
          }
          return response;
        });
      });
    })
  );
});
