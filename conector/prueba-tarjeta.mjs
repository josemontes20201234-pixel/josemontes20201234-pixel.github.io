// Prueba local de crear_tarjeta y sumar_sellos con clientes inventados (sin internet).
// Uso: node conector/prueba-tarjeta.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

let AHORA = Date.parse("2026-12-31T15:00:00Z"); // jueves 31, 9:00 a. m. en El Salvador
Date.now = () => AHORA;
const TOK = "a".repeat(48);
const kv = new Map([["tok", TOK], ["ficha", JSON.stringify({ t: "token-falso", hasta: AHORA + 30 * 86400e3 })]]);
const env = { KV: {
  get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; },
  put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
} };
const RAIZ = "projects/meraki-barbershop/databases/(default)/documents/";
const s = v => ({ stringValue: v }), i = v => ({ integerValue: String(v) });
let reloj = 0;
const base = {}; // clientes de mentira: id → { fields, updateTime }
const poner = (id, fields) => { base[id] = { fields, updateTime: "v" + (++reloj) }; };
poner("mviejoAAAA1111", { nombre: s("Ana Prueba"), telefono: s("7000 0001"), email: s(""), cumple: s("05-02"), notas: s("fade bajo"), sellos: i(4), visitasTotales: i(14), premiosCanjeados: i(1), creado: s("2026-11-10T15:00:00.000Z"), ultimaVisita: s("2026-12-10T15:00:00.000Z"),
  historial: { arrayValue: { values: [{ mapValue: { fields: { t: s("visita"), fecha: s("2026-12-10T15:00:00.000Z"), nota: s("") } } }] } }, conApp: { booleanValue: false } });
poner("mllenaBBBB2222", { nombre: s("Beto Prueba"), telefono: s("70000002"), sellos: i(10), visitasTotales: i(10) });
poner("mcasiCCCC3333", { nombre: s("Caro Prueba"), telefono: s("70000003"), sellos: i(9), visitasTotales: i(9) });
const foto = id => JSON.stringify(base[id]);
let commits = 0, meta = true, listaFalla = false, antesDeCommit = null, raro = [];
globalThis.fetch = async (url, op = {}) => {
  url = String(url); const R = (o, st = 200) => new Response(JSON.stringify(o), { status: st });
  if (url.endsWith("/documents/config/programa")) return meta ? R({ name: "x", fields: { meta: i(10), premio: s("corte gratis") } }) : R({}, 503);
  if (/\/documents\/clientes\?/.test(url)) return listaFalla ? R({ error: { message: "Quota exceeded." } }, 429) : R({ documents: Object.entries(base).map(([id, d]) => ({ name: RAIZ + "clientes/" + id, ...d })) });
  const m = url.match(/\/documents\/clientes\/([^?]+)$/);
  if (m && !op.method) return base[m[1]] ? R({ name: RAIZ + "clientes/" + m[1], ...base[m[1]] }) : R({}, 404);
  if (url.endsWith("/documents:commit")) {
    if (antesDeCommit) { const f = antesDeCommit; antesDeCommit = null; f(); }
    const W = JSON.parse(op.body).writes; assert.equal(W.length, 1);
    const w = W[0], id = w.update.name.replace(RAIZ + "clientes/", ""), c = w.currentDocument, d = base[id];
    assert.ok(w.update.name.startsWith(RAIZ + "clientes/"), "solo escribe en clientes");
    if (c.exists === false && d) return R({ error: { status: "ALREADY_EXISTS" } }, 409);
    if (c.updateTime && (!d || d.updateTime !== c.updateTime)) return R({ error: { status: "FAILED_PRECONDITION" } }, 400);
    commits++; poner(id, w.updateMask ? { ...d.fields, ...Object.fromEntries(w.updateMask.fieldPaths.map(k => [k, w.update.fields[k]])) } : w.update.fields);
    return R({});
  }
  raro.push(url); return R({ error: { message: "ruta falsa" } }, 404);
};
const O = "https://meraki-conector.merakibarbershop.workers.dev";
async function h(name, args = {}, ruta = "/mcp/" + TOK) {
  const r = await worker.fetch(new Request(O + ruta, { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name, arguments: args } }) }), env);
  const x = (await r.json()).result; return (x.isError ? "ERROR " : "") + x.content[0].text;
}
const viejas = Object.keys(base).map(id => [id, foto(id)]);

