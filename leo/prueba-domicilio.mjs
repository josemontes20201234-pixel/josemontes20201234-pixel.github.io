// Prueba local del corte a domicilio de Leo (sin internet: Claude, la agenda y el KV son de mentira).
// Uso: node leo/prueba-domicilio.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

Date.now = () => Date.parse("2026-12-19T16:00:00Z"); // sábado 19, 10:00 a. m. en El Salvador
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, commits, resultados, pasos, ocupadas;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body);
    const ult = b.messages[b.messages.length - 1];
    if (Array.isArray(ult.content)) for (const c of ult.content) if (c.type === "tool_result") resultados.push(JSON.parse(c.content));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: "Listo 🦁" }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.includes(":runQuery")) return new Response(JSON.stringify(ocupadas.map((id) => ({ document: { name: "x/ocupado/" + id } }))));
  if (url.includes(":commit")) { commits.push(JSON.parse(o.body)); return new Response("{}"); }
  return new Response("{}");
};
async function chat(cliente, texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "", tipo: "text", texto }) }));
  await c.alarm();
}
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]); commits = []; resultados = []; ocupadas = [];
  await fn(); n++; console.log("✓ " + nombre);
}
const cita = { fecha: "2026-12-20", hora: 9, nombre: "Mario López", tel: "77778888", servicio: "Corte moderno", domicilio: "Apopa", direccion: "Col. Valle Verde, pasaje 3, casa 12, frente a la tienda" };

await prueba("a domicilio en Apopa: suma $5, ocupa la hora siguiente y Jose ve la dirección", async () => {
  pasos = [["horas_libres", { fecha: "2026-12-20", domicilio: true }], ["apartar_cita", cita]];
  ocupadas = ["2026-12-20_07"];
  await chat("50377778888", "Quiero corte a domicilio");
  const libres = resultados[0].libres.map((x) => x.hora);
  assert.ok(!libres.includes(6), "a las 6 no: las 7 está ocupada");
  assert.ok(!libres.includes(11), "a las 11 no: de 12 a 1 es almuerzo");
  assert.ok(!libres.includes(16), "a las 4 no: a las 5 ya cerró");
  assert.ok(libres.includes(9));
  assert.equal(resultados[1].ok, true);
  assert.equal(resultados[1].precio, 10);
  const nombres = commits[0].writes.map((w) => w.update.name.split("/").slice(-2).join("/"));
  assert.deepEqual(nombres, ["citas/2026-12-20_09", "ocupado/2026-12-20_09", "ocupado/2026-12-20_10"]);
  assert.match(commits[0].writes[0].update.fields.nota.stringValue, /A domicilio en Apopa \(\+\$5\): Col\. Valle Verde/);
  assert.match(resultados[1].resumen, /a domicilio \(Apopa, \+\$5\)/);
});
await prueba("Nejapa cuesta $8 extra", async () => {
  pasos = [["apartar_cita", { ...cita, domicilio: "Nejapa" }]];
  await chat("50377778888", "Para Nejapa");
  assert.equal(resultados[0].precio, 13);
});
await prueba("San Salvador no se aparta solo: Jose confirma", async () => {
  pasos = [["apartar_cita", { ...cita, domicilio: "San Salvador" }]];
  await chat("50377778888", "Para San Salvador");
  assert.match(resultados[0].error, /usá avisar_a_jose/);
  assert.equal(commits.length, 0);
});
await prueba("sin dirección no aparta", async () => {
  pasos = [["apartar_cita", { ...cita, direccion: "" }]];
  await chat("50377778888", "Sí");
  assert.match(resultados[0].error, /Falta la dirección/);
  assert.equal(commits.length, 0);
});
await prueba("si la hora siguiente está ocupada no aparta a domicilio", async () => {
  pasos = [["apartar_cita", cita]];
  ocupadas = ["2026-12-20_10"];
  await chat("50377778888", "Sí");
  assert.match(resultados[0].error, /ya no está libre/);
});
await prueba("en la barbería sigue igual: una hora y precio normal", async () => {
  pasos = [["apartar_cita", { ...cita, domicilio: undefined, direccion: undefined, hora: 11 }]];
  await chat("50377778888", "Sí");
  assert.equal(resultados[0].precio, 5);
  assert.equal(commits[0].writes.length, 2);
});
console.log(n + " pruebas pasaron");
