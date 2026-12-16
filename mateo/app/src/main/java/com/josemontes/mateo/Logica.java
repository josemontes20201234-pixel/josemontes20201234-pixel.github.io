package com.josemontes.mateo;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Cuentas de Zeus que no dependen de Android (se prueban con mateo/pruebas/LogicaPrueba.java). El Salvador es UTC-6 todo el año. */
final class Logica {
    static final long MIN = 60_000L, HORA = 60 * MIN, DIA = 24 * HORA, SV = 6 * HORA, AVISO_CITA = 30 * MIN;

    private Logica() {}

    /** «7012-3456», «+503 6061 8603» o «50360618603» → «503XXXXXXXX»; cualquier otra cosa → null. */
    static String waNumero(String tel) {
        if (tel == null) return null;
        String d = tel.replaceAll("\\D", "");
        if (d.length() == 8) return "503" + d;
        if (d.length() == 11 && d.startsWith("503")) return d;
        return null;
    }

    // ---------- WhatsApp Business (los mensajes salen de las notificaciones del teléfono)

    /** El número de un chat de WhatsApp a partir de su clave («50370000001@s.whatsapp.net»); null si es un grupo o no se sabe. */
    static String waNumeroDeChat(String clave) {
        if (clave == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{8,15})@s\\.whatsapp\\.net$").matcher(clave.trim());
        return m.matches() ? m.group(1) : null;
    }

    /** Respaldo cuando ya no hay respuesta rápida: el chat abierto en WhatsApp con el mensaje escrito. */
    static String waLinkChat(String clave, String texto) {
        String n = waNumeroDeChat(clave);
        if (n == null) return null;
        try { return "https://wa.me/" + n + "?text=" + URLEncoder.encode(texto == null ? "" : texto, "UTF-8").replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException e) { return "https://wa.me/" + n; }
    }

    /** Sin emojis (no se leen bien en voz alta) y sin espacios de más. */
    static String sinEmojis(String t) {
        if (t == null) return "";
        return t.replaceAll("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{1F1E6}-\\x{1F1FF}\\x{FE0E}\\x{FE0F}\\x{200D}\\x{20E3}]", "")
                .replaceAll("\\s+", " ").trim();
    }

    /** Lo que Zeus dice cuando llega un WhatsApp: «WhatsApp de Carlos: …» o, en un grupo, «WhatsApp en Familia, de Ana: …». */
    static String waVoz(String chat, String de, String texto, boolean grupo) {
        String c = sinEmojis(chat), d = sinEmojis(de), t = sinEmojis(texto);
        if (t.length() > 200) {
            int corte = t.lastIndexOf(' ', 200);
            t = t.substring(0, corte > 120 ? corte : 200).trim() + "…";
        }
        String quien = grupo && !d.isEmpty() && !d.equals(c) ? "en " + c + ", de " + d : "de " + (c.isEmpty() ? d : c);
        return "WhatsApp " + quien + ": " + t;
    }

    /** Varios WhatsApp juntos: los tres primeros se leen y los demás se cuentan. */
    static String waAnuncio(java.util.List<String> frases) {
        if (frases == null || frases.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(3, frases.size()); i++) {
            String f = frases.get(i).trim();
            if (b.length() > 0) b.append(' ');
            b.append(f);
            if (!f.matches(".*[.!?…]$")) b.append('.');
        }
        int resto = frases.size() - 3;
        if (resto > 0) b.append(" Y tenés ").append(resto).append(resto == 1 ? " mensaje más." : " mensajes más.");
        return b.toString();
    }

    // ---------- la llamada con Zeus (escucha sin cortarse hasta que Jose cuelga)

    /** Junta lo que Jose dice en pedazos (el dictado se corta en cada pausa) sin repetir lo que ya estaba. */
    static String unirDichos(String antes, String nuevo) {
        String a = antes == null ? "" : antes.trim(), n = nuevo == null ? "" : nuevo.trim();
        if (n.isEmpty()) return a;
        if (a.isEmpty()) return n;
        String al = a.toLowerCase(java.util.Locale.ROOT), nl = n.toLowerCase(java.util.Locale.ROOT);
        if (nl.startsWith(al)) return n;      // el dictado repitió lo de antes y siguió
        if (al.endsWith(nl)) return a;        // o repitió solo el final
        return a + " " + n;
    }

    private static String normal(String t) {
        String s = java.text.Normalizer.normalize(t == null ? "" : t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9ñ ]", " ").replaceAll("\\s+", " ").trim();
    }

    /** Colgar con la voz: solo frases de despedida completas, para no colgar a media plática. */
    static boolean esColgar(String t) {
        String s = normal(t);
        return s.matches("(colga|cuelga|colgar|termina|terminar|fin de)( la)? llamada")
                || s.matches("(colga|cuelga|colgar)")
                || s.matches("(adios|chao|hasta luego|nos vemos|eso es todo|eso seria todo)( zeus)?");
    }

    static final int LLAMADA_SEGUIR = 0, LLAMADA_PREGUNTAR = 1, LLAMADA_COLGAR = 2;

    /** Cada escucha vacía dura unos 5 a 8 segundos: a las 8 pregunta si seguís ahí; a las 12, cuelga. */
    static int silencio(int vaciosSeguidos) {
        if (vaciosSeguidos >= 12) return LLAMADA_COLGAR;
        if (vaciosSeguidos == 8) return LLAMADA_PREGUNTAR;
        return LLAMADA_SEGUIR;
    }

    /** Lo que dice la pantalla de la llamada (1 escucha, 2 piensa, 3 habla, como el núcleo). */
    static String textoLlamada(int estado) {
        return estado == 2 ? "Pensando…" : estado == 3 ? "Hablando… (tocá el núcleo para interrumpirlo)" : "Te escucho…";
    }

