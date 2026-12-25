package com.josemontes.bitacora;

import java.util.List;
import java.util.Locale;

/** El subtítulo gratis: describe lo que se ve con los precios del mercado, calculado en el teléfono.
 *  No da órdenes: dice tendencia, si está cerca del piso o del techo, cómo cerró la última vela y qué tan estirado está.
 *  Java puro para probarlo en la compu. */
public final class Subtitulo {
    private Subtitulo() { }

    public static String linea(String nombre, String tf, List<Indicadores.Vela> v, Indicadores.Senal s) {
        if (v == null || v.size() < 3 || s == null) return nombre + ": todavía no hay suficientes velas.";
        Indicadores.Vela cerrada = v.get(v.size() - 2); // la última vela ya cerrada (la de ahorita sigue moviéndose)
        double cambio = (cerrada.c - cerrada.o) / cerrada.o * 100;
        StringBuilder b = new StringBuilder();
        b.append(nombre).append(' ').append(tf).append(" · ").append(Indicadores.num(s.precio)).append(" · tendencia ").append(s.tendencia);
        b.append(". La última vela de ").append(tf).append(" cerró ").append(Math.abs(cambio) < 0.02 ? "casi plana" : cambio > 0 ? "verde" : "roja")
         .append(String.format(Locale.US, " (%+.2f %%)", cambio)).append(". ");
        double atr = s.atr > 0 ? s.atr : Math.abs(s.precio) * 0.002;
        boolean hayTecho = !Double.isNaN(s.resistencia), hayPiso = !Double.isNaN(s.soporte);
        if (hayTecho && s.resistencia - s.precio <= atr * 0.5) b.append("Pegado al techo de ").append(Indicadores.num(s.resistencia)).append(": ahí suele frenar.");
        else if (hayPiso && s.precio - s.soporte <= atr * 0.5) b.append("Pegado al piso de ").append(Indicadores.num(s.soporte)).append(": si lo rompe, puede bajar más.");
        else {
            if (hayPiso) b.append("Piso ").append(Indicadores.num(s.soporte));
            if (hayPiso && hayTecho) b.append(" · ");
            if (hayTecho) b.append("techo ").append(Indicadores.num(s.resistencia));
            if (hayPiso || hayTecho) b.append('.');
        }
        if (s.rsi >= 70) b.append(String.format(Locale.US, " RSI %.0f: muy estirado para arriba.", s.rsi));
        else if (s.rsi <= 30) b.append(String.format(Locale.US, " RSI %.0f: muy estirado para abajo.", s.rsi));
        return b.toString().replace("  ", " ").trim();
    }
}
