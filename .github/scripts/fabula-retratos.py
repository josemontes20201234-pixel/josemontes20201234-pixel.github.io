# Hace los retratos de Fábula con FLUX.1 [schnell] (Workers AI, cuota gratis de Cloudflare: 10,000 neuronas en 24 horas, compartida con Leo):
# por el trabajador temporal «fabula-retratos» o, si Cloudflare no deja llegar a él, por la API de Workers AI.
# Entradas por entorno: CLAVE (clave de un solo uso del trabajador), SOLO (ids separados por coma),
# REHACER ("true" para volver a hacer los que ya existen: cada vez sale una foto distinta), CF_TOKEN y CF_CUENTA (plan B).
# Guarda WebP de 448×448 en fabula/app/src/main/assets/retratos/ y el índice retratos.js. Nunca imprime claves.
#   python fabula-retratos.py --indice   -> solo rehace el índice con las fotos que ya hay
import base64, concurrent.futures as cf, io, json, os, subprocess, sys, time, urllib.request, urllib.error
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parents[2]
ASSETS = RAIZ / "fabula/app/src/main/assets"
DESTINO = ASSETS / "retratos"
DESTINO.mkdir(parents=True, exist_ok=True)
URL = os.environ.get("URL_RETRATOS", "https://fabula-retratos.merakibarbershop.workers.dev/")
SOLO_INDICE = "--indice" in sys.argv
# Cloudflare bloquea la firma de Python por defecto («error code: 1010»): nos presentamos con nombre propio
UA = "Mozilla/5.0 (compatible; FabulaRetratos/1.0; +https://github.com/josemontes20201234-pixel)"
# Plan B: la API de Workers AI con el token de Cloudflare (si tiene permiso de Workers AI)
CF_TOKEN, CF_CUENTA = os.environ.get("CF_TOKEN", ""), os.environ.get("CF_CUENTA", "")
MODELO = "@cf/black-forest-labs/flux-1-schnell"
CLAVE = "" if SOLO_INDICE else os.environ["CLAVE"]
SOLO = [x.strip() for x in os.environ.get("SOLO", "").split(",") if x.strip()]
REHACER = os.environ.get("REHACER", "").lower() == "true"

desc = json.loads((RAIZ / "fabula/retratos/descripciones.json").read_text())
estilo = desc.pop("_estilo")

# Los personajes del catálogo, leídos de los mismos archivos que usa la app
js = "const vm=require('vm'),fs=require('fs');const c={};vm.createContext(c);" \
     "for(const f of ['categorias','sv','mundo','aventura','fantasia','misterio','scifi','aprender','platicar'])" \
     "vm.runInContext(fs.readFileSync(process.argv[1]+'/'+f+'.js','utf8'),c);" \
     "console.log(JSON.stringify(c.PERSONAJES.map(p=>p.id)))"
ids = json.loads(subprocess.check_output(["node", "-e", js, str(ASSETS / "personajes")]))
sin = [i for i in ids if i not in desc]
if sin: print("Personajes sin descripción (no se hacen):", ", ".join(sin))

pendientes = [] if SOLO_INDICE else [i for i in ids if i in desc and (not SOLO or i in SOLO) and (REHACER or not (DESTINO / (i + ".webp")).exists())]
# Tope por corrida: la cuota gratis de Workers AI (10,000 neuronas en 24 horas) la comparte Leo para escuchar audios.
# Cada retrato gastó unas 160 neuronas, así que 30 dejan más de la mitad libre para Leo.
MAXIMO = int(os.environ.get("MAXIMO") or 30)
if len(pendientes) > MAXIMO:
    print(f"Hoy solo se hacen {MAXIMO} de {len(pendientes)} (para dejarle cuota a Leo); el resto, en otra corrida 24 horas después.")
    pendientes = pendientes[:MAXIMO]
print(f"Personajes: {len(ids)} · por hacer: {len(pendientes)}", flush=True)

def por_trabajador(cuerpo):
    req = urllib.request.Request(URL, data=json.dumps(cuerpo).encode(), method="POST",
                                 headers={"content-type": "application/json", "x-clave": CLAVE, "user-agent": UA})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()

def por_api(cuerpo):
    req = urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{CF_CUENTA}/ai/run/{MODELO}",
                                 data=json.dumps(cuerpo).encode(), method="POST",
                                 headers={"content-type": "application/json", "authorization": "Bearer " + CF_TOKEN, "user-agent": UA})
    with urllib.request.urlopen(req, timeout=120) as r:
        return base64.b64decode(json.loads(r.read())["result"]["image"])

