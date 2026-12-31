// Meraki · conector de Claude (servidor MCP) para la Caja del CRM
// Lee y escribe en Firebase (colección «crm», la misma copia de seguridad que usa la app Meraki CRM).
const FB_KEY = "AIzaSyCysp_Pr9o-LYM5td9wOGLNNvsSKaEx2MQ";
const ADMIN = "josemontes20201234@gmail.com";
const FS = "https://firestore.googleapis.com/v1/projects/meraki-barbershop/databases/(default)/documents";
const DIA = 86400000, SV = 6 * 3600000;

const SERV_ANTES = [["Corte clásico",3.5],["Corte moderno",4],["Combo el patrón",5],["Servicio full detalle",6],["Diseño de barba el patrón",3.5],["Perfilado express",2],["Ritual Meraki Spa",5]];
const SERV_NUEVOS = [["Corte clásico",4],["Corte moderno",5],["Combo el patrón",6.5],["Servicio full detalle",8],["Diseño de barba Meraki",4.5],["Perfilado express",2.5],["Ritual Meraki Spa",6.5]];
const INV_BASE = [{id:"cafe",n:"Café",p:0.3,stock:0,min:5},{id:"gaseosa",n:"Gaseosa",p:0.7,stock:0,min:6},{id:"jugo",n:"Jugo",p:0.6,stock:0,min:6},{id:"energy",n:"Energizante",p:0.65,stock:0,min:4}];
const CAT_G = {renta:"Renta", bebidas:"Bebidas y productos", insumos:"Insumos de barbería", servicios:"Luz, agua, internet", apps:"Apps y publicidad", tarjeta:"Pago de tarjeta", otro:"Otro"};
const PAGOS = ["efectivo","tarjeta","transferencia","regalo","fiado"];

