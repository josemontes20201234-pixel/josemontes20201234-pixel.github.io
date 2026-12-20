# Meraki Control: el bot de Telegram de Jose en meraki-nube.
# Lee la Caja de Meraki CRM (solo lectura) y le avisa a Jose. Solo le responde a su dueño.
import asyncio, html, os, re, shutil, subprocess, time, urllib.parse
from datetime import time as hora_del_dia
from pathlib import Path
from zoneinfo import ZoneInfo

import httpx
from telegram import InlineKeyboardButton, InlineKeyboardMarkup, Update
from telegram.ext import Application, CallbackQueryHandler, CommandHandler, ContextTypes

VERSION = "2026-12-20.3"
AQUI = Path(__file__).resolve().parent
SV = ZoneInfo("America/El_Salvador")
LEO_SALUD = "https://meraki-leo.merakibarbershop.workers.dev/salud"
CITAS_WEB = "https://merakibarbershop.com/citas/"
# El bot solo usa herramientas de lectura: aunque la dirección pudiera anotar, aquí nunca se anota ni se borra nada.
LECTURA = {"agenda_zeus", "citas_de_hoy", "clientes_que_toca_corte", "cumpleanos",
           "resumen_caja", "ver_fiados", "ver_inventario", "precios"}


def leer_env():
    datos = {}
    f = AQUI / ".env"
    if f.exists():
        for linea in f.read_text().splitlines():
            if "=" in linea and not linea.strip().startswith("#"):
                k, v = linea.split("=", 1)
                datos[k.strip()] = v.strip().strip('"').strip("'")
    return datos


ENV = leer_env()
TOKEN = ENV.get("BOT_TOKEN", "")
CAJA_URL = ENV.get("CAJA_URL", "")
DUENO_F = AQUI / "owner.txt"


def dueno():
    try:
        return int(DUENO_F.read_text().strip())
    except Exception:
        return None


def e(t):
    return html.escape(str(t))


# ---------- La Caja (Meraki CRM) ----------
class CajaError(Exception):
    pass


async def caja(nombre, args=None):
    if nombre not in LECTURA:
        raise CajaError("Esa herramienta no es de lectura.")
    if not CAJA_URL:
        raise CajaError("Falta la dirección de la Caja en .env (CAJA_URL).")
    pedido = {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
              "params": {"name": nombre, "arguments": args or {}}}
    try:
        async with httpx.AsyncClient(timeout=25) as c:
            r = await c.post(CAJA_URL, json=pedido)
        j = r.json()
    except Exception as x:
        raise CajaError("La Caja no respondió (" + type(x).__name__ + ").")
    res = j.get("result") if isinstance(j, dict) else None
    if not res:
        raise CajaError("La Caja no respondió bien (" + str(r.status_code) + ").")
    texto = "\n".join(p.get("text", "") for p in res.get("content", []))
    if res.get("isError"):
        raise CajaError(re.sub(r"^Error:\s*", "", texto))
    return texto


async def agenda():
    import json
    return json.loads(await caja("agenda_zeus"))


def plata(n):
    return "$" + format(float(n or 0), ".2f")


def hora_cita(t_ms):
    from datetime import datetime
    d = datetime.fromtimestamp(t_ms / 1000, SV)
    h = d.hour % 12 or 12
    return str(h) + ":" + format(d.minute, "02d") + (" a. m." if d.hour < 12 else " p. m.")


def es_hoy(t_ms):
    from datetime import datetime
    return datetime.fromtimestamp(t_ms / 1000, SV).date() == datetime.now(SV).date()


def wa(tel, texto):
    n = re.sub(r"\D", "", str(tel or ""))
    if len(n) == 8:
        n = "503" + n
    return "https://wa.me/" + n + "?text=" + urllib.parse.quote(texto) if len(n) == 11 else None


def primer_nombre(n):
    n = str(n or "").strip().split()
    return n[0].capitalize() if n else ""


# ---------- Textos ----------
def texto_citas(a, cuales="hoy"):
    citas = [c for c in a.get("citas", []) if es_hoy(c["t"]) == (cuales == "hoy")]
    titulo = "📅 <b>Citas de " + ("hoy" if cuales == "hoy" else "mañana") + "</b>"
    if not citas:
        return titulo + "\nNo hay citas apartadas."
    filas = ["• " + e(hora_cita(c["t"])) + " · " + e(c.get("nombre") or "Sin nombre") + " · " +
             e(c.get("servicio") or "Por definir") for c in citas]
    return titulo + " (" + str(len(citas)) + ")\n" + "\n".join(filas)


