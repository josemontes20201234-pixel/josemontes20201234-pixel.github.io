// Prueba local del aviso de Tarjeta Meraki nueva y de su revisión en Meta (sin internet, datos inventados).
// Uso: node leo/prueba-tarjeta.mjs
import assert from "node:assert/strict";
import worker, { plantillaTarjeta } from "./src/index.js";
const kv = new Map([["wa:clave", "clave-prueba"], ["wa:cfg", JSON.stringify({ activo: true, ignorar: [{ numero: "50370000008", nombre: "Proveedor" }, { numero: "50370000009", nombre: "Mamá", tipo: "cercano" }] })]]);
const env = { LEO: { get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); }, list: async () => ({ keys: [] }) } };
let estado = null, categoria = "UTILITY", enviados = [], creadas = [], falla = false;
globalThis.fetch = async (url, op = {}) => {
  url = String(url); const R = (o, s = 200) => new Response(JSON.stringify(o), { status: s });
  if (url.includes("/phoneNumbers")) return R({ items: [{ phoneNumber: "+50360618603", wabaId: "W1" }] });
  if (url.endsWith("/whatsapp/templates") && op.method === "POST") { creadas.push(JSON.parse(op.body)); estado = "PENDING"; return R({ status: "PENDING" }); }
  if (/templates\/W1\/meraki_tarjeta_nueva_u\/es$/.test(url)) return estado ? R({ status: estado, category: categoria, reason: "NONE" }) : R({}, 404);
  if (url.endsWith("/messages/sendDirectly")) { if (falla) return R({ error: "saldo" }, 402); enviados.push(JSON.parse(op.body)); return R({ id: "x" }); }
  throw new Error("ruta falsa " + url);
};
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
const firma = "0123456789abcdef".repeat(2), datos = { tel: "50370000004", nombre: "Dino Prueba", numero: "A1B2C3D4", sellos: 2, meta: 10, premio: "corte gratis", ruta: "mdino123/" + firma };
const pedir = async (b, host = "interno.leo") => { const r = await worker.fetch(new Request("https://" + host + "/tarjeta/aviso", { method: "POST", body: JSON.stringify(b) }), env, {}); return r.status === 200 ? r.json() : r.status; };
let n = 0; async function prueba(t, f) { await f(); n++; console.log("✓ " + t); }

await prueba("por internet no existe", async () => { assert.equal(await pedir({ ...datos, accion: "ver" }, "meraki-leo.merakibarbershop.workers.dev"), 404); });
await prueba("fuera de 24 h y sin aprobar: enseña el texto y no da código", async () => {
  const r = await pedir({ ...datos, accion: "ver" });
  assert.equal(r.ok, false); assert.match(r.motivo, /no se ha mandado a revisión/); assert.match(r.texto, /Hola Dino .* N\.º A1B2C3D4 ya está registrada y lleva 2 de 10 sellos/); assert.equal(r.codigo, undefined);
});
await prueba("lo manda a revisión una sola vez y avisa a Jose cuando Meta aprueba", async () => {
  const t = (m) => Date.parse("2026-12-31T15:" + String(m).padStart(2, "0") + ":00Z");
  await plantillaTarjeta(env, t(7)); assert.equal(creadas.length, 0);
  await plantillaTarjeta(env, t(8)); await plantillaTarjeta(env, t(23)); assert.equal(creadas.length, 1);
  const c = creadas[0]; assert.equal(c.name, "meraki_tarjeta_nueva_u"); assert.equal(c.category, "UTILITY"); assert.equal(c.language, "es");
  assert.doesNotMatch(JSON.stringify(c), /tenés|podés|\bvos\b|\btu\b/i);
  assert.match(avisos(), /Mandé a revisión/); estado = "APPROVED";
  await new Promise((r) => setTimeout(r, 2)); await plantillaTarjeta(env, t(38)); assert.match(avisos(), /Meta aprobó .* 1 centavo/);
  await plantillaTarjeta(env, t(53)); assert.equal(creadas.length, 1);
});
let v;
await prueba("primero solo enseña: a quién, texto, costo y código", async () => {
  v = await pedir({ ...datos, accion: "ver" }); assert.equal(v.ok, true); assert.equal(v.para, "7000-0004"); assert.match(v.costo, /1 centavo/); assert.match(v.codigo, /^[a-f0-9]{12}$/); assert.equal(enviados.length, 0);
});
await prueba("sin el código correcto, o si cambiaron los sellos, no manda", async () => {
  assert.equal((await pedir({ ...datos, accion: "mandar", codigo: "000000000000" })).ok, false); assert.equal((await pedir({ ...datos, accion: "mandar" })).ok, false);
  assert.match((await pedir({ ...datos, sellos: 3, accion: "mandar", codigo: v.codigo })).motivo, /El mensaje cambió/); assert.equal(enviados.length, 0);
});
await prueba("con el código manda la plantilla con el botón de su tarjeta, una sola vez", async () => {
  const r = await pedir({ ...datos, accion: "mandar", codigo: v.codigo }); assert.equal(r.enviado, true); assert.equal(enviados.length, 1);
  const m = enviados[0]; assert.equal(m.to, "+50370000004"); assert.equal(m.from, "+50360618603"); assert.equal(m.template.name, "meraki_tarjeta_nueva_u");
  assert.deepEqual(m.template.components[0].parameters.map((x) => x.text), ["Dino", "A1B2C3D4", "2", "10"]); assert.equal(m.template.components[1].parameters[0].text, datos.ruta);
  assert.equal((await pedir({ ...datos, accion: "mandar", codigo: v.codigo })).ok, false); assert.equal(enviados.length, 1);
  assert.match((await pedir({ ...datos, accion: "ver" })).ya, /^\d{4}-/);
});
await prueba("si escribió hace menos de 24 h sale como mensaje normal, gratis y de usted", async () => {
  kv.set("wa:ult:50370000004", String(Date.now())); const x = await pedir({ ...datos, accion: "ver" });
  assert.match(x.costo, /gratis/); assert.match(x.texto, /su corte gratis\. Aquí puede ver sus sellos cuando guste: https:\/\/\S+\/tarjeta\/mdino123\//);
  await pedir({ ...datos, accion: "mandar", codigo: x.codigo }); assert.equal(enviados.at(-1).type, "text"); assert.equal(enviados.at(-1).text.body, x.texto);
});
await prueba("a los de «No contestar nunca» y al círculo cercano no les escribe", async () => {
  const c = enviados.length; for (const tel of ["50370000008", "50370000009"]) assert.match((await pedir({ ...datos, tel, accion: "ver" })).motivo, /No contestar nunca/);
  assert.match((await pedir({ ...datos, tel: "", accion: "ver" })).motivo, /WhatsApp completo/); assert.equal(enviados.length, c);
});
await prueba("si YCloud falla lo dice, y no queda como avisado", async () => {
  falla = true; const d = { ...datos, ruta: "motro123/" + firma }, x = await pedir({ ...d, accion: "ver" }); const r = await pedir({ ...d, accion: "mandar", codigo: x.codigo });
  assert.equal(r.ok, false); assert.match(r.motivo, /saldo/); assert.equal(kv.get("tarjeta:avisada:motro123"), undefined);
});
console.log(n + " pruebas pasaron");