const ymdSV = t => new Date(t - SV).toISOString().slice(0, 10);
const servicios = () => ymdSV(Date.now()) >= "2026-12-15" ? SERV_NUEVOS : SERV_ANTES;
const r2 = n => Math.round((Number(n) || 0) * 100) / 100;
const plata = n => (n < 0 ? "-$" : "$") + Math.abs(r2(n)).toFixed(2);
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
const sinTilde = s => String(s || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
const hoy0 = () => { const d = ymdSV(Date.now()); return new Date(d + "T00:00:00Z").getTime() + SV; };
const inicioSemana = () => { const h = hoy0(); const dow = new Date(h - SV).getUTCDay(); return h - ((dow + 6) % 7) * DIA; };
const inicioMes = () => { const d = ymdSV(Date.now()); return new Date(d.slice(0, 8) + "01T00:00:00Z").getTime() + SV; };
const rango = p => p === "semana" ? [inicioSemana(), Date.now() + DIA] : p === "semana_pasada" ? [inicioSemana() - 7 * DIA, inicioSemana()] : p === "mes" ? [inicioMes(), Date.now() + DIA] : p === "ayer" ? [hoy0() - DIA, hoy0()] : [hoy0(), hoy0() + DIA];
const hora = t => new Date(t - SV).toISOString().slice(11, 16);
const fecha = t => { const s = ymdSV(t); return s.slice(8) + "/" + s.slice(5, 7); };

// ---------- sesión de Jose → token de Firebase
async function idToken(env) {
  const c = await env.KV.get("ficha", "json");
  if (c && c.hasta > Date.now() + 60000) return c.t;
  const rt = await env.KV.get("rt"); if (!rt) throw new Error("Falta vincular: en Meraki CRM → Ajustes → Conectar con Claude.");
  const r = await fetch("https://securetoken.googleapis.com/v1/token?key=" + FB_KEY, { method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" }, body: "grant_type=refresh_token&refresh_token=" + encodeURIComponent(rt) });
  const j = await r.json().catch(() => ({}));
  if (!r.ok || !j.id_token) throw new Error("La sesión de Meraki CRM venció. Volvé a tocar «Conectar con Claude» en Ajustes del CRM.");
  if (j.refresh_token && j.refresh_token !== rt) await env.KV.put("rt", j.refresh_token);
  await env.KV.put("ficha", JSON.stringify({ t: j.id_token, hasta: Date.now() + Number(j.expires_in || 3600) * 1000 }));
  return j.id_token;
}
const emailDe = jwt => { try { return JSON.parse(atob(jwt.split(".")[1].replace(/-/g, "+").replace(/_/g, "/"))).email || ""; } catch { return ""; } };

function val(v) {
  if (!v) return null;
  if ("stringValue" in v) return v.stringValue; if ("integerValue" in v) return Number(v.integerValue); if ("doubleValue" in v) return v.doubleValue;
  if ("booleanValue" in v) return v.booleanValue; if ("timestampValue" in v) return v.timestampValue; if ("nullValue" in v) return null;
  if ("mapValue" in v) { const o = {}; const f = v.mapValue.fields || {}; for (const k in f) o[k] = val(f[k]); return o; }
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(val);
  return null;
}
async function listar(env, col) {
  const t = await idToken(env); let todos = [], pag = "";
  for (let i = 0; i < 30; i++) {
    const r = await fetch(FS + "/" + col + "?pageSize=300" + (pag ? "&pageToken=" + encodeURIComponent(pag) : ""), { headers: { authorization: "Bearer " + t } });
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error("Firebase (" + col + "): " + ((j.error && j.error.message) || r.status));
    for (const d of j.documents || []) { const o = {}; const f = d.fields || {}; for (const k in f) o[k] = val(f[k]); o.__id = d.name.split("/").pop(); todos.push(o); }
    if (!j.nextPageToken) break; pag = j.nextPageToken;
  }
  return todos;
}
// Solo los documentos de un rango de fechas (campo «cuando»): Firebase cobra una lectura por documento,
// y listar toda la colección en cada revisión se acababa las 50,000 lecturas gratis del día (24 dic).
async function porFecha(env, col, desdeMs, hastaMs) {
  const t = await idToken(env);
  const r = await fetch(FS + ":runQuery", { method: "POST", headers: { authorization: "Bearer " + t, "content-type": "application/json" },
    body: JSON.stringify({ structuredQuery: { from: [{ collectionId: col }], where: { compositeFilter: { op: "AND", filters: [
      { fieldFilter: { field: { fieldPath: "cuando" }, op: "GREATER_THAN_OR_EQUAL", value: { timestampValue: new Date(desdeMs).toISOString() } } },
      { fieldFilter: { field: { fieldPath: "cuando" }, op: "LESS_THAN", value: { timestampValue: new Date(hastaMs).toISOString() } } },
    ] } } } }) });
  const j = await r.json().catch(() => null);
  if (!r.ok || !Array.isArray(j)) throw new Error("Firebase (" + col + "): " + ((j && j[0] && j[0].error && j[0].error.message) || (j && j.error && j.error.message) || r.status));
  const todos = [];
  for (const x of j) { if (!x.document) continue; const o = {}; const f = x.document.fields || {}; for (const k in f) o[k] = val(f[k]); o.__id = x.document.name.split("/").pop(); todos.push(o); }
  return todos;
}
const rangoDias = dias => { const l = dias.slice().sort(); return [instante(l[0], 0).getTime(), instante(l[l.length - 1], 0).getTime() + DIA]; };
async function cargar(env) {
  const docs = await listar(env, "crm"), D = { ventas: [], gastos: [], fiados: [], inv: [], personas: [], tstock: [] };
  const map = { v_: "ventas", g_: "gastos", f_: "fiados", i_: "inv", p_: "personas" };
  for (const d of docs) { const k = d.__id.startsWith("ts_") ? "tstock" : map[d.__id.slice(0, 2)]; if (!k) continue; try { D[k].push(JSON.parse(d.d)); } catch {} }
  for (const b of INV_BASE) if (!D.inv.some(x => x.id === b.id)) D.inv.push(Object.assign({}, b));
  return D;
}
async function guardar(env, pref, obj) {
  obj.u = Date.now(); const t = await idToken(env);
  const r = await fetch(FS + "/crm/" + pref + obj.id, { method: "PATCH", headers: { authorization: "Bearer " + t, "content-type": "application/json" }, body: JSON.stringify({ fields: { d: { stringValue: JSON.stringify(obj) }, u: { integerValue: String(obj.u) } } }) });
  if (!r.ok) { const j = await r.json().catch(() => ({})); throw new Error("No se pudo guardar: " + ((j.error && j.error.message) || r.status)); }
}

// ---------- cálculos (los mismos del CRM)
const vivas = D => D.ventas.filter(v => !v.borrado);
const gVivos = D => D.gastos.filter(g => !g.borrado);
const dinero = v => v.pago === "regalo" || v.pago === "fiado" ? 0 : (Number(v.total) || 0);
const esServ = n => SERV_ANTES.concat(SERV_NUEVOS).some(s => s[0] === n);
const saldo = f => r2((Number(f.monto) || 0) - (f.abonos || []).reduce((s, a) => s + (Number(a.m) || 0), 0));
const buscar = (lista, txt, nom) => { const q = sinTilde(txt); return lista.find(x => sinTilde(nom(x)) === q) || lista.find(x => sinTilde(nom(x)).includes(q)) || lista.find(x => q.includes(sinTilde(nom(x)))); };

function resumen(D, periodo) {
  const [a, b] = rango(periodo), V = vivas(D).filter(v => v.t >= a && v.t < b), G = gVivos(D).filter(g => g.t >= a && g.t < b);
  const ing = V.reduce((s, v) => s + dinero(v), 0), gas = G.reduce((s, g) => s + (Number(g.monto) || 0), 0);
  const porP = {}; V.forEach(v => porP[v.pago] = (porP[v.pago] || 0) + (Number(v.total) || 0));
  const porS = {}; V.forEach(v => (v.items || []).forEach(i => { porS[i.n] = porS[i.n] || [0, 0]; porS[i.n][0]++; porS[i.n][1] += i.m; }));
  const cortes = V.reduce((s, v) => s + (v.items || []).filter(i => esServ(i.n)).length, 0);
  const fp = D.fiados.filter(f => !f.borrado && saldo(f) > 0.001), bajo = D.inv.filter(x => !x.borrado && (Number(x.stock) || 0) <= (Number(x.min) || 0));
  const mesT = vivas(D).filter(v => v.t >= inicioMes()).reduce((s, v) => s + dinero(v), 0);
  let t = "Caja de Meraki · " + ({ hoy: "hoy", ayer: "ayer", semana: "esta semana", semana_pasada: "la semana pasada", mes: "este mes" }[periodo] || "hoy") + "\n";
  t += "Ventas que entraron: " + plata(ing) + " (" + V.length + " cobros, " + cortes + " servicios)\nGastos: " + plata(gas) + "\nGanancia: " + plata(ing - gas) + "\n";
  if (Object.keys(porP).length) t += "Por forma de pago: " + Object.entries(porP).map(([k, m]) => k + " " + plata(m)).join(", ") + "\n";
  if (Object.keys(porS).length) t += "Lo vendido: " + Object.entries(porS).sort((x, y) => y[1][1] - x[1][1]).map(([k, o]) => k + " ×" + o[0] + " (" + plata(o[1]) + ")").join(", ") + "\n";
  t += "Este mes lleva " + plata(mesT) + ".\n";
  if (fp.length) t += "Te deben (fiados): " + plata(fp.reduce((s, f) => s + saldo(f), 0)) + " entre " + fp.length + (fp.length === 1 ? " persona.\n" : " personas.\n");
  if (bajo.length) t += "Inventario bajo: " + bajo.map(x => x.n + " (" + (Number(x.stock) || 0) + ")").join(", ") + ".\n";
  return t;
}

// Un documento suelto (por ejemplo config/programa) o null si no se pudo leer.
async function leerDoc(env, ruta) {
  const t = await idToken(env);
  const r = await fetch(FS + "/" + ruta, { headers: { authorization: "Bearer " + t } });
  if (!r.ok) return null;
  const j = await r.json().catch(() => null);
  if (!j || !j.fields) return null;
  const o = {}; for (const k in j.fields) o[k] = val(j.fields[k]);
  return o;
}

// ---------- clientes, citas y cumpleaños (también para Zeus)
const clientesTM = async env => { try { return await listar(env, "clientes"); } catch { return []; } };
// El programa de la Tarjeta Meraki: cuántos sellos llenan la tarjeta y cuál es el premio (lo pone Jose en la app de la Tarjeta).
async function programaTM(env) {
  let o = null; try { o = await leerDoc(env, "config/programa"); } catch {}
  return { meta: Math.max(1, Number(o && o.meta) || 8), premio: String((o && o.premio) || "corte gratis") };
}
// Citas: bloques de una hora (de 12 a 1 es el almuerzo), martes a domingo. Igual que Leo y la página de citas.
const HORAS = [6, 7, 8, 9, 10, 11, 13, 14, 15, 16];
const DIAS_L = ["domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado"];
const instante = (f, h) => new Date(f + "T" + String(h).padStart(2, "0") + ":00:00-06:00");
const hTxt = h => (h % 12 || 12) + ":00 " + (h < 12 ? "a. m." : "p. m.");
const diaDe = f => DIAS_L[new Date(f + "T12:00:00Z").getUTCDay()];
const fechaOk = f => /^\d{4}-\d{2}-\d{2}$/.test(String(f || "")) && !isNaN(Date.parse(f + "T12:00:00Z")) && new Date(f + "T12:00:00Z").toISOString().slice(0, 10) === f;
const preciosDel = f => f >= "2026-12-15" ? SERV_NUEVOS : SERV_ANTES;
const nombreBonito = n => String(n || "").trim().replace(/\s+/g, " ").toLocaleLowerCase("es").replace(/(^|\s)\S/g, x => x.toLocaleUpperCase("es"));
// Horas ya tomadas ese día: por citas (de cualquier página) y por horas que Jose bloqueó.
async function horasTomadas(env, fecha) {
  const [x, y] = rangoDias([fecha]);
  const [C, O] = await Promise.all([porFecha(env, "citas", x, y), porFecha(env, "ocupado", x, y).catch(() => [])]);
  const tomadas = new Set();
  for (const c of C) { const t = Date.parse(c.cuando); if (!isNaN(t) && ymdSV(t) === fecha) tomadas.add(Number(hora(t).slice(0, 2))); }
  for (const o of O) if (String(o.__id).startsWith(fecha + "_")) tomadas.add(Number(o.__id.slice(11)));
  return tomadas;
}
// El WhatsApp de un cliente por su nombre, solo si hay uno solo que calce (Tarjeta Meraki o CRM). Si no, "".
function telDe(nombre, tm, personas) {
  const q = sinTilde(nombre);
  const todos = tm.map(c => ({ n: c.nombre || "", tel: c.telefono || "" })).concat(personas.filter(p => !p.borrado).map(p => ({ n: p.nombre || "", tel: p.tel || "" })));
  const calzan = todos.filter(x => x.tel && (sinTilde(x.n) === q || sinTilde(x.n).startsWith(q + " ")));
  const tels = [...new Set(calzan.map(x => String(x.tel).replace(/\D/g, "").replace(/^503/, "")))];
  return tels.length === 1 ? { tel: tels[0], nombre: calzan[0].n } : { tel: "", nombre: "" };
}
// A quién le toca volver: pasó su frecuencia (3 semanas por defecto) y no más de 60 días.
function tocaCorte(D, tm) {
  const out = [], hoy = hoy0();
  for (const c of tm) {
    if (!c.ultimaVisita) continue; const p = D.personas.find(x => x.tmId === c.__id), fr = Number(p && p.frec) || 21;
    const dv = Math.floor((hoy - new Date(c.ultimaVisita).getTime()) / DIA); if (dv >= fr && dv < 60) out.push({ n: c.nombre, tel: c.telefono, dv, fr });
  }
  for (const p of D.personas.filter(x => !x.borrado && !x.tmId)) {
    const u = vivas(D).filter(v => v.pid === p.id).reduce((m, v) => Math.max(m, v.t), 0); if (!u) continue;
    const fr = Number(p.frec) || 21, dv = Math.floor((hoy - u) / DIA); if (dv >= fr && dv < 60) out.push({ n: p.nombre, tel: p.tel, dv, fr });
  }
  return out.sort((x, y) => y.dv - x.dv);
}
// Para los mensajes que Leo manda solo por WhatsApp (clientes de vuelta, recordatorio y reseña): datos en JSON, solo lectura.
// vuelta: los que llevan de 45 a 180 días sin venir (con la fecha de su última visita, para no escribirles dos veces por la misma ausencia).
async function datosLeoMensajes(env) {
  const [D, tm] = await Promise.all([cargar(env), clientesTM(env)]);
  const hoy = hoy0(), ahora = Date.now(), vuelta = [], vistos = new Set();
  const poner = (nombre, tel, u) => {
    const t = telSV(tel), dv = Math.floor((hoy - u) / DIA);
    if (t.length !== 11 || vistos.has(t) || dv < 45 || dv > 180) return;
    vistos.add(t); vuelta.push({ nombre: String(nombre || "").trim(), tel: t, dias: dv, ultima: ymdSV(u) });
  };
  for (const c of tm) if (c.ultimaVisita) {
    const u = Math.max(new Date(c.ultimaVisita).getTime() || 0, ...vivas(D).filter(v => telSV(v.tel) && telSV(v.tel) === telSV(c.telefono)).map(v => v.t));
    poner(c.nombre, c.telefono, u);
  }
  for (const p of D.personas.filter(x => !x.borrado && !x.tmId)) {
    const u = vivas(D).filter(v => v.pid === p.id).reduce((m, v) => Math.max(m, v.t), 0); if (u) poner(p.nombre, p.tel, u);
  }
  const manana = ymdSV(ahora + DIA);
  const citas = (await citasDel(env, [manana])).map(c => ({ id: ymdSV(c.t) + "_" + String(new Date(c.t - SV).getUTCHours()).padStart(2, "0"), nombre: c.nombre, tel: telSV(c.tel), servicio: c.servicio, t: c.t }));
  const atendidos = vivas(D).filter(v => ahora - v.t < 6 * 3600000 && (v.items || []).some(i => esServ(i.n)) && telSV(v.tel).length === 11)
    .map(v => ({ id: v.id, nombre: String(v.nombre || "").trim(), tel: telSV(v.tel), t: v.t }));
  const cumple = cumplesEn(tm, 0).map(x => ({ nombre: String(x.nombre || "").trim(), tel: telSV(x.tel) })).filter(x => x.tel.length === 11);
  // Tarjetas Meraki sacadas antes del 15 de diciembre de 2026: se les respeta el precio de antes hasta el 31 de enero de 2027
  const todas = tm.map(c => ({ nombre: String(c.nombre || "").trim(), tel: telSV(c.telefono), creado: c.creado ? ymdSV(new Date(c.creado).getTime()) : "" }))
    .sort((a, b) => a.creado < b.creado ? -1 : 1);
  const tarjetas_antes = todas.filter(c => c.creado && c.creado < "2026-12-15");
  const tarjetas_despues = todas.filter(c => c.creado && c.creado >= "2026-12-15"), tarjetas_sin_fecha = todas.filter(c => !c.creado);
  return { hoy: ymdSV(ahora), vuelta: vuelta.sort((a, b) => a.dias - b.dias), citas_manana: citas, atendidos, cumple, tarjetas_antes, tarjetas_despues, tarjetas_sin_fecha };
}
// Citas de la agenda (colección «citas», la misma de Leo) para los días dados (AAAA-MM-DD de El Salvador), en orden.
async function citasDel(env, dias) {
  if (!dias.length) return [];
  const [x, y] = rangoDias(dias);
  return (await porFecha(env, "citas", x, y))
    .map(c => ({ t: Date.parse(c.cuando), nombre: c.nombre || "", tel: c.tel || "", servicio: c.servicio || "", nota: c.nota || "" }))
    .filter(c => !isNaN(c.t) && dias.includes(ymdSV(c.t)))
    .sort((x, y) => x.t - y.t);
}
// Clientes con «cumple» (MM-DD) dentro de los próximos `dias` días (0 = hoy), con cuántos días faltan.
function cumplesEn(tm, dias) {
  const hoy = ymdSV(Date.now()), base = Date.parse(hoy + "T12:00:00Z"), out = [];
  for (const c of tm) {
    if (!/^\d\d-\d\d$/.test(c.cumple || "")) continue;
    for (let en = 0; en <= dias; en++) if (ymdSV(base + en * DIA + SV).slice(5) === c.cumple) { out.push({ nombre: c.nombre || "", tel: c.telefono || "", en }); break; }
  }
  return out.sort((x, y) => x.en - y.en);
}

// ---------- Tienda Meraki (L3VEL3), clientes de un vistazo y comprobantes (lo mismo que hace el CRM)
// La lista de productos es la de la página (meraki/tienda/productos.js), la misma que lee el CRM.
// Las existencias viven en «crm/ts_<producto-tamaño>», igual que en el CRM.
const TIENDA_URL = "https://josemontes20201234-pixel.github.io/meraki/tienda/productos.js";
const slugT = (id, pres) => (String(id) + "-" + String(pres || "")).toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
async function catalogo() {
  let texto = "";
  try { const r = await fetch(TIENDA_URL + "?t=" + Math.floor(Date.now() / 6e5), { cf: { cacheTtl: 600 } }); if (r.ok) texto = await r.text(); } catch {}
  const m = String(texto).match(/window\.TIENDA\s*=\s*(\[[\s\S]*?\]);/);
  if (!m) throw new Error("No pude leer los productos de la tienda en la página. Probá otra vez en un rato.");
  const lista = JSON.parse(m[1].replace(/([{,]\s*)(id|cat|n|d|t)\s*:/g, '$1"$2":').replace(/,\s*([\]}])/g, "$1"));
  const L = [];
  for (const p of lista) if (p && p.id && p.n && Array.isArray(p.t))
    for (const x of p.t) if (Array.isArray(x) && Number(x[1]) > 0) L.push({ k: slugT(p.id, x[0]), id: String(p.id), pres: String(x[0] || ""), n: String(p.n) + (x[0] ? " " + x[0] : ""), base: String(p.n), m: r2(x[1]) });
  return L;
}
const stockT = (D, k) => { const s = D.tstock.find(x => x.id === k && !x.borrado); return s ? Number(s.stock) || 0 : 0; };
async function moverStockT(env, D, k, n) {
  let s = D.tstock.find(x => x.id === k);
  if (!s) { s = { id: k, stock: 0 }; D.tstock.push(s); }
  s.stock = (Number(s.stock) || 0) + n; s.borrado = false; await guardar(env, "ts_", s);
  return s.stock;
}
// Uno solo que calce: primero igualito, después que empiece o contenga. Si calzan varios, no escoge.
function unico(lista, txt, nom) {
  const q = sinTilde(txt); if (!q) return { x: null, varios: [] };
  let L = lista.filter(x => sinTilde(nom(x)) === q);
  if (!L.length) { const pal = q.split(/\s+/); L = lista.filter(x => { const s = sinTilde(nom(x)); return pal.every(w => s.includes(w)); }); }
  return L.length === 1 ? { x: L[0], varios: [] } : { x: null, varios: L };
}
const soloNum = t => String(t || "").replace(/\D/g, "");
const telSV = t => { let n = soloNum(t); if (n.length === 8) n = "503" + n; return n; };
const telBonito = t => { const n = telSV(t); return n.startsWith("503") && n.length === 11 ? n.slice(3, 7) + "-" + n.slice(7) : n ? "+" + n : ""; };
const cardNo = id => String(id || "").toUpperCase().replace(/[^A-Z0-9]/g, "").slice(-8);
// Las personas del CRM más los clientes de la Tarjeta Meraki, sin repetir (igual que gente() del CRM).
function gente(D, tm) {
  const L = D.personas.filter(p => !p.borrado).map(p => Object.assign({}, p, { tm: p.tmId ? tm.find(c => c.__id === p.tmId) || null : null }));
  const usados = new Set(L.map(p => p.tmId).filter(Boolean));
  for (const c of tm) {
    if (usados.has(c.__id)) continue;
    const mismo = c.telefono && L.find(p => !p.tmId && soloNum(p.tel).slice(-8) === soloNum(c.telefono).slice(-8));
    if (mismo) { mismo.tm = c; continue; }
    L.push({ id: "tm_" + c.__id, virtual: true, tmId: c.__id, tm: c, nombre: c.nombre || "", tel: c.telefono || "" });
  }
  L.forEach(p => { if (p.tm && !p.tel) p.tel = p.tm.telefono || ""; });
  return L;
}
// Busca a un cliente por nombre, teléfono o N.º de Tarjeta Meraki.
function buscarGente(G, q) {
  const s = String(q || "").trim(), dig = soloNum(s), code = s.toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (code.length === 8 && /[A-Z]/.test(code)) { const L = G.filter(p => p.tmId && cardNo(p.tmId) === code); if (L.length) return L; }
  if (dig.length >= 7 && dig.length >= s.replace(/[\s()+-]/g, "").length) return G.filter(p => p.tel && soloNum(p.tel).slice(-dig.length).slice(-8) === dig.slice(-8));
  const r = unico(G.filter(p => p.nombre), s, p => p.nombre);
  return r.x ? [r.x] : r.varios;
}
// Vuelve real a alguien que solo estaba en la Tarjeta Meraki (como real() del CRM).
async function real(env, D, p) {
  if (!p.virtual) return D.personas.find(x => x.id === p.id) || p;
  const n = { id: uid(), tmId: p.tmId, nombre: p.nombre, tel: p.tel || "", red: "tarjeta", estado: "cliente", usuario: "", notas: "", historial: [], creado: Date.now() };
  D.personas.push(n); await guardar(env, "p_", n); return n;
}
// N.º de comprobante (igual que folioDe del CRM): AAMMDD-n, el número de cobro del día.
const folioDe = (D, v) => { if (v.folio) return v.folio; const d = ymdSV(v.t); const n = D.ventas.filter(x => ymdSV(x.t) === d && x.t <= v.t).length; return d.slice(2).replace(/-/g, "") + "-" + n; };
const PAGO_N = { efectivo: "Efectivo", tarjeta: "Tarjeta", transferencia: "Transferencia", regalo: "Tarjeta de regalo", fiado: "Fiado (pendiente de pago)" };
async function llaveRecibo(env) {
  let k = await env.KV.get("recibo_llave"); if (!k) { k = hex(32); await env.KV.put("recibo_llave", k); }
  return crypto.subtle.importKey("raw", new TextEncoder().encode(k), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
}
async function firmaRecibo(env, id) {
  const s = await crypto.subtle.sign("HMAC", await llaveRecibo(env), new TextEncoder().encode("recibo:" + id));
  return [...new Uint8Array(s)].slice(0, 16).map(b => b.toString(16).padStart(2, "0")).join("");
}
let ORIGEN = "https://meraki-conector.merakibarbershop.workers.dev";
const horaSV = t => { const s = new Date(t - SV).toISOString(); let h = Number(s.slice(11, 13)); const m = s.slice(14, 16), ap = h >= 12 ? "pm" : "am"; h = h % 12 || 12; return h + (m !== "00" ? ":" + m : "") + " " + ap; };
const fechaLarga = t => { const s = ymdSV(t); return Number(s.slice(8)) + "/" + Number(s.slice(5, 7)) + "/" + s.slice(0, 4) + "  " + horaSV(t); };
const escH = s => String(s).replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
// La página del comprobante: dibuja la misma imagen negra y dorada del CRM, para guardarla o mandarla.
// La Tarjeta Meraki del cliente: página de solo lectura con su enlace firmado (sin nada de lo que Jose ve en sus apps).
async function firmaTarjeta(env, id) {
  const s = await crypto.subtle.sign("HMAC", await llaveRecibo(env), new TextEncoder().encode("tarjeta:" + id));
  return [...new Uint8Array(s)].slice(0, 16).map(b => b.toString(16).padStart(2, "0")).join("");
}
const enlaceTarjeta = async (env, id) => ORIGEN + "/tarjeta/" + encodeURIComponent(id) + "/" + await firmaTarjeta(env, id);
function paginaTarjeta(c, prog) {
  const meta = prog.meta, sellos = Math.min(meta, Math.max(0, Number(c.sellos) || 0)), faltan = Math.max(0, meta - sellos);
  const nombre = nombreBonito(String(c.nombre || "").trim().split(/\s+/)[0] || "Cliente");
  const casillas = Array.from({ length: meta }, (_, i) => '<div class="s' + (i < sellos ? " on" : "") + (i === meta - 1 ? " p" : "") + '">' + (i < sellos ? "✂" : i === meta - 1 ? "🏆" : i + 1) + "</div>").join("");
  const msg = faltan === 0 ? "¡Llenaste tu tarjeta! En tu próxima visita tenés " + escH(prog.premio) + "." : "Te " + (faltan === 1 ? "falta 1 sello" : "faltan " + faltan + " sellos") + " para tu " + escH(prog.premio) + ".";
  const ult = c.ultimaVisita ? (() => { const s = ymdSV(new Date(c.ultimaVisita).getTime()); return "Última visita: " + Number(s.slice(8)) + "/" + Number(s.slice(5, 7)) + "/" + s.slice(0, 4); })() : "";
  return `<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex,nofollow"><meta name="referrer" content="no-referrer"><title>Tu Tarjeta Meraki</title>
<meta property="og:title" content="Tu Tarjeta Meraki"><meta property="og:description" content="Mirá cuántos sellos llevás en Meraki Barbershop">
<link rel="preconnect" href="https://fonts.googleapis.com"><link href="https://fonts.googleapis.com/css2?family=Playfair+Display:ital,wght@0,700;1,800&display=swap" rel="stylesheet">
<style>*{box-sizing:border-box}body{margin:0;min-height:100vh;background:#0b0a08;color:#f5f1e8;font-family:system-ui,sans-serif;display:flex;justify-content:center;padding:22px 14px}
.c{width:100%;max-width:440px;border:2px solid #d9b55c;border-radius:18px;padding:26px 20px 22px;background:linear-gradient(160deg,#16130d,#0b0a08 60%);box-shadow:0 0 0 6px #0b0a08,0 0 0 7px #3a3020}
.m{width:74px;height:74px;margin:0 auto;border:3px solid #d9b55c;border-radius:50%;display:flex;align-items:center;justify-content:center;font:italic 800 44px 'Playfair Display',Georgia,serif;color:#f1d58a}
h1{font:700 22px 'Playfair Display',Georgia,serif;letter-spacing:3px;text-align:center;margin:14px 0 2px;color:#f5f1e8}.sub{text-align:center;color:#d9b55c;font-size:12px;letter-spacing:4px;margin:0 0 20px}
.hola{text-align:center;font-size:20px;margin:0 0 4px}.n{text-align:center;color:#a8a297;font-size:13px;margin:0 0 18px}
.g{display:grid;grid-template-columns:repeat(${meta > 8 ? 5 : 4},1fr);gap:10px;margin:0 0 18px}.s{aspect-ratio:1;border:2px dashed #5a4c30;border-radius:50%;display:flex;align-items:center;justify-content:center;color:#6d6250;font-size:15px}
.s.on{border:2px solid #d9b55c;background:#d9b55c;color:#0b0a08;font-size:22px}.s.p:not(.on){border-color:#d9b55c;color:#d9b55c}
.cuenta{text-align:center;font:700 34px 'Playfair Display',Georgia,serif;color:#f1d58a;margin:0}.msg{text-align:center;font-size:16px;line-height:1.45;margin:6px 0 14px}
.pie{text-align:center;color:#a8a297;font-size:12.5px;line-height:1.5;margin:0}</style></head><body><div class="c">
<div class="m">M</div><h1>MERAKI</h1><p class="sub">BARBERSHOP</p>
<p class="hola">¡Hola, ${escH(nombre)}! 👋</p><p class="n">Tarjeta Meraki N.º ${escH(cardNo(c.__id || c.id))}</p>
<div class="g">${casillas}</div><p class="cuenta">${sellos} de ${meta}</p><p class="msg">${msg}</p>
<p class="pie">${escH(ult)}${ult ? "<br>" : ""}Cada corte en Meraki te suma un sello.<br>Apopa · Av. Quirino Chávez N.º 91</p></div></body></html>`;
}
function paginaRecibo(v, folio) {
  const datos = { fecha: fechaLarga(v.t), folio, cliente: v.nombre || "Cliente de Meraki", items: (v.items || []).map(i => ({ n: String(i.n), m: plata(i.m) })), total: plata(v.total), pago: PAGO_N[v.pago] || v.pago || "", gracias: (v.items || []).some(i => esServ(i.n)) ? "¡Gracias por tu visita!" : "¡Gracias por tu compra!" };
  const J = JSON.stringify(datos).replace(/</g, "\\u003c");
  const filas = datos.items.map(i => "<tr><td>" + escH(i.n) + "</td><td>" + escH(i.m) + "</td></tr>").join("");
  return `<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex,nofollow"><meta name="referrer" content="no-referrer">
<title>Comprobante ${escH(folio)} · Meraki Barbershop</title>
<meta property="og:title" content="Comprobante de Meraki Barbershop"><meta property="og:description" content="Tu comprobante de pago, N.º ${escH(folio)}">
<link rel="preconnect" href="https://fonts.googleapis.com"><link href="https://fonts.googleapis.com/css2?family=Playfair+Display:ital,wght@1,800&display=swap" rel="stylesheet">
<style>body{margin:0;background:#0b0a08;color:#f5f1e8;font-family:system-ui,sans-serif;display:flex;flex-direction:column;align-items:center;padding:16px}
img{width:100%;max-width:520px;border-radius:14px;display:block}#txt{max-width:520px;width:100%}table{width:100%;border-collapse:collapse}td{padding:6px 0}td+td{text-align:right}
p{color:#a8a297;font-size:14px;text-align:center;max-width:520px;line-height:1.5}</style></head><body>
<div id="txt"><h1 style="color:#d9b55c;text-align:center">MERAKI BARBERSHOP</h1><p>Comprobante de pago N.º ${escH(folio)} · ${escH(datos.fecha)}</p><p>${escH(datos.cliente)}</p><table>${filas}<tr><td><b>TOTAL</b></td><td><b>${escH(datos.total)}</b></td></tr></table><p>${escH(datos.pago)}</p></div>
<p id="pie" hidden>Mantené presionada la imagen para guardarla.</p>
<script>
const V=${J};
(async()=>{try{await document.fonts.load("italic 800 72px 'Playfair Display'")}catch(e){}try{
const W=900,H=1010+V.items.length*62,c=document.createElement("canvas");c.width=W;c.height=H;const g=c.getContext("2d");
const oro="#d9b55c",oro2="#f1d58a",crema="#f5f1e8",gris="#a8a297";
g.fillStyle="#0b0a08";g.fillRect(0,0,W,H);g.strokeStyle=oro;g.lineWidth=4;g.strokeRect(26,26,W-52,H-52);g.lineWidth=1.5;g.strokeRect(40,40,W-80,H-80);
g.textAlign="center";g.textBaseline="middle";g.beginPath();g.arc(W/2,150,60,0,Math.PI*2);g.lineWidth=4;g.stroke();
g.fillStyle=oro2;g.font="italic 800 72px 'Playfair Display', Georgia, serif";g.fillText("M",W/2,154);
g.fillStyle=crema;g.font="700 44px Georgia, serif";g.fillText("MERAKI BARBERSHOP",W/2,266);
g.fillStyle=gris;g.font="500 24px system-ui, sans-serif";g.fillText("Apopa, San Salvador  |  WhatsApp 6061-8603",W/2,308);
g.fillStyle=oro;g.font="800 30px system-ui, sans-serif";g.fillText("COMPROBANTE DE PAGO",W/2,372);
const fila=(izq,der,y,f1,c1,f2,c2)=>{g.font=f1;g.fillStyle=c1;g.textAlign="left";let t=String(izq);while(g.measureText(t).width>560&&t.length>4)t=t.slice(0,-2);if(t!==String(izq))t=t.slice(0,-1)+"…";g.fillText(t,90,y);g.font=f2||f1;g.fillStyle=c2||c1;g.textAlign="right";g.fillText(der,W-90,y);};
const a="500 26px system-ui, sans-serif",b="600 26px system-ui, sans-serif";
fila("Fecha",V.fecha,436,a,gris,b,crema);fila("N.º",V.folio,478,a,gris,b,crema);fila("Cliente",V.cliente,520,a,gris,b,crema);
g.strokeStyle="#2e2a20";g.lineWidth=2;g.beginPath();g.moveTo(90,560);g.lineTo(W-90,560);g.stroke();
let y=606;V.items.forEach(i=>{fila(i.n,i.m,y,"500 30px system-ui, sans-serif",crema,"700 30px system-ui, sans-serif",crema);y+=62;});
g.strokeStyle=oro;g.beginPath();g.moveTo(90,y-18);g.lineTo(W-90,y-18);g.stroke();
fila("TOTAL",V.total,y+36,"800 38px system-ui, sans-serif",oro2,"800 44px system-ui, sans-serif",oro2);
fila("Forma de pago",V.pago,y+96,a,gris,b,crema);
g.textAlign="center";g.fillStyle=crema;g.font="700 32px Georgia, serif";g.fillText(V.gracias,W/2,y+186);
g.fillStyle=gris;g.font="500 24px system-ui, sans-serif";g.fillText("Apartá tu próxima cita: merakibarbershop.com/citas",W/2,y+232);g.fillText("Instagram @meraki20256",W/2,y+268);
g.font="italic 400 20px system-ui, sans-serif";g.fillStyle="#6f6a60";g.fillText("Comprobante interno de pago. No es factura.",W/2,H-70);
const im=document.createElement("img");im.alt="Comprobante de Meraki Barbershop N.º "+V.folio;im.src=c.toDataURL("image/jpeg",0.92);
const t=document.getElementById("txt");t.replaceWith(im);document.getElementById("pie").hidden=false;}catch(e){}})();
</script></body></html>`;
}

// ---------- herramientas
const HERR = [
  { name: "resumen_caja", description: "Resumen de la Caja de Meraki Barbershop: ventas, gastos, ganancia, formas de pago, lo más vendido, fiados pendientes e inventario bajo.", inputSchema: { type: "object", properties: { periodo: { type: "string", enum: ["hoy", "ayer", "semana", "semana_pasada", "mes"], description: "Por defecto hoy" } } }, annotations: { readOnlyHint: true } },
  { name: "ping", description: "Revisa que la Caja responda (una sola lectura). Para el bot de Telegram.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } },
  { name: "precios", description: "Lista de servicios con sus precios vigentes hoy (el 15 de diciembre de 2026 suben solos) y de bebidas/productos del inventario.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } },
  { name: "anotar_venta", description: "Anota un cobro en la Caja del CRM. Los precios salen solos: servicios de la lista vigente y productos de la Tienda Meraki (L3VEL3) de la página. Si el pago es 'fiado' queda en Fiados (necesita cliente). Las bebidas y los productos de la tienda bajan de las existencias. Con el cliente (nombre, teléfono o N.º de Tarjeta Meraki) la venta queda en su historial y con su WhatsApp para el comprobante. Confirmá con Jose lo que vas a anotar si algo no está claro.", inputSchema: { type: "object", required: ["pago"], properties: {
      servicios: { type: "array", items: { type: "string" }, description: "Nombres de servicios, ej. ['Combo el patrón']" },
      bebidas: { type: "array", items: { type: "string" }, description: "Nombres de bebidas o productos del inventario, ej. ['Gaseosa']" },
      productos: { type: "array", items: { type: "string" }, description: "Productos de la Tienda Meraki con su tamaño si tiene, ej. ['Gel con color negro', 'Slime Gel 500 ml']. Repetí el nombre por cada unidad." },
      de_pedido: { type: "boolean", description: "true si los productos se pidieron al proveedor para este cliente (no bajan de las existencias)" },
      tel: { type: "string", description: "WhatsApp del cliente (opcional), si no está en la Tarjeta ni en el CRM" },
      extras: { type: "array", items: { type: "object", required: ["nombre", "monto"], properties: { nombre: { type: "string" }, monto: { type: "number" } } }, description: "Cobros que no están en la lista, ej. recargo de domicilio" },
      pago: { type: "string", enum: PAGOS }, cliente: { type: "string", description: "Nombre, teléfono o N.º de Tarjeta Meraki del cliente (opcional; obligatorio si es fiado)" } } } },
  { name: "anotar_gasto", description: "Anota un gasto en la Caja del CRM.", inputSchema: { type: "object", required: ["monto"], properties: {
      monto: { type: "number" }, categoria: { type: "string", enum: Object.keys(CAT_G), description: "renta, bebidas, insumos, servicios (luz/agua/internet), apps, tarjeta, otro" },
      detalle: { type: "string" }, pago: { type: "string", enum: ["efectivo", "tarjeta", "transferencia"] } } } },
  { name: "ver_movimientos", description: "Lista las ventas y gastos de un periodo con su id (para poder borrar uno).", inputSchema: { type: "object", properties: { periodo: { type: "string", enum: ["hoy", "ayer", "semana", "mes"] } } }, annotations: { readOnlyHint: true } },
  { name: "borrar_movimiento", description: "Borra una venta o un gasto por su id (de ver_movimientos). Devuelve las bebidas al inventario. Solo hacelo si Jose lo pide.", inputSchema: { type: "object", required: ["id"], properties: { id: { type: "string" } } }, annotations: { destructiveHint: true } },
  { name: "ver_fiados", description: "Quién le debe a Meraki y cuánto.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } },
  { name: "registrar_pago_fiado", description: "Registra que alguien pagó (todo o un abono) lo que debía. Suma a la caja.", inputSchema: { type: "object", required: ["cliente"], properties: { cliente: { type: "string" }, monto: { type: "number", description: "Si no se da, paga todo lo que debe" }, pago: { type: "string", enum: ["efectivo", "tarjeta", "transferencia"] } } } },
  { name: "ver_inventario", description: "Cuántas bebidas y productos quedan.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } },
  { name: "recibir_producto", description: "Suma unidades al inventario (compra de bebidas o de productos de la Tienda Meraki). Si se da el costo, se anota también como gasto.", inputSchema: { type: "object", required: ["producto", "cantidad"], properties: { producto: { type: "string" }, cantidad: { type: "integer" }, costo_total: { type: "number" } } } },
  { name: "ajustar_inventario", description: "Pone la cantidad exacta que hay de una bebida o de un producto de la Tienda Meraki (cuando Jose cuenta lo que tiene).", inputSchema: { type: "object", required: ["producto", "cantidad"], properties: { producto: { type: "string" }, cantidad: { type: "integer" } } } },
  { name: "clientes_que_toca_corte", description: "Clientes de la Tarjeta Meraki y del CRM a los que ya les toca volver (pasaron su frecuencia, por defecto 3 semanas), con su teléfono.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } },
  { name: "citas_de_hoy", description: "Citas apartadas en la agenda de Meraki (página de citas, Leo y Zeus) para hoy, mañana o una fecha (AAAA-MM-DD): hora, cliente, servicio y teléfono. Con fecha también dice las horas libres de ese día.", inputSchema: { type: "object", properties: { dia: { type: "string", enum: ["hoy", "manana"] }, fecha: { type: "string", description: "AAAA-MM-DD (hora de El Salvador). Si se da, manda sobre «dia»." } } }, annotations: { readOnlyHint: true } },
  { name: "agendar_cita", description: "Aparta una cita en la agenda de Meraki (la misma de la página de citas y de Leo). Citas de una hora, en punto, de 6 a 11 a. m. y de 1 a 4 p. m. (12 es el almuerzo), martes a domingo. Si no se da el WhatsApp, lo busca por el nombre en la Tarjeta Meraki y el CRM.", inputSchema: { type: "object", required: ["fecha", "hora", "nombre"], properties: {
      fecha: { type: "string", description: "AAAA-MM-DD (hora de El Salvador)" }, hora: { type: "integer", description: "Hora en punto, 24 horas: 6 a 11 o 13 a 16" },
      nombre: { type: "string", description: "Nombre del cliente" }, servicio: { type: "string", description: "Servicio (opcional), ej. «Corte clásico»" },
      tel: { type: "string", description: "WhatsApp del cliente (opcional), 8 dígitos" }, nota: { type: "string", description: "Nota corta (opcional)" } } } },
  { name: "cumpleanos", description: "Clientes de la Tarjeta Meraki que cumplen años hoy (o en los próximos días), con su teléfono.", inputSchema: { type: "object", properties: { dias: { type: "number", description: "0 = solo hoy; 7 = esta semana" } } }, annotations: { readOnlyHint: true } },
  { name: "buscar_cliente", description: "Busca a un cliente de Meraki (Tarjeta Meraki y CRM) por nombre, teléfono o N.º de tarjeta: WhatsApp, sellos, última visita, lo que debe y su última compra.", inputSchema: { type: "object", required: ["buscar"], properties: { buscar: { type: "string", description: "Nombre (o parte), teléfono o N.º de tarjeta de 8 letras y números" } } }, annotations: { readOnlyHint: true } },
  { name: "crear_tarjeta", description: "Crea la Tarjeta Meraki digital de un cliente nuevo, igual que «+ Nuevo cliente» en la app, con los sellos que Jose diga. No le manda nada al cliente. Antes revisa si el WhatsApp o el nombre ya tienen tarjeta: si calzan los dos, no crea otra; si calza uno, avisa y solo la crea con otra_persona (cada hijo tiene su propia tarjeta, así que un teléfono repetido puede ser válido: preguntale a Jose). Solo cuando Jose lo pida.", inputSchema: { type: "object", required: ["nombre"], properties: {
      nombre: { type: "string", description: "Nombre completo, tal como lo dio Jose" }, telefono: { type: "string", description: "WhatsApp: 8 dígitos, o con código de país si es de afuera" },
      cumple_dia: { type: "integer", description: "Día del cumpleaños (1 a 31)" }, cumple_mes: { type: "integer", description: "Mes del cumpleaños (1 a 12)" },
      correo: { type: "string" }, notas: { type: "string", description: "Estilo o preferencias (opcional)" },
      sellos: { type: "integer", description: "Con cuántos sellos empieza, contando el de hoy. Si Jose no dice, 1 (el de su primera visita); 0 si solo quiere la tarjeta." },
      otra_persona: { type: "boolean", description: "true solo si Jose confirmó que es otra persona aunque el teléfono o el nombre ya tenga tarjeta (ej. un hijo)" } } }, annotations: { readOnlyHint: false, destructiveHint: false, idempotentHint: true } },
  { name: "sumar_sellos", description: "Le suma sellos a una Tarjeta Meraki que ya existe y anota la visita de hoy, igual que «+ Sello» en la app. No le manda nada al cliente. Si hoy ya se le puso sello, no suma otro hasta que Jose confirme (ademas_de_hoy). Con la tarjeta llena, el corte gratis se canjea en la app. Solo cuando Jose lo pida.", inputSchema: { type: "object", required: ["cliente"], properties: {
      cliente: { type: "string", description: "Nombre, teléfono o N.º de Tarjeta Meraki" }, sellos: { type: "integer", description: "Cuántos sellos sumar (por defecto 1; más de 1 cuenta como una sola visita, igual que el sello doble de la app)" },
      ademas_de_hoy: { type: "boolean", description: "true solo si Jose confirmó que van más sellos aparte de los que ya se pusieron hoy" } } }, annotations: { readOnlyHint: false, destructiveHint: false } },
  { name: "mensaje_tarjeta", description: "WhatsApp al cliente, desde el número de Meraki, para avisarle de su Tarjeta Meraki: cuántos sellos lleva y el enlace para verla. SIEMPRE en dos pasos: 1) sin codigo solo enseña a quién va, el texto y cuánto cuesta, y NO manda nada; enseñale eso a Jose completo. 2) cuando Jose diga que sí a ese texto, repetí con el codigo que salió: ahí sí se manda, una sola vez.", inputSchema: { type: "object", required: ["cliente"], properties: {
      cliente: { type: "string", description: "Nombre, teléfono o N.º de Tarjeta Meraki" }, codigo: { type: "string", description: "El código que dio el primer paso. Solo con el sí de Jose al texto." } } }, annotations: { readOnlyHint: false, destructiveHint: true, openWorldHint: true } },
  { name: "productos_tienda", description: "Productos de la Tienda Meraki (L3VEL3) con el precio de la página y cuántos quedan en existencias.", inputSchema: { type: "object", properties: { buscar: { type: "string", description: "Parte del nombre para filtrar (opcional)" } } }, annotations: { readOnlyHint: true } },
  { name: "comprobante", description: "Hace el comprobante de pago de una venta con el diseño negro y dorado de Meraki: un enlace para que el cliente lo vea y lo guarde, y otro que abre WhatsApp con el mensaje listo para que Jose lo mande. Sin venta, usa la última venta de hoy (o la última de ese cliente).", inputSchema: { type: "object", properties: {
      venta: { type: "string", description: "id de la venta (de ver_movimientos o anotar_venta), ej. v_abc123" },
      cliente: { type: "string", description: "Nombre del cliente, para buscar su última venta de hoy" },
      tel: { type: "string", description: "WhatsApp del cliente si la venta no lo tiene" } } } },
  { name: "leo_cambiar_servicio", description: "Solo para Leo: sube la cita de un cliente a Combo el patrón o Servicio full detalle cuando él lo pide por WhatsApp. Solo si el teléfono de la cita es el mismo del cliente.", inputSchema: { type: "object", properties: { fecha: { type: "string" }, hora: { type: "number" }, tel: { type: "string" }, servicio: { type: "string", enum: ["Combo el patrón", "Servicio full detalle"] } }, required: ["fecha", "hora", "tel", "servicio"] }, annotations: { readOnlyHint: false } },
  { name: "leo_cancelar", description: "Solo para Leo: cancela la cita de un cliente que la pide cancelar por WhatsApp. Solo si el teléfono de la cita es el mismo del cliente. Libera la hora en la agenda.", inputSchema: { type: "object", properties: { fecha: { type: "string" }, hora: { type: "number" }, tel: { type: "string" } }, required: ["fecha", "hora", "tel"] }, annotations: { readOnlyHint: false, destructiveHint: true } },
  { name: "leo_mensajes", description: "Solo para Leo (en JSON): clientes con 45 a 180 días sin venir, citas de mañana, clientes atendidos en las últimas 6 horas, cumpleañeros de hoy y Tarjetas Meraki sacadas antes del 15 de diciembre, con su WhatsApp.", inputSchema: { type: "object", properties: { solo: { type: "string", enum: ["citas_hoy", "tarjeta", "semana"], description: "citas_hoy: solo las citas de hoy. tarjeta: la Tarjeta Meraki del número tel. semana: totales de la semana y el mes para el reporte del domingo." }, tel: { type: "string" } } }, annotations: { readOnlyHint: true } },
  { name: "agenda_zeus", description: "Datos del día para Zeus en JSON: citas de hoy y mañana, cumpleaños de hoy, clientes a los que les toca corte, inventario bajo, total de fiados, lo vendido y gastado hoy y en el mes, y quién tiene listo su premio de la Tarjeta Meraki.", inputSchema: { type: "object", properties: {} }, annotations: { readOnlyHint: true } }
];

// ---------- Tarjeta Meraki: crear una y sumar sellos (los mismos campos y el mismo historial que escribe la app de la Tarjeta, app.js)
const TARJETAS = "projects/meraki-barbershop/databases/(default)/documents/clientes/";
const aVal = v => v === null || v === undefined ? { nullValue: null } : typeof v === "boolean" ? { booleanValue: v } : typeof v === "number" ? (Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v })
  : Array.isArray(v) ? { arrayValue: { values: v.map(aVal) } } : typeof v === "object" ? { mapValue: { fields: aCampos(v) } } : { stringValue: String(v) };
const aCampos = o => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, aVal(v)]));
// Para escribir hace falta el programa de verdad: si no se pudo leer, mejor no tocar nada que adivinar la meta.
async function programaSeguro(env) {
  const o = await leerDoc(env, "config/programa");
  if (!o || !(Number(o.meta) > 0)) throw new Error("No pude leer las reglas de la Tarjeta Meraki. No cambié nada; probá otra vez en un rato.");
  return { meta: Number(o.meta), premio: String(o.premio || "corte gratis") };
}
// La tarjeta con la hora de su último cambio, para no pisar un sello que Jose ponga en la app al mismo tiempo.
async function leerTarjeta(env, id) {
  const r = await fetch(FS + "/clientes/" + encodeURIComponent(id), { headers: { authorization: "Bearer " + (await idToken(env)) } });
  const j = await r.json().catch(() => null);
  if (!r.ok || !j || !j.fields || !j.updateTime) throw new Error("No pude leer la tarjeta (" + r.status + "). No cambié nada.");
  const c = {}; for (const k in j.fields) c[k] = val(j.fields[k]);
  c.__id = id; return { c, version: j.updateTime };
}
// Devuelve true si guardó, o false si la condición no se cumplió (ya existía, o cambió mientras tanto).
async function escribirTarjeta(env, id, campos, condicion, mascara) {
  const w = { update: { name: TARJETAS + id, fields: aCampos(campos) }, currentDocument: condicion };
  if (mascara) w.updateMask = { fieldPaths: mascara };
  const r = await fetch(FS + ":commit", { method: "POST", headers: { authorization: "Bearer " + (await idToken(env)), "content-type": "application/json" }, body: JSON.stringify({ writes: [w] }) });
  if (r.ok) return true;
  const j = await r.json().catch(() => ({})), e = j.error || {};
  if (r.status === 409 || ["ALREADY_EXISTS", "FAILED_PRECONDITION", "ABORTED"].includes(e.status)) return false;
  throw new Error("No se pudo guardar la tarjeta: " + (e.message || r.status));
}
const nombreIgual = n => sinTilde(n).replace(/\s+/g, " ");
const lineaTarjeta = (c, prog) => (c.nombre || "(sin nombre)") + (c.telefono ? " · WhatsApp " + telBonito(c.telefono) : "") + " · Tarjeta N.º " + cardNo(c.__id) + " · " + (Number(c.sellos) || 0) + " de " + prog.meta + " sellos";
const faltanTxt = (n, prog) => n >= prog.meta ? "¡Llenó su tarjeta! Tiene su " + prog.premio + " por canjear (se canjea en la app)." : "Le " + (prog.meta - n === 1 ? "falta 1 sello" : "faltan " + (prog.meta - n) + " sellos") + " para su " + prog.premio + ".";
// El id sale de los datos, no de la hora: si el mismo pedido llega dos veces a la vez, la segunda choca y no se duplica.
async function idTarjeta(nombre, tel) {
  const b = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode("tarjeta|" + nombreIgual(nombre) + "|" + tel)));
  return "m" + [...b.slice(0, 14)].map(x => (x % 36).toString(36)).join("");
}
async function crearTarjeta(env, a) {
  let nombre = String(a.nombre || "").trim().replace(/\s+/g, " ");
  if (nombre.length < 2 || nombre.length > 60) return "No creé nada: falta el nombre del cliente.";
  if (nombre === nombre.toLocaleLowerCase("es") || nombre === nombre.toLocaleUpperCase("es")) nombre = nombreBonito(nombre);
  let tel = soloNum(a.telefono); if (tel.length === 11 && tel.startsWith("503")) tel = tel.slice(3);
  if (tel && !(tel.length === 8 ? /^[267]/.test(tel) : tel.length >= 10 && tel.length <= 15)) return "No creé nada: el teléfono «" + a.telefono + "» no está completo. Son 8 dígitos, o con código de país si es de afuera.";
  const dia = Number(a.cumple_dia) || 0, mes = Number(a.cumple_mes) || 0;
  if ((a.cumple_dia || a.cumple_mes) && !(Number.isInteger(dia) && Number.isInteger(mes) && mes >= 1 && mes <= 12 && dia >= 1 && dia <= new Date(Date.UTC(2024, mes, 0)).getUTCDate())) return "No creé nada: esa fecha de cumpleaños no existe. Necesito el día y el mes.";
  const cumple = dia && mes ? String(mes).padStart(2, "0") + "-" + String(dia).padStart(2, "0") : "";
  const correo = String(a.correo || "").trim();
  if (correo && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(correo)) return "No creé nada: el correo «" + correo + "» no está completo.";
  const prog = await programaSeguro(env), n = a.sellos === undefined || a.sellos === null ? 1 : Number(a.sellos);
  if (!Number.isInteger(n) || n < 0 || n > prog.meta) return "No creé nada: los sellos van de 0 a " + prog.meta + ".";
  const tm = await listar(env, "clientes"); // si no se puede leer, da error: sin la lista no se sabe si ya existe
  const mismoTel = c => tel ? telSV(c.telefono) === telSV(tel) : !soloNum(c.telefono), mismoNom = c => nombreIgual(c.nombre) === nombreIgual(nombre);
  const ya = tm.find(c => mismoTel(c) && mismoNom(c));
  if (ya) return "No creé otra: ya tiene tarjeta.\n- " + lineaTarjeta(ya, prog) + "\nSi hay que sumarle sellos, usá sumar_sellos. Si es otra persona que se llama igual, ponele algo que los distinga (ej. «hijo»).";
  const parecidas = tm.filter(c => (tel && mismoTel(c)) || mismoNom(c));
  if (parecidas.length && a.otra_persona !== true) return "No creé nada todavía: ese " + (parecidas.some(mismoNom) ? "nombre" : "WhatsApp") + " ya está en otra tarjeta.\n" + parecidas.slice(0, 5).map(c => "- " + lineaTarjeta(c, prog)).join("\n") + "\nPreguntale a Jose si es otra persona (por ejemplo, un hijo). Si dice que sí, repetí con otra_persona.";
  const id = await idTarjeta(nombre, telSV(tel)), ahora = new Date(Date.now()).toISOString();
  if (tm.some(c => cardNo(c.__id) === cardNo(id))) throw new Error("El número de tarjeta salió repetido. No creé nada.");
  const c = { nombre, telefono: tel.length > 8 ? "+" + tel : tel, email: correo, cumple, notas: String(a.notas || "").trim().slice(0, 500), sellos: n, visitasTotales: n ? 1 : 0, premiosCanjeados: 0,
    creado: ahora, ultimaVisita: n ? ahora : null, historial: n ? [{ t: "visita", fecha: ahora, nota: n > 1 ? "Primera visita · " + n + " sellos" : "Primera visita" }] : [], conApp: false };
  const nueva = await escribirTarjeta(env, id, c, { exists: false });
  const { c: g } = await leerTarjeta(env, id); // se lee de vuelta: lo que se dice es lo que quedó guardado
  return (nueva ? "✓ Tarjeta creada: " : "Ya estaba creada (el pedido llegó dos veces, no se duplicó): ") + lineaTarjeta(g, prog) + (g.cumple ? " · cumple " + Number(g.cumple.slice(3)) + "/" + Number(g.cumple.slice(0, 2)) : "") + (g.email ? " · " + g.email : "") +
    ". " + faltanTxt(Number(g.sellos) || 0, prog) + "\nSu tarjeta en línea: " + await enlaceTarjeta(env, id) + "\nNo se le mandó nada al cliente.";
}
async function sumarSellos(env, a) {
  const prog = await programaSeguro(env), n = a.sellos === undefined || a.sellos === null ? 1 : Number(a.sellos);
  if (!Number.isInteger(n) || n < 1 || n > prog.meta) return "No sumé nada: los sellos van de 1 a " + prog.meta + ".";
  const tm = await listar(env, "clientes"), L = buscarGente(tm.map(c => ({ nombre: c.nombre || "", tel: c.telefono || "", tmId: c.__id, tm: c })), a.cliente);
  if (!L.length) return "No sumé nada: no encontré la tarjeta de «" + a.cliente + "». Si es nuevo, usá crear_tarjeta.";
  if (L.length > 1) return "No sumé nada: hay " + L.length + " tarjetas que calzan. ¿Cuál es?\n" + L.slice(0, 8).map(p => "- " + lineaTarjeta(p.tm, prog)).join("\n");
  for (let i = 0; i < 2; i++) {
    const { c, version } = await leerTarjeta(env, L[0].tmId), antes = Number(c.sellos) || 0, H = Array.isArray(c.historial) ? c.historial : [];
    if (antes >= prog.meta) return "No sumé nada: " + (c.nombre || "ese cliente") + " ya tiene la tarjeta llena (" + antes + " de " + prog.meta + "). Primero canjeá su " + prog.premio + " en la app.";
    const deHoy = H.find(h => h && h.t === "visita" && ymdSV(Date.parse(h.fecha)) === ymdSV(Date.now()));
    if (deHoy && a.ademas_de_hoy !== true) return "No sumé nada: a " + (c.nombre || "ese cliente") + " ya se le puso sello hoy a las " + horaSV(Date.parse(deHoy.fecha)) + " y va por " + antes + " de " + prog.meta + ". Preguntale a Jose si van más aparte de ese; si dice que sí, repetí con ademas_de_hoy.";
    if (deHoy && Date.now() - Date.parse(deHoy.fecha) < 90000) return "No sumé nada: a " + (c.nombre || "ese cliente") + " se le acaba de poner sello hace un momento y va por " + antes + " de " + prog.meta + ". Si de verdad falta otro, repetilo en un par de minutos.";
    const ahora = new Date(Date.now()).toISOString();
    const cambios = { sellos: antes + n, visitasTotales: (Number(c.visitasTotales) || 0) + 1, ultimaVisita: ahora, historial: [{ t: "visita", fecha: ahora, nota: n === 2 ? "Sello doble" : n > 2 ? n + " sellos" : "" }, ...H].slice(0, 60) };
    if (!await escribirTarjeta(env, c.__id, cambios, { updateTime: version }, Object.keys(cambios))) {
      if (a.ademas_de_hoy === true) return "No sumé nada: la tarjeta cambió justo ahora (quizá se le puso el sello en la app). Buscá al cliente y revisá cuántos lleva antes de repetir.";
      continue; // cambió mientras tanto: se vuelve a leer, y si ya tiene el sello de hoy, avisa
    }
    const { c: g } = await leerTarjeta(env, c.__id);
    return "✓ " + (n === 1 ? "1 sello" : n + " sellos") + " más: " + lineaTarjeta(g, prog) + " (tenía " + antes + "). " + faltanTxt(Number(g.sellos) || 0, prog) + "\nNo se le mandó nada al cliente.";
  }
  return "No sumé nada: la tarjeta está cambiando en este momento. Probá otra vez en un rato.";
}

async function mensajeTarjeta(env, a) {
  if (!env.LEO_BOT) return "No mandé nada: falta la conexión con el WhatsApp de Meraki.";
  const prog = await programaSeguro(env), tm = await listar(env, "clientes");
  const L = buscarGente(tm.map(c => ({ nombre: c.nombre || "", tel: c.telefono || "", tmId: c.__id, tm: c })), a.cliente);
  if (!L.length) return "No mandé nada: no encontré la tarjeta de «" + a.cliente + "».";
  if (L.length > 1) return "No mandé nada: hay " + L.length + " tarjetas que calzan. ¿Cuál es?\n" + L.slice(0, 8).map(p => "- " + lineaTarjeta(p.tm, prog)).join("\n");
  const c = L[0].tm, codigo = String(a.codigo || "").trim();
  const r = await env.LEO_BOT.fetch("https://interno.leo/tarjeta/aviso", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ accion: codigo ? "mandar" : "ver", codigo,
    tel: telSV(c.telefono), nombre: c.nombre || "", numero: cardNo(c.__id), sellos: Number(c.sellos) || 0, meta: prog.meta, premio: prog.premio, ruta: c.__id + "/" + await firmaTarjeta(env, c.__id) }) });
  const j = await r.json().catch(() => null);
  if (!j) throw new Error("El WhatsApp de Meraki no respondió (" + r.status + ")." + (codigo ? " No sé si salió: revisá el chat antes de repetir." : ""));
  if (!j.ok) return "No mandé nada a " + (c.nombre || "ese cliente") + ": " + j.motivo + (j.texto ? "\nEl texto sería:\n" + j.texto : "");
  if (j.enviado) return "✓ Mensaje mandado a " + c.nombre + " (" + j.para + "), desde el WhatsApp de Meraki:\n" + j.texto;
  return "TODAVÍA NO SE MANDÓ. Enseñáselo a Jose y esperá su sí.\nPara: " + c.nombre + " · WhatsApp " + j.para + "\nCosto: " + j.costo + (j.ya ? "\nOjo: ya se le avisó de su tarjeta el " + j.ya + "." : "") + "\nTexto:\n" + j.texto + "\nCódigo para mandarlo (vale una hora): " + j.codigo;
}

