// Prueba local de la venta extra al apartar y de la tarjeta de regalo de Navidad (sin internet; datos inventados).
// Uso: node leo/prueba-venta.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { ChatWA } from "./src/index.js";

let ahora = Date.parse("2026-12-23T22:00:00Z");
Date.now = () => ahora;
const sha = (t) => createHash("sha256").update(t).digest("hex");
let kv, commits, resultados, pasos, final, sistemas, enviados, cambios;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha("h".repeat(32)), LEO_TOPE: "17", LEO_VENTA_EXTRA: "1", LEO_REGALO_NAVIDAD: "1",
  LEO: { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }) },
};
const rpc = (obj) => new Response(JSON.stringify({ jsonrpc: "2.0", id: 1, result: { content: [{ type: "text", text: JSON.stringify(obj) }] } }));
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body); sistemas.push(JSON.stringify(b.system));
    const ult = b.messages[b.messages.length - 1];
    if (Array.isArray(ult.content)) for (const c of ult.content) if (c.type === "tool_result") resultados.push(JSON.parse(c.content));
    const paso = pasos.shift();
    const content = paso ? [{ type: "tool_use", id: "t" + pasos.length, name: paso[0], input: paso[1] }] : [{ type: "text", text: final }];
    return new Response(JSON.stringify({ model: b.model, content, stop_reason: paso ? "tool_use" : "end_turn", usage: { input_tokens: 100, output_tokens: 20 } }));
  }
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.includes("conector")) { const b = JSON.parse(o.body); if (b.params.name === "leo_cambiar_servicio") { cambios.push(b.params.arguments); return rpc({ ok: true, nombre: "Cliente Uno", antes: "Corte moderno", servicio: b.params.arguments.servicio, precio: 6.5 }); } }
  if (url.includes(":runQuery")) return new Response("[]");
  if (url.includes(":commit")) { commits.push(JSON.parse(o.body)); return new Response("{}"); }
  return new Response("{}");
};
async function chat(cliente, texto) {
  const g = new Map();
  const c = new ChatWA({ storage: { get: async (k) => g.get(k), put: async (k, v) => g.set(k, v), delete: async (k) => g.delete(k), setAlarm: async () => {} } }, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "", tipo: "text", texto, llego: ahora }) }));
  await c.alarm();
}
let n = 0;
async function prueba(nombre, fn) {
  ahora = Date.parse("2026-12-23T22:00:00Z");
  kv = new Map([["wa:clave", "y".repeat(24)], ["zeus:conector", "https://conector.x/mcp"], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [] })]]);
  commits = []; resultados = []; pasos = []; final = "Listo 🦁"; sistemas = []; enviados = []; cambios = [];
  await fn(); n++; console.log("✓ " + nombre);
}
const corte = { fecha: "2026-12-24", hora: 10, nombre: "Cliente Uno", tel: "70000011", servicio: "Corte moderno" };

await prueba("al apartar un corte, Leo recibe la venta extra con el texto exacto y los 3 botones", async () => {
  pasos = [["apartar_cita", corte]];
  await chat("50370000011", "Quiero corte mañana a las 10");
  assert.equal(resultados[0].ok, true);
  assert.match(resultados[0].nota_para_leo, /¡Listo, tu cita quedó apartada! ✅/);
  assert.match(resultados[0].nota_para_leo, /Combo el patrón \(cejas y tónico\) queda en \$6\.50, y con el Full detalle \(barba con navaja y toalla tibia\) en \$8\./);
  assert.match(resultados[0].nota_para_leo, /\[\[botones: Combo el patrón \| Full detalle \| Así está bien\]\]/);
});
await prueba("si ya es combo o full detalle, no hay venta extra", async () => {
  pasos = [["apartar_cita", { ...corte, servicio: "Combo el patrón" }]];
  await chat("50370000011", "Quiero el combo");
  assert.equal(resultados[0].nota_para_leo, undefined);
});
await prueba("si elige Combo el patrón, se cambia su propia cita y Jose recibe el aviso", async () => {
  pasos = [["cambiar_servicio", { fecha: "2026-12-24", hora: 10, servicio: "Combo el patrón" }]];
  await chat("50370000011", "Combo el patrón");
  assert.deepEqual(cambios[0], { fecha: "2026-12-24", hora: 10, tel: "50370000011", servicio: "Combo el patrón" });
  assert.equal(resultados[0].ok, true);
  const av = [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
  assert.match(av, /➕ Cliente Uno subió su cita del jueves 2026-12-24 a las 10:00 a\. m\.: de Corte moderno a Combo el patrón \(\$6\.5\)/);
});
await prueba("regalo de Navidad: se le pide a Leo una vez; si lo ofreció, ya no se repite", async () => {
  final = "Con gusto 💈\n\nPor cierto, ¿ya tenés el regalo de Navidad? 🎁 Podés regalar un corte en Meraki: el clásico sale en $4, el moderno en $5 y el Full detalle en $8. Vale 3 meses. ¿Te ayudo con una?";
  await chat("50370000022", "Hola, ¿abren mañana?");
  assert.match(sistemas.join(" "), /TARJETA DE REGALO DE NAVIDAD/);
  assert.equal(kv.get("regalo:ofrecido:50370000022"), "1");
  sistemas = [];
  await chat("50370000022", "Gracias");
  assert.doesNotMatch(sistemas.join(" "), /TARJETA DE REGALO DE NAVIDAD/);
});
await prueba("regalo de Navidad: después del 25 ya no se ofrece", async () => {
  ahora = Date.parse("2026-12-26T16:00:00Z");
  await chat("50370000033", "Hola");
  assert.doesNotMatch(sistemas.join(" "), /TARJETA DE REGALO DE NAVIDAD/);
});
console.log(n + " pruebas pasaron");
