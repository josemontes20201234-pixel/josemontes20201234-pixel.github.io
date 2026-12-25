// Prueba local de los bots de Meraki en Leo (sin internet: Claude, YCloud y el KV son de mentira).
// Cubre: tope de gasto y modelo barato, mensaje fijo sin saldo, pausa general, círculo cercano (aviso y mensaje de respaldo),
// conocidos (Leo contesta como asistente y pasa el recado) y la central de Telegram.
// Uso: node leo/prueba-bots.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker, { ChatWA } from "./src/index.js";

const AHORA = Date.parse("2026-12-19T16:00:00Z"); // sábado 19, 10:00 a. m. en El Salvador
let ahora = AHORA;
Date.now = () => ahora;
const MES = "leo:gasto:2026-12";
const sha = (t) => createHash("sha256").update(t).digest("hex");
const HOOK = "h".repeat(32), CLAVE_APP = "a".repeat(40), TG = "t".repeat(32);

let kv, enviados, claude, avisosTG, respuestaClaude, falloClaude;
const env = {
  LEO_ANTHROPIC_KEY: "sk-prueba", WA_HOOK_HASH: sha(HOOK), AVISOS_HASH: sha(CLAVE_APP), LEO_TOPE: "17",
  TG_TOKEN: "123:abc", TG_CHAT: "555", TG_HOOK_HASH: sha(TG),
  LEO: {
    get: async (k, tipo) => { const v = kv.get(k); return v == null ? null : tipo === "json" ? JSON.parse(v) : v; },
    put: async (k, v) => { kv.set(k, String(v)); },
    delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
};
const encolados = [];
env.CHAT_WA = { idFromName: (n) => n, get: () => ({ fetch: async (_u, o) => { encolados.push(JSON.parse(o.body)); return new Response("ok"); } }) };
const ctx = { tareas: [], waitUntil(p) { this.tareas.push(p); } };

globalThis.fetch = async (url, o = {}) => {
  url = String(url);
  if (url.startsWith("https://api.anthropic.com/")) {
    const b = JSON.parse(o.body); claude.push(b);
    if (falloClaude) return new Response(falloClaude, { status: 400 });
    return new Response(JSON.stringify(respuestaClaude(b)), { status: 200 });
  }
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}", { status: 200 }); }
  if (url.startsWith("https://api.telegram.org/")) { avisosTG.push(JSON.parse(o.body)); return new Response("{}", { status: 200 }); }
  return new Response("{}", { status: 200 });
};
function reiniciar() {
  kv = new Map(); enviados = []; claude = []; avisosTG = []; encolados.length = 0; falloClaude = null; ahora = AHORA;
  respuestaClaude = (b) => ({ model: b.model, content: [{ type: "text", text: "¡Hola! Soy Leo 🦁" }], usage: { input_tokens: 1000, output_tokens: 200 } });
  kv.set("wa:clave", "y".repeat(24));
  kv.set("wa:cfg", JSON.stringify({ activo: true, ignorar: [
    { numero: "50370000001", nombre: "Mi esposa", tipo: "cercano" },
    { numero: "50370000002", nombre: "Carlos Pérez", tipo: "conocido" },
    { numero: "50370000003", nombre: "Viejo de antes" },
  ] }));
}
const avisos = () => [...kv.keys()].filter((k) => /^aviso:\d/.test(k)).map((k) => kv.get(k)).join("\n");
const entra = (from, texto = "Hola") => worker.fetch(new Request("https://x/whatsapp/" + HOOK, { method: "POST", body: JSON.stringify({
  type: "whatsapp.inbound_message.received", whatsappInboundMessage: { id: "m" + Math.random(), from: "+" + from, to: "+50360618603", type: "text", text: { body: texto }, customerProfile: { name: "Perfil" } } }) }), env, ctx)
  .then(async (r) => { await Promise.all(ctx.tareas.splice(0)); return r; });
const eco = (to, texto) => worker.fetch(new Request("https://x/whatsapp/" + HOOK, { method: "POST", body: JSON.stringify({
  type: "whatsapp.smb.message.echoes", whatsappMessage: { to: "+" + to, from: "+50360618603", ...(texto ? { type: "text", text: { body: texto } } : {}) } }) }), env, ctx).then(async () => { await Promise.all(ctx.tareas.splice(0)); });
