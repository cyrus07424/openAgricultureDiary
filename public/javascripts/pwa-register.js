// Registers the service worker (see public/service-worker.js).
// Kept dependency-free and defensive: PWA support must never break
// the normal page flow.
(function () {
  if (!('serviceWorker' in navigator)) {
    return;
  }
  window.addEventListener('load', function () {
    navigator.serviceWorker.register('/service-worker.js').catch(function () {
      // Registration failures (unsupported browser, non-secure
      // context, ...) are non-fatal by design.
    });
  });
})();