// 1. Crear con dos sellos: los mismos campos y tipos que la app
let t = await h("crear_tarjeta", { nombre: "Dino  Prueba", telefono: "7000-0004", cumple_dia: 30, cumple_mes: 11, correo: "Dino@ejemplo.com", sellos: 2 });
assert.match(t, /^✓ Tarjeta creada: Dino Prueba · WhatsApp 7000-0004 · Tarjeta N\.º [A-Z0-9]{8} · 2 de 10 sellos · cumple 30\/11 · Dino@ejemplo\.com\. Le faltan 8 sellos para su corte gratis\./);
const id = Object.keys(base).find(k => !viejas.some(v => v[0] === k)), F = base[id].fields, iso = "2026-12-31T15:00:00.000Z";
assert.match(id, /^m[a-z0-9]{14}$/);
assert.deepEqual(F, { nombre: s("Dino Prueba"), telefono: s("70000004"), email: s("Dino@ejemplo.com"), cumple: s("11-30"), notas: s(""), sellos: i(2), visitasTotales: i(1), premiosCanjeados: i(0), creado: s(iso), ultimaVisita: s(iso),
  historial: { arrayValue: { values: [{ mapValue: { fields: { t: s("visita"), fecha: s(iso), nota: s("Primera visita · 2 sellos") } } }] } }, conApp: { booleanValue: false } });
const enlace = t.match(/https:\S+\/tarjeta\/\S+/)[0], pag = await worker.fetch(new Request(enlace), env), html = await pag.text();
assert.equal(pag.status, 200); assert.match(html, /¡Hola, Dino!/); assert.match(html, /2 de 10/);
console.log("✓ crea la tarjeta igual que la app, y su página en línea abre");

// 2. Repetir el pedido no duplica, ni uno tras otro ni los dos a la vez
const igual = { nombre: "dino prueba", telefono: "+503 7000 0004", sellos: 2 }, c0 = commits;
assert.match(await h("crear_tarjeta", igual), /No creé otra: ya tiene tarjeta/);
assert.match(await h("crear_tarjeta", { ...igual, otra_persona: true }), /No creé otra: ya tiene tarjeta/);
assert.equal(commits, c0);
const par = await Promise.all([1, 2].map(() => h("crear_tarjeta", { nombre: "Eva Prueba", telefono: "70000005" })));
assert.equal(commits, c0 + 1); assert.equal(par.filter(x => /^✓ Tarjeta creada/.test(x)).length, 1);
assert.equal(par.filter(x => /no se duplicó|ya tiene tarjeta/.test(x)).length, 1);
console.log("✓ un reintento no crea otra tarjeta");

// 3. Teléfono o nombre repetido: avisa, y con el sí de Jose crea la del hijo
t = await h("crear_tarjeta", { nombre: "Dinito Prueba", telefono: "70000004" });
assert.match(t, /No creé nada todavía: ese WhatsApp ya está/); assert.match(t, /Dino Prueba/); assert.equal(commits, c0 + 1);
assert.match(await h("crear_tarjeta", { nombre: "DINITO PRUEBA", telefono: "70000004", otra_persona: true }), /✓ Tarjeta creada: Dinito Prueba .* 1 de 10 sellos/);
assert.match(await h("crear_tarjeta", { nombre: "Aná  prueba", telefono: "70000009" }), /ese nombre ya está/);
console.log("✓ avisa si el teléfono o el nombre ya están, y deja crear la del hijo");

// 4. Datos malos o la base sin responder: no escribe nada
const c1 = commits;
for (const [a, r] of [[{ nombre: "" }, /falta el nombre/], [{ nombre: "Gil Prueba", telefono: "7368563" }, /no está completo/], [{ nombre: "Gil Prueba", cumple_dia: 31, cumple_mes: 11 }, /no existe/], [{ nombre: "Gil Prueba", cumple_dia: 5 }, /no existe/],
  [{ nombre: "Gil Prueba", correo: "gil@" }, /correo/], [{ nombre: "Gil Prueba", sellos: 11 }, /de 0 a 10/], [{ nombre: "Gil Prueba", sellos: -1 }, /de 0 a 10/]]) assert.match(await h("crear_tarjeta", a), r);
listaFalla = true; assert.match(await h("crear_tarjeta", { nombre: "Gil Prueba", telefono: "70000006" }), /^ERROR .*Quota/); assert.match(await h("sumar_sellos", { cliente: "Ana Prueba" }), /^ERROR .*Quota/); listaFalla = false;
meta = false; assert.match(await h("crear_tarjeta", { nombre: "Gil Prueba", telefono: "70000006" }), /^ERROR .*reglas/); meta = true;
assert.equal(commits, c1);
console.log("✓ con datos malos o sin conexión no crea nada");

