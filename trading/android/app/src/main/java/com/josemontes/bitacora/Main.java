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
    /** Operación que la burbuja pidió anotar en el Diario; se anota cuando la página termina de cargar. */
    private String porAnotar;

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
            public void onPageFinished(WebView v, String url) { pagina = url == null ? "" : url; pasarClavesABurbuja(); anotarPendiente(); }
        });
        porAnotar = getIntent() == null ? null : getIntent().getStringExtra("anotar");
        if (b != null) web.restoreState(b); else web.loadUrl(Reglas.PAGINA);
        new Thread(this::revisarTrabas).start();
    }

    /** Si la app se trabó (ANR) o se cerró por un error la última vez, Android guarda en qué línea estaba.
     *  Lo muestro una vez con un botón para copiarlo y mandárselo a Claude. */
    private void revisarTrabas() {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        try {
            android.app.ActivityManager am = getSystemService(android.app.ActivityManager.class);
            java.util.List<android.app.ApplicationExitInfo> l = am.getHistoricalProcessExitReasons(null, 0, 5);
            android.content.SharedPreferences p = Burbuja.prefs(this);
            long visto = p.getLong("traba_vista", 0), nuevo = visto;
            for (android.app.ApplicationExitInfo e : l) {
                if (e.getTimestamp() <= visto) continue;
                nuevo = Math.max(nuevo, e.getTimestamp());
                int r = e.getReason();
                if (r != android.app.ApplicationExitInfo.REASON_ANR && r != android.app.ApplicationExitInfo.REASON_CRASH && r != android.app.ApplicationExitInfo.REASON_CRASH_NATIVE) continue;
                StringBuilder t = new StringBuilder();
                t.append(r == android.app.ApplicationExitInfo.REASON_ANR ? "TRABA (ANR)" : "ERROR").append(" · ")
                 .append(new java.text.SimpleDateFormat("d MMM h:mm a", java.util.Locale.US).format(new java.util.Date(e.getTimestamp())))
                 .append(" · v").append(versionApp()).append(" · Android ").append(android.os.Build.VERSION.RELEASE).append('\n')
                 .append(String.valueOf(e.getDescription())).append('\n');
                try (java.io.InputStream in = e.getTraceInputStream()) {
                    if (in != null) {
                        java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
                        String linea; boolean enMain = false; int n = 0;
                        while ((linea = br.readLine()) != null && n < 60) {
                            if (linea.startsWith("\"main\"")) enMain = true;
                            if (enMain) { if (linea.trim().isEmpty() && n > 3) break; t.append(linea.trim()).append('\n'); n++; }
                        }
                    }
                } catch (Exception ignored) { }
                final String informe = t.toString();
                p.edit().putLong("traba_vista", nuevo).apply();
                runOnUiThread(() -> mostrarInforme(informe));
                return;
            }
            if (nuevo != visto) p.edit().putLong("traba_vista", nuevo).apply();
        } catch (Throwable ignored) { }
    }

    private void mostrarInforme(String informe) {
        android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(informe); tv.setTextSize(11); tv.setTextIsSelectable(true); tv.setPadding(40, 20, 40, 20);
        android.widget.ScrollView sv = new android.widget.ScrollView(this); sv.addView(tv);
        new android.app.AlertDialog.Builder(this)
            .setTitle("La app se trabó la última vez")
            .setMessage("Copiá este informe y pegáselo a Claude en el chat para que lo arregle.")
            .setView(sv)
            .setPositiveButton("Copiar informe", (d, w) -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Informe de Bitácora", informe));
                android.widget.Toast.makeText(this, "Copiado. Pegalo en el chat con Claude.", android.widget.Toast.LENGTH_LONG).show();
            })
            .setNegativeButton("Cerrar", null)
            .show();
    }

    private String versionApp() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    /** La burbuja corre fuera de la página, así que le copio (solo dentro del teléfono) la clave de Claude y la de
     *  Twelve Data que guardaste en Ajustes › Tu equipo de IA. No se mandan a ningún otro lado. */
    private void pasarClavesABurbuja() {
        if (!Reglas.paginaPropia(pagina)) return;
        web.evaluateJavascript("(function(){try{var c=JSON.parse(localStorage.getItem('bitacora-equipo-v1')||'{}');var s=(JSON.parse(localStorage.getItem('bitacora-trader-v1')||'{}').settings)||{};return JSON.stringify({claude:c.claude||'',twelve:c.twelve||'',plan:{cap:s.cap,risk:s.risk,monto:s.monto,broker:s.broker,cuenta:s.cuenta,levs:s.levs,capMin:s.capMin,capSpread:s.capSpread}});}catch(e){return '{}';}})()", r -> {
            try {
                JSONObject j = new JSONObject(new JSONObject("{\"v\":" + r + "}").getString("v"));
                JSONObject plan = j.optJSONObject("plan");
                Burbuja.prefs(this).edit().putString("claude", j.optString("claude", "")).putString("twelve", j.optString("twelve", "")).putString("plan", plan == null ? "{}" : plan.toString()).apply();
            } catch (Exception ignored) { }
        });
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String a = i == null ? null : i.getStringExtra("anotar");
        if (a != null) { porAnotar = a; if (!pagina.isEmpty()) anotarPendiente(); }
    }

    /** Anota en el Diario la operación que mandó la burbuja (solo el texto que armó la app, revisado como JSON). */
    private void anotarPendiente() {
        if (porAnotar == null || !Reglas.paginaPropia(pagina)) return;
        String t = porAnotar; porAnotar = null;
        try { new JSONObject(t); } catch (Exception e) { return; }
        web.evaluateJavascript("(function(){var go=function(){if(window.Bitacora&&window.Bitacora.addTrade){window.Bitacora.addTrade(JSON.parse(" + JSONObject.quote(t) + "));window.Bitacora.show('diario');return true;}return false;};if(!go()){var n=0,iv=setInterval(function(){if(go()||++n>40)clearInterval(iv);},250);}})()", null);
        android.widget.Toast.makeText(this, "Anotada en tu Diario, abierta y sin resultado. Ajustala cuando la cerrés.", android.widget.Toast.LENGTH_LONG).show();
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
        /** La versión instalada (ej. 1.0.8), para mostrarla arriba en la página. */
        @JavascriptInterface
        public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }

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
