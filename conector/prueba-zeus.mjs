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
    doc("clientes", "c1", { nombre: str("Ana López"), telefono: str("6061-0000"), cumple: str("12-10") }),
    doc("clientes", "c2", { nombre: str("Beto"), telefono: str("7000-0000"), cumple: str("12-11") }),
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
globalThis.fetch = async (url) => {
  const m = String(url).match(/\/documents\/([a-z]+)\?/);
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
  assert.deepEqual(Object.keys(a).sort(), ["bajo", "citas", "cumple", "fiados", "hoy", "mes", "toca"]);
  assert.deepEqual(a.hoy, { vendido: 4.7, cobros: 2, gastado: 2.25 }); // lo cobrado hoy (el fiado no entra a la caja; lo borrado no cuenta)
  assert.deepEqual(a.mes, { vendido: 15.7, gastado: 77.25 }); // del 1 de diciembre (hora de El Salvador) hasta ahora
  assert.deepEqual(a.citas.map(c => c.nombre), ["Juan", "Pedro", "Nocturno", "Sofía"]);
  assert.equal(a.citas[0].t, Date.parse("2026-12-10T14:00:00Z"));
  assert.deepEqual(a.cumple, [{ nombre: "Ana López", tel: "6061-0000" }]);
  assert.deepEqual(a.toca.map(x => x.nombre).sort(), ["Carlos Pérez", "Mario"]);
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
console.log(pasan + " pruebas pasaron");
