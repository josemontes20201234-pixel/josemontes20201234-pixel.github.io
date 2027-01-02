// Prueba local: Leo atiende como Departamento de Ventas a las empresas que escriben por WhatsApp (2 ene 2027).
// Sin internet; datos inventados. Uso: node leo/prueba-empresas.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

Date.now = () => Date.parse("2027-01-05T16:00:00Z"); // martes 5, 10:00 a. m.
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, sistemas, herramientas;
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
    sistemas.push(JSON.stringify(b.system)); herramientas = (b.tools || []).map((t) => t.name);
    return new Response(JSON.stringify({ model: b.model, content: [{ type: "text", text: "Listo" }], stop_reason: "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  return new Response("[]");
};
async function chat(cliente, texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "", tipo: "text", texto }) }));
  await c.alarm();
}
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [{ numero: "50370000099", tipo: "conocido", nombre: "Amigo Prueba" }] })]]); sistemas = [];
  delete env.LEO_EMPRESAS;
  await fn(); n++; console.log("✓ " + nombre);
}
await prueba("por WhatsApp Leo sabe atender empresas como Departamento de Ventas, con los precios de la propuesta", async () => {
  await chat("50370000001", "Buenas, hablo de Empresa Prueba, nos interesan los cortes para nuestros empleados");
  const t = sistemas.join(" ");
  assert.match(t, /Le saluda el Departamento de Ventas de Meraki Barbershop/);
  assert.match(t, /\$6 por persona, por visita/); assert.match(t, /corte y barba \$9 por persona/);
  assert.match(t, /De 8 a 10 personas por visita/); assert.match(t, /Apopa, Nejapa y Tonacatepeque/);
  assert.match(t, /si te preguntan si sos una persona o un asistente automático, decí la verdad/);
  assert.match(t, /no prometás comprobante de crédito fiscal/); assert.match(t, /Nunca le escribás primero a una empresa/);
  assert.match(t, /Empresa interesada: /);
});
await prueba("con LEO_EMPRESAS=0 no se agrega", async () => {
  env.LEO_EMPRESAS = "0";
  await chat("50370000001", "Hola");
  assert.doesNotMatch(sistemas.join(" "), /Departamento de Ventas/);
});
await prueba("a un conocido de Jose no le habla como departamento de ventas", async () => {
  await chat("50370000099", "Hola, ¿cómo está?");
  assert.doesNotMatch(sistemas.join(" "), /Departamento de Ventas/);
});
console.log("\n" + n + " pruebas de empresas pasaron");
