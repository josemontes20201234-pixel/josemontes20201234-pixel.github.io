// Prueba local de la lista de espera y la cancelación por WhatsApp (sin internet; datos de prueba inventados).
// Uso: node leo/prueba-espera.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker, { ChatWA } from "./src/index.js";

let ahora = Date.parse("2026-12-23T22:00:00Z"); // martes 23, 4:00 p. m. en El Salvador
Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
const HOOK = "h".repeat(32);
let kv, commits, resultados, pasos, ocupadas, enviados, cancelados, citasManana;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha(HOOK), LEO_TOPE: "17",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
const rpc = (obj) => new Response(JSON.stringify({ jsonrpc: "2.0", id: 1, result: { content: [{ type: "text", text: JSON.stringify(obj) }] } }));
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
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.includes("conector")) {
    const b = JSON.parse(o.body), a = b.params.arguments || {};
    if (b.params.name === "leo_cancelar") { cancelados.push(a); ocupadas = ocupadas.filter((x) => x !== a.fecha + "_" + String(a.hora).padStart(2, "0")); return rpc({ ok: true, nombre: "Cliente Uno", servicio: "Corte moderno" }); }
    if (b.params.name === "leo_mensajes") return rpc({ citas_manana: citasManana, vuelta: [], atendidos: [], cumple: [] });
  }
  if (url.includes(":runQuery")) return new Response(JSON.stringify(ocupadas.map((id) => ({ document: { name: "x/ocupado/" + id } }))));
  if (url.includes(":commit")) { commits.push(JSON.parse(o.body)); return new Response("{}"); }
  return new Response("{}");
};
const ctxW = { tareas: [], waitUntil(p) { this.tareas.push(p); } };
async function chat(cliente, texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "", tipo: "text", texto, llego: ahora }) }));
  await c.alarm();
}
const boton = (from, titulo) => worker.fetch(new Request("https://x/whatsapp/" + HOOK, { method: "POST", body: JSON.stringify({
  type: "whatsapp.inbound_message.received", whatsappInboundMessage: { id: "m" + Math.random(), from: "+" + from, to: "+50360618603", type: "interactive", interactive: { type: "button_reply", button_reply: { id: "b", title: titulo } }, customerProfile: { name: "Perfil" } } }) }), env, ctxW)
  .then(async (r) => { await Promise.all(ctxW.tareas.splice(0)); return r; });
const minuto = () => worker.scheduled({ cron: "* * * * *" }, env, ctxW);
const cinco = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctxW);
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
const A = "50370000011", B = "50370000022", C = "50370000033";
let n = 0;
async function prueba(nombre, fn) {
  ahora = Date.parse("2026-12-23T22:00:00Z");
  kv = new Map([["wa:clave", "y".repeat(24)], ["zeus:conector", "https://conector.x/mcp"], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]);
  commits = []; resultados = []; ocupadas = ["2026-12-24_10"]; enviados = []; cancelados = []; citasManana = [];
  await fn(); n++; console.log("✓ " + nombre);
}

await prueba("hora llena: Leo anota al cliente en la lista de espera y le avisa a Jose", async () => {
  pasos = [["lista_de_espera", { fecha: "2026-12-24", hora: 10, nombre: "Cliente Dos", servicio: "Corte moderno" }]];
  await chat(B, "Quiero mañana a las 10");
  assert.equal(resultados[0].ok, true);
  assert.equal(JSON.parse(kv.get("espera:2026-12-24_10"))[0].tel, B);
  assert.match(avisos(), /Cliente Dos quedó en la lista de espera para jueves 2026-12-24 a las 10:00 a\. m\./);
});

await prueba("cancelación: solo la del mismo número; se libera la hora y Leo se la ofrece al primero de la lista", async () => {
  kv.set("espera:2026-12-24_10", JSON.stringify([{ tel: B, nombre: "Cliente Dos", servicio: "Corte moderno" }]));
  kv.set("wa:ult:" + B, String(ahora - 3600e3));
  pasos = [["cancelar_cita", { fecha: "2026-12-24", hora: 10 }]];
  await chat(A, "No voy a poder llegar mañana");
  assert.deepEqual(cancelados[0], { fecha: "2026-12-24", hora: 10, tel: A });
  assert.equal(resultados[0].ok, true);
  const of = enviados.find((e) => e.to === "+" + B);
  assert.equal(of.interactive.body.text, "¡Hola Cliente! 👋 Soy Leo, de Meraki Barbershop 💈 Se liberó el espacio de mañana jueves a las 10:00 a. m. que querías. ¿Te lo aparto?");
  assert.deepEqual(of.interactive.action.buttons.map((b) => b.reply.title), ["Sí, apartámela", "No, gracias"]);
  assert.match(avisos(), /❌ Cliente Uno canceló su cita del jueves 2026-12-24 a las 10:00 a\. m\..*Leo ya le ofreció el espacio a Cliente Dos/);
});