def leer_error(e):
    try: return e.read().decode(errors="replace")[:200]
    except Exception: return ""

pedir = None
if not SOLO_INDICE:
    # El trabajador recién publicado tarda unos segundos: responde 403 con «no» cuando ya está (pide la clave)
    motivo = ""
    for intento in range(30):
        try:
            urllib.request.urlopen(urllib.request.Request(URL, method="GET", headers={"user-agent": UA}), timeout=20)
        except urllib.error.HTTPError as e:
            cuerpo = leer_error(e)
            if e.code == 403 and cuerpo.strip() == "no": pedir = por_trabajador; break
            motivo = f"{e.code} {cuerpo}"
            if "error code: 10" in cuerpo: break   # bloqueo de Cloudflare: esperar no sirve
        except Exception as e:
            motivo = str(e)[:200]
        time.sleep(4)
    if pedir: print("Usando el trabajador temporal", flush=True)
    else:
        print("El trabajador no está disponible (" + motivo + "); pruebo la API de Workers AI", flush=True)
        if CF_TOKEN and CF_CUENTA:
            try:
                prueba = por_api({"prompt": "a red apple on a wooden table, photo", "steps": 1})
                Image.open(io.BytesIO(prueba)).verify()
                pedir = por_api; print("Usando la API de Workers AI", flush=True)
            except urllib.error.HTTPError as e:
                print("La API tampoco: %s %s" % (e.code, leer_error(e)), flush=True)
            except Exception as e:
                print("La API tampoco: %s" % str(e)[:200], flush=True)
        if not pedir: sys.exit("No hay cómo hacer los retratos (ni trabajador ni API)")

agotado = False   # cuota del día agotada, bloqueo de Cloudflare o pedido inválido: no seguir intentando
def hacer(pid):
    global agotado
    if agotado: return pid, "saltado"
    cuerpo = {"prompt": desc[pid] + ". " + estilo, "steps": 4}   # FLUX schnell en Workers AI solo acepta prompt y steps
    err = ""
    for intento in range(4):
        try:
            datos = pedir(cuerpo)
            im = Image.open(io.BytesIO(datos)).convert("RGB")
            lado = min(im.size)
            x, y = (im.width - lado) // 2, (im.height - lado) // 2
            im = im.crop((x, y, x + lado, y + lado)).resize((448, 448), Image.LANCZOS)
            im.save(DESTINO / (pid + ".webp"), "WEBP", quality=80, method=6)
            return pid, "listo"
        except urllib.error.HTTPError as e:
            txt = leer_error(e)
            if e.code == 429 or any(x in txt.lower() for x in ("neuron", "allocation", "daily", "error code: 1010", "5006", "not allowed")):
                agotado = True
                return pid, "detenido: %s %s" % (e.code, txt)
            err = f"{e.code} {txt}"   # p. ej. 404 «error code: 1042» mientras el trabajador nuevo llega a todos los servidores: se reintenta
        except Exception as e:
            err = str(e)[:200]
        time.sleep(4 * (intento + 1))
    return pid, "falló: " + err

hechos, fallas = [], []
with cf.ThreadPoolExecutor(max_workers=4) as ex:
    for pid, estado in ex.map(hacer, pendientes):
        print(f"  {pid}: {estado}", flush=True)
        (hechos if estado == "listo" else fallas).append(pid)

# Índice para la app: qué personajes tienen retrato (las fotos van dentro del APK)
indice = {f.stem: "retratos/" + f.name for f in sorted(DESTINO.glob("*.webp"))}
(DESTINO / "retratos.js").write_text("/* Fábula · retratos hechos con FLUX.1 [schnell] (Workers AI). Lo genera .github/scripts/fabula-retratos.py */\n"
                                     "var RETRATOS = " + json.dumps(indice, ensure_ascii=False, indent=0) + ";\n")
peso = sum(f.stat().st_size for f in DESTINO.glob("*.webp")) / 1e6
print(f"\nListos ahora: {len(hechos)} · con problema: {len(fallas)} · retratos en total: {len(indice)} ({peso:.1f} MB)")
if fallas: print("Con problema:", ", ".join(fallas))
if pendientes and not hechos: sys.exit("No salió ningún retrato")