// ---------- pasar las ventas de la app Piloto vieja (31 dic, lo pidió Jose; se quita al terminar)
// Solo crea ventas con las claves «v_pdf…» de Piloto y la lista «cfgpiloto» de lo que no se suma. No borra ni cambia nada de lo que ya está.
async function crmCrudo(env) {
  const docs = await listar(env, "crm"), m = new Map();
  for (const d of docs) m.set(d.__id, { id: d.__id, d: d.d == null ? null : d.d, u: d.u == null ? null : d.u });
  return m;
}
async function pasarViejas(env, a) {
  if (typeof a === "string") { try { a = JSON.parse(a); } catch { return "No guardé nada: no entiendo la lista (" + a.length + " letras)."; } }
  if (typeof a.carga === "object" && a.carga) a.carga = JSON.stringify(a.carga);
  // La lista se manda una vez para revisarla; para guardar basta su huella.
  const txt = String(a.carga || (await env.KV.get("carga_pdf")) || ""), h = [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(txt)))].map(b => b.toString(16).padStart(2, "0")).join("");
  if (h !== a.huella) return "No guardé nada: la lista no llegó completa (" + txt.length + " letras, " + h.slice(0, 8) + ").";
  if (a.carga) await env.KV.put("carga_pdf", txt);
  const c = JSON.parse(txt), LIM = Date.parse("2026-12-31T06:00:00Z"), V = [];
  for (const [id, t, pago, folio, it] of c.ventas) {
    const items = it.map(x => x.length > 2 ? { n: x[0], m: x[1], c: x[2] } : { n: x[0], m: x[1] }), total = r2(items.reduce((s, i) => s + i.m, 0));
    if (!/^pdf\d{6}[a-z0-9]{6,20}$/.test(id) || !(t > Date.parse("2026-12-01T06:00:00Z") && t < LIM) || !["efectivo", "tarjeta", "transferencia"].includes(pago) || !(total > 0) || items.some(i => typeof i.n !== "string" || !(i.m > 0))) return "No guardé nada: una venta no viene bien (" + id + ").";
    V.push({ id, t, items, total, pago, pid: null, nombre: "", tel: "", folio, deApp: "vieja", via: "claude" });
  }
  if (new Set(V.map(v => v.id)).size !== V.length || V.length > 60) return "No guardé nada: hay ventas repetidas en la lista.";
  const M = await crmCrudo(env), suma = l => r2(l.reduce((s, v) => s + (Number(v.total) || 0), 0)), leer = k => { try { return JSON.parse(M.get(k).d); } catch { return null; } };
  const ya = V.filter(v => M.has("v_" + v.id)).length, fuera = c.apartados.map(k => [k, leer(k)]);
  const mal = fuera.filter(([k, o]) => !/^[vg]_[a-z0-9]+$/.test(k) || !o || o.borrado || !(o.t < LIM)).map(x => x[0]);
  const otras = [...M.keys()].filter(k => /^[vg]_/.test(k) && !k.startsWith("v_pdf") && !c.apartados.includes(k)).map(k => [k, leer(k)]).filter(([, o]) => o && !o.borrado && o.t >= Date.parse("2026-12-01T06:00:00Z") && o.t < LIM).map(x => x[0]);
  const dice = "Lista: " + V.length + " ventas, " + plata(suma(V)) + ". Ya estaban: " + ya + ". No se suman: " + fuera.filter(x => x[0][0] === "v").length + " ventas por " + plata(suma(fuera.filter(x => x[0][0] === "v").map(x => x[1] || {}))) + " y " + fuera.filter(x => x[0][0] === "g").length + " gasto por " + plata(fuera.filter(x => x[0][0] === "g").reduce((s, x) => s + (Number((x[1] || {}).monto) || 0), 0)) + ". Otras de diciembre fuera de la lista: " + (otras.join(", ") || "ninguna") + ". cfgpiloto: " + (M.has("cfgpiloto") ? "ya existe" : "no existe") + ". Documentos: " + M.size + ".";
  if (mal.length) return "No guardé nada: no encuentro bien " + mal.join(", ") + ". " + dice;
  if (a.guardar !== true) {
    const S = V.filter(v => M.has("v_" + v.id)).map(v => leer("v_" + v.id)).filter(o => o && !o.borrado), hoy = [...M.keys()].filter(k => /^v_/.test(k)).map(leer).filter(o => o && !o.borrado && o.t >= LIM);
    const iguales = V.filter(v => { const o = leer("v_" + v.id); return o && o.t === v.t && o.total === v.total && JSON.stringify(o.items) === JSON.stringify(v.items); }).length, cf = leer("cfgpiloto");
    const resp = await env.KV.get("respaldo_antes_pdf", "json");
    const cambiados = resp ? resp.docs.filter(d => !M.has(d.id) || M.get(d.id).d !== d.d).map(d => d.id) : null;
    return "Revisión, no escribí nada. " + dice + " Leídas de vuelta: " + S.length + " por " + plata(suma(S)) + ", iguales a la lista: " + iguales + ". Apartados guardados: " + (cf ? (cf.apartados || []).length : 0) + ". Del 31 en adelante: " + hoy.length + " por " + plata(suma(hoy)) + ". Respaldo: " + (resp ? resp.docs.length + " documentos; distintos desde entonces: " + (cambiados.join(", ") || "ninguno") : "todavía no") + ".";
  }
  if (ya || M.has("cfgpiloto") || otras.length) return "No guardé nada: ya hay algo de esto o hay ventas que no esperaba. " + dice;
  await env.KV.put("respaldo_antes_pdf", JSON.stringify({ cuando: new Date().toISOString(), docs: [...M.values()] }));
  const g = await env.KV.get("respaldo_antes_pdf", "json");
  if (!g || g.docs.length !== M.size) return "No guardé nada: el respaldo no quedó completo.";
  const u = Date.now(), base = FS.replace("https://firestore.googleapis.com/v1/", "") + "/crm/";
  const W = V.map(v => ["v_" + v.id, v]).concat([["cfgpiloto", { id: "cfgpiloto", apartados: c.apartados, via: "claude" }]]).map(([k, o]) => ({ update: { name: base + k, fields: { d: { stringValue: JSON.stringify(Object.assign(o, { u })) }, u: { integerValue: String(u) } } }, currentDocument: { exists: false } }));
  const r = await fetch(FS + ":commit", { method: "POST", headers: { authorization: "Bearer " + (await idToken(env)), "content-type": "application/json" }, body: JSON.stringify({ writes: W }) });
  if (!r.ok) { const j = await r.json().catch(() => ({})); return "No guardé nada (es todo o nada): " + ((j.error && j.error.message) || r.status); }
  return "✓ Guardadas " + V.length + " ventas por " + plata(suma(V)) + ", todas juntas. Respaldo de " + M.size + " documentos hecho antes. " + dice;
}

