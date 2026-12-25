// Prueba local de las herramientas de Zeus en el conector (sin internet: Firebase y KV son de mentira).
// Uso: node conector/prueba-zeus.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

const DIA = 86400000;
const AHORA = Date.parse("2026-12-10T15:00:00Z"); // 9:00 a. m. del jueves 10 en El Salvador
Date.now = () => AHORA;

const TOK = "a".repeat(48);
const kv = new Map([["tok", TOK], ["ficha", JSON.stringify({ t: "token-falso", hasta: AHORA + 3600e3 })]]);
const env = { KV: {
  get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; },
  put: async (k, v) => { kv.set(k, String(v)); },
  delete: async (k) => { kv.delete(k); },
} };

const str = v => ({ stringValue: String(v) });
const doc = (col, id, fields) => ({ name: "projects/meraki-barbershop/databases/(default)/documents/" + col + "/" + id, fields });
const crm = (id, obj) => doc("crm", id, { d: str(JSON.stringify(obj)), u: { integerValue: "1" } });
const COLS = {
  crm: [
    crm("p_1", { id: "1", nombre: "Carlos Pérez", tel: "7012-3456", frec: 21 }),
    crm("v_a", { id: "a", t: AHORA - 25 * DIA, items: [{ n: "Corte clásico", m: 3.5 }], total: 3.5, pago: "efectivo", pid: "1" }),
    crm("v_h1", { id: "h1", t: AHORA - 2 * 3600000, items: [{ n: "Corte moderno", m: 4 }, { n: "Gaseosa", m: 0.7 }], total: 4.7, pago: "efectivo" }),
    crm("v_h2", { id: "h2", t: AHORA - 3600000, items: [{ n: "Corte clásico", m: 3.5 }], total: 3.5, pago: "fiado", nombre: "Luis" }),
    crm("v_hb", { id: "hb", t: AHORA - 1800000, items: [{ n: "Corte clásico", m: 3.5 }], total: 3.5, pago: "efectivo", borrado: true }),
    crm("v_m1", { id: "m1", t: Date.parse("2026-12-08T16:00:00Z"), items: [{ n: "Combo el patrón", m: 5 }, { n: "Servicio full detalle", m: 6 }], total: 11, pago: "tarjeta" }),
    crm("g_r", { id: "r", t: Date.parse("2026-12-01T14:00:00Z"), cat: "renta", monto: 75, desc: "Renta" }),
    crm("g_h", { id: "h", t: AHORA - 3600000, cat: "insumos", monto: 2.25, desc: "Navajas" }),
    crm("g_hb", { id: "hb", t: AHORA - 1800000, cat: "otro", monto: 10, borrado: true }),
    crm("g_nov", { id: "nov", t: Date.parse("2026-12-01T02:00:00Z"), cat: "bebidas", monto: 40 }), // 30 de noviembre, 8 p. m. en El Salvador
    crm("f_1", { id: "f1", t: AHORA - 3 * DIA, nombre: "Luis", monto: 5, desc: "Corte clásico", abonos: [] }),
    crm("i_gaseosa", { id: "gaseosa", n: "Gaseosa", p: 0.7, stock: 2, min: 6 }),
    crm("i_cafe", { id: "cafe", n: "Café", p: 0.3, stock: 20, min: 5 }),
    crm("i_jugo", { id: "jugo", n: "Jugo", p: 0.6, stock: 10, min: 6 }),
    crm("i_energy", { id: "energy", n: "Energizante", p: 0.65, stock: 8, min: 4 }),
  ],
  clientes: [
    doc("clientes", "c1", { nombre: str("Ana López"), telefono: str("6061-0000"), cumple: str("12-10"), sellos: { integerValue: "8" } }),
    doc("clientes", "c2", { nombre: str("Beto"), telefono: str("7000-0000"), cumple: str("12-11"), sellos: { integerValue: "3" } }),
    doc("clientes", "c4", { nombre: str("Carlos Pérez"), telefono: str("7012-3456"), cumple: str(""), sellos: { integerValue: "9" } }),
    doc("clientes", "c3", { nombre: str("Mario"), telefono: str("7111-2222"), cumple: str(""), ultimaVisita: str(new Date(AHORA - 30 * DIA).toISOString()) }),
  ],
  citas: [
    doc("citas", "x1", { nombre: str("Pedro"), tel: str("7222-3333"), servicio: str("Corte moderno"), cuando: { timestampValue: "2026-12-10T20:00:00Z" } }),
    doc("citas", "x2", { nombre: str("Juan"), tel: str("7333-4444"), servicio: str("Corte clásico"), cuando: { timestampValue: "2026-12-10T14:00:00Z" } }),
    doc("citas", "x3", { nombre: str("Sofía"), tel: str("7444-5555"), servicio: str("Combo el patrón"), cuando: { timestampValue: "2026-12-11T16:00:00Z" } }),
    doc("citas", "x4", { nombre: str("Viejo"), tel: str(""), servicio: str("Corte clásico"), cuando: { timestampValue: "2026-12-09T20:00:00Z" } }),
    doc("citas", "x5", { nombre: str("Lejano"), tel: str(""), servicio: str("Corte clásico"), cuando: { timestampValue: "2026-12-12T16:00:00Z" } }),
    doc("citas", "x6", { nombre: str("Nocturno"), tel: str("7555-6666"), servicio: str("Perfilado express"), cuando: { timestampValue: "2026-12-11T05:30:00Z" } }),
  ],
};
COLS.ocupado = [
  doc("ocupado", "2026-12-11_10", { cuando: { timestampValue: "2026-12-11T16:00:00Z" } }),
  doc("ocupado", "2026-12-12_08", { cuando: { timestampValue: "2026-12-12T14:00:00Z" }, b: { booleanValue: true } }), // Jose bloqueó esa hora
];
let consultas = [], listadas = [];
let escrituras = [], ocupadas = new Set(COLS.ocupado.map(x => x.name.split("/").pop()));
globalThis.fetch = async (url, op = {}) => {
  url = String(url);
  if (url.endsWith("/documents/config/programa")) return new Response(JSON.stringify(doc("config", "programa", { meta: { integerValue: "8" }, premio: str("corte gratis") })), { status: 200 });
  if (url.endsWith("/documents:commit")) {
    assert.equal(op.headers.authorization, "Bearer token-falso", "las citas se escriben con la sesión de Jose");
    const w = JSON.parse(op.body).writes;
    const id = w[0].update.name.split("/").pop();
    if (ocupadas.has(id)) return new Response(JSON.stringify({ error: { code: 409, status: "ALREADY_EXISTS", message: "exists" } }), { status: 409 });
    ocupadas.add(id); escrituras.push(w);
    return new Response(JSON.stringify({ writeResults: w.map(() => ({})) }), { status: 200 });
  }
  if (url.endsWith("/documents:runQuery")) {
    // solo un rango de fechas por «cuando»: así se cuida la cuota de lecturas de Firebase
    const q = JSON.parse(op.body).structuredQuery, [a, b] = q.where.compositeFilter.filters.map(f => Date.parse(f.fieldFilter.value.timestampValue));
    consultas.push(q.from[0].collectionId);
    const docs = (COLS[q.from[0].collectionId] || []).filter(d => { const t = Date.parse(d.fields.cuando && d.fields.cuando.timestampValue); return t >= a && t < b; });
    return new Response(JSON.stringify(docs.length ? docs.map(document => ({ document })) : [{ readTime: "x" }]), { status: 200 });
  }
  const m = url.match(/\/documents\/([a-z]+)\?/);
  if (m && (m[1] === "citas" || m[1] === "ocupado")) listadas.push(m[1]);
  if (!m || !COLS[m[1]]) return new Response(JSON.stringify({ error: { message: "ruta falsa " + url } }), { status: 404 });
  return new Response(JSON.stringify({ documents: COLS[m[1]] }), { status: 200 });
};