const minuto = () => worker.scheduled({ cron: "* * * * *" }, env, ctx);
async function chatWA(cliente, texto, llego) { // corre el chat de un cliente como lo hace el Durable Object
  const guardado = new Map();
  const state = { storage: { get: async (k) => guardado.get(k), put: async (k, v) => guardado.set(k, v), delete: async (k) => guardado.delete(k), setAlarm: async () => {} } };
  const c = new ChatWA(state, env);
  await c.fetch(new Request("https://chat/encolar", { method: "POST", body: JSON.stringify({ id: "x" + Math.random(), de: "50360618603", cliente, nombre: "", tipo: "text", texto, ...(llego ? { llego } : {}) }) }));
  await c.alarm();
  return guardado;
}
let n = 0;
async function prueba(nombre, fn) { reiniciar(); await fn(); n++; console.log("✓ " + nombre); }

await prueba("cliente normal: se encola y Leo le contesta con Sonnet, y el gasto se anota", async () => {
  await entra("50377778888");
  assert.equal(encolados.length, 1);
  await chatWA("50377778888", "¿Cuánto cuesta el corte?");
  assert.equal(claude[0].model, "claude-sonnet-5-5");
  assert.equal(enviados.length, 1);
  assert.ok(Number(kv.get(MES)) > 0.0039 && Number(kv.get(MES)) < 0.0041); // 1000 × $2 + 200 × $10 por millón
});

await prueba("tope: desde el 90 % contesta con Haiku sin pensar; al 75 % avisa una sola vez", async () => {
  kv.set(MES, "12.749");
  await chatWA("50377778888", "Hola");
  assert.match(avisos(), /usó \$12\.75 de sus \$17/);
  kv.set(MES, "15.4");
  await chatWA("50377778888", "Hola");
  const ult = claude[claude.length - 1];
  assert.equal(ult.model, "claude-haiku-5-5");
  assert.deepEqual(ult.thinking, { type: "disabled" });
  assert.equal(ult.output_config, undefined);
});

await prueba("tope agotado: no llama a Claude, manda el mensaje fijo y avisa a Jose (una vez cada 3 horas)", async () => {
  kv.set(MES, "17");
  await chatWA("50377778888", "Hola");
  await chatWA("50377779999", "Hola");
  assert.equal(claude.length, 0);
  assert.equal(enviados.length, 2);
  assert.match(enviados[0].text.body, /ya le avisé a Jose/);
  assert.equal((avisos().match(/mensaje fijo/g) || []).length, 1);
});

await prueba("sin saldo en Claude: en vez de quedarse callado manda el mensaje fijo y avisa", async () => {
  falloClaude = '{"type":"error","error":{"message":"Your credit balance is too low"}}';
  await chatWA("50377778888", "Hola");
  assert.equal(enviados.length, 1);
  assert.match(enviados[0].text.body, /Jose te responde pronto|él te responde pronto/);
  assert.match(avisos(), /Recargá el saldo/);
});

await prueba("pausa general: no se encola nada, Instagram y correos tampoco trabajan", async () => {
  kv.set("bots:pausa", "1");
  await entra("50377778888");
  assert.equal(encolados.length, 0);
  await chatWA("50377778888", "Hola");
  assert.equal(claude.length, 0);
  assert.equal(enviados.length, 0);
});

await prueba("círculo cercano: no se le contesta; a los 20 min avisa a Jose y a los 60 Leo le escribe y se lo recuerda", async () => {
  await entra("50370000001", "Amor, ¿a qué hora venís?");
  assert.equal(encolados.length, 0);
  ahora += 10 * 6e4; await minuto();
  assert.equal(avisos(), "");
  ahora += 11 * 6e4; await minuto();
  assert.match(avisos(), /Mi esposa te escribió hace 20 minutos/);
  ahora += 5 * 6e4; await minuto();
  assert.equal((avisos().match(/hace 20 minutos/g) || []).length, 1);
  ahora += 35 * 6e4; await minuto();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].to, "+50370000001");
  assert.match(enviados[0].text.body, /^Hola 👋 Soy Leo, el asistente de Jose/);
  assert.match(avisos(), /Recordatorio: escribile a Mi esposa/);
  assert.equal(kv.get("wa:cercanos:pend"), undefined);
  assert.ok(kv.get("wa:cercleo:50370000001")); // queda marcado para contestar un «gracias»
});

await prueba("círculo cercano: si da las gracias después del mensaje de Leo, Leo contesta una sola vez y no vuelve a contar", async () => {
  await entra("50370000001", "Gracias Leo");
  assert.equal(enviados.length, 0); // antes de que Leo le escriba, el gracias es para Jose
  kv.delete("wa:cercanos:pend");
  kv.set("wa:cercleo:50370000001", String(ahora));
  await entra("50370000001", "Ok gracias Leo 🙏");
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].text.body, "¡Con gusto! 😊 Ya le avisé a Jose.");
  assert.equal(kv.get("wa:cercanos:pend"), undefined);
  await entra("50370000001", "Gracias");
  assert.equal(enviados.length, 1);
  await entra("50370000001", "¿Y a qué hora sale?");
  assert.equal(enviados.length, 1);
  assert.match(kv.get("wa:cercanos:pend"), /50370000001/);
});