async function llamar(env, n, a) {
  a = a || {};
  if (n === "ping") {
    const r = await fetch(FS + "/config/programa", { headers: { authorization: "Bearer " + (await idToken(env)) } });
    if (!r.ok && r.status !== 404) { const j = await r.json().catch(() => ({})); throw new Error("Firebase (config): " + ((j.error && j.error.message) || r.status)); }
    return "ok";
  }
  if (n === "precios") { const D = await cargar(env); return "Precios vigentes (" + ymdSV(Date.now()) + "):\n" + servicios().map(s => "- " + s[0] + ": " + plata(s[1])).join("\n") + "\nBebidas/productos:\n" + D.inv.filter(x => !x.borrado).map(x => "- " + x.n + ": " + plata(x.p) + " (quedan " + (Number(x.stock) || 0) + ")").join("\n"); }
  if (n === "resumen_caja") return resumen(await cargar(env), a.periodo || "hoy");
  if (n === "anotar_venta" && a.pasar) return pasarViejas(env, a.pasar); // de una sola vez, se quita al terminar
  if (n === "anotar_venta") {
    const D = await cargar(env), items = [], malos = [];
    for (const s of a.servicios || []) { const x = buscar(servicios(), s, y => y[0]); if (x) items.push({ n: x[0], m: x[1] }); else malos.push(s); }
    for (const s of a.bebidas || []) { const x = buscar(D.inv.filter(y => !y.borrado), s, y => y.n); if (x) items.push({ n: x.n, m: x.p, inv: x.id }); else malos.push(s); }
    if ((a.productos || []).length) {
      const P = await catalogo();
      for (const s of a.productos) {
        const r = unico(P, s, y => y.n);
        if (r.x) { items.push(a.de_pedido ? { n: r.x.n, m: r.x.m, tk: r.x.k, pedido: true } : { n: r.x.n, m: r.x.m, tk: r.x.k }); continue; }
        const mismo = r.varios.length && r.varios.every(y => y.id === r.varios[0].id);
        if (mismo) return "No anoté nada: «" + s + "» viene en varios tamaños: " + r.varios.map(y => y.n + " " + plata(y.m)).join(", ") + ". ¿Cuál fue?";
        if (r.varios.length) return "No anoté nada: «" + s + "» puede ser " + r.varios.slice(0, 6).map(y => y.n).join(", ") + ". ¿Cuál fue?";
        malos.push(s);
      }
    }
    for (const e of a.extras || []) if (Number(e.monto) > 0) items.push({ n: String(e.nombre || "Otro"), m: r2(e.monto) });
    if (malos.length) return "No anoté nada: no encontré " + malos.join(", ") + ". Servicios válidos: " + servicios().map(s => s[0]).join(", ") + ". Bebidas: " + D.inv.map(x => x.n).join(", ") + ". Los productos de la tienda salen con productos_tienda.";
    if (!items.length) return "No anoté nada: falta qué servicio o producto se cobró.";
    const pago = PAGOS.includes(a.pago) ? a.pago : "efectivo";
    let nom = String(a.cliente || "").trim(), quien = null;
    if (pago === "fiado" && !nom) return "Para fiar necesito el nombre del cliente.";
    if (nom) {
      const G = gente(D, await clientesTM(env)), L = buscarGente(G, nom);
      if (L.length === 1) quien = L[0];
      else if (L.length > 1 && a.tel) quien = L.find(p => soloNum(p.tel).slice(-8) === soloNum(a.tel).slice(-8)) || null;
      if (quien) { quien = await real(env, D, quien); nom = quien.nombre || nom; }
    }
    const tel = telSV(a.tel || (quien && quien.tel) || "");
    const v = { id: uid(), t: Date.now(), items, total: r2(items.reduce((s, i) => s + i.m, 0)), pago, pid: quien ? quien.id : null, nombre: nom, via: "claude" };
    if (tel.length >= 10) v.tel = tel;
    await guardar(env, "v_", v);
    for (const i of items) if (i.inv) { const x = D.inv.find(y => y.id === i.inv); if (x) { x.stock = (Number(x.stock) || 0) - 1; await guardar(env, "i_", x); } }
    const movidos = {};
    for (const i of items) if (i.tk && !i.pedido) movidos[i.tk] = (movidos[i.tk] || 0) + 1;
    const quedan = [];
    for (const k in movidos) { const n = await moverStockT(env, D, k, -movidos[k]); quedan.push(items.find(i => i.tk === k).n + ": quedan " + n); }
    if (quien) { quien.historial = quien.historial || []; quien.historial.push({ t: Date.now(), x: "Cobro: " + items.map(i => i.n).join(", ") + " · " + plata(v.total) }); await guardar(env, "p_", quien); }
    if (pago === "fiado") await guardar(env, "f_", { id: uid(), t: Date.now(), pid: v.pid, nombre: nom, tel: v.tel || "", monto: v.total, desc: items.map(i => i.n).join(", "), abonos: [], venta: v.id });
    const hoy = vivas(D).concat([v]).filter(x => x.t >= hoy0()).reduce((s, x) => s + dinero(x), 0);
    return "✓ Anotado: " + items.map(i => i.n + " " + plata(i.m)).join(" + ") + " = " + plata(v.total) + " (" + pago + ")" + (nom ? " · " + nom : "") + (quien ? " (en su historial)" : nom ? " (no lo encontré en la Tarjeta ni en el CRM, quedó solo el nombre)" : "") + ". Hoy lleva " + plata(hoy) + " en caja." + (quedan.length ? " Tienda: " + quedan.join(", ") + "." : "") + " Venta v_" + v.id + (v.tel ? ", con WhatsApp para el comprobante" : "") + ". (En el CRM aparece al tocar ↻.)";
  }
  if (n === "anotar_gasto") {
    const m = r2(a.monto); if (!(m > 0)) return "Falta el monto del gasto.";
    const cat = CAT_G[a.categoria] ? a.categoria : "otro";
    await guardar(env, "g_", { id: uid(), t: Date.now(), cat, monto: m, desc: String(a.detalle || "").slice(0, 120), pago: ["efectivo", "tarjeta", "transferencia"].includes(a.pago) ? a.pago : "efectivo", via: a.via === "telegram" ? "telegram" : "claude" });
    return "✓ Gasto anotado: " + plata(m) + " en " + CAT_G[cat] + (a.detalle ? " (" + a.detalle + ")" : "") + ".";
  }
  if (n === "ver_movimientos") {
    const D = await cargar(env), [x, y] = rango(a.periodo || "hoy"), f = (a.periodo || "hoy") === "hoy" ? hora : fecha;
    const M = vivas(D).filter(v => v.t >= x && v.t < y).map(v => ({ t: v.t, s: f(v.t) + " +" + plata(v.total) + " " + v.pago + " · " + (v.items || []).map(i => i.n).join(", ") + (v.nombre ? " · " + v.nombre : "") + " [id v_" + v.id + "]" }))
      .concat(gVivos(D).filter(g => g.t >= x && g.t < y).map(g => ({ t: g.t, s: f(g.t) + " -" + plata(g.monto) + " gasto " + (CAT_G[g.cat] || g.cat) + (g.desc ? " · " + g.desc : "") + " [id g_" + g.id + "]" }))).sort((p, q) => q.t - p.t);
    return M.length ? M.map(m => m.s).join("\n") : "Sin movimientos en ese periodo.";
  }
  if (n === "borrar_movimiento") {
    const D = await cargar(env), id = String(a.id || ""), pref = id.slice(0, 2), lid = id.slice(2);
    if (pref === "v_") { const v = D.ventas.find(x => x.id === lid); if (!v) return "No encontré esa venta."; v.borrado = true; await guardar(env, "v_", v);
      for (const i of v.items || []) if (i.inv) { const x = D.inv.find(y => y.id === i.inv); if (x) { x.stock = (Number(x.stock) || 0) + 1; await guardar(env, "i_", x); } }
      const fi = D.fiados.find(f => f.venta === v.id); if (fi) { fi.borrado = true; await guardar(env, "f_", fi); }
      return "✓ Venta de " + plata(v.total) + " borrada."; }
    if (pref === "g_") { const g = D.gastos.find(x => x.id === lid); if (!g) return "No encontré ese gasto."; g.borrado = true; await guardar(env, "g_", g); return "✓ Gasto de " + plata(g.monto) + " borrado."; }
    return "El id debe empezar con v_ o g_ (sacalo de ver_movimientos).";
  }
  if (n === "ver_fiados") { const D = await cargar(env), P = D.fiados.filter(f => !f.borrado && saldo(f) > 0.001); return P.length ? "Te deben " + plata(P.reduce((s, f) => s + saldo(f), 0)) + ":\n" + P.map(f => "- " + f.nombre + ": " + plata(saldo(f)) + (f.desc ? " (" + f.desc + ")" : "") + (f.tel ? " · tel " + f.tel : "") + " · desde " + fecha(f.t)).join("\n") : "Nadie le debe a Meraki."; }
  if (n === "registrar_pago_fiado") {
    const D = await cargar(env), P = D.fiados.filter(f => !f.borrado && saldo(f) > 0.001), f = buscar(P, a.cliente, x => x.nombre);
    if (!f) return "No encontré un fiado pendiente de «" + a.cliente + "». Pendientes: " + (P.map(x => x.nombre).join(", ") || "ninguno") + ".";
    const m = Math.min(saldo(f), a.monto ? r2(a.monto) : saldo(f)); if (!(m > 0)) return "Monto inválido.";
    const pago = a.pago || "efectivo"; f.abonos = f.abonos || []; f.abonos.push({ t: Date.now(), m, pago }); if (saldo(f) <= 0.001) f.pagado = Date.now();
    await guardar(env, "f_", f);
    await guardar(env, "v_", { id: uid(), t: Date.now(), items: [{ n: "Pago de fiado: " + f.nombre, m }], total: m, pago, pid: f.pid, nombre: f.nombre, abono: f.id, via: "claude" });
    return "✓ " + f.nombre + " pagó " + plata(m) + " (" + pago + "). " + (saldo(f) <= 0.001 ? "Ya está al día." : "Todavía debe " + plata(saldo(f)) + ".");
  }
  if (n === "ver_inventario") { const D = await cargar(env); return D.inv.filter(x => !x.borrado).map(x => "- " + x.n + ": " + (Number(x.stock) || 0) + (Number(x.stock) <= Number(x.min) ? " ⚠️ bajo" : "") + " · se vende a " + plata(x.p)).join("\n"); }
  if (n === "recibir_producto" || n === "ajustar_inventario") {
    const D = await cargar(env), x = buscar(D.inv.filter(y => !y.borrado), a.producto, y => y.n), c = parseInt(a.cantidad, 10);
    if (isNaN(c) || (n === "recibir_producto" && c <= 0)) return "Cantidad inválida.";
    if (!x) {
      // También los productos de la Tienda Meraki (existencias ts_, las mismas del CRM)
      let P = []; try { P = await catalogo(); } catch {}
      const r = unico(P, a.producto, y => y.n);
      if (!r.x && r.varios.length) return "«" + a.producto + "» puede ser " + r.varios.slice(0, 6).map(y => y.n).join(", ") + ". ¿Cuál?";
      if (!r.x) return "No encontré «" + a.producto + "». Bebidas: " + D.inv.map(y => y.n).join(", ") + ". Los de la tienda salen con productos_tienda. (Productos nuevos se crean en la app.)";
      const ahora = n === "recibir_producto" ? await moverStockT(env, D, r.x.k, c) : await moverStockT(env, D, r.x.k, c - stockT(D, r.x.k));
      if (n === "recibir_producto" && Number(a.costo_total) > 0) await guardar(env, "g_", { id: uid(), t: Date.now(), cat: "bebidas", monto: r2(a.costo_total), desc: c + " " + r.x.n, pago: "efectivo", via: "claude" });
      return "✓ " + r.x.n + " (tienda): ahora hay " + ahora + "." + (n === "recibir_producto" && Number(a.costo_total) > 0 ? " Gasto de " + plata(a.costo_total) + " anotado." : "");
    }
    x.stock = n === "recibir_producto" ? (Number(x.stock) || 0) + c : c; await guardar(env, "i_", x);
    if (n === "recibir_producto" && Number(a.costo_total) > 0) await guardar(env, "g_", { id: uid(), t: Date.now(), cat: "bebidas", monto: r2(a.costo_total), desc: c + " " + x.n, pago: "efectivo", via: "claude" });
    return "✓ " + x.n + ": ahora hay " + x.stock + "." + (n === "recibir_producto" && Number(a.costo_total) > 0 ? " Gasto de " + plata(a.costo_total) + " anotado." : "");
  }
  if (n === "clientes_que_toca_corte") {
    const D = await cargar(env), out = tocaCorte(D, await clientesTM(env));
    return out.length ? "Les toca su corte:\n" + out.map(o => "- " + o.n + (o.tel ? " (" + o.tel + ")" : "") + ": vino hace " + o.dv + " días (viene cada " + o.fr + ")").join("\n") : "A nadie le toca todavía.";
  }
  if (n === "citas_de_hoy" && a.fecha) {
    const f = String(a.fecha);
    if (!fechaOk(f)) return "Fecha inválida: usá AAAA-MM-DD.";
    const cuando = diaDe(f) + " " + f.slice(8) + "/" + f.slice(5, 7);
    if (diaDe(f) === "lunes") return "El " + cuando + " Meraki está cerrado (los lunes Jose descansa).";
    const [C, tomadas] = await Promise.all([citasDel(env, [f]), horasTomadas(env, f)]);
    const libres = HORAS.filter(h => !tomadas.has(h) && instante(f, h).getTime() > Date.now());
    return (C.length ? "Citas del " + cuando + ":\n" + C.map(c => hora(c.t) + " · " + c.nombre + " · " + (c.servicio || "Por definir") + (c.tel ? " · " + c.tel : "")).join("\n") : "No hay citas apartadas el " + cuando + ".")
      + "\nHoras libres: " + (libres.length ? libres.map(hTxt).join(", ") + "." : "ninguna.");
  }
  if (n === "agendar_cita") {
    const f = String(a.fecha || ""), h = Number(a.hora);
    if (!fechaOk(f)) return "No aparté nada: la fecha debe ser AAAA-MM-DD.";
    if (diaDe(f) === "lunes") return "No aparté nada: los lunes Meraki está cerrado.";
    if (h === 12) return "No aparté nada: de 12 a 1 es el almuerzo. Las citas son de 6 a 11 a. m. y de 1 a 4 p. m.";
    if (!HORAS.includes(h)) return "No aparté nada: esa hora no es de atención. Las citas son en punto, de 6 a 11 a. m. y de 1 a 4 p. m.";
    if (instante(f, h).getTime() <= Date.now()) return "No aparté nada: esa hora ya pasó.";
    if (instante(f, h).getTime() > Date.now() + 60 * DIA) return "No aparté nada: solo se puede apartar hasta 60 días adelante.";
    let nombre = nombreBonito(a.nombre);
    if (nombre.length < 2 || nombre.length > 50) return "No aparté nada: falta el nombre del cliente.";
    let tel = String(a.tel || "").replace(/\D/g, "").replace(/^503(?=\d{8}$)/, "");
    if (tel && !/^[67]\d{7}$/.test(tel)) return "No aparté nada: el WhatsApp debe tener 8 dígitos y empezar con 6 o 7.";
    if (!tel) {
      const [D, tm] = await Promise.all([cargar(env), clientesTM(env)]);
      const x = telDe(nombre, tm, D.personas);
      if (x.tel) { tel = x.tel; nombre = x.nombre; }
    }
    const sv = a.servicio ? buscar(preciosDel(f), a.servicio, y => y[0]) : null;
    if (a.servicio && !sv) return "No aparté nada: no encontré el servicio «" + a.servicio + "». Servicios: " + preciosDel(f).map(y => y[0]).join(", ") + ".";
    const servicio = sv ? sv[0] : "Por definir", nota = String(a.nota || "Apartada por Zeus").slice(0, 180), id = f + "_" + String(h).padStart(2, "0");
    const cuando = { timestampValue: instante(f, h).toISOString() }, s2 = v => ({ stringValue: String(v) }), doc = "projects/meraki-barbershop/databases/(default)/documents/";
    const t = await idToken(env);
    const r = await fetch(FS + ":commit", { method: "POST", headers: { authorization: "Bearer " + t, "content-type": "application/json" }, body: JSON.stringify({ writes: [
      { update: { name: doc + "citas/" + id, fields: { nombre: s2(nombre), tel: s2(tel), servicio: s2(servicio), nota: s2(nota), cuando } }, updateTransforms: [{ fieldPath: "creado", setToServerValue: "REQUEST_TIME" }], currentDocument: { exists: false } },
      { update: { name: doc + "ocupado/" + id, fields: { cuando } }, currentDocument: { exists: false } },
    ] }) });
    if (!r.ok) {
      const j = await r.json().catch(() => ({})), e = j.error || {};
      // «exists: false» falla con ALREADY_EXISTS (o FAILED_PRECONDITION): ya hay una cita o Jose bloqueó esa hora
      if (r.status === 409 || e.status === "ALREADY_EXISTS" || e.status === "FAILED_PRECONDITION") {
        const tomadas = await horasTomadas(env, f).catch(() => new Set());
        const libres = HORAS.filter(x => !tomadas.has(x) && instante(f, x).getTime() > Date.now());
        return "No aparté nada: esa hora ya está ocupada." + (libres.length ? " Libres ese día: " + libres.map(hTxt).join(", ") + "." : " Ese día ya no hay horas libres.");
      }
      throw new Error("No se pudo apartar: " + (e.message || r.status));
    }
    return "✓ Cita apartada: " + nombre + " · " + servicio + " · " + diaDe(f) + " " + f.slice(8) + "/" + f.slice(5, 7) + " a las " + hTxt(h) + "." + (tel ? " WhatsApp " + tel.slice(0, 4) + "-" + tel.slice(4) + "." : " Sin WhatsApp guardado.");
  }
  if (n === "citas_de_hoy") {
    const manana = a.dia === "manana", dia = ymdSV(Date.now() + (manana ? DIA : 0)), C = await citasDel(env, [dia]);
    const quien = manana ? "mañana" : "hoy";
    return C.length ? "Citas de " + quien + " (" + fecha(Date.now() + (manana ? DIA : 0)) + "):\n" + C.map(c => hora(c.t) + " · " + c.nombre + " · " + c.servicio + (c.tel ? " · " + c.tel : "")).join("\n") : "No hay citas apartadas para " + quien + ".";
  }
  if (n === "cumpleanos") {
    const dias = Math.max(0, Math.min(31, parseInt(a.dias, 10) || 0)), L = cumplesEn(await clientesTM(env), dias);
    if (!L.length) return dias ? "Nadie cumple años en los próximos " + dias + " días." : "Nadie cumple años hoy.";
    return "Cumpleaños:\n" + L.map(c => "- " + c.nombre + (c.tel ? " (" + c.tel + ")" : "") + ": " + (c.en === 0 ? "hoy" : c.en === 1 ? "mañana" : "en " + c.en + " días")).join("\n");
  }
  if (n === "buscar_cliente") {
    const [D, tm, prog] = await Promise.all([cargar(env), clientesTM(env), programaTM(env)]);
    const L = buscarGente(gente(D, tm), a.buscar);
    if (!L.length) return "No encontré a «" + a.buscar + "» en la Tarjeta Meraki ni en el CRM.";
    const fp = D.fiados.filter(f => !f.borrado && saldo(f) > 0.001);
    const linea = p => {
      const c = p.tm, partes = [p.nombre || "(sin nombre)"];
      if (p.tel) partes.push("WhatsApp " + telBonito(p.tel));
      if (c) { partes.push("Tarjeta N.º " + cardNo(c.__id)); partes.push((Number(c.sellos) || 0) + " de " + prog.meta + " sellos"); if (c.ultimaVisita) partes.push("última visita " + fecha(new Date(c.ultimaVisita).getTime())); }
      const debe = fp.filter(f => (p.virtual ? false : f.pid === p.id) || sinTilde(f.nombre) === sinTilde(p.nombre)).reduce((s, f) => s + saldo(f), 0);
      if (debe > 0.001) partes.push("debe " + plata(debe));
      const u = vivas(D).filter(v => (!p.virtual && v.pid === p.id) || (v.nombre && sinTilde(v.nombre) === sinTilde(p.nombre))).sort((x, y) => y.t - x.t)[0];
      if (u) partes.push("última compra " + fecha(u.t) + ": " + (u.items || []).map(i => i.n).join(", ") + " " + plata(u.total));
      return "- " + partes.join(" · ");
    };
    return (L.length > 1 ? "Encontré " + L.length + ":\n" : "") + L.slice(0, 8).map(linea).join("\n") + (L.length > 8 ? "\n…y " + (L.length - 8) + " más. Decime el apellido o el teléfono." : "");
  }
  if (n === "crear_tarjeta") return crearTarjeta(env, a);
  if (n === "sumar_sellos") return sumarSellos(env, a);
  if (n === "mensaje_tarjeta") return mensajeTarjeta(env, a);
  if (n === "productos_tienda") {
    const [D, P] = await Promise.all([cargar(env), catalogo()]);
    const q = sinTilde(a.buscar), L = q ? P.filter(p => q.split(/\s+/).every(w => sinTilde(p.n).includes(w))) : P;
    if (!L.length) return "No hay productos en la tienda que digan «" + a.buscar + "».";
    return "Tienda Meraki (L3VEL3), precios de la página:\n" + L.map(p => "- " + p.n + ": " + plata(p.m) + " · quedan " + stockT(D, p.k)).join("\n");
  }
  if (n === "comprobante") {
    const D = await cargar(env), V = vivas(D);
    let v = null;
    if (a.venta) { const id = String(a.venta).replace(/^v_/, ""); v = D.ventas.find(x => x.id === id); if (!v) return "No encontré la venta " + a.venta + "."; if (v.borrado) return "Esa venta está borrada."; }
    else {
      const deHoy = V.filter(x => x.t >= hoy0()).sort((x, y) => y.t - x.t);
      v = a.cliente ? deHoy.find(x => x.nombre && sinTilde(x.nombre).includes(sinTilde(a.cliente))) : deHoy[0];
      if (!v) return a.cliente ? "No encontré una venta de hoy de «" + a.cliente + "». Pasame el id con ver_movimientos." : "Hoy no hay ventas.";
    }
    let tel = telSV(v.tel || a.tel || "");
    if (!tel && v.pid) { const p = D.personas.find(x => x.id === v.pid); if (p) tel = telSV(p.tel); }
    if (!tel && v.nombre) { const L = buscarGente(gente(D, await clientesTM(env)), v.nombre).filter(p => p.tel); if (L.length === 1) tel = telSV(L[0].tel); }
    let cambio = false;
    if (!v.folio) { v.folio = folioDe(D, v); cambio = true; }
    if (tel.length >= 10 && v.tel !== tel) { v.tel = tel; cambio = true; }
    if (cambio) await guardar(env, "v_", v);
    const url = ORIGEN + "/recibo/" + v.id + "/" + await firmaRecibo(env, v.id);
    const serv = (v.items || []).some(i => esServ(i.n));
    const texto = "¡Gracias por tu " + (serv ? "visita" : "compra") + (v.nombre ? ", " + String(v.nombre).trim().split(/\s+/)[0] : "") + "! 💈 Aquí está tu comprobante de Meraki Barbershop: " + url + " Cuando querás tu próxima cita: https://merakibarbershop.com/citas/";
    return "Comprobante N.º " + v.folio + " · " + (v.nombre || "sin nombre") + " · " + (v.items || []).map(i => i.n).join(", ") + " · " + plata(v.total) + " (" + (PAGO_N[v.pago] || v.pago) + ")\nEnlace del comprobante: " + url +
      (tel.length >= 10 ? "\nMandarlo por WhatsApp a " + telBonito(tel) + ": https://wa.me/" + tel + "?text=" + encodeURIComponent(texto) : "\nNo tengo su WhatsApp: pasámelo y te dejo el mensaje listo.") +
      "\n(En el CRM, en esa venta, también sale «Mandarlo por WhatsApp».)";
  }
  if (n === "leo_cambiar_servicio") {
    const f = String(a.fecha || ""), h = Number(a.hora), tel = soloNum(a.tel).slice(-8), sv = String(a.servicio || "");
    if (!fechaOk(f) || !HORAS.includes(h) || tel.length !== 8 || !["Combo el patrón", "Servicio full detalle"].includes(sv)) return JSON.stringify({ ok: false, error: "Datos inválidos." });
    const id = f + "_" + String(h).padStart(2, "0");
    const c = await leerDoc(env, "citas/" + id).catch(() => null);
    if (!c) return JSON.stringify({ ok: false, error: "No hay cita a esa hora." });
    if (soloNum(c.tel).slice(-8) !== tel) return JSON.stringify({ ok: false, error: "Esa cita no es de este cliente." });
    const doc = "projects/meraki-barbershop/databases/(default)/documents/", t = await idToken(env);
    const r = await fetch(FS + ":commit", { method: "POST", headers: { authorization: "Bearer " + t, "content-type": "application/json" }, body: JSON.stringify({ writes: [
      { update: { name: doc + "citas/" + id, fields: { servicio: { stringValue: sv } } }, updateMask: { fieldPaths: ["servicio"] }, currentDocument: { exists: true } },
    ] }) });
    if (!r.ok) return JSON.stringify({ ok: false, error: "No pude cambiarla (" + r.status + ")." });
    const precio = (preciosDel(f).find(x => x[0] === sv) || [])[1];
    return JSON.stringify({ ok: true, id, nombre: c.nombre || "", antes: c.servicio || "", servicio: sv, precio });
  }
  if (n === "leo_cancelar") {
    const f = String(a.fecha || ""), h = Number(a.hora), tel = soloNum(a.tel).slice(-8);
    if (!fechaOk(f) || !HORAS.includes(h) || tel.length !== 8) return JSON.stringify({ ok: false, error: "Datos inválidos." });
    const id = f + "_" + String(h).padStart(2, "0");
    const c = await leerDoc(env, "citas/" + id).catch(() => null);
    if (!c) return JSON.stringify({ ok: false, error: "No hay cita a esa hora." });
    if (soloNum(c.tel).slice(-8) !== tel) return JSON.stringify({ ok: false, error: "Esa cita no es de este cliente." });
    if (instante(f, h).getTime() <= Date.now()) return JSON.stringify({ ok: false, error: "Esa cita ya pasó." });
    const doc = "projects/meraki-barbershop/databases/(default)/documents/", t = await idToken(env);
    const borrar = [{ delete: doc + "citas/" + id }, { delete: doc + "ocupado/" + id }];
    if (/domicilio/i.test(c.nota || "") && HORAS.includes(h + 1)) borrar.push({ delete: doc + "ocupado/" + f + "_" + String(h + 1).padStart(2, "0") });
    const r = await fetch(FS + ":commit", { method: "POST", headers: { authorization: "Bearer " + t, "content-type": "application/json" }, body: JSON.stringify({ writes: borrar }) });
    if (!r.ok) return JSON.stringify({ ok: false, error: "No pude cancelarla (" + r.status + ")." });
    return JSON.stringify({ ok: true, id, nombre: c.nombre || "", servicio: c.servicio || "", domicilio: /domicilio/i.test(c.nota || "") });
  }
  if (n === "leo_mensajes" && a.solo === "semana") {
    // para el reporte del domingo de Leo a Jose: la semana (lunes a hoy), el mes y las mejores horas
    const D = await cargar(env), hoy = ymdSV(Date.now()), dsem = (new Date(hoy + "T12:00:00Z").getUTCDay() + 6) % 7;
    const ini = new Date(hoy + "T00:00:00Z").getTime() + SV - dsem * DIA, mesIni = new Date(hoy.slice(0, 8) + "01T00:00:00Z").getTime() + SV;
    const V = vivas(D), G = gVivos(D);
    const suma = (l, f) => r2(l.reduce((x, y) => x + (Number(f(y)) || 0), 0));
    const sem = V.filter(v => v.t >= ini), mes = V.filter(v => v.t >= mesIni);
    const servicios = {}, horas = {};
    for (const v of sem) for (const i of v.items || []) if (esServ(i.n)) { servicios[i.n] = (servicios[i.n] || 0) + 1; const h = new Date(v.t - SV).getUTCHours(); horas[h] = (horas[h] || 0) + 1; }
    return JSON.stringify({ hoy, semana: { ventas: suma(sem, v => v.total), cortes: Object.values(servicios).reduce((x, y) => x + y, 0), gastos: suma(G.filter(g => g.t >= ini), g => g.monto) },
      mes: { ventas: suma(mes, v => v.total), gastos: suma(G.filter(g => g.t >= mesIni), g => g.monto) },
      servicios: Object.entries(servicios).sort((x, y) => y[1] - x[1]).slice(0, 3), horas: Object.entries(horas).sort((x, y) => y[1] - x[1]).slice(0, 3).map(([h, c]) => [Number(h), c]) });
  }
  if (n === "leo_mensajes" && a.solo === "tarjeta") {
    // la Tarjeta Meraki del que le escribe a Leo: solo la del mismo número de WhatsApp
    const tel = telSV(a.tel), [tm, prog] = await Promise.all([clientesTM(env), programaTM(env)]);
    const c = tel.length >= 11 ? tm.find(x => telSV(x.telefono) === tel) : null;
    if (!c) return JSON.stringify({ tarjeta: null });
    const sellos = Number(c.sellos) || 0;
    return JSON.stringify({ tarjeta: { nombre: String(c.nombre || "").trim(), numero: cardNo(c.__id), sellos, meta: prog.meta, faltan: Math.max(0, prog.meta - sellos), premio: prog.premio, enlace: await enlaceTarjeta(env, c.__id) } });
  }
  if (n === "leo_mensajes" && a.solo === "citas_hoy") {
    // ligero (solo la agenda): para el aviso a Jose una hora antes de cada cita
    const hoy = ymdSV(Date.now());
    return JSON.stringify({ hoy, citas_hoy: (await citasDel(env, [hoy])).map(c => ({ id: ymdSV(c.t) + "_" + String(new Date(c.t - SV).getUTCHours()).padStart(2, "0"), nombre: c.nombre, tel: telSV(c.tel), servicio: c.servicio, nota: c.nota, t: c.t })) });
  }
  if (n === "leo_mensajes") return JSON.stringify(await datosLeoMensajes(env));
  if (n === "agenda_zeus") {
    const [D, tm, prog] = await Promise.all([cargar(env), clientesTM(env), programaTM(env)]);
    const citas = await citasDel(env, [ymdSV(Date.now()), ymdSV(Date.now() + DIA)]);
    const fiados = r2(D.fiados.filter(f => !f.borrado && saldo(f) > 0.001).reduce((s, f) => s + saldo(f), 0));
    const deHoy = vivas(D).filter(v => v.t >= hoy0()), delMes = vivas(D).filter(v => v.t >= inicioMes());
    const gasto = desde => r2(gVivos(D).filter(g => g.t >= desde).reduce((s, g) => s + (Number(g.monto) || 0), 0));
    return JSON.stringify({
      citas, cumple: cumplesEn(tm, 0).map(c => ({ nombre: c.nombre, tel: c.tel })),
      hoy: { vendido: r2(deHoy.reduce((s, v) => s + dinero(v), 0)), cobros: deHoy.length, gastado: gasto(hoy0()) },
      // para la meta del mes (ganancia = vendido − gastado) y el cierre del día
      mes: { vendido: r2(delMes.reduce((s, v) => s + dinero(v), 0)), gastado: gasto(inicioMes()) },
      toca: tocaCorte(D, tm).map(o => ({ nombre: o.n, tel: o.tel || "", dias: o.dv })),
      bajo: D.inv.filter(x => !x.borrado && (Number(x.stock) || 0) <= (Number(x.min) || 0)).map(x => ({ n: x.n, stock: Number(x.stock) || 0 })),
      fiados,
      // Tarjeta Meraki: los que ya llenaron su tarjeta y tienen el premio por canjear
      programa: prog,
      premios: tm.filter(c => (Number(c.sellos) || 0) >= prog.meta).map(c => ({ nombre: c.nombre || "", tel: c.telefono || "", sellos: Number(c.sellos) || 0 })),
    });
  }
  throw new Error("Herramienta desconocida: " + n);
}