def botones_clientes(lista, maximo=8):
    filas = []
    for c in lista[:maximo]:
        msj = ("¡Qué onda " + primer_nombre(c.get("nombre")) + "! 💈 Ya van " + str(c.get("dias", "")) +
               " días desde tu último corte en Meraki. ¿Te aparto tu hora esta semana? Podés escoger aquí: " + CITAS_WEB)
        u = wa(c.get("tel"), msj)
        if u:
            filas.append([InlineKeyboardButton("💬 " + primer_nombre(c.get("nombre")) + " (" + str(c.get("dias", "?")) + " días)", url=u)])
    return InlineKeyboardMarkup(filas) if filas else None


def texto_clientes(a, maximo=15):
    t = a.get("toca", [])
    if not t:
        return "✂️ A nadie le toca su corte todavía."
    filas = ["• " + e(c.get("nombre")) + " · " + str(c.get("dias")) + " días" for c in t[:maximo]]
    mas = "\n…y " + str(len(t) - maximo) + " más." if len(t) > maximo else ""
    return ("✂️ <b>Les toca su corte</b> (" + str(len(t)) + ")\n" + "\n".join(filas) + mas +
            "\n\nTocá un nombre y se abre WhatsApp con el mensaje listo. Vos lo revisás y lo mandás.")


def texto_cumples(lista, titulo="🎂 <b>Cumpleaños de hoy</b>"):
    if not lista:
        return ""
    return titulo + "\n" + "\n".join("• " + e(c.get("nombre")) for c in lista)


def botones_cumples(lista):
    filas = []
    for c in lista[:6]:
        u = wa(c.get("tel"), "¡Feliz cumpleaños, " + primer_nombre(c.get("nombre")) +
               "! 🎉 De parte de todo Meraki Barbershop te deseamos un gran día. Pasá a celebrarlo con un corte fresco 💈")
        if u:
            filas.append([InlineKeyboardButton("🎂 Felicitar a " + primer_nombre(c.get("nombre")), url=u)])
    return filas


def resumen_manana(a):
    from datetime import datetime
    ahora = datetime.now(SV)
    partes = ["☀️ <b>Buenos días, Jose.</b> Así arranca tu " + ["lunes", "martes", "miércoles", "jueves",
              "viernes", "sábado", "domingo"][ahora.weekday()] + ":", "", texto_citas(a, "hoy")]
    cumple = texto_cumples(a.get("cumple", []))
    if cumple:
        partes += ["", cumple]
    toca = a.get("toca", [])
    if toca:
        partes += ["", "✂️ Les toca su corte a " + str(len(toca)) + ": " +
                   e(", ".join(primer_nombre(c.get("nombre")) for c in toca[:3])) +
                   ("…" if len(toca) > 3 else ".") + " Mandá /clientes para escribirles."]
    premios = a.get("premios", [])
    if premios:
        partes += ["", "🏆 Premio de la Tarjeta Meraki listo: " + e(", ".join(c.get("nombre", "") for c in premios))]
    bajo = a.get("bajo", [])
    if bajo:
        partes += ["", "📦 Se está acabando: " + e(", ".join(x.get("n", "") for x in bajo))]
    if a.get("fiados"):
        partes += ["", "💵 Te deben " + plata(a["fiados"]) + " en fiados."]
    mes = a.get("mes", {})
    partes += ["", "📈 En el mes llevás " + plata(mes.get("vendido")) + " vendido y " + plata(mes.get("gastado")) + " de gastos."]
    return "\n".join(partes)


# ---------- Comandos ----------
def solo_dueno(f):
    async def envoltura(update: Update, ctx: ContextTypes.DEFAULT_TYPE):
        u = update.effective_user
        if not u or u.id != dueno():
            return
        try:
            await f(update, ctx)
        except CajaError as x:
            await update.effective_message.reply_text("⚠️ " + str(x))
    return envoltura


async def cmd_start(update: Update, ctx: ContextTypes.DEFAULT_TYPE):
    u = update.effective_user
    if dueno() is None and u:
        DUENO_F.write_text(str(u.id))
    if u and u.id == dueno():
        await update.message.reply_text("Hola, Jose 👋 Soy Meraki Control. Mandá /ayuda para ver lo que sé hacer.")


