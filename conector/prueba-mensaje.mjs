// Prueba local de mensaje_tarjeta: primero enseña, después manda con el código (sin internet, datos inventados).
// Uso: node conector/prueba-mensaje.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";
const TOK = "a".repeat(48), kv = new Map([["tok", TOK], ["ficha", JSON.stringify({ t: "x", hasta: Date.now() + 3600e3 })]]), R = (o, s = 200) => new Response(JSON.stringify(o), { status: s });
const pedidos = []; let resp = { ok: true, para: "7000-0004", texto: "Hola Dino", costo: "gratis", codigo: "abc123abc123", ya: "" };
const env = { KV: { get: async (k, t) => { const v = kv.get(k); return v == null ? null : t === "json" ? JSON.parse(v) : v; }, put: async (k, v) => { kv.set(k, String(v)); } },
  LEO_BOT: { fetch: async (u, op) => { assert.equal(u, "https://interno.leo/tarjeta/aviso"); pedidos.push(JSON.parse(op.body)); return R(resp); } } };
const s = v => ({ stringValue: v }), i = v => ({ integerValue: String(v) }), P = "projects/p/databases/(default)/documents/";
const base = [["mdinoprueba1234", "Dino Prueba", "70000004", 2], ["mdinitoprueba12", "Dinito Prueba", "70000004", 1]].map(([id, n, t, k]) => ({ name: P + "clientes/" + id, fields: { nombre: s(n), telefono: s(t), sellos: i(k) } }));
globalThis.fetch = async (u) => String(u).endsWith("/config/programa") ? R({ fields: { meta: i(10), premio: s("corte gratis") } }) : /clientes\?/.test(u) ? R({ documents: base }) : R({}, 404);
const h = async (a, e = env) => (await (await worker.fetch(new Request("https://c.dev/mcp/" + TOK, { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "mensaje_tarjeta", arguments: a } }) }), e)).json()).result.content[0].text;
let t = await h({ cliente: "Dino Prueba" });
assert.match(t, /^TODAVÍA NO SE MANDÓ[\s\S]*Para: Dino Prueba · WhatsApp 7000-0004[\s\S]*Hola Dino[\s\S]*abc123abc123/);
assert.equal(pedidos[0].accion, "ver"); assert.equal(pedidos[0].tel, "50370000004"); assert.equal(pedidos[0].sellos, 2); assert.match(pedidos[0].ruta, /^mdinoprueba1234\/[a-f0-9]{32}$/);
resp = { ok: true, enviado: true, para: "7000-0004", texto: "Hola Dino" };
assert.match(await h({ cliente: "Dino Prueba", codigo: "abc123abc123" }), /^✓ Mensaje mandado a Dino Prueba/); assert.equal(pedidos[1].accion, "mandar"); assert.equal(pedidos[1].codigo, "abc123abc123");
console.log("✓ primero enseña y después manda");
resp = { ok: false, motivo: "está en la lista" }; assert.match(await h({ cliente: "Dino Prueba" }), /No mandé nada a Dino Prueba: está en la lista/);
const c = pedidos.length; assert.match(await h({ cliente: "70000004" }), /hay 2 tarjetas/); assert.match(await h({ cliente: "Nadie" }), /no encontré/); assert.match(await h({ cliente: "Dino Prueba" }, { KV: env.KV }), /falta la conexión/); assert.equal(pedidos.length, c);
const L = (await (await worker.fetch(new Request("https://c.dev/mcp/" + TOK + "/lectura", { method: "POST", body: "{}" }), env)).json()).url;
assert.match(JSON.stringify(await (await worker.fetch(new Request(L, { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "mensaje_tarjeta", arguments: { cliente: "Dino Prueba" } } }) }), env)).json()), /solo puede leer/);
console.log("✓ no adivina a quién, y el bot de solo lectura no puede mandar");
console.log("2 pruebas pasaron");
