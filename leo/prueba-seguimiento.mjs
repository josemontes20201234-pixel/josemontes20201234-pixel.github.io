// Prueba local del seguimiento, las horas libres con cejas de regalo y el anticipo de domicilio (sin internet; datos inventados).
// Uso: node leo/prueba-seguimiento.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker, { ChatWA } from "./src/index.js";

let ahora;
Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, resultados, pasos, enviados, ocupadas;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17", LEO_SEGUIMIENTO: "1", LEO_ANTICIPO: "1",
  LEO: { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }) },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body), ult = b.messages[b.messages.length - 1];
    if (Array.isArray(ult.content)) for (const c of ult.content) if (c.type === "tool_result") resultados.push(JSON.parse(c.content));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: "El corte moderno sale en $5 💈" }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.includes(":runQuery")) return new Response(JSON.stringify(ocupadas.map((id) => ({ document: { name: "x/ocupado/" + id } }))));
  if (url.includes(":commit")) return new Response("{}");
  return new Response("{}");
};
const ctx = { tareas: [], waitUntil(p) { this.tareas.push(p); } };
const cinco = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctx);
const minuto = () => worker.scheduled({ cron: "* * * * *" }, env, ctx);
async function chat(cliente, texto, nombre = "Cliente Uno") {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  kv.set("wa:ult:" + cliente, String(ahora));
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre, tipo: "text", texto, llego: ahora }) }));
  await c.alarm();
}
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
const A = "50370000011", B = "50370000022";
let n = 0;
async function prueba(nombre, fn) {
  ahora = Date.parse("2026-12-23T22:00:00Z"); // miércoles 23, 4:00 p. m.
  kv = new Map([["wa:clave", "y".repeat(24)], ["zeus:conector", "https://conector.x/mcp"], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [{ numero: "50370000001", nombre: "Mi esposa", tipo: "cercano" }] })]]);
  resultados = []; pasos = []; enviados = []; ocupadas = [];
  await fn(); n++; console.log("✓ " + nombre);
}

await prueba("preguntó precio y no apartó: a las 20 horas Leo le escribe una sola vez con un espacio libre", async () => {
  await chat(A, "¿Cuánto cuesta el corte?");
  enviados = [];
  ahora += 19 * 3600e3; await cinco();
  assert.equal(enviados.length, 0);
  ahora += 3600e3 + 60e3; await cinco(); // jueves 24, 12:01 p. m.
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].text.body, "Hola Cliente 👋 Soy Leo, de Meraki Barbershop 💈 Ayer me preguntaste por un corte. Mañana viernes todavía tengo libre a las 6:00 a. m. ¿Te lo aparto?");
  assert.match(avisos(), /🔁 Leo le dio seguimiento a Cliente Uno/);
  ahora += 3600e3; await cinco();
  assert.equal(enviados.length, 1);
});
await prueba("si apartó cita o volvió a escribir, no hay seguimiento", async () => {
  await chat(A, "¿Cuánto cuesta el corte?");
  kv.set("citas:whatsapp:" + A, JSON.stringify([{ fecha: "2026-12-26", hora: 9, resumen: "Corte", precio: 5 }]));
  await chat(B, "¿Tienen espacio?", "Cliente Dos");
  ahora += 2 * 3600e3; kv.set("wa:ult:" + B, String(ahora));
  enviados = [];
  ahora += 19 * 3600e3; await cinco();
  assert.equal(enviados.length, 0);
});
await prueba("«ofrecelas»: máximo una hora distinta por cliente, sin los que tienen cita ni los cercanos", async () => {
  ahora = Date.parse("2026-12-24T02:00:00Z"); // 8:00 p. m.
  ocupadas = ["2026-12-24_06"];
  for (const t of [A, B, "50370000001"]) { kv.set("wa:ult:" + t, String(ahora - 3600e3)); kv.set("wa:nombre:" + t, "Cliente"); }
  kv.set("citas:whatsapp:" + B, JSON.stringify([{ fecha: "2026-12-26", hora: 9 }]));
  kv.set("flojas:ofrecer", "2026-12-24");
  await minuto();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].to, "+" + A);
  assert.equal(enviados[0].text.body, "Hola Cliente 👋 Soy Leo, de Meraki Barbershop 💈 Mañana a las 7:00 a. m. me queda un espacio libre, y si lo tomás las cejas van de regalo. ¿Te lo aparto?");
  assert.match(avisos(), /Leo ofreció las horas libres de mañana, con las cejas de regalo, a: Cliente \(7:00 a\. m\.\)/);
  assert.equal(kv.get("flojas:ofrecer"), undefined);
});
await prueba("domicilio: Leo pide $3 de adelanto con el texto exacto y Jose recibe el aviso", async () => {
  pasos = [["apartar_cita", { fecha: "2026-12-26", hora: 9, nombre: "Cliente Uno", tel: "70000011", servicio: "Corte moderno", domicilio: "Apopa", direccion: "Calle de prueba 1, casa 2" }]];
  await chat(A, "Quiero corte a domicilio el sábado a las 9");
  assert.equal(resultados[0].ok, true);
  assert.match(resultados[0].nota_para_leo, /«Para apartar tu corte a domicilio te pedimos un adelanto de \$3 por transferencia\. Jose te pasa los datos por aquí y, cuando le llegue, tu cita queda confirmada ✅»/);
  assert.match(avisos(), /💵 Corte a domicilio por Leo: le pedí a Cliente Uno un adelanto de \$3 por transferencia/);
});
console.log(n + " pruebas pasaron");
