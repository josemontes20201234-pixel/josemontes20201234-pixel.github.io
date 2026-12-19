package com.josemontes.bitacora;

/** Pruebas del candado: con Binance solo se lee. Corre en GitHub antes de compilar la app. */
public class ReglasPrueba {
    static int fallas = 0;
    static void debe(boolean c, String m) { System.out.println((c ? "ok: " : "FALLA: ") + m); if (!c) fallas++; }
    public static void main(String[] a) {
        debe(Reglas.revisar("GET", "https://api.binance.com/api/v3/account?timestamp=1&signature=x") == null, "leer la cuenta de Binance");
        debe(Reglas.revisar("GET", "https://fapi.binance.com/fapi/v1/income?x=1") == null, "leer resultados de futuros");
        debe(Reglas.revisar("POST", "https://api.binance.com/api/v3/order") != null, "bloquea crear orden en Spot");
        debe(Reglas.revisar("POST", "https://fapi.binance.com/fapi/v1/order") != null, "bloquea crear orden en Futuros");
        debe(Reglas.revisar("DELETE", "https://fapi.binance.com/fapi/v1/order") != null, "bloquea cancelar orden");
        debe(Reglas.revisar("POST", "https://api.binance.com/sapi/v1/capital/withdraw/apply") != null, "bloquea retiros");
        debe(Reglas.revisar("PUT", "https://demo-fapi.binance.com/fapi/v1/order") != null, "bloquea cambiar orden en demo");
        debe(Reglas.revisar("POST", "https://api.anthropic.com/v1/messages") == null, "permite Claude");
        debe(Reglas.revisar("GET", "https://api.twelvedata.com/time_series?symbol=EUR/USD") == null, "permite Twelve Data");
        debe(Reglas.revisar("GET", "http://api.binance.com/api/v3/time") != null, "bloquea conexiones sin https");
        debe(Reglas.revisar("GET", "https://evil.example.com/") != null, "bloquea otros sitios");
        debe(Reglas.revisar("GET", "https://api.binance.com.evil.com/") != null, "bloquea sitios que imitan a Binance");
        debe(Reglas.revisar("GET", "https://user@api.binance.com/") != null, "bloquea direcciones con usuario");
        debe(Reglas.paginaPropia("https://josemontes20201234-pixel.github.io/trading/index.html"), "reconoce la página propia");
        debe(!Reglas.paginaPropia("https://josemontes20201234-pixel.github.io/crm/"), "otra página no usa el puente");
        debe(!Reglas.paginaPropia("https://josemontes20201234-pixel.github.io.evil.com/trading/"), "página falsa no usa el puente");
        if (fallas > 0) { System.out.println(fallas + " fallas"); System.exit(1); }
        System.out.println("Todas las pruebas pasaron");
    }
}
