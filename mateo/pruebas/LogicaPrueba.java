package com.josemontes.mateo;

import java.util.Arrays;
import java.util.List;

/** Pruebas de la lógica pura de Zeus (sin Android). Correr:
 *  javac -d /tmp/z mateo/app/src/main/java/com/josemontes/mateo/Logica.java mateo/pruebas/LogicaPrueba.java && java -cp /tmp/z com.josemontes.mateo.LogicaPrueba */
public class LogicaPrueba {
    static int pasan = 0;
    static void igual(Object esperado, Object real, String que) {
        if (esperado == null ? real != null : !esperado.equals(real)) { System.out.println("✗ " + que + ": esperaba " + esperado + " y salió " + real); System.exit(1); }
        pasan++;
    }
    static long sv(String iso) { return java.time.LocalDateTime.parse(iso).toInstant(java.time.ZoneOffset.ofHours(-6)).toEpochMilli(); }

    public static void main(String[] a) {
        // WhatsApp: números de El Salvador
        igual("50370123456", Logica.waNumero("7012-3456"), "número con guion");
        igual("50360618603", Logica.waNumero("+503 6061 8603"), "número con +503 y espacios");
        igual("50360618603", Logica.waNumero("50360618603"), "número ya completo");
        igual(null, Logica.waNumero("123"), "número muy corto");
        igual(null, Logica.waNumero(""), "sin número");
        igual(null, Logica.waNumero(null), "número nulo");
        igual("https://wa.me/50370123456?text=Hola%2C%20Ana%20%F0%9F%8E%82", Logica.waLink("7012 3456", "Hola, Ana 🎂"), "enlace de WhatsApp con texto");
        igual(null, Logica.waLink("12", "Hola"), "sin enlace si el número no sirve");

        // Avisos del presupuesto: cuartos de $3
        igual(25, Logica.umbralNuevo(0.7, 0.8, 3), "cruza el 25 %");
        igual(75, Logica.umbralNuevo(1.4, 2.3, 3), "cruza 50 y 75: avisa el más alto");
        igual(100, Logica.umbralNuevo(2.9, 3.0, 3), "llega al tope");
        igual(0, Logica.umbralNuevo(0.1, 0.2, 3), "no cruza nada");
        igual(0, Logica.umbralNuevo(0.8, 0.9, 3), "ya había pasado el 25 %");

        // Resumen de la mañana (El Salvador, UTC-6): 5:30 de martes a domingo, lunes 8:00
        igual(sv("2026-12-10T05:30:00"), Logica.proximaManana(sv("2026-12-10T04:00:00"), 5, 30, true), "jueves de madrugada: hoy a las 5:30");
        igual(sv("2026-12-11T05:30:00"), Logica.proximaManana(sv("2026-12-10T06:00:00"), 5, 30, true), "jueves ya pasó: viernes 5:30");
        igual(sv("2026-12-14T08:00:00"), Logica.proximaManana(sv("2026-12-13T09:00:00"), 5, 30, true), "domingo después de las 5:30: lunes 8:00");
        igual(sv("2026-12-15T05:30:00"), Logica.proximaManana(sv("2026-12-14T09:00:00"), 5, 30, true), "lunes después de las 8: martes 5:30");
        igual(sv("2026-12-14T05:30:00"), Logica.proximaManana(sv("2026-12-13T09:00:00"), 5, 30, false), "sin resumen especial: lunes también 5:30");
        igual(true, Logica.esLunesSV(sv("2026-12-14T08:00:00")), "el 14 de diciembre de 2026 es lunes");
        igual(false, Logica.esLunesSV(sv("2026-12-15T05:30:00")), "el 15 es martes");

        // Citas que necesitan aviso 30 minutos antes
        long ahora = sv("2026-12-10T09:00:00");
        List<Long> citas = Arrays.asList(sv("2026-12-10T08:00:00"), sv("2026-12-10T09:20:00"), sv("2026-12-10T14:00:00"), sv("2026-12-10T10:00:00"), sv("2026-12-10T14:00:00"));
        igual(Arrays.asList(sv("2026-12-10T10:00:00"), sv("2026-12-10T14:00:00")), Logica.citasAProgramar(citas, ahora), "solo las que todavía tienen aviso, sin repetir y en orden");

        // Hora de El Salvador y horario para avisos que pueden esperar
        igual("14:05", Logica.horaSV(sv("2026-12-10T14:05:00")), "hora de la cita en El Salvador");
        igual(true, Logica.esDeDia(sv("2026-12-10T06:00:00")), "6 de la mañana ya es de día");
        igual(false, Logica.esDeDia(sv("2026-12-10T00:30:00")), "medianoche no");
        igual(false, Logica.esDeDia(sv("2026-12-10T20:00:00")), "8 de la noche ya no");

        // Mensajes listos para que Jose los mande por WhatsApp (voseo, cortos, con invitación)
        igual("Ana", Logica.primerNombre("  Ana López "), "primer nombre");
        igual("", Logica.primerNombre(null), "sin nombre");
        String rec = Logica.msgRecordatorio("Pedro Gómez", "14:00");
        igual(true, rec.startsWith("¡Hola, Pedro!") && rec.contains("14:00") && rec.contains("Meraki"), "recordatorio de cita");
        String cum = Logica.msgCumple("Ana López");
        igual(true, cum.contains("Feliz cumpleaños, Ana") && cum.contains("merakibarbershop.com/citas"), "saludo de cumpleaños con enlace para agendar");
        String reg = Logica.msgRegreso("Mario", 29);
        igual(true, reg.contains("Mario") && reg.contains("29 días") && reg.contains("merakibarbershop.com/citas"), "mensaje para el que tiene rato de no venir");
        igual(true, Logica.msgRecordatorio("", "9:00").startsWith("¡Hola! 💈"), "recordatorio sin nombre no deja «¡Hola, !»");
        igual(true, Logica.msgCumple(null).startsWith("¡Feliz cumpleaños! 🎂"), "cumpleaños sin nombre");
        igual(true, Logica.msgRegreso("  ", 30).startsWith("¡Hola! 💈"), "regreso sin nombre");

        // Confirmar por voz lo que Zeus va a anotar
        igual(true, Logica.esSi("Sí"), "sí");
        igual(true, Logica.esSi("dale, anótalo"), "dale");
        igual(true, Logica.esSi("si claro"), "si sin tilde");
        igual(false, Logica.esSi("no"), "no no es sí");
        igual(false, Logica.esSi("¿cuánto llevo hoy?"), "una pregunta no es sí");
        igual(true, Logica.esNo("no, mejor no"), "no");
        igual(true, Logica.esNo("cancelalo"), "cancelar");
        igual(false, Logica.esNo("noventa centavos de gaseosa"), "«noventa» no es no");

        // Portada: saludo según la hora de El Salvador y la línea del día
        igual("Buenos días", Logica.saludo(sv("2026-12-10T05:00:00")), "5 a. m. ya es buenos días");
        igual("Buenos días", Logica.saludo(sv("2026-12-10T11:59:00")), "11:59 todavía buenos días");
        igual("Buenas tardes", Logica.saludo(sv("2026-12-10T12:00:00")), "mediodía, buenas tardes");
        igual("Buenas tardes", Logica.saludo(sv("2026-12-10T18:59:00")), "6:59 p. m. buenas tardes");
        igual("Buenas noches", Logica.saludo(sv("2026-12-10T19:00:00")), "7 p. m. buenas noches");
        igual("Buenas noches", Logica.saludo(sv("2026-12-11T04:59:00")), "madrugada, buenas noches");
        java.util.List<Long> deHoy = java.util.Arrays.asList(sv("2026-12-10T08:00:00"), sv("2026-12-10T15:30:00"), sv("2026-12-11T09:00:00"));
        igual(2, Logica.citasDeHoy(deHoy, sv("2026-12-10T16:45:00")), "cuenta las citas de hoy, no las de mañana");
        igual(1, Logica.citasDeHoy(deHoy, sv("2026-12-11T06:00:00")), "al día siguiente cuenta solo la de ese día");
        igual(0, Logica.citasDeHoy(null, sv("2026-12-10T10:00:00")), "sin agenda, cero");
        igual("2 citas hoy · Te deben $12.00", Logica.lineaDelDia(2, 12.0), "línea del día con citas y fiados");
        igual("1 cita hoy · Nadie te debe", Logica.lineaDelDia(1, 0), "una cita, en singular");
        igual("Sin citas hoy · Te deben $3.50", Logica.lineaDelDia(0, 3.5), "sin citas pero con fiados");
        igual("Sin citas hoy · Nadie te debe", Logica.lineaDelDia(0, 0.0004), "centavos de redondeo no cuentan como deuda");

        // Tablero: reloj, fecha, barra del presupuesto y próxima cita
        igual("JUE · 10 DIC", Logica.fechaCorta(sv("2026-12-10T16:43:27")), "fecha corta en español");
        igual("LUN · 1 ENE", Logica.fechaCorta(sv("2029-01-01T00:10:00")), "primero de enero");
        igual("16:43|27|", String.join("|", Logica.reloj(sv("2026-12-10T16:43:27"), true)), "reloj de 24 horas");
        igual("4:43|27|P. M.", String.join("|", Logica.reloj(sv("2026-12-10T16:43:27"), false)), "reloj de 12 horas en la tarde");
        igual("12:05|09|A. M.", String.join("|", Logica.reloj(sv("2026-12-10T00:05:09"), false)), "medianoche en 12 horas es 12 a. m.");
        igual("12:00|00|P. M.", String.join("|", Logica.reloj(sv("2026-12-10T12:00:00"), false)), "mediodía es 12 p. m.");
        igual(3, Logica.porcentaje(0.09, 3), "nueve centavos de tres dólares es 3 %");
        igual(100, Logica.porcentaje(3.4, 3), "la barra no pasa de 100");
        igual(0, Logica.porcentaje(1, 0), "sin tope, cero");
        igual("15:30", Logica.proximaCita(deHoy, sv("2026-12-10T10:00:00")), "la próxima cita de hoy");
        igual("", Logica.proximaCita(deHoy, sv("2026-12-10T16:00:00")), "ya no quedan citas hoy");

        // Colores de Zeus: se cambian fácil y un nombre raro cae en Cyber Lime
        igual("lima", Paleta.porId("lima").id, "la paleta de siempre");
        igual("neon", Paleta.porId("neon").id, "se puede escoger otra");
        igual("lima", Paleta.porId("no-existe").id, "un nombre raro vuelve a Cyber Lime");
        igual("lima", Paleta.porId(null).id, "sin nada guardado, Cyber Lime");
        igual(0x608FD728, Paleta.conAlfa(0xFF8FD728, 0x60), "el mismo color con otra transparencia");
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Paleta pa : Paleta.TODAS) ids.add(pa.id);
        igual(Paleta.TODAS.length, ids.size(), "cada paleta tiene su propio nombre");

        System.out.println("✓ " + pasan + " pruebas pasaron");
    }
}
