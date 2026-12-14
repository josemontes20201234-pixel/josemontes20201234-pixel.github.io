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

        // Meta del mes: lo que Meraki le deja a Jose (ventas − gastos), repartido en los días de trabajo que quedan
        int cierre = 17 * 60;
        igual(19, Logica.diasDeTrabajoQuedan(sv("2026-12-10T09:00:00"), cierre), "jueves 10 en la mañana: hoy y 18 días más (sin los 3 lunes)");
        igual(18, Logica.diasDeTrabajoQuedan(sv("2026-12-10T21:10:00"), cierre), "después del cierre, hoy ya no cuenta");
        igual(3, Logica.diasDeTrabajoQuedan(sv("2026-12-28T09:00:00"), cierre), "un lunes no cuenta: quedan 29, 30 y 31");
        igual(1, Logica.diasDeTrabajoQuedan(sv("2026-12-31T09:00:00"), cierre), "último día del mes antes del cierre");
        igual(0, Logica.diasDeTrabajoQuedan(sv("2026-12-31T18:00:00"), cierre), "último día después del cierre");
        igual(24, Logica.diasDeTrabajoQuedan(sv("2027-02-01T05:00:00"), cierre), "febrero de 2027: 28 días menos 4 lunes (el 1 es lunes)");
        igual(25.69, Logica.faltaPorDia(800, 312, 19), "(800 − 312) / 19, redondeado hacia arriba al centavo");
        igual(0.0, Logica.faltaPorDia(800, 850, 10), "meta cumplida: no falta nada");
        igual(40.0, Logica.faltaPorDia(800, 760, 0), "sin días: falta todo lo que queda");
        igual("de $800 · faltan $25.69/día", Logica.lineaMeta(800, 312, 19), "línea de la cajita de la meta");
        igual("¡Meta cumplida! +$12.50", Logica.lineaMeta(800, 812.5, 4), "meta cumplida y lo que pasó");
        igual("¡Meta cumplida!", Logica.lineaMeta(800, 800, 4), "justo en la meta");
        igual("de $800 · faltan $40.00", Logica.lineaMeta(800, 760, 0), "ya no quedan días");
        igual("de $812.50 · faltan $1.00/día", Logica.lineaMeta(812.5, 811.5, 1), "meta con centavos");
        igual(1000.0, Logica.leerMonto("$1,000"), "monto con signo y coma");
        igual(850.5, Logica.leerMonto(" 850.50 "), "monto con centavos");
        igual(-1.0, Logica.leerMonto("mil"), "palabras no");
        igual(-1.0, Logica.leerMonto("0"), "cero no sirve de meta");
        igual(-1.0, Logica.leerMonto(null), "nada");

        // Cierre del día (para leerlo en voz alta)
        igual("Hoy vendiste $45.50 en 9 cobros y gastaste $12.00: te quedaron $33.50. Este mes llevás $312.00 de tu meta de $800; te faltan $25.69 por día.",
                Logica.msgCierre(45.5, 9, 12, 800, 312, 19), "cierre normal con meta");
        igual("Hoy vendiste $20.00 en 1 cobro y no anotaste gastos. ¡Ya cumpliste tu meta del mes de $800! Llevás $850.00.",
                Logica.msgCierre(20, 1, 0, 800, 850, 5), "cierre con la meta ya cumplida");
        igual("Hoy no se anotó ninguna venta en la Caja y gastaste $5.00. Este mes los gastos van $60.00 arriba de las ventas; para tu meta de $800 te faltan $47.78 por día.",
                Logica.msgCierre(0, 0, 5, 800, -60, 18), "día sin ventas y mes en rojo");
        igual("Hoy vendiste $10.00 en 2 cobros y gastaste $15.00: quedaste en -$5.00.",
                Logica.msgCierre(10, 2, 15, 0, 0, 0), "sin meta y con más gastos que ventas");
        igual("Hoy vendiste $700.00 en 40 cobros y no anotaste gastos. Este mes llevás $700.00 de tu meta de $800.",
                Logica.msgCierre(700, 40, 0, 800, 700, 0), "último día sin cumplir la meta");
        igual(sv("2026-12-10T17:00:00"), Logica.proximoCierre(sv("2026-12-10T09:00:00"), 17, 0), "jueves en la mañana: hoy a las 5");
        igual(sv("2026-12-11T17:00:00"), Logica.proximoCierre(sv("2026-12-10T17:00:00"), 17, 0), "justo a las 5: el de mañana");
        igual(sv("2026-12-15T17:00:00"), Logica.proximoCierre(sv("2026-12-13T18:00:00"), 17, 0), "domingo en la noche: el martes (el lunes no)");
        igual(sv("2026-12-15T17:30:00"), Logica.proximoCierre(sv("2026-12-14T09:00:00"), 17, 30), "lunes: hasta el martes, a la hora escogida");
        igual("5:00 p. m.", Logica.horaTxt(17, 0), "hora bonita en la tarde");
        igual("6:05 a. m.", Logica.horaTxt(6, 5), "hora bonita en la mañana");
        igual("12:30 p. m.", Logica.horaTxt(12, 30), "mediodía");
        igual("12:00 a. m.", Logica.horaTxt(0, 0), "medianoche");

        // Citas por voz: confirmar con «apartala»
        igual(true, Logica.esSi("sí, apartala"), "sí, apartala");
        igual(true, Logica.esSi("apártala"), "apártala con tilde");
        igual(true, Logica.esSi("agendalo"), "agendalo");
        igual(false, Logica.esSi("no la apartés"), "no la apartés no es sí");

        // Recordatorios por voz: cuándo suena, dicho corto
        igual("hoy a las 4:30 p. m.", Logica.cuandoTxt(sv("2026-12-10T16:30:00"), sv("2026-12-10T09:00:00")), "recordatorio de hoy");
        igual("mañana a las 9:00 a. m.", Logica.cuandoTxt(sv("2026-12-11T09:00:00"), sv("2026-12-10T21:00:00")), "recordatorio de mañana");
        igual("el sáb 12 dic a las 7:05 a. m.", Logica.cuandoTxt(sv("2026-12-12T07:05:00"), sv("2026-12-10T21:00:00")), "recordatorio de otro día");
        igual("el vie 1 ene a las 12:00 p. m.", Logica.cuandoTxt(sv("2027-01-01T12:00:00"), sv("2026-12-10T21:00:00")), "recordatorio del otro año");

        // Premios de la Tarjeta Meraki: el mismo mensaje del CRM
        igual("Ana, ¡completaste tu Tarjeta Meraki! 🏆 En tu próxima visita tenés corte gratis. Escribime para apartarte tu espacio.",
                Logica.msgPremio("Ana López", "corte gratis"), "aviso del premio listo");
        igual("¡Completaste tu Tarjeta Meraki! 🏆 En tu próxima visita tenés tu premio. Escribime para apartarte tu espacio.",
                Logica.msgPremio("", ""), "sin nombre ni premio");

        // Manos libres: lo que se dijo después de «Zeus»
        igual("apartale a Carlos mañana a las 3", Logica.despuesDeZeus("Zeus apartale a Carlos mañana a las 3"), "orden después de Zeus");
        igual("¿cuánto llevo hoy?", Logica.despuesDeZeus("oye Zeus, ¿cuánto llevo hoy?"), "con «oye» y coma");
        igual("cuánto vendí", Logica.despuesDeZeus("Seus cuánto vendí"), "el dictado a veces escribe Seus");
        igual("", Logica.despuesDeZeus("Zeus"), "solo el nombre: Zeus espera la orden");
        igual("", Logica.despuesDeZeus("ZEUS."), "con punto");
        igual(null, Logica.despuesDeZeus("hola qué tal"), "sin el nombre, nada");
        igual(null, Logica.despuesDeZeus("jesús ven acá"), "Jesús no es Zeus");
        igual(null, Logica.despuesDeZeus(null), "nada dicho");

        // Manos libres: si Zeus quedó preguntando «¿Lo anoto?», oye el sí o el no una sola vez; si no, vuelve a esperar «Zeus»
        igual(true, Logica.escucharRespuesta("c1", null), "algo pendiente sin preguntar: oye la respuesta");
        igual(false, Logica.escucharRespuesta("c1", "c1"), "ya la oyó una vez: vuelve a esperar «Zeus»");
        igual(true, Logica.escucharRespuesta("c2", "c1"), "otra cosa pendiente: la oye otra vez");
        igual(false, Logica.escucharRespuesta(null, "c1"), "nada pendiente: vuelve a esperar «Zeus»");
        igual(false, Logica.escucharRespuesta(null, null), "nada de nada: vuelve a esperar «Zeus»");
        // y qué hace el micrófono de manos libres en cada momento
        igual(Logica.MANOS_PAUSA, Logica.queHaceManos(true, false, null, null), "con la app escondida, el micrófono descansa");
        igual(Logica.MANOS_PAUSA, Logica.queHaceManos(true, false, "c1", null), "con la app escondida, ni la respuesta");
        igual(Logica.MANOS_PAUSA, Logica.queHaceManos(false, true, null, null), "mientras Zeus escucha, piensa o habla, no se oye a sí mismo");
        igual(Logica.MANOS_RESPUESTA, Logica.queHaceManos(true, true, "c1", null), "terminó de preguntar: oye el sí o el no");
        igual(Logica.MANOS_ZEUS, Logica.queHaceManos(true, true, "c1", "c1"), "ya oyó la respuesta: espera «Zeus»");
        igual(Logica.MANOS_ZEUS, Logica.queHaceManos(true, true, null, null), "en reposo y a la vista: espera «Zeus»");

        // WhatsApp Business: confirmar por voz, leer en voz alta y el respaldo de wa.me (datos inventados)
        igual(true, Logica.esSi("mandalo"), "«mandalo» confirma");
        igual(true, Logica.esSi("sí, mándalo"), "«sí, mándalo» confirma");
        igual(true, Logica.esSi("mándaselo"), "«mándaselo» confirma");
        igual(true, Logica.esSi("envíalo"), "«envíalo» confirma");
        igual(false, Logica.esSi("no lo mandes"), "«no lo mandes» no confirma");
        igual("50370000001", Logica.waNumeroDeChat("50370000001@s.whatsapp.net"), "el número sale de la clave del chat");
        igual(null, Logica.waNumeroDeChat("120363000000000000@g.us"), "un grupo no tiene número");
        igual(null, Logica.waNumeroDeChat("chat:Carlos"), "sin clave de WhatsApp, sin número");
        igual(null, Logica.waNumeroDeChat(null), "nada, nada");
        igual("https://wa.me/50370000001?text=S%C3%AD%2C%20a%20las%203", Logica.waLinkChat("50370000001@s.whatsapp.net", "Sí, a las 3"), "enlace con el mensaje ya escrito");
        igual(null, Logica.waLinkChat("120363000000000000@g.us", "Hola"), "a un grupo no se puede por enlace");
        igual("Hola ¿todo bien?", Logica.sinEmojis("Hola 👋🏽 ¿todo bien? ✂️💈"), "los emojis no se leen en voz alta");
        igual("WhatsApp de Carlos: ¿Hay espacio a las 3?", Logica.waVoz("Carlos", "Carlos", "¿Hay espacio a las 3? 💈", false), "un mensaje de un chat");
        igual("WhatsApp en Familia, de Ana: Hola", Logica.waVoz("Familia", "Ana", "Hola 👋", true), "un mensaje de un grupo");
        igual("WhatsApp de Carlos: Mensaje de voz (0:12)", Logica.waVoz("Carlos", "Carlos", "🎤 Mensaje de voz (0:12)", false), "un audio se anuncia");
        String largo = Logica.waVoz("Carlos", "Carlos", "palabra ".repeat(80), false);
        igual(true, largo.endsWith("…") && largo.length() <= 240, "un mensaje largo se corta");
        java.util.List<String> frases = new java.util.ArrayList<>(java.util.Arrays.asList("WhatsApp de Ana: Hola", "WhatsApp de Beto: ¿Abren?", "WhatsApp de Carla: Gracias!"));
        igual("WhatsApp de Ana: Hola. WhatsApp de Beto: ¿Abren? WhatsApp de Carla: Gracias!", Logica.waAnuncio(frases), "hasta tres se leen todos");
        frases.add("WhatsApp de Dani: Hola"); frases.add("WhatsApp de Eva: Hola");
        igual("WhatsApp de Ana: Hola. WhatsApp de Beto: ¿Abren? WhatsApp de Carla: Gracias! Y tenés 2 mensajes más.", Logica.waAnuncio(frases), "de cuatro en adelante, los demás se cuentan");
        igual("", Logica.waAnuncio(new java.util.ArrayList<>()), "sin mensajes no dice nada");
        igual(Logica.waId("c1", 123L, "hola"), Logica.waId("c1", 123L, "hola"), "el mismo mensaje tiene la misma marca");
        igual(false, Logica.waId("c1", 123L, "hola").equals(Logica.waId("c1", 124L, "hola")), "otra hora, otro mensaje");

        // Ajustes › Correos: qué ve Jose según lo que ya conectó (correos inventados)
        String sinApp = Logica.textoCorreos(false, null, false, null, false, 0, 3);
        igual(true, sinApp.contains("Client ID") && sinApp.contains("Client secret"), "sin la app de Google: dice qué pegar");
        igual(true, sinApp.contains("plata, bancos y Hacienda"), "siempre dice que lo delicado se lo deja a Jose");
        igual("App de Google lista ✓\nMeraki: meraki.prueba@gmail.com ✓ · contesta solo\nPersonal: sin conectar\nEl agente lleva $0.12 de $3 este mes.\nLo de plata, bancos, Hacienda y lo delicado siempre te lo deja a vos.",
                Logica.textoCorreos(true, "meraki.prueba@gmail.com", true, null, false, 0.12, 3), "con la app y un correo con el agente encendido");
        igual(true, Logica.textoCorreos(true, "", false, "jose.prueba@gmail.com", true, 0, 3).contains("Meraki: conectado ✓ · solo te avisa"), "conectado aunque no se sepa el correo, con el agente apagado");
        igual(true, Logica.textoCorreos(true, null, false, null, false, 3, 3).contains("llegó a su tope"), "con el tope gastado lo dice");
        igual("Meraki: Zeus contesta solo · SÍ", Logica.botonAgente("meraki", true), "interruptor del agente de Meraki");
        igual("Personal: Zeus contesta solo · NO", Logica.botonAgente("personal", false), "interruptor del agente personal");

        // Lo pendiente: cada tipo con su pregunta y su botón
        igual("¿Lo mando?", Logica.preguntaPendiente("correo"), "un correo se manda");
        igual("¿Lo mando?", Logica.preguntaPendiente("whatsapp"), "un WhatsApp se manda");
        igual("¿La aparto?", Logica.preguntaPendiente("cita"), "una cita se aparta");
        igual("¿Lo anoto?", Logica.preguntaPendiente("caja"), "lo de la Caja se anota");
        igual("¿Lo anoto?", Logica.preguntaPendiente(null), "sin tipo (app vieja del servidor), Caja");
        igual("Sí, mandalo", Logica.botonSi("correo"), "botón del correo");
        igual("Sí, apartala", Logica.botonSi("cita"), "botón de la cita");
        igual("Sí, anotalo", Logica.botonSi("caja"), "botón de la Caja");
        igual("Mandando…", Logica.textoConfirmando("correo", true), "mientras manda el correo");
        igual("Listo, no lo mando.", Logica.textoConfirmando("correo", false), "si Jose dice que no al correo");
        igual("Listo, no la aparto.", Logica.textoConfirmando("cita", false), "si Jose dice que no a la cita");
        igual("Anotando…", Logica.textoConfirmando("caja", true), "mientras anota");

        // Avisos del agente de correos en el teléfono (nombres inventados)
        List<String[]> uno = Arrays.asList(new String[][]{{"respondio", "Luis (prueba)", "Precio del corte", "Cliente pregunta el precio", "¡Hola, Luis! El corte moderno cuesta $4.00."}});
        igual("Zeus le contestó a Luis (prueba)|Precio del corte · «¡Hola, Luis! El corte moderno cuesta $4.00.»", String.join("|", Logica.avisoCorreos(uno)), "uno contestado");
        List<String[]> pregunta = Arrays.asList(new String[][]{{"pregunta", "María López", "Su préstamo", "Tiene que ver con plata: decime vos qué contestar.", ""}});
        igual("Correo para vos: María López|Su préstamo · Tiene que ver con plata: decime vos qué contestar.", String.join("|", Logica.avisoCorreos(pregunta)), "uno que decide Jose");
        List<String[]> varios = Arrays.asList(new String[][]{uno.get(0), pregunta.get(0), {"pregunta", "Beto", "Barba", "Te volvió a escribir hoy.", ""}});
        igual("Zeus atendió 3 correos|Le contestó a Luis (prueba) · Precio del corte\nTe dejó a vos: María López · Su préstamo\nTe dejó a vos: Beto · Barba", String.join("|", Logica.avisoCorreos(varios)), "varios en un solo aviso");
        igual(0, Logica.avisoCorreos(new java.util.ArrayList<>()).length, "sin nada nuevo no hay aviso");
        String respuestaLarga = "x".repeat(300);
        igual(true, Logica.avisoCorreos(Arrays.asList(new String[][]{{"respondio", "Ana", "Hola", "", respuestaLarga}}))[1].length() < 200, "la respuesta larga se corta en el aviso");

        // El cierre del día cuenta lo que hizo el agente
        igual("Hoy Zeus contestó 3 correos solo y te dejó 2 a vos.", Logica.correosDelDia(3, 2), "contestó y dejó");
        igual("Hoy Zeus contestó 1 correo solo.", Logica.correosDelDia(1, 0), "solo contestó uno");
        igual("Hoy Zeus te dejó 1 correo a vos.", Logica.correosDelDia(0, 1), "solo dejó uno");
        igual("", Logica.correosDelDia(0, 0), "sin correos no dice nada");
        igual(sv("2026-12-11T00:00:00"), Logica.inicioDiaSV(sv("2026-12-11T17:45:10")), "el día de El Salvador empieza a medianoche de allá");
        igual(sv("2026-12-10T00:00:00"), Logica.inicioDiaSV(sv("2026-12-10T23:59:59")), "a las 11:59 p. m. todavía es el mismo día");

        // La llamada con Zeus: lo que decís en pedazos se junta sin repetirse
        igual("hola", Logica.unirDichos("", "hola"), "primer pedazo");
        igual("hola cómo estás", Logica.unirDichos("hola", "cómo estás"), "dos pedazos");
        igual("hola cómo estás", Logica.unirDichos("hola", "hola cómo estás"), "el dictado a veces repite lo de antes");
        igual("hola cómo estás", Logica.unirDichos("hola cómo estás", "cómo estás"), "o repite el final");
        igual("hola", Logica.unirDichos("hola", "   "), "un pedazo vacío no cambia nada");
        igual("hola", Logica.unirDichos(null, " hola "), "sin nada antes");
        // colgar con la voz, sin confundirse con lo que Jose platica
        for (String si : new String[]{"Colgá", "cuelga", "adiós", "Adiós, Zeus", "chao zeus", "Terminá la llamada", "fin de la llamada", "hasta luego Zeus", "eso es todo, Zeus", "colgar llamada"})
            igual(true, Logica.esColgar(si), "cuelga con: " + si);
        for (String no : new String[]{"adiós a los precios viejos", "decile adiós a Carlos", "¿cuánto llevo?", "colgá el cuadro nuevo", "", null})
            igual(false, Logica.esColgar(no), "no cuelga con: " + no);
        // si no decís nada un buen rato: primero pregunta si seguís ahí y después cuelga
        igual(Logica.LLAMADA_SEGUIR, Logica.silencio(1), "un silencio corto: sigue escuchando");
        igual(Logica.LLAMADA_SEGUIR, Logica.silencio(7), "todavía espera");
        igual(Logica.LLAMADA_PREGUNTAR, Logica.silencio(8), "como un minuto callado: pregunta si seguís ahí");
        igual(Logica.LLAMADA_SEGUIR, Logica.silencio(9), "después de preguntar, espera otro rato");
        igual(Logica.LLAMADA_COLGAR, Logica.silencio(12), "sin respuesta, cuelga para no gastar batería");
        igual("Te escucho…", Logica.textoLlamada(1), "escuchando");
        igual("Pensando…", Logica.textoLlamada(2), "pensando");
        igual("Hablando… (tocá el núcleo para interrumpirlo)", Logica.textoLlamada(3), "hablando");
        igual("A sus órdenes, señor.", Logica.saludoLlamada("formal"), "saludo formal");
        igual(true, Logica.saludoLlamada("jarvis").length() > 0 && Logica.saludoLlamada("amigo").length() > 0 && Logica.saludoLlamada("raro").length() > 0, "siempre saluda");
        igual("Hasta luego, señor.", Logica.despedidaLlamada("formal"), "despedida formal");
        igual("¡Va, Jose! Aquí estoy cuando me necesités.", Logica.despedidaLlamada("amigo"), "despedida de amigo");
        igual("Cuando me necesités, aquí estoy, Jose.", Logica.despedidaLlamada("raro"), "despedida JARVIS por defecto");
        igual("00:00", Logica.duracionLlamada(0), "la llamada recién empieza");
        igual("00:59", Logica.duracionLlamada(59_999), "los segundos no se redondean para arriba");
        igual("12:05", Logica.duracionLlamada(725_000), "minutos y segundos");
        igual("1:02:03", Logica.duracionLlamada(3_723_000), "con horas");
        igual("00:00", Logica.duracionLlamada(-5_000), "un reloj atrasado no da tiempo negativo");

        // Ajustes: cerebro, personalidad, tope y voz
        igual("rapido", Logica.cerebroValido(null), "sin cerebro escogido, el rápido");
        igual("rapido", Logica.cerebroValido("raro"), "un cerebro raro cae en el rápido");
        igual("maximo", Logica.cerebroValido("maximo"), "el máximo se respeta");
        igual(3, Logica.CEREBROS.length, "tres cerebros");
        igual("Máximo", Logica.nombreCerebro("maximo"), "nombre del máximo");
        igual(true, Logica.detalleCerebro("maximo").contains("4 veces"), "el máximo dice cuánto más gasta");
        igual(true, Logica.detalleCerebro("potente").contains("doble"), "el potente dice que gasta el doble");
        igual("jarvis", Logica.personalidadValida(null), "sin personalidad escogida: JARVIS salvadoreño");
        igual("formal", Logica.personalidadValida("formal"), "la formal se respeta");
        igual("jarvis", Logica.personalidadValida("raro"), "una rara cae en JARVIS salvadoreño");
        igual("JARVIS formal", Logica.nombrePersonalidad("formal"), "nombre de la formal");
        igual("Como ahora", Logica.nombrePersonalidad("amigo"), "nombre de la de siempre");
        igual(5, Logica.TOPES.length, "cinco topes para escoger");
        igual(30, Logica.TOPES[Logica.TOPES.length - 1], "el más alto es $30");
        igual("Tope del mes: $30 · llevás $1.25", Logica.textoTope(30, 1.25), "texto del tope");
        igual("es-US · voz D · sin internet", Logica.nombreVoz("es-us-x-esd-local"), "voz de Google sin internet");
        igual("es-MX · voz A · con internet", Logica.nombreVoz("es-mx-x-esa-network"), "voz de Google con internet");
        igual("SMTl05", Logica.nombreVoz("SMTl05"), "una voz con otro nombre se deja como viene");
        igual(true, Logica.habilidades().contains("Caja") && Logica.habilidades().contains("correo") && Logica.habilidades().contains("WhatsApp"), "la lista de lo que sabe hacer");

        // Estilos de Zeus: se escogen fácil y un nombre raro cae en el HUD holográfico
        igual("hud", Estilo.porId(null).id, "sin nada guardado, HUD holográfico");
        igual("hud", Estilo.porId("raro").id, "un nombre raro vuelve al HUD");
        igual("cabina", Estilo.porId("cabina").id, "Cabina de nave");
        igual("holo", Estilo.porId("holo").id, "Holograma 3D");
        igual("vidrio", Estilo.porId("vidrio").id, "el vidrio de antes sigue");
        igual(4, Estilo.TODOS.length, "cuatro estilos para escoger");
        java.util.Set<String> eids = new java.util.HashSet<>();
        for (Estilo e : Estilo.TODOS) eids.add(e.id);
        igual(Estilo.TODOS.length, eids.size(), "cada estilo tiene su propio nombre");
        igual(true, Estilo.porId("holo").inclina && !Estilo.porId("hud").inclina && !Estilo.porId("cabina").inclina, "solo el holograma se inclina");
        igual(true, Estilo.porId("hud").arranque && Estilo.porId("holo").arranque && !Estilo.porId("cabina").arranque && !Estilo.porId("vidrio").arranque, "el arranque «INICIANDO ZEUS» es del HUD y el holograma");

        // La oficina: cada escritorio con lo que Zeus ya tiene guardado
        String[][] of = Logica.escritorios(2, "15:00", 1, "17:30", 11, 0, 4, 0, true, true, 3, 1, true, 0);
        igual(8, of.length, "ocho escritorios");
        igual("Citas|trabaja|2 hoy · próxima 15:00", String.join("|", of[0]), "citas que faltan: trabajando");
        igual("Recordatorios|trabaja|1 pendiente · 17:30", String.join("|", of[1]), "un recordatorio");
        igual("Por volver|espera|11 con mensaje listo", String.join("|", of[2]), "clientes por volver: te esperan");
        igual("Cumpleaños|libre|Nadie cumple hoy", String.join("|", of[3]), "sin cumpleaños: silla vacía");
        igual("Inventario|espera|4 se están acabando", String.join("|", of[4]), "inventario bajo: te espera");
        igual("Tarjeta Meraki|libre|Nadie con premio", String.join("|", of[5]), "sin premios");
        igual("Correos|espera|1 te lo dejó hoy", String.join("|", of[6]), "el agente le dejó uno a Jose: te espera");
        igual("WhatsApp|trabaja|Escuchando", String.join("|", of[7]), "WhatsApp con acceso y sin mensajes");
        igual("3 te esperan · 3 trabajando", Logica.resumenOficina(of), "la línea de arriba de la oficina");
        String[][] of2 = Logica.escritorios(1, "", 0, "", 0, 1, 0, 2, false, false, 0, 0, false, 5);
        igual("listo|Ya pasó la de hoy", of2[0][1] + "|" + of2[0][2], "la única cita ya pasó: listo");
        igual("libre|Nada pendiente", of2[1][1] + "|" + of2[1][2], "sin recordatorios");
        igual("listo|Nadie atrasado", of2[2][1] + "|" + of2[2][2], "nadie por volver: listo");
        igual("espera|1 saludo listo", of2[3][1] + "|" + of2[3][2], "un cumpleaños");
        igual("espera|2 premios por avisar", of2[5][1] + "|" + of2[5][2], "premios de la Tarjeta");
        igual("libre|Agente apagado", of2[6][1] + "|" + of2[6][2], "agente de correos apagado");
        igual("libre|Sin acceso", of2[7][1] + "|" + of2[7][2], "sin acceso a WhatsApp no se cuentan mensajes");
        igual("trabaja|Vigilando la bandeja", Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, true, false, 0, 0, true, 2)[6][1] + "|" + Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, true, false, 0, 0, true, 2)[6][2], "agente encendido, todavía sin contar");
        igual("listo|Contestó 2 hoy", Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, true, true, 2, 0, true, 2)[6][1] + "|" + Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, true, true, 2, 0, true, 2)[6][2], "el agente contestó solo");
        igual("2 mensajes en 12 h", Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, true, true, 0, 0, true, 2)[7][2], "WhatsApp con mensajes");
        igual("Nadie te espera · 0 trabajando", Logica.resumenOficina(Logica.escritorios(0, "", 0, "", 0, 0, 0, 0, false, false, 0, 0, false, 0)), "oficina tranquila");

        // Los escritorios de la plata y de Zeus mismo
        String[][] cj = Logica.escritoriosCaja(true, 12, 800, 300, 10, 18.5, 4, true, false, "5:00 p. m.", false, true);
        igual("Te deben|espera|$12.00 por cobrar", String.join("|", cj[0]), "le deben: te espera");
        igual("Meta del mes|trabaja|38 % · faltan $50.00/día", String.join("|", cj[1]), "meta en camino");
        igual("Caja de hoy|trabaja|$18.50 en 4 cobros", String.join("|", cj[2]), "caja de hoy con cobros");
        igual("Resumen y cierre|trabaja|Falta el cierre, 5:00 p. m.", String.join("|", cj[3]), "llegó el resumen, falta el cierre");
        igual("Posts del día|espera|Tocá y te propone uno", String.join("|", cj[4]), "post del día sin pedir");
        igual("La burbuja|trabaja|Mirando tu pantalla", String.join("|", cj[5]), "burbuja encendida");
        String[][] cj2 = Logica.escritoriosCaja(true, 0, 800, 812.5, 0, 0, 0, true, true, "", true, false);
        igual("listo|Nadie te debe", cj2[0][1] + "|" + cj2[0][2], "nadie debe");
        igual("listo|¡Meta cumplida!", cj2[1][1] + "|" + cj2[1][2], "meta cumplida");
        igual("libre|Sin cobros todavía", cj2[2][1] + "|" + cj2[2][2], "sin cobros");
        igual("listo|Los dos llegaron", cj2[3][1] + "|" + cj2[3][2], "resumen y cierre listos");
        igual("listo|Ya te propuso uno", cj2[4][1] + "|" + cj2[4][2], "post ya pedido hoy");
        igual("libre|Apagada", cj2[5][1] + "|" + cj2[5][2], "burbuja apagada");
        igual("libre|Sin datos todavía", Logica.escritoriosCaja(false, 5, 800, 0, 10, 0, 0, false, false, "", false, false)[0][1] + "|" + Logica.escritoriosCaja(false, 5, 800, 0, 10, 0, 0, false, false, "", false, false)[0][2], "sin agenda no se inventa nada");
        igual("libre|Resumen pendiente", cj2.length == 6 ? Logica.escritoriosCaja(false, 0, 800, 0, 0, 0, 0, false, false, "", false, false)[3][1] + "|" + Logica.escritoriosCaja(false, 0, 800, 0, 0, 0, 0, false, false, "", false, false)[3][2] : "", "sin resumen");
        igual(14, Logica.juntar(of, cj).length, "catorce escritorios en total");
        igual("Te deben", Logica.juntar(of, cj)[8][0], "los de la plata van después");

        // Departamentos: Programadores y Marketing web (GitHub) y Legal (correos de trámites)
        long t0 = sv("2026-12-14T10:00:00");
        igual("App Zeus|listo|#12 lista · hace 3 d", String.join("|", Logica.escritorioGitHub("App Zeus", true, "completed", "success", 12, t0 - 3 * Logica.DIA, t0)), "compilación lista");
        igual("Meraki CRM|trabaja|Trabajando #40", String.join("|", Logica.escritorioGitHub("Meraki CRM", true, "in_progress", "", 40, t0, t0)), "compilando");
        igual("Fábula|espera|Falló #7 · hace 2 h", String.join("|", Logica.escritorioGitHub("Fábula", true, "completed", "failure", 7, t0 - 2 * Logica.HORA, t0)), "falló: te espera");
        igual("Panel|libre|Sin movimiento reciente", String.join("|", Logica.escritorioGitHub("Panel", false, "", "", 0, 0, t0)), "sin corridas recientes");
        igual("libre", Logica.escritorioGitHub("X", true, "completed", "cancelled", 3, t0, t0)[1], "cancelada");
        igual("recién", Logica.haceTxt(t0, t0), "recién");
        igual("hace 45 min", Logica.haceTxt(t0 - 45 * Logica.MIN, t0), "minutos");
        igual(10, Logica.PROGRAMADORES.length, "diez programadores");
        igual(3, Logica.MARKETING_WEB.length, "tres de marketing en la web");
        igual("hacienda", Logica.tramite("notificaciones@mh.gob.sv", "Declaración de IVA"), "correo de Hacienda");
        igual("cnr", Logica.tramite("CNR El Salvador", "Inscripción"), "correo del CNR");
        igual("bancos", Logica.tramite("Banco Cuscatlán", "Estado de cuenta"), "correo de banco");
        igual(null, Logica.tramite("Ana", "¿Tienen espacio el sábado?"), "correo de cliente no es trámite");
        String[][] lg = Logica.escritoriosLegal(true, true, 2, 0, 1);
        igual("Hacienda|espera|2 correos esta semana", String.join("|", lg[0]), "dos de Hacienda");
        igual("CNR|libre|Nada esta semana", String.join("|", lg[1]), "nada del CNR");
        igual("Bancos|espera|1 correo esta semana", String.join("|", lg[2]), "uno de banco");
        igual("libre|Agente de correos apagado", Logica.escritoriosLegal(false, true, 5, 5, 5)[0][1] + "|" + Logica.escritoriosLegal(false, true, 5, 5, 5)[0][2], "sin agente no se cuenta");
        igual("Inventario", Logica.porNombre(of, "Inventario")[0], "buscar escritorio por nombre");
        igual(null, Logica.porNombre(of, "Nada"), "escritorio que no existe");

        System.out.println("✓ " + pasan + " pruebas pasaron");
    }
}