// ---------- MCP (HTTP sin sesión)
// Herramientas que solo leen (para la dirección de solo lectura del bot de Telegram).
const LEER = new Set(HERR.filter(h => h.annotations && h.annotations.readOnlyHint).map(h => h.name));
async function rpc(env, m, soloLeer = false) {
  const ok = result => ({ jsonrpc: "2.0", id: m.id, result }), err = (code, message) => ({ jsonrpc: "2.0", id: m.id, error: { code, message } });
  if (m.id === undefined || m.id === null) return null; // notificación
  if (m.method === "initialize") return ok({ protocolVersion: (m.params && m.params.protocolVersion) || "2025-06-18", capabilities: { tools: {} }, serverInfo: { name: "Meraki Caja", version: "1.0.0" },
    instructions: "Caja de Meraki Barbershop (Apopa, El Salvador), la misma de la app Meraki CRM de Jose. Usá estas herramientas cuando Jose pida anotar un cobro, un gasto, un fiado, ver cuánto lleva, quién le debe, inventario o a quién le toca su corte. Para una venta de un solo («Saúl compró un gel»): buscar_cliente si hace falta, anotar_venta con productos y cliente, y después comprobante. Cuando Jose pida agregar un cliente a la Tarjeta Meraki, crear_tarjeta (con sus sellos de una vez); para ponerle sellos a uno que ya tiene, sumar_sellos. Montos en dólares. Respondé corto y en español salvadoreño." });
  if (m.method === "ping") return ok({});
  if (m.method === "tools/list") return ok({ tools: soloLeer ? HERR.filter(h => LEER.has(h.name)) : HERR });
  if (m.method === "tools/call") {
    if (soloLeer && !LEER.has(m.params && m.params.name)) return ok({ content: [{ type: "text", text: "Error: esta dirección solo puede leer." }], isError: true });
    try { const t = await llamar(env, m.params.name, m.params.arguments); return ok({ content: [{ type: "text", text: t }] }); }
    catch (e) { return ok({ content: [{ type: "text", text: "Error: " + e.message }], isError: true }); }
  }
  if (m.method === "resources/list") return ok({ resources: [] });
  if (m.method === "prompts/list") return ok({ prompts: [] });
  return err(-32601, "Método no soportado: " + m.method);
}
const json = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { "content-type": "application/json", "access-control-allow-origin": "*", "access-control-allow-headers": "content-type" } });
const hex = n => [...crypto.getRandomValues(new Uint8Array(n))].map(b => b.toString(16).padStart(2, "0")).join("");

