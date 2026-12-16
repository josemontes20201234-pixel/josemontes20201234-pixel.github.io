package com.josemontes.mateo;

/** Pruebas de las reglas del modo «manejar el teléfono» (sin Android). Correr:
 *  javac -d /tmp/z mateo/app/src/main/java/com/josemontes/mateo/ReglasControl.java mateo/pruebas/ControlPrueba.java && java -cp /tmp/z com.josemontes.mateo.ControlPrueba */
public class ControlPrueba {
    static int pasan = 0;
    static void igual(Object esperado, Object real, String que) {
        if (esperado == null ? real != null : !esperado.equals(real)) { System.out.println("✗ " + que + ": esperaba " + esperado + " y salió " + real); System.exit(1); }
        pasan++;
    }

    public static void main(String[] a) {
        // apps que nunca se tocan
        igual(true, ReglasControl.appBloqueada("com.android.settings", "Settings"), "Ajustes del teléfono");
        igual(true, ReglasControl.appBloqueada("com.samsung.android.spay", "Samsung Wallet"), "Samsung Wallet");
        igual(true, ReglasControl.appBloqueada("sv.com.bancocuscatlan.app", "Banco Cuscatlán"), "banco por paquete y nombre");
        igual(true, ReglasControl.appBloqueada("com.algo.desconocido", "CUSCA Acepta"), "cobros con tarjeta de Jose");
        igual(true, ReglasControl.appBloqueada("com.agricola.movil", "Agrícola"), "Banco Agrícola");
        igual(true, ReglasControl.appBloqueada("com.binance.dev", "Binance"), "Binance");
        igual(true, ReglasControl.appBloqueada("com.x", "Chivo Wallet"), "Chivo");
        igual(true, ReglasControl.appBloqueada("com.google.android.apps.authenticator2", "Authenticator"), "autenticador");
        igual(true, ReglasControl.appBloqueada("com.nextdns.app", "NextDNS"), "el filtro de contenido");
        igual(true, ReglasControl.appBloqueada("com.josemontes.escudo", "Meraki Escudo"), "Meraki Escudo");
        igual(true, ReglasControl.appBloqueada("com.josemontes.mateo", "Zeus"), "Zeus no se maneja a sí mismo");
        igual(true, ReglasControl.appBloqueada("com.google.android.packageinstaller", "Package installer"), "instalador");
        igual(true, ReglasControl.appBloqueada("com.mibancoapp.sv", "Mi App"), "banco pegado en el paquete");
        igual(false, ReglasControl.appBloqueada("com.whatsapp.w4b", "WhatsApp Business"), "WhatsApp sí");
        igual(false, ReglasControl.appBloqueada("com.spotify.music", "Spotify"), "Spotify sí (no confundir con «pay»)");
        igual(false, ReglasControl.appBloqueada("com.android.vending", "Play Store"), "Play Store sí (instalar pide PIN)");
        igual(false, ReglasControl.appBloqueada("com.google.android.youtube", "YouTube"), "YouTube sí");
        igual(false, ReglasControl.appBloqueada("com.instagram.android", "Instagram"), "Instagram sí");
        igual(false, ReglasControl.appBloqueada(null, null), "sin datos no truena");

        // enviar, publicar, llamar: le pregunta a Jose
        igual(true, ReglasControl.esEnviar("", "com.whatsapp.w4b:id/send"), "botón enviar de WhatsApp por id");
        igual(true, ReglasControl.esEnviar("Enviar", null), "Enviar");
        igual(true, ReglasControl.esEnviar("Send", null), "Send");
        igual(true, ReglasControl.esEnviar("Compartir", null), "Compartir");
        igual(true, ReglasControl.esEnviar("Publicar", null), "Publicar");
        igual(true, ReglasControl.esEnviar("Llamar", null), "Llamar");
        igual(true, ReglasControl.esEnviar("Video call", null), "Videollamada");
        igual(false, ReglasControl.esEnviar("Buscar", "com.whatsapp:id/menuitem_search"), "Buscar no");
        igual(false, ReglasControl.esEnviar("Chats", null), "Chats no");
        igual(false, ReglasControl.esEnviar("Sending tips", "x:id/tips"), "una palabra parecida no");

        // delicado: PIN
        igual(true, ReglasControl.esDelicado("Eliminar", null), "Eliminar");
        igual(true, ReglasControl.esDelicado("Eliminar para todos", null), "Eliminar para todos");
        igual(true, ReglasControl.esDelicado("Delete chat", null), "Delete chat");
        igual(true, ReglasControl.esDelicado("Instalar", null), "Instalar");
        igual(true, ReglasControl.esDelicado("Comprar ahora", null), "Comprar");
        igual(true, ReglasControl.esDelicado("Cerrar sesión", null), "Cerrar sesión");
        igual(true, ReglasControl.esDelicado("Acepto", null), "Acepto");
        igual(true, ReglasControl.esDelicado("", "com.x:id/btn_delete"), "borrar por id");
        igual(false, ReglasControl.esDelicado("Buscar", null), "Buscar no");
        igual(false, ReglasControl.esDelicado("Reproducir", null), "Reproducir no");
        igual(false, ReglasControl.esDelicado("Spotify", null), "Spotify no");

        // campos secretos
        igual(true, ReglasControl.campoSecreto(true, "Nombre", null), "campo de contraseña");
        igual(true, ReglasControl.campoSecreto(false, "Código de verificación", null), "código");
        igual(true, ReglasControl.campoSecreto(false, "Ingresá tu PIN", null), "PIN");
        igual(true, ReglasControl.campoSecreto(false, "", "com.x:id/otp_input"), "otp por id");
        igual(false, ReglasControl.campoSecreto(false, "Mensaje", "com.whatsapp:id/entry"), "mensaje de WhatsApp sí");
        igual(false, ReglasControl.campoSecreto(false, "Buscar", null), "buscar sí");
        igual(true, ReglasControl.pareceCodigo("483 921"), "seis cifras = código");
        igual(false, ReglasControl.pareceCodigo("Hola, a las 3"), "texto normal");

        // órdenes sin cerebro
        igual("abrir:whatsapp", ReglasControl.ordenLocal("Abrí WhatsApp"), "abrí WhatsApp");
        igual("abrir:spotify", ReglasControl.ordenLocal("Zeus, abrí la app de Spotify"), "con Zeus y la app de");
        igual("abrir:whatsapp business", ReglasControl.ordenLocal("abre whatsapp business"), "dos palabras");
        igual(null, ReglasControl.ordenLocal("abrí WhatsApp y escribile a Pedro que ya voy"), "varios pasos: lo piensa Zeus");
        igual(null, ReglasControl.ordenLocal("abrí YouTube para buscar cortes"), "con para: lo piensa Zeus");
        igual("atras", ReglasControl.ordenLocal("regresá"), "regresá");
        igual("inicio", ReglasControl.ordenLocal("andá al inicio"), "inicio");
        igual("notificaciones", ReglasControl.ordenLocal("abrí las notificaciones"), "notificaciones");
        igual(null, ReglasControl.ordenLocal("¿cuánto vendí hoy?"), "pregunta normal");
        igual(null, ReglasControl.ordenLocal(""), "vacío");

        // ¿la burbuja oye una orden o una pregunta?
        igual(true, ReglasControl.pareceOrden("Abrí Spotify y poné reggaetón"), "orden");
        igual(true, ReglasControl.pareceOrden("mandale a Pedro que ya voy"), "mandale");
        igual(true, ReglasControl.pareceOrden("Zeus, buscame cortes fade en YouTube"), "buscame");
        igual(false, ReglasControl.pareceOrden("¿qué dice este mensaje?"), "pregunta sobre la pantalla");
        igual(false, ReglasControl.pareceOrden("explicame esto"), "explicame");

        // encontrar la app
        String[] apps = {"WhatsApp", "WhatsApp Business", "YouTube", "YouTube Music", "Spotify", "Instagram", "Facebook", "Camera", "Chrome", "Maps"};
        igual(0, ReglasControl.mejorApp("whatsapp", apps), "WhatsApp exacto");
        igual(1, ReglasControl.mejorApp("whatsapp business", apps), "WhatsApp Business");
        igual(0, ReglasControl.mejorApp("wasap", apps), "apodo wasap");
        igual(2, ReglasControl.mejorApp("youtube", apps), "YouTube y no YouTube Music");
        igual(3, ReglasControl.mejorApp("youtube music", apps), "YouTube Music");
        igual(5, ReglasControl.mejorApp("insta", apps), "insta");
        igual(7, ReglasControl.mejorApp("cámara", apps), "cámara en inglés");
        igual(9, ReglasControl.mejorApp("mapas", apps), "mapas");
        igual(-1, ReglasControl.mejorApp("netflix", apps), "no está");

        // PIN
        igual(true, ReglasControl.pinValido("2580"), "PIN de 4");
        igual(false, ReglasControl.pinValido("12a4"), "PIN con letra");
        igual(false, ReglasControl.pinValido("123"), "PIN corto");
        String h1 = ReglasControl.huellaPin("sal", "2580");
        igual(64, h1.length(), "huella de 64");
        igual(h1, ReglasControl.huellaPin("sal", "2580"), "misma huella");
        igual(false, h1.equals(ReglasControl.huellaPin("otra", "2580")), "otra sal, otra huella");

        // descripción de la pantalla
        igual("[3] botón «Buscar» (tocable) · arriba", ReglasControl.linea(3, "botón", "Buscar", null, true, false, false, false, "arriba"), "línea de botón");
        igual("[5] campo «Mensaje» = «Hola» (escribible) · abajo", ReglasControl.linea(5, "campo", "Mensaje", "Hola", true, true, false, false, "abajo"), "línea de campo");
        igual("arriba", ReglasControl.zona(100, 2000), "zona arriba");
        igual("abajo", ReglasControl.zona(1900, 2000), "zona abajo");
        igual("¿Le doy a «enviar» en WhatsApp Business?\n«Ya voy»", ReglasControl.preguntaEnviar("Enviar", "WhatsApp Business", "Ya voy"), "pregunta antes de mandar");

        System.out.println("✓ " + pasan + " pruebas del control pasaron");
    }
}
