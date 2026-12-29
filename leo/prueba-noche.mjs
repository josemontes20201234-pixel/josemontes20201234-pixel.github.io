// Prueba local del horario de noche (Jose, 28 dic 2026): de 6 p. m. a 6 a. m. Leo sigue atendiendo, pero los avisos
// de clientes se guardan y le llegan a Jose juntos a las 6 a. m. Sin internet; datos inventados.
// Uso: node leo/prueba-noche.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker, { ChatWA } from "./src/index.js";

let ahora; Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, pasos, sistemas;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body);
    sistemas.push(JSON.stringify(b.system));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: "Listo 🦁" }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.includes(":runQuery")) return new Response("[]");
  return new Response("{}");
};
async function chat(texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente: "50370000001", nombre: "", tipo: "text", texto }) }));
  await c.alarm();
}
const ctx = { waitUntil() {} };
const cron = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctx);
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k));
const guardados = () => [...kv.keys()].filter((k) => k.startsWith("noche:"));
const sv = (ymd, h, m = 0) => Date.parse(ymd + "T00:00:00Z") + (h + 6) * 3600e3 + m * 60e3; // hora de El Salvador
const cita = { fecha: "2026-12-31", hora: 9, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" };
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]); pasos = []; sistemas = [];
  await fn(); n++; console.log("✓ " + nombre);
}

await prueba("de día: la cita nueva le llega a Jose al momento y Leo no habla de horario de noche", async () => {
  ahora = sv("2026-12-30", 10); pasos = [["apartar_cita", cita]];
  await chat("Sí, a las 9");
  assert.equal(avisos().length, 1); assert.match(avisos()[0], /📅 Nueva cita por Leo/);
  assert.equal(guardados().length, 0);
  assert.doesNotMatch(sistemas.join(" "), /HORARIO DE NOCHE/);
});
await prueba("antes del martes 29 a las 6 p. m. todavía no se guarda nada", async () => {
  ahora = sv("2026-12-28", 21); pasos = [["apartar_cita", cita]];
  await chat("Sí, a las 9");
  assert.equal(avisos().length, 1); assert.equal(guardados().length, 0);
});
await prueba("de noche: Leo aparta igual, el aviso se guarda y Leo dice que Jose contesta en la mañana", async () => {
  ahora = sv("2026-12-30", 20); pasos = [["apartar_cita", cita], ["avisar_a_jose", { motivo: "Mandó foto de un diseño" }]];
  await chat("Sí, a las 9, y le mando la foto del diseño");
  assert.equal(avisos().length, 0, "nada le llega a Jose de noche");
  assert.equal(guardados().length, 2);
  const t = sistemas.join(" ");
  assert.match(t, /HORARIO DE NOCHE/); assert.match(t, /Jose le contesta en la mañana, desde las 6 a\. m\./);
});
await prueba("a las 5:55 a. m. sigue guardado; a las 6:00 le llega todo junto en un solo aviso", async () => {
  ahora = sv("2026-12-30", 23); pasos = [["apartar_cita", cita], ["avisar_a_jose", { motivo: "Mandó foto de un diseño" }]];
  await chat("Sí, a las 9");
  ahora = sv("2026-12-31", 5, 55); await cron();
  assert.equal(avisos().length, 0); assert.equal(guardados().length, 2);
  ahora = sv("2026-12-31", 6, 0); await cron();
  assert.equal(guardados().length, 0);
  const a = avisos().filter((x) => x.includes("Buenos días"));
  assert.equal(a.length, 1);
  assert.match(a[0], /\(2\):/); assert.match(a[0], /• 📅 Nueva cita por Leo/); assert.match(a[0], /• 🦁 Leo te avisa/);
  ahora = sv("2026-12-31", 6, 5); await cron();
  assert.equal(avisos().filter((x) => x.includes("Buenos días")).length, 1, "no se repite");
});
console.log("\n" + n + " pruebas del horario de noche pasaron");