await prueba("círculo cercano: si Jose le contesta a mano, no hay aviso ni mensaje", async () => {
  await entra("50370000001");
  ahora += 5 * 6e4; await eco("50370000001");
  ahora += 90 * 6e4; await minuto();
  assert.equal(avisos(), "");
  assert.equal(enviados.length, 0);
});

await prueba("callado (la esposa): Leo nunca le escribe, ni respaldo ni «con gusto»; a Jose sí le avisa una vez", async () => {
  kv.set("wa:cfg", JSON.stringify({ activo: true, cercanoAviso: 20, cercanoEscribir: 20, ignorar: [{ numero: "50370000001", nombre: "Mi esposa", tipo: "cercano", callado: true }] }));
  kv.set("wa:cercleo:50370000001", String(ahora)); // aunque quedara marcado de antes
  await entra("50370000001", "Gracias Leo 🙏");
  await entra("50370000001", "Amor, ¿a qué hora venís?");
  assert.equal(encolados.length, 0);
  ahora += 21 * 6e4; await minuto();
  assert.match(avisos(), /Mi esposa te escribió hace 21 minutos/);
  ahora += 120 * 6e4; await minuto(); await minuto();
  assert.equal((avisos().match(/Mi esposa te escribió/g) || []).length, 1);
  kv.set("salida:9", JSON.stringify({ para: "70000001", texto: "Hola" })); kv.set("salidas:hay", "1");
  kv.set("wa:ult:50370000001", String(ahora)); await minuto();
  assert.equal(enviados.length, 0, "a ella no le sale nada");
  // si Jose le contesta antes de los 20 minutos, tampoco hay aviso
  kv.delete("aviso:ultimo"); for (const k of [...kv.keys()]) if (/^aviso:\d/.test(k)) kv.delete(k);
  await entra("50370000001", "¿Ya comiste?");
  ahora += 5 * 6e4; await eco("50370000001");
  ahora += 30 * 6e4; await minuto();
  assert.equal(avisos(), "");
  assert.equal(enviados.length, 0);
});

await prueba("callado: guardar la lista desde Meraki CRM (que no sabe de «callado») no se lo quita", async () => {
  kv.set("wa:cfg", JSON.stringify({ activo: true, ignorar: [{ numero: "50370000001", nombre: "Mi esposa", tipo: "cercano", callado: true }, { numero: "50370000004", nombre: "Mamá", tipo: "cercano" }] }));
  const r = await worker.fetch(new Request("https://x/whatsapp-ajustes", { method: "POST", headers: { "x-avisos": CLAVE_APP },
    body: JSON.stringify({ ignorar: [{ numero: "7000-0001", nombre: "Mi esposa", tipo: "cercano" }, { numero: "7000-0004", nombre: "Mamá", tipo: "cercano", callado: "sí" }] }) }), env, ctx).then((x) => x.json());
  assert.deepEqual(r.ignorar, [{ numero: "50370000001", nombre: "Mi esposa", tipo: "cercano", callado: true }, { numero: "50370000004", nombre: "Mamá", tipo: "cercano" }]);
});

await prueba("número de antes sin tipo: Leo sigue sin contestarle y sin respaldo", async () => {
  await entra("50370000003");
  assert.equal(encolados.length, 0);
  ahora += 90 * 6e4; await minuto();
  assert.equal(enviados.length, 0);
});

await prueba("conocido: Leo le contesta como asistente y con la nota del recado", async () => {
  await entra("50370000002");
  assert.equal(encolados.length, 1);
  await chatWA("50370000002", "Decile a Jose que me llame");
  const sis = JSON.stringify(claude[0].system);
  assert.match(sis, /Carlos Pérez, conocido o familiar de Jose, NO un cliente/);
  assert.match(sis, /Recado de Carlos Pérez/);
});

