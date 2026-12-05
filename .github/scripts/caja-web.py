"""Publica Meraki Caja en la web (josemontes20201234-pixel.github.io/caja/).

Es la misma página del Meraki CRM (crm/app/src/main/assets/index.html) en «modo caja»:
solo la pestaña Caja, para usarla en el teléfono, la tablet o la compu con la cuenta de la barbería.
Corre en el flujo crm.yml cada vez que cambia el CRM, así las dos quedan iguales.
"""
import os
import shutil

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
ORIGEN = os.path.join(RAIZ, "crm", "app", "src", "main", "assets")
DESTINO = os.path.join(RAIZ, "caja")

html = open(os.path.join(ORIGEN, "index.html"), encoding="utf-8").read()
extra = ('<meta name="meraki-modo" content="caja">\n<meta name="robots" content="noindex">\n'
         '<link rel="manifest" href="manifest.webmanifest">\n<link rel="apple-touch-icon" href="../icon-192.png">\n'
         '<meta name="apple-mobile-web-app-capable" content="yes">\n<meta name="apple-mobile-web-app-title" content="Meraki Caja">\n')
CHARSET = '<meta charset="utf-8">'
assert html.count(CHARSET) == 1 and html.count("<title>Meraki CRM</title>") == 1
html = html.replace(CHARSET, CHARSET + "\n" + extra.rstrip("\n"), 1).replace("<title>Meraki CRM</title>", "<title>Meraki Caja</title>", 1)
os.makedirs(DESTINO, exist_ok=True)
open(os.path.join(DESTINO, "index.html"), "w", encoding="utf-8").write(html)
shutil.copyfile(os.path.join(ORIGEN, "refs.js"), os.path.join(DESTINO, "refs.js"))
print("Meraki Caja web al día")
