# Genera obtainium/index.html: una página para agregar las apps de Jose a Obtainium con un toque.
# Obtainium lee los releases de este repo; la versión sale del título del release («Fábula 1.0.12»).
# Para agregar una app nueva: sumala a APPS y corré  python .github/scripts/obtainium-pagina.py
import html, json, re, urllib.parse
from pathlib import Path

REPO = "https://github.com/josemontes20201234-pixel/josemontes20201234-pixel.github.io"
APPS = [  # id del paquete, nombre (igual que en el título del release), archivo APK, para qué sirve
    ("com.josemontes.crm",      "Meraki CRM",      "meraki-crm.apk",      "Clientes, caja y redes de Meraki"),
    ("com.josemontes.fabula",   "Fábula",          "fabula.apk",          "Personajes e historias con IA"),
    ("com.josemontes.mateo",    "Mateo",           "mateo.apk",           "La burbuja que mira tu pantalla"),
    ("com.josemontes.launcher", "Meraki Launcher", "meraki-launcher.apk", "Tu pantalla de inicio"),
    ("com.josemontes.panel",    "Meraki Panel",    "meraki-panel.apk",    "Panel del launcher"),
    ("com.josemontes.enfoque",  "Meraki Enfoque",  "meraki-enfoque.apk",  "Tareas y hábitos"),
    ("com.josemontes.lobo",     "Operación Lobo",  "operacion-lobo.apk",  "Tu juego 3D"),
]

def config(i, nombre, apk):
    ajustes = {
        "includePrereleases": False,
        "fallbackToOlderReleases": True,             # varias apps en un mismo repo: busca el release de esta
        "filterReleaseTitlesByRegEx": "^" + nombre + r" \d+\.\d+\.\d+$",
        "verifyLatestTag": False,
        "useLatestAssetDateAsReleaseDate": True,
        "releaseTitleAsVersion": True,
        "versionExtractionRegEx": r"\d+\.\d+\.\d+",
        "matchGroupToUse": "",
        "versionDetection": True,                     # compara con la versión instalada (1.0.N)
        "trackOnly": False,
        "apkFilterRegEx": "^" + re.escape(apk) + "$",
        "invertAPKFilter": False,
        "autoApkFilterByArch": False,
    }
    return {"id": i, "url": REPO, "author": "Jose", "name": nombre, "preferredApkIndex": 0,
            "additionalSettings": json.dumps(ajustes, ensure_ascii=False)}

def enlace(accion, datos):
    return "obtainium://" + accion + "/" + urllib.parse.quote(json.dumps(datos, ensure_ascii=False, separators=(",", ":")), safe="")

todas = enlace("apps", [config(i, n, a) for i, n, a, _ in APPS])
filas = "\n".join(
    f'<li><div><b>{html.escape(n)}</b><span>{html.escape(d)}</span></div>'
    f'<a class="chico" href="{html.escape(enlace("app", config(i, n, a)))}">Agregar</a></li>'
    for i, n, a, d in APPS)

pagina = f"""<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<title>Tus apps en Obtainium</title>
<style>
:root{{--fondo:#12100d;--tarjeta:#1c1915;--borde:#332d24;--oro:#d4a94f;--texto:#f3ece0;--tenue:#b3a894}}
*{{box-sizing:border-box}}
body{{margin:0;background:var(--fondo);color:var(--texto);font:17px/1.5 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;padding:28px 18px 48px;max-width:560px;margin-inline:auto}}
h1{{font-family:Georgia,"Times New Roman",serif;font-weight:600;font-size:30px;line-height:1.15;margin:0 0 8px}}
p{{margin:0 0 12px;color:var(--tenue)}}
ol{{list-style:none;padding:0;margin:22px 0;counter-reset:paso}}
ol>li{{counter-increment:paso;background:var(--tarjeta);border:1px solid var(--borde);border-radius:16px;padding:16px 16px 18px 58px;margin:0 0 12px;position:relative}}
ol>li::before{{content:counter(paso);position:absolute;left:16px;top:15px;width:28px;height:28px;border-radius:50%;background:var(--oro);color:#1a1408;font-weight:700;display:grid;place-items:center;font-size:15px}}
h2{{font-size:18px;margin:0 0 4px}}
.boton{{display:block;text-align:center;background:var(--oro);color:#1a1408;font-weight:700;text-decoration:none;border-radius:12px;padding:14px 16px;margin-top:12px;font-size:17px}}
.boton.claro{{background:transparent;color:var(--oro);border:1.5px solid var(--oro)}}
.boton:focus-visible,.chico:focus-visible{{outline:3px solid #fff;outline-offset:2px}}
code{{background:#2a251e;border-radius:6px;padding:1px 6px;font-size:15px;color:var(--texto)}}
ul{{list-style:none;padding:0;margin:10px 0 0}}
ul li{{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:10px 0;border-top:1px solid var(--borde)}}
ul li div{{display:flex;flex-direction:column}}
ul li span{{color:var(--tenue);font-size:14px}}
.chico{{flex:none;color:var(--oro);border:1px solid var(--oro);border-radius:999px;padding:6px 14px;text-decoration:none;font-size:15px;font-weight:600}}
.nota{{font-size:15px;margin-top:18px}}
</style>
</head>
<body>
<h1>Tus apps en Obtainium</h1>
<p>Obtainium te avisa cuando sale una versión nueva de tus apps y la instala con un toque. Ya no necesitás que te mande el link.</p>
<ol>
<li><h2>Instalá Obtainium</h2>
<p>Abrí este enlace, bajá el archivo <code>app-arm64-v8a-release.apk</code> e instalalo.</p>
<a class="boton claro" href="https://github.com/ImranR98/Obtainium/releases/latest">Bajar Obtainium</a></li>
<li><h2>Agregá tus apps</h2>
<p>Tocá el botón: se abre Obtainium con la lista de tus {len(APPS)} apps. Tocá <b>Importar</b>.</p>
<a class="boton" href="{html.escape(todas)}">Agregar mis {len(APPS)} apps</a></li>
<li><h2>Listo</h2>
<p>Cuando yo publique una versión nueva, Obtainium te avisa. Entrás y tocás <b>Actualizar</b>.</p></li>
</ol>
<h2>Una por una</h2>
<p>Por si preferís agregar solo algunas:</p>
<ul>
{filas}
</ul>
<p class="nota">La primera vez, Android te va a pedir permiso para que Obtainium instale apps: dáselo. Si Obtainium te ofrece usar Shizuku, decile que no; no hace falta.</p>
</body>
</html>
"""
destino = Path(__file__).resolve().parents[2] / "obtainium" / "index.html"
destino.write_text(pagina)
print("Página lista:", destino, "·", len(pagina), "caracteres")
