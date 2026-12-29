"""Datos de Meraki para agentes de IA (ChatGPT, Gemini, Meta AI…), al día según la fecha.

Actualiza en la página de Meraki (meraki/):
  - index.html: el bloque JSON-LD (BarberShop) con los precios de cada servicio, el link de citas
    y la Semana Aniversario mientras dure; y la lista de servicios en el HTML, para quien no corre JavaScript.
  - llms.txt: un resumen en texto para agentes (merakibarbershop.com/llms.txt).

Los precios salen de meraki/meraki.js (ACTUALES y NUEVOS), la misma fuente que usa la página.
Las fechas son las mismas que usan la página y Leo. Corre cada día con el flujo meraki-datos.yml.
Para probar otra fecha: HOY=2026-12-15 python3 .github/scripts/meraki-datos.py
"""
import json
import os
import re
from datetime import datetime, timedelta, timezone

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "meraki")
INDEX = os.path.join(RAIZ, "index.html")
JS = os.path.join(RAIZ, "meraki.js")
LLMS = os.path.join(RAIZ, "llms.txt")

WEB = "https://merakibarbershop.com/"
CITAS = WEB + "citas/"
WHATSAPP = "+503 6061-8603"
MAPA = "https://maps.app.goo.gl/ztvWChtwbf371wTP6"
CAMBIO_PRECIOS = "2026-12-15"       # entran los precios nuevos
ANUNCIO_PRECIOS = "2026-12-08"      # desde aquí ya se pueden anunciar (igual que Leo)
TARJETA_RESPETA_HASTA = "2027-01-31"
ANIVERSARIO = ("2026-12-08", "2026-12-13")
ANIVERSARIO_AVISO = "2026-12-01"    # la página lo anuncia desde el 1 de diciembre
REFERIDOS_HASTA = "2026-12-31"
DOMICILIO = "Servicio a domicilio, se agenda por WhatsApp: en Apopa se suma $5.00 por visita a los servicios, y en Nejapa y Tonacatepeque $8.00 por visita. En San Salvador, Santa Tecla y eventos como bodas: $15.00 por persona, mínimo 2 personas (Jose confirma la hora)."  # Jose, 26 dic 2026

# Líneas y diseños (Jose, 28 dic 2026): extras que se suman al corte. Los mismos en Leo (leo/src/index.js, EXTRAS).
EXTRAS = [("Corte de ceja", 1.25), ("Líneas clásicas", 2), ("Diseño básico", 3), ("Freestyle intermedio", 4.5), ("Arte VIP (3D/sombras)", 6.5)]

hoy = os.environ.get("HOY") or datetime.now(timezone(timedelta(hours=-6))).strftime("%Y-%m-%d")


def lista_js(nombre, js):
    m = re.search(r"var " + nombre + r" = (\[.*?\]);", js, re.S)
    if not m:
        raise SystemExit("No encontré " + nombre + " en meraki.js")
    return json.loads(m.group(1))


def precio(n):
    return "$" + format(n, ".2f")


def corto(n):
    return "$" + (str(int(n)) if n == int(n) else format(n, ".2f"))


def fecha_larga(ymd):
    meses = ["enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
             "septiembre", "octubre", "noviembre", "diciembre"]
    a, m, d = (int(x) for x in ymd.split("-"))
    return f"{d} de {meses[m - 1]} de {a}"


js = open(JS, encoding="utf-8").read()
ACTUALES, NUEVOS = lista_js("ACTUALES", js), lista_js("NUEVOS", js)
vigentes = NUEVOS if hoy >= CAMBIO_PRECIOS else ACTUALES
html = open(INDEX, encoding="utf-8").read()

# ---------- JSON-LD ----------
m = re.search(r'(<script type="application/ld\+json">)(.*?)(</script>)', html, re.S)
if not m:
    raise SystemExit("No encontré el JSON-LD en index.html")
