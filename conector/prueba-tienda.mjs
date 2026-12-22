// Prueba local de la venta de un solo: buscar cliente, productos de la tienda, venta y comprobante (sin internet).
// Uso: node conector/prueba-tienda.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

const AHORA = Date.parse("2026-12-22T02:09:00Z"); // domingo 21, 8:09 p. m. en El Salvador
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
const crm = {
  p_1: { id: "1", nombre: "Carlos Pérez", tel: "7012-3456", historial: [] },
  v_vieja: { id: "vieja", t: AHORA - 3600e3, items: [{ n: "Corte moderno", m: 5 }], total: 5, pago: "efectivo", nombre: "Carlos Pérez", pid: "1" },
  "ts_gel-color": { id: "gel-color", stock: 3 },
  "ts_slime-gel-500-ml": { id: "slime-gel-500-ml", stock: 1 },
  i_gaseosa: { id: "gaseosa", n: "Gaseosa", p: 0.7, stock: 5, min: 6 },
};
const clientes = [
  doc("clientes", "abcdKUGH7FUN", { nombre: str("Saúl Calles"), telefono: str("+1 (213) 822-2017"), sellos: { integerValue: "3" }, ultimaVisita: str("2026-12-20T15:00:00Z") }),
  doc("clientes", "c4", { nombre: str("Carlos Pérez"), telefono: str("7012-3456"), sellos: { integerValue: "9" } }),
  doc("clientes", "c5", { nombre: str("Saúl Martínez"), telefono: str("7999-0000") }),
];
const PRODUCTOS = `window.TIENDA = [
  {id: "slime-gel", cat: "peinado", n: "Slime Gel", d: "Fijación ultra fuerte.", t: [["250 ml", 7.48], ["500 ml", 11.28], ["1000 ml", 15.03]]},
  {id: "gel-color", cat: "cabello", n: "Gel con color negro", d: "Cubre las canas al momento.", t: [["", 11.50]]},
  {id: "pomada", cat: "peinado", n: "Pomada para peinar", d: "Fijación fuerte.", t: [["", 9.50]]},
];`;
const escritos = [];
globalThis.fetch = async (url, op = {}) => {
  url = String(url);
  if (url.startsWith("https://josemontes20201234-pixel.github.io/meraki/tienda/productos.js")) return new Response(PRODUCTOS, { status: 200 });
  if (url.endsWith("/documents/config/programa")) return new Response(JSON.stringify(doc("config", "programa", { meta: { integerValue: "10" } })), { status: 200 });
  const md = url.match(/\/documents\/crm\/([^?]+)$/);
  if (md && op.method === "PATCH") {
    assert.equal(op.headers.authorization, "Bearer token-falso");
    const f = JSON.parse(op.body).fields; crm[decodeURIComponent(md[1])] = JSON.parse(f.d.stringValue); escritos.push(decodeURIComponent(md[1]));
    return new Response("{}", { status: 200 });
  }
  if (md) { const o = crm[decodeURIComponent(md[1])]; return o ? new Response(JSON.stringify(doc("crm", md[1], { d: str(JSON.stringify(o)) })), { status: 200 }) : new Response("{}", { status: 404 }); }
  if (/\/documents\/crm\?/.test(url)) return new Response(JSON.stringify({ documents: Object.entries(crm).map(([id, o]) => doc("crm", id, { d: str(JSON.stringify(o)) })) }), { status: 200 });
  if (/\/documents\/clientes\?/.test(url)) return new Response(JSON.stringify({ documents: clientes }), { status: 200 });
  return new Response(JSON.stringify({ error: { message: "ruta falsa " + url } }), { status: 404 });
};
const O = "https://meraki-conector.merakibarbershop.workers.dev";
async function h(name, args = {}, ok = true) {
  const r = await worker.fetch(new Request(O + "/mcp/" + TOK, { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name, arguments: args } }) }), env);
  const j = await r.json(); assert.ok(j.result, name);
  if (ok) assert.ok(!j.result.isError, name + ": " + j.result.content[0].text);
  return j.result.content[0].text;
}

