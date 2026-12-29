// Prueba local de los extras de líneas y diseños (Jose, 28 dic 2026). Sin internet; datos inventados.
// Uso: node leo/prueba-disenos.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

Date.now = () => Date.parse("2026-12-19T16:00:00Z"); // sábado 19, 10:00 a. m. en El Salvador
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, commits, resultados, pasos, ocupadas, sistemas = [];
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
    sistemas.push(JSON.stringify(b.system));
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
  kv = new Map([["wa:clave", "y".repeat(24)], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]); commits = []; resultados = []; ocupadas = []; sistemas = [];
  await fn(); n++; console.log("✓ " + nombre);
}
const cita = { fecha: "2026-12-20", hora: 9, nombre: "Cliente Prueba", tel: "70000001", servicio: "Corte moderno" };

await prueba("Leo conoce los extras, sus precios y las reglas del diseño en el pelo", async () => {
  pasos = [];
  await chat("50370000001", "Quiero un corte moderno con un diseño");
  const t = sistemas.join(" ");
  for (const x of ["Corte de ceja $1.25", "Líneas clásicas $2.00", "Diseño básico $3.00", "Freestyle intermedio $4.50", "Arte VIP (3D/sombras) $6.50"]) assert.ok(t.includes(x), x);
  assert.match(t, /preguntale si lo quiere en el pelo o en la barba/);
  assert.match(t, /pedile una foto del diseño/);
  assert.match(t, /va de \$2\.00 a \$6\.50 aparte del corte/);
  assert.match(t, /Líneas clásicas, Diseño básico, Freestyle intermedio, Arte VIP/);
  assert.match(t, /solo quiere retocarlas, normalmente es Líneas clásicas \(\$2\.00\)/);
  assert.match(t, /PRECIOS PRIMERO: .*contestá eso primero, en ese mismo mensaje y antes de pedirle la hora/);
  assert.match(t, /Corte moderno \+ diseño básico \+ líneas clásicas: \$10\.00/);
  assert.match(t, /NO REPITÁS: /);
  assert.match(t, /Nunca digás que un diseño o una línea va incluido en un corte/);
  assert.match(t, /Nunca digás «quedamos así»/);
});
await prueba("corte moderno con líneas clásicas: suma $2 en la misma cita y queda en la nota", async () => {
  pasos = [["apartar_cita", { ...cita, extra: "Líneas clásicas" }]];
  await chat("50370000001", "Sí, a las 9");
  assert.equal(resultados[0].ok, true);
  assert.equal(resultados[0].precio, 7);
  assert.match(resultados[0].resumen, /Corte moderno \+ Líneas clásicas \(\+\$2\.00\)/);
  assert.equal(commits.length, 1);
  const nombres = commits[0].writes.map((w) => w.update.name.split("/").slice(-2).join("/"));
  assert.deepEqual(nombres, ["citas/2026-12-20_09", "ocupado/2026-12-20_09"]);
  assert.match(commits[0].writes[0].update.fields.nota.stringValue, /Extra: Líneas clásicas \(\+\$2\.00\)/);
});
await prueba("diseño básico y retoque de líneas en la misma cita: $5 + $3 + $2 = $10", async () => {
  pasos = [["apartar_cita", { ...cita, extras: ["Diseño básico", "Líneas clásicas"] }]];
  await chat("50370000001", "Sí, a las 9, con los dos");
  assert.equal(resultados[0].ok, true);
  assert.equal(resultados[0].precio, 10);
  assert.match(resultados[0].resumen, /Corte moderno \+ Diseño básico \(\+\$3\.00\) \+ Líneas clásicas \(\+\$2\.00\)/);
  assert.match(commits[0].writes[0].update.fields.nota.stringValue, /Extras: Diseño básico \(\+\$3\.00\), Líneas clásicas \(\+\$2\.00\)/);
});
await prueba("si llega el mismo extra dos veces se cobra una sola", async () => {
  pasos = [["apartar_cita", { ...cita, extra: "Líneas clásicas", extras: ["Líneas clásicas"] }]];
  await chat("50370000001", "Sí");
  assert.equal(resultados[0].precio, 7);
});
await prueba("lo que Jose escribió a mano: Leo lo usa y suma sus precios", async () => {
  kv.set("wa:jose:50370000001", JSON.stringify([{ t: Date.now(), texto: "Serían $8 con el corte y el diseño" }]));
  pasos = [];
  await chat("50370000001", "¿Y con el retoque cuánto?");
  assert.match(sistemas.join(" "), /si Jose dio precios, usalos y sumalos/);
});
await prueba("freestyle intermedio confirmado por Jose: $5 + $4.50 = $9.50", async () => {
  pasos = [["apartar_cita", { ...cita, extra: "Freestyle intermedio" }]];
  await chat("50370000001", "Sí");
  assert.equal(resultados[0].precio, 9.5);
});
await prueba("un extra que no está en la lista no se aparta", async () => {
  pasos = [["apartar_cita", { ...cita, extra: "Tinte de colores" }]];
  await chat("50370000001", "Sí");
  assert.match(resultados[0].error, /no está en la lista/);
  assert.equal(commits.length, 0);
});
await prueba("sin extra el precio no cambia", async () => {
  pasos = [["apartar_cita", cita]];
  await chat("50370000001", "Sí");
  assert.equal(resultados[0].precio, 5);
  assert.doesNotMatch(commits[0].writes[0].update.fields.nota.stringValue, /Extra/);
});
console.log(n + " pruebas pasaron");
