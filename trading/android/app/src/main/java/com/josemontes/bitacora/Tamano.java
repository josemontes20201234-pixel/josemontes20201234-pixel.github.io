package com.josemontes.bitacora;

import org.json.JSONObject;

import java.util.Locale;

/** Cuánto poner y cuánto perderías, con el plan que Jose guardó en Bitácora (capital, riesgo, monto por operación).
 *  Es la misma cuenta que la calculadora de la página (SMC.capitalCFD): el tamaño y los dólares salen de aquí,
 *  nunca del texto de Claude. Si el mínimo del mercado rompe el riesgo, dice que no cabe y no sube el riesgo. */
public final class Tamano {
    private Tamano() { }

    public static final class Resultado {
        public boolean cabe; public double unidades, perdida, ganancia, margen, riesgoMax; public int lev = 1;
        public String id = "", mensaje = "", unidad = "unidades";
    }

    private static final java.util.Set<String> MONEDAS = new java.util.HashSet<>(java.util.Arrays.asList(
            "USD", "EUR", "GBP", "JPY", "CHF", "AUD", "CAD", "NZD", "MXN"));
    private static final java.util.Set<String> MAYORES = new java.util.HashSet<>(java.util.Arrays.asList(
            "EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD", "USD/CAD", "NZD/USD"));

    /** Mínimo y spread que se vieron en las páginas de Capital.com (24 y 25 dic 2026). Los demás los escribe Jose en la página. */
    static double minimoConocido(String id) {
        switch (id) { case "BTC/USD": return 0.0001; case "XAU/USD": return 0.01; case "EUR/USD": return 100; case "AAPL": return 0.1; default: return 0; }
    }
    static double spreadConocido(String id) {
        switch (id) { case "BTC/USD": return 50; case "XAU/USD": return 0.5; case "EUR/USD": return 0.00007; case "AAPL": return 0.33; default: return 0; }
    }

