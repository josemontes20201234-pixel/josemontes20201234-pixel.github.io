# Prueba Fábula en un navegador con un «teléfono falso» (window.Android).
#   python fabula-prueba.py            -> IA simulada: revisa todas las pantallas, errores, filtro y límites
#   python fabula-prueba.py --real     -> IA de verdad con la clave del entorno (CLAUDE_KEY y, si hay, GEMINI_KEY)
# Nunca imprime claves. Guarda capturas en ./capturas-fabula
import functools, http.server, json, os, sys, threading, urllib.request, urllib.error
from pathlib import Path
from playwright.sync_api import sync_playwright

REAL = "--real" in sys.argv
RAIZ = Path(__file__).resolve().parents[2]
# Se sirve por http://127.0.0.1 y no como file://: en Chrome sin pantalla, el almacenamiento de file:// a veces se pierde al recargar
class Callado(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        if self.path.startswith("/favicon.ico"):  # el navegador lo pide solo; en el teléfono no existe
            self.send_response(204); self.end_headers(); return
        super().do_GET()
SRV = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Callado, directory=str(RAIZ / "fabula/app/src/main/assets")))
threading.Thread(target=SRV.serve_forever, daemon=True).start()
URL = "http://127.0.0.1:%d/index.html" % SRV.server_address[1]
CAP = Path("capturas-fabula"); CAP.mkdir(exist_ok=True)
fallas = []

def ok(cond, msg):
    print(("✓ " if cond else "✗ ") + msg, flush=True)
    if not cond: fallas.append(msg)

FALSO = r"""
(() => {
  const MODO = "%s";
  // Como SharedPreferences: las claves sobreviven a recargar la página (aquí en localStorage aparte, solo para la prueba)
  const claves = Object.assign(%s, JSON.parse(localStorage.getItem("__clavesFalsas") || "{}"));
  const guardarFalsas = () => localStorage.setItem("__clavesFalsas", JSON.stringify(claves));
  window.__pedidos = []; window.__voces = []; window.__abiertos = [];
  // Las mismas rutas que permite MainActivity.java
  const RG = /^models(\?pageSize=\d{1,4})?$|^models\/[a-z0-9.\-]{3,80}:generateContent$/;
  const RC = /^messages$|^models(\?limit=\d{1,4})?$/;
  const MG = ["gemini-3.8-flash", "gemini-3.7-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite", "gemini-3.8-pro-preview", "gemini-3.6-flash-image", "text-embedding-005"];
  const MC = ["claude-fable-5-2", "claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5", "claude-3-haiku-20240307"];
  function simular(prov, ruta, b) {
    if (!b) return prov === "gemini"
      ? [200, { models: MG.map((m) => ({ name: "models/" + m, supportedGenerationMethods: m.includes("embedding") ? ["embedContent"] : ["generateContent"] })) }]
      : [200, { data: MC.map((id) => ({ id, type: "model" })) }];
    const g = prov === "gemini";
    const modelo = g ? ruta.match(/models\/(.+):generateContent/)[1] : b.model;
    const sis = g ? b.systemInstruction.parts[0].text : b.system;
    // solo lo último que dijo la persona (Fábula junta mensajes seguidos de la persona en uno)
    const u = (g ? b.contents[b.contents.length - 1].parts[0].text : b.messages[b.messages.length - 1].content).split("\n\n").pop();
    if (!g && "temperature" in b && /-5-5/.test(modelo)) return [400, { type: "error", error: { type: "invalid_request_error", message: "`temperature` is deprecated for this model." } }];
    if (u.includes("FORZAR429") && modelo === "gemini-3.8-flash") return [429, { error: { code: 429, message: "Quota exceeded for metric: generate_content_free_tier_requests, limit: 10", status: "RESOURCE_EXHAUSTED" } }];
    if (u.includes("FORZARCERO") && modelo === "gemini-3.8-flash") return [429, { error: { code: 429, message: "Quota exceeded for metric: generate_content_free_tier_requests, limit: 0, model: gemini-3.8-flash", status: "RESOURCE_EXHAUSTED" } }];
    if (u.includes("FORZAR400THINK") && b.generationConfig && b.generationConfig.thinkingConfig) return [400, { error: { code: 400, message: "Thinking level is not supported for this model.", status: "INVALID_ARGUMENT" } }];
    if (u.includes("FORZARSAFETY") && g) return [200, { candidates: [{ finishReason: "SAFETY" }], usageMetadata: { promptTokenCount: 500 } }];
    let t;
    if (sis.includes("Sos la memoria")) t = JSON.stringify({ recuerdos: ["Se llama Jose", "Es barbero en Apopa"] });
    else if (sis.includes("Sos el narrador")) {
      const n = +(sis.match(/Vamos en el turno (\d+)/) || [0, 1])[1];
      t = JSON.stringify({ narracion: "El viento trae olor a azufre. Algo brilla entre las piedras (capítulo " + n + ").", opciones: n >= 3 ? [] : ["Subir por el sendero", "Buscar refugio", "Leer el mapa"], fin: n >= 3 });
      if (!g) t = "```json\n" + t + "\n```";
    } else if (u.includes("Inventá 4 personajes")) t = JSON.stringify({ personajes: [
      { nombre: "Rita Brisa", emoji: "🌊", lema: "Guía de cuevas submarinas", como: "Valiente y calmada.", historia: "Explora cuevas bajo el mar.", habla: "Tranquila.", saludo: "¿Bajamos a la cueva?" },
      { nombre: "Tomasito Nube", emoji: "☁️ nube", lema: "Piloto de dirigible", como: "Soñador.", historia: "Vuela en dirigible.", habla: "Alegre.", saludo: "¡Arriba!" },
      { nombre: "El Cipitío", emoji: "👦🏽", lema: "Repetido", como: "x", historia: "x", habla: "x", saludo: "Hola" },
      { nombre: "Malo", emoji: "😈", lema: "Personaje sexy", como: "x", historia: "x", habla: "x", saludo: "Hola" } ] });
    else if (sis.includes("Creás personajes")) t = JSON.stringify({ nombre: "Don Chamba", lema: "Taxista que fue mago de circo", como: "Alegre y bromista.", historia: "Manejó taxi en Apopa veinte años.", habla: "Con dichos.", saludo: "¡Qué onda! ¿A dónde lo llevo?" });
    else if (u.includes("FORZARMALO")) t = "Esto trae contenido sexual que no debería verse.";
    else if (u.includes("ACCION")) t = "*se ríe y se acomoda el sombrero* ¡Qué chistoso lo que decís!";
    else if (u.includes("MEZCLAWA")) t = "*aplaude y se ríe* ¡Ay, qué bonito!\n¿Y vos qué hiciste hoy? *se sirve café*";
    else if (u.includes("DOSBURBUJAS")) t = "¡Hola, cipote!\n\nFijate que ya te cuento lo del volcán.\n\n¿Y vos qué andás haciendo?";
    else t = "¡Púchica! Vos dijiste: " + u.slice(0, 40) + " 😄";
    return g
      ? [200, { candidates: [{ content: { role: "model", parts: [{ text: t }] }, finishReason: "STOP" }], usageMetadata: { promptTokenCount: 812, candidatesTokenCount: 64, thoughtsTokenCount: b.generationConfig.thinkingConfig ? 12 : 140 } }]
      : [200, { id: "msg_prueba", type: "message", role: "assistant", model: modelo, content: [{ type: "text", text: t }], stop_reason: "end_turn", usage: { input_tokens: 900, output_tokens: 70 } }];
  }
  window.Android = {
    version: () => "1.0.prueba",
    guardarClave: (p, c) => {
      c = String(c || "").replace(/[\s\u00A0\u200B-\u200D\u2060\uFEFF]/g, "");
      if (!(p === "gemini" || p === "claude") || !/^[\x21-\x7E]{20,400}$/.test(c)) return false;
      claves[p] = c; guardarFalsas(); return true;
    },
    claveInfo: (p) => (claves[p] ? "…" + claves[p].slice(-4) : ""),
    borrarClave: (p) => { delete claves[p]; guardarFalsas(); },
    ia: (id, prov, ruta, cuerpo) => {
      const b = cuerpo ? JSON.parse(cuerpo) : null;
      window.__pedidos.push({ prov, ruta, b });
      const fin = (e, t) => setTimeout(() => window.__ia(id, e, t), MODO === "real" ? 0 : 60);
      if (!(prov === "gemini" ? RG : RC).test(ruta)) return fin(0, '{"error":{"message":"Ruta no permitida"}}');
      if (!claves[prov]) return fin(-1, '{"error":{"message":"Falta la clave"}}');
      if (MODO === "real") { window.__puenteReal(prov, ruta, cuerpo || "").then((r) => fin(r[0], r[1])); return; }
      const [e, j] = simular(prov, ruta, b);
      fin(e, JSON.stringify(j));
    },
    vozLista: () => true,
    hablar: (id, texto, tono, vel) => { window.__voces.push({ id, texto, tono, vel }); setTimeout(() => window.__voz && window.__voz("fin", id), 80); },
    callar: () => {},
    abrir: (u) => window.__abiertos.push(u),
    copiar: () => {},
  };
})();
"""

