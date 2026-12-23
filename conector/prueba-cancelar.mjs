// Prueba local de leo_cancelar: Leo solo puede cancelar la cita del mismo número (sin internet; datos inventados).
// Uso: node conector/prueba-cancelar.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

const AHORA = Date.parse("2026-12-23T22:00:00Z");
Date.now = () => AHORA;
const TOK = "a".repeat(48);
const kv = new Map([["tok", TOK], ["ficha", JSON.stringify({ t: "token-falso", hasta: AHORA + 3600e3 })]]);
const env = { KV: { get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; }, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); } } };
const str = (v) => ({ stringValue: String(v) });
const CITAS = { "2026-12-24_10": { nombre: str("Cliente Uno"), tel: str("70000011"), servicio: str("Corte moderno"), nota: str(""), cuando: { timestampValue: "2026-12-24T16:00:00Z" } },
  "2026-12-24_13": { nombre: str("Cliente Dos"), tel: str("70000022"), servicio: str("Corte"), nota: str("🏠 A domicilio en Apopa"), cuando: { timestampValue: "2026-12-24T19:00:00Z" } } };
let commits = [];
globalThis.fetch = async (url, o = {}) => {
  url = String(url);
  if (url.endsWith(":commit")) { commits.push(JSON.parse(o.body)); return new Response("{}"); }
  const m = url.match(/documents\/citas\/([0-9-]+_\d\d)$/);
  if (m) return CITAS[m[1]] ? new Response(JSON.stringify({ name: "x/citas/" + m[1], fields: CITAS[m[1]] })) : new Response("{}", { status: 404 });
  return new Response("{}", { status: 404 });
};
const llamar = async (args) => {
  const r = await worker.fetch(new Request("https://x/mcp/" + TOK, { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "leo_cancelar", arguments: args } }) }), env, {});
  return JSON.parse((await r.json()).result.content[0].text);
};
let n = 0;
const prueba = async (nombre, fn) => { commits = []; await fn(); n++; console.log("✓ " + nombre); };

await prueba("no cancela la cita de otro número", async () => {
  const r = await llamar({ fecha: "2026-12-24", hora: 10, tel: "50370000022" });
  assert.equal(r.ok, false); assert.equal(commits.length, 0);
});
await prueba("cancela la suya y libera la hora", async () => {
  const r = await llamar({ fecha: "2026-12-24", hora: 10, tel: "50370000011" });
  assert.equal(r.ok, true);
  assert.deepEqual(commits[0].writes.map((w) => w.delete.split("/").slice(-2).join("/")), ["citas/2026-12-24_10", "ocupado/2026-12-24_10"]);
});
await prueba("a domicilio libera también la hora siguiente", async () => {
  const r = await llamar({ fecha: "2026-12-24", hora: 13, tel: "70000022" });
  assert.equal(r.ok, true);
  assert.equal(commits[0].writes.length, 3);
});
await prueba("sin cita a esa hora no hace nada", async () => {
  const r = await llamar({ fecha: "2026-12-24", hora: 9, tel: "70000011" });
  assert.equal(r.ok, false); assert.equal(commits.length, 0);
});
await prueba("la dirección de solo lectura no puede cancelar", async () => {
  kv.set("tok_lectura", "b".repeat(48));
  const r = await worker.fetch(new Request("https://x/lectura/" + "b".repeat(48), { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "leo_cancelar", arguments: { fecha: "2026-12-24", hora: 10, tel: "70000011" } } }) }), env, {});
  assert.match((await r.json()).result.content[0].text, /solo puede leer/); assert.equal(commits.length, 0);
});
console.log(n + " pruebas pasaron");
