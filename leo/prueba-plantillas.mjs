// Prueba local del aviso a Jose cuando Meta revisa los 6 mensajes de usted (sin internet).
// Uso: node leo/prueba-plantillas.mjs
import assert from "node:assert/strict";
import { revisarPlantillasUsted } from "./src/index.js";

const kv = new Map();
const env = { LEO: { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); }, list: async () => ({ keys: [] }) } };
let estados = {}, pedidos = 0;
globalThis.fetch = async (url) => {
  url = String(url);
  if (url.includes("/phoneNumbers")) return new Response(JSON.stringify({ items: [{ phoneNumber: "+50360618603", wabaId: "W1" }] }));
  const m = url.match(/templates\/W1\/(\w+)\/es$/);
  if (m) { pedidos++; return new Response(JSON.stringify({ name: m[1], status: estados[m[1]] || "PENDING", reason: estados[m[1]] === "REJECTED" ? "INVALID_FORMAT" : "NONE" })); }
  return new Response("{}", { status: 404 });
};
const avisos = () => [...kv.keys()].filter((k) => k.startsWith("aviso:") && k !== "aviso:ultimo").map((k) => kv.get(k));
const t = (min) => Date.parse("2026-12-28T15:" + String(min).padStart(2, "0") + ":00Z");
let n = 0;
async function prueba(nombre, fn) { await fn(); n++; console.log("✓ " + nombre); }

kv.set("wa:clave", "clave-prueba");
await prueba("sin haberlos mandado no revisa nada", async () => {
  await revisarPlantillasUsted(env, t(3)); assert.equal(pedidos, 0);
});
kv.set("plantillas:usted:hecho", "x");
await prueba("fuera del minuto 3, 18, 33 o 48 no revisa", async () => {
  await revisarPlantillasUsted(env, t(4)); assert.equal(pedidos, 0);
});
await prueba("todos en revisión: guarda el estado y no le avisa nada a Jose", async () => {
  await revisarPlantillasUsted(env, t(3));
  assert.equal(pedidos, 6); assert.equal(avisos().length, 0);
  assert.equal(JSON.parse(kv.get("plantillas:usted:estado")).meraki_vuelta_u.status, "PENDING");
});
await prueba("sin cambios no escribe ni avisa", async () => {
  const antes = kv.get("plantillas:usted:estado"); await revisarPlantillasUsted(env, t(18));
  assert.equal(kv.get("plantillas:usted:estado"), antes); assert.equal(avisos().length, 0);
});
await prueba("aprueba dos y rechaza uno: un solo aviso a Jose con los tres", async () => {
  estados = { meraki_recordatorio_u: "APPROVED", meraki_espera_u: "APPROVED", meraki_resena_u: "REJECTED" };
  await revisarPlantillasUsted(env, t(33));
  const a = avisos(); assert.equal(a.length, 1);
  assert.match(a[0], /Meta aprobó recordatorio de cita, lista de espera/);
  assert.match(a[0], /Meta no aprobó reseña de Google \(INVALID_FORMAT\)/);
  assert.match(a[0], /Siguen en revisión: 3/);
});
await prueba("ya no pregunta por los que Meta ya decidió", async () => {
  pedidos = 0; await revisarPlantillasUsted(env, t(48)); assert.equal(pedidos, 3); assert.equal(avisos().length, 1);
});
await prueba("cuando responde por los 6, avisa y deja de revisar", async () => {
  estados = Object.fromEntries(["meraki_vuelta_u", "meraki_recordatorio_u", "meraki_resena_u", "meraki_cumple_u", "meraki_espera_u", "meraki_tarjeta_antes_u"].map((k) => [k, estados[k] || "APPROVED"]));
  await new Promise((r) => setTimeout(r, 2));
  await revisarPlantillasUsted(env, t(3) + 3600e3);
  const a = avisos(); assert.equal(a.length, 2); assert.match(a.at(-1), /Ya respondió por los 6/);
  assert.equal(kv.get("plantillas:usted:fin"), "1");
  pedidos = 0; await revisarPlantillasUsted(env, t(18) + 3600e3); assert.equal(pedidos, 0);
});
console.log(n + " pruebas pasaron");