async function herramienta(name, args = {}) {
  const r = await worker.fetch(new Request("https://conector.prueba/mcp/" + TOK, { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name, arguments: args } }) }), env);
  const j = await r.json();
  assert.ok(j.result, "sin resultado para " + name);
  assert.ok(!j.result.isError, name + " dio error: " + j.result.content[0].text);
  return j.result.content[0].text;
}

let pasan = 0;
async function prueba(nombre, fn) { await fn(); pasan++; console.log("✓ " + nombre); }

await prueba("citas de hoy en orden, con la hora de El Salvador", async () => {
  const t = await herramienta("citas_de_hoy");
  const lineas = t.split("\n").filter(l => /^\d\d:\d\d/.test(l));
  assert.deepEqual(lineas.map(l => l.slice(0, 5)), ["08:00", "14:00", "23:30"]);
  assert.match(lineas[0], /Juan · Corte clásico · 7333-4444/);
  assert.doesNotMatch(t, /Sofía|Viejo|Lejano/);
});
await prueba("citas de mañana", async () => {
  const t = await herramienta("citas_de_hoy", { dia: "manana" });
  assert.match(t, /10:00 · Sofía · Combo el patrón/);
  assert.doesNotMatch(t, /Juan|Pedro|Nocturno|Lejano/);
});
await prueba("cumpleaños de hoy", async () => {
  const t = await herramienta("cumpleanos");
  assert.match(t, /Ana López/);
  assert.doesNotMatch(t, /Beto/);
});
await prueba("agenda_zeus devuelve JSON con las 5 partes", async () => {
  const a = JSON.parse(await herramienta("agenda_zeus"));
  assert.deepEqual(Object.keys(a).sort(), ["bajo", "citas", "cumple", "fiados", "hoy", "mes", "premios", "programa", "toca"]);
  assert.deepEqual(a.programa, { meta: 8, premio: "corte gratis" });
  assert.deepEqual(a.premios, [{ nombre: "Ana López", tel: "6061-0000", sellos: 8 }, { nombre: "Carlos Pérez", tel: "7012-3456", sellos: 9 }]); // Beto lleva 3: todavía no
  assert.deepEqual(a.hoy, { vendido: 4.7, cobros: 2, gastado: 2.25 }); // lo cobrado hoy (el fiado no entra a la caja; lo borrado no cuenta)
  assert.deepEqual(a.mes, { vendido: 15.7, gastado: 77.25 }); // del 1 de diciembre (hora de El Salvador) hasta ahora
  assert.deepEqual(a.citas.map(c => c.nombre), ["Juan", "Pedro", "Nocturno", "Sofía"]);
  assert.equal(a.citas[0].t, Date.parse("2026-12-10T14:00:00Z"));
  assert.deepEqual(a.cumple, [{ nombre: "Ana López", tel: "6061-0000" }]);
  assert.deepEqual(a.toca.map(x => x.nombre).sort(), ["Carlos Pérez", "Mario"]); // Carlos sale una vez aunque esté en el CRM y en la Tarjeta
  assert.equal(a.toca.find(x => x.nombre === "Mario").dias, 29); // igual que el CRM: cuenta desde el inicio de hoy
  assert.deepEqual(a.bajo, [{ n: "Gaseosa", stock: 2 }]);
  assert.equal(a.fiados, 5);
});
await prueba("ver_fiados sigue funcionando", async () => {
  assert.match(await herramienta("ver_fiados"), /Luis/);
});
await prueba("clientes_que_toca_corte sigue funcionando", async () => {
  const t = await herramienta("clientes_que_toca_corte");
  assert.match(t, /Carlos Pérez/); assert.match(t, /Mario/);
});
await prueba("resumen de la semana pasada (para el lunes)", async () => {
  // La venta de prueba es de hace 25 días: no cae en la semana pasada; el resumen igual debe responder con su rango.
  const t = await herramienta("resumen_caja", { periodo: "semana_pasada" });
  assert.match(t, /la semana pasada/);
  assert.match(t, /Ventas que entraron: \$0\.00/);
});
await prueba("citas de un día cualquiera, con las horas libres (sin las ocupadas, bloqueadas ni el almuerzo)", async () => {
  const t = await herramienta("citas_de_hoy", { fecha: "2026-12-12" });
  assert.match(t, /sábado 12\/12/);
  assert.match(t, /10:00 · Lejano · Corte clásico/);
  assert.match(t, /Horas libres: 6:00 a\. m\., 7:00 a\. m\., 9:00 a\. m\., 11:00 a\. m\., 1:00 p\. m\., 2:00 p\. m\., 3:00 p\. m\., 4:00 p\. m\./);
  const lunes = await herramienta("citas_de_hoy", { fecha: "2026-12-14" });
  assert.match(lunes, /lunes.*cerrado/i);
});
await prueba("agendar_cita aparta con la sesión de Jose: cita y hora ocupada, y busca el WhatsApp del cliente", async () => {
  escrituras = [];
  const t = await herramienta("agendar_cita", { fecha: "2026-12-11", hora: 15, nombre: "carlos pérez", servicio: "combo" });
  assert.match(t, /Cita apartada/);
  assert.match(t, /Carlos Pérez · Combo el patrón · viernes 11\/12 a las 3:00 p\. m\./);
  assert.equal(escrituras.length, 1);
  const [cita, ocupado] = escrituras[0];
  assert.ok(cita.update.name.endsWith("/citas/2026-12-11_15") && ocupado.update.name.endsWith("/ocupado/2026-12-11_15"));
  assert.deepEqual(cita.currentDocument, { exists: false }); // nunca encima de otra cita
  assert.equal(cita.update.fields.tel.stringValue, "70123456"); // lo encontró en la Tarjeta Meraki
  assert.equal(cita.update.fields.cuando.timestampValue, "2026-12-11T21:00:00.000Z");
  assert.equal(cita.update.fields.nota.stringValue, "Apartada por Zeus");
  assert.deepEqual(Object.keys(ocupado.update.fields), ["cuando"]);
});
await prueba("agendar_cita no aparta en hora ocupada, en lunes, a la hora del almuerzo ni en el pasado", async () => {
  escrituras = [];
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-11", hora: 10, nombre: "Pedro" }), /ya está ocupada/);
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-14", hora: 9, nombre: "Pedro" }), /lunes/i);
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-11", hora: 12, nombre: "Pedro" }), /almuerzo|no es de atención/i);
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-10", hora: 8, nombre: "Pedro" }), /ya pasó/);
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-11", hora: 9, nombre: "P" }), /nombre/);
  assert.match(await herramienta("agendar_cita", { fecha: "2026-12-11", hora: 9, nombre: "Pedro", tel: "123" }), /WhatsApp/);
  assert.equal(escrituras.length, 0);
});
await prueba("agendar_cita sin teléfono conocido la aparta igual (sin WhatsApp) y sin servicio queda «Por definir»", async () => {
  escrituras = [];
  const t = await herramienta("agendar_cita", { fecha: "2026-12-12", hora: 9, nombre: "Rodrigo" });
  assert.match(t, /Rodrigo · Por definir · sábado 12\/12 a las 9:00 a\. m\./);
  assert.equal(escrituras[0][0].update.fields.tel.stringValue, "");
});
await prueba("la agenda ya no lee todas las citas de la historia (cuota de Firebase)", async () => {
  assert.ok(consultas.includes("citas"), "usa consultas por fecha");
  assert.deepEqual(listadas, [], "nunca lista toda la colección de citas u ocupado");
  assert.equal(await herramienta("ping"), "ok");
});
console.log(pasan + " pruebas pasaron");
