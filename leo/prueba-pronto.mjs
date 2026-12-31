// Prueba local: una hora libre a menos de 60 minutos no se llama «ocupada» (31 dic 2026). Sin internet; datos inventados.
// Uso: node leo/prueba-pronto.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

let ahora; Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, pasos, resultados, ocupadas, commits;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body);
    const ult = b.messages[b.messages.length - 1];
    if (Array.isArray(ult.content)) for (const c of ult.content) if (c.type === "tool_result") resultados.push(JSON.parse(c.content));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: "Listo 🦁" }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.includes(":runQuery")) return new Response(JSON.stringify(ocupadas.map((id) => ({ document: { name: "x/ocupado/" + id } }))));
  if (url.includes(":commit")) { commits.push(1); return new Response("{}"); }
  return new Response("{}");
};
async function chat(texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente: "50370000001", nombre: "", tipo: "text", texto }) }));
  await c.alarm();
}
const sv = (ymd, h, m = 0) => Date.parse(ymd + "T00:00:00Z") + (h + 6) * 3600e3 + m * 60e3;
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]); pasos = []; resultados = []; commits = [];
  ocupadas = ["2026-12-31_14"]; ahora = sv("2026-12-31", 12, 17);
  await fn(); n++; console.log("✓ " + nombre);
}
await prueba("a las 12:17, la 1:00 sale como libre pero muy pronto, no como ocupada; 2:00 ocupada; 3 y 4 libres", async () => {
  pasos = [["horas_libres", { fecha: "2026-12-31" }]];
  await chat("¿Puedo ir ahorita?");
  const r = resultados[0];
  assert.deepEqual(r.libres.map((x) => x.hora), [15, 16]);
  assert.deepEqual(r.libres_pero_muy_pronto.map((x) => x.hora), [13]);
  assert.match(r.nota_pronto, /nunca digás que están ocupadas/);
  assert.match(r.nota_pronto, /Jose le confirma si alcanza/);
});
await prueba("apartar la 1:00 a las 12:17 no se hace solo y el error dice que está LIBRE", async () => {
  pasos = [["apartar_cita", { fecha: "2026-12-31", hora: 13, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" }]];
  await chat("A la 1 entonces");
  assert.match(resultados[0].error, /Esa hora está LIBRE, pero falta menos de una hora/);
  assert.equal(commits.length, 0);
});
await prueba("una hora de verdad ocupada sigue diciendo que no está libre", async () => {
  pasos = [["apartar_cita", { fecha: "2026-12-31", hora: 14, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" }]];
  await chat("A las 2");
  assert.equal(resultados[0].error, "Esa hora ya no está libre.");
});
await prueba("con más de una hora de aviso se aparta normal", async () => {
  pasos = [["apartar_cita", { fecha: "2026-12-31", hora: 15, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" }]];
  await chat("A las 3");
  assert.equal(resultados[0].ok, true); assert.equal(commits.length, 1);
});
await prueba("la hora que ya pasó no sale en ninguna lista", async () => {
  ahora = sv("2026-12-31", 13, 20);
  pasos = [["horas_libres", { fecha: "2026-12-31" }]];
  await chat("¿Qué horas tiene?");
  assert.equal((resultados[0].libres_pero_muy_pronto || []).length, 0);
  assert.deepEqual(resultados[0].libres.map((x) => x.hora), [15, 16]);
});
console.log("\n" + n + " pruebas de horas muy pronto pasaron");
