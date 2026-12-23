// Prueba local de la dirección de gastos de Meraki Control: solo puede anotar gastos (sin internet; datos inventados).
// Uso: node conector/prueba-gastos.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

const AHORA = Date.parse("2026-12-23T22:00:00Z");
Date.now = () => AHORA;
const TL = "b".repeat(48);
const kv = new Map([["tok", "a".repeat(48)], ["tok_lectura", TL], ["ficha", JSON.stringify({ t: "token-falso", hasta: AHORA + 3600e3 })]]);
const env = { KV: { get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; }, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); } } };
let escritos = [];
globalThis.fetch = async (url, o = {}) => {
  url = String(url);
  if (/documents\/crm\//.test(url) && o.method === "PATCH") { escritos.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.endsWith(":commit")) { escritos.push(JSON.parse(o.body)); return new Response("{}"); }
  if (/documents\/crm/.test(url)) return new Response(JSON.stringify({ documents: [] }));
  return new Response("{}");
};
const pedir = async (ruta, cuerpo, metodo = "POST") => worker.fetch(new Request("https://x" + ruta, { method: metodo, body: cuerpo ? JSON.stringify(cuerpo) : undefined }), env, {});
const llamar = (url, nombre, args) => pedir(new URL(url).pathname, { jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: nombre, arguments: args } });
let n = 0;
const prueba = async (nombre, fn) => { escritos = []; await fn(); n++; console.log("✓ " + nombre); };

let URLG;
await prueba("con la dirección de lectura se pide la de gastos (y con otra no)", async () => {
  assert.equal((await pedir("/lectura/" + "c".repeat(48) + "/gastos", {})).status, 404);
  const j = await (await pedir("/lectura/" + TL + "/gastos", {})).json();
  assert.match(j.url, /^https:\/\/x\/gastos\/[a-f0-9]{48}$/);
  URLG = j.url;
  const j2 = await (await pedir("/lectura/" + TL + "/gastos", {})).json();
  assert.equal(j2.url, URLG); // siempre la misma
});
await prueba("la dirección de gastos anota un gasto", async () => {
  const j = await (await llamar(URLG, "anotar_gasto", { monto: 12.5, categoria: "insumos", detalle: "Navajas" })).json();
  assert.match(j.result.content[0].text, /Gasto anotado: \$12\.50/);
  assert.ok(escritos.length >= 1);
});
await prueba("la dirección de gastos no puede hacer nada más", async () => {
  for (const [h, a] of [["anotar_venta", { items: "Corte" }], ["borrar_movimiento", { id: "g_x" }], ["resumen_caja", {}], ["leo_cancelar", { fecha: "2026-12-24", hora: 10, tel: "70000011" }]]) {
    const j = await (await llamar(URLG, h, a)).json();
    assert.match(j.result.content[0].text, /solo puede anotar gastos/);
  }
  assert.equal(escritos.length, 0);
  assert.equal((await pedir(new URL(URLG).pathname, null, "GET")).status, 405);
  assert.equal((await pedir("/gastos/" + "d".repeat(48), { jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "anotar_gasto", arguments: { monto: 1 } } })).status, 404);
});
console.log(n + " pruebas pasaron");