    /** Convierte lo que se lee en la pantalla (BTCUSDT, BTC/USD, XAUUSD, GOLD, EURUSD, AAPL) al nombre de Capital.com y su clase. */
    static String[] clasificar(String par) {
        String p = par == null ? "" : par.toUpperCase(Locale.ROOT).replace("PERP", "").replaceAll("[^A-Z0-9/]", "");
        String s = p.replace("/", "");
        if (s.equals("GOLD") || s.equals("XAUUSD") || s.equals("PAXGUSDT")) return new String[]{"XAU/USD", "oro"};
        if (s.equals("SILVER") || s.equals("XAGUSD")) return new String[]{"XAG/USD", "pla"};
        if (s.length() == 6 && MONEDAS.contains(s.substring(0, 3)) && MONEDAS.contains(s.substring(3))) {
            String id = s.substring(0, 3) + "/" + s.substring(3);
            return new String[]{id, MAYORES.contains(id) ? "fx" : "fxm"};
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(?:1000)?([A-Z0-9]{2,12}?)(USDT|USDC|FDUSD|USD)$").matcher(s);
        if (m.find()) return new String[]{m.group(1) + "/USD", "cri"};
        if (s.matches("[A-Z]{1,5}")) return new String[]{s, "acc"};
        return new String[]{p, ""};
    }

    /** Lo que se escribe o se lee en la pantalla, convertido al símbolo para bajar velas:
     *  cripto → Binance (BTCUSDT); oro, plata, divisas y acciones → Twelve Data (XAU/USD, EUR/USD, AAPL). */
    public static String simboloDatos(String escrito) {
        if (escrito == null || escrito.trim().isEmpty()) return null;
        String[] c = clasificar(escrito);
        switch (c[1]) {
            case "cri": return c[0].replace("/USD", "USDT");
            case "oro": case "pla": case "fx": case "fxm": case "acc": return c[0];
            default: return null;
        }
    }

    /** Lee un número como lo escribe una gráfica: 98,450.5 · 98.450,5 · 1.0832 */
    static double numero(String t) {
        if (t == null) return Double.NaN;
        String x = t.replaceAll("[^0-9.,-]", "");
        if (x.isEmpty()) return Double.NaN;
        int pc = x.lastIndexOf(','), pp = x.lastIndexOf('.');
        if (pc >= 0 && pp >= 0) x = pc > pp ? x.replace(".", "").replace(',', '.') : x.replace(",", "");
        else if (pc >= 0) x = (x.length() - pc - 1 == 3 && x.indexOf(',') == pc) ? x.replace(",", "") : x.replace(',', '.');
        try { return Double.parseDouble(x); } catch (Exception e) { return Double.NaN; }
    }

    /** plan: los ajustes de la página (cap, risk, monto, broker, levs, capMin, capSpread). */
    public static Resultado calcular(JSONObject plan, String par, boolean largo, double entrada, double stop, double objetivo) {
        Resultado r = new Resultado();
        if (plan == null) plan = new JSONObject();
        String[] c = clasificar(par);
        r.id = c[0];
        double cap = plan.optDouble("cap", 0), riesgo = plan.optDouble("risk", 1), monto = plan.optDouble("monto", 0);
        r.riesgoMax = cap * riesgo / 100;
        if (!(cap > 0)) { r.mensaje = "Poné tu capital en Bitácora › Ajustes para calcular el tamaño."; return r; }
        if (!(entrada > 0) || !(stop > 0) || entrada == stop || (largo ? stop >= entrada : stop <= entrada)) { r.mensaje = "El stop no está del lado correcto de la entrada."; return r; }
        boolean capital = "capital".equals(plan.optString("broker"));
        String clase = c[1];
        if (clase.isEmpty()) { r.mensaje = "No reconozco el mercado «" + par + "». Calculá el tamaño en Bitácora › Operar."; return r; }
        // cuánto vale en dólares 1 unidad de precio por unidad
        double valor = 1, usdPorUnidad = entrada;
        if (clase.equals("fx") || clase.equals("fxm")) {
            String b = r.id.substring(0, 3), q = r.id.substring(4);
            if (q.equals("USD")) { valor = 1; usdPorUnidad = entrada; }
            else if (b.equals("USD")) { valor = 1 / entrada; usdPorUnidad = 1; }
            else { r.mensaje = "En " + r.id + " el tamaño depende de cuánto vale el " + q + " en dólares. Calculalo en Bitácora › Operar."; return r; }
        }
        if (clase.equals("acc")) r.unidad = "acciones";
        JSONObject levs = plan.optJSONObject("levs");
        double levDef = clase.equals("fx") ? 30 : clase.equals("fxm") || clase.equals("oro") ? 20 : clase.equals("pla") ? 10 : clase.equals("acc") ? 5 : 2;
        r.lev = capital ? (int) Math.max(1, levs == null ? levDef : levs.optDouble(clase, levDef)) : 1;
        JSONObject mins = plan.optJSONObject("capMin"), spr = plan.optJSONObject("capSpread");
        double minimo = capital ? (mins != null && mins.optDouble(r.id, 0) > 0 ? mins.optDouble(r.id) : minimoConocido(r.id)) : 0;
        double spread = capital ? (spr != null && spr.optDouble(r.id, 0) > 0 ? spr.optDouble(r.id) : spreadConocido(r.id)) : 0;
        double paso = clase.equals("cri") ? 0.0001 : clase.equals("oro") || clase.equals("pla") ? 0.01 : clase.equals("acc") ? 0.1 : clase.startsWith("fx") ? 1 : 0.0001;
        if (!capital && clase.equals("cri")) paso = 0.00001;
        double dist = Math.abs(entrada - stop) + spread;
        double u = Math.floor(r.riesgoMax / (dist * valor) / paso + 1e-9) * paso;
        boolean recorte = false;
        if (monto > 0 && u * usdPorUnidad / r.lev > monto) { u = Math.floor(monto * r.lev / usdPorUnidad / paso + 1e-9) * paso; recorte = true; }
        if (minimo > 0 && u < minimo - 1e-12) {
            r.mensaje = String.format(Locale.US, "No cabe en tu plan: el mínimo en Capital.com es %s y con eso perderías %.2f USD, más que tu %.2f. No te subo el riesgo.", Indicadores.num(minimo), minimo * dist * valor, r.riesgoMax);
            return r;
        }
        if (!(u > 0)) { r.mensaje = "No cabe en tu plan: con tu riesgo no alcanza ni para la unidad más chica."; return r; }
        int dec = Math.max(0, Math.min(8, (int) Math.round(-Math.log10(paso))));
        r.unidades = Double.parseDouble(String.format(Locale.US, "%." + dec + "f", u));
        r.perdida = r.unidades * dist * valor;
        r.ganancia = objetivo > 0 ? Math.max(0, r.unidades * (Math.abs(objetivo - entrada) - spread) * valor) : 0;
        r.margen = r.unidades * usdPorUnidad / r.lev;
        r.cabe = true;
        r.mensaje = recorte ? String.format(Locale.US, "Lo bajé para que el margen no pase de tus %.2f por operación.", monto) : "";
        return r;
    }
}