await prueba("ajustes: guarda tipos, minutos y pausa, y devuelve el gasto", async () => {
  const pedir = (b) => worker.fetch(new Request("https://x/whatsapp-ajustes", { method: b ? "POST" : "GET", headers: { "x-avisos": CLAVE_APP }, ...(b ? { body: JSON.stringify(b) } : {}) }), env, ctx).then((r) => r.json());
  kv.set(MES, "3.456");
  let r = await pedir({ ignorar: [{ numero: "7000-0004", nombre: "Mamá", tipo: "cercano" }, { numero: "70000005", nombre: "Raro", tipo: "jefe" }], cercanoAviso: 15, cercanoEscribir: 45, pausa: true });
  if (r.error === undefined && r.ok === undefined) throw new Error("respuesta rara " + JSON.stringify(r));
  assert.equal(r.ok, true, JSON.stringify(r));
  assert.deepEqual(r.ignorar, [{ numero: "50370000004", nombre: "Mamá", tipo: "cercano" }, { numero: "50370000005", nombre: "Raro" }]);
  assert.equal(r.cercanoAviso, 15); assert.equal(r.cercanoEscribir, 45);
  assert.equal(r.pausa, true); assert.equal(r.gasto, 3.46); assert.equal(r.tope, 17);
  r = await pedir({ cercanoAviso: 50 });
  assert.match(r.error, /después del aviso/);
  r = await pedir({ pausa: false });
  assert.equal(r.pausa, false);
});

await prueba("Telegram: los avisos llegan, y solo el chat de Jose puede pausar", async () => {
  const tg = (chat, text) => worker.fetch(new Request("https://x/telegram/" + TG, { method: "POST", body: JSON.stringify({ message: { chat: { id: chat }, text } }) }), env, ctx).then(async () => { await Promise.all(ctx.tareas.splice(0)); });
  await tg(999, "/pausa");
  assert.equal(kv.get("bots:pausa"), undefined);
  await tg(999, "/start");
  assert.match(avisosTG[avisosTG.length - 1].text, /número de este chat es 999/);
  await tg(555, "/pausa");
  assert.equal(kv.get("bots:pausa"), "1");
  await tg(555, "/estado");
  assert.match(avisosTG[avisosTG.length - 1].text, /Bots en pausa/);
  await tg(555, "/seguir");
  assert.equal(kv.get("bots:pausa"), undefined);
  const r = await worker.fetch(new Request("https://x/telegram/otra", { method: "POST", body: "{}" }), env, ctx);
  assert.equal(r.status, 403);
  await entra("50370000001"); ahora += 21 * 6e4; await minuto();
  assert.ok(avisosTG.some((a) => a.chat_id === "555" && /hace 20 minutos/.test(a.text)));
});

await prueba("cliente: aunque Jose le escribió a mano hoy, Leo le sigue contestando y sabe lo que Jose dijo", async () => {
  await eco("50377778888", "Mañana te espero a las 9");
  ahora += 10 * 60e3;
  await chatWA("50377778888", "¿Y cuánto es el corte moderno?", ahora);
  assert.equal(claude.length, 1);
  assert.match(JSON.stringify(claude[0].system), /Mañana te espero a las 9/);
  assert.equal(enviados.length, 1);
});
await prueba("cliente: mientras Jose está en ese chat (3 minutos), Leo espera", async () => {
  await eco("50377778888", "Dame un ratito");
  ahora += 60e3;
  const g = await chatWA("50377778888", "Va", ahora);
  assert.equal(claude.length, 0);
  assert.equal(g.get("cola").length, 1, "el mensaje queda guardado para después");
});
await prueba("cliente: si Jose ya contestó lo que el cliente mandó, Leo no lo repite", async () => {
  const llego = ahora;
  ahora += 30e3; await eco("50377778888", "Sí, a las 9");
  ahora += 5 * 60e3;
  await chatWA("50377778888", "¿Mañana a las 9?", llego);
  assert.equal(claude.length, 0);
});
await prueba("cliente pide hablar con Jose: Leo le avisa, se despide y deja de contestar en ese chat", async () => {
  let paso = 0;
  respuestaClaude = (b) => (++paso === 1
    ? { model: b.model, stop_reason: "tool_use", content: [{ type: "tool_use", id: "t1", name: "avisar_a_jose", input: { motivo: "Quiere hablar con vos sobre un corte para su hijo", pasar_a_jose: true } }], usage: { input_tokens: 100, output_tokens: 20 } }
    : { model: b.model, content: [{ type: "text", text: "¡Va! Jose te escribe en cuanto pueda 💈" }], usage: { input_tokens: 100, output_tokens: 20 } });
  await chatWA("50377778888", "Quiero hablar con Jose", ahora);
  assert.ok(kv.get("wa:conjose:50377778888"));
  assert.match(avisos(), /🙋 .* quiere hablar con vos en WhatsApp: Quiere hablar con vos sobre un corte para su hijo/);
  assert.equal(enviados.length, 1);
  const antes = claude.length;
  ahora += 10 * 60e3;
  await chatWA("50377778888", "¿Hola?", ahora);
  assert.equal(claude.length, antes, "Leo ya no contesta en ese chat");
  await eco("50377778888", "Hola, aquí Jose");
  assert.ok(kv.get("wa:conjose:50377778888"), "sigue siendo de Jose mientras él escribe");
});
console.log(n + " pruebas pasaron");
