// Prueba local de la dirección de solo lectura (sin internet: el KV es de mentira).
// Uso: node conector/prueba-lectura.mjs
import assert from "node:assert/strict";
import worker from "./src/index.js";

const TOK = "a".repeat(48);
const kv = new Map([["tok", TOK]]);
const env = { KV: {
  get: async (k) => kv.get(k) ?? null,
  put: async (k, v) => { kv.set(k, String(v)); },
  delete: async (k) => { kv.delete(k); },
} };
const O = "https://meraki-conector.merakibarbershop.workers.dev";
const pedir = async (ruta, cuerpo, metodo = "POST") => {
  const r = await worker.fetch(new Request(O + ruta, { method: metodo, headers: { "content-type": "application/json" }, body: metodo === "POST" ? JSON.stringify(cuerpo ?? {}) : undefined }), env);
  return { s: r.status, j: await r.json().catch(() => null) };
};
const rpc = (id, method, params) => ({ jsonrpc: "2.0", id, method, ...(params ? { params } : {}) });

// 1. Sin la dirección completa no se puede pedir la de lectura
assert.equal((await pedir("/mcp/" + "b".repeat(48) + "/lectura")).s, 404);
assert.equal((await pedir("/mcp/" + TOK + "/lectura", null, "GET")).s, 405);

// 2. Con la dirección completa sale la de lectura, y es la misma si se pide otra vez
const a = await pedir("/mcp/" + TOK + "/lectura");
assert.equal(a.s, 200);
const m = a.j.url.match(/^https:\/\/meraki-conector\.merakibarbershop\.workers\.dev\/lectura\/([a-f0-9]{48})$/);
assert.ok(m, a.j.url);
const TL = m[1];
assert.notEqual(TL, TOK);
assert.equal((await pedir("/mcp/" + TOK + "/lectura")).j.url, a.j.url);
console.log("✓ la dirección completa da una dirección de lectura distinta y estable");

// 3. La dirección de lectura solo muestra herramientas de lectura
const lista = await pedir("/lectura/" + TL, rpc(1, "tools/list"));
const nombres = lista.j.result.tools.map(t => t.name);
assert.ok(nombres.includes("agenda_zeus") && nombres.includes("resumen_caja"));
for (const n of ["anotar_venta", "anotar_gasto", "borrar_movimiento", "agendar_cita", "registrar_pago_fiado", "recibir_producto", "ajustar_inventario"])
  assert.ok(!nombres.includes(n), n);
console.log("✓ solo lista herramientas de lectura (" + nombres.length + ")");

// 4. Y se niega a anotar o borrar, también en lotes
for (const n of ["anotar_venta", "borrar_movimiento", "agendar_cita"]) {
  const r = await pedir("/lectura/" + TL, rpc(2, "tools/call", { name: n, arguments: { pago: "efectivo", id: "v_x" } }));
  assert.equal(r.j.result.isError, true); assert.match(r.j.result.content[0].text, /solo puede leer/);
}
const lote = await pedir("/lectura/" + TL, [rpc(3, "tools/call", { name: "anotar_gasto", arguments: { monto: 5 } })]);
assert.equal(lote.j[0].result.isError, true);
console.log("✓ no anota, no borra ni aparta citas");

// 5. Una dirección de lectura equivocada no entra, y la dirección completa sigue igual
assert.equal((await pedir("/lectura/" + "c".repeat(48), rpc(4, "tools/list"))).s, 404);
assert.equal((await pedir("/lectura/" + TOK, rpc(5, "tools/list"))).s, 404);
const completa = await pedir("/mcp/" + TOK, rpc(6, "tools/list"));
assert.ok(completa.j.result.tools.some(t => t.name === "anotar_venta"));
console.log("✓ la dirección completa sigue teniendo todas sus herramientas");

// 6. Cambiar la de lectura deja sin efecto la anterior
const nueva = (await pedir("/mcp/" + TOK + "/lectura", { nueva: true })).j.url.split("/").pop();
assert.notEqual(nueva, TL);
assert.equal((await pedir("/lectura/" + TL, rpc(7, "tools/list"))).s, 404);
console.log("✓ al cambiarla, la anterior deja de servir");
console.log("6 pruebas pasaron");
