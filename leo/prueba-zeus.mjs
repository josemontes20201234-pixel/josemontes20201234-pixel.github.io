// Prueba local de las rutas de Zeus en el worker de Leo (sin internet: Claude, la Caja y el KV son de mentira).
// Uso: node leo/prueba-zeus.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker from "./src/index.js";

const AHORA = Date.parse("2026-12-10T15:00:00Z"); // jueves 10, 9:00 a. m. en El Salvador
Date.now = () => AHORA;
const MES = "ojo:gasto:2026-12";

const kv = new Map();
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", OJO_LIMITE: "3",
  LEO: {
    get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; },
    put: async (k, v) => { kv.set(k, String(v)); },
    delete: async (k) => { kv.delete(k); },
  },
};
const ctx = { waitUntil() {} };
const CLAVE = "b".repeat(40);
kv.set("ojo:huella", createHash("sha256").update(CLAVE).digest("hex"));
const CONECTOR = "https://conector.prueba/mcp/" + "c".repeat(48);
kv.set("zeus:conector", CONECTOR);

const AGENDA = { citas: [{ t: Date.parse("2026-12-10T14:00:00Z"), nombre: "Juan", tel: "7333-4444", servicio: "Corte clásico" }], cumple: [{ nombre: "Ana López", tel: "6061-0000" }], toca: [{ nombre: "Mario", tel: "7111-2222", dias: 29 }], bajo: [{ n: "Gaseosa", stock: 2 }], fiados: 5,
  programa: { meta: 8, premio: "corte gratis" }, premios: [{ nombre: "Rosa Díaz", tel: "7999-8888", sellos: 8 }] };
const HERR = ["resumen_caja", "precios", "anotar_venta", "anotar_gasto", "ver_movimientos", "borrar_movimiento", "ver_fiados", "registrar_pago_fiado", "ver_inventario", "recibir_producto", "ajustar_inventario", "clientes_que_toca_corte", "citas_de_hoy", "cumpleanos", "agenda_zeus", "agendar_cita"]
  .map(name => ({ name, description: "desc " + name, inputSchema: { type: "object", properties: {} } }));

let llamadasConector = [], llamadasClaude = [], respuestasClaude = [], conectorCaido = false, sinSaldo = false;
const respuestaCaja = (name, args) => ({
  resumen_caja: "Caja de Meraki · " + (args.periodo || "hoy") + "\nVentas que entraron: $12.00 (3 cobros, 3 servicios)",
  ver_fiados: "Te deben $5.00:\n- Luis: $5.00",
  agenda_zeus: JSON.stringify(AGENDA),
  anotar_venta: "✓ Anotado: Corte clásico $3.50 + Corte clásico $3.50 = $7.00 (efectivo). Hoy lleva $19.00 en caja. (En el CRM aparece al tocar ↻.)",
}[name] || "ok " + name);
globalThis.fetch = async (url, op = {}) => {
  url = String(url);
  if (url === CONECTOR) {
    const m = JSON.parse(op.body);
    if (m.method === "tools/list") return Response.json({ jsonrpc: "2.0", id: m.id, result: { tools: HERR } });
    llamadasConector.push({ name: m.params.name, args: m.params.arguments });
    if (conectorCaido) return Response.json({ jsonrpc: "2.0", id: m.id, result: { content: [{ type: "text", text: "Error: La sesión de Meraki CRM venció. Volvé a tocar «Conectar con Claude» en Ajustes del CRM." }], isError: true } });
    return Response.json({ jsonrpc: "2.0", id: m.id, result: { content: [{ type: "text", text: respuestaCaja(m.params.name, m.params.arguments || {}) }] } });
  }
  if (url === "https://api.anthropic.com/v1/messages") {
    llamadasClaude.push(JSON.parse(op.body));
    if (sinSaldo) return new Response(JSON.stringify({ type: "error", error: { type: "invalid_request_error", message: "Your credit balance is too low to access the Anthropic API. Please go to Plans & Billing to upgrade or purchase credits." } }), { status: 400 });
    const r = respuestasClaude.shift(); assert.ok(r, "Claude fue llamado sin respuesta preparada");
    return Response.json(r);
  }
  throw new Error("fetch inesperado: " + url);
};
const texto = (t, usage = { input_tokens: 1200, output_tokens: 30 }) => ({ stop_reason: "end_turn", content: [{ type: "text", text: t }], usage });
const herramienta = (name, input, usage = { input_tokens: 1000, output_tokens: 50 }) => ({ stop_reason: "tool_use", content: [{ type: "tool_use", id: "tu_" + name, name, input }], usage });

