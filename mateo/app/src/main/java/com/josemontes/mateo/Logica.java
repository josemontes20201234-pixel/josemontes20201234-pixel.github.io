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
        return s.matches("(si|dale|claro|va|simon|ok|okay|de una|correcto|anotalo|anotala|hacelo)( .*)?") && !esNo(t);
    }

    /** ¿Jose dijo que no? («no», «mejor no», «cancelalo»…). «noventa» no cuenta. */
    static boolean esNo(String t) {
        String s = limpio(t);
        return s.matches("(no|mejor no|cancela|cancelalo|cancelar|olvidalo|nada)( .*)?");
    }

    /** Citas a las que todavía les toca su aviso de 30 minutos antes, sin repetir y en orden. */
    static List<Long> citasAProgramar(List<Long> tiempos, long ahora) {
        TreeSet<Long> s = new TreeSet<>();
        if (tiempos != null) for (Long t : tiempos) if (t != null && t - AVISO_CITA > ahora) s.add(t);
        return new ArrayList<>(s);
    }
}
