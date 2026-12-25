package com.josemontes.bitacora;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Lo que la burbuja trae de internet. Todo pasa por Reglas: con Binance solo se lee (GET),
 *  así que desde aquí no se puede comprar, vender ni retirar nada. */
final class Datos {
    private Datos() { }

    static final String ORO = "XAU/USD";

    /** Velas del par y temporalidad (5m, 15m, 1h, 4h, 1d). Cripto: Binance, gratis y sin clave.
     *  Oro: Twelve Data con tu clave si la tenés; si no, PAXG/USDT de Binance, que sigue el precio del oro. */
    static List<Indicadores.Vela> velas(String par, String tf, String twelve) throws Exception {
        boolean deTwelve = par.contains("/") || par.matches("[A-Z]{1,5}");
        if (deTwelve && !ORO.equals(par) && (twelve == null || twelve.isEmpty()))
            throw new Exception("para " + par + " falta tu clave gratis de Twelve Data (ponela en Bitácora › Ajustes › Tu equipo de IA)");
        if (deTwelve && twelve != null && !twelve.isEmpty()) {
            String iv = tf.equals("1d") ? "1day" : tf.endsWith("m") ? tf.replace("m", "min") : tf;
            String u = "https://api.twelvedata.com/time_series?symbol=" + URLEncoder.encode(par, "UTF-8") + "&interval=" + iv + "&outputsize=300&apikey=" + URLEncoder.encode(twelve, "UTF-8");
            JSONObject j = new JSONObject(pedir("GET", u, null, null));
            if (!j.has("values")) throw new Exception("Twelve Data: " + j.optString("message", "no respondió"));
            JSONArray a = j.getJSONArray("values");
            List<Indicadores.Vela> v = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                v.add(new Indicadores.Vela(i, x.getDouble("open"), x.getDouble("high"), x.getDouble("low"), x.getDouble("close"), x.optDouble("volume", 0)));
            }
            Collections.reverse(v); // Twelve Data manda la más nueva primero
            return v;
        }
        String simbolo = ORO.equals(par) ? "PAXGUSDT" : par;
        String u = "https://data-api.binance.vision/api/v3/klines?symbol=" + URLEncoder.encode(simbolo, "UTF-8") + "&interval=" + tf + "&limit=300";
        String t = pedir("GET", u, null, null);
        if (t.trim().startsWith("{")) {
            // no está en Spot: pruebo en Futuros (ej. XIAOMIUSDT Perp), también público y solo lectura
            String f = "https://fapi.binance.com/fapi/v1/klines?symbol=" + URLEncoder.encode(simbolo, "UTF-8") + "&interval=" + tf + "&limit=300";
            String tf2 = pedir("GET", f, null, null);
            if (tf2.trim().startsWith("{")) throw new Exception("Binance no tiene el par " + simbolo + " ni en Spot ni en Futuros");
            t = tf2;
        }
        JSONArray a = new JSONArray(t);
        List<Indicadores.Vela> v = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONArray x = a.getJSONArray(i);
            v.add(new Indicadores.Vela(x.getLong(0), x.getDouble(1), x.getDouble(2), x.getDouble(3), x.getDouble(4), x.getDouble(5)));
        }
        return v;
    }

    // ---------- Claude ----------

    static final String ECONOMICO = "claude-haiku-5-5", FUERTE = "claude-opus-5-5";

    /** Precio por millón de tokens (entrada, salida) en dólares, tarifa de Anthropic de diciembre 2026. */
    static double[] tarifa(String modelo) {
        if (modelo.startsWith("claude-haiku-5")) return new double[]{0.10, 0.50};
        if (modelo.startsWith("claude-sonnet-5")) return new double[]{2, 10};
        return new double[]{4, 20};
    }

    static final class Opinion {
        JSONObject r; double costo; String modelo; String error;
    }

    private static final String SISTEMA =
        "Sos el analista técnico de Bitácora Trader y le hablás a Jose, de El Salvador, de vos y en español sencillo. " +
        "Te llega una captura de la pantalla de su teléfono mientras mira una gráfica (Binance, Capital.com o TradingView). " +
        "Leela como un trader en TradingView: tendencia (máximos y mínimos, medias móviles si se ven), soportes y resistencias, " +
        "RSI, MACD y volumen si aparecen, y patrones de velas claros. " +
        "Sé conservador: si no hay una entrada clara con relación riesgo/beneficio de al menos 1:1.5, el veredicto es esperar, y eso es una respuesta normal. " +
        "No des órdenes como «comprá ya» o «vendé ya»: describí lo que se ve, en se_cae_si decí qué haría que la idea deje de servir, y nombrá el riesgo en las razones. No calcules tamaño ni dinero: eso lo hace la app. " +
        "No prometás ganancias ni digas que algo es seguro. En Binance Spot no se puede vender en corto; en Futuros y en Capital.com sí. " +
        "confianza va de 1 (muy dudosa) a 5 (muy clara). precio: el último precio que se ve en la pantalla. par: el símbolo tal como se ve en la pantalla (ej. BTCUSDT, XAUUSD, EURUSD, AAPL). Los niveles van como números de la gráfica o \"—\" si no aplica. " +
        "Si la pantalla no muestra una gráfica de precios, poné se_ve_grafica en false, veredicto esperar y explicá en resumen qué se ve. " +
        "razones: de 2 a 5 frases cortas. resumen: una o dos frases que Jose entienda de un vistazo.";

    private static JSONObject esquema() throws Exception {
        String[] textos = {"par", "temporalidad", "precio", "tendencia", "soporte", "resistencia", "entrada", "stop", "objetivo", "se_cae_si", "resumen"};
        JSONObject p = new JSONObject();
        p.put("se_ve_grafica", new JSONObject().put("type", "boolean"));
        for (String t : textos) p.put(t, new JSONObject().put("type", "string"));
        p.put("veredicto", new JSONObject().put("type", "string").put("enum", new JSONArray().put("comprar").put("vender").put("esperar")));
        p.put("confianza", new JSONObject().put("type", "integer"));
        p.put("razones", new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string")));
        JSONArray req = new JSONArray().put("se_ve_grafica").put("veredicto").put("confianza").put("razones");
        for (String t : textos) req.put(t);
        return new JSONObject().put("type", "object").put("additionalProperties", false).put("properties", p).put("required", req);
    }

    static Opinion claude(String clave, String modelo, String jpegBase64, String contexto) {
        Opinion o = new Opinion(); o.modelo = modelo;
        try {
            JSONArray contenido = new JSONArray()
                .put(new JSONObject().put("type", "image").put("source", new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", jpegBase64)))
                .put(new JSONObject().put("type", "text").put("text", "Analizá esta gráfica ahorita." + (contexto == null ? "" : "\nDatos calculados de Binance (" + contexto + ").")));
            JSONObject cuerpo = new JSONObject()
                .put("model", modelo)
                .put("max_tokens", 8000)
                .put("system", SISTEMA)
                .put("output_config", new JSONObject().put("effort", "low").put("format", new JSONObject().put("type", "json_schema").put("schema", esquema())))
                .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", contenido)));
            JSONObject h = new JSONObject().put("x-api-key", clave).put("anthropic-version", "2026-10-21").put("content-type", "application/json");
            if (!modelo.startsWith("claude-haiku")) { // si el modelo fuerte se niega, Anthropic prueba con otro en la misma llamada
                cuerpo.put("fallbacks", "default");
                h.put("anthropic-beta", "server-side-fallback-2026-07-01");
            }
            JSONObject r = new JSONObject(pedir("POST", "https://api.anthropic.com/v1/messages", h, cuerpo.toString()));
            if (r.has("error")) {
                String m = r.getJSONObject("error").optString("message", "error");
                String tipo = r.getJSONObject("error").optString("type", "");
                if (tipo.contains("authentication")) m = "Tu clave de Claude no sirve. Revisala en Bitácora › Ajustes › Tu equipo de IA.";
                else if (m.toLowerCase(Locale.ROOT).contains("credit")) m = "Se acabó tu saldo de Claude. El análisis gratis sigue funcionando.";
                o.error = m; return o;
            }
            JSONObject u = r.optJSONObject("usage");
            if (u != null) {
                double[] t = tarifa(r.optString("model", modelo));
                long ent = u.optLong("input_tokens") + u.optLong("cache_creation_input_tokens") + u.optLong("cache_read_input_tokens");
                o.costo = (ent * t[0] + u.optLong("output_tokens") * t[1]) / 1_000_000.0;
            }
            String stop = r.optString("stop_reason");
            if ("refusal".equals(stop)) { o.error = "Claude no quiso analizar esta captura. Probá con la gráfica más a la vista."; return o; }
            if ("max_tokens".equals(stop)) { o.error = "Claude se quedó a medias. Probá otra vez."; return o; }
            JSONArray c = r.getJSONArray("content");
            for (int i = 0; i < c.length(); i++) {
                JSONObject b = c.getJSONObject(i);
                if ("text".equals(b.optString("type"))) { o.r = new JSONObject(b.getString("text")); return o; }
            }
            o.error = "Claude no devolvió el análisis. Probá otra vez.";
        } catch (Exception e) {
            o.error = "No se pudo hablar con Claude: " + e.getMessage();
        }
        return o;
    }

    static String pedir(String metodo, String url, JSONObject encabezados, String cuerpo) throws Exception {
        String motivo = Reglas.revisar(metodo, url);
        if (motivo != null) throw new SecurityException(motivo);
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(metodo);
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(90000);
            if (encabezados != null) for (java.util.Iterator<String> k = encabezados.keys(); k.hasNext(); ) { String n = k.next(); c.setRequestProperty(n, encabezados.getString(n)); }
            if (cuerpo != null) { c.setDoOutput(true); try (OutputStream o = c.getOutputStream()) { o.write(cuerpo.getBytes(StandardCharsets.UTF_8)); } }
            int estado = c.getResponseCode();
            InputStream in = estado >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) { byte[] buf = new byte[16384]; int n; while ((n = in.read(buf)) > 0) bo.write(buf, 0, n); in.close(); }
            String t = bo.toString("UTF-8");
            if (estado >= 400 && !t.trim().startsWith("{")) throw new Exception("error " + estado);
            return t;
        } finally { c.disconnect(); }
    }
}
