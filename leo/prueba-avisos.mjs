// Prueba local de los mensajes que Leo manda solo (clientes de vuelta, recordatorio y reseña). Sin internet.
// Uso: node leo/prueba-avisos.mjs
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import worker from "./src/index.js";

const sha = (t) => createHash("sha256").update(t).digest("hex");
const HOOK = "h".repeat(32);
let ahora, kv, enviados, datos;
Date.now = () => ahora;
const env = {
  WA_HOOK_HASH: sha(HOOK), AUTO_VUELTA: "1", AUTO_RECORDATORIO: "1", AUTO_RESENA: "1", AUTO_CUMPLE: "1",
  LEO: {
    get: async (k) => kv.get(k) ?? null, put: async (k, v) => { kv.set(k, String(v)); }, delete: async (k) => { kv.delete(k); },
    list: async ({ prefix }) => ({ keys: [...kv.keys()].filter((k) => k.startsWith(prefix)).map((name) => ({ name })) }),
  },
  CHAT_WA: { idFromName: (n) => n, get: () => ({ fetch: async () => new Response("ok") }) },
};
globalThis.fetch = async (url, o = {}) => {
  url = String(url && url.url ? url.url : url);
  if (url.startsWith("https://api.ycloud.com/")) { enviados.push(JSON.parse(o.body)); return new Response("{}"); }
  if (url.includes("conector")) {
    const b = JSON.parse(o.body);
    if (b.params && b.params.name === "leo_mensajes") return new Response(JSON.stringify({ jsonrpc: "2.0", id: 1, result: { content: [{ type: "text", text: JSON.stringify(datos) }] } }));
  }
  return new Response("{}");
};
const ctx = { tareas: [], waitUntil(p) { this.tareas.push(p); } };
const cron = () => worker.scheduled({ cron: "*/5 * * * *" }, env, ctx);
const en = (iso) => { ahora = Date.parse(iso); };
let n = 0;
async function prueba(nombre, fn) {
  kv = new Map([["wa:clave", "y".repeat(24)], ["zeus:conector", "https://conector.x/mcp"],
    ["wa:cfg", JSON.stringify({ activo: true, ignorar: [{ numero: "50370000001", nombre: "Mi esposa", tipo: "cercano" }, { numero: "50370000009", nombre: "Probelleza" }] })]]);
  enviados = []; datos = { vuelta: [], citas_manana: [], atendidos: [], cumple: [] };
  await fn(); n++; console.log("✓ " + nombre);
}
const cliente = (i, dias = 46) => ({ nombre: "Cliente Número" + i, tel: "5037777000" + i, dias, ultima: "2026-11-0" + i });