@solo_dueno
async def cmd_ayuda(update: Update, ctx):
    await update.message.reply_text(
        "Esto sé hacer:\n"
        "/agenda — tus citas de hoy (/agenda manana o /agenda 2026-12-24)\n"
        "/clientes — a quién le toca su corte, con WhatsApp listo\n"
        "/caja — cómo vas hoy (/caja ayer, /caja semana, /caja mes)\n"
        "/cumples — cumpleaños de esta semana\n"
        "/fiados — quién te debe\n"
        "/inventario — bebidas y productos\n"
        "/resumen — el resumen de la mañana, ahorita\n"
        "/estado — cómo está el servidor\n"
        "/actualizar — baja la versión nueva del bot y se reinicia\n"
        "/version — qué versión tengo\n"
        "/llave — la llave pública del servidor (para GitHub)\n\n"
        "Solo: 6:00 a. m. resumen del día · 5:15 p. m. cierre de caja · alertas si algo falla.")


@solo_dueno
async def cmd_agenda(update: Update, ctx):
    arg = (ctx.args[0].lower() if ctx.args else "hoy").replace("ñ", "n")
    if arg in ("hoy", "manana"):
        a = await agenda()
        await update.message.reply_text(texto_citas(a, arg), parse_mode="HTML")
    elif re.fullmatch(r"\d{4}-\d{2}-\d{2}", arg):
        await update.message.reply_text(await caja("citas_de_hoy", {"fecha": arg}))
    else:
        await update.message.reply_text("Usalo así: /agenda, /agenda manana o /agenda 2026-12-24")


@solo_dueno
async def cmd_clientes(update: Update, ctx):
    a = await agenda()
    await update.message.reply_text(texto_clientes(a), parse_mode="HTML",
                                    reply_markup=botones_clientes(a.get("toca", [])))


PERIODOS = {"hoy": "hoy", "ayer": "ayer", "semana": "semana", "mes": "mes", "pasada": "semana_pasada"}


def botones_caja():
    return InlineKeyboardMarkup([[InlineKeyboardButton(n, callback_data="caja:" + p) for n, p in
                                  (("Hoy", "hoy"), ("Ayer", "ayer"), ("Semana", "semana"), ("Mes", "mes"))]])


@solo_dueno
async def cmd_caja(update: Update, ctx):
    p = PERIODOS.get(ctx.args[0].lower() if ctx.args else "hoy", "hoy")
    await update.message.reply_text("💰 " + await caja("resumen_caja", {"periodo": p}), reply_markup=botones_caja())


async def boton(update: Update, ctx: ContextTypes.DEFAULT_TYPE):
    q = update.callback_query
    if not q.from_user or q.from_user.id != dueno():
        return await q.answer()
    await q.answer()
    if q.data.startswith("caja:"):
        try:
            t = "💰 " + await caja("resumen_caja", {"periodo": q.data[5:]})
        except CajaError as x:
            t = "⚠️ " + str(x)
        try:
            await q.edit_message_text(t, reply_markup=botones_caja())
        except Exception:
            pass


@solo_dueno
async def cmd_cumples(update: Update, ctx):
    await update.message.reply_text("🎂 " + await caja("cumpleanos", {"dias": 7}))


@solo_dueno
async def cmd_fiados(update: Update, ctx):
    await update.message.reply_text("💵 " + await caja("ver_fiados"))


@solo_dueno
async def cmd_inventario(update: Update, ctx):
    await update.message.reply_text("📦 " + await caja("ver_inventario"))


@solo_dueno
async def cmd_resumen(update: Update, ctx):
    a = await agenda()
    filas = botones_cumples(a.get("cumple", []))
    await update.message.reply_text(resumen_manana(a), parse_mode="HTML",
                                    reply_markup=InlineKeyboardMarkup(filas) if filas else None)


# ---------- Servidor ----------
def uso_ram():
    m = {}
    for linea in Path("/proc/meminfo").read_text().splitlines():
        k, v = linea.split(":")
        m[k] = int(v.split()[0])
    return 100 * (1 - m["MemAvailable"] / m["MemTotal"])


def uso_disco():
    d = shutil.disk_usage("/")
    return 100 * d.used / d.total, d.free / 1e9