datos = json.loads(m.group(2))
valores = [s[1] for s in vigentes]
datos["priceRange"] = corto(min(valores)) + " - " + corto(max(valores))
datos["areaServed"] = ["Apopa", "Nejapa", "Tonacatepeque"]
ofertas = [{
    "@type": "Offer",
    "itemOffered": {"@type": "Service", "name": s[0], "description": s[2]},
    "price": format(s[1], ".2f"),
    "priceCurrency": "USD",
} for s in vigentes]
ofertas.append({
    "@type": "Offer",
    "itemOffered": {"@type": "Service", "name": "Servicio a domicilio",
                    "description": "Corte en tu casa en Apopa, Nejapa o Tonacatepeque, y en San Salvador, Santa Tecla o para eventos. Se agenda por WhatsApp."},
    "priceSpecification": {"@type": "PriceSpecification", "minPrice": "5.00", "maxPrice": "8.00", "priceCurrency": "USD",
                           "description": "Costo extra por visita que se suma a los servicios: $5.00 en Apopa y $8.00 en Nejapa y Tonacatepeque. En San Salvador, Santa Tecla y eventos como bodas: $15.00 por persona, mínimo 2 personas."},
})
ofertas += [{
    "@type": "Offer",
    "itemOffered": {"@type": "Service", "name": n, "description": "Extra de líneas y diseños que se suma al precio del corte."},
    "price": format(p, ".2f"),
    "priceCurrency": "USD",
} for n, p in EXTRAS]
datos["hasOfferCatalog"] = {"@type": "OfferCatalog", "name": "Servicios de Meraki Barbershop", "itemListElement": ofertas}
datos["potentialAction"] = {
    "@type": "ReserveAction",
    "name": "Apartar cita",
    "target": {"@type": "EntryPoint", "urlTemplate": CITAS, "inLanguage": "es",
               "actionPlatform": ["https://schema.org/DesktopWebPlatform", "https://schema.org/MobileWebPlatform"]},
    "result": {"@type": "Reservation", "name": "Cita en Meraki Barbershop"},
}
if ANIVERSARIO_AVISO <= hoy <= ANIVERSARIO[1]:
    datos["event"] = {
        "@type": "Event",
        "name": "Semana Aniversario Meraki",
        "description": "Meraki cumple un año en su local. Con cada visita, un boleto para la rifa de un Servicio full detalle el domingo 13 de diciembre.",
        "startDate": ANIVERSARIO[0], "endDate": ANIVERSARIO[1],
        "eventStatus": "https://schema.org/EventScheduled",
        "eventAttendanceMode": "https://schema.org/OfflineEventAttendanceMode",
        "location": {"@type": "Place", "name": "Meraki Barbershop", "address": datos.get("address")},
        "url": WEB + "aniversario/",
    }
else:
    datos.pop("event", None)
bloque = "\n" + json.dumps(datos, ensure_ascii=False, indent=2) + "\n"
html = html[:m.start(2)] + bloque + html[m.end(2):]

# ---------- lista de servicios en el HTML ----------
# Diseño nuevo (dic 2026): cada tarjeta es <li data-servicio="N"> con su <h3 data-nombre> y su <span data-precio>.
# Solo se cambian el nombre y el precio de cada tarjeta; el resto del diseño queda igual.
cambiadas = 0
for i, s in enumerate(vigentes):
    patron = r'(<li data-servicio="' + str(i) + r'"[^>]*>.*?<h3 data-nombre[^>]*>)(.*?)(</h3>.*?<span data-precio[^>]*>)(.*?)(</span>)'
    html, k = re.subn(patron, lambda x: x.group(1) + s[0] + x.group(3) + precio(s[1]) + x.group(5),
                      html, count=1, flags=re.S)
    cambiadas += k
if not cambiadas:
    raise SystemExit("No encontré las tarjetas de servicios (data-servicio) en index.html")
for i, (n, p) in enumerate(EXTRAS):  # la sección «Líneas y diseños»: nombre y precio de cada extra
    html = re.sub(r'(<span data-extra-nombre="' + str(i) + r'"[^>]*>)(.*?)(</span>)', lambda x: x.group(1) + n + x.group(3), html, count=1)
    html = re.sub(r'(<span data-extra="' + str(i) + r'"[^>]*>)(.*?)(</span>)', lambda x: x.group(1) + "+" + precio(p) + x.group(3), html, count=1)
open(INDEX, "w", encoding="utf-8").write(html)