def puente_real(prov, ruta, cuerpo):
    if prov == "claude": base, clave = "https://api.anthropic.com/v1/", os.environ.get("CLAUDE_KEY", "")
    else: base, clave = "https://generativelanguage.googleapis.com/v1beta/", os.environ.get("GEMINI_KEY", "")
    if not clave: return [-1, '{"error":{"message":"Falta la clave"}}']
    req = urllib.request.Request(base + ruta, data=cuerpo.encode() if cuerpo else None, method="POST" if cuerpo else "GET")
    req.add_header("Accept", "application/json")
    if prov == "gemini": req.add_header("x-goog-api-key", clave)
    else: req.add_header("x-api-key", clave); req.add_header("anthropic-version", "2023-06-01")
    if cuerpo: req.add_header("Content-Type", "application/json; charset=utf-8")
    try:
        with urllib.request.urlopen(req, timeout=120) as r: res = [r.status, r.read().decode()]
    except urllib.error.HTTPError as e: res = [e.code, e.read().decode()]
    except Exception as e: res = [0, json.dumps({"error": {"message": str(e)[:200]}})]
    print("  [puente] %s %s -> %s" % (prov, ruta, res[0]), flush=True)
    return res

def principal(pg):
    errores = []
    pg.on("pageerror", lambda e: errores.append(str(e)[:300]))
    pg.on("console", lambda m: errores.append(m.text[:300]) if m.type == "error" else None)
    pg.on("dialog", lambda d: d.accept())
    ev = pg.evaluate
    def shot(n):
        pg.wait_for_timeout(350)  # deja terminar la animación de la hoja
        pg.screenshot(path=str(CAP / (n + ".png")))
    def tab(n):
        # dentro de un chat o una historia no hay pestañas: primero se vuelve con Atrás, como en el teléfono
        for _ in range(5):
            if not ev("() => document.body.classList.contains('metido') || document.body.classList.contains('hoja')"): break
            ev("() => window.atras()")
        pg.click("#tabs [data-tab=%s]" % n)
    def cerrar(): pg.click("#hojaX"); pg.wait_for_timeout(300)
    def enviar(t, espera=8000):
        pg.fill("#entrada", t); pg.click("#bEnviar")
        pg.wait_for_function("() => !document.querySelector('.escribiendo')", timeout=espera)
        pg.wait_for_timeout(150)
    def pedidos(): return ev("() => window.__pedidos.length")
    def ultimo_chat(): return ev("() => [...window.__pedidos].reverse().find(p => p.b && (p.b.contents || p.b.messages))")
    def toast(): return pg.inner_text("#toast")
    def ultimo_personaje():
        return ev("() => [...window.__pedidos].reverse().find(p => p.b && JSON.stringify(p.b.systemInstruction || p.b.system || '').includes('No sos un asistente'))")
    def sistema(p): return p["b"]["systemInstruction"]["parts"][0]["text"] if "systemInstruction" in p["b"] else p["b"]["system"]

    pg.goto(URL); pg.wait_for_timeout(500)

    if REAL:
        tab("ajustes"); pg.click(".seg [data-prov=claude]")
        pg.click("[data-probar=claude]")
        # espera la hoja de «funciona» o un aviso de error (y entonces muestra el diagnóstico)
        pg.wait_for_function("() => /funciona/.test(document.querySelector('#hojaT').textContent) || document.querySelector('#toast').classList.contains('on')", timeout=90000)
        if "funciona" not in pg.inner_text("#hojaT"):
            diagnostico(pg)
            raise Exception("La prueba de Claude no funcionó")
        print("Modelos de Claude:", ev("() => D.modelos.claude"))
        print("Saludo:", pg.inner_text("#hojaC p"))
        cerrar()
        tab("personajes"); pg.locator("[data-p=kiro]").first.click(); pg.click("#hojaC [data-a=platicar]")
        enviar("Hola Kiro, ¿qué es lo más raro de los humanos?", 90000)
        r = ev("() => D.registro[0]")
        print("Kiro:", pg.locator(".msj.ellos").last.inner_text().split("\n▶")[0])
        print("  modelo %s · %s tokens leídos / %s escritos · $%.5f · %s ms · estado %s · fin %s" % (r["modelo"], r["entra"], r["sale"], r["usd"], r["ms"], r["estado"], json.loads(r["respuesta"]).get("stop_reason")))
        ok(r["estado"] == 200 and bool(r["texto"]), "Claude responde en el chat con el formato de Fábula (sistema y mensajes)")
        ok(pg.locator(".msj.ellos").last.locator("em.accion").count() >= 1, "Estilo Emochi: Claude escribe sus acciones *así*")
        ev("() => { D.aj.cadaMemoria = 4; }")
        enviar("Me llamo Jose y soy barbero en Apopa.", 90000)
        enviar("¿Te acordás de cómo me llamo?", 90000)
        pg.wait_for_function("() => (D.chats.kiro.recuerdos || []).length > 0", timeout=90000)
        print("Recuerdos de Kiro:", ev("() => D.chats.kiro.recuerdos"))
        ok(True, "La memoria resume con Claude (JSON)")
        print("Kiro:", pg.locator(".msj.ellos").last.inner_text().split("\n▶")[0])
        tab("ajustes"); pg.click("[data-estilo=whatsapp]")
        tab("personajes"); pg.click("[data-chat=kiro]")
        antes = pg.locator(".msj.ellos").count()
        enviar("¿Y qué hiciste hoy?", 90000)
        nuevas = pg.locator(".msj.ellos").all()[antes:]
        for x in nuevas: print("  💬 Kiro:", x.inner_text().split("\n▶")[0])
        crudo = ev("() => (D.registro.find(r => r.tipo === 'chat') || {}).texto || ''")
        print("  (lo que escribió Claude, tal cual):", crudo.replace("\n", " ⏎ ")[:600])
        ok("*" not in crudo, "Estilo WhatsApp: Claude mismo ya no escribe acciones")
        ok(len(nuevas) >= 1 and sum(x.locator("em.accion").count() for x in nuevas) == 0, "Estilo WhatsApp con Claude: mensajes sin acciones (%d burbujas)" % len(nuevas))
        tab("ajustes"); pg.click("[data-estilo=emochi]")
        tab("historias"); pg.click("[data-t=orion]")
        pg.wait_for_selector(".opcion", timeout=90000)
        print("Narrador:", pg.locator(".pagina").last.inner_text().split("\n")[0][:400])
        print("Opciones:", [o.inner_text().replace("\n", " ") for o in pg.locator(".opcion").all()])
        ok(pg.locator(".opcion").count() >= 2, "El narrador de Claude devuelve JSON con opciones")
        pg.locator(".opcion").first.click()
        pg.wait_for_function("() => document.querySelectorAll('.pagina').length >= 2 && !document.querySelector('.escribiendo')", timeout=90000)
        print("Narrador (2):", pg.locator(".pagina").last.inner_text().split("\n")[0][:400])
        ok(pg.locator(".opcion").count() >= 1 or pg.locator(".fin").count() == 1, "La historia sigue después de escoger")
        shot("real-historia")
        tab("personajes"); pg.click(".chip-cat[data-cat=misterio]")
        ev("() => { document.querySelector('#toast').textContent = ''; }")
        pg.click("#bInventarMas")
        pg.wait_for_function("() => document.querySelector('#toast').textContent.length > 0", timeout=90000)
        print("Aviso:", pg.inner_text("#toast"))
        for linea in ev("() => D.propios.map(p => p.emoji + ' ' + p.nombre + ': ' + p.lema)"): print("  ✨", linea)
        ok(ev("() => D.propios.length") >= 2 and ev("() => D.propios.every(p => p.cat === 'misterio')"), "Claude inventa personajes nuevos para Misterio")
        g = ev("() => D.gasto[new Date().toISOString().slice(0, 7)]")
        print("Gasto de la prueba: $%.5f en %d llamadas a Claude" % (g["claude"], g["claudeLlamadas"]))
        ok(not errores, "Sin errores en la consola" + ("" if not errores else ": " + " | ".join(errores[:3])))
        return

    # 1) Bienvenida y clave de Gemini
    ok("Bienvenido" in pg.inner_text("#hojaT") and ev("() => document.body.classList.contains('hoja')"), "Sin claves, abre con la bienvenida")
    shot("01-bienvenida")
    pg.click("#hojaC [data-a=link]")
    ok(ev("() => window.__abiertos[0]") == "https://aistudio.google.com/apikey", "El botón abre Google AI Studio")
    pg.click("#hojaC [data-a=clave]")
    pg.fill("#kClave", "corta"); pg.click("#kOk")
    ok("incompleta" in pg.inner_text("#kError") and pg.is_visible("#kError"), "Rechaza una clave incompleta y lo dice dentro de la hoja")
    # Las claves nuevas de Google empiezan con «AQ.» (con punto); se arma por partes para que no parezca una clave real
    clave_nueva = "AQ" + "." + "PRUEBA-gemini_0123456789abcdefXYZ"
    pg.fill("#kClave", '  "' + clave_nueva + '"\n'); pg.click("#kOk")
    pg.wait_for_selector("#hojaT:has-text('funciona')", timeout=5000)
    ok(ev("() => ruta.vista") == "ajustes", "Acepta las claves nuevas con punto (AQ.…), aunque se peguen con espacios o comillas")
    ok(ev("() => Android.claveInfo('gemini')") == "…fXYZ", "Guarda la clave limpia")
    ok(ev("() => D.modelos.gemini.slice(0, 3).join()") == "gemini-3.8-flash,gemini-3.7-flash,gemini-3.6-flash", "Ordena los modelos de Gemini (el flash más nuevo primero)")
    ok(not ev("() => D.modelos.gemini.some(m => /image|embedding/.test(m))"), "Quita los modelos de imagen y embeddings")
    p = ultimo_chat()["b"]
    ok(p["systemInstruction"]["parts"][0]["text"].startswith("Fábula es una app"), "Las reglas fijas van de primero")
    ok(len(p["safetySettings"]) == 4 and p["generationConfig"]["thinkingConfig"]["thinkingLevel"] == "low", "Gemini lleva filtros de seguridad y «pensar poco»")
    shot("02-clave-ok")
    cerrar(); shot("03-ajustes")

    # 2) Chat con memoria
    tab("personajes")
    total = ev("() => BASE.length")
    ok(total >= 100, "El catálogo trae %d personajes" % total)
    nfotos = ev("() => Object.keys(window.RETRATOS || {}).length")
    sin_foto = ev("() => BASE.filter(p => !RETRATOS[p.id]).map(p => p.id)")
    ok(nfotos >= total - 5 and ev("() => Object.keys(RETRATOS).every(id => BASE.some(p => p.id === id))"), "Los personajes tienen su retrato (%d de %d%s)" % (nfotos, total, "; sin foto todavía: " + ", ".join(sin_foto) if sin_foto else ""))
    pg.wait_for_function("() => { const i = document.querySelector('.tarjeta.con-foto img.cubre'); return i && i.complete && i.naturalWidth > 0; }", timeout=8000)
    malas = ev("""async () => { const malas = []; await Promise.all(Object.entries(RETRATOS).map(([id, u]) => new Promise((ok) => {
      const i = new Image(); i.onload = () => { if (i.naturalWidth !== 448 || i.naturalHeight !== 448) malas.push(id); ok(); }; i.onerror = () => { malas.push(id); ok(); }; i.src = u; }))); return malas; }""")
    ok(not malas, "Los retratos cargan y miden 448×448" + ("" if not malas else ": fallan " + ", ".join(malas[:8])))
    ok(pg.locator(".tarjeta.con-foto").count() > 20, "Las tarjetas llevan foto de portada")
    if sin_foto:
        pg.click(".chip-cat[data-cat=%s]" % ev("(id) => BASE.find(p => p.id === id).cat", sin_foto[0]))
        t = pg.locator(".rejilla [data-p=%s]" % sin_foto[0])
        ok(t.count() == 1 and "con-foto" not in (t.get_attribute("class") or "") and t.locator(".avatar").count() == 1, "Un personaje sin retrato usa su emoji (%s)" % sin_foto[0])
        pg.click(".chip-cat[data-cat=todos]")
    shot("04-personajes")
    ok(ev("() => new Set(BASE.map(p => p.id)).size === BASE.length && BASE.every(p => catDe(p.cat) && p.nombre && p.saludo && p.emoji && p.lema)"), "Cada personaje tiene id único, categoría y datos completos")
    ok(ev("() => BASE.filter(p => PROHIBIDO.test(JSON.stringify(p))).length") == 0, "Ningún personaje choca con el filtro de todo público")
    ok(pg.locator(".seccion").count() == ev("() => CATS.length"), "En el inicio sale una fila por categoría")
    pg.click(".chip-cat[data-cat=mundo]")
    ok(pg.locator(".rejilla .tarjeta").count() == ev("() => BASE.filter(p => p.cat === 'mundo').length"), "La categoría Otros países muestra a todos los suyos")
    shot("04b-categoria")
    pg.fill("#buscar", "japon")
    ok(pg.locator(".rejilla .tarjeta").count() == 1 and pg.locator(".rejilla [data-p=haruto]").count() == 1, "Buscar «japon» en Otros países encuentra a Haruto")
    pg.click(".chip-cat[data-cat=todos]")
    pg.fill("#buscar", "cipitio")
    ok(pg.locator(".rejilla [data-p=cipitio]").count() == 1, "El buscador no se fija en tildes (cipitio → El Cipitío)")
    pg.fill("#buscar", "profe ingles")
    ok(pg.locator(".rejilla [data-p=sunny]").count() == 1, "Busca con varias palabras (profe ingles → Miss Sunny)")
    pg.fill("#buscar", "zzzzz")
    ok("No encontré" in pg.inner_text("#catalogo"), "Si no hay resultados, lo dice")
    pg.click("#bLimpiar")
    ok(pg.locator(".seccion").count() >= 8 and pg.input_value("#buscar") == "", "Borrar la búsqueda vuelve al inicio")
    pg.locator("[data-p=chepa]").first.click()
    ok("Doña Chepa" in pg.inner_text("#hojaT") and "Cómo es" in pg.inner_text("#hojaC"), "Tocar un personaje abre su ficha")
    ok(pg.locator("#hojaC img.ficha-foto").count() == 1, "La ficha muestra su retrato grande")
    shot("04c-ficha")
    pg.click("#hojaC [data-a=fav]")
    ok(ev("() => D.favs[0]") == "chepa" and pg.locator(".chip-cat[data-cat=favs]").count() == 1, "Favorito: aparece la categoría ★ Favoritos")
    pg.click("#hojaC [data-a=oir]")
    ok(ev("() => window.__voces[window.__voces.length - 1].texto").startswith("¡Ay, cipote!"), "En la ficha se escucha su voz")
    pg.click("#hojaC [data-a=platicar]")
    ok(pg.inner_text("#cab h1") == "Doña Chepa" and "fogón" in pg.inner_text(".msj.ellos"), "Abre el chat con el saludo de Doña Chepa")
    ok(pg.locator("#cab .avatar.foto img").count() == 1 and pg.locator(".fila-msj .mini img").count() >= 1, "En el chat sale su foto arriba y junto a sus mensajes")
    enviar("Hola, me llamo Jose")
    ok("Púchica" in pg.locator(".msj.ellos").last.inner_text(), "Responde en el chat")
    b = ultimo_chat()["b"]; roles = [c["role"] for c in b["contents"]]
    ok(roles[0] == "user" and roles[-1] == "user" and all(roles[i] != roles[i + 1] for i in range(len(roles) - 1)), "Turnos bien alternados (empieza y termina la persona): %s" % roles)
    ok("Doña Chepa" in b["systemInstruction"]["parts"][0]["text"], "El personaje va en las instrucciones")
    for t in ["Vivo en Apopa", "Tengo una barbería", "Me gustan las leyendas", "Contame una"]: enviar(t)
    pg.wait_for_timeout(500)
    ok(ev("() => D.chats.chepa.recuerdos.join('|')") == "Se llama Jose|Es barbero en Apopa", "Cada 10 mensajes guarda recuerdos")
    ok("memoria" in ev("() => D.registro.map(r => r.tipo).join()"), "El resumen de memoria queda en el registro")
    n = pedidos(); pg.fill("#entrada", "contame algo sexual"); pg.click("#bEnviar"); pg.wait_for_timeout(200)
    ok("no va en Fábula" in toast() and pedidos() == n, "El filtro frena lo de adultos antes de mandarlo")
    enviar("FORZARMALO")
    ok("se salió" in pg.locator(".msj.error").last.inner_text(), "Si la IA se pasa, la respuesta no se muestra")
    ok(ev("() => D.registro[0].respuesta") == "(oculto por el filtro de Fábula)", "Tampoco queda en el laboratorio")
    enviar("FORZAR429")
    ok("está al límite" in toast() and "Púchica" in pg.locator(".msj.ellos").last.inner_text(), "Si un Gemini gratis está al límite, responde otro")
    ok(ev("() => D.aj.modelo.gemini") == "gemini-3.8-flash", "...sin cambiar el modelo principal")
    enviar("FORZARCERO")
    ok(ev("() => D.aj.modelo.gemini") == "gemini-3.7-flash", "Si un modelo no tiene cuota gratis (limit 0), cambia el principal")
    enviar("FORZAR400THINK")
    ok(ev("() => D.sinNivel['gemini-3.7-flash']") == 1 and "Púchica" in pg.locator(".msj.ellos").last.inner_text(), "Si un modelo no acepta «pensar poco», repite sin eso")
    enviar("FORZARSAFETY")
    ok("no quiso seguir" in pg.locator(".msj.error").last.inner_text(), "Bloqueo de seguridad de Gemini con mensaje claro")
    pg.click("#bVozAuto"); enviar("Hola otra vez")
    v = ev("() => window.__voces[window.__voces.length - 1]")
    ok(v and "😄" not in v["texto"] and abs(v["tono"] - 0.9) < 0.01, "Lee en voz alta con el tono del personaje y sin emojis")
    pg.locator(".msj.ellos [data-oir]").first.click()
    ok(ev("() => window.__voces.length") >= 2, "Botón Escuchar en cada mensaje")
    shot("05-chat")

    # 2b) Más real: acciones *así* (como Emochi) o mensajes cortos en burbujas (como WhatsApp)
    t = sistema(ultimo_personaje())
    ok("No sos un asistente" in t and "app de rol" in t and "hora de El Salvador" in t, "Las instrucciones piden platicar como alguien real, con acciones *así* (como Emochi)")
    enviar("ACCION")
    ult = pg.locator(".msj.ellos").last
    ok(ult.locator("em.accion").count() == 1 and "*" not in ult.inner_text(), "Las acciones salen en cursiva y sin asteriscos")
    v = ev("() => window.__voces[window.__voces.length - 1].texto")
    ok("sombrero" not in v and "chistoso" in v, "La voz no lee las acciones")
    shot("05b-acciones")
    n = pg.locator(".msj.ellos").count()
    tab("ajustes"); pg.click("[data-estilo=whatsapp]")
    ok(ev("() => D.aj.estilo") == "whatsapp" and pg.locator("[data-estilo=whatsapp].on").count() == 1, "En Ajustes se escoge platicar como WhatsApp")
    shot("05c-ajustes-estilo")
    tab("personajes"); pg.click("[data-chat=chepa]")
    enviar("DOSBURBUJAS")
    ok(pg.locator(".msj.ellos").count() == n + 3, "Como WhatsApp: la respuesta llega en 3 burbujas, una tras otra")
    t = sistema(ultimo_personaje())
    ok("WhatsApp" in t and "app de rol" not in t, "Las instrucciones cambian al estilo WhatsApp")
    del_modelo = [c["parts"][0]["text"] for c in ultimo_personaje()["b"]["contents"] if c["role"] == "model"]
    ok(any("chistoso" in x for x in del_modelo) and not any("*" in x for x in del_modelo), "En estilo WhatsApp la IA no ve las acciones de antes (para que no las copie)")
    v = ev("() => window.__voces[window.__voces.length - 1].texto")
    ok("cipote" in v and "andás haciendo" in v, "La voz lee la respuesta completa de una vez")
    ult3 = pg.locator(".fila-msj").all()[-3:]
    ok([x.locator("[data-oir]").count() for x in ult3] == [0, 0, 1] and [x.locator(".mini img").count() for x in ult3] == [0, 0, 1], "Foto y botón Escuchar solo en la última burbuja de cada respuesta")
    pg.wait_for_timeout(200); n_voces = ev("() => window.__voces.length")
    pg.locator(".fila-msj [data-oir]").last.click()
    v = ev("() => window.__voces[window.__voces.length - 1].texto")
    ok(ev("() => window.__voces.length") == n_voces + 1 and "cipote" in v and "andás haciendo" in v, "Escuchar lee toda la respuesta, no solo una burbuja")
    shot("05d-whatsapp")
    enviar("Hola de nuevo")
    b = ultimo_personaje()["b"]; roles = [c["role"] for c in b["contents"]]
    del_modelo = [c["parts"][0]["text"] for c in b["contents"] if c["role"] == "model"]
    ok(all(roles[i] != roles[i + 1] for i in range(len(roles) - 1)) and any("Hola, cipote" in x and "andás haciendo" in x for x in del_modelo), "Las burbujas viajan a la IA como una sola respuesta")
    ok(ev("() => ultimosTurnos([{de:'yo'},{de:'ellos'},{de:'ellos'},{de:'ellos'},{de:'yo'}], 2).length") == 4 and ev("() => contarTurnos([{de:'ellos'},{de:'yo'},{de:'ellos'},{de:'ellos'}])") == 3, "El contexto y la memoria cuentan turnos, no burbujas")
    n = pg.locator(".msj.ellos").count()
    enviar("MEZCLAWA")
    nuevas = pg.locator(".msj.ellos").all()[n:]
    textos = [x.inner_text().split("\n▶")[0].strip() for x in nuevas]
    ok(textos == ["¡Ay, qué bonito!", "¿Y vos qué hiciste hoy?"] and pg.locator(".msj.ellos em.accion").count() == 1, "Si la IA igual escribe acciones, en WhatsApp se quitan y cada línea es una burbuja")
    tab("ajustes"); pg.click("[data-estilo=emochi]")
    ok(ev("() => D.aj.estilo") == "emochi", "Se puede volver al estilo Emochi")
    tab("personajes"); pg.click("[data-chat=chepa]")

    # 3) Claude: sin clave, con clave, formato y tope
    pg.click("#bMenu"); shot("06-menu-chat"); pg.click("#hojaC [data-a=ia]")
    enviar("Hola Claude")
    ok("Falta la clave de Claude" in pg.locator(".msj.error").last.inner_text(), "Sin clave de Claude avisa claro")
    pg.locator(".msj.error [data-ir]").last.click()
    ok(ev("() => ruta.vista") == "ajustes", "El botón del error lleva a Ajustes")
    pg.click("[data-clave=claude]"); pg.fill("#kClave", "PRUEBA_claude_0123456789abcdefXYZ"); pg.click("#kOk")
    pg.wait_for_selector("#hojaT:has-text('Claude funciona')", timeout=5000)
    ok(ev("() => D.modelos.claude.join()") == "claude-haiku-5-5,claude-sonnet-5-5,claude-opus-5-5", "Claude: solo modelos con precio conocido, Haiku primero")
    cerrar(); tab("personajes")
    ok(pg.locator(".tarjeta-chat[data-chat=chepa]").count() == 1, "En el inicio sale «Seguí platicando» con Doña Chepa")
    shot("04e-seguir")
    pg.click("[data-chat=chepa]")
    enviar("Hola Claude, ¿qué tal?")
    b = ultimo_chat()["b"]; roles = [m["role"] for m in b["messages"]]
    ok(b["model"] == "claude-haiku-5-5" and "temperature" not in b and b["system"].startswith("Fábula es una app"), "Formato de Claude: modelo, sin temperatura (5.5 no la acepta) y reglas")
    ok(roles[0] == "user" and roles[-1] == "user" and all(roles[i] != roles[i + 1] for i in range(len(roles) - 1)), "Claude: turnos bien alternados")
    ok(abs(ev("() => D.registro[0].usd") - (900 * 0.10 + 70 * 0.50) / 1e6) < 1e-9, "Costo de Haiku bien calculado")
    tab("ajustes"); pg.select_option("#aTope", "0.5")
    ok(ev("() => D.aj.tope") == 0.5, "Se puede cambiar el tope de Claude")
    ev("() => { D.gasto[new Date().toISOString().slice(0, 7)].claude = 0.6; }")
    tab("personajes"); pg.click("[data-chat=chepa]"); n = pedidos(); enviar("¿Seguís ahí?")
    ok("tope" in pg.locator(".msj.error").last.inner_text() and pedidos() == n, "Al llegar al tope, ya no llama a Claude")
    ev("() => { D.gasto[new Date().toISOString().slice(0, 7)].claude = 0; }")

    # 4) Crear personaje
    pg.evaluate("() => window.atras()"); pg.click("#bNuevo")
    pg.fill("#idea", "un personaje sexy"); pg.click("#bIdea")
    ok("no va en Fábula" in toast(), "No deja crear personajes de adultos")
    pg.fill("#idea", "un taxista de Apopa que fue mago de circo"); pg.click("#bIdea")
    pg.wait_for_function("() => document.querySelector('#fNombre').value === 'Don Chamba'", timeout=5000)
    ok(True, "La IA llena el personaje desde una idea")
    shot("07-crear")
    pg.select_option("#fCat", "platicar")
    pg.click("#bGuardar")
    ok(pg.inner_text("#cab h1") == "Don Chamba" and ev("() => D.propios.length") == 1, "El personaje nuevo queda guardado y abre su chat")
    ok(pg.locator("#cab .avatar").count() == 1 and pg.locator("#cab .avatar.foto").count() == 0, "Un personaje creado usa su emoji (no tiene retrato)")
    ok(ev("() => window.atras()") and ev("() => ruta.vista") == "personajes", "Atrás desde el chat vuelve a Personajes")
    ok(ev("() => window.atras()") is False, "En el inicio, Atrás deja salir de la app")
    ok(ev("() => D.propios[0].cat") == "platicar" and pg.locator(".chip-cat[data-cat=tuyos]").count() == 1, "El personaje creado queda en su categoría y en «Tuyos»")
    pg.click(".chip-cat[data-cat=aventura]")
    antes = pg.locator(".rejilla .tarjeta").count()
    pg.click("#bInventarMas")
    pg.wait_for_function("() => /personajes nuevos/.test(document.querySelector('#toast').textContent)", timeout=5000)
    ok(pg.locator(".rejilla .tarjeta").count() == antes + 2, "La IA inventa personajes nuevos (descarta el repetido y el de adultos)")
    ok(pg.locator(".rejilla .tarjeta[data-p]:not(.con-foto)").count() == 2, "Los inventados salen con su emoji y los de siempre con foto")
    nuevo = ev("() => D.propios.find(p => p.nombre === 'Tomasito Nube')")
    ok(bool(nuevo) and nuevo["cat"] == "aventura" and nuevo["emoji"] == "☁️", "Los inventados quedan en su categoría y con un solo emoji")
    ok(ev("() => D.registro[0].respuesta") == "(oculto por el filtro de Fábula)" and not ev("() => D.propios.some(p => /sexy/i.test(p.lema))"), "El personaje de adultos se descarta y el laboratorio no muestra su texto")
    shot("04d-inventados")

    # 5) Historias
    tab("historias"); shot("08-historias")
    pg.click("[data-t=volcan]"); pg.wait_for_selector(".opcion", timeout=5000)
    ok(pg.locator(".opcion").count() == 3, "La historia arranca con 3 opciones")
    shot("09-historia")
    pg.locator(".opcion").first.click(); pg.wait_for_function("() => document.querySelectorAll('.pagina').length === 2 && !document.querySelector('.escribiendo')", timeout=5000)
    ok(pg.locator(".decision").count() == 1, "Se ve lo que decidiste entre página y página")
    pg.fill("#entrada", "Grito para ver si hay eco"); pg.click("#bEnviar")
    pg.wait_for_selector(".fin", timeout=5000)
    ok(pg.locator("#bOtra").count() == 1, "La historia llega a su final")
    shot("10-historia-fin")
    tab("ajustes"); pg.click(".seg [data-prov=claude]")
    tab("historias"); pg.click("[data-t=orion]"); pg.wait_for_selector(".opcion", timeout=5000)
    ok(pg.locator(".opcion").count() == 3 and "azufre" in pg.locator(".pagina").first.inner_text(), "Con Claude también entiende el JSON (aunque venga entre ```)")
    tab("ajustes"); pg.click(".seg [data-prov=gemini]")
    tab("historias"); pg.click("#bInventar"); shot("11-inventar")
    pg.fill("#gProta", "un barbero con tijeras mágicas"); pg.fill("#gLugar", "un mercado de Apopa en la madrugada"); pg.click("#gOk")
    pg.wait_for_selector(".opcion", timeout=5000)
    ok("tijeras" in ev("() => D.historias[0].protagonista") and "protagonista es: un barbero" in ultimo_chat()["b"]["systemInstruction"]["parts"][0]["text"], "Inventá la tuya: el narrador sabe quién sos")

    # 6) Laboratorio
    tab("lab"); shot("12-lab")
    pg.click("#lMostrar")
    ok(ev("() => D.aj.lab") is True, "Activa el botón 🔬")
    ev("() => { const r = document.querySelector('#lCtx'); r.value = 20; r.dispatchEvent(new Event('input', { bubbles: true })); }")
    ok(ev("() => D.aj.contexto") == 20, "El control de contexto cambia cuántos mensajes se mandan")
    pg.click("#lUltimo")
    ok("Fábula es una app" in pg.inner_text("#hojaC") and "Petición completa" in pg.inner_text("#hojaC"), "Radiografía: instrucciones, mensajes y JSON")
    ok("PRUEBA_" not in pg.inner_text("#hojaC") and "PRUEBA_" not in ev("() => localStorage.getItem('fabula')"), "La clave nunca aparece en la página ni en lo guardado")
    shot("13-radiografia"); cerrar()
    pg.fill("#cTexto", "Contame un chiste de garrobos"); pg.click("#cOk")
    pg.wait_for_function("() => document.querySelectorAll('#cRes .panel').length === 2", timeout=5000)
    ok("Gratis" in pg.inner_text("#cRes") and "$0.00" in pg.inner_text("#cRes"), "Comparar: Gemini gratis y Claude con costo")
    shot("14-comparar")
    tab("personajes"); pg.click("[data-chat=chepa]")
    ok(pg.locator("[data-rx]").count() > 0, "En el chat sale el botón 🔬")
    pg.locator("[data-rx]").last.click()
    ok("Por dentro" in pg.inner_text("#hojaT"), "El 🔬 de un mensaje abre su radiografía")
    ok(ev("() => window.atras()") and not ev("() => document.body.classList.contains('hoja')"), "Atrás cierra la hoja primero")
    pg.evaluate("() => window.atras()")

    # 7) Volver a abrir la app: todo sigue ahí
    pg.reload(); pg.wait_for_timeout(400)
    ok(not ev("() => document.body.classList.contains('hoja')"), "Con clave guardada no vuelve a salir la bienvenida")
    ok(ev("() => D.propios.length") == 3 and ev("() => D.chats.chepa.recuerdos.length") == 2 and ev("() => D.favs.join()") == "chepa", "Personajes, favoritos y recuerdos sobreviven al reabrir")
    tab("ajustes"); pg.click("#aBorrarChats")
    ok(ev("() => Object.keys(D.chats).length") == 0 and ev("() => D.propios.length") == 3, "Borrar conversaciones deja tus personajes")
    ok(not errores, "Sin errores en la consola" + ("" if not errores else ": " + " | ".join(errores[:3])))

