// Prueba local del aviso a Jose una hora antes de cada cita (sin internet). Uso: node leo/prueba-aviso-cita.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

let ahora, kv, enviados, citas, pedidos;
Date.now = () => ahora;
const env = {
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.includes("conector")) {
    const b = JSON.parse(o.body);
    if (b.params && b.params.name === "leo_mensajes") { pedidos.push(b.params.arguments); return new Response(JSON.stringify({ jsonrpc: "2.0", id: 1, result: { content: [{ type: "text", text: JSON.stringify({ hoy: "2026-12-24", citas_hoy: citas }) }] } })); }
  }
  return new Response("{}");
};
const ctx = { tareas: [], waitUntil(p) { this.tareas.push(p); } };
const cron = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctx);
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k));
const T10 = Date.parse("2026-12-24T16:00:00Z"); // jueves 24, 10:00 a. m. en El Salvador
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["zeus:conector", "https://conector.x/mcp"]]); enviados = []; pedidos = [];
  citas = [{ id: "2026-12-24_10", nombre: "Cliente De Prueba", tel: "50370000002", servicio: "Corte moderno", nota: "", t: T10 }];
  await fn(); n++; console.log("✓ " + nombre);
}

await prueba("a las 8:55 todavía no avisa; a las 9:00 avisa una sola vez y no le escribe al cliente", async () => {
  ahora = T10 - 65 * 60000; await cron(); assert.equal(avisos().length, 0);
  assert.deepEqual(pedidos[0], { solo: "citas_hoy" });
  ahora = T10 - 60 * 60000; await cron();
  assert.equal(avisos().length, 1);
  assert.match(avisos()[0], /⏰ En una hora \(10:00 a\. m\.\) tenés cita: Cliente De Prueba · Corte moderno\./);
  ahora = T10 - 55 * 60000; await cron(); ahora = T10 - 50 * 60000; await cron();
  assert.equal(avisos().length, 1);
  assert.equal(enviados.length, 0);
});

await prueba("cita apartada con menos de una hora: avisa con los minutos que faltan; ya pasada no avisa", async () => {
  ahora = T10 - 25 * 60000; await cron();
  assert.match(avisos()[0], /⏰ En 25 minutos \(10:00 a\. m\.\)/);
  kv.clear(); kv.set("zeus:conector", "https://conector.x/mcp"); ahora = T10 + 60000; await cron();
  assert.equal(avisos().length, 0);
});

await prueba("a domicilio: el aviso lleva la dirección", async () => {
  citas[0].nota = "🏠 A domicilio en Nejapa (+$5): Calle de prueba 1. Ocupa también la hora siguiente.";
  ahora = T10 - 60 * 60000; await cron();
  assert.match(avisos()[0], /Corte moderno\. 🏠 A domicilio en Nejapa \(\+\$5\): Calle de prueba 1\./);
});

await prueba("de noche no pregunta la agenda", async () => {
  ahora = Date.parse("2026-12-24T04:00:00Z"); await cron(); // 10 p. m.
  assert.equal(pedidos.length, 0);
});

console.log(n + " pruebas pasaron");
