package com.josemontes.mateo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Habla con Leo (el worker de Meraki): /ojo/vincular, /ojo/saldo y /ojo. La clave la crea el teléfono y no sale de aquí. */
final class Red {
    static final String BASE = "https://meraki-leo.merakibarbershop.workers.dev";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mateo", Context.MODE_PRIVATE); }

    static String clave(Context c) {
        SharedPreferences p = prefs(c);
        String k = p.getString("clave", null);
        if (k == null) {
            byte[] b = new byte[24];
            new SecureRandom().nextBytes(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            k = sb.toString();
            p.edit().putString("clave", k).apply();
        }
        return k;
    }

    /** POST con JSON; devuelve la respuesta en JSON (o {"error": ...}). Llamar fuera del hilo principal. */
    static JSONObject post(Context c, String ruta, JSONObject cuerpo) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(BASE + ruta).openConnection();
            h.setRequestMethod("POST");
            h.setConnectTimeout(15000);
            h.setReadTimeout(60000);
            h.setDoOutput(true);
            h.setRequestProperty("content-type", "application/json");
            h.setRequestProperty("x-ojo", clave(c));
            byte[] datos = (cuerpo == null ? "{}" : cuerpo.toString()).getBytes(StandardCharsets.UTF_8);
            try (OutputStream o = h.getOutputStream()) { o.write(datos); }
            int cod = h.getResponseCode();
            InputStream in = cod < 400 ? h.getInputStream() : h.getErrorStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                in.close();
            }
            String t = b.toString("UTF-8");
            try { return new JSONObject(t); }
            catch (Exception e) { return new JSONObject().put("error", "Respuesta rara (" + cod + ")"); }
        } catch (Exception e) {
            try { return new JSONObject().put("error", "Sin conexión a internet"); } catch (Exception ignored) { return new JSONObject(); }
        } finally {
            if (h != null) h.disconnect();
        }
    }

    static String dinero(double d) { return String.format(java.util.Locale.US, "$%.2f", d); }
}