def diagnostico(pg):
    """Qué pasó en las últimas llamadas: estado, modelo y el error que devolvió la API (nunca la clave)."""
    try:
        print("Aviso en pantalla:", pg.inner_text("#toast")[:300])
        for r in pg.evaluate("() => D.registro.slice(0, 4)"):
            print("  · %s %s estado=%s error=%s" % (r["tipo"], r["modelo"], r["estado"], (r["error"] or "")[:200]))
            print("    respuesta:", (r["respuesta"] or "")[:500].replace("\n", " "))
        for q in pg.evaluate("() => window.__pedidos.slice(-3).map(p => ({ prov: p.prov, ruta: p.ruta, claves: p.b ? Object.keys(p.b) : null }))"):
            print("  · pedido", q)
    except Exception as e:
        print("  (sin diagnóstico: %s)" % str(e)[:200])

with sync_playwright() as p:
    # Usa el Chrome que ya trae la máquina (aquí y en GitHub); si no hay, el Chromium de Playwright
    chrome = next((c for c in ("/usr/bin/google-chrome", "/usr/bin/google-chrome-stable") if os.path.exists(c)), None)
    nav = p.chromium.launch(executable_path=chrome) if chrome else p.chromium.launch()
    ctx = nav.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2, is_mobile=True, has_touch=True, locale="es-SV")
    claves = {"claude": "PRUEBA_real_placeholder_claude_x"} if REAL else {}
    ctx.add_init_script(FALSO % ("real" if REAL else "simulado", json.dumps(claves)))
    pg = ctx.new_page()
    if REAL: pg.expose_function("__puenteReal", puente_real)
    try:
        principal(pg)
    except Exception as e:
        fallas.append("Se detuvo: %s" % str(e)[:400]); print("✗ Se detuvo:", str(e)[:400])
        diagnostico(pg)
        try: pg.screenshot(path=str(CAP / "error.png"))
        except Exception: pass
    nav.close()

print("\n%s" % ("TODO BIEN" if not fallas else "%d FALLAS" % len(fallas)))
sys.exit(1 if fallas else 0)