async function zeus(ruta, cuerpo = {}, clave = CLAVE) {
  const r = await worker.fetch(new Request("https://leo.prueba" + ruta, { method: "POST", headers: { "x-ojo": clave, "content-type": "application/json" }, body: JSON.stringify(cuerpo) }), env, ctx);
  return { status: r.status, j: await r.json() };
}
let pasan = 0;
async function prueba(nombre, fn) { llamadasConector = []; conectorCaido = false; sinSaldo = false; respuestasClaude = []; await fn(); pasan++; console.log("✓ " + nombre); }

await prueba("con la clave equivocada no entra", async () => {
  assert.equal((await zeus("/zeus/agenda", {}, "x".repeat(40))).status, 403);
  assert.equal((await zeus("/zeus/chat", { texto: "hola" }, "corta")).status, 403);
});

let pendiente;
await prueba("una venta queda pendiente y no se anota sin el sí", async () => {
  kv.delete(MES);
  respuestasClaude = [herramienta("anotar_venta", { servicios: ["Corte clásico", "Corte clásico"], pago: "efectivo" }), texto("Voy a anotar dos cortes clásicos, $7.00 en efectivo. ¿Lo anoto?")];
  const { status, j } = await zeus("/zeus/chat", { texto: "cobré dos cortes clásicos" });
  assert.equal(status, 200);
  assert.ok(j.pendiente && j.pendiente.id, "debe venir una acción pendiente");
  assert.match(j.pendiente.resumen, /Corte clásico/);
  assert.match(j.texto, /¿Lo anoto\?/);
  assert.ok(!llamadasConector.some(c => c.name === "anotar_venta"), "no se debe anotar antes del sí");
  pendiente = j.pendiente.id;
});
await prueba("el gasto de Claude se suma al mes", async () => {
  // (1000 + 1200) × $2/M + (50 + 30) × $10/M = $0.0052
  assert.equal(Number(kv.get(MES)), 0.0052);
});
await prueba("con el sí se anota y la respuesta se puede leer en voz alta", async () => {
  const { j } = await zeus("/zeus/confirmar", { id: pendiente, si: true });
  const c = llamadasConector.find(x => x.name === "anotar_venta");
  assert.ok(c, "debe anotar"); assert.deepEqual(c.args.servicios, ["Corte clásico", "Corte clásico"]);
  assert.match(j.texto, /Anotado/); assert.doesNotMatch(j.texto, /En el CRM|✓/);
  const otra = await zeus("/zeus/confirmar", { id: pendiente, si: true });
  assert.match(otra.j.texto, /venció|ya se anotó/); // no se anota dos veces
  assert.equal(llamadasConector.filter(x => x.name === "anotar_venta").length, 1);
});
await prueba("si Jose dice que no, no se anota nada", async () => {
  respuestasClaude = [herramienta("anotar_gasto", { monto: 10, categoria: "insumos", detalle: "navajas" }), texto("Anoto un gasto de $10.00 en navajas. ¿Lo anoto?")];
  const { j } = await zeus("/zeus/chat", { texto: "gasté diez en navajas" });
  const r = await zeus("/zeus/confirmar", { id: j.pendiente.id, si: false });
  assert.match(r.j.texto, /no anoté/i);
  assert.ok(!llamadasConector.some(c => c.name === "anotar_gasto"));
});
await prueba("con el tope gastado no llama a Claude, pero la agenda sí funciona", async () => {
  kv.set(MES, "3");
  const antes = llamadasClaude.length;
  const { j } = await zeus("/zeus/chat", { texto: "¿cuánto llevo?" });
  assert.equal(j.agotado, true); assert.match(j.texto, /3 dólares/);
  const r = await zeus("/zeus/resumen", { tipo: "manana" });
  assert.equal(r.j.agotado, true);
  assert.equal(llamadasClaude.length, antes);
  const a = await zeus("/zeus/agenda");
  assert.equal(a.j.citas[0].nombre, "Juan"); assert.equal(a.j.gastado, 3); assert.equal(a.j.limite, 3);
  kv.delete(MES);
});
await prueba("sin saldo en Anthropic: marca el aviso y la agenda lo dice", async () => {
  sinSaldo = true;
  const { j } = await zeus("/zeus/chat", { texto: "hola" });
  assert.equal(j.sin_saldo, true); assert.match(j.texto, /saldo/);
  assert.ok(kv.get("zeus:sin_saldo"));
  const a = await zeus("/zeus/agenda");
  assert.equal(a.j.sin_saldo, true);
  kv.delete("zeus:sin_saldo");
});
await prueba("Mateo también marca el aviso de saldo", async () => {
  sinSaldo = true;
  const r = await worker.fetch(new Request("https://leo.prueba/ojo", { method: "POST", headers: { "x-ojo": CLAVE, "content-type": "application/json" }, body: JSON.stringify({ imagen: "aGVsbG8=", pregunta: "¿qué ves?" }) }), env, ctx);
  assert.equal(r.status, 502);
  assert.ok(kv.get("zeus:sin_saldo"));
  kv.delete("zeus:sin_saldo");
});
await prueba("si la Caja falla, Claude recibe el error y la agenda lo dice", async () => {
  conectorCaido = true;
  respuestasClaude = [herramienta("resumen_caja", { periodo: "hoy" }), texto("No pude leer la Caja: la sesión del CRM venció.")];
  await zeus("/zeus/chat", { texto: "¿cuánto llevo hoy?" });
  const ultima = llamadasClaude[llamadasClaude.length - 1];
  const resultado = ultima.messages[ultima.messages.length - 1].content[0];
  assert.equal(resultado.type, "tool_result"); assert.match(resultado.content, /venció/);
  const a = await zeus("/zeus/agenda");
  assert.match(a.j.error, /venció/);
});
await prueba("resumen de la mañana: una sola llamada a Claude, sin herramientas, con la agenda", async () => {
  respuestasClaude = [texto("Buenos días, Jose. Hoy tenés una cita a las 8.")];
  const antes = llamadasClaude.length;
  const { j } = await zeus("/zeus/resumen", { tipo: "manana" });
  assert.equal(llamadasClaude.length, antes + 1);
  const pedido = llamadasClaude[antes];
  assert.equal(pedido.tools, undefined);
  assert.match(JSON.stringify(pedido.messages), /Juan/);
  assert.match(JSON.stringify(pedido.messages), /premio/i); // quién tiene su premio listo de la Tarjeta Meraki
  assert.match(JSON.stringify(pedido.messages), /Rosa Díaz/);
  assert.doesNotMatch(JSON.stringify(pedido.messages), /7999/); // sin teléfonos de clientes para Claude
  assert.equal(j.texto, "Buenos días, Jose. Hoy tenés una cita a las 8.");
  assert.equal(j.ok, true, "un resumen de verdad viene marcado ok para que el teléfono lo guarde");
  assert.ok(llamadasConector.some(c => c.name === "resumen_caja" && c.args.periodo === "ayer"));
});
await prueba("resumen del lunes: pide la semana pasada", async () => {
  respuestasClaude = [texto("La semana pasada entraron $120.")];
  await zeus("/zeus/resumen", { tipo: "semana" });
  assert.ok(llamadasConector.some(c => c.name === "resumen_caja" && c.args.periodo === "semana_pasada"));
});
await prueba("sin la dirección de la Caja, Zeus lo dice en vez de inventar", async () => {
  kv.delete("zeus:conector");
  const a = await zeus("/zeus/agenda");
  assert.match(a.j.error, /no está conectado a la Caja/);
  kv.set("zeus:conector", CONECTOR);
});
await prueba("usa el enlace interno al conector (Cloudflare no deja que un worker llame a otro por workers.dev)", async () => {
  const porEnlace = [];
  env.CONECTOR = {};
  const fetchPublico = globalThis.fetch;
  globalThis.fetch = async (url, op) => { if (String(url) === CONECTOR && !op.__interno) throw new Error("no debe salir por internet"); return fetchPublico(url, op); };
  try {
    env.CONECTOR.fetch = async (req) => { porEnlace.push(new URL(req.url).pathname); return fetchPublico(CONECTOR, { method: "POST", body: await req.text(), __interno: true }); };
    const a = await zeus("/zeus/agenda");
    assert.equal(a.j.citas[0].nombre, "Juan");
    assert.deepEqual(porEnlace, ["/mcp/" + "c".repeat(48)]);
  } finally { globalThis.fetch = fetchPublico; delete env.CONECTOR; }
});
await prueba("Zeus apaga el pensamiento previo de Sonnet 5.5 (between_tools) para gastar menos", async () => {
  respuestasClaude = [texto("Hoy llevás $0.00.")];
  await zeus("/zeus/chat", { texto: "¿cuánto llevo?" });
  assert.deepEqual(llamadasClaude[llamadasClaude.length - 1].thinking, { type: "between_tools" });
  respuestasClaude = [texto("Buenos días.")];
  await zeus("/zeus/resumen", { tipo: "manana" });
  assert.deepEqual(llamadasClaude[llamadasClaude.length - 1].thinking, { type: "between_tools" });
});
await prueba("si Claude no alcanza a escribir el resumen, no dice que no hay nada", async () => {
  respuestasClaude = [{ stop_reason: "max_tokens", content: [{ type: "thinking", thinking: "", signature: "x" }], usage: { input_tokens: 900, output_tokens: 450 } }];
  const { j } = await zeus("/zeus/resumen", { tipo: "manana" });
  assert.doesNotMatch(j.texto, /nada que contar/);
  assert.match(j.texto, /no me salió/i);
  assert.ok(!j.ok, "un aviso de que no salió no se marca ok (el teléfono no lo guarda como resumen del día)");
});
await prueba("si Claude se queda dando vueltas sin responder, Zeus no dice «Listo»", async () => {
  respuestasClaude = Array.from({ length: 5 }, () => herramienta("ver_fiados", {}, { input_tokens: 100, output_tokens: 10 }));
  const { j } = await zeus("/zeus/chat", { texto: "¿quién me debe?" });
  assert.notEqual(j.texto, "Listo.");
  assert.match(j.texto, /otra vez/);
});
await prueba("las herramientas van con caché para que las vueltas siguientes salgan más baratas", async () => {
  respuestasClaude = [texto("Nadie te debe.")];
  await zeus("/zeus/chat", { texto: "¿quién me debe?" });
  const tools = llamadasClaude[llamadasClaude.length - 1].tools;
  assert.deepEqual(tools[tools.length - 1].cache_control, { type: "ephemeral" });
  assert.ok(tools.slice(0, -1).every(t => !t.cache_control));
});
await prueba("Zeus sabe la meta del mes que Jose puso en la app (y no inventa una si no viene)", async () => {
  respuestasClaude = [texto("Vas bien.")];
  await zeus("/zeus/chat", { texto: "¿cómo voy con mi meta?", meta: 1000 });
  const sis = llamadasClaude[llamadasClaude.length - 1].system;
  assert.match(sis, /meta del mes[^.]*\$1,000/i);
  assert.match(sis, /ventas menos gastos|ventas − gastos/i);
  respuestasClaude = [texto("Vas bien.")];
  await zeus("/zeus/chat", { texto: "¿cómo voy?" });
  assert.doesNotMatch(llamadasClaude[llamadasClaude.length - 1].system, /meta del mes/i);
  respuestasClaude = [texto("Vas bien.")];
  await zeus("/zeus/chat", { texto: "¿cómo voy?", meta: "<script>" });
  assert.doesNotMatch(llamadasClaude[llamadasClaude.length - 1].system, /meta del mes|script/i);
});
await prueba("apartar una cita por voz: queda pendiente hasta el sí y la app sabe que es una cita", async () => {
  respuestasClaude = [herramienta("agendar_cita", { fecha: "2026-12-11", hora: 15, nombre: "Carlos" }), texto("Te aparto a Carlos mañana viernes a las 3:00 p. m. ¿La aparto?")];
  const { j } = await zeus("/zeus/chat", { texto: "apartale a Carlos mañana a las 3" });
  assert.equal(j.pendiente.tipo, "cita");
  assert.match(j.pendiente.resumen, /Cita: Carlos · viernes 11\/12 · 3:00 p\. m\./);
  assert.ok(!llamadasConector.some(c => c.name === "agendar_cita"), "no se aparta antes del sí");
  const r = await zeus("/zeus/confirmar", { id: j.pendiente.id, si: true });
  const c = llamadasConector.find(x => x.name === "agendar_cita");
  assert.ok(c, "con el sí se aparta"); assert.equal(c.args.hora, 15);
  assert.equal(r.j.hecho, true);
});
await prueba("las ventas siguen diciendo que son de la Caja", async () => {
  respuestasClaude = [herramienta("anotar_gasto", { monto: 3, detalle: "jabón" }), texto("Anoto $3.00 de jabón. ¿Lo anoto?")];
  const { j } = await zeus("/zeus/chat", { texto: "gasté 3 en jabón" });
  assert.equal(j.pendiente.tipo, "caja");
});
await prueba("recordatorio por voz: vuelve al teléfono con la hora exacta, sin pedir confirmación", async () => {
  respuestasClaude = [herramienta("poner_recordatorio", { texto: "Comprar navajas", fecha: "2026-12-11", hora: "09:00" }), texto("Listo, mañana a las 9:00 a. m. te recuerdo comprar navajas.")];
  const { j } = await zeus("/zeus/chat", { texto: "recordame comprar navajas mañana a las 9" });
  assert.deepEqual(j.recordatorios, [{ texto: "Comprar navajas", t: Date.parse("2026-12-11T15:00:00Z") }]);
  assert.equal(j.pendiente, undefined);
  const res = llamadasClaude[llamadasClaude.length - 1].messages.at(-1).content[0];
  assert.equal(res.type, "tool_result"); assert.ok(!res.is_error); assert.match(res.content, /viernes 11 de diciembre a las 9:00 a\. m\./);
});
await prueba("un recordatorio en el pasado o con la hora mal no se pone", async () => {
  respuestasClaude = [herramienta("poner_recordatorio", { texto: "Algo", fecha: "2026-12-09", hora: "09:00" }), texto("Esa hora ya pasó.")];
  let r = await zeus("/zeus/chat", { texto: "recordame algo ayer" });
  assert.equal(r.j.recordatorios, undefined);
  assert.equal(llamadasClaude[llamadasClaude.length - 1].messages.at(-1).content[0].is_error, true);
  respuestasClaude = [herramienta("poner_recordatorio", { texto: "Algo", fecha: "2026-12-11", hora: "25:99" }), texto("¿A qué hora?")];
  r = await zeus("/zeus/chat", { texto: "recordame algo" });
  assert.equal(r.j.recordatorios, undefined);
});
await prueba("Zeus tiene poner_recordatorio aunque la Caja no responda, y la caché sigue al final", async () => {
  respuestasClaude = [texto("Hola.")];
  await zeus("/zeus/chat", { texto: "hola" });
  let tools = llamadasClaude[llamadasClaude.length - 1].tools;
  assert.ok(tools.some(t => t.name === "poner_recordatorio") && tools.some(t => t.name === "agendar_cita"));
  assert.deepEqual(tools[tools.length - 1].cache_control, { type: "ephemeral" });
  kv.delete("zeus:conector");
  respuestasClaude = [texto("Hola.")];
  await zeus("/zeus/chat", { texto: "hola" });
  tools = llamadasClaude[llamadasClaude.length - 1].tools;
  assert.deepEqual(tools.map(t => t.name), ["poner_recordatorio"]);
  kv.set("zeus:conector", CONECTOR);
});
console.log(pasan + " pruebas pasaron");
