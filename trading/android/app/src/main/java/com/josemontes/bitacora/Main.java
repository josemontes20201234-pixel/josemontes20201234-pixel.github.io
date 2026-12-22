package com.josemontes.bitacora;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/** Bitácora Trader: abre la app web de siempre y le da un puente para conectarse a Binance
 *  (solo lectura), Twelve Data y Claude sin que el navegador lo bloquee. */
public class Main extends Activity {
    private WebView web;
    private volatile String pagina = "";

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(false);
        web.addJavascriptInterface(new Puente(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (Reglas.paginaPropia(u)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) { }
                return true;
            }
            @Override
            public void onPageStarted(WebView v, String url, Bitmap f) { pagina = url == null ? "" : url; }
            @Override
            public void onPageFinished(WebView v, String url) { pagina = url == null ? "" : url; pasarClavesABurbuja(); }
        });
        if (b != null) web.restoreState(b); else web.loadUrl(Reglas.PAGINA);
    }

    /** La burbuja corre fuera de la página, así que le copio (solo dentro del teléfono) la clave de Claude y la de
     *  Twelve Data que guardaste en Ajustes › Tu equipo de IA. No se mandan a ningún otro lado. */
    private void pasarClavesABurbuja() {
        if (!Reglas.paginaPropia(pagina)) return;
        web.evaluateJavascript("(function(){try{var c=JSON.parse(localStorage.getItem('bitacora-equipo-v1')||'{}');return JSON.stringify({claude:c.claude||'',twelve:c.twelve||''});}catch(e){return '{}';}})()", r -> {
            try {
                JSONObject j = new JSONObject(new JSONObject("{\"v\":" + r + "}").getString("v"));
                Burbuja.prefs(this).edit().putString("claude", j.optString("claude", "")).putString("twelve", j.optString("twelve", "")).apply();
            } catch (Exception ignored) { }
        });
    }

    @Override
    protected void onResume() { super.onResume(); if (web != null && !pagina.isEmpty()) pasarClavesABurbuja(); }

    @Override
    protected void onPause() { if (web != null && !pagina.isEmpty()) pasarClavesABurbuja(); super.onPause(); }

    @Override
    protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); web.saveState(b); }

    @Override
    public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    private void js(String codigo) { runOnUiThread(() -> web.evaluateJavascript(codigo, null)); }

    private class Puente {
        /** El botón «Burbuja» de la página: pide los permisos que falten y enciende la burbuja flotante. */
        @JavascriptInterface
        public void burbuja() {
            if (!Reglas.paginaPropia(pagina)) return;
            runOnUiThread(() -> { pasarClavesABurbuja(); startActivity(new Intent(Main.this, Encender.class)); });
        }

        @JavascriptInterface
        public void http(final String id, final String metodo, final String url, final String encabezados, final String cuerpo, final String tipo) {
            final String m = metodo == null ? "GET" : metodo.toUpperCase();
            final String motivo = !Reglas.paginaPropia(pagina) ? "Página no autorizada" : Reglas.revisar(m, url);
            new Thread(() -> {
                int estado = 0; String texto;
                if (motivo != null) {
                    estado = 403;
                    texto = "{\"msg\":" + JSONObject.quote(motivo) + ",\"error\":{\"message\":" + JSONObject.quote(motivo) + "}}";
                    js("window.__http&&window.__http(" + JSONObject.quote(id) + "," + estado + "," + JSONObject.quote(texto) + ")");
                    return;
                }
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(url).openConnection();
                    c.setRequestMethod(m);
                    c.setInstanceFollowRedirects(false);
                    c.setConnectTimeout(20000);
                    c.setReadTimeout(300000);
                    if (encabezados != null && !encabezados.isEmpty()) {
                        JSONObject h = new JSONObject(encabezados);
                        for (Iterator<String> k = h.keys(); k.hasNext(); ) { String n = k.next(); c.setRequestProperty(n, h.getString(n)); }
                    }
                    if (cuerpo != null && !cuerpo.isEmpty() && !"GET".equals(m)) {
                        c.setDoOutput(true);
                        if (c.getRequestProperty("Content-Type") == null) c.setRequestProperty("Content-Type", "application/json");
                        try (OutputStream o = c.getOutputStream()) { o.write(cuerpo.getBytes(StandardCharsets.UTF_8)); }
                    }
                    estado = c.getResponseCode();
                    InputStream in = estado >= 400 ? c.getErrorStream() : c.getInputStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    if (in != null) { byte[] buf = new byte[16384]; int n; while ((n = in.read(buf)) > 0) bo.write(buf, 0, n); in.close(); }
                    texto = bo.toString("UTF-8");
                } catch (Throwable t) {
                    estado = 0;
                    texto = "{\"error\":{\"message\":" + JSONObject.quote("Sin conexión: " + t.getMessage()) + "}}";
                } finally {
                    if (c != null) c.disconnect();
                }
                js("window.__http&&window.__http(" + JSONObject.quote(id) + "," + estado + "," + JSONObject.quote(texto) + ")");
            }).start();
        }
    }
}