// 1. Buscar cliente por nombre, teléfono y N.º de tarjeta
let t = await h("buscar_cliente", { buscar: "saul calles" });
assert.match(t, /Saúl Calles · WhatsApp \+12138222017 · Tarjeta N\.º KUGH7FUN · 3 de 10 sellos · última visita 20\/12/);
assert.equal(await h("buscar_cliente", { buscar: "KUGH7FUN" }), t);
assert.equal(await h("buscar_cliente", { buscar: "213 822 2017" }), t);
assert.match(await h("buscar_cliente", { buscar: "Saúl" }), /Encontré 2/);
assert.match(await h("buscar_cliente", { buscar: "7012-3456" }), /Carlos Pérez .*Tarjeta N\.º C4 .*9 de 10 sellos.*última compra 21\/12: Corte moderno \$5\.00/);
assert.match(await h("buscar_cliente", { buscar: "Nadie Nunca" }), /No encontré/);
console.log("✓ busca clientes por nombre, teléfono y tarjeta (sin juntar a Carlos dos veces)");

// 2. Productos de la tienda con existencias
t = await h("productos_tienda", { buscar: "gel" });
assert.match(t, /Gel con color negro: \$11\.50 · quedan 3/); assert.match(t, /Slime Gel 500 ml: \$11\.28 · quedan 1/); assert.doesNotMatch(t, /Pomada/);
console.log("✓ productos con precio de la página y existencias");

// 3. Venta de producto: no adivina tamaños ni productos
assert.match(await h("anotar_venta", { productos: ["Slime Gel"], pago: "efectivo" }), /varios tamaños: Slime Gel 250 ml \$7\.48/);
assert.match(await h("anotar_venta", { productos: ["gel"], pago: "efectivo" }), /puede ser/);
assert.match(await h("anotar_venta", { productos: ["Champú de unicornio"], pago: "efectivo" }), /no encontré Champú de unicornio/);
assert.equal(escritos.length, 0, "no escribió nada con errores");
console.log("✓ pregunta el tamaño y no anota lo que no existe");

// 4. La venta de un solo: Saúl compró un gel
t = await h("anotar_venta", { productos: ["Gel con color negro"], cliente: "Saúl Calles", pago: "efectivo" });
assert.match(t, /✓ Anotado: Gel con color negro \$11\.50 = \$11\.50 \(efectivo\) · Saúl Calles \(en su historial\)/);
assert.match(t, /Gel con color negro: quedan 2/); assert.match(t, /con WhatsApp para el comprobante/);
const vid = t.match(/Venta v_([a-z0-9]+)/)[1], v = crm["v_" + vid];
assert.deepEqual(v.items, [{ n: "Gel con color negro", m: 11.5, tk: "gel-color" }]);
assert.equal(v.tel, "12138222017"); assert.ok(v.pid);
const p = crm["p_" + v.pid]; assert.equal(p.tmId, "abcdKUGH7FUN"); assert.equal(p.historial.length, 1);
assert.equal(crm["ts_gel-color"].stock, 2);
console.log("✓ anota, baja existencias, crea a Saúl en el CRM con su historial y guarda su WhatsApp");

// 5. Por pedido no baja existencias; cliente que ya está en el CRM no se duplica; servicios siguen igual
t = await h("anotar_venta", { servicios: ["Corte moderno"], productos: ["Pomada para peinar"], de_pedido: true, bebidas: ["Gaseosa"], cliente: "carlos perez", pago: "tarjeta" });
assert.match(t, /Corte moderno \$5\.00 \+ Gaseosa \$0\.70 \+ Pomada para peinar \$9\.50 = \$15\.20 \(tarjeta\) · Carlos Pérez \(en su historial\)/);
assert.equal(crm["ts_pomada"], undefined); assert.equal(crm.i_gaseosa.stock, 4);
assert.equal(Object.keys(crm).filter(k => k.startsWith("p_")).length, 2);
assert.match(await h("anotar_venta", { servicios: ["Corte clásico"], cliente: "Fulano Nuevo", pago: "efectivo" }), /no lo encontré en la Tarjeta ni en el CRM/);
console.log("✓ pedidos sin bajar existencias, sin duplicar clientes, y lo de antes sigue funcionando");