// 5. Sumar sellos: guarda lo demás igual, anota la visita y no repite el mismo día
t = await h("sumar_sellos", { cliente: "70000001" });
assert.match(t, /^✓ 1 sello más: Ana Prueba .* 5 de 10 sellos \(tenía 4\)\. Le faltan 5 sellos/);
const A = base.mviejoAAAA1111.fields;
assert.deepEqual([A.sellos, A.visitasTotales, A.premiosCanjeados, A.notas, A.cumple, A.telefono, A.creado, A.ultimaVisita], [i(5), i(15), i(1), s("fade bajo"), s("05-02"), s("7000 0001"), s("2026-11-10T15:00:00.000Z"), s(iso)]);
assert.equal(A.historial.arrayValue.values.length, 2); assert.equal(A.historial.arrayValue.values[1].mapValue.fields.fecha.stringValue, "2026-12-10T15:00:00.000Z");
const c2 = commits;
assert.match(await h("sumar_sellos", { cliente: "Ana Prueba" }), /ya se le puso sello hoy a las 9 am y va por 5 de 10/);
assert.match(await h("sumar_sellos", { cliente: "Ana Prueba", ademas_de_hoy: true }), /hace un momento/);
assert.equal(commits, c2);
AHORA += 3600e3;
assert.match(await h("sumar_sellos", { cliente: "Ana Prueba", sellos: 2, ademas_de_hoy: true }), /✓ 2 sellos más: .* 7 de 10 sellos \(tenía 5\)/);
assert.equal(base.mviejoAAAA1111.fields.historial.arrayValue.values[0].mapValue.fields.nota.stringValue, "Sello doble");
console.log("✓ suma sellos sin tocar lo demás y no repite el del mismo día");

// 6. Tarjeta que se llena, tarjeta llena, varias que calzan y nadie
assert.match(await h("sumar_sellos", { cliente: "Caro Prueba" }), /10 de 10 sellos \(tenía 9\)\. ¡Llenó su tarjeta!/);
const c3 = commits;
assert.match(await h("sumar_sellos", { cliente: "Beto Prueba" }), /ya tiene la tarjeta llena/);
assert.match(await h("sumar_sellos", { cliente: "70000004" }), /hay 2 tarjetas que calzan/);
assert.match(await h("sumar_sellos", { cliente: "Nadie Nunca" }), /no encontré la tarjeta/);
assert.match(await h("sumar_sellos", { cliente: "Beto Prueba", sellos: 0 }), /de 1 a 10/);
assert.equal(commits, c3);
console.log("✓ no se pasa de la tarjeta llena ni adivina de quién es");

// 7. Si Jose pone el sello en la app al mismo tiempo, no se pisa ni se duplica
poner("mchoqDDDD4444", { nombre: s("Fito Prueba"), telefono: s("70000007"), sellos: i(3), visitasTotales: i(3) });
antesDeCommit = () => poner("mchoqDDDD4444", { ...base.mchoqDDDD4444.fields, sellos: i(4), historial: { arrayValue: { values: [{ mapValue: { fields: { t: s("visita"), fecha: s(new Date(AHORA - 5000).toISOString()), nota: s("") } } }] } } });
assert.match(await h("sumar_sellos", { cliente: "Fito Prueba" }), /ya se le puso sello hoy .* va por 4 de 10/);
assert.deepEqual(base.mchoqDDDD4444.fields.sellos, i(4));
console.log("✓ no pisa un sello puesto en la app al mismo tiempo");

// 7b. Por la herramienta que los chats viejos sí ven: mismas reglas, y nunca anota una venta (la ruta de la Caja ni se toca)
t = await h("anotar_venta", { pago: "efectivo", tarjeta: { accion: "crear", nombre: "Hugo Prueba", telefono: "70000010", sellos: 2 } });
assert.match(t, /^✓ Tarjeta creada: Hugo Prueba .* 2 de 10 sellos/);
assert.match(await h("anotar_venta", { pago: "efectivo", tarjeta: JSON.stringify({ accion: "crear", nombre: "Hugo Prueba", telefono: "70000010", sellos: 2 }) }), /No creé otra/);
assert.match(await h("anotar_venta", { pago: "efectivo", tarjeta: { accion: "sumar", cliente: "Hugo Prueba" } }), /ya se le puso sello hoy/);
for (const x of [{}, "no es json", { accion: "borrar", cliente: "Hugo Prueba" }]) assert.match(await h("anotar_venta", { pago: "efectivo", servicios: ["Corte clásico"], tarjeta: x }), /^No hice nada/);
console.log("✓ los chats de antes también pueden crear y sumar, sin anotar ventas");

// 8. La dirección de solo lectura no puede crear ni sumar, y las tarjetas de antes que no se tocaron siguen iguales
const L = await (await worker.fetch(new Request(O + "/mcp/" + TOK + "/lectura", { method: "POST", body: "{}" }), env)).json(), ruta = "/lectura/" + L.url.split("/").pop();
const c4 = commits;
for (const n of ["crear_tarjeta", "sumar_sellos", "anotar_venta"]) assert.match(await h(n, { nombre: "X Prueba", cliente: "Eva Prueba", tarjeta: { accion: "crear", nombre: "X Prueba" } }, ruta), /solo puede leer/);
assert.equal(commits, c4); assert.equal(foto("mllenaBBBB2222"), viejas[1][1]);
assert.deepEqual(raro, [], "no llamó a ningún otro lado (nada de mensajes)");
console.log("✓ el bot de solo lectura no puede escribir, y nada le manda mensajes al cliente");
console.log("9 pruebas pasaron");
