/* Meraki Piloto: abre aunque no haya internet. Siempre pide primero la versión nueva. No toca lo de Meraki Caja. */
const CACHE = "meraki-piloto-web-1";
const PROPIAS = u => /^\/meraki-piloto\/(index\.html|manifest\.webmanifest)?$/.test(u.pathname);
self.addEventListener("install", e => { self.skipWaiting(); e.waitUntil(caches.open(CACHE).then(c => c.addAll(["./", "./manifest.webmanifest"])).catch(() => {})); });
self.addEventListener("activate", e => e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k.startsWith("meraki-piloto-web-") && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener("fetch", e => {
  const r = e.request, u = new URL(r.url);
  if (r.method !== "GET" || u.origin !== location.origin || !PROPIAS(u)) return; // la nube (Firebase), entrar.html y lo demás, directo
  const llave = u.origin + u.pathname;
  e.respondWith(fetch(r).then(res => {
    if (res.ok) { const copia = res.clone(); caches.open(CACHE).then(c => c.put(llave, copia)); }
    return res;
  }).catch(() => caches.match(llave).then(m => m || caches.match(new URL("./", location).href)).then(m => m || Response.error())));
});
