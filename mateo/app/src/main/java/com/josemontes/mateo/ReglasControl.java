package com.josemontes.mateo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Las reglas del modo «manejar el teléfono» de Zeus, sin nada de Android (se prueban en pruebas/ControlPrueba.java).
 * Estas reglas las cumple el teléfono aunque el cerebro de Zeus pida otra cosa:
 *  - apps de bancos, pagos, cripto, contraseñas y los ajustes del teléfono: ni se leen ni se tocan;
 *  - campos de contraseña o de códigos: nunca escribe;
 *  - enviar, publicar, compartir o llamar: le pregunta a Jose antes del toque final;
 *  - borrar, pagar, comprar, instalar o cerrar sesión: pide el PIN de Jose.
 */
final class ReglasControl {
    private ReglasControl() {}

    static final int MAX_PASOS = 25;

    /** minúsculas, sin tildes, solo letras, números y espacios. */
    static String limpio(String t) {
        if (t == null) return "";
        return Normalizer.normalize(t.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
    }

    // ---------- apps que Zeus nunca maneja

    /** Paquetes exactos (Ajustes, instaladores, billeteras, el filtro de contenido y Zeus mismo). */
    private static final String[] PAQUETES_BLOQUEADOS = {
            "com.josemontes.mateo",
            "com.android.settings", "com.samsung.android.settings", "com.android.settings.intelligence",
            "com.google.android.packageinstaller", "com.android.packageinstaller", "com.samsung.android.packageinstaller",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller",
            "com.samsung.android.spay", "com.samsung.android.samsungpay.gear", "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user", "com.paypal.android.p2pmobile", "com.venmo", "com.zellepay.zelle",
            "com.binance.dev", "com.coinbase.android", "io.metamask", "com.wallet.crypto.trustapp", "com.bybit.app",
            "com.okinc.okex.gp", "com.kubi.kucoin", "com.azure.authenticator", "com.google.android.apps.authenticator2",
            "com.authy.authy", "com.x8bit.bitwarden", "com.onepassword.android", "com.lastpass.lpandroid",
            "com.nextdns.app", "com.android.vending.billing",
    };

    /** Palabras en el nombre del paquete o de la app que marcan bancos, pagos, cripto, contraseñas o el filtro. */
    private static final String[] PALABRAS_BLOQUEADAS = {
            "bank", "banco", "banca", "bancaria", "cuscatlan", "cusca", "agricola", "davivienda", "promerica", "hipotecario",
            "atlantida", "bac credomatic", "credomatic", "fedecredito", "cooperativa", "caja de credito",
            "paypal", "wallet", "billetera", "pay", "pago", "pagos", "remesa", "remesas", "western union", "moneygram", "zelle", "tigo money",
            "chivo", "bitcoin", "btc", "crypto", "cripto", "binance", "coinbase", "metamask", "bybit", "kucoin", "okx", "exchange",
            "authenticator", "autenticador", "authy", "password", "contrasena", "contrasenas", "bitwarden", "1password", "onepassword", "lastpass",
            "nextdns", "escudo", "settings", "ajustes", "configuracion", "packageinstaller", "permissioncontroller",
    };

    /** ¿Es una app que Zeus no debe leer ni tocar? Mira el paquete y el nombre que ve Jose. */
    static boolean appBloqueada(String paquete, String nombre) {
        String p = paquete == null ? "" : paquete.toLowerCase(Locale.ROOT);
        for (String x : PAQUETES_BLOQUEADOS) if (p.equals(x) || p.startsWith(x + ".")) return true;
        String palabras = " " + limpio(p.replace('.', ' ').replace('_', ' ')) + " " + limpio(nombre) + " ";
        for (String w : PALABRAS_BLOQUEADAS) if (palabras.contains(" " + w + " ")) return true;
        // «com.algo.bankapp», «mibanco», «spay»: palabras pegadas en el paquete
        String pegado = p.replaceAll("[^a-z]", "");
        return pegado.contains("bank") || pegado.contains("banco") || pegado.contains("wallet") || pegado.contains("crypto")
                || pegado.contains("paypal") || pegado.contains("bitcoin") || pegado.contains("authenticator") || pegado.contains("password");
    }

    // ---------- botones que necesitan el «sí» o el PIN de Jose

    private static final String[] ENVIAR = {
            "enviar", "send", "mandar", "publicar", "publish", "post", "postear", "compartir", "share", "comentar", "comment",
            "responder a todos", "reply all", "tweet", "twittear", "subir historia", "tu historia", "your story", "subir", "upload",
            "llamar", "call", "videollamada", "video call", "llamada de voz", "voice call", "marcar", "dial",
            "enviar mensaje", "send message", "enviar ahora", "send now", "siguiente y publicar",
    };

    /** ¿Ese botón manda, publica, comparte o llama en nombre de Jose? Entonces se le pregunta antes de tocarlo. */
    static boolean esEnviar(String texto, String idVista) {
        String t = limpio(texto);
        String id = idVista == null ? "" : idVista.toLowerCase(Locale.ROOT);
        int barra = id.indexOf(":id/");
        String idCorto = barra >= 0 ? id.substring(barra + 4) : id;
        if (idCorto.matches("(.*[_]?)?(send|enviar|post|publish|share|call|voice_call|video_call|dial)([_].*)?")) return true;
        if (t.isEmpty()) return false;
        for (String w : ENVIAR) if (t.equals(w) || t.startsWith(w + " ")) return true;
        return false;
    }

    private static final String[] DELICADO = {
            "borrar", "eliminar", "delete", "remove", "quitar", "desinstalar", "uninstall", "vaciar", "papelera", "empty trash",
            "formatear", "restablecer", "reset", "reiniciar de fabrica", "factory",
            "pagar", "pay", "comprar", "buy", "purchase", "checkout", "finalizar compra", "realizar pedido", "place order", "ordenar ahora",
            "suscribirse", "suscribir", "subscribe", "prueba gratis", "free trial", "agregar tarjeta", "add card", "transferir", "transfer",
            "instalar", "install", "actualizar app", "cerrar sesion", "log out", "logout", "sign out", "salir de la cuenta",
            "aceptar", "acepto", "accept", "agree", "i agree", "estoy de acuerdo", "permitir", "allow", "conceder",
            "bloquear", "block", "reportar", "report", "archivar chat", "salir del grupo", "exit group", "leave group",
            "eliminar cuenta", "delete account", "desactivar", "deactivate", "olvidar", "forget",
    };

    /** ¿Ese botón borra, paga, compra, instala, acepta o cierra algo? Entonces pide el PIN de Jose. */
    static boolean esDelicado(String texto, String idVista) {
        String t = limpio(texto);
        String id = idVista == null ? "" : idVista.toLowerCase(Locale.ROOT);
        if (id.matches(".*:id/.*(delete|remove|uninstall|trash|pay|buy|purchase|checkout|install|logout|sign_out).*")) return true;
        if (t.isEmpty()) return false;
        String r = " " + t + " ";
        for (String w : DELICADO) if (r.contains(" " + w + " ")) return true;
        return false;
    }

    private static final String[] SECRETO = {
            "password", "contrasena", "clave", "pin", "codigo", "code", "otp", "cvv", "cvc", "verificacion", "verification",
            "token", "numero de tarjeta", "card number", "tarjeta de credito", "credit card", "seguridad", "security", "passcode",
            "dui", "nit", "pasaporte", "passport", "ssn",
    };

    /** ¿Es un campo de contraseña, de código o de datos de tarjeta o identidad? Zeus nunca escribe ahí. */
    static boolean campoSecreto(boolean esPassword, String pista, String idVista) {
        if (esPassword) return true;
        String t = " " + limpio(pista) + " " + limpio(idVista == null ? "" : idVista.replace('_', ' ').replace(':', ' ').replace('/', ' ')) + " ";
        for (String w : SECRETO) if (t.contains(" " + w + " ")) return true;
        return false;
    }

    /** Un texto que parece un código (4 a 8 cifras solas): Zeus no lo escribe aunque se lo pidan. */
    static boolean pareceCodigo(String texto) {
        String t = texto == null ? "" : texto.replaceAll("[\\s-]", "");
        return t.matches("\\d{4,8}");
    }

    // ---------- lo que se hace sin el cerebro (gratis e instantáneo)

    /**
     * Órdenes sencillas que el teléfono hace solo: «atras», «inicio», «recientes», «notificaciones», «bajar», «subir»
     * o «abrir:<app>». Lo que tenga más de un paso («abrí WhatsApp y escribile…») devuelve null y lo piensa Zeus.
     */
    static String ordenLocal(String texto) {
        String t = limpio(texto).replaceFirst("^(oye |hey |ey )?zeus ", "").replaceFirst("^(porfa |por favor )", "").replaceFirst(" (porfa|por favor)$", "");
        if (t.isEmpty()) return null;
        if (t.matches("(regresa|regresate|atras|ve atras|anda atras|volver|volve|go back|back)")) return "atras";
        if (t.matches("(inicio|pantalla de inicio|anda al inicio|ve al inicio|home|al inicio|salite|sali al inicio)")) return "inicio";
        if (t.matches("(recientes|apps recientes|aplicaciones recientes|multitarea)")) return "recientes";
        if (t.matches("(notificaciones|abri las notificaciones|abre las notificaciones|mostrame las notificaciones|baja las notificaciones)")) return "notificaciones";
        if (t.matches("(baja|bajale|deslizate|scroll|mas abajo|baja mas)")) return "bajar";
        if (t.matches("(subi|subile|mas arriba|sube)")) return "subir";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^(abri|abrime|abre|abrir|abrilo|abrila|open|lanza|lanzame|pone|poneme|entra a|entra en|anda a|ve a|ir a)( la app de| la aplicacion de| la app| la aplicacion| el| la)? (.+)$")
                .matcher(t);
        if (!m.matches()) return null;
        String app = m.group(3).trim();
        if (app.isEmpty() || app.split(" ").length > 3 || app.matches(".*\\b(y|para|que|a buscar|busca|escribi|manda|pone)\\b.*")) return null;
        return "abrir:" + app;
    }

    private static final String[] VERBOS = {
            "abri", "abre", "abrir", "abrime", "manda", "mandale", "mandame", "envia", "enviale", "escribi", "escribile", "escribe",
            "busca", "buscame", "buscar", "pone", "poneme", "pon", "toca", "tocale", "entra", "anda a", "ve a", "reproduci", "reproduce",
            "publica", "comparti", "comparte", "llama", "llamale", "marca", "regresa", "atras", "baja", "subi", "cerra", "cierra",
            "contesta", "contestale", "responde", "respondele", "dale like", "dale play", "pausa", "pausalo", "siguiente cancion",
            "graba", "toma una foto", "tomame", "navega", "ve al inicio", "inicio",
    };

    /** ¿Lo que Jose dijo a la burbuja es una orden para el teléfono («abrí Spotify y poné…») y no una pregunta sobre la pantalla? */
    static boolean pareceOrden(String texto) {
        String t = limpio(texto).replaceFirst("^(oye |hey |ey )?zeus ", "").replaceFirst("^(porfa |por favor )", "");
        for (String v : VERBOS) if (t.equals(v) || t.startsWith(v + " ")) return true;
        return false;
    }

    // ---------- encontrar la app que Jose nombró

    private static final String[][] APODOS = {
            {"wasap", "whatsapp"}, {"guasap", "whatsapp"}, {"wasa", "whatsapp"}, {"whats", "whatsapp"}, {"el whatsapp", "whatsapp"},
            {"wasap business", "whatsapp business"}, {"whatsapp de meraki", "whatsapp business"}, {"whatsapp del negocio", "whatsapp business"},
            {"yutub", "youtube"}, {"you tube", "youtube"}, {"face", "facebook"}, {"feis", "facebook"}, {"insta", "instagram"},
            {"tik tok", "tiktok"}, {"mapas", "maps"}, {"google maps", "maps"}, {"camara", "camera"}, {"galeria", "gallery"},
            {"fotos", "photos"}, {"navegador", "chrome"}, {"internet", "chrome"}, {"correo", "gmail"}, {"calendario", "calendar"},
            {"reloj", "clock"}, {"alarma", "clock"}, {"calculadora", "calculator"}, {"contactos", "contacts"}, {"telefono", "phone"},
            {"mensajes", "messages"}, {"musica", "spotify"}, {"play store", "play store"}, {"tienda", "play store"},
    };

    /** El índice de la app que más se parece a lo que dijo Jose, o -1. «nombres» son los que ve en su teléfono. */
    static int mejorApp(String pedido, String[] nombres) {
        String p = limpio(pedido);
        if (p.isEmpty() || nombres == null) return -1;
        String alterno = null;
        for (String[] a : APODOS) if (p.equals(a[0])) { alterno = a[1]; break; }
        int mejor = -1, puntos = 0;
        for (int i = 0; i < nombres.length; i++) {
            String n = limpio(nombres[i]);
            if (n.isEmpty()) continue;
            int s = puntaje(p, n);
            if (alterno != null) s = Math.max(s, puntaje(alterno, n) - 1);
            if (s > puntos || (s == puntos && s > 0 && mejor >= 0 && n.length() < limpio(nombres[mejor]).length())) { puntos = s; mejor = i; }
        }
        return puntos > 0 ? mejor : -1;
    }

    private static int puntaje(String p, String n) {
        if (n.equals(p)) return 100;
        if (n.replace(" ", "").equals(p.replace(" ", ""))) return 95;
        if (n.startsWith(p + " ")) return 80;
        if (p.startsWith(n + " ") || p.startsWith(n)) return 60 - Math.min(20, p.length() - n.length());
        if (n.startsWith(p)) return 70;
        if ((" " + n + " ").contains(" " + p + " ")) return 50;
        if (p.length() >= 4 && n.contains(p)) return 40;
        return 0;
    }

    // ---------- el PIN de Jose (solo se guarda su huella con sal; nunca el PIN)

    static boolean pinValido(String pin) { return pin != null && pin.matches("\\d{4,8}"); }

    static String huellaPin(String sal, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest((sal + ":" + pin).getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 20000; i++) h = md.digest(h); // más lento de adivinar
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    // ---------- cómo se le describe la pantalla al cerebro

    /** Una línea por elemento: «[3] botón «Buscar»», «[5] campo «Mensaje» = «Hola» (escribible)». */
    static String linea(int i, String tipo, String texto, String valor, boolean clic, boolean editable, boolean desliza, boolean marcado, String zona) {
        StringBuilder sb = new StringBuilder("[").append(i).append("] ").append(tipo);
        String t = corto(texto, 80);
        if (!t.isEmpty()) sb.append(" «").append(t).append("»");
        String v = corto(valor, 120);
        if (!v.isEmpty()) sb.append(" = «").append(v).append("»");
        if (editable) sb.append(" (escribible)");
        else if (clic) sb.append(" (tocable)");
        if (desliza) sb.append(" (se desliza)");
        if (marcado) sb.append(" (marcado)");
        if (zona != null && !zona.isEmpty()) sb.append(" · ").append(zona);
        return sb.toString();
    }

    static String corto(String t, int max) {
        if (t == null) return "";
        String s = t.replaceAll("\\s+", " ").trim();
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    /** arriba, medio o abajo de la pantalla (para que el cerebro sepa dónde está cada cosa). */
    static String zona(int centroY, int alto) {
        if (alto <= 0) return "";
        float f = centroY / (float) alto;
        return f < 0.2f ? "arriba" : f > 0.8f ? "abajo" : "medio";
    }

    /** Lo que se le muestra a Jose antes de mandar algo. */
    static String preguntaEnviar(String boton, String app, String borrador) {
        String b = corto(borrador, 160);
        String que = boton == null || boton.trim().isEmpty() ? "enviar" : corto(boton, 30).toLowerCase(Locale.ROOT);
        return "¿Le doy a «" + que + "»" + (app == null || app.isEmpty() ? "" : " en " + app) + "?" + (b.isEmpty() ? "" : "\n«" + b + "»");
    }
}
