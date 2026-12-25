/* Bitácora Trader · Tu equipo de IA
   - Analista del mercado: lee 3 temporalidades con Smart Money Concepts (smc.js) y Claude razona el plan.
   - Analista de noticias: Claude busca en internet lo que puede mover el precio hoy.
   - Guardián del riesgo: calcula stop, objetivo y cuánto meter según tus reglas (sin IA, pura cuenta).
   - Coach del diario: revisa tus operaciones y te dice en qué acertás y en qué fallás.
   La conexión con Binance es SOLO DE LECTURA: este archivo no tiene ninguna función para comprar,
   vender, cancelar ni retirar, y la app de Android además bloquea todo lo que no sea leer.
   Vos decidís y ejecutás cada operación en Binance. */
(function () {
  "use strict";
  const $ = id => document.getElementById(id);
  const esc = s => String(s ?? "").replace(/[&<>"]/g, ch => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[ch]));
  const B = () => window.Bitacora;
  const CFG = "bitacora-equipo-v1";
  let C;
  try { C = JSON.parse(localStorage.getItem(CFG)) || {}; } catch (e) { C = {}; }
  C = Object.assign({ claude: "", modelo: "claude-opus-5-5", twelve: "", bnKey: "", bnSec: "", bnModo: "real", bnRevisada: false, historial: [] }, C);
  const guardar = () => { try { localStorage.setItem(CFG, JSON.stringify(C)); } catch (e) { } };

  /* ================= conexión (en la app de Android pasa por el teléfono; en el navegador, fetch) ================= */
  const APP = !!(window.Android && window.Android.http);
  const esperando = {};
  window.__http = (id, estado, texto) => { const p = esperando[id]; if (!p) return; delete esperando[id]; p({ estado, texto }); };
  const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
  function http(metodo, url, { headers = {}, body = "" } = {}) {
    const fin = r => { let j = null; try { j = JSON.parse(r.texto); } catch (e) { } return { estado: r.estado, json: j, texto: r.texto }; };
    if (APP) return new Promise(ok => { const id = uid(); esperando[id] = ok; window.Android.http(id, metodo, url, JSON.stringify(headers), typeof body === "string" ? body : JSON.stringify(body), "json"); }).then(fin);
    const op = { method: metodo, headers: Object.assign({}, headers) };
    if (body) op.body = typeof body === "string" ? body : JSON.stringify(body);
    return fetch(url, op).then(async r => fin({ estado: r.status, texto: await r.text() }))
      .catch(e => ({ estado: 0, json: null, texto: String(e) }));
  }
  const leer = url => http("GET", url);

  /* ================= datos del mercado ================= */
  const MERCADOS = {
    cripto: { nombre: "Cripto Spot", fuente: "binance", ej: "BTCUSDT", lista: ["BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "DOGEUSDT", "ADAUSDT", "AVAXUSDT", "LINKUSDT", "TONUSDT", "TRXUSDT", "DOTUSDT", "LTCUSDT", "SUIUSDT", "PEPEUSDT"] },
    futuros: { nombre: "Cripto Futuros", fuente: "binance-fut", ej: "BTCUSDT", lista: ["BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "DOGEUSDT", "ADAUSDT", "AVAXUSDT", "LINKUSDT", "TONUSDT", "TRXUSDT", "DOTUSDT", "LTCUSDT", "SUIUSDT", "1000PEPEUSDT"] },
    forex: { nombre: "Forex", fuente: "twelve", ej: "EUR/USD", lista: ["EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD", "USD/CAD", "NZD/USD", "EUR/GBP", "EUR/JPY", "GBP/JPY", "USD/MXN"] },
    metales: { nombre: "Oro y plata", fuente: "twelve", ej: "XAU/USD", lista: ["XAU/USD", "XAG/USD"] },
    acciones: { nombre: "Acciones y ETF", fuente: "twelve", ej: "AAPL", lista: ["AAPL", "TSLA", "NVDA", "MSFT", "AMZN", "META", "GOOGL", "AMD", "SPY", "QQQ"] }
  };
  const ESTILOS = {
    scalping: { nombre: "Scalping", tfs: ["15m", "5m", "1m"], dura: "minutos", guia: "Scalping: operaciones de minutos. El 15m da el contexto, el 5m la estructura y el 1m el gatillo de entrada. Objetivos cortos, stop ajustado, salir rápido. Evitá horas de poco volumen." },
    intradia: { nombre: "Intradía", tfs: ["4h", "1h", "15m"], dura: "horas", guia: "Intradía: operaciones de horas que se cierran el mismo día. El 4h da la dirección, el 1h la zona y el 15m la entrada." },
    swing: { nombre: "Swing", tfs: ["1w", "1d", "4h"], dura: "días", guia: "Swing: operaciones de varios días. El semanal da la tendencia grande, el diario la zona y el 4h la entrada. Stops más amplios, menos operaciones." }
  };
  const TF_NOMBRE = { "1m": "1 min", "5m": "5 min", "15m": "15 min", "1h": "1 hora", "4h": "4 horas", "1d": "diario", "1w": "semanal" };
  const TF_TWELVE = { "1m": "1min", "5m": "5min", "15m": "15min", "1h": "1h", "4h": "4h", "1d": "1day", "1w": "1week" };

  function simbolo(mercado, s) {
    s = String(s || "").trim().toUpperCase().replace(/\s+/g, "");
    if (mercado === "cripto" || mercado === "futuros") return s.replace(/[\/\-_]/g, "");
    if ((mercado === "forex" || mercado === "metales") && /^[A-Z]{6}$/.test(s)) return s.slice(0, 3) + "/" + s.slice(3);
    return s;
  }

  async function velas(mercado, sym, tf) {
    const fuente = MERCADOS[mercado].fuente;
    if (fuente === "binance" || fuente === "binance-fut") {
      const urls = fuente === "binance-fut"
        ? ["https://fapi.binance.com/fapi/v1/klines?symbol=" + sym + "&interval=" + tf + "&limit=300"]
        : ["https://data-api.binance.vision/api/v3/klines?symbol=" + sym + "&interval=" + tf + "&limit=300",
          "https://api.binance.com/api/v3/klines?symbol=" + sym + "&interval=" + tf + "&limit=300"];
      let ultimo = "";
      for (const u of urls) {
        const r = await leer(u);
        if (r.estado === 200 && Array.isArray(r.json)) return r.json.map(k => ({ t: k[0], o: +k[1], h: +k[2], l: +k[3], c: +k[4], v: +k[5] }));
        ultimo = (r.json && r.json.msg) || ("error " + r.estado);
      }
      throw new Error("Binance no devolvió velas de " + sym + " (" + ultimo + "). Revisá que el par exista, por ejemplo BTCUSDT.");
    }
    if (!C.twelve) throw new Error("Para " + MERCADOS[mercado].nombre + " falta tu clave gratis de Twelve Data. Ponela en Ajustes.");
    const r = await leer("https://api.twelvedata.com/time_series?symbol=" + encodeURIComponent(sym) + "&interval=" + TF_TWELVE[tf] + "&outputsize=300&apikey=" + encodeURIComponent(C.twelve));
    if (r.estado !== 200 || !r.json || r.json.status === "error" || !Array.isArray(r.json.values))
      throw new Error("Twelve Data no devolvió " + sym + ": " + ((r.json && r.json.message) || ("error " + r.estado)));
    return r.json.values.slice().reverse().map(x => ({ t: Date.parse(x.datetime), o: +x.open, h: +x.high, l: +x.low, c: +x.close, v: +(x.volume || 0) }));
  }

  /* ================= Binance, solo lectura ================= */
  const BN = {
    real: { spot: "https://api.binance.com", fut: "https://fapi.binance.com" },
    demo: { spot: "https://demo-api.binance.com", fut: "https://demo-fapi.binance.com" }
  };
  async function hmac(secreto, texto) {
    const k = await crypto.subtle.importKey("raw", new TextEncoder().encode(secreto), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    const s = await crypto.subtle.sign("HMAC", k, new TextEncoder().encode(texto));
    return [...new Uint8Array(s)].map(b => b.toString(16).padStart(2, "0")).join("");
  }
  const desfase = {};
  async function horaBinance(base, cual) {
    if (desfase[base] !== undefined) return Date.now() + desfase[base];
    const r = await leer(base + (cual === "fut" ? "/fapi/v1/time" : "/api/v3/time"));
    desfase[base] = r.json && r.json.serverTime ? r.json.serverTime - Date.now() : 0;
    return Date.now() + desfase[base];
  }
  /* Única forma de hablar con tu cuenta: una consulta GET firmada. No existe función para mandar órdenes. */
  async function consultarCuenta(cual, ruta, params = {}, base) {
    if (!C.bnKey || !C.bnSec) throw new Error("Primero conectá tu clave de Binance de solo lectura en Ajustes.");
    base = base || BN[C.bnModo][cual];
    const q = new URLSearchParams(Object.assign({}, params, { recvWindow: 10000, timestamp: await horaBinance(base, cual) })).toString();
    const firma = await hmac(C.bnSec, q);
    const r = await http("GET", base + ruta + "?" + q + "&signature=" + firma, { headers: { "X-MBX-APIKEY": C.bnKey } });
    if (r.estado === 0 && !APP) throw new Error("El navegador bloqueó la conexión con tu cuenta de Binance. Usá la app de Android (Bitácora Trader en Obtainium).");
    if (r.estado !== 200) throw new Error("Binance dijo: " + ((r.json && r.json.msg) || ("error " + r.estado)));
    return r.json;
  }
  window.__bitacoraHmac = hmac; // para las pruebas

  /* Revisa con Binance qué permisos tiene la clave. Si puede operar o retirar, no se guarda. */
  async function revisarPermisos() {
    if (C.bnModo === "demo") {
      await consultarCuenta("spot", "/api/v3/account", { omitZeroBalances: "true" });
      return { ok: true, nota: "Conectada a tu cuenta demo de Binance." };
    }
    const p = await consultarCuenta("spot", "/sapi/v1/account/apiRestrictions", {}, BN.real.spot);
    const peligrosos = Object.keys(p).filter(k => /^(enable|permits)/.test(k) && !/^enable(Reading|FixReadOnly)$/.test(k) && p[k] === true);
    if (peligrosos.length) return { ok: false, nota: "Esta clave puede hacer más que leer (" + peligrosos.join(", ") + "). Por seguridad no la guardé. En Binance borrala y creá una nueva dejando marcado solo «Habilitar lectura»." };
    if (!p.enableReading) return { ok: false, nota: "Esta clave no tiene permiso de lectura. En Binance activale «Habilitar lectura»." };
    return { ok: true, nota: "Clave revisada: solo puede leer. No puede operar ni retirar." };
  }

  /* ================= Claude (SDK oficial de Anthropic) ================= */
  let Anthropic = null;
  async function sdk() {
    if (!Anthropic) Anthropic = window.__AnthropicSDK || (await import("https://esm.sh/@anthropic-ai/sdk@1.23.0")).default;
    return Anthropic;
  }
  /* En la app de Android, las llamadas del SDK salen por el teléfono con el mismo puente. */
  async function fetchPuente(url, init = {}) {
    let h = init.headers || {};
    if (typeof Headers !== "undefined" && h instanceof Headers) { const o = {}; h.forEach((v, k) => o[k] = v); h = o; }
    else if (Array.isArray(h)) h = Object.fromEntries(h);
    const r = await new Promise(ok => { const id = uid(); esperando[id] = ok; window.Android.http(id, init.method || "GET", String(url), JSON.stringify(h), typeof init.body === "string" ? init.body : "", "json"); });
    if (!r.estado) throw new TypeError("Sin conexión con Claude");
    return new Response(r.texto, { status: r.estado, headers: { "content-type": "application/json" } });
  }
  async function cliente() {
    if (!C.claude) throw new Error("Falta tu clave de Claude. Ponela en Ajustes › Tu equipo de IA.");
    const A = await sdk();
    const op = { apiKey: C.claude, dangerouslyAllowBrowser: true, maxRetries: 2, timeout: 300000 };
    if (APP) op.fetch = fetchPuente;
    return new A(op);
  }
  function errorClaude(e) {
    const A = Anthropic;
    if (A && e instanceof A.AuthenticationError) return "Tu clave de Claude no sirve. Revisala en Ajustes.";
    if (A && e instanceof A.PermissionDeniedError) return "Tu clave de Claude no tiene permiso para este modelo.";
    if (A && e instanceof A.RateLimitError) return "Claude está recibiendo muchas consultas. Esperá un minuto y probá de nuevo.";
    if (A && e instanceof A.BadRequestError) return /credit|balance/i.test(e.message) ? "Tu cuenta de Claude se quedó sin saldo. Recargala en la consola de Anthropic." : "Claude no aceptó la consulta: " + e.message;
    if (A && e instanceof A.APIConnectionError) return "No hay conexión con Claude. Revisá tu internet.";
    if (A && e instanceof A.APIError) return "Claude tuvo un problema (" + e.status + "). Probá de nuevo.";
    return e && e.message ? e.message : String(e);
  }
  async function claude({ system, mensajes, esfuerzo, tools, esquema, max = 16000 }) {
    const cl = await cliente();
    const p = { model: C.modelo, max_tokens: max, system, messages: mensajes };
    const oc = {};
    if (esfuerzo) oc.effort = esfuerzo;
    if (esquema) oc.format = { type: "json_schema", schema: esquema };
    if (Object.keys(oc).length) p.output_config = oc;
    if (tools) p.tools = tools;
    if (/opus|sonnet/.test(C.modelo)) { p.betas = ["server-side-fallback-2026-07-01"]; p.fallbacks = "default"; }
    let r = await cl.beta.messages.create(p);
    let vueltas = 0, hist = mensajes;
    while (r.stop_reason === "pause_turn" && vueltas < 3) {
      hist = hist.concat([{ role: "assistant", content: r.content }]);
      r = await cl.beta.messages.create(Object.assign({}, p, { messages: hist }));
      vueltas++;
    }
    if (r.stop_reason === "refusal") throw new Error("Claude no quiso responder esta consulta. Probá otra vez o con otro activo.");
    if (r.stop_reason === "max_tokens") throw new Error("La respuesta salió demasiado larga y se cortó. Probá de nuevo.");
    const texto = r.content.filter(b => b.type === "text").map(b => b.text).join("").trim();
    return { texto, r };
  }

  /* ================= el equipo ================= */
  const SISTEMA_ANALISTA = `Sos el analista principal del equipo de trading de Jose, un barbero de El Salvador que está aprendiendo a operar y practica en Binance. Le hablás como un amigo que sabe: español salvadoreño con voseo, claro, sin palabras rebuscadas, y le explicás los términos cuando los usás.

Analizás con Smart Money Concepts y velas japonesas, que es lo que él estudia: estructura del mercado (BOS y CHoCH), oferta y demanda, order blocks, fair value gaps (FVG), liquidez (máximos y mínimos iguales, barridas), premium y descuento, y patrones de velas. También mirás las EMA, el RSI, el ATR y el volumen como apoyo.

Recibís un resumen calculado por código de tres temporalidades (mayor, media y menor), el precio actual, un resumen de noticias y sus reglas de riesgo. Reglas que nunca rompés:
1. Usá solo precios que aparecen en los datos o que salen claramente de ellos. No inventés niveles.
2. Solo proponé entrar si la temporalidad mayor y la media apuntan al mismo lado, hay una zona clara (order block, FVG o demanda/oferta) y la ganancia al primer objetivo es al menos 2 veces el riesgo. Si no, la decisión es "esperar" y le decís qué tendría que pasar para que sí haya entrada. Esperar también es una buena decisión.
3. El stop va detrás de lo que invalida la idea (más allá del order block o del giro), con un margen de 0.2 a 0.5 ATR de la temporalidad de entrada para que no lo saque el ruido.
4. Si hay una noticia de impacto alto en las próximas horas, decilo claro y casi siempre recomendá esperar a que pase.
5. En Spot no existe el short: si el broker es Binance, el mercado es Cripto Spot y la idea es bajista, la decisión es "esperar" y le explicás que esa idea sería solo para Futuros.
6. Es análisis, no garantía. Nunca prometás ganancias ni digás que algo es seguro.
7. Jose ejecuta cada operación él mismo. Vos nunca operás.
Cuando la decisión es "esperar", poné null en entrada, stop y objetivos.`;

  const ESQUEMA = {
    type: "object", additionalProperties: false,
    required: ["decision", "sesgo", "confianza", "resumen", "por_temporalidad", "plan", "que_esperar", "alertas_precio", "riesgos", "explicacion_simple"],
    properties: {
      decision: { type: "string", enum: ["entrar_long", "entrar_short", "esperar"] },
      sesgo: { type: "string", enum: ["alcista", "bajista", "lateral"] },
      confianza: { type: "integer", description: "De 1 (muy dudoso) a 5 (muy claro)" },
      resumen: { type: "string", description: "Dos o tres frases con la idea principal" },
      por_temporalidad: { type: "array", items: { type: "object", additionalProperties: false, required: ["tf", "lectura"], properties: { tf: { type: "string" }, lectura: { type: "string" } } } },
      plan: {
        type: "object", additionalProperties: false,
        required: ["tipo_entrada", "entrada", "stop", "tp1", "tp2", "zona", "confluencias", "invalida_si"],
        properties: {
          tipo_entrada: { type: "string", enum: ["orden_limite_en_zona", "a_mercado", "esperar_confirmacion", "ninguna"] },
          entrada: { type: ["number", "null"] }, stop: { type: ["number", "null"] },
          tp1: { type: ["number", "null"] }, tp2: { type: ["number", "null"] },
          zona: { type: "string", description: "La zona donde se entra y por qué" },
          confluencias: { type: "array", items: { type: "string" } },
          invalida_si: { type: "string" }
        }
      },
      que_esperar: { type: "string", description: "Qué tendría que pasar para entrar, o cómo manejar la operación si ya se entra" },
      alertas_precio: { type: "array", items: { type: "object", additionalProperties: false, required: ["precio", "motivo"], properties: { precio: { type: "number" }, motivo: { type: "string" } } } },
      riesgos: { type: "array", items: { type: "string" } },
      explicacion_simple: { type: "string", description: "La idea explicada como a alguien que está aprendiendo, en 3 o 4 frases" }
    }
  };

  async function analistaNoticias(mercado, sym, estilo) {
    const hoy = new Date().toLocaleString("es-SV", { timeZone: "America/El_Salvador", dateStyle: "full", timeStyle: "short" });
    const { texto } = await claude({
      system: "Sos el analista de noticias del equipo de trading de Jose (El Salvador, hora UTC-6). Buscás en internet y resumís en español salvadoreño con voseo, corto y claro. Solo reportás lo que encontrás en fuentes; si no encontrás nada importante, lo decís.",
      mensajes: [{
        role: "user", content: `Hoy es ${hoy}. Activo: ${sym} (${MERCADOS[mercado].nombre}). Estilo: ${ESTILOS[estilo].nombre}, operaciones de ${ESTILOS[estilo].dura}.
Buscá las noticias de las últimas 24 horas que pueden mover este activo y los eventos del calendario económico de hoy y los próximos ${estilo === "swing" ? "7 días" : "2 días"} (Fed, inflación CPI, empleo NFP, decisiones de tasas, resultados de empresas, noticias de cripto y regulación, según aplique).
Respondé exactamente con este formato:
IMPACTO: alto, medio o bajo (para operar ${sym} ahora)
- una viñeta por noticia o evento, con hora de El Salvador si tiene (máximo 5)
EVITAR: cuándo no conviene operar, o "nada en especial"`
      }],
      esfuerzo: "low",
      tools: [{ type: "web_search_20260318", name: "web_search", max_uses: 4 }],
      max: 8000
    });
    const imp = (texto.match(/IMPACTO:\s*(alto|medio|bajo)/i) || [])[1];
    return { texto, impacto: imp ? imp.toLowerCase() : "desconocido" };
  }

  async function analistaMercado(contexto) {
    const { texto } = await claude({
      system: SISTEMA_ANALISTA,
      mensajes: [{ role: "user", content: "Datos para analizar:\n" + JSON.stringify(contexto) }],
      esfuerzo: "high",
      esquema: ESQUEMA
    });
    try { return JSON.parse(texto); }
    catch (e) { throw new Error("El analista respondió en un formato raro. Probá de nuevo."); }
  }

  /* ================= pantalla del equipo ================= */
  let mercado = "cripto", estilo = "intradia", ultimo = null;
  function segUI(id, cb) {
    $(id).querySelectorAll("button").forEach(b => b.addEventListener("click", () => {
      $(id).querySelectorAll("button").forEach(x => x.classList.toggle("on", x === b)); cb(b.dataset.v);
    }));
  }
  function ponerLista() {
    const m = MERCADOS[mercado];
    $("e-elige").innerHTML = m.lista.map(s => '<option value="' + esc(s) + '">' + esc(s) + '</option>').join("") + '<option value="otro">Otro: escribirlo yo</option>';
    $("e-elige").value = m.lista[0]; $("e-otro").classList.add("hide"); $("e-sym").value = ""; $("e-sym").placeholder = m.ej;
    $("e-fuente").textContent = m.fuente === "twelve" ? "Datos de Twelve Data (necesita tu clave gratis en Ajustes). Forex y acciones cierran el fin de semana: ese día solo se ven las últimas velas del viernes." : "Datos públicos de Binance. No necesita otra clave.";
    $("e-spot-trades").classList.toggle("hide", mercado !== "cripto");
  }
  const activo = () => $("e-elige").value === "otro" ? $("e-sym").value : $("e-elige").value;
  /* Al cambiar mercado, estilo o activo se borra el resultado y cualquier error viejo. */
  let corrida = 0;
  function limpiar() { corrida++; $("e-go").disabled = false; $("e-msg").innerHTML = ""; $("e-res").innerHTML = ""; $("e-pasos").innerHTML = ""; $("e-pasos").classList.add("hide"); }
  function ponerEstilo() { const s = ESTILOS[estilo]; $("e-tfs").textContent = "Revisa " + s.tfs.map(t => TF_NOMBRE[t]).join(", ") + ". Operaciones de " + s.dura + "."; }

  const PASOS = [["mercado", "Analista del mercado", "lee los 3 gráficos"], ["noticias", "Analista de noticias", "busca lo que puede mover el precio"], ["plan", "Analista principal", "arma el plan"], ["riesgo", "Guardián del riesgo", "calcula cuánto meter"]];
  function pasos(estado) {
    $("e-pasos").innerHTML = PASOS.map(([k, n, d]) => {
      const s = estado[k] || "espera";
      const icono = s === "listo" ? "✓" : s === "error" ? "✕" : s === "trabajando" ? '<span class="girando"></span>' : "·";
      return '<div class="paso ' + s + '"><span class="ic">' + icono + '</span><div><b>' + n + '</b><div class="muted">' + d + '</div></div></div>';
    }).join("");
  }

  async function analizar() {
    const sym = simbolo(mercado, activo());
    if (!sym) { $("e-otro").classList.remove("hide"); $("e-sym").focus(); return; }
    const mia = ++corrida;
    $("e-go").disabled = true; $("e-res").innerHTML = ""; $("e-msg").textContent = "";
    const est = { mercado: "trabajando", noticias: "trabajando" };
    const verPasos = () => { if (mia === corrida) pasos(est); };
    verPasos(); $("e-pasos").classList.remove("hide");
    try {
      if (!C.claude) throw new Error("Falta tu clave de Claude. Ponela en Ajustes › Tu equipo de IA.");
      const tfs = ESTILOS[estilo].tfs;
      const pNoticias = analistaNoticias(mercado, sym, estilo).then(n => { est.noticias = "listo"; verPasos(); return n; })
        .catch(e => { est.noticias = "error"; verPasos(); return { texto: "No se pudieron revisar las noticias: " + errorClaude(e), impacto: "desconocido" }; });
      const series = [];
      for (const tf of tfs) series.push(await velas(mercado, sym, tf));
      const lecturas = series.map((v, i) => Object.assign({ temporalidad: TF_NOMBRE[tfs[i]] }, SMC.leer(v, { n: i === 0 ? 2 : 3 })));
      const malas = lecturas.find(x => x.error); if (malas) throw new Error(malas.error);
      est.mercado = "listo"; verPasos();
      const noticias = await pNoticias;
      est.plan = "trabajando"; verPasos();
      const s = B().S.settings, dia = B().dayState(), capital = s.broker === "capital";
      const precio = lecturas[2].precio;
      const contexto = {
        activo: sym, mercado: MERCADOS[mercado].nombre,
        broker: capital ? "Capital.com (CFD con apalancamiento: ahí se puede comprar o vender en todos los mercados, también cripto)" : "Binance",
        estilo: ESTILOS[estilo].guia, precio_actual: precio,
        hora_el_salvador: new Date().toLocaleString("es-SV", { timeZone: "America/El_Salvador" }),
        temporalidad_mayor: lecturas[0], temporalidad_media: lecturas[1], temporalidad_entrada: lecturas[2],
        noticias: noticias.texto,
        reglas_de_jose: { capital_usdt: s.cap, riesgo_por_operacion_pct: s.risk, apalancamiento_maximo: s.maxlev, perdidas_hoy: dia.losses, limite_perdidas_dia: s.maxloss },
        nota: "Los niveles vienen de un cálculo automático: order_blocks y fvg ordenados del más reciente al más viejo; hace_velas cuenta velas de esa temporalidad. ultimas_velas = [apertura, máximo, mínimo, cierre]."
      };
      const a = await analistaMercado(contexto);
      if (mia !== corrida) return;
      est.plan = "listo"; est.riesgo = "trabajando"; verPasos();
      const g = a.decision === "esperar" ? null : SMC.riesgo({ capital: s.cap, riesgoPct: s.risk, entrada: a.plan.entrada, stop: a.plan.stop, tp1: a.plan.tp1, tp2: a.plan.tp2, maxLev: mercado === "futuros" ? s.maxlev : 1, comisionPct: s.fee, futuros: mercado === "futuros", soloLargo: mercado === "cripto" && !capital, atrv: lecturas[2].atr });
      let tk = null;
      if (g && capital) tk = await ticketCapital(mercado, sym, a, s);
      else if (g && (mercado === "cripto" || mercado === "futuros")) tk = await ticket(mercado, sym, a, s);
      est.riesgo = "listo"; verPasos();
      ultimo = { fecha: new Date().toISOString(), sym, mercado, estilo, precio, atr: lecturas[2].atr, a, g, tk, noticias, dia };
      C.ultimoAnalisis = ultimo;
      C.historial = [{ fecha: ultimo.fecha, sym, mercado, estilo, decision: a.decision, resumen: a.resumen, entrada: a.plan.entrada, stop: a.plan.stop, tp1: a.plan.tp1, precio }].concat(C.historial || []).slice(0, 15);
      guardar();
      pintar(ultimo); pintarHistorial();
      setTimeout(() => $("e-pasos").classList.add("hide"), 900);
    } catch (e) {
      if (mia !== corrida) return;
      Object.keys(est).forEach(k => { if (est[k] === "trabajando") est[k] = "error"; }); verPasos();
      $("e-msg").innerHTML = '<div class="alert bad">' + esc(errorClaude(e)) + '</div>';
    } finally { if (mia === corrida) $("e-go").disabled = false; }
  }

  const usd = x => (x === null || x === undefined || !isFinite(x)) ? "—" : Number(x).toLocaleString("es-SV", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const f = (x, d) => (x === null || x === undefined || !isFinite(x)) ? "—" : Number(x).toLocaleString("es-SV", { maximumFractionDigits: d === undefined ? SMC.decimales(x) : d });
  function pintar(u, sinMover) {
    const { a, g, noticias, dia } = u;
    const titulo = a.decision === "entrar_long" ? "Entrada en LONG (compra)" : a.decision === "entrar_short" ? "Entrada en SHORT (venta)" : "Mejor esperar";
    let luz = a.decision === "esperar" ? "y" : "g";
    const bloqueos = [];
    if (dia.blocked) bloqueos.push("Hoy ya llegaste a tu límite de pérdidas. Aunque el plan se vea bien, hoy no se opera.");
    if (noticias.impacto === "alto") bloqueos.push("Hay noticias de impacto alto. Mirá la parte de noticias antes de entrar.");
    if (g && !g.ok) bloqueos.push("El guardián del riesgo no aprueba esta entrada. Mirá por qué abajo.");
    if (a.decision !== "esperar" && (dia.blocked || (g && !g.ok))) luz = "r";
    const copiar = u.tk ? (() => "") : copiarBtn;
    const puntos = "●".repeat(Math.max(1, Math.min(5, a.confianza))) + "○".repeat(5 - Math.max(1, Math.min(5, a.confianza)));
    let h = '<div class="light ' + luz + '"><div class="dot"></div><div><b>' + titulo + '</b><span>' + esc(u.sym) + ' · ' + esc(ESTILOS[u.estilo].nombre) + ' · confianza <span class="num" title="' + a.confianza + ' de 5">' + puntos + '</span></span></div></div>';
    if (bloqueos.length) h += '<div class="alert ' + (luz === "r" ? "bad" : "warn") + '" style="margin-top:10px">' + bloqueos.map(esc).join("<br>") + '</div>';
    h += '<p class="muted" id="e-edad" style="margin:8px 0 0"></p>';
    h += '<h2>La idea</h2><div class="card stack"><p style="margin:0">' + esc(a.resumen) + '</p><p class="muted" style="margin:0">' + esc(a.explicacion_simple) + '</p></div>';
    if (a.decision !== "esperar") {
      h += '<h2>El plan</h2><div class="card stack"><dl class="out">' +
        '<dt>Cómo entrar</dt><dd>' + ({ orden_limite_en_zona: "Orden límite en la zona", a_mercado: "A precio de mercado", esperar_confirmacion: "Esperar confirmación", ninguna: "—" }[a.plan.tipo_entrada] || "—") + '</dd>' +
        '<dt>Entrada</dt><dd class="big">' + f(a.plan.entrada) + copiar(a.plan.entrada) + '</dd><dt>Stop loss</dt><dd class="neg">' + f(a.plan.stop) + copiar(a.plan.stop) + '</dd>' +
        '<dt>Objetivo 1</dt><dd class="pos">' + f(a.plan.tp1) + copiar(a.plan.tp1) + (g && g.rr1 ? ' <span class="muted">(1:' + f(g.rr1, 1) + ')</span>' : '') + '</dd>' +
        '<dt>Objetivo 2</dt><dd class="pos">' + f(a.plan.tp2) + copiar(a.plan.tp2) + (g && g.rr2 ? ' <span class="muted">(1:' + f(g.rr2, 1) + ')</span>' : '') + '</dd></dl>' +
        (!u.tk && B().S.settings.broker !== "capital" && (u.mercado === "cripto" || u.mercado === "futuros") ? '<button class="btn primary" type="button" data-binance="1">Abrir ' + esc(u.sym) + ' en Binance ' + (u.mercado === "futuros" ? "Futuros" : "Spot") + (C.bnModo === "demo" ? " (demo)" : "") + '</button><p class="muted" style="margin:0">Tocá «copiar» en cada precio y pegalo en Binance. La orden la ponés vos allá.</p>' : '') +
        '<p class="muted" style="margin:0"><b>Zona:</b> ' + esc(a.plan.zona) + '</p>' +
        (a.plan.confluencias.length ? '<ul class="lista">' + a.plan.confluencias.map(x => '<li>' + esc(x) + '</li>').join("") + '</ul>' : '') +
        '<p class="muted" style="margin:0"><b>La idea se cae si:</b> ' + esc(a.plan.invalida_si) + '</p></div>';
      if (u.tk) h += u.tk.capital ? pintarTicketCapital(u) : pintarTicket(u);
      if (g && !u.tk) {
        h += '<h2>Guardián del riesgo</h2><div class="card stack"><dl class="out">' +
          '<dt>Lo máximo que perdés si toca el stop</dt><dd class="big">' + usd(g.arriesgar) + ' USDT</dd>' +
          '<dt>Tamaño de la posición</dt><dd>' + usd(g.tamano) + ' USDT</dd>' +
          '<dt>Cantidad</dt><dd>' + f(g.cantidad, 6) + '</dd>' +
          (u.mercado === "futuros" ? '<dt>Apalancamiento</dt><dd>' + g.lev + 'x</dd><dt>Margen a usar</dt><dd>' + usd(g.margen) + ' USDT</dd>' : '') +
          '<dt>Distancia al stop</dt><dd>' + f(g.distPct, 2) + ' %</dd></dl>' +
          (g.avisos.length ? g.avisos.map(x => '<div class="alert warn">' + esc(x) + '</div>').join("") : '<div class="alert good">El riesgo cuadra con tus reglas.</div>') +
          (u.mercado === "forex" || u.mercado === "metales" || u.mercado === "acciones" ? '<p class="muted" style="margin:0">En ' + esc(MERCADOS[u.mercado].nombre) + ' el tamaño cambia según tu broker (lotes o acciones). Usá el monto en USDT como guía.</p>' : '') +
          '</div>';
      }
    }
    h += '<h2>' + (a.decision === "esperar" ? "Qué tendría que pasar para entrar" : "Cómo manejarla") + '</h2><div class="card"><p style="margin:0">' + esc(a.que_esperar) + '</p></div>';
    h += '<h2>Cada temporalidad</h2><div class="card">' + a.por_temporalidad.map(t => '<div class="ind"><span class="tag">' + esc(t.tf) + '</span><p>' + esc(t.lectura) + '</p></div>').join("") + '</div>';
    if (a.alertas_precio.length) h += '<h2>Precios para poner alerta en Binance</h2><div class="card"><dl class="out">' + a.alertas_precio.map(x => '<dt>' + esc(x.motivo) + '</dt><dd>' + f(x.precio) + '</dd>').join("") + '</dl></div>';
    h += '<h2>Noticias · impacto ' + esc(noticias.impacto) + '</h2><div class="card"><div class="texto-ia">' + esc(noticias.texto) + '</div></div>';
    if (a.riesgos.length) h += '<h2>Lo que puede salir mal</h2><div class="card"><ul class="lista">' + a.riesgos.map(x => '<li>' + esc(x) + '</li>').join("") + '</ul></div>';
    h += '<div style="height:12px"></div><div class="row">' +
      (a.decision !== "esperar" ? '<button class="btn primary" id="e-calc">Pasar a la calculadora</button><button class="btn" id="e-anotar">Ya entré: anotar en el diario</button>' : '') +
      '<button class="btn" id="e-otra">Analizar de nuevo</button></div>' +
      '<p class="muted">Esto es un análisis, no una garantía. El mercado puede hacer lo contrario. Vos decidís y ejecutás cada operación en ' + (u.tk && u.tk.capital ? "Capital.com" : "Binance") + '.</p>';
    $("e-res").innerHTML = h;
    edad(); dibujarVivo();
    activarCopiar($("e-res"));
    if ($("e-capmin-ok")) $("e-capmin-ok").onclick = async () => {
      const v = +String($("e-capmin").value).replace(",", "."), nom = u.tk.nombre;
      C.capMin = C.capMin || {}; if (v > 0) C.capMin[nom] = v; else delete C.capMin[nom];
      const S0 = B().S; S0.settings.capMin = Object.assign({}, S0.settings.capMin || {}); if (v > 0) S0.settings.capMin[nom] = v; else delete S0.settings.capMin[nom]; B().save();
      $("e-capmin-ok").disabled = true;
      u.tk = await ticketCapital(u.mercado, u.sym, a, B().S.settings, u.tk.conv);
      C.ultimoAnalisis = u; guardar(); pintar(u, true);
    };
    const aCap = !!(u.tk && u.tk.capital);
    if ($("e-calc")) $("e-calc").onclick = () => B().aCalculadora({ activo: aCap ? u.tk.nombre : null, mkt: aCap ? "cap" : u.mercado === "cripto" ? "spot" : "fut", side: u.a.decision === "entrar_short" ? "short" : "long", entry: a.plan.entrada, stop: a.plan.stop, tp: a.plan.tp1, lev: g ? g.lev : 1 });
    if ($("e-anotar")) $("e-anotar").onclick = () => {
      const d = new Date(), hoy = d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
      const k = u.tk && u.tk.capital && u.tk.unidades > 0 ? u.tk : null;
      B().addTrade({ date: hoy, pair: k ? k.nombre : (u.sym.includes("/") ? u.sym : u.sym.replace(/(USDT|USDC|FDUSD|BTC|ETH)$/, "/$1")), mkt: k ? "fut" : (u.mercado === "cripto" ? "spot" : "fut"), side: a.decision === "entrar_short" ? "short" : "long", amt: k ? +k.margen.toFixed(2) : (g ? +g.margen.toFixed(2) : 0), lev: k ? k.lev : (g ? g.lev : 1), entry: a.plan.entrada, stop: a.plan.stop, pat: "", why: "Plan del equipo (" + ESTILOS[u.estilo].nombre + "): " + a.resumen + (k ? " · " + k.unidades + " unidades en Capital.com" : ""), mood: "Tranquilo", rules: "si", pnl: null, broker: u.tk && u.tk.capital ? "capital" : "binance", cuenta: u.tk && u.tk.capital ? u.tk.cuenta : (B().S.settings.cuenta || "demo") });
      $("e-anotar").textContent = "Anotada ✓ (ajustala en Diario)"; $("e-anotar").disabled = true;
    };
    $("e-otra").onclick = analizar;
    if (!sinMover) $("e-res").scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function pintarHistorial() {
    const L = C.historial || [];
    $("e-hist").innerHTML = L.length ? L.map(x => {
      const d = new Date(x.fecha);
      const dec = x.decision === "entrar_long" ? '<span class="pill long">Long</span>' : x.decision === "entrar_short" ? '<span class="pill short">Short</span>' : '<span class="pill">Esperar</span>';
      return '<div class="trade"><div><div class="t1">' + esc(x.sym) + dec + '<span class="pill">' + esc(ESTILOS[x.estilo] ? ESTILOS[x.estilo].nombre : "") + '</span></div><div class="t2">' + d.toLocaleString("es-SV", { dateStyle: "short", timeStyle: "short" }) + ' · precio ' + f(x.precio) + '</div><div class="t2">' + esc(x.resumen) + '</div></div><div class="pnl muted">' + (x.entrada ? f(x.entrada) : "") + '</div></div>';
    }).join("") : '<p class="muted" style="margin:0">Todavía no has pedido análisis.</p>';
  }


  /* ================= precio en vivo (solo lectura) =================
     Cripto: WebSocket público de Binance, se mueve igual que en Binance.
     Forex, oro y acciones: Twelve Data cada minuto (el plan gratis no da más). */
  let ws = null, vivoId = 0, poll = null, serie = [], ultT = 0, vivoPrecio = null, intentos = 0, pendiente = false, vivoFuente = "";
  function estadoVivo(tipo, texto) { const e = $("e-vivo-estado"); e.className = "vivo-estado" + (tipo ? " " + tipo : ""); e.querySelector("span").textContent = texto; }
  function pararVivo() { vivoId++; if (ws) { ws.onclose = null; ws.onerror = null; try { ws.close(); } catch (e) { } ws = null; } clearInterval(poll); poll = null; }
  async function iniciarVivo() {
    pararVivo();
    const yo = vivoId, sym = simbolo(mercado, activo()), fuente = MERCADOS[mercado].fuente;
    serie = []; ultT = 0; vivoPrecio = null; intentos = 0; vivoFuente = fuente;
    $("e-vivo-precio").textContent = "—"; $("e-vivo-cambio").textContent = ""; $("e-vivo-info").textContent = sym ? sym + " · velas de 1 minuto" : "";
    $("e-vivo-bn").classList.toggle("hide", fuente === "twelve" || !sym || B().S.settings.broker === "capital");
    $("e-vivo-bn").textContent = "Abrir en Binance " + (fuente === "binance-fut" ? "Futuros" : "Spot") + (C.bnModo === "demo" ? " (demo)" : "");
    $("e-vivo-bn").onclick = () => abrirBinance(mercado, sym);
    dibujarVivo();
    if (!sym) { estadoVivo("", "Escogé un activo"); return; }
    estadoVivo("", "Conectando…");
    if (fuente === "twelve") {
      if (!C.twelve) { estadoVivo("warn", "Falta clave de Twelve Data"); return; }
      try { const v = await velas(mercado, sym, "1m"); if (yo !== vivoId) return; v.slice(-60).forEach(x => serie.push({ t: x.t, c: x.c })); if (serie.length) ponerPrecio(serie[serie.length - 1].c); } catch (e) { if (yo === vivoId) estadoVivo("warn", "Sin datos"); }
      const tick = async () => {
        if (document.hidden || yo !== vivoId) return;
        const r = await leer("https://api.twelvedata.com/quote?symbol=" + encodeURIComponent(sym) + "&apikey=" + encodeURIComponent(C.twelve));
        if (yo !== vivoId) return;
        const q = r.json;
        if (r.estado !== 200 || !q || q.status === "error" || !q.close) { estadoVivo("warn", "Sin datos ahora"); return; }
        const p = +q.close, t = Date.now();
        if (serie.length && t - serie[serie.length - 1].t < 60000) serie[serie.length - 1].c = p; else serie.push({ t, c: p });
        serie = serie.slice(-60);
        $("e-vivo-cambio").innerHTML = cambio(+q.percent_change) + (q.high ? ' · máx ' + f(+q.high) + ' · mín ' + f(+q.low) : '');
        ponerPrecio(p);
        estadoVivo(q.is_market_open === false ? "warn" : "on", q.is_market_open === false ? "Mercado cerrado" : "Cada minuto");
      };
      tick(); poll = setInterval(tick, 60000);
      return;
    }
    try {
      const v = await velas(mercado, sym, "1m");
      if (yo !== vivoId) return;
      v.slice(-60).forEach(x => serie.push({ t: x.t, c: x.c })); if (serie.length) { ultT = serie[serie.length - 1].t; ponerPrecio(serie[serie.length - 1].c); }
    } catch (e) { if (yo === vivoId) { estadoVivo("warn", "No encontré " + sym); return; } }
    conectar(sym, fuente === "binance-fut", yo);
  }
  function conectar(sym, fut, yo) {
    if (yo !== vivoId) return;
    const s = sym.toLowerCase(), q = "/stream?streams=" + s + "@miniTicker/" + s + "@kline_1m";
    const base = fut ? "wss://fstream.binance.com" : (intentos % 2 ? "wss://data-stream.binance.vision" : "wss://stream.binance.com:9443");
    let w;
    try { w = new WebSocket(base + q); } catch (e) { return reintentar(sym, fut, yo); }
    ws = w;
    w.onopen = () => { if (yo === vivoId) { intentos = 0; estadoVivo("on", "En vivo"); } };
    w.onmessage = ev => {
      if (yo !== vivoId) return;
      let m; try { m = JSON.parse(ev.data); } catch (e) { return; }
      const d = m.data || {};
      if (d.e === "24hrMiniTicker") {
        const c = +d.c, o = +d.o;
        $("e-vivo-cambio").innerHTML = cambio(o ? (c - o) / o * 100 : 0) + ' · máx ' + f(+d.h) + ' · mín ' + f(+d.l);
        ponerPrecio(c);
      } else if (d.e === "kline" && d.k) {
        const k = d.k, c = +k.c;
        if (k.t > ultT) { serie.push({ t: k.t, c }); ultT = k.t; serie = serie.slice(-60); } else if (serie.length) serie[serie.length - 1].c = c;
        ponerPrecio(c);
      }
    };
    w.onerror = () => { };
    w.onclose = () => { if (yo === vivoId) reintentar(sym, fut, yo); };
  }
  function reintentar(sym, fut, yo) {
    intentos++; estadoVivo("warn", "Reconectando…");
    setTimeout(() => { if (yo === vivoId && !document.hidden) conectar(sym, fut, yo); }, Math.min(15000, 1500 * intentos));
  }
  const cambio = pct => '<span class="' + (pct >= 0 ? "pos" : "neg") + '">' + (pct >= 0 ? "+" : "") + pct.toFixed(2) + ' %</span> en 24 h';
  function ponerPrecio(p) {
    vivoPrecio = p; $("e-vivo-precio").textContent = f(p);
    if (!pendiente) { pendiente = true; requestAnimationFrame(() => { pendiente = false; dibujarVivo(); edad(); }); }
  }
  function dibujarVivo() {
    const cv = $("e-vivo-graf"); if (!cv || !cv.getContext) return;
    const r = cv.getBoundingClientRect(), dpr = window.devicePixelRatio || 1, W = Math.max(1, r.width), H = 90;
    cv.width = W * dpr; cv.height = H * dpr;
    const g = cv.getContext("2d"); if (!g) return;
    g.scale(dpr, dpr); g.clearRect(0, 0, W, H);
    if (serie.length < 2) return;
    const css = getComputedStyle(document.documentElement), col = n => css.getPropertyValue(n).trim() || "#888";
    const vals = serie.map(x => x.c);
    const niveles = [];
    const u = ultimo;
    if (u && u.a && u.a.decision !== "esperar" && u.mercado === mercado && u.sym === simbolo(mercado, activo()))
      [[u.a.plan.entrada, "--accent"], [u.a.plan.stop, "--bad"], [u.a.plan.tp1, "--good"]].forEach(([v, c]) => { if (v) niveles.push([v, c]); });
    let lo = Math.min(...vals, ...niveles.map(n => n[0])), hi = Math.max(...vals, ...niveles.map(n => n[0]));
    if (hi === lo) { hi += 1; lo -= 1; }
    const pad = (hi - lo) * 0.08; lo -= pad; hi += pad;
    const y = v => H - (v - lo) / (hi - lo) * H, x = i => i / (vals.length - 1) * (W - 4) + 2;
    niveles.forEach(([v, c]) => { g.strokeStyle = col(c); g.setLineDash([4, 4]); g.lineWidth = 1; g.beginPath(); g.moveTo(0, y(v)); g.lineTo(W, y(v)); g.stroke(); });
    g.setLineDash([]); g.strokeStyle = col("--fg"); g.lineWidth = 1.6; g.beginPath();
    vals.forEach((v, i) => i ? g.lineTo(x(i), y(v)) : g.moveTo(x(i), y(v))); g.stroke();
    g.fillStyle = col("--accent"); g.beginPath(); g.arc(x(vals.length - 1), y(vals[vals.length - 1]), 3, 0, 7); g.fill();
  }
  /* Cuánto tiempo tiene el análisis y cuánto se movió el precio desde entonces. */
  function edad() {
    const e = $("e-edad"); if (!e || !ultimo) return;
    const min = Math.floor((Date.now() - Date.parse(ultimo.fecha)) / 60000);
    const hora = new Date(ultimo.fecha).toLocaleTimeString("es-SV", { hour: "numeric", minute: "2-digit" });
    let t = "Análisis de las " + hora + (min >= 1 ? " (hace " + min + " min)" : " (recién)") + ", con precio " + f(ultimo.precio) + ".";
    const mismo = ultimo.mercado === mercado && ultimo.sym === simbolo(mercado, activo());
    if (mismo && vivoPrecio !== null) {
      t += " Ahora: " + f(vivoPrecio) + ".";
      const movido = ultimo.atr && Math.abs(vivoPrecio - ultimo.precio) > ultimo.atr;
      const viejo = min > ({ scalping: 5, intradia: 30, swing: 240 }[ultimo.estilo] || 30);
      if (movido || viejo) { e.innerHTML = '<span class="alert warn" style="display:block">' + esc(t) + ' El precio ya cambió o el análisis está viejo: volvé a analizar antes de entrar.</span>'; return; }
    }
    e.textContent = t;
  }
  setInterval(edad, 30000);
  document.addEventListener("visibilitychange", () => { if (!document.hidden && (!ws || ws.readyState > 1) && vivoFuente !== "twelve") iniciarVivo(); });



  /* ================= la orden lista para copiar (tu plan de capital) ================= */
  const reglasCache = {};
  async function reglasPar(merc, sym) {
    const k = merc + ":" + sym;
    if (reglasCache[k]) return reglasCache[k];
    let info = null;
    if (merc === "futuros") {
      const r = await leer("https://fapi.binance.com/fapi/v1/exchangeInfo");
      info = r.json && (r.json.symbols || []).find(x => x.symbol === sym);
    } else {
      for (const h of ["https://data-api.binance.vision", "https://api.binance.com"]) {
        const r = await leer(h + "/api/v3/exchangeInfo?symbol=" + sym);
        if (r.json && r.json.symbols && r.json.symbols[0]) { info = r.json.symbols[0]; break; }
      }
    }
    const fl = t => info && (info.filters || []).find(x => x.filterType === t) || {};
    const out = {
      tick: +(fl("PRICE_FILTER").tickSize) || 0,
      step: +(fl("LOT_SIZE").stepSize) || 0,
      minQty: +(fl("LOT_SIZE").minQty) || 0,
      minNotional: +(fl("NOTIONAL").minNotional || fl("MIN_NOTIONAL").minNotional || fl("MIN_NOTIONAL").notional) || 5
    };
    reglasCache[k] = out;
    return out;
  }
  const decs = x => { const s = String(x); if (/e-/.test(s)) return +s.split("e-")[1]; const i = s.indexOf("."); return i < 0 ? 0 : s.length - i - 1; };
  const redondear = (v, paso, modo) => { if (!paso) return v; const n = (modo === "abajo" ? Math.floor : modo === "arriba" ? Math.ceil : Math.round)(v / paso + 1e-9); return +(n * paso).toFixed(decs(paso)); };

  async function ticket(merc, sym, a, s) {
    const R = await reglasPar(merc, sym).catch(() => ({ tick: 0, step: 0, minQty: 0, minNotional: 5 }));
    const largo = a.decision === "entrar_long";
    const e = redondear(a.plan.entrada, R.tick), st = redondear(a.plan.stop, R.tick, largo ? "abajo" : "arriba");
    const t1 = a.plan.tp1 ? redondear(a.plan.tp1, R.tick) : null, t2 = a.plan.tp2 ? redondear(a.plan.tp2, R.tick) : null;
    const fee = (s.fee || 0) / 100 * 2, dist = Math.abs(e - st) / e;
    const riesgoMax = s.cap * s.risk / 100;
    const ideal = riesgoMax / (dist + fee); /* lo más que podés meter sin pasarte de tu riesgo */
    const avisos = [];
    const fut = merc === "futuros";
    let monto = s.monto > 0 ? s.monto : null, nocional, lev = 1, margen;
    if (fut) {
      margen = monto || Math.min(ideal, s.cap);
      nocional = Math.min(ideal, margen * s.maxlev);
      lev = Math.max(1, Math.ceil(nocional / margen - 1e-9));
    } else {
      nocional = monto ? Math.min(monto, ideal) : Math.min(ideal, s.cap);
      margen = nocional;
    }
    let qty = redondear(nocional / e, R.step, "abajo");
    let real = qty * e;
    if (monto && !fut && ideal < monto) avisos.push("Para no perder más de " + usd(riesgoMax) + " con este stop, metés " + usd(real) + " en vez de tus " + usd(monto) + ".");
    if (real < R.minNotional || qty < R.minQty) {
      avisos.push("Con este stop, para respetar tu riesgo tendrías que meter " + usd(real) + " y Binance pide como mínimo " + usd(R.minNotional) + ". Esta no te sirve: esperá una entrada con el stop más cerca.");
      return { ok: false, avisos, largo, e, st, t1, t2, qty: 0, real: 0, perdida: 0, gana1: null, gana2: null, lev, margen: 0, fut, riesgoMax, dist, minNotional: R.minNotional };
    }
    if (fut && lev > s.maxlev) avisos.push("Necesitarías " + lev + "x y tu máximo es " + s.maxlev + "x.");
    const comision = real * fee;
    const perdida = qty * Math.abs(e - st) + comision;
    const gana = t => t ? qty * Math.abs(t - e) - comision : null;
    if (perdida > riesgoMax * 1.05) avisos.push("Por el mínimo de Binance perderías " + usd(perdida) + " si toca el stop, un poco más de tu " + usd(riesgoMax) + ".");
    const abiertas = B().S.trades.filter(t => !t.ej && (t.pnl === null || t.pnl === ""));
    if (s.una !== false && abiertas.length) avisos.push("Tenés " + abiertas.length + " operación abierta en tu Diario (" + abiertas.map(t => t.pair).join(", ") + "). Tu plan es una a la vez: cerrala antes de abrir otra.");
    if (s.cap > 0 && monto) avisos.push("Con " + usd(s.cap) + " de capital te alcanzan " + Math.floor(s.cap / monto) + " operaciones de " + usd(monto) + ".");
    return { ok: !(fut && lev > s.maxlev), avisos, largo, e, st, t1, t2, qty, real, perdida, gana1: gana(t1), gana2: gana(t2), lev, margen: fut ? real / lev : real, fut, riesgoMax, dist, minNotional: R.minNotional };
  }

  function pintarTicket(u) {
    const k = u.tk, s = B().S.settings;
    let h = '<h2>Tu orden lista para Binance</h2><div class="card stack ticket">';
    h += '<div class="lado ' + (k.largo ? "pos" : "neg") + '">' + (k.fut ? (k.largo ? "Long" : "Short") + " " + k.lev + "x" : "Comprar") + ' · ' + esc(u.sym) + '</div>';
    h += '<p class="muted" style="margin:0">Tu plan: ' + usd(s.cap) + ' de capital' + (s.monto ? ', ' + usd(s.monto) + ' por operación' : '') + ', riesgo ' + s.risk + ' % = como mucho ' + usd(k.riesgoMax) + ' de pérdida.</p>';
    if (k.qty > 0) {
      h += '<dl class="out">' +
        '<dt>' + (k.fut ? "Margen a usar" : "Monto a meter") + '</dt><dd class="big">' + usd(k.margen) + ' USDT' + copiarBtn(+k.margen.toFixed(2)) + '</dd>' +
        '<dt>Cantidad</dt><dd>' + k.qty + copiarBtn(k.qty) + '</dd>' +
        '<dt>Precio de entrada (límite)</dt><dd>' + k.e + copiarBtn(k.e) + '</dd>' +
        '<dt>Stop loss</dt><dd class="neg">' + k.st + copiarBtn(k.st) + '</dd>' +
        (k.t1 ? '<dt>Objetivo 1</dt><dd class="pos">' + k.t1 + copiarBtn(k.t1) + '</dd>' : '') +
        (k.t2 ? '<dt>Objetivo 2</dt><dd class="pos">' + k.t2 + copiarBtn(k.t2) + '</dd>' : '') +
        '<dt>Si toca el stop perdés</dt><dd class="neg">' + usd(k.perdida) + ' USDT</dd>' +
        (k.gana1 !== null ? '<dt>Si llega al objetivo 1 ganás</dt><dd class="pos">' + usd(k.gana1) + ' USDT</dd>' : '') +
        '</dl>';
    }
    h += k.avisos.map(x => '<div class="alert ' + (k.qty > 0 ? "warn" : "bad") + '">' + esc(x) + '</div>').join("");
    if (!k.avisos.length && k.qty > 0) h += '<div class="alert good">Cuadra con tu plan.</div>';
    h += '<button class="btn primary" type="button" data-binance="1">Abrir ' + esc(u.sym) + ' en Binance ' + (k.fut ? "Futuros" : "Spot") + (C.bnModo === "demo" ? " (demo)" : "") + '</button>';
    h += '<p class="muted" style="margin:0">En Binance escogé orden límite, pegá precio y cantidad, y poné el stop y el objetivo (TP/SL). La orden la confirmás vos allá.</p></div>';
    return h;
  }


  /* ================= orden lista para Capital.com (CFD) =================
     Solo calcula. La app no abre, cambia ni cierra nada en Capital.com: la orden la ponés vos. */
  const MAYORES = ["EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD", "USD/CAD", "NZD/USD"];
  const LEV0 = { fx: 30, fxm: 20, oro: 20, pla: 10, acc: 5, cri: 2 };
  function claseCapital(merc, sym) {
    if (merc === "forex") return MAYORES.includes(sym) ? "fx" : "fxm";
    if (merc === "metales") return /^XAU/.test(sym) ? "oro" : "pla";
    if (merc === "acciones") return "acc";
    return "cri";
  }
  function nombreCapital(merc, sym) {
    if (merc === "cripto" || merc === "futuros") { const m = sym.replace(/^1000/, "").match(/^(.+?)(USDT|USDC|FDUSD|USD)$/); return m ? m[1] + "/USD" : sym; }
    return sym;
  }
  async function precioUSD(moneda) {
    const pide = async par => { const r = await leer("https://api.twelvedata.com/price?symbol=" + encodeURIComponent(par) + "&apikey=" + encodeURIComponent(C.twelve)); const v = r.json && +r.json.price; return v > 0 ? v : null; };
    if (!C.twelve) return null;
    const d = await pide(moneda + "/USD").catch(() => null); if (d) return d;
    const i = await pide("USD/" + moneda).catch(() => null); return i ? 1 / i : null;
  }
  async function ticketCapital(merc, sym, a, s, convPrevio) {
    const clase = claseCapital(merc, sym), nombre = nombreCapital(merc, sym);
    const L = Object.assign({}, LEV0, s.levs || {}), lev = Math.max(1, +L[clase] || LEV0[clase]);
    const e = a.plan.entrada, st = a.plan.stop, t1 = a.plan.tp1 || null, t2 = a.plan.tp2 || null;
    const riesgoMax = s.cap * s.risk / 100, monto = s.monto > 0 ? s.monto : 0;
    const base = { capital: true, cuenta: s.cuenta || "demo", nombre, clase, lev, e, st, t1, t2, riesgoMax, monto, largo: a.decision !== "entrar_short", unidades: 0, avisos: [] };
    /* cuánto vale en dólares 1 punto de precio por unidad */
    let valorUnidad = 1, usdPorUnidad = e, conv = convPrevio || null;
    if (merc === "forex" || merc === "metales") {
      const [b, q] = sym.split("/");
      if (q === "USD") { valorUnidad = 1; usdPorUnidad = e; }
      else if (b === "USD") { valorUnidad = 1 / e; usdPorUnidad = 1; }
      else {
        if (!conv) { const r = await precioUSD(q); if (r) conv = { moneda: q, usd: r }; }
        if (!conv) return Object.assign(base, { ok: false, avisos: ["No pude traer el cambio de " + q + " a dólares para calcular el tamaño. Probá de nuevo en un minuto."] });
        valorUnidad = conv.usd; usdPorUnidad = e * conv.usd;
      }
    }
    C.capMin = C.capMin || {};
    const minimo = +((s.capMin || {})[nombre] || C.capMin[nombre]) || 0;
    const paso = { fx: 1, fxm: 1, oro: 0.01, pla: 0.01, acc: 0.01, cri: 0.0001 }[clase];
    const r = SMC.capitalCFD({ riesgoMax, entrada: e, stop: st, tp1: t1, tp2: t2, valorUnidad, usdPorUnidad, lev, monto, minimo, paso });
    const avisos = r.avisos.slice();
    if (/^1000/.test(sym)) avisos.push("En Binance este par va por 1000 monedas. En Capital.com el precio puede ser 1000 veces más chico: revisá el precio allá antes de copiar.");
    const abiertas = B().S.trades.filter(t => !t.ej && (t.pnl === null || t.pnl === ""));
    if (r.unidades > 0 && s.una !== false && abiertas.length) avisos.push("Tenés " + abiertas.length + " operación abierta en tu Diario (" + abiertas.map(t => t.pair).join(", ") + "). Tu plan es una a la vez: cerrala antes de abrir otra.");
    return Object.assign(base, r, { avisos, minimo, conv, valorUnidad });
  }
  function pintarTicketCapital(u) {
    const k = u.tk, s = B().S.settings, real = k.cuenta === "real";
    let h = '<h2>Tu orden lista para Capital.com</h2><div class="card stack ticket">';
    h += '<div class="row" style="align-items:center"><span class="pill ' + (real ? "short" : "long") + '">' + (real ? "Cuenta REAL" : "Cuenta DEMO") + '</span><span class="muted">Cambialo en Ajustes › Dónde operás</span></div>';
    h += '<div class="lado ' + (k.largo ? "pos" : "neg") + '">' + (k.largo ? "Comprar" : "Vender") + ' · ' + esc(k.nombre) + ' · 1:' + k.lev + '</div>';
    h += '<p class="muted" style="margin:0">Tu plan: ' + usd(s.cap) + ' de capital' + (k.monto ? ', ' + usd(k.monto) + ' por operación' : '') + ', riesgo ' + s.risk + ' % = como mucho ' + usd(k.riesgoMax) + ' de pérdida.</p>';
    if (k.unidades > 0) {
      h += '<dl class="out">' +
        '<dt>Tamaño (unidades)</dt><dd class="big">' + k.unidades + copiarBtn(k.unidades) + '</dd>' +
        '<dt>Precio de entrada (orden límite)</dt><dd>' + f(k.e) + copiarBtn(k.e) + '</dd>' +
        '<dt>Stop loss</dt><dd class="neg">' + f(k.st) + copiarBtn(k.st) + '</dd>' +
        (k.t1 ? '<dt>Toma de ganancias 1</dt><dd class="pos">' + f(k.t1) + copiarBtn(k.t1) + '</dd>' : '') +
        (k.t2 ? '<dt>Toma de ganancias 2</dt><dd class="pos">' + f(k.t2) + copiarBtn(k.t2) + '</dd>' : '') +
        '<dt>Apalancamiento</dt><dd>1:' + k.lev + '</dd>' +
        '<dt>Margen que te bloquea</dt><dd>' + usd(k.margen) + ' USD</dd>' +
        '<dt>Si toca el stop perdés</dt><dd class="neg">' + usd(k.perdida) + ' USD + el spread</dd>' +
        (k.gana1 !== null ? '<dt>Si llega al objetivo 1 ganás</dt><dd class="pos">' + usd(k.gana1) + ' USD menos el spread</dd>' : '') +
        '</dl>';
    }
    h += k.avisos.map(x => '<div class="alert ' + (k.unidades > 0 ? "warn" : "bad") + '">' + esc(x) + '</div>').join("");
    if (!k.avisos.length && k.unidades > 0) h += '<div class="alert good">Cuadra con tu plan.</div>';
    const ny = new Date(new Date().toLocaleString("en-US", { timeZone: "America/New_York" })).getDay();
    const triple = (k.clase === "fx" || k.clase === "fxm" || k.clase === "oro" || k.clase === "pla") && ny === 3;
    h += '<div class="alert warn">Costo nocturno: si la dejás abierta de un día para otro, Capital.com te cobra o te paga un poco cada noche según el tamaño. ' + (triple ? "Hoy es miércoles: en forex y oro se cobra triple (cubre el fin de semana). " : "") + 'Capital.com te muestra cuánto en la pantalla de la orden.</div>';
    h += '<label class="stack" style="gap:4px">Tamaño mínimo de ' + esc(k.nombre) + ' en Capital.com <span class="muted">(lo ves al abrir la orden; dejalo vacío si no lo sabés)</span><div class="row"><input id="e-capmin" type="number" inputmode="decimal" step="any" value="' + (k.minimo || "") + '" style="flex:1"><button class="btn" type="button" id="e-capmin-ok">Recalcular</button></div></label>';
    h += '<p class="muted" style="margin:0">En Capital.com buscá ' + esc(k.nombre) + ', tocá ' + (k.largo ? "Comprar" : "Vender") + ', escogé orden límite y pegá precio, tamaño, stop loss y toma de ganancias. La orden la confirmás vos allá. Los precios aquí vienen de ' + (u.mercado === "cripto" || u.mercado === "futuros" ? "Binance" : "Twelve Data") + ' y en Capital.com pueden cambiar un poco.</p></div>';
    return h;
  }

  /* ================= abrir Binance y copiar precios ================= */
  function enlaceBinance(merc, sym) {
    const dom = C.bnModo === "demo" ? "https://demo.binance.com" : "https://www.binance.com";
    if (merc === "futuros") return dom + "/es/futures/" + sym;
    let par = sym;
    for (const q of ["USDT", "USDC", "FDUSD", "BTC", "ETH", "BNB"]) if (sym.endsWith(q) && sym.length > q.length) { par = sym.slice(0, -q.length) + "_" + q; break; }
    return dom + "/es/trade/" + par + "?type=spot";
  }
  function abrirBinance(merc, sym) {
    const url = enlaceBinance(merc, sym);
    if (APP) location.href = url; /* la app de Android la abre en Binance o en Chrome */
    else window.open(url, "_blank", "noopener");
  }
  const copiarBtn = v => (v === null || v === undefined || !isFinite(v)) ? "" : ' <button class="btn small copiar" type="button" data-copiar="' + esc(String(+v)) + '">copiar</button>';
  function activarCopiar(raiz) {
    raiz.querySelectorAll("[data-copiar]").forEach(b => b.onclick = () => {
      const t = b.dataset.copiar, listo = () => { b.textContent = "copiado ✓"; setTimeout(() => b.textContent = "copiar", 1500); };
      const viejo = () => { const ta = document.createElement("textarea"); ta.value = t; ta.style.position = "fixed"; ta.style.opacity = "0"; document.body.appendChild(ta); ta.select(); try { document.execCommand("copy"); listo(); } catch (e) { } ta.remove(); };
      if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(t).then(listo).catch(viejo); else viejo();
    });
    raiz.querySelectorAll("[data-binance]").forEach(b => b.onclick = () => ultimo && abrirBinance(ultimo.mercado, ultimo.sym));
  }

  /* ================= coach del diario ================= */
  async function coach() {
    $("e-coach-go").disabled = true; $("e-coach").innerHTML = '<p class="muted"><span class="girando"></span> El coach está leyendo tu diario…</p>';
    try {
      const T = B().S.trades.filter(t => !t.ej).slice(-40);
      if (T.length < 3) throw new Error("Anotá al menos 3 operaciones tuyas en el Diario para que el coach tenga qué revisar.");
      const { texto } = await claude({
        system: "Sos el coach de trading de Jose, un barbero de El Salvador que está aprendiendo. Español salvadoreño con voseo, como un amigo honesto. Revisás su diario y le decís en qué está acertando, en qué está fallando y una o dos cosas concretas para la próxima semana. Te basás solo en los datos. Sin rodeos, sin regaños, sin prometer ganancias. Máximo 180 palabras, en párrafos cortos.",
        mensajes: [{ role: "user", content: "Mis reglas: " + JSON.stringify(B().S.settings) + "\nMis últimas operaciones (pnl en USDT, null = sigue abierta; mood = cómo me sentía; rules = si respeté mis reglas):\n" + JSON.stringify(T.map(t => ({ fecha: t.date, par: t.pair, mercado: t.mkt, lado: t.side, monto: t.amt, apal: t.lev, entrada: t.entry, stop: t.stop, patron: t.pat, porque: t.why, mood: t.mood, reglas: t.rules, pnl: t.pnl }))) }],
        esfuerzo: "medium", max: 6000
      });
      $("e-coach").innerHTML = '<div class="texto-ia">' + esc(texto) + '</div>';
    } catch (e) { $("e-coach").innerHTML = '<div class="alert bad">' + esc(errorClaude(e)) + '</div>'; }
    finally { $("e-coach-go").disabled = false; }
  }

  /* ================= tu cuenta de Binance (solo lectura) ================= */
  async function verCuenta() {
    const o = $("e-bn"); o.innerHTML = '<p class="muted"><span class="girando"></span> Leyendo tu cuenta' + (C.bnModo === "demo" ? " demo" : "") + '…</p>';
    let h = "";
    try {
      const sp = await consultarCuenta("spot", "/api/v3/account", { omitZeroBalances: "true" });
      const bal = (sp.balances || []).map(b => ({ a: b.asset, n: +b.free + +b.locked })).filter(b => b.n > 0).sort((x, y) => y.n - x.n).slice(0, 12);
      h += '<h3 class="sub">Spot</h3>' + (bal.length ? '<dl class="out">' + bal.map(b => '<dt>' + esc(b.a) + '</dt><dd>' + f(b.n, 8) + '</dd>').join("") + '</dl>' : '<p class="muted">Sin saldo en Spot.</p>');
    } catch (e) { h += '<div class="alert warn">Spot: ' + esc(e.message) + '</div>'; }
    try {
      let fb; try { fb = await consultarCuenta("fut", "/fapi/v2/balance"); } catch (e) { fb = await consultarCuenta("fut", "/fapi/v3/balance"); }
      const fbal = (fb || []).filter(b => +b.balance !== 0);
      let pos; try { pos = await consultarCuenta("fut", "/fapi/v2/positionRisk"); } catch (e) { pos = await consultarCuenta("fut", "/fapi/v3/positionRisk"); }
      const abiertas = (pos || []).filter(p => +p.positionAmt !== 0);
      h += '<h3 class="sub">Futuros</h3>' + (fbal.length ? '<dl class="out">' + fbal.map(b => '<dt>' + esc(b.asset) + ' (disponible ' + usd(+b.availableBalance) + ')</dt><dd>' + usd(+b.balance) + '</dd>').join("") + '</dl>' : '<p class="muted">Sin saldo en Futuros.</p>');
      h += abiertas.length ? abiertas.map(p => {
        const pnl = +p.unRealizedProfit, largo = +p.positionAmt > 0;
        return '<div class="trade"><div><div class="t1">' + esc(p.symbol) + '<span class="pill ' + (largo ? "long" : "short") + '">' + (largo ? "Long" : "Short") + '</span>' + (p.leverage ? '<span class="pill">' + esc(p.leverage) + 'x</span>' : '') + '</div><div class="t2">Entrada ' + f(+p.entryPrice) + ' · ahora ' + f(+p.markPrice) + (+p.liquidationPrice ? ' · liquidación ' + f(+p.liquidationPrice) : '') + '</div></div><div class="pnl ' + (pnl >= 0 ? "pos" : "neg") + '">' + (pnl > 0 ? "+" : "") + usd(pnl) + '</div></div>';
      }).join("") : '<p class="muted" style="margin:0">No tenés posiciones abiertas en Futuros.</p>';
    } catch (e) { h += '<div class="alert warn">Futuros: ' + esc(e.message) + '</div>'; }
    o.innerHTML = h;
  }

  async function traerFuturos() {
    const o = $("e-bn"); o.innerHTML = '<p class="muted"><span class="girando"></span> Trayendo tus resultados de Futuros de los últimos 7 días…</p>';
    try {
      const desde = Date.now() - 7 * 864e5;
      const inc = await consultarCuenta("fut", "/fapi/v1/income", { startTime: desde, limit: 1000 });
      const fills = {};
      (inc || []).filter(x => x.incomeType === "REALIZED_PNL" || x.incomeType === "COMMISSION").forEach(x => {
        const k = x.symbol + ":" + (x.tradeId || x.tranId);
        (fills[k] = fills[k] || { sym: x.symbol, tradeId: String(x.tradeId || ""), t: x.time, pnl: 0, cierre: false });
        fills[k].pnl += +x.income; if (x.incomeType === "REALIZED_PNL") fills[k].cierre = true; fills[k].t = Math.min(fills[k].t, x.time);
      });
      const cierres = Object.values(fills).filter(x => x.cierre).sort((a, b) => a.t - b.t);
      if (!cierres.length) { o.innerHTML = '<p class="muted">No encontré operaciones cerradas en Futuros en los últimos 7 días.</p>'; return; }
      /* Lado y tamaño de cada cierre, desde tu historial de órdenes ejecutadas (solo lectura). */
      const porSym = {};
      for (const s of [...new Set(cierres.map(x => x.sym))]) {
        try { (await consultarCuenta("fut", "/fapi/v1/userTrades", { symbol: s, startTime: desde, limit: 1000 })).forEach(t => porSym[s + ":" + t.id] = t); } catch (e) { }
      }
      const grupos = [];
      cierres.forEach(x => {
        const g = grupos[grupos.length - 1];
        if (g && g.sym === x.sym && x.t - g.fin < 10 * 60000) { g.pnl += x.pnl; g.fin = x.t; g.ids.push(x.tradeId); }
        else grupos.push({ sym: x.sym, t: x.t, fin: x.t, pnl: x.pnl, ids: [x.tradeId] });
      });
      let nuevas = 0;
      const T = B().S.trades;
      grupos.forEach(gr => {
        const clave = "bnf:" + gr.sym + ":" + gr.ids[0];
        if (T.some(t => t.bn === clave)) return;
        const tr = gr.ids.map(id => porSym[gr.sym + ":" + id]).filter(Boolean);
        const lado = tr.length ? (tr[0].side === "SELL" ? "long" : "short") : "long";
        const monto = tr.reduce((a, t) => a + +t.quoteQty, 0);
        const precio = tr.length ? +tr[0].price : null;
        const d = new Date(gr.t), fecha = d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
        B().addTrade({ bn: clave, imp: true, date: fecha, pair: gr.sym.replace(/(USDT|USDC|FDUSD|BUSD)$/, "/$1"), mkt: "fut", side: lado, amt: +monto.toFixed(2), lev: 1, entry: null, stop: null, salida: precio, pat: "", why: "Traída de Binance Futuros" + (C.bnModo === "demo" ? " (demo)" : "") + ". Agregale por qué entraste, cómo te sentías y si respetaste tus reglas.", mood: "Tranquilo", rules: "si", pnl: +gr.pnl.toFixed(4) });
        nuevas++;
      });
      o.innerHTML = '<div class="alert good">' + (nuevas ? "Agregué " + nuevas + " operación" + (nuevas > 1 ? "es" : "") + " cerrada" + (nuevas > 1 ? "s" : "") + " a tu Diario, con comisiones incluidas en el resultado. Abrilas para completar por qué entraste y cómo te sentías." : "Tu Diario ya tenía todas tus operaciones de estos 7 días.") + '</div>';
    } catch (e) { o.innerHTML = '<div class="alert bad">' + esc(e.message) + '</div>'; }
  }

  async function verSpot() {
    const sym = simbolo("cripto", activo()), o = $("e-bn");
    o.innerHTML = '<p class="muted"><span class="girando"></span> Leyendo tus compras y ventas de ' + esc(sym) + '…</p>';
    try {
      const t = (await consultarCuenta("spot", "/api/v3/myTrades", { symbol: sym, limit: 20 })).reverse();
      o.innerHTML = t.length ? '<h3 class="sub">Tus últimas operaciones de ' + esc(sym) + ' en Spot</h3>' + t.map(x => '<div class="trade"><div><div class="t1">' + (x.isBuyer ? '<span class="pill long" style="margin:0">Compra</span>' : '<span class="pill short" style="margin:0">Venta</span>') + ' ' + f(+x.qty, 8) + ' a ' + f(+x.price) + '</div><div class="t2">' + new Date(x.time).toLocaleString("es-SV", { dateStyle: "short", timeStyle: "short" }) + ' · comisión ' + f(+x.commission, 8) + ' ' + esc(x.commissionAsset) + '</div></div><div class="pnl">' + usd(+x.quoteQty) + '</div></div>').join("") : '<p class="muted">No encontré operaciones de ' + esc(sym) + ' en Spot.</p>';
    } catch (e) { o.innerHTML = '<div class="alert bad">' + esc(e.message) + '</div>'; }
  }

  function pintarCuenta() {
    const con = !!(C.bnKey && C.bnSec);
    $("e-bn-estado").innerHTML = con ? 'Conectada en modo <b>' + (C.bnModo === "demo" ? "demo" : "real") + '</b>, solo lectura.' : 'Todavía no está conectada. Hacelo en <a href="#" id="e-ir-ajustes">Ajustes › Tu equipo de IA</a>.';
    $("e-bn-botones").classList.toggle("hide", !con);
    const ir = $("e-ir-ajustes"); if (ir) ir.onclick = ev => { ev.preventDefault(); B().show("ajustes"); setTimeout(() => $("a-ia").scrollIntoView({ block: "start" }), 50); };
    $("e-aviso-app").classList.toggle("hide", APP || !con);
  }

  /* ================= ajustes ================= */
  function llenarAjustes() {
    $("a-claude").value = C.claude; $("a-modelo").value = C.modelo; $("a-twelve").value = C.twelve;
    $("a-bnkey").value = C.bnKey; $("a-bnsec").value = C.bnSec;
    $("a-bnmodo").querySelectorAll("button").forEach(b => b.classList.toggle("on", b.dataset.v === C.bnModo));
    $("a-bn-ayuda-real").classList.toggle("hide", C.bnModo !== "real"); $("a-bn-ayuda-demo").classList.toggle("hide", C.bnModo !== "demo");
  }
  function msg(id, html) { $(id).innerHTML = html; }

  function iniciar() {
    if (!window.Bitacora || !window.SMC) return setTimeout(iniciar, 50);
    segUI("e-mercado", v => { mercado = v; limpiar(); ponerLista(); iniciarVivo(); });
    segUI("e-estilo", v => { estilo = v; limpiar(); ponerEstilo(); });
    $("e-elige").addEventListener("change", () => { limpiar(); const o = $("e-elige").value === "otro"; $("e-otro").classList.toggle("hide", !o); if (o) $("e-sym").focus(); else iniciarVivo(); });
    $("e-sym").addEventListener("change", iniciarVivo);
    $("e-sym").addEventListener("input", limpiar);
    $("e-go").onclick = analizar;
    $("e-coach-go").onclick = coach;
    $("e-bn-ver").onclick = verCuenta;
    $("e-bn-fut").onclick = traerFuturos;
    $("e-spot-trades").onclick = verSpot;
    ponerLista(); ponerEstilo(); pintarHistorial(); pintarCuenta(); llenarAjustes();
    const prev = C.ultimoAnalisis;
    if (prev && prev.a && Date.now() - Date.parse(prev.fecha) < 24 * 3600e3 && MERCADOS[prev.mercado]) {
      mercado = prev.mercado; estilo = prev.estilo;
      $("e-mercado").querySelectorAll("button").forEach(b => b.classList.toggle("on", b.dataset.v === mercado));
      $("e-estilo").querySelectorAll("button").forEach(b => b.classList.toggle("on", b.dataset.v === estilo));
      ponerLista(); ponerEstilo();
      if (MERCADOS[mercado].lista.includes(prev.sym)) $("e-elige").value = prev.sym; else { $("e-elige").value = "otro"; $("e-otro").classList.remove("hide"); $("e-sym").value = prev.sym; }
      ultimo = prev; pintar(prev, true);
    }
    iniciarVivo();
    window.addEventListener("resize", dibujarVivo);

    $("a-bnmodo").querySelectorAll("button").forEach(b => b.addEventListener("click", () => { C.bnModo = b.dataset.v; llenarAjustes(); }));
    $("a-ia-ok").onclick = async () => {
      C.claude = $("a-claude").value.trim(); C.modelo = $("a-modelo").value; C.twelve = $("a-twelve").value.trim(); guardar();
      if (!C.claude) return msg("a-ia-msg", '<div class="alert warn">Guardado. Falta la clave de Claude para usar el equipo.</div>');
      msg("a-ia-msg", '<p class="muted"><span class="girando"></span> Probando tu clave de Claude…</p>');
      try { await claude({ system: "Respondé solo con la palabra listo.", mensajes: [{ role: "user", content: "Prueba" }], esfuerzo: "low", max: 2000 }); msg("a-ia-msg", '<div class="alert good">Listo: Claude responde.' + (C.twelve ? "" : " Si vas a analizar forex, oro o acciones, poné también la clave de Twelve Data.") + '</div>'); }
      catch (e) { msg("a-ia-msg", '<div class="alert bad">' + esc(errorClaude(e)) + '</div>'); }
    };
    $("a-bn-ok").onclick = async () => {
      const key = $("a-bnkey").value.trim(), sec = $("a-bnsec").value.trim();
      if (!key || !sec) return msg("a-bn-msg", '<div class="alert warn">Pegá la API Key y la Secret Key.</div>');
      const antes = { k: C.bnKey, s: C.bnSec };
      C.bnKey = key; C.bnSec = sec;
      msg("a-bn-msg", '<p class="muted"><span class="girando"></span> Revisando los permisos de la clave con Binance…</p>');
      try {
        const r = await revisarPermisos();
        if (!r.ok) { C.bnKey = antes.k; C.bnSec = antes.s; $("a-bnsec").value = ""; return msg("a-bn-msg", '<div class="alert bad">' + esc(r.nota) + '</div>'); }
        guardar(); pintarCuenta(); msg("a-bn-msg", '<div class="alert good">' + esc(r.nota) + '</div>');
      } catch (e) { C.bnKey = antes.k; C.bnSec = antes.s; msg("a-bn-msg", '<div class="alert bad">' + esc(e.message) + '</div>'); }
    };
    $("a-bn-x").onclick = () => { C.bnKey = ""; C.bnSec = ""; guardar(); llenarAjustes(); pintarCuenta(); msg("a-bn-msg", '<div class="alert good">Clave de Binance borrada de este teléfono.</div>'); };
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", iniciar); else iniciar();

  /* ================= para la calculadora y la máquina del tiempo (index.html, maquina.js) ================= */
  async function velasLargas(fuente, sym, tf, cuantas) {
    cuantas = Math.min(5000, cuantas || 5000);
    if (fuente === "twelve") {
      if (!C.twelve) throw new Error("Para este mercado falta tu clave gratis de Twelve Data. Ponela en Ajustes › Tu equipo de IA.");
      const r = await leer("https://api.twelvedata.com/time_series?symbol=" + encodeURIComponent(sym) + "&interval=" + TF_TWELVE[tf] + "&outputsize=" + cuantas + "&apikey=" + encodeURIComponent(C.twelve));
      if (r.estado !== 200 || !r.json || r.json.status === "error" || !Array.isArray(r.json.values))
        throw new Error("Twelve Data no devolvió " + sym + ": " + ((r.json && r.json.message) || ("error " + r.estado)));
      return r.json.values.slice().reverse().map(x => ({ t: Date.parse(x.datetime), o: +x.open, h: +x.high, l: +x.low, c: +x.close }));
    }
    const base = fuente === "binance-fut" ? "https://fapi.binance.com/fapi/v1/klines" : "https://data-api.binance.vision/api/v3/klines";
    const lim = fuente === "binance-fut" ? 1500 : 1000;
    let todas = [], fin = null;
    while (todas.length < cuantas) {
      const r = await leer(base + "?symbol=" + encodeURIComponent(sym) + "&interval=" + tf + "&limit=" + lim + (fin ? "&endTime=" + fin : ""));
      if (r.estado !== 200 || !Array.isArray(r.json)) throw new Error("Binance no devolvió velas de " + sym + ((r.json && r.json.msg) ? " (" + r.json.msg + ")" : ""));
      const v = r.json.map(k => ({ t: k[0], o: +k[1], h: +k[2], l: +k[3], c: +k[4] }));
      if (!v.length) break;
      todas = v.concat(todas);
      if (v.length < lim) break;
      fin = v[0].t - 1;
    }
    return todas.slice(-cuantas);
  }
  window.BitacoraEquipo = { velasLargas, precioUSD, tieneTwelve: () => !!C.twelve };
})();