// 6. Comprobante con enlace firmado y WhatsApp listo
t = await h("comprobante", { venta: "v_" + vid });
assert.match(t, /Comprobante N\.º 261221-\d · Saúl Calles · Gel con color negro · \$11\.50 \(Efectivo\)/);
const url = t.match(/Enlace del comprobante: (\S+)/)[1];
assert.match(url, new RegExp("^" + O + "/recibo/" + vid + "/[a-f0-9]{32}$"));
assert.match(t, /https:\/\/wa\.me\/12138222017\?text=/); assert.match(decodeURIComponent(t), /¡Gracias por tu compra, Saúl!/);
assert.match(crm["v_" + vid].folio, /^261221-\d$/);
assert.match(await h("comprobante", { cliente: "carlos" }), /Carlos Pérez/);
console.log("✓ comprobante con número fijo, enlace y mensaje de WhatsApp");

// 7. La página del comprobante: solo con la firma correcta
const pag = await worker.fetch(new Request(url), env);
assert.equal(pag.status, 200); assert.equal(pag.headers.get("x-robots-tag"), "noindex");
const html = await pag.text();
assert.match(html, /COMPROBANTE DE PAGO/); assert.match(html, /Gel con color negro/); assert.match(html, /\$11\.50/); assert.match(html, /¡Gracias por tu compra!/);
assert.equal((await worker.fetch(new Request(url.slice(0, -1) + (url.endsWith("0") ? "1" : "0")), env)).status, 404);
assert.equal((await worker.fetch(new Request(O + "/recibo/vieja/" + "0".repeat(32)), env)).status, 404);
crm["v_" + vid].borrado = true;
assert.equal((await worker.fetch(new Request(url), env)).status, 410);
console.log("✓ la página abre solo con su enlace y dice si la venta se anuló");

// 8. La dirección de solo lectura puede buscar clientes y ver la tienda, pero no hacer comprobantes ni vender
const L = await worker.fetch(new Request(O + "/mcp/" + TOK + "/lectura", { method: "POST", body: "{}" }), env);
const TL = (await L.json()).url.split("/").pop();
const lista = await (await worker.fetch(new Request(O + "/lectura/" + TL, { method: "POST", body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list" }) }), env)).json();
const nom = lista.result.tools.map(x => x.name);
assert.ok(nom.includes("buscar_cliente") && nom.includes("productos_tienda")); assert.ok(!nom.includes("comprobante") && !nom.includes("anotar_venta"));
console.log("✓ la dirección de solo lectura ve clientes y tienda, sin vender");
// 9. Existencias de la tienda: recibir y contar
assert.match(await h("recibir_producto", { producto: "Pomada para peinar", cantidad: 4, costo_total: 20 }), /Pomada para peinar \(tienda\): ahora hay 4\. Gasto de \$20\.00/);
assert.match(await h("ajustar_inventario", { producto: "Gel con color negro", cantidad: 1 }), /Gel con color negro \(tienda\): ahora hay 1\./);
assert.equal(crm["ts_gel-color"].stock, 1);
assert.match(await h("ajustar_inventario", { producto: "Slime Gel", cantidad: 2 }), /puede ser/);
assert.match(await h("ajustar_inventario", { producto: "Gaseosa", cantidad: 9 }), /Gaseosa: ahora hay 9/);
console.log("✓ recibir y contar productos de la tienda, y las bebidas siguen igual");
console.log("9 pruebas pasaron");