# ---------- llms.txt ----------
L = [
    "# Meraki Barbershop",
    "",
    "> Barbería premium en Apopa, San Salvador, El Salvador. Cortes clásicos y modernos elegidos con visagismo "
    "(según la forma de tu cara), diseño de barba y Ritual Meraki Spa. Atiende Jose, el barbero y dueño.",
    "",
    "## Para apartar cita",
    f"- Citas en línea, confirmadas al instante: {CITAS}",
    f"- WhatsApp: {WHATSAPP} (https://wa.me/50360618603)",
    "- Horario: martes a domingo, de 6:00 a. m. a 5:00 p. m. Lunes cerrado. De 12:00 a 1:00 p. m. no hay citas (almuerzo).",
    "- Citas de una hora, hasta 14 días adelante y con al menos una hora de aviso.",
    "- Dirección: 1a Calle Poniente, Apopa, San Salvador, en el Mercado Municipal (Av. Quirino Chávez N.º 91). "
    f"Referencia: atrás de ex ANTEL, una cuadra antes de la cuadra del CAN. Google Maps: {MAPA}",
    "- Pagos: efectivo y tarjeta de crédito o débito.",
    "",
    f"## Servicios y precios (dólares, vigentes al {fecha_larga(hoy)})",
]
L += [f"- {s[0]}: {precio(s[1])}. {s[2]}" for s in vigentes]
L.append("- Líneas y diseños, extras que se suman al precio del corte en la misma cita: "
         + ", ".join(f"{n} {precio(p)}" for n, p in EXTRAS)
         + ". Para un diseño en el pelo, el cliente manda una foto por WhatsApp y Jose confirma cuál es y su precio.")
L.append("- " + DOMICILIO)

promos = []
if ANIVERSARIO_AVISO <= hoy <= ANIVERSARIO[1]:
    promos.append("- Semana Aniversario, del martes 8 al domingo 13 de diciembre de 2026: Meraki cumple un año en su local. "
                  "Esa semana se cobran los precios de siempre y con cada visita el cliente recibe un boleto para la rifa "
                  f"de un Servicio full detalle, el domingo 13. Más información: {WEB}aniversario/")
if hoy <= REFERIDOS_HASTA:
    promos.append("- Trae a un amigo, hasta el 31 de diciembre de 2026: si un cliente nuevo viene recomendado por otro cliente, "
                  "su bebida va por la casa y quien lo recomendó gana un sello extra en su Tarjeta Meraki. "
                  "Solo tiene que decir quién lo recomendó.")
if promos:
    L += ["", "## Promociones vigentes"] + promos

if ANUNCIO_PRECIOS <= hoy < CAMBIO_PRECIOS:
    L += ["", "## Precios desde el martes 15 de diciembre de 2026"]
    L += [f"- {s[0]}: {precio(s[1])}" for s in NUEVOS]
    L.append("- Quien ya tiene su Tarjeta Meraki (sacada antes del 15 de diciembre de 2026) sigue pagando los precios "
             "de ahora hasta el 31 de enero de 2027.")
elif CAMBIO_PRECIOS <= hoy <= TARJETA_RESPETA_HASTA:
    L += ["", "## Precios anteriores con Tarjeta Meraki",
          "Quien ya tenía su Tarjeta Meraki antes del 15 de diciembre de 2026 paga estos precios hasta el 31 de enero de 2027 "
          "(Jose lo revisa en persona con la tarjeta):"]
    L += [f"- {s[0]}: {precio(s[1])}" for s in ACTUALES]

L += [
    "",
    "## Más de Meraki",
    "- Tarjeta Meraki: tarjeta de fidelización con sellos por visita; Jose revisa sellos y premios en persona.",
    f"- Tarjetas de regalo de cualquier servicio, válidas por 3 meses: {WEB}regalo/",
    f"- ¿Qué corte te queda? Escáner de cara con la cámara del teléfono: {WEB}visagismo/",
    f"- Tienda Meraki, productos L3VEL3 bajo pedido (se pagan antes y se recogen en la barbería): {WEB}tienda/",
    f"- Academia Meraki, clases de barbería: {WEB}academia/",
    "- Instagram: https://www.instagram.com/meraki20256/",
    "- TikTok: https://www.tiktok.com/@merakibarbershop.sv",
    "",
]
open(LLMS, "w", encoding="utf-8").write("\n".join(L))
print(f"Datos de Meraki al {hoy}: {len(vigentes)} servicios, {len(promos)} promociones.")