export default {
  async fetch(req, env) {
    const u = new URL(req.url);
    if (req.method === "OPTIONS") return json({});
    ORIGEN = u.origin;
    if (u.pathname === "/") return json({ ok: true, servicio: "Meraki · conector de Claude" });
    // El comprobante de una venta, con enlace firmado (solo lo abre quien tiene el enlace)
    const mr = u.pathname.match(/^\/recibo\/([a-z0-9]{6,20})\/([a-f0-9]{32})\/?$/);
    if (mr && req.method === "GET") {
      const html = (cuerpo, s = 200) => new Response(cuerpo, { status: s, headers: { "content-type": "text/html; charset=utf-8", "x-robots-tag": "noindex", "referrer-policy": "no-referrer", "cache-control": "private, max-age=60" } });
      if (mr[2] !== await firmaRecibo(env, mr[1])) return html("<!doctype html><meta charset=utf-8><p>Este comprobante no existe.</p>", 404);
      let o = null; try { o = await leerDoc(env, "crm/v_" + mr[1]); } catch {}
      let v = null; try { v = o && JSON.parse(o.d); } catch {}
      if (!v) return html("<!doctype html><meta charset=utf-8><p>No pude abrir el comprobante. Probá otra vez en un rato.</p>", 503);
      if (v.borrado) return html("<!doctype html><meta charset=utf-8><p>Este comprobante fue anulado.</p>", 410);
      const D = v.folio ? null : await cargar(env).catch(() => null);
      return html(paginaRecibo(v, v.folio || (D ? folioDe(D, v) : v.id)));
    }
    // La Tarjeta Meraki de un cliente (enlace firmado; «muestra» enseña una de ejemplo sin datos de nadie)
    const mt = u.pathname.match(/^\/tarjeta\/([A-Za-z0-9_-]{4,64})\/([a-f0-9]{32})\/?$/);
    if ((mt || u.pathname === "/tarjeta/muestra") && req.method === "GET") {
      const html = (cuerpo, s = 200) => new Response(cuerpo, { status: s, headers: { "content-type": "text/html; charset=utf-8", "x-robots-tag": "noindex", "referrer-policy": "no-referrer", "cache-control": "private, max-age=60" } });
      if (!mt) return html(paginaTarjeta({ nombre: "Cliente", sellos: 5, id: "MUESTRA1", ultimaVisita: new Date().toISOString() }, await programaTM(env)));
      if (mt[2] !== await firmaTarjeta(env, mt[1])) return html("<!doctype html><meta charset=utf-8><p>Esta tarjeta no existe.</p>", 404);
      let c = null; try { c = await leerDoc(env, "clientes/" + mt[1]); } catch {}
      if (!c) return html("<!doctype html><meta charset=utf-8><p>No pude abrir tu tarjeta. Probá otra vez en un rato.</p>", 503);
      c.__id = mt[1];
      return html(paginaTarjeta(c, await programaTM(env)));
    }
    // La app Meraki CRM manda la sesión de Jose. Solo se acepta si es de verdad la cuenta de Jose.
    if (u.pathname === "/vincular" && req.method === "POST") {
      const b = await req.json().catch(() => ({})); if (!b.rt) return json({ error: "falta rt" }, 400);
      const r = await fetch("https://securetoken.googleapis.com/v1/token?key=" + FB_KEY, { method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" }, body: "grant_type=refresh_token&refresh_token=" + encodeURIComponent(b.rt) });
      const j = await r.json().catch(() => ({}));
      if (!r.ok || !j.id_token || emailDe(j.id_token).toLowerCase() !== ADMIN) return json({ error: "Sesión no válida" }, 403);
      await env.KV.put("rt", j.refresh_token || b.rt); await env.KV.delete("ficha");
      let tok = await env.KV.get("tok"); if (!tok || b.nueva) { tok = hex(24); await env.KV.put("tok", tok); }
      return json({ url: u.origin + "/mcp/" + tok });
    }
    // Con la dirección completa se pide (o cambia) la dirección de solo lectura, que nunca puede anotar ni borrar.
    const ml = u.pathname.match(/^\/mcp\/([a-f0-9]{48})\/lectura\/?$/);
    if (ml) {
      const tok = await env.KV.get("tok"); if (!tok || ml[1] !== tok) return json({ error: "no" }, 404);
      if (req.method !== "POST") return json({ error: "no" }, 405);
      const b = await req.json().catch(() => ({}));
      let tl = await env.KV.get("tok_lectura"); if (!tl || (b && b.nueva)) { tl = hex(24); await env.KV.put("tok_lectura", tl); }
      return json({ url: u.origin + "/lectura/" + tl });
    }
    // Con la dirección de solo lectura, el bot Meraki Control pide su dirección de gastos: solo puede anotar gastos (Jose dijo que sí, 23 dic)
    const mg = u.pathname.match(/^\/lectura\/([a-f0-9]{48})\/gastos\/?$/);
    if (mg) {
      const tl = await env.KV.get("tok_lectura"); if (!tl || mg[1] !== tl) return json({ error: "no" }, 404);
      if (req.method !== "POST") return json({ error: "no" }, 405);
      let tg = await env.KV.get("tok_gastos"); if (!tg) { tg = hex(24); await env.KV.put("tok_gastos", tg); }
      return json({ url: u.origin + "/gastos/" + tg });
    }
    const mgs = u.pathname.match(/^\/gastos\/([a-f0-9]{48})\/?$/);
    if (mgs) {
      const tg = await env.KV.get("tok_gastos"); if (!tg || mgs[1] !== tg) return json({ error: "no" }, 404);
      if (req.method !== "POST") return json({ error: "no" }, 405);
      const body = await req.json().catch(() => null);
      if (!body || Array.isArray(body) || body.method !== "tools/call" || !body.params || body.params.name !== "anotar_gasto")
        return json({ jsonrpc: "2.0", id: body && body.id, result: { content: [{ type: "text", text: "Error: esta dirección solo puede anotar gastos." }], isError: true } });
      const a = Object.assign({}, body.params.arguments || {}, { via: "telegram" });
      return json(await rpc(env, { jsonrpc: "2.0", id: body.id, method: "tools/call", params: { name: "anotar_gasto", arguments: a } }));
    }
    const m = u.pathname.match(/^\/(mcp|lectura)\/([a-f0-9]{48})\/?$/);
    if (m) {
      const soloLeer = m[1] === "lectura";
      const tok = await env.KV.get(soloLeer ? "tok_lectura" : "tok"); if (!tok || m[2] !== tok) return json({ error: "no" }, 404);
      if (req.method === "GET") return new Response("Method Not Allowed", { status: 405, headers: { allow: "POST" } });
      if (req.method === "DELETE") return new Response(null, { status: 204 });
      if (req.method !== "POST") return json({ error: "no" }, 405);
      const body = await req.json().catch(() => null); if (!body) return json({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "JSON inválido" } }, 400);
      if (Array.isArray(body)) { const out = (await Promise.all(body.map(x => rpc(env, x, soloLeer)))).filter(Boolean); return out.length ? json(out) : new Response(null, { status: 202 }); }
      const out = await rpc(env, body, soloLeer); return out ? json(out) : new Response(null, { status: 202 });
    }
    return json({ error: "no" }, 404);
  }
};