def tiempo_encendido():
    s = float(Path("/proc/uptime").read_text().split()[0])
    return s, str(int(s // 86400)) + " d " + str(int(s % 86400 // 3600)) + " h " + str(int(s % 3600 // 60)) + " min"


async def leo_vivo():
    try:
        async with httpx.AsyncClient(timeout=15) as c:
            return (await c.get(LEO_SALUD)).json().get("ok") is True
    except Exception:
        return False


@solo_dueno
async def cmd_estado(update: Update, ctx):
    disco, libre = uso_disco()
    try:
        await caja("precios")
        caja_ok = "🟢 conectada"
    except CajaError as x:
        caja_ok = "🔴 " + str(x)
    await update.message.reply_text(
        "🖥️ meraki-nube\nEncendido: " + tiempo_encendido()[1] + "\nRAM: " + format(uso_ram(), ".0f") +
        "%\nDisco: " + format(disco, ".0f") + "% (libres " + format(libre, ".1f") + " GB)\nCarga: " +
        format(os.getloadavg()[0], ".2f") + "\nCaja: " + caja_ok + "\nLeo: " + ("🟢 vivo" if await leo_vivo() else "🔴 no responde"))


# ---------- Llave para el repositorio privado ----------
# Se crea aquí en el servidor. Solo la mitad pública sale de aquí; la privada nunca se muestra ni se manda.
LLAVE = Path.home() / ".ssh" / "meraki_deploy"
GITHUB_HOST = "github.com ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIOMqqnkVzrm0SdG6UOoqKLsabgH5C9okWi0dh2l9GKJl"


def preparar_llave():
    ssh = Path.home() / ".ssh"
    ssh.mkdir(mode=0o700, exist_ok=True)
    nueva = False
    if not LLAVE.exists():
        subprocess.run(["ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-C", "meraki-nube-lectura", "-f", str(LLAVE)],
                       check=True, capture_output=True, timeout=30)
        nueva = True
    cfg = ssh / "config"
    txt = cfg.read_text() if cfg.exists() else ""
    if "Host github-meraki" not in txt:
        cfg.write_text(txt + ("\n" if txt and not txt.endswith("\n") else "") +
                       "Host github-meraki\n  HostName github.com\n  User git\n  IdentityFile ~/.ssh/meraki_deploy\n  IdentitiesOnly yes\n")
        cfg.chmod(0o600)
    kh = ssh / "known_hosts"
    k = kh.read_text() if kh.exists() else ""
    if GITHUB_HOST not in k:
        kh.write_text(k + ("\n" if k and not k.endswith("\n") else "") + GITHUB_HOST + "\n")
    return nueva, Path(str(LLAVE) + ".pub").read_text().strip()


def texto_llave(publica):
    return ("🔑 Esta es la llave pública de meraki-nube. Es la mitad que sí se puede compartir: "
            "copiala (tocala y se copia) y mandásela a Claude para conectar tu repositorio privado.\n\n<code>" +
            e(publica) + "</code>")


@solo_dueno
async def cmd_llave(update: Update, ctx):
    try:
        _, publica = preparar_llave()
    except Exception as x:
        return await update.message.reply_text("⚠️ No pude preparar la llave: " + type(x).__name__)
    await update.message.reply_text(texto_llave(publica), parse_mode="HTML")


@solo_dueno
async def cmd_version(update: Update, ctx):
    nota = AQUI / "ultima-actualizacion.txt"
    extra = "\nÚltima actualización: " + nota.read_text().strip() if nota.exists() else ""
    await update.message.reply_text("🤖 Meraki Control, versión " + VERSION + extra)


@solo_dueno
async def cmd_actualizar(update: Update, ctx):
    script = AQUI / "actualizar.sh"
    if not script.exists():
        return await update.message.reply_text("⚠️ Falta actualizar.sh en el servidor.")
    # Corre fuera del servicio del bot, para que siga vivo cuando el bot se reinicie.
    unidad = "meraki-actualizar-" + str(int(time.time()))
    r = subprocess.run(["sudo", "-n", "systemd-run", "--unit", unidad, "--collect", "--uid=ubuntu", "--gid=ubuntu",
                        str(script)], capture_output=True, text=True, timeout=30)
    if r.returncode != 0:
        return await update.message.reply_text("⚠️ No pude arrancar la actualización: " + (r.stderr.strip()[-300:] or "sin detalle"))
    await update.message.reply_text("⏳ Buscando la versión nueva. En un minuto te digo cómo salió.")


# ---------- Trabajos programados ----------
async def mandar(ctx, texto, **kw):
    d = dueno()
    if d:
        await ctx.bot.send_message(d, texto[:4000], **kw)


async def job_manana(ctx: ContextTypes.DEFAULT_TYPE):
    try:
        a = await agenda()
        filas = botones_cumples(a.get("cumple", []))
        await mandar(ctx, resumen_manana(a), parse_mode="HTML",
                     reply_markup=InlineKeyboardMarkup(filas) if filas else None)
    except CajaError as x:
        await mandar(ctx, "☀️ Buenos días, Jose. Hoy no pude leer la Caja: " + str(x))


async def job_cierre(ctx: ContextTypes.DEFAULT_TYPE):
    try:
        t = await caja("resumen_caja", {"periodo": "hoy"})
        a = await agenda()
        manana = [c for c in a.get("citas", []) if not es_hoy(c["t"])]
        extra = "\n\n📅 Mañana tenés " + str(len(manana)) + (" cita." if len(manana) == 1 else " citas.") if manana else ""
        await mandar(ctx, "🌙 Cierre del día\n" + t + extra +
                     "\nSi algún cobro no está anotado, anotalo en el CRM antes de irte.")
    except CajaError as x:
        await mandar(ctx, "🌙 No pude leer la Caja para el cierre: " + str(x))


ALERTAS = {}


async def alerta(ctx, clave, mal, texto_mal, texto_bien):
    antes = ALERTAS.get(clave, 0)
    if mal:
        ALERTAS[clave] = antes + 1
        if ALERTAS[clave] == 3:  # tres revisiones seguidas (15 min) para no avisar por un tropiezo
            await mandar(ctx, "🚨 " + texto_mal)
    else:
        if antes >= 3:
            await mandar(ctx, "✅ " + texto_bien)
        ALERTAS[clave] = 0


async def job_vigilar(ctx: ContextTypes.DEFAULT_TYPE):
    disco, libre = uso_disco()
    await alerta(ctx, "disco", disco > 80, "El disco de meraki-nube va en " + format(disco, ".0f") + "%. Quedan " +
                 format(libre, ".1f") + " GB.", "El disco ya bajó de 80%.")
    ram = uso_ram()
    await alerta(ctx, "ram", ram > 90, "La RAM de meraki-nube va en " + format(ram, ".0f") + "%.", "La RAM ya se normalizó.")
    try:
        await caja("precios")
        caja_mal = False
    except CajaError:
        caja_mal = True
    await alerta(ctx, "caja", caja_mal, "No puedo leer la Caja de Meraki CRM desde hace 15 minutos. Mandá /estado para ver el detalle.",
                 "La Caja ya responde otra vez.")
    await alerta(ctx, "leo", not await leo_vivo(), "Leo no responde desde hace 15 minutos.", "Leo ya responde otra vez.")


async def al_encender(app: Application):
    d = dueno()
    if tiempo_encendido()[0] < 600 and d:
        await app.bot.send_message(d, "🔄 meraki-nube se reinició y Meraki Control ya está otra vez en línea.")
    try:
        nueva, publica = preparar_llave()
        if nueva and d:
            await app.bot.send_message(d, texto_llave(publica), parse_mode="HTML")
    except Exception:
        pass


def main():
    if not TOKEN:
        raise SystemExit("Falta BOT_TOKEN en .env")
    app = Application.builder().token(TOKEN).post_init(al_encender).build()
    for nombre, f in (("start", cmd_start), ("ayuda", cmd_ayuda), ("help", cmd_ayuda), ("agenda", cmd_agenda),
                      ("clientes", cmd_clientes), ("caja", cmd_caja), ("cumples", cmd_cumples),
                      ("fiados", cmd_fiados), ("inventario", cmd_inventario), ("resumen", cmd_resumen),
                      ("estado", cmd_estado), ("actualizar", cmd_actualizar), ("version", cmd_version), ("llave", cmd_llave)):
        app.add_handler(CommandHandler(nombre, f))
    app.add_handler(CallbackQueryHandler(boton))
    jq = app.job_queue
    trabajo = (0, 2, 3, 4, 5, 6)  # domingo y de martes a sábado (0 = domingo); el lunes descansás
    jq.run_daily(job_manana, hora_del_dia(6, 0, tzinfo=SV), days=trabajo, name="manana")
    jq.run_daily(job_cierre, hora_del_dia(17, 15, tzinfo=SV), days=trabajo, name="cierre")
    jq.run_repeating(job_vigilar, interval=300, first=60, name="vigilar")
    app.run_polling(drop_pending_updates=False)


if __name__ == "__main__":
    main()
