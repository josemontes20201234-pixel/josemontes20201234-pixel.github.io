package com.josemontes.piloto;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** La venta de práctica: los dos artículos de prueba, el total y lo que dice el recibo (sin Android, para probarlo en la compu). */
final class Recibo {
    private Recibo() {}

    static final String[] NOMBRES = {"Estilo Meraki", "Gaseosa"};
    static final int[] CENTAVOS = {400, 70};

    static int total(boolean[] escogidos) {
        int t = 0;
        for (int i = 0; i < CENTAVOS.length; i++) if (escogidos[i]) t += CENTAVOS[i];
        return t;
    }

    static String plata(int centavos) {
        return String.format(Locale.US, "$%d.%02d", centavos / 100, centavos % 100);
    }

    static String boton(int centavos) { return "Guardar PDF · " + plata(centavos); }

    static boolean algoEscogido(boolean[] escogidos) {
        for (boolean e : escogidos) if (e) return true;
        return false;
    }

    /** Las líneas del recibo («1 × Gaseosa») y sus precios, en el mismo orden. */
    static String[] lineas(boolean[] escogidos) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < NOMBRES.length; i++) if (escogidos[i]) l.add("1 × " + NOMBRES[i]);
        return l.toArray(new String[0]);
    }

    static String[] precios(boolean[] escogidos) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < CENTAVOS.length; i++) if (escogidos[i]) l.add(plata(CENTAVOS[i]));
        return l.toArray(new String[0]);
    }

    static String archivo(long ahora) { return "Meraki-prueba-" + ahora + ".pdf"; }

    /** El texto de cada casilla en el estilo «Clásico» (como la primera versión). */
    static String casilla(int i) { return NOMBRES[i] + "   ·   " + plata(CENTAVOS[i]); }

    /** Lo que lee TalkBack en cada cuadrito del bento. */
    static String descripcion(int i, boolean escogido) {
        return NOMBRES[i] + ", " + plata(CENTAVOS[i]) + ", " + (escogido ? "escogido" : "sin escoger");
    }
}
