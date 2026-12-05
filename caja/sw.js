/* Meraki Caja: abre aunque no haya internet (lo último que se cargó). Siempre pide primero la versión nueva. */
const CACHE = "meraki-caja-1";
const PROPIAS = u => u.pathname.startsWith("/caja/") || /^\/(icon-192|icon-512|maskable-512)\.png$/.test(u.pathname);
self.addEventListener("install", e => { self.skipWaiting(); e.waitUntil(caches.open(CACHE).then(c => c.addAll(["./", "./refs.js", "./manifest.webmanifest"])).catch(() => {})); });
self.addEventListener("activate", e => e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener("fetch", e => {
  const r = e.request, u = new URL(r.url);
  if (r.method !== "GET" || u.origin !== location.origin || !PROPIAS(u)) return; // la nube (Firebase) y lo demás, directo
  const llave = u.origin + u.pathname;
  e.respondWith(fetch(r).then(res => {
    if (res.ok) { const copia = res.clone(); caches.open(CACHE).then(c => c.put(llave, copia)); }
    return res;
  }).catch(() => caches.match(llave).then(m => m || (r.mode === "navigate" ? caches.match(new URL("./", location).href) : undefined)).then(m => m || Response.error())));
});