    static String saludoLlamada(String personalidad) {
        String p = personalidadValida(personalidad);
        return "formal".equals(p) ? "A sus órdenes, señor." : "amigo".equals(p) ? "¿Qué onda, Jose? Te escucho." : "Aquí estoy, Jose. Decime.";
    }

    static String despedidaLlamada(String personalidad) {
        String p = personalidadValida(personalidad);
        return "formal".equals(p) ? "Hasta luego, señor." : "amigo".equals(p) ? "¡Va, Jose! Aquí estoy cuando me necesités." : "Cuando me necesités, aquí estoy, Jose.";
    }

    /** El reloj de la llamada: 00:42, 12:05 o 1:02:03. */
    static String duracionLlamada(long ms) {
        long s = Math.max(0, ms) / 1000, h = s / 3600, m = (s / 60) % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s % 60) : String.format(java.util.Locale.US, "%02d:%02d", m, s % 60);
    }

    // ---------- Ajustes: cerebro, personalidad, tope del mes y voz

    static final String[] CEREBROS = {"rapido", "potente", "maximo"};

    static String cerebroValido(String c) {
        for (String x : CEREBROS) if (x.equals(c)) return x;
        return "rapido";
    }

    static String nombreCerebro(String c) {
        String x = cerebroValido(c);
        return "maximo".equals(x) ? "Máximo" : "potente".equals(x) ? "Potente" : "Rápido";
    }

    static String detalleCerebro(String c) {
        String x = cerebroValido(c);
        if ("maximo".equals(x)) return "Fable: el más listo. Gasta 4 veces más y en la llamada hace pausas para pensar.";
        if ("potente".equals(x)) return "Opus: más listo en lo difícil. Gasta el doble y piensa un poquito antes de contestar.";
        return "Sonnet: contesta al toque. El de siempre.";
    }

    static final String[] PERSONALIDADES = {"jarvis", "formal", "amigo"};

    static String personalidadValida(String p) {
        for (String x : PERSONALIDADES) if (x.equals(p)) return x;
        return "jarvis";
    }

    static String nombrePersonalidad(String p) {
        String x = personalidadValida(p);
        return "formal".equals(x) ? "JARVIS formal" : "amigo".equals(x) ? "Como ahora" : "JARVIS salvadoreño";
    }

    static String detallePersonalidad(String p) {
        String x = personalidadValida(p);
        if ("formal".equals(x)) return "Muy correcto y elegante; te habla de usted y te dice «señor».";
        if ("amigo".equals(x)) return "Amigo salvadoreño, directo y sencillo.";
        return "Elegante y sereno, con humor fino, pero de vos y de cuate.";
    }

    static final int[] TOPES = {3, 5, 10, 20, 30};

    static String textoTope(double tope, double gastado) {
        return "Tope del mes: " + plataCorta(tope) + " · llevás " + plata(gastado);
    }

    /** Las voces de Google se llaman como «es-us-x-esd-local»: se muestran como «es-US · voz D · sin internet». */
    static String nombreVoz(String tecnico) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^([a-z]{2})-([a-z]{2})-x-[a-z]{2}([a-z])-(local|network)$").matcher(tecnico == null ? "" : tecnico);
        if (!m.matches()) return tecnico == null ? "" : tecnico;
        return m.group(1) + "-" + m.group(2).toUpperCase(java.util.Locale.ROOT) + " · voz " + m.group(3).toUpperCase(java.util.Locale.ROOT) + " · " + ("local".equals(m.group(4)) ? "sin internet" : "con internet");
    }

    /** Ajustes › Lo que sabe hacer Zeus. */
    static String habilidades() {
        return "• Llamada: tocá el micrófono y platicá; Zeus escucha, contesta y vuelve a escuchar hasta que colgás (o decís «adiós, Zeus»).\n"
                + "• Caja: anota ventas, gastos, fiados y productos (con tu «sí») y te dice cuánto llevás, quién te debe y qué se acaba.\n"
                + "• Citas: las de hoy, apartar por voz (con tu «sí») y el aviso 30 minutos antes, con botón para recordarle al cliente.\n"
                + "• Clientes: a quién le toca corte, quién cumple años y quién tiene su premio de la Tarjeta Meraki.\n"
                + "• Recordatorios por voz: «recordame mañana a las 3 que…».\n"
                + "• Resumen de la mañana, resumen del lunes y cierre del día con tu meta.\n"
                + "• Correos: los busca y te los lee, prepara respuestas que salen con tu «sí», y el agente contesta solo lo sencillo.\n"
                + "• WhatsApp Business: te lee los mensajes que llegan y manda la respuesta con tu «sí».\n"
                + "• La burbuja: en cualquier app te dice lo que ve en tu pantalla.\n"
                + "• Control del teléfono: «abrí Spotify y poné…», «buscá en YouTube…», «escribile a Carlos por WhatsApp…». Abre y maneja tus apps; te pregunta antes de mandar y pide tu PIN para lo delicado. Bancos, pagos y ajustes no los toca.\n"
                + "• Manos libres: decís «Zeus» y lo que necesités, sin tocar el teléfono.\n"
                + "• Avisos: presupuesto, saldo de Anthropic, inventario bajo y lo que hizo el agente de correos.";
    }

    // ---------- los correos (Gmail con la app de Google de Jose) y el agente que contesta solo

    /** Ajustes › Correos. Cada correo es null si no está conectado, "" si está conectado sin saber cuál. */
    static String textoCorreos(boolean app, String meraki, boolean merakiSolo, String personal, boolean personalSolo, double gastado, double limite) {
        if (!app) return "Para que Zeus lea y conteste tus correos, primero creá tu app «Zeus» en Google Cloud y pegá aquí su Client ID y su Client secret (los pasos te los da Claude).\n"
                + "Lo de plata, bancos y Hacienda siempre te lo deja a vos.";
        return "App de Google lista ✓\nMeraki: " + cuentaTxt(meraki, merakiSolo) + "\nPersonal: " + cuentaTxt(personal, personalSolo)
                + "\n" + (gastado >= limite - 1e-9 ? "El agente llegó a su tope de " + plataCorta(limite) + " este mes: lo que llegue te lo deja a vos." : "El agente lleva " + plata(gastado) + " de " + plataCorta(limite) + " este mes.")
                + "\nLo de plata, bancos, Hacienda y lo delicado siempre te lo deja a vos.";
    }

    private static String cuentaTxt(String email, boolean solo) {
        if (email == null) return "sin conectar";
        return (email.isEmpty() ? "conectado" : email) + " ✓ · " + (solo ? "contesta solo" : "solo te avisa");
    }

    /** El interruptor del agente de una cuenta («meraki» o «personal»). */
    static String botonAgente(String cuenta, boolean activo) {
        return ("meraki".equals(cuenta) ? "Meraki" : "Personal") + ": Zeus contesta solo · " + (activo ? "SÍ" : "NO");
    }

    /** Lo pendiente («caja», «cita», «whatsapp» o «correo»): la pregunta, el botón y lo que se dice al tocarlo. */
    static String preguntaPendiente(String tipo) {
        return "cita".equals(tipo) ? "¿La aparto?" : "whatsapp".equals(tipo) || "correo".equals(tipo) ? "¿Lo mando?" : "¿Lo anoto?";
    }
    static String botonSi(String tipo) {
        return "cita".equals(tipo) ? "Sí, apartala" : "whatsapp".equals(tipo) || "correo".equals(tipo) ? "Sí, mandalo" : "Sí, anotalo";
    }
    static String textoConfirmando(String tipo, boolean si) {
        boolean cita = "cita".equals(tipo), mandar = "whatsapp".equals(tipo) || "correo".equals(tipo);
        if (si) return cita ? "Apartando…" : mandar ? "Mandando…" : "Anotando…";
        return cita ? "Listo, no la aparto." : mandar ? "Listo, no lo mando." : "Listo, no lo anoto.";
    }

    /**
     * El aviso de lo que hizo el agente: {título, texto}, o vacío si no hay nada.
     * Cada entrada: {acción («respondio» o «pregunta»), de quién, asunto, motivo, lo que contestó}.
     */
    static String[] avisoCorreos(java.util.List<String[]> e) {
        if (e == null || e.isEmpty()) return new String[0];
        if (e.size() == 1) {
            String[] x = e.get(0);
            if ("respondio".equals(x[0])) return new String[]{"Zeus le contestó a " + x[1], x[2] + " · «" + corto(x[4], 140) + "»"};
            return new String[]{"Correo para vos: " + x[1], x[2] + " · " + corto(x[3], 160)};
        }
        StringBuilder t = new StringBuilder();
        for (String[] x : e) {
            if (t.length() > 0) t.append("\n");
            t.append("respondio".equals(x[0]) ? "Le contestó a " : "Te dejó a vos: ").append(x[1]).append(" · ").append(x[2]);
        }
        return new String[]{"Zeus atendió " + e.size() + " correos", t.toString()};
    }

    private static String corto(String t, int max) {
        String s = t == null ? "" : t.replaceAll("\\s+", " ").trim();
        return s.length() <= max ? s : s.substring(0, max - 1).trim() + "…";
    }

    /** Para el cierre del día: lo que hizo el agente hoy. */
    static String correosDelDia(int respondidos, int preguntas) {
        String r = respondidos + (respondidos == 1 ? " correo" : " correos"), p = preguntas + (preguntas == 1 ? " correo" : " correos");
        if (respondidos > 0 && preguntas > 0) return "Hoy Zeus contestó " + r + " solo y te dejó " + preguntas + " a vos.";
        if (respondidos > 0) return "Hoy Zeus contestó " + r + " solo.";
        if (preguntas > 0) return "Hoy Zeus te dejó " + p + " a vos.";
        return "";
    }

    /** La medianoche (de El Salvador) del día de «t». */
    static long inicioDiaSV(long t) {
        long sv = 6 * 3600000L;
        return Math.floorDiv(t - sv, 86400000L) * 86400000L + sv;
    }

    /** Marca de un mensaje para no guardarlo ni leerlo dos veces (WhatsApp vuelve a mandar la conversación completa). */
    static String waId(String clave, long t, String texto) {
        return clave + "|" + t + "|" + Integer.toHexString((texto == null ? "" : texto).hashCode());
    }

    /** Enlace de WhatsApp con el mensaje ya escrito; Jose solo toca enviar. */
    static String waLink(String tel, String texto) {
        String n = waNumero(tel);
        if (n == null) return null;
        try { // URLEncoder.encode(String, Charset) no existe antes de Android 13: se usa el nombre de la codificación
            return "https://wa.me/" + n + "?text=" + URLEncoder.encode(texto == null ? "" : texto, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) { return "https://wa.me/" + n; }
    }

    /** El cuarto más alto del tope (25, 50, 75 o 100 %) que se cruzó al pasar de «antes» a «ahora»; 0 si ninguno. */
    static int umbralNuevo(double antes, double ahora, double limite) {
        if (limite <= 0) return 0;
        for (int p : new int[]{100, 75, 50, 25}) {
            double marca = limite * p / 100.0;
            if (ahora >= marca - 1e-9 && antes < marca - 1e-9) return p;
        }
        return 0;
    }

    static int diaSemanaSV(long t) { // 0 = domingo … 6 = sábado (el 1 de enero de 1970 fue jueves)
        long dia = Math.floorDiv(t - SV, DIA);
        return (int) Math.floorMod(dia + 4, 7L);
    }

    static boolean esLunesSV(long t) { return diaSemanaSV(t) == 1; }

    /** La próxima hora del resumen: hh:mm de martes a domingo; el lunes a las 8:00 si «lunes8» (resumen de la semana). */
    static long proximaManana(long ahora, int hh, int mm, boolean lunes8) {
        long inicioHoy = Math.floorDiv(ahora - SV, DIA) * DIA + SV;
        for (int d = 0; d <= 8; d++) {
            long inicio = inicioHoy + d * DIA;
            boolean lunes = esLunesSV(inicio);
            long t = inicio + (lunes && lunes8 ? 8 * HORA : hh * HORA + mm * MIN);
            if (t > ahora) return t;
        }
        return inicioHoy + DIA + hh * HORA + mm * MIN;
    }

    /** «HH:MM» en El Salvador. */
    static String horaSV(long t) {
        long m = Math.floorMod(t - SV, DIA) / MIN;
        return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    /** Entre 6:00 a. m. y 8:00 p. m.: para avisos que pueden esperar (no despertar a Jose de noche). */
    static boolean esDeDia(long t) {
        long h = Math.floorMod(t - SV, DIA) / HORA;
        return h >= 6 && h < 20;
    }

    static String primerNombre(String nombre) {
        if (nombre == null) return "";
        String n = nombre.trim();
        int i = n.indexOf(' ');
        return i > 0 ? n.substring(0, i) : n;
    }

    // Mensajes que Jose manda él mismo por WhatsApp: voseo, cortos, con 2 o 3 emojis y una invitación clara.
    static String msgRecordatorio(String nombre, String hora) {
        return holaCon("¡Hola", nombre) + " 💈 Te recordamos tu cita de hoy a las " + hora + " en Meraki Barbershop. ¡Te esperamos! ✂️";
    }

    static String msgCumple(String nombre) {
        return holaCon("¡Feliz cumpleaños", nombre) + " 🎂 De parte de Meraki Barbershop te deseamos un gran día. Cuando querás, apartá tu corte aquí: https://merakibarbershop.com/citas 💈";
    }

    static String msgRegreso(String nombre, int dias) {
        return holaCon("¡Hola", nombre) + " 💈 Ya van " + dias + " días desde tu último corte en Meraki. ¿Te apartamos un espacio esta semana? Agendá aquí: https://merakibarbershop.com/citas ✂️";
    }

    /** «Buenos días» (5 a 11:59), «Buenas tardes» (12 a 6:59 p. m.) o «Buenas noches», con la hora de El Salvador. */
    static String saludo(long t) {
        long h = Math.floorMod(t - SV, DIA) / HORA;
        return h >= 5 && h < 12 ? "Buenos días" : h >= 12 && h < 19 ? "Buenas tardes" : "Buenas noches";
    }

    /** Cuántas citas caen el mismo día (en El Salvador) que «ahora». */
    static int citasDeHoy(List<Long> tiempos, long ahora) {
        if (tiempos == null) return 0;
        long hoy = Math.floorDiv(ahora - SV, DIA);
        int n = 0;
        for (Long t : tiempos) if (t != null && Math.floorDiv(t - SV, DIA) == hoy) n++;
        return n;
    }

    /** La línea de la portada: «2 citas hoy · Te deben $12.00». */
    static String lineaDelDia(int citasHoy, double fiados) {
        String c = citasHoy <= 0 ? "Sin citas hoy" : citasHoy == 1 ? "1 cita hoy" : citasHoy + " citas hoy";
        String f = fiados > 0.005 ? "Te deben " + String.format(java.util.Locale.US, "$%.2f", fiados) : "Nadie te debe";
        return c + " · " + f;
    }

    private static final String[] DIAS = {"JUE", "VIE", "SÁB", "DOM", "LUN", "MAR", "MIÉ"}; // el día 0 (1/1/1970) fue jueves
    private static final String[] MESES = {"ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC"};

    /** «JUE · 10 DIC», con la fecha de El Salvador. */
    static String fechaCorta(long t) {
        long dia = Math.floorDiv(t - SV, DIA);
        java.time.LocalDate f = java.time.LocalDate.ofEpochDay(dia);
        return DIAS[(int) Math.floorMod(dia, 7L)] + " · " + f.getDayOfMonth() + " " + MESES[f.getMonthValue() - 1];
    }

    /** La hora de El Salvador para el reloj: {«16:43», «27», ""} o, en 12 horas, {«4:43», «27», «P. M.»}. */
    static String[] reloj(long t, boolean h24) {
        long s = Math.floorMod(t - SV, DIA) / 1000;
        int h = (int) (s / 3600), m = (int) (s / 60 % 60), seg = (int) (s % 60);
        String mm = String.format(java.util.Locale.US, "%02d", m), ss = String.format(java.util.Locale.US, "%02d", seg);
        if (h24) return new String[]{String.format(java.util.Locale.US, "%02d", h) + ":" + mm, ss, ""};
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return new String[]{h12 + ":" + mm, ss, h < 12 ? "A. M." : "P. M."};
    }

    /** Cuánto del tope lleva gastado, de 0 a 100. */
    static int porcentaje(double gastado, double limite) {
        if (!(limite > 0)) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(gastado / limite * 100)));
    }

    /** La hora («HH:MM») de la próxima cita de hoy que todavía no pasó, o "" si ya no quedan. */
    static String proximaCita(List<Long> tiempos, long ahora) {
        if (tiempos == null) return "";
        long hoy = Math.floorDiv(ahora - SV, DIA), mejor = Long.MAX_VALUE;
        for (Long t : tiempos) if (t != null && t >= ahora && Math.floorDiv(t - SV, DIA) == hoy && t < mejor) mejor = t;
        return mejor == Long.MAX_VALUE ? "" : horaSV(mejor);
    }

    /** «¡Hola, Ana!» o, si no hay nombre, «¡Hola!». */
    private static String holaCon(String inicio, String nombre) {
        String n = primerNombre(nombre);
        return n.isEmpty() ? inicio + "!" : inicio + ", " + n + "!";
    }

    private static String limpio(String t) {
        if (t == null) return "";
        return java.text.Normalizer.normalize(t.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
    }

    /** ¿Jose confirmó por voz? («sí», «dale», «anótalo», «claro», «va»…) */
    static boolean esSi(String t) {
        String s = limpio(t);
        return s.matches("(si|dale|claro|va|simon|ok|okay|de una|correcto|anotalo|anotala|hacelo|apartala|apartalo|agendala|agendalo|ponela|ponelo|mandalo|mandala|mandaselo|envialo|enviala)( .*)?") && !esNo(t);
    }

    /** ¿Jose dijo que no? («no», «mejor no», «cancelalo»…). «noventa» no cuenta. */
    static boolean esNo(String t) {
        String s = limpio(t);
        return s.matches("(no|mejor no|cancela|cancelalo|cancelar|olvidalo|nada)( .*)?");
    }

    // ---------- meta del mes y cierre del día

    /** La meta: que Meraki le deje a Jose $800 al mes (ganancia = ventas − gastos). Se cambia en Ajustes. */
    static final double META_POR_DEFECTO = 800;

    /** «$1,234.50» y «-$5.00». */
    static String plata(double x) {
        double r = Math.round(x * 100) / 100.0;
        return (r < 0 ? "-$" : "$") + String.format(java.util.Locale.US, "%,.2f", Math.abs(r));
    }

    /** Sin centavos si es redondo: «$800», «$1,000»; si no, «$812.50». */
    static String plataCorta(double x) {
        if (Math.abs(x - Math.rint(x)) < 0.005) return (x < 0 ? "-$" : "$") + String.format(java.util.Locale.US, "%,d", Math.abs((long) Math.rint(x)));
        return plata(x);
    }

    /** Días de trabajo (martes a domingo) que quedan en el mes de El Salvador; hoy cuenta si todavía no es la hora del cierre. */
    static int diasDeTrabajoQuedan(long ahora, int cierreMin) {
        long hoy = Math.floorDiv(ahora - SV, DIA);
        java.time.LocalDate f = java.time.LocalDate.ofEpochDay(hoy);
        long fin = hoy + (f.lengthOfMonth() - f.getDayOfMonth());
        long minuto = Math.floorMod(ahora - SV, DIA) / MIN;
        int n = 0;
        for (long dd = minuto < cierreMin ? hoy : hoy + 1; dd <= fin; dd++) if (Math.floorMod(dd + 4, 7L) != 1) n++; // 1 = lunes
        return n;
    }

    /** Cuánto falta por día para la meta, redondeado hacia arriba al centavo; 0 si ya se cumplió; sin días, todo lo que falta. */
    static double faltaPorDia(double meta, double llevado, int dias) {
        if (llevado >= meta - 1e-9) return 0.0;
        double falta = meta - llevado;
        if (dias <= 0) return Math.round(falta * 100) / 100.0;
        return Math.ceil(falta / dias * 100 - 1e-9) / 100.0;
    }

    /** La línea de la cajita META DEL MES: «de $800 · faltan $25.69/día» o «¡Meta cumplida! +$12.50». */
    static String lineaMeta(double meta, double llevado, int dias) {
        if (llevado >= meta - 1e-9) {
            double extra = llevado - meta;
            return extra >= 0.005 ? "¡Meta cumplida! +" + plata(extra) : "¡Meta cumplida!";
        }
        return "de " + plataCorta(meta) + " · faltan " + plata(faltaPorDia(meta, llevado, dias)) + (dias > 0 ? "/día" : "");
    }

    /** Un monto escrito por Jose («$1,000», «850.50») o -1 si no sirve (palabras, cero o algo exagerado). */
    static double leerMonto(String t) {
        if (t == null) return -1;
        String s = t.trim().replace("$", "").replace(",", "").trim();
        if (!s.matches("\\d{1,6}(\\.\\d{1,2})?")) return -1;
        double v = Double.parseDouble(s);
        return v > 0 && v <= 100_000 ? v : -1;
    }

    /** El cierre del día para leerlo en voz alta: lo vendido, lo gastado, lo que quedó y cómo va la meta del mes. */
    static String msgCierre(double vendido, int cobros, double gastado, double meta, double llevadoMes, int diasQuedan) {
        StringBuilder s = new StringBuilder();
        boolean ventas = vendido > 0.005;
        if (ventas) s.append("Hoy vendiste ").append(plata(vendido)).append(" en ").append(cobros).append(cobros == 1 ? " cobro" : " cobros");
        else if (cobros > 0) s.append("Hoy no entró dinero a la Caja"); // solo fiados
        else s.append("Hoy no se anotó ninguna venta en la Caja");
        if (gastado > 0.005) {
            s.append(" y gastaste ").append(plata(gastado));
            if (ventas) { double neto = vendido - gastado; s.append(neto >= -0.005 ? ": te quedaron " : ": quedaste en ").append(plata(neto)); }
            s.append(".");
        } else s.append(ventas ? " y no anotaste gastos." : ".");
        if (meta > 0) {
            if (llevadoMes >= meta - 1e-9) s.append(" ¡Ya cumpliste tu meta del mes de ").append(plataCorta(meta)).append("! Llevás ").append(plata(llevadoMes)).append(".");
            else {
                boolean rojo = llevadoMes < -0.005;
                if (rojo) s.append(" Este mes los gastos van ").append(plata(-llevadoMes)).append(" arriba de las ventas");
                else s.append(" Este mes llevás ").append(plata(llevadoMes)).append(" de tu meta de ").append(plataCorta(meta));
                if (diasQuedan > 0) s.append(rojo ? "; para tu meta de " + plataCorta(meta) + " te faltan " : "; te faltan ").append(plata(faltaPorDia(meta, llevadoMes, diasQuedan))).append(" por día");
                s.append(".");
            }
        }
        return s.toString();
    }

    /** La próxima hora del cierre del día (martes a domingo, a hh:mm de El Salvador), después de «ahora». */
    static long proximoCierre(long ahora, int hh, int mm) {
        long inicioHoy = Math.floorDiv(ahora - SV, DIA) * DIA + SV;
        for (int k = 0; k <= 8; k++) {
            long inicio = inicioHoy + k * DIA;
            if (esLunesSV(inicio)) continue;
            long t = inicio + hh * HORA + mm * MIN;
            if (t > ahora) return t;
        }
        return inicioHoy + 2 * DIA + hh * HORA + mm * MIN;
    }

    /** «5:00 p. m.», «6:05 a. m.», «12:00 a. m.». */
    static String horaTxt(int h, int m) {
        return (h % 12 == 0 ? 12 : h % 12) + ":" + String.format(java.util.Locale.US, "%02d", m) + (h < 12 ? " a. m." : " p. m.");
    }

    private static final String[] DIAS_C = {"jue", "vie", "sáb", "dom", "lun", "mar", "mié"}; // el día 0 (1/1/1970) fue jueves
    private static final String[] MESES_C = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};

    /** Cuándo suena un recordatorio, dicho corto: «hoy a las 4:30 p. m.», «mañana a las 9:00 a. m.», «el sáb 12 dic a las 7:05 a. m.». */
    static String cuandoTxt(long t, long ahora) {
        long dT = Math.floorDiv(t - SV, DIA), dA = Math.floorDiv(ahora - SV, DIA), m = Math.floorMod(t - SV, DIA) / MIN;
        String h = horaTxt((int) (m / 60), (int) (m % 60));
        if (dT == dA) return "hoy a las " + h;
        if (dT == dA + 1) return "mañana a las " + h;
        java.time.LocalDate f = java.time.LocalDate.ofEpochDay(dT);
        return "el " + DIAS_C[(int) Math.floorMod(dT, 7L)] + " " + f.getDayOfMonth() + " " + MESES_C[f.getMonthValue() - 1] + " a las " + h;
    }

    /** El aviso de premio listo de la Tarjeta Meraki (la misma plantilla del CRM), para mandarlo por WhatsApp. */
    static String msgPremio(String nombre, String premio) {
        String n = primerNombre(nombre), pr = premio == null || premio.trim().isEmpty() ? "tu premio" : premio.trim();
        return (n.isEmpty() ? "¡Completaste" : n + ", ¡completaste") + " tu Tarjeta Meraki! 🏆 En tu próxima visita tenés " + pr + ". Escribime para apartarte tu espacio.";
    }

    /**
     * Manos libres: si en lo dicho aparece «Zeus» (o «Seus», como a veces lo escribe el dictado), devuelve lo que se dijo
     * después (la orden), "" si solo se dijo el nombre, o null si no se dijo.
     */
    static final int MANOS_PAUSA = 0, MANOS_RESPUESTA = 1, MANOS_ZEUS = 2;

    /** Qué hace el micrófono de manos libres: descansa (Zeus ocupado o la app escondida), oye la respuesta a lo pendiente o espera «Zeus». */
    static int queHaceManos(boolean reposo, boolean enPantalla, String pendiente, String yaOida) {
        if (!reposo || !enPantalla) return MANOS_PAUSA;
        return escucharRespuesta(pendiente, yaOida) ? MANOS_RESPUESTA : MANOS_ZEUS;
    }

    /** Manos libres, con Zeus en reposo: ¿oye ya el sí o el no de lo pendiente (sin decir «Zeus»)? Una sola vez por cada cosa pendiente. */
    static boolean escucharRespuesta(String pendiente, String yaOida) {
        return pendiente != null && !pendiente.equals(yaOida);
    }

    static String despuesDeZeus(String t) {
        if (t == null) return null;
        String[] p = t.trim().split("\\s+");
        for (int i = 0; i < p.length; i++) {
            String n = limpio(p[i]);
            if (n.equals("zeus") || n.equals("seus") || n.equals("zeuz") || n.equals("zeuss")) {
                StringBuilder r = new StringBuilder();
                for (int j = i + 1; j < p.length; j++) { if (r.length() > 0) r.append(' '); r.append(p[j]); }
                return r.toString().replaceAll("^[,.;:!¡\\s]+", "").trim();
            }
        }
        return null;
    }

    /** Citas a las que todavía les toca su aviso de 30 minutos antes, sin repetir y en orden. */
    static List<Long> citasAProgramar(List<Long> tiempos, long ahora) {
        TreeSet<Long> s = new TreeSet<>();
        if (tiempos != null) for (Long t : tiempos) if (t != null && t - AVISO_CITA > ahora) s.add(t);
        return new ArrayList<>(s);
    }

    // ---------- la oficina: cada ayudante de Zeus en su escritorio, visto desde arriba

    static final String TRABAJA = "trabaja", ESPERA = "espera", LISTO = "listo", LIBRE = "libre";
    /** Los escritorios, en orden: {nombre, estado, detalle}. Solo usa lo que Zeus ya tiene guardado; nada inventado. */
    static final String[] NOMBRES_OFICINA = {"Citas", "Recordatorios", "Por volver", "Cumpleaños", "Inventario", "Tarjeta Meraki", "Correos", "WhatsApp",
            "Te deben", "Meta del mes", "Caja de hoy", "Resumen y cierre", "Posts del día", "La burbuja"};

    /**
     * citasHoy y proxima: las de hoy y la hora de la siguiente («» si ya pasaron). recordatorios y proximoRec: los que faltan y cuándo suena el primero.
     * correoAgente: si algún agente de correos está encendido; correoSabido: si ya se contó lo de hoy; respondidos y dejados: lo que hizo hoy.
     * waAcceso: si Zeus ve WhatsApp Business; waMensajes: los que llegaron en las últimas 12 horas.
     */
    static String[][] escritorios(int citasHoy, String proxima, int recordatorios, String proximoRec, int toca, int cumple, int bajo, int premios,
                                  boolean correoAgente, boolean correoSabido, int respondidos, int dejados, boolean waAcceso, int waMensajes) {
        String[][] e = new String[8][];
        e[0] = citasHoy <= 0 ? fila(0, LIBRE, "Sin citas hoy")
                : proxima == null || proxima.isEmpty() ? fila(0, LISTO, cuantas(citasHoy, "Ya pasó la de hoy", "Ya pasaron las " + citasHoy + " de hoy"))
                : fila(0, TRABAJA, cuantas(citasHoy, "1 hoy", citasHoy + " hoy") + " · próxima " + proxima);
        e[1] = recordatorios <= 0 ? fila(1, LIBRE, "Nada pendiente")
                : fila(1, TRABAJA, cuantas(recordatorios, "1 pendiente", recordatorios + " pendientes") + (proximoRec == null || proximoRec.isEmpty() ? "" : " · " + proximoRec));
        e[2] = toca <= 0 ? fila(2, LISTO, "Nadie atrasado")
                : fila(2, ESPERA, cuantas(toca, "1 con mensaje listo", toca + " con mensaje listo"));
        e[3] = cumple <= 0 ? fila(3, LIBRE, "Nadie cumple hoy")
                : fila(3, ESPERA, cuantas(cumple, "1 saludo listo", cumple + " saludos listos"));
        e[4] = bajo <= 0 ? fila(4, LISTO, "Todo en orden")
                : fila(4, ESPERA, cuantas(bajo, "1 se está acabando", bajo + " se están acabando"));
        e[5] = premios <= 0 ? fila(5, LIBRE, "Nadie con premio")
                : fila(5, ESPERA, cuantas(premios, "1 premio por avisar", premios + " premios por avisar"));
        e[6] = !correoAgente ? fila(6, LIBRE, "Agente apagado")
                : !correoSabido ? fila(6, TRABAJA, "Vigilando la bandeja")
                : dejados > 0 ? fila(6, ESPERA, cuantas(dejados, "1 te lo dejó hoy", dejados + " te los dejó hoy"))
                : respondidos > 0 ? fila(6, LISTO, cuantas(respondidos, "Contestó 1 hoy", "Contestó " + respondidos + " hoy"))
                : fila(6, TRABAJA, "Vigilando, nada nuevo");
        e[7] = !waAcceso ? fila(7, LIBRE, "Sin acceso")
                : waMensajes > 0 ? fila(7, TRABAJA, cuantas(waMensajes, "1 mensaje en 12 h", waMensajes + " mensajes en 12 h"))
                : fila(7, TRABAJA, "Escuchando");
        return e;
    }

    /**
     * Los escritorios de la plata y de Zeus mismo (van después de los de escritorios()).
     * hayAgenda: si ya se trajo la agenda de la Caja. llevadoMes: ventas − gastos del mes. diasQuedan: días de trabajo que faltan.
     * resumenHoy / cierreHoy: si ya llegaron hoy; horaCierre: «5:00 p. m.». postHoy: si hoy ya le pidió el post. burbuja: si está encendida.
     */
    static String[][] escritoriosCaja(boolean hayAgenda, double fiados, double meta, double llevadoMes, int diasQuedan, double vendidoHoy, int cobrosHoy,
                                      boolean resumenHoy, boolean cierreHoy, String horaCierre, boolean postHoy, boolean burbuja) {
        String[][] e = new String[6][];
        e[0] = !hayAgenda ? fila(8, LIBRE, "Sin datos todavía")
                : fiados > 0.004 ? fila(8, ESPERA, plata(fiados) + " por cobrar")
                : fila(8, LISTO, "Nadie te debe");
        e[1] = !hayAgenda ? fila(9, LIBRE, "Sin datos todavía")
                : llevadoMes >= meta - 1e-9 ? fila(9, LISTO, "¡Meta cumplida!")
                : fila(9, TRABAJA, porcentaje(Math.max(0, llevadoMes), meta) + " % · faltan " + plata(faltaPorDia(meta, llevadoMes, diasQuedan)) + (diasQuedan > 0 ? "/día" : ""));
        e[2] = !hayAgenda ? fila(10, LIBRE, "Sin datos todavía")
                : cobrosHoy <= 0 ? fila(10, LIBRE, "Sin cobros todavía")
                : fila(10, TRABAJA, plata(vendidoHoy) + cuantas(cobrosHoy, " en 1 cobro", " en " + cobrosHoy + " cobros"));
        e[3] = cierreHoy ? fila(11, LISTO, resumenHoy ? "Los dos llegaron" : "Cierre listo")
                : resumenHoy ? fila(11, TRABAJA, "Falta el cierre" + (horaCierre == null || horaCierre.isEmpty() ? "" : ", " + horaCierre))
                : fila(11, LIBRE, "Resumen pendiente");
        e[4] = postHoy ? fila(12, LISTO, "Ya te propuso uno") : fila(12, ESPERA, "Tocá y te propone uno");
        e[5] = burbuja ? fila(13, TRABAJA, "Mirando tu pantalla") : fila(13, LIBRE, "Apagada");
        return e;
    }

    // ---------- los departamentos: Marketing, Legal y Programadores (solo escritorios con algo real detrás)

    /** Lo que se compila o publica solo en GitHub: {archivo del workflow, nombre del escritorio}. */
    static final String[][] PROGRAMADORES = {{"mateo.yml", "App Zeus"}, {"crm.yml", "Meraki CRM"}, {"enfoque.yml", "Meraki Enfoque"},
            {"fabula.yml", "Fábula"}, {"launcher.yml", "Meraki Launcher"}, {"panel.yml", "Meraki Panel"}, {"piloto.yml", "Meraki Piloto"},
            {"juego.yml", "Operación Lobo"}, {"leo.yml", "Servidor de Leo"}, {"conector.yml", "Conector de Claude"}};
    static final String[][] MARKETING_WEB = {{"web.yml", "Página web"}, {"meraki-instagram.yml", "Fotos de Instagram"}, {"meraki-datos.yml", "Datos para IA"}};

    /** «hace 5 min», «hace 3 h», «hace 2 d» (o «recién»). */
    static String haceTxt(long t, long ahora) {
        long m = Math.max(0, ahora - t) / MIN;
        if (m < 2) return "recién";
        if (m < 60) return "hace " + m + " min";
        if (m < 48 * 60) return "hace " + (m / 60) + " h";
        return "hace " + (m / (24 * 60)) + " d";
    }

    /**
     * Un escritorio de GitHub. hay: si salió en las últimas corridas; status y conclusion como los da GitHub
     * (queued / in_progress / completed y success / failure / cancelled…); t: cuándo cambió por última vez.
     */
    static String[] escritorioGitHub(String nombre, boolean hay, String status, String conclusion, int numero, long t, long ahora) {
        if (!hay) return new String[]{nombre, LIBRE, "Sin movimiento reciente"};
        if (!"completed".equals(status)) return new String[]{nombre, TRABAJA, "Trabajando #" + numero};
        if ("success".equals(conclusion)) return new String[]{nombre, LISTO, "#" + numero + " lista · " + haceTxt(t, ahora)};
        if ("failure".equals(conclusion) || "timed_out".equals(conclusion)) return new String[]{nombre, ESPERA, "Falló #" + numero + " · " + haceTxt(t, ahora)};
        return new String[]{nombre, LIBRE, "Cancelada · " + haceTxt(t, ahora)};
    }

    /** ¿De qué trámite es un correo? «hacienda», «cnr», «bancos» o null (por quién lo manda y el asunto). */
    static String tramite(String de, String asunto) {
        String x = (" " + (de == null ? "" : de) + " " + (asunto == null ? "" : asunto) + " ").toLowerCase(java.util.Locale.ROOT);
        if (x.contains("hacienda") || x.contains("mh.gob.sv") || x.contains("dgii") || x.contains("impuesto")) return "hacienda";
        if (x.contains("cnr") || x.contains("registro de comercio")) return "cnr";
        for (String b : new String[]{"banco", "cuscatl", "agricola", "agrícola", "davivienda", "promerica", "credomatic", " bac ", "hipotecario", "atlántida", "atlantida"})
            if (x.contains(b)) return "bancos";
        return null;
    }

    /** Legal: los correos de Hacienda, CNR y bancos que el agente le dejó a Jose en los últimos 7 días. */
    static String[][] escritoriosLegal(boolean agente, boolean sabido, int hacienda, int cnr, int bancos) {
        String[] nombres = {"Hacienda", "CNR", "Bancos"};
        int[] n = {hacienda, cnr, bancos};
        String[][] e = new String[3][];
        for (int i = 0; i < 3; i++) {
            e[i] = !agente ? new String[]{nombres[i], LIBRE, "Agente de correos apagado"}
                    : !sabido ? new String[]{nombres[i], TRABAJA, "Revisando tus correos"}
                    : n[i] > 0 ? new String[]{nombres[i], ESPERA, cuantas(n[i], "1 correo esta semana", n[i] + " correos esta semana")}
                    : new String[]{nombres[i], LIBRE, "Nada esta semana"};
        }
        return e;
    }

    /** Busca un escritorio por su nombre (null si no está). */
    static String[] porNombre(String[][] e, String nombre) {
        for (String[] x : e) if (x[0].equals(nombre)) return x;
        return null;
    }

    /** Une dos listas de escritorios, en orden. */
    static String[][] juntar(String[][] a, String[][] b) {
        String[][] r = new String[a.length + b.length][];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    private static String[] fila(int i, String estado, String detalle) { return new String[]{NOMBRES_OFICINA[i], estado, detalle}; }

    private static String cuantas(int n, String uno, String varios) { return n == 1 ? uno : varios; }

    /** La línea de arriba de la oficina: cuántos te esperan y cuántos trabajan. */
    static String resumenOficina(String[][] e) {
        int espera = 0, trabaja = 0;
        for (String[] x : e) { if (ESPERA.equals(x[1])) espera++; else if (TRABAJA.equals(x[1])) trabaja++; }
        String a = espera == 0 ? "Nadie te espera" : espera == 1 ? "1 te espera" : espera + " te esperan";
        return a + " · " + (trabaja == 1 ? "1 trabajando" : trabaja + " trabajando");
    }
}
