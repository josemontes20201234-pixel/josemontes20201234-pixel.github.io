// Prueba local del reporte del domingo y de las horas libres de mañana (solo para Jose; sin internet, datos inventados).
// Uso: node leo/prueba-reportes.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

let ahora, kv, meta, ocupadas;
Date.now = () => ahora;
const env = {
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v, o = {}) => { kv.set(k, String(v)); if (o.metadata) meta.set(k, o.metadata); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name, metadata: meta.get(name) })) }),
  },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
const semana = { hoy: "2026-12-27", semana: { ventas: 182.5, cortes: 34, gastos: 40 }, mes: { ventas: 640, gastos: 120 }, servicios: [["Corte moderno", 20], ["Combo el patrón", 8]], horas: [[8, 7], [15, 6]] };
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.includes("conector")) { const b = JSON.parse(o.body); if ((b.params.arguments || {}).solo === "semana") return new Response(JSON.stringify({ jsonrpc: "2.0", id: 1, result: { content: [{ type: "text", text: JSON.stringify(semana) }] } })); }
  if (url.includes(":runQuery")) return new Response(JSON.stringify(ocupadas.map((id) => ({ document: { name: "x/ocupado/" + id } }))));
  return new Response("{}");
};
const ctx = { tareas: [], waitUntil(p) { this.tareas.push(p); } };
const cinco = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctx);
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
let n = 0;
async function prueba(nombre, fn) { kv = new Map([["zeus:conector", "https://conector.x/mcp"]]); meta = new Map(); ocupadas = []; await fn(); n++; console.log("✓ " + nombre); }

await prueba("domingo 6 p. m.: semana, mes contra la meta, mejores horas y citas de Leo, una sola vez", async () => {
  ahora = Date.parse("2026-12-26T18:00:00Z"); // sábado
  kv.set("aviso:" + ahora, "x"); meta.set("aviso:" + ahora, { t: "📅 Nueva cita por Leo (whatsapp): Corte moderno" });
  ahora = Date.parse("2026-12-28T00:00:00Z"); // domingo 27, 6:00 p. m.
  await cinco();
  const a = avisos();
  assert.match(a, /📊 Tu semana en Meraki: \$182\.50 en ventas, 34 servicios y \$40\.00 de gastos\./);
  assert.match(a, /En lo que va del mes llevás \$520\.00 después de gastos \(tu meta es de \$800 a \$1,000; a día 27\)\./);
  assert.match(a, /Tus horas con más cortes: 8:00 a\. m\. \(7\), 3:00 p\. m\. \(6\)\./);
  assert.match(a, /Leo apartó 1 cita esta semana\./);
  ahora += 5 * 6e4; await cinco();
  assert.equal((avisos().match(/📊/g) || []).length, 1);
});
await prueba("8 p. m.: horas libres de mañana", async () => {
  ahora = Date.parse("2026-12-24T02:00:00Z"); // miércoles 23, 8:00 p. m.
  ocupadas = ["2026-12-24_10", "2026-12-24_14"];
  await cinco();
  assert.match(avisos(), /🕳️ Mañana jueves te quedan libres: 6:00 a\. m\., 7:00 a\. m\., 8:00 a\. m\., 9:00 a\. m\., 11:00 a\. m\., 1:00 p\. m\., 3:00 p\. m\., 4:00 p\. m\./);
});
console.log(n + " pruebas pasaron");
