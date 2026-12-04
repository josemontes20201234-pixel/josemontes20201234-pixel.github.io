package com.josemontes.fabula;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Fábula: la pantalla es index.html. Aquí vive lo que la página no puede (ni debe) hacer sola:
 *  - guardar las claves de Gemini y Claude en el teléfono (nunca van en el APK ni vuelven a la página),
 *  - llamar a la IA con esas claves (solo a las rutas permitidas de cada proveedor),
 *  - hablar con la voz del teléfono.
 */
public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech voz;
    private boolean vozLista = false;
    private final Handler ui = new Handler(Looper.getMainLooper());

    // Rutas permitidas: la página no puede usar las claves para otra cosa
    private static final Pattern RUTA_GEMINI = Pattern.compile("^models(\\?pageSize=\\d{1,4})?$|^models/[a-z0-9.\\-]{3,80}:generateContent$");
    private static final Pattern RUTA_CLAUDE = Pattern.compile("^messages$|^models(\\?limit=\\d{1,4})?$");

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFF171A34);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Puente(), "Android");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsConfirm(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg)
                    .setPositiveButton("Sí", (d, w) -> r.confirm())
                    .setNegativeButton("No", (d, w) -> r.cancel())
                    .setOnCancelListener(d -> r.cancel()).show();
                return true;
            }
            @Override
            public boolean onJsAlert(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg)
                    .setPositiveButton("OK", (d, w) -> r.confirm())
                    .setOnCancelListener(d -> r.cancel()).show();
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                abrirFuera(u.toString());
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
        prepararVoz();
    }

    @Override
    public void onBackPressed() {
        // La página decide: cierra una hoja o vuelve atrás; si no tiene a dónde, se sale de la app
        web.evaluateJavascript("window.atras ? window.atras() : false", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onDestroy() {
        if (voz != null) { voz.stop(); voz.shutdown(); }
        super.onDestroy();
    }

    private SharedPreferences claves() { return getSharedPreferences("claves", MODE_PRIVATE); }

    private void js(final String codigo) { ui.post(() -> web.evaluateJavascript(codigo, null)); }

    private void abrirFuera(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { Toast.makeText(this, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show(); }
    }

    private void prepararVoz() {
        voz = new TextToSpeech(this, estado -> {
            if (estado != TextToSpeech.SUCCESS) return;
            int r = voz.setLanguage(new Locale("es", "US"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = voz.setLanguage(new Locale("es", "ES"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = voz.setLanguage(new Locale("es"));
            vozLista = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
            voz.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { js("window.__voz && __voz('empieza'," + JSONObject.quote(id) + ")"); }
                @Override public void onDone(String id) { js("window.__voz && __voz('fin'," + JSONObject.quote(id) + ")"); }
                @Override public void onError(String id) { js("window.__voz && __voz('fin'," + JSONObject.quote(id) + ")"); }
            });
        });
    }

    /** Lo que la página puede pedir. */
    class Puente {
        @JavascriptInterface public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
        }

        /** Guarda la clave de un proveedor (gemini o claude). La página nunca la vuelve a leer.
         *  Acepta cualquier clave de caracteres visibles: las nuevas de Google traen punto («AQ.…»). */
        @JavascriptInterface public boolean guardarClave(String proveedor, String clave) {
            if (!"gemini".equals(proveedor) && !"claude".equals(proveedor)) return false;
            String c = clave == null ? "" : clave.replaceAll("[\\s\\u00A0\\u200B-\\u200D\\u2060\\uFEFF]", "");
            if (c.length() < 20 || c.length() > 400 || !c.matches("[\\x21-\\x7E]+")) return false;
            return claves().edit().putString(proveedor, c).commit();
        }

        /** Solo dice si hay clave y sus últimos 4 caracteres. */
        @JavascriptInterface public String claveInfo(String proveedor) {
            String c = claves().getString(proveedor, "");
            return c.isEmpty() ? "" : "…" + c.substring(c.length() - 4);
        }

        @JavascriptInterface public void borrarClave(String proveedor) { claves().edit().remove(proveedor).apply(); }

        /** Llama a la IA. Responde en window.__ia(id, estado, texto). */
        @JavascriptInterface public void ia(final String id, final String proveedor, final String ruta, final String cuerpo) {
            new Thread(() -> {
                int estado = 0;
                String texto;
                try {
                    String clave = claves().getString(proveedor, "");
                    String base;
                    if ("gemini".equals(proveedor) && RUTA_GEMINI.matcher(ruta).matches()) base = "https://generativelanguage.googleapis.com/v1beta/";
                    else if ("claude".equals(proveedor) && RUTA_CLAUDE.matcher(ruta).matches()) base = "https://api.anthropic.com/v1/";
                    else throw new IllegalArgumentException("Ruta no permitida");
                    if (clave.isEmpty()) { estado = -1; throw new IllegalStateException("Falta la clave"); }
                    HttpURLConnection c = (HttpURLConnection) new URL(base + ruta).openConnection();
                    c.setConnectTimeout(20000);
                    c.setReadTimeout(120000);
                    boolean post = cuerpo != null && !cuerpo.isEmpty();
                    c.setRequestMethod(post ? "POST" : "GET");
                    c.setRequestProperty("Accept", "application/json");
                    if ("gemini".equals(proveedor)) c.setRequestProperty("x-goog-api-key", clave);
                    else { c.setRequestProperty("x-api-key", clave); c.setRequestProperty("anthropic-version", "2023-06-01"); }
                    if (post) {
                        c.setDoOutput(true);
                        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        try (OutputStream o = c.getOutputStream()) { o.write(cuerpo.getBytes(StandardCharsets.UTF_8)); }
                    }
                    estado = c.getResponseCode();
                    InputStream in = estado >= 400 ? c.getErrorStream() : c.getInputStream();
                    texto = leer(in);
                    c.disconnect();
                } catch (Exception e) {
                    texto = "{\"error\":{\"message\":" + JSONObject.quote(e.getMessage() == null ? e.toString() : e.getMessage()) + "}}";
                }
                js("window.__ia && __ia(" + JSONObject.quote(id) + "," + estado + "," + JSONObject.quote(texto) + ")");
            }).start();
        }

        @JavascriptInterface public boolean vozLista() { return vozLista; }

        /** Habla. tono y velocidad: 1 = normal. */
        @JavascriptInterface public void hablar(String id, String texto, float tono, float velocidad) {
            if (voz == null || !vozLista || texto == null) return;
            voz.setPitch(Math.max(0.5f, Math.min(2f, tono)));
            voz.setSpeechRate(Math.max(0.5f, Math.min(2f, velocidad)));
            Bundle p = new Bundle();
            voz.speak(texto.length() > 3900 ? texto.substring(0, 3900) : texto, TextToSpeech.QUEUE_FLUSH, p, id);
        }

        @JavascriptInterface public void callar() { if (voz != null) voz.stop(); }

        @JavascriptInterface public void abrir(String url) {
            if (url != null && url.startsWith("https://")) ui.post(() -> abrirFuera(url));
        }

        @JavascriptInterface public void copiar(String texto) {
            ui.post(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Fábula", texto));
                Toast.makeText(MainActivity.this, "Copiado", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private static String leer(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }
}
