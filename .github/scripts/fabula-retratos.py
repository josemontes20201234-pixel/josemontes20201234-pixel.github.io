# Hace los retratos de Fábula con FLUX.1 [schnell] a través del trabajador temporal «fabula-retratos».
# Entradas por entorno: CLAVE (clave de un solo uso del trabajador), SOLO (ids separados por coma),
# REHACER ("true" para volver a hacer los que ya existen), SEMILLA (número para variar).
# Guarda WebP de 448×448 en fabula/app/src/main/assets/retratos/ y el índice retratos.js. Nunca imprime la clave.
import concurrent.futures as cf, hashlib, io, json, os, subprocess, sys, time, urllib.request, urllib.error
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parents[2]
ASSETS = RAIZ / "fabula/app/src/main/assets"
DESTINO = ASSETS / "retratos"
DESTINO.mkdir(parents=True, exist_ok=True)
URL = os.environ.get("URL_RETRATOS", "https://fabula-retratos.merakibarbershop.workers.dev/")
CLAVE = os.environ["CLAVE"]
SOLO = [x.strip() for x in os.environ.get("SOLO", "").split(",") if x.strip()]
REHACER = os.environ.get("REHACER", "").lower() == "true"
SEMILLA = int(os.environ.get("SEMILLA") or 0)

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

pendientes = [i for i in ids if i in desc and (not SOLO or i in SOLO) and (REHACER or not (DESTINO / (i + ".webp")).exists())]
print(f"Personajes: {len(ids)} · por hacer: {len(pendientes)}", flush=True)

def pedir(cuerpo):
    req = urllib.request.Request(URL, data=json.dumps(cuerpo).encode(), method="POST",
                                 headers={"content-type": "application/json", "x-clave": CLAVE})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()

# El trabajador recién publicado tarda unos segundos en responder
for intento in range(30):
    try:
        urllib.request.urlopen(urllib.request.Request(URL, method="GET"), timeout=20)
    except urllib.error.HTTPError as e:
        if e.code == 403: break   # ya responde (y pide la clave)
    except Exception:
        pass
    time.sleep(4)
else:
    sys.exit("El trabajador de retratos no respondió")

agotado = False
def hacer(pid):
    global agotado
    if agotado: return pid, "saltado"
    semilla = int(hashlib.sha256(pid.encode()).hexdigest()[:7], 16) + SEMILLA
    cuerpo = {"prompt": desc[pid] + ". " + estilo, "steps": 4, "seed": semilla}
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
            txt = e.read().decode(errors="replace")[:200]
            if e.code == 429 or "neuron" in txt.lower() or "allocation" in txt.lower() or "limit" in txt.lower():
                agotado = True
                return pid, "cuota del día agotada: " + txt
            err = f"{e.code} {txt}"
        except Exception as e:
            err = str(e)[:200]
        time.sleep(3 * (intento + 1))
    return pid, "falló: " + err

hechos, fallas = [], []
with cf.ThreadPoolExecutor(max_workers=4) as ex:
    for pid, estado in ex.map(hacer, pendientes):
        print(f"  {pid}: {estado}", flush=True)
        (hechos if estado == "listo" else fallas).append(pid)

# Índice para la app: id → archivo, con huella para que el teléfono no use una foto vieja
indice = {}
for f in sorted(DESTINO.glob("*.webp")):
    h = hashlib.sha256(f.read_bytes()).hexdigest()[:8]
    indice[f.stem] = f"retratos/{f.name}?v={h}"
(DESTINO / "retratos.js").write_text("/* Fábula · retratos hechos con FLUX.1 [schnell] (Workers AI). Lo genera .github/scripts/fabula-retratos.py */\n"
                                     "var RETRATOS = " + json.dumps(indice, ensure_ascii=False, indent=0) + ";\n")
peso = sum(f.stat().st_size for f in DESTINO.glob("*.webp")) / 1e6
print(f"\nListos ahora: {len(hechos)} · con problema: {len(fallas)} · retratos en total: {len(indice)} ({peso:.1f} MB)")
if fallas: print("Con problema:", ", ".join(fallas))
