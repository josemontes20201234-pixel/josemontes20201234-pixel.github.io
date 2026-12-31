// Prueba local del freno de bucles de WhatsApp (30 dic 2026) y de que el 1 de enero cerrado no se aparta.
// Sin internet; datos inventados. Uso: node leo/prueba-bucle.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

let ahora; Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, escrituras, llamadas, pasos, resultados;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { escrituras++; kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.anthropic.com/")) {
    llamadas++;
    const b = JSON.parse(o.body);
    const ult = b.messages[b.messages.length - 1];
    if (Array.isArray(ult.content)) for (const c of ult.content) if (c.type === "tool_result") resultados.push(JSON.parse(c.content));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: "Listo 🦁" }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.includes(":runQuery")) return new Response("[]");
  return new Response("{}");
};
const dos = new Map(); // un Durable Object por número, como en Cloudflare
const chatDO = (cliente) => { if (!dos.has(cliente)) dos.set(cliente, new Map()); const g = dos.get(cliente); return new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env); };
async function tanda(texto, cliente = "50370000009") {
  const c = chatDO(cliente);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "Banco Prueba", tipo: "text", texto }) }));
  await c.alarm();
}
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k));
const sv = (ymd, h, m = 0) => Date.parse(ymd + "T00:00:00Z") + (h + 6) * 3600e3 + m * 60e3;
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })], ["ajustes:horario", JSON.stringify([{ id: "a1", tipo: "cerrado", desde: "2027-01-01", hasta: "2027-01-01", hora: "" }])]]);
  dos.clear(); escrituras = 0; llamadas = 0; pasos = []; resultados = [];
  await fn(); n++; console.log("✓ " + nombre);
}

await prueba("un cliente normal (5 tandas en 15 min) siempre recibe respuesta", async () => {
  for (let i = 0; i < 5; i++) { ahora = sv("2026-12-31", 10, i * 3); await tanda("Hola, ¿precio del corte?"); }
  assert.equal(llamadas, 5); assert.equal(avisos().length, 0);
});
await prueba("respuesta automática en bucle: a la 8.ª tanda Leo se detiene 6 horas y avisa una sola vez", async () => {
  for (let i = 0; i < 60; i++) { ahora = sv("2026-12-31", 10) + i * 40e3; await tanda("Bienvenido a Banco Prueba, elija una opción"); }
  assert.equal(llamadas, 7, "Leo contestó solo 7 veces");
  const a = avisos().filter((x) => x.includes("🔁"));
  assert.equal(a.length, 1); assert.match(a[0], /dejó de contestarle por 6 horas/);
  assert.ok(escrituras < 40, "escrituras de KV: " + escrituras);
  ahora = sv("2026-12-31", 16, 30); await tanda("Hola de nuevo");
  assert.equal(llamadas, 8, "después de 6 horas vuelve a contestar");
});
await prueba("un número en bucle no frena a los demás", async () => {
  for (let i = 0; i < 10; i++) { ahora = sv("2026-12-31", 11) + i * 30e3; await tanda("menú automático"); }
  const antes = llamadas;
  ahora = sv("2026-12-31", 11, 10); await tanda("Quiero cita", "50370000010");
  assert.equal(llamadas, antes + 1);
});
await prueba("el 1 de enero (cerrado en el Horario especial) Leo no aparta", async () => {
  ahora = sv("2026-12-31", 9);
  pasos = [["apartar_cita", { fecha: "2027-01-01", hora: 9, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" }]];
  await tanda("Quiero cita el 1 de enero a las 9", "50370000012");
  assert.ok(resultados[0] && resultados[0].error, "debe dar error");
});
console.log("\n" + n + " pruebas del freno de bucles pasaron");