await prueba("«Sí, apartámela»: Leo aparta la hora, le confirma al cliente y le avisa a Jose", async () => {
  ocupadas = [];
  kv.set("espera:oferta:" + B, JSON.stringify({ fecha: "2026-12-24", hora: 10, nombre: "Cliente Dos", servicio: "Corte moderno", hasta: ahora + 30 * 6e4 }));
  await boton(B, "Sí, apartámela");
  assert.equal(commits.length, 1);
  assert.equal(commits[0].writes[0].update.fields.nombre.stringValue, "Cliente Dos");
  assert.match(enviados.at(-1).text.body, /^¡Listo, Cliente! ✅ Te aparté mañana jueves a las 10:00 a\. m\./);
  assert.match(avisos(), /Nueva cita por Leo \(lista de espera\)/);
  assert.equal(kv.get("espera:oferta:" + B), undefined);
});

await prueba("sin respuesta en 30 minutos: pasa al siguiente; «No, gracias» también", async () => {
  ocupadas = [];
  kv.set("espera:2026-12-24_10", JSON.stringify([{ tel: C, nombre: "Cliente Tres", servicio: "Corte clásico" }]));
  kv.set("espera:oferta:" + B, JSON.stringify({ fecha: "2026-12-24", hora: 10, nombre: "Cliente Dos", hasta: ahora + 30 * 6e4 }));
  kv.set("espera:activas", JSON.stringify([B]));
  kv.set("wa:ult:" + C, String(ahora));
  ahora += 20 * 6e4; await minuto();
  assert.equal(enviados.length, 0);
  ahora += 11 * 6e4; await minuto();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].to, "+" + C);
  assert.deepEqual(JSON.parse(kv.get("espera:activas")), [C]);
  await boton(C, "No, gracias");
  assert.equal(enviados.at(-1).text.body, "¡Va, sin problema! Aquí estamos cuando querás 💈🦁");
  assert.equal(commits.length, 0);
});

await prueba("si el de la lista no escribió en 24 h, Leo no le escribe y le avisa a Jose", async () => {
  ocupadas = [];
  kv.set("espera:2026-12-24_10", JSON.stringify([{ tel: C, nombre: "Cliente Tres" }]));
  kv.set("espera:oferta:" + B, JSON.stringify({ fecha: "2026-12-24", hora: 10, nombre: "Cliente Dos", hasta: ahora - 1 }));
  kv.set("espera:activas", JSON.stringify([B]));
  await minuto();
  assert.equal(enviados.length, 0);
  assert.match(avisos(), /En la lista de espera estaba Cliente Tres, pero Leo no le puede escribir/);
});

await prueba("«Ahí estaré» confirma; a las 8 p. m. Jose sabe quién no confirmó (sin quitarle la hora)", async () => {
  citasManana = [{ id: "2026-12-24_09", nombre: "Cliente Uno", tel: A, t: Date.parse("2026-12-24T15:00:00Z") }, { id: "2026-12-24_10", nombre: "Cliente Dos", tel: B, t: Date.parse("2026-12-24T16:00:00Z") }];
  for (const c of citasManana) { kv.set("rec:" + c.id, "1"); kv.set("rec:tel:" + c.tel, c.id); }
  await boton(A, "Ahí estaré");
  ahora = Date.parse("2026-12-24T02:00:00Z"); // 8:00 p. m.
  await cinco();
  assert.match(avisos(), /Todavía no confirmaron su cita de mañana: Cliente Dos \(10:00 a\. m\.\)\. Leo no les quitó la hora\./);
  assert.doesNotMatch(avisos(), /Cliente Uno \(9/);
  assert.equal(commits.length, 0);
});

console.log(n + " pruebas pasaron");
