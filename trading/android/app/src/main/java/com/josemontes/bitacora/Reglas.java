package com.josemontes.bitacora;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Qué puede pedir la página por medio del teléfono. Con Binance solo se permite LEER (GET):
 *  comprar, vender, cancelar o retirar usan POST o DELETE, así que quedan bloqueados aquí aunque
 *  alguien cambiara la página. */
public final class Reglas {
    private Reglas() { }

    public static final String PAGINA = "https://josemontes20201234-pixel.github.io/trading/";

    private static final Set<String> BINANCE = new HashSet<>(Arrays.asList(
            "api.binance.com", "fapi.binance.com", "demo-api.binance.com", "demo-fapi.binance.com", "data-api.binance.vision"));
    private static final Set<String> OTROS = new HashSet<>(Arrays.asList("api.twelvedata.com", "api.anthropic.com"));

    /** Devuelve null si se permite, o el motivo si se bloquea. */
    public static String revisar(String metodo, String url) {
        URI u;
        try { u = new URI(url); } catch (Exception e) { return "Dirección no válida"; }
        if (!"https".equalsIgnoreCase(u.getScheme())) return "Solo conexiones seguras";
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
        if (u.getUserInfo() != null || u.getPort() != -1) return "Dirección no permitida";
        if (BINANCE.contains(host)) {
            if (!"GET".equals(metodo)) return "Con Binance esta app solo puede leer";
            return null;
        }
        if ("api.twelvedata.com".equals(host)) return "GET".equals(metodo) ? null : "Solo lectura";
        if ("api.anthropic.com".equals(host)) return ("POST".equals(metodo) || "GET".equals(metodo)) ? null : "Método no permitido";
        return "Esta app no se conecta a " + host;
    }

    /** La página de confianza: solo esa puede usar el puente. */
    public static boolean paginaPropia(String url) {
        return url != null && url.startsWith(PAGINA);
    }
}