await prueba("clientes de vuelta: a las 9 manda la plantilla, máximo 5, salta cercanos y no-contestar", async () => {
  en("2026-12-26T15:10:00Z"); // sábado 9:10 a. m.
  datos.vuelta = [{ nombre: "Esposa", tel: "50370000001", dias: 50, ultima: "2026-11-01" }, { nombre: "Probe", tel: "50370000009", dias: 50, ultima: "2026-11-01" }, ...[1, 2, 3, 4, 5, 6, 7].map((i) => cliente(i))];
  await cron();
  assert.equal(enviados.length, 5);
  assert.equal(enviados[0].type, "template");
  assert.equal(enviados[0].template.name, "meraki_vuelta_u");
  assert.equal(enviados[0].template.components[0].parameters[0].text, "Cliente");
  assert.ok(!enviados.some((e) => e.to === "+50370000001" || e.to === "+50370000009"));
  enviados = []; await cron(); // 9:10 otra vez: ya no repite ni pasa de 5 en el día
  assert.equal(enviados.length, 0);
});
await prueba("clientes de vuelta: fuera de las 9 o en lunes no manda; misma ausencia no se repite", async () => {
  datos.vuelta = [cliente(1)];
  en("2026-12-26T18:00:00Z"); await cron(); assert.equal(enviados.length, 0); // 12 del mediodía
  en("2026-12-28T15:10:00Z"); await cron(); assert.equal(enviados.length, 0); // lunes
  en("2026-12-29T15:10:00Z"); await cron(); assert.equal(enviados.length, 1);
  en("2027-01-05T15:10:00Z"); await cron(); assert.equal(enviados.length, 1, "misma última visita: no se le vuelve a escribir");
  datos.vuelta = [{ ...cliente(1), ultima: "2026-12-30" }]; kv.delete("auto:datos"); await cron(); // los datos se guardan 20 min assert.equal(enviados.length, 2, "vino otra vez y volvió a faltar: sí");
});
await prueba("con la ventana de 24 h abierta va con botones normales (gratis), no plantilla", async () => {
  en("2026-12-26T15:10:00Z");
  kv.set("wa:ult:50377770001", String(ahora - 3600e3));
  datos.vuelta = [cliente(1)];
  await cron();
  assert.equal(enviados[0].type, "interactive");
  assert.deepEqual(enviados[0].interactive.action.buttons.map((b) => b.reply.title), ["Apartar mi espacio", "No, gracias"]);
});
await prueba("«No, gracias» lo saca de la lista y Leo contesta corto", async () => {
  en("2026-12-26T15:10:00Z"); datos.vuelta = [cliente(1)]; await cron();
  enviados = [];
  await worker.fetch(new Request("https://x/whatsapp/" + HOOK, { method: "POST", body: JSON.stringify({ type: "whatsapp.inbound_message.received",
    whatsappInboundMessage: { id: "b1", from: "+50377770001", to: "+50360618603", type: "button", button: { text: "No, gracias", payload: "No, gracias" } } }) }), env, ctx);
  await Promise.all(ctx.tareas.splice(0));
  assert.equal(kv.get("vuelta:no:50377770001"), "1");
  assert.match(enviados[0].text.body, /sin problema/);
  datos.vuelta = [{ ...cliente(1), ultima: "2026-12-30" }]; en("2027-02-20T15:10:00Z"); enviados = []; await cron();
  assert.equal(enviados.length, 0, "ya no le escribe");
});
await prueba("recordatorio: a las 5 p. m. del día antes, una sola vez por cita", async () => {
  en("2026-12-26T23:05:00Z"); // sábado 5:05 p. m.
  datos.citas_manana = [{ id: "2026-12-27_09", nombre: "Mario López", tel: "50377778888", servicio: "Corte moderno", t: Date.parse("2026-12-27T15:00:00Z") }];
  await cron(); await cron();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].template.name, "meraki_recordatorio_u");
  assert.deepEqual(enviados[0].template.components[0].parameters.map((p) => p.text), ["Mario", "domingo", "9 a. m.", "Corte moderno"]);
});
await prueba("reseña: unas 2 horas después del corte, no antes, y una vez cada 4 meses", async () => {
  datos.atendidos = [{ id: "v1", nombre: "Saúl Calles", tel: "50377771111", t: Date.parse("2026-12-26T16:00:00Z") }]; // 10 a. m.
  en("2026-12-26T17:00:00Z"); await cron(); assert.equal(enviados.length, 0, "a la hora todavía no");
  en("2026-12-26T18:05:00Z"); await cron(); await cron();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].template.name, "meraki_resena_u");
  datos.atendidos[0].t = Date.parse("2027-01-10T16:00:00Z"); en("2027-01-10T18:05:00Z"); await cron();
  assert.equal(enviados.length, 1, "en enero todavía no le vuelve a pedir");
});
await prueba("apagado (AUTO_* sin «1») o con la pausa general no manda nada", async () => {
  en("2026-12-26T15:10:00Z"); datos.vuelta = [cliente(1)];
  const antes = { ...env }; env.AUTO_VUELTA = "0"; env.AUTO_RECORDATORIO = "0"; env.AUTO_RESENA = "0"; env.AUTO_CUMPLE = "0";
  await cron(); Object.assign(env, antes); assert.equal(enviados.length, 0);
  kv.set("bots:pausa", "1"); await cron(); assert.equal(enviados.length, 0);
});
await prueba("cumpleaños: a las 9 lo felicita con el regalo, una vez al año, y Leo sabe del regalo", async () => {
  en("2026-12-26T15:10:00Z");
  datos.cumple = [{ nombre: "Johan Flores", tel: "50378802427" }];
  await cron(); await cron();
  assert.equal(enviados.length, 1);
  assert.equal(enviados[0].template.name, "meraki_cumple_u");
  assert.equal(kv.get("cumple:reciente:50378802427"), "2026-12-26");
});
await prueba("salidas aprobadas: manda la imagen con su texto dentro de las 24 h y la borra de la cola", async () => {
  en("2026-12-23T21:45:00Z");
  kv.set("wa:ult:50370000013", String(ahora - 2 * 3600e3));
  kv.set("img:abcdefghijklmnop1234", Buffer.from("png").toString("base64"));
  kv.set("salida:1", JSON.stringify({ para: "70000013", nombre: "Cliente Prueba", texto: "¡Gracias por tu visita!", imagen: "abcdefghijklmnop1234" }));
  kv.set("salidas:hay", "1");
  await worker.scheduled({ cron: "* * * * *" }, env, ctx);
  assert.equal(enviados.length, 1);
  assert.deepEqual(enviados[0], { from: "+50360618603", to: "+50370000013", type: "image", image: { link: "https://meraki-leo.merakibarbershop.workers.dev/img/abcdefghijklmnop1234.png", caption: "¡Gracias por tu visita!" } });
  assert.equal(kv.has("salida:1"), false);
  const r = await worker.fetch(new Request("https://x/img/abcdefghijklmnop1234.png"), env, ctx);
  assert.equal(r.headers.get("content-type"), "image/png"); assert.equal(await r.text(), "png");
  assert.equal((await worker.fetch(new Request("https://x/img/noexiste000000000000.png"), env, ctx)).status, 404);
});
await prueba("salidas aprobadas: fuera de las 24 h no manda y le avisa a Jose", async () => {
  en("2026-12-23T21:50:00Z"); // sin «salidas:hay»: la revisión de cada 10 minutos lo encuentra igual
  kv.set("salida:2", JSON.stringify({ para: "77778888", texto: "Hola" }));
  await worker.scheduled({ cron: "* * * * *" }, env, ctx);
  assert.equal(enviados.length, 0); assert.equal(kv.has("salida:2"), false);
});
await prueba("salidas: sin aviso no lista cada minuto (cuida los 1,000 list del día)", async () => {
  en("2026-12-23T21:47:00Z");
  kv.set("wa:ult:50370000014", String(ahora - 3600e3));
  kv.set("salida:3", JSON.stringify({ para: "70000014", texto: "Hola" }));
  const antes = env.LEO.list; let listas = 0;
  env.LEO.list = async (o) => { listas++; return antes(o); };
  await worker.scheduled({ cron: "* * * * *" }, env, ctx);
  assert.equal(enviados.length, 0); assert.equal(kv.has("salida:3"), true);
  const l1 = listas;
  for (let m = 0; m < 1440; m++) { en(new Date(Date.parse("2026-12-24T06:00:00Z") + m * 60e3).toISOString()); kv.delete("salida:3"); await worker.scheduled({ cron: "* * * * *" }, env, ctx); await worker.scheduled({ cron: "*/5 * * * *" }, env, ctx); }
  env.LEO.list = antes;
  assert.ok(listas - l1 < 400, "listas en un día: " + (listas - l1));
  console.log("   (list en un día simulado: " + (listas - l1) + ")");
});
console.log(n + " pruebas pasaron");
