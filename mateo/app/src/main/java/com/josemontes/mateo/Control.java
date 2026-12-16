package com.josemontes.mateo;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * El modo «manejar el teléfono» de Zeus, con el permiso de accesibilidad de Android: abre apps, toca, escribe y desliza
 * para cumplir lo que Jose le pide por voz (como Ultron, pero en el teléfono).
 *
 * Cómo trabaja: lee la pantalla (solo el texto de los botones y campos, numerados), se la manda al cerebro de Zeus
 * (/zeus/manos), el cerebro escoge UNA acción, el teléfono la hace y vuelve a mirar, hasta terminar (máximo 25 pasos).
 *
 * Lo que el teléfono cumple aunque el cerebro pida otra cosa (ReglasControl):
 *  - apps de bancos, pagos, cripto, contraseñas, los Ajustes, el filtro de contenido y Zeus mismo: ni se leen ni se tocan;
 *  - campos de contraseña o de códigos: nunca escribe;
 *  - enviar, publicar, compartir o llamar: le pregunta a Jose (voz o botón) antes del toque final;
 *  - borrar, pagar, comprar, instalar, aceptar o cerrar sesión: pide el PIN de Jose.
 * Arriba de la pantalla queda una barrita con lo que está haciendo y el botón «Parar».
 */
public final class Control extends AccessibilityService {
    /** El servicio cuando Jose lo tiene activado en Accesibilidad (si no, null). */
    static volatile Control activo;
    /** Lo que se hace cuando termina un trabajo (la llamada en segundo plano vuelve a escuchar). Se llama en el hilo principal. */
    static volatile Runnable alTerminar;
    private volatile boolean avisarAlCallar;

    private Handler h;
    private WindowManager wm;
    private Voz voz;
    private float d;
    private volatile long ultimoCambio;
    private volatile int generacion; // sube cada vez que empieza o se para un trabajo: los pasos viejos se dan cuenta y se detienen
    private volatile boolean trabajando;
    private String metaActual = "";

    // la barrita de arriba
    private LinearLayout barra, extra;
    private TextView barraTxt;
    private WindowManager.LayoutParams lpBarra;

    // esperando el «sí» o el PIN de Jose
    private volatile int respuesta; // 0 = esperando, 1 = sí, 2 = no
    private CountDownLatch espera;
    private SpeechRecognizer oido;
    private volatile boolean oirAlCallar;
    private final StringBuilder pinEscrito = new StringBuilder();

    @Override
    protected void onServiceConnected() {
        h = new Handler(Looper.getMainLooper());
        wm = getSystemService(WindowManager.class);
        d = getResources().getDisplayMetrics().density;
        voz = new Voz(this);
        voz.alHablar(null, () -> {
            if (oirAlCallar) { oirAlCallar = false; h.post(this::escucharSiNo); }
            if (avisarAlCallar) { avisarAlCallar = false; h.post(Control::avisarFin); }
        });
        activo = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || getPackageName().equals(String.valueOf(e.getPackageName()))) return;
        ultimoCambio = SystemClock.uptimeMillis();
    }

    @Override public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent i) { cerrar(); return super.onUnbind(i); }

    @Override
    public void onDestroy() { cerrar(); super.onDestroy(); }

    private void cerrar() {
        if (activo == this) activo = null;
        generacion++;
        trabajando = false;
        soltarEspera(2);
        if (h != null) h.post(() -> {
            quitarBarra();
            if (oido != null) { oido.destroy(); oido = null; }
            if (voz != null) voz.cerrar();
        });
    }

    /** ¿Jose activó a Zeus en Ajustes › Accesibilidad? */
    static boolean activado(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null || s.isEmpty()) return false;
        ComponentName yo = new ComponentName(c, Control.class);
        for (String x : s.split(":")) if (yo.equals(ComponentName.unflattenFromString(x))) return true;
        return false;
    }

    boolean trabajando() { return trabajando; }

    // ---------- el PIN de Jose (en el teléfono solo queda su huella con sal)

    static boolean tienePin(Context c) { return !Red.prefs(c).getString("control_pin", "").isEmpty(); }

    static boolean pinCorrecto(Context c, String pin) {
        SharedPreferences p = Red.prefs(c);
        String guardado = p.getString("control_pin", "");
        return !guardado.isEmpty() && ReglasControl.pinValido(pin) && guardado.equals(ReglasControl.huellaPin(p.getString("control_sal", ""), pin));
    }

    static void guardarPin(Context c, String pin) {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder sal = new StringBuilder();
        for (byte x : b) sal.append(String.format("%02x", x));
        Red.prefs(c).edit().putString("control_sal", sal.toString()).putString("control_pin", ReglasControl.huellaPin(sal.toString(), pin)).apply();
    }

    // ---------- órdenes sencillas (sin el cerebro: gratis e instantáneas)

    /** Hace una orden de ReglasControl.ordenLocal y devuelve lo que se le dice a Jose. */
    String ordenRapida(String orden) {
        if (orden == null) return "";
        switch (orden) {
            case "atras": performGlobalAction(GLOBAL_ACTION_BACK); return "Listo.";
            case "inicio": performGlobalAction(GLOBAL_ACTION_HOME); return "Listo.";
            case "recientes": performGlobalAction(GLOBAL_ACTION_RECENTS); return "Ahí están tus apps recientes.";
            case "notificaciones": performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); return "Ahí están tus notificaciones.";
            case "bajar":
            case "subir":
                new Thread(() -> deslizar(leerPantalla(), "bajar".equals(orden) ? "abajo" : "arriba")).start();
                return "Listo.";
        }
        if (orden.startsWith("abrir:")) {
            String app = orden.substring(6);
            String r = abrirApp(app);
            return r == null ? "Abriendo " + app + "." : r;
        }
        return "";
    }

    /** Abre la app que más se parece al nombre. Devuelve null si la abrió, o por qué no. */
    String abrirApp(String nombre) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        String[] nombres = new String[l.size()];
        for (int i = 0; i < l.size(); i++) nombres[i] = String.valueOf(l.get(i).loadLabel(pm));
        int i = ReglasControl.mejorApp(nombre, nombres);
        if (i < 0) return "No encontré «" + nombre + "» en tu teléfono.";
        ActivityInfo ai = l.get(i).activityInfo;
        if (ReglasControl.appBloqueada(ai.packageName, nombres[i]))
            return nombres[i] + " es de las apps que no toco (bancos, pagos, contraseñas, ajustes o tu filtro). Esa abrila vos.";
        Intent abrir = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(ai.packageName, ai.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try { startActivity(abrir); } catch (Exception e) { return "No pude abrir " + nombres[i] + "."; }
        return null;
    }

    private String nombreApp(String paquete) {
        try {
            PackageManager pm = getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)));
        } catch (Exception e) { return paquete; }
    }

    // ---------- el trabajo de varios pasos

    /** Empieza a manejar el teléfono para cumplir lo que Jose pidió. Devuelve null si arrancó, o por qué no. */
    String empezar(String meta) {
        String m = meta == null ? "" : meta.trim();
        if (m.isEmpty()) return "¿Qué querés que haga en el teléfono?";
        final int gen = ++generacion;
        trabajando = true;
        metaActual = m;
        soltarEspera(2);
        h.post(() -> mostrarBarra("Zeus: " + ReglasControl.corto(m, 60)));
        new Thread(() -> bucle(gen, m), "zeus-control").start();
        return null;
    }

    /** Para el trabajo (botón «Parar» o desde Zeus). */
    void parar(String decir) {
        generacion++;
        trabajando = false;
        soltarEspera(2);
        h.post(() -> {
            quitarBarra();
            if (oido != null) oido.cancel();
            if (decir != null && voz != null) voz.decir(decir);
            avisarFin();
        });
    }

    private boolean vivo(int gen) { return gen == generacion; }

    private void bucle(int gen, String meta) {
        JSONArray pasos = new JSONArray();
        String fin = null;
        int fallos = 0;
        dormir(1200); // que Zeus termine de decir «ya voy» y que la pantalla se acomode
        try {
            for (int n = 0; n < ReglasControl.MAX_PASOS && vivo(gen); n++) {
                esperarCalma(gen);
                Pantalla p = leerPantalla();
                if (p == null) { dormir(800); p = leerPantalla(); }
                if (!vivo(gen)) return;
                if (p == null) { fin = "No pude leer la pantalla. Probá otra vez."; break; }
                if (p.bloqueada) { fin = "Me detuve: " + p.app + " es de las apps que no toco (bancos, pagos, contraseñas, ajustes o tu filtro)."; break; }
                barra("Paso " + (n + 1) + " · pensando…");
                JSONObject r = pedir(meta, p, pasos);
                if (!vivo(gen)) return;
                Zeus.revisar(this, r);
                JSONObject a = r.optJSONObject("accion");
                if (a == null) {
                    String e = r.optString("texto", r.optString("error", ""));
                    fin = e.isEmpty() ? "No pude conectarme con Zeus. Revisá el internet." : e;
                    break;
                }
                String tipo = a.optString("tipo"), decir = a.optString("decir", "").trim();
                if ("listo".equals(tipo) || "no_puedo".equals(tipo)) { fin = decir.isEmpty() ? "Listo." : decir; break; }
                barra(decir.isEmpty() ? "Paso " + (n + 1) : decir);
                String res = hacer(gen, a, p);
                if (!vivo(gen)) return;
                pasos.put("Paso " + (n + 1) + ": " + describir(a, p) + " → " + res);
                while (pasos.length() > 12) pasos.remove(0);
                if (res.startsWith("⛔")) { fin = res.substring(1).trim(); break; }
                if (res.startsWith("✗")) { if (++fallos >= 4) { fin = "Me trabé en " + p.app + " y paré. " + res.substring(1).trim(); break; } }
                else fallos = 0;
                dormir(700);
            }
            if (fin == null && vivo(gen)) fin = "Llegué a los " + ReglasControl.MAX_PASOS + " pasos sin terminar, así que paré. Decime si sigo.";
        } catch (Exception e) {
            fin = "Algo falló manejando el teléfono (" + e.getClass().getSimpleName() + "). Paré.";
        }
        if (!vivo(gen)) return;
        trabajando = false;
        final String f = fin;
        Red.prefs(this).edit().putString("control_ultimo", meta + " → " + f).putLong("control_ultimo_t", System.currentTimeMillis()).apply();
        h.post(() -> {
            terminarBarra(f);
            avisarAlCallar = true;
            voz.decir(f);
            h.postDelayed(() -> { if (avisarAlCallar) { avisarAlCallar = false; avisarFin(); } }, 4000 + 70L * f.length()); // por si la voz no avisa
        });
    }

    private static void avisarFin() { Runnable r = alTerminar; if (r != null) r.run(); }

    private JSONObject pedir(String meta, Pantalla p, JSONArray pasos) {
        JSONObject b = new JSONObject();
        try {
            b.put("meta", meta);
            b.put("pantalla", p.texto.length() > 9000 ? p.texto.substring(0, 9000) + "\n(…hay más abajo)" : p.texto.toString());
            b.put("pasos", pasos);
            b.put("cerebro", Zeus.cerebro(this));
            b.put("personalidad", Zeus.personalidad(this));
        } catch (Exception ignored) { }
        return Red.post(this, "/zeus/manos", b);
    }

    private static String describir(JSONObject a, Pantalla p) {
        String t = a.optString("tipo");
        int n = a.optInt("n", -1);
        switch (t) {
            case "tocar": return "tocar [" + n + "]" + (n >= 0 && n < p.etiquetas.size() ? " «" + ReglasControl.corto(p.etiquetas.get(n), 40) + "»" : "") + " en " + p.app;
            case "escribir": return "escribir «" + ReglasControl.corto(a.optString("texto"), 60) + "» en [" + n + "]";
            case "abrir": return "abrir " + a.optString("app");
            case "deslizar": return "deslizar hacia " + a.optString("direccion", "abajo");
            default: return t;
        }
    }

    // ---------- leer la pantalla

    private static final class Pantalla {
        String paquete = "", app = "", borrador = "";
        boolean bloqueada;
        final List<AccessibilityNodeInfo> nodos = new ArrayList<>();
        final List<String> etiquetas = new ArrayList<>();
        final StringBuilder texto = new StringBuilder();
    }

    private Pantalla leerPantalla() {
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz == null) return null;
        Pantalla p = new Pantalla();
        p.paquete = String.valueOf(raiz.getPackageName());
        p.app = nombreApp(p.paquete);
        if (p.paquete.equals(getPackageName())) {
            p.app = "Zeus";
            p.texto.append("App abierta: Zeus (la app de Zeus; aquí no se toca nada: usá «abrir» para ir a otra app).\n");
            return p;
        }
        if (ReglasControl.appBloqueada(p.paquete, p.app)) { p.bloqueada = true; return p; }
        p.texto.append("App abierta: ").append(p.app).append(" (").append(p.paquete).append(")\n");
        int alto = getResources().getDisplayMetrics().heightPixels;
        recorrer(raiz, p, alto, 0);
        if (p.nodos.isEmpty()) p.texto.append("(No hay nada que se pueda leer en esta pantalla todavía.)\n");
        return p;
    }

    private void recorrer(AccessibilityNodeInfo n, Pantalla p, int alto, int prof) {
        if (n == null || prof > 45 || p.nodos.size() >= 160) return;
        if (!n.isVisibleToUser()) return;
        String tx = str(n.getText()), ds = str(n.getContentDescription()), pista = Build.VERSION.SDK_INT >= 26 ? str(n.getHintText()) : "";
        String id = n.getViewIdResourceName();
        boolean clic = n.isClickable() || n.isLongClickable(), edit = n.isEditable(), desliza = n.isScrollable(), marca = n.isCheckable();
        String etiqueta, valor = "";
        if (edit) {
            etiqueta = !pista.isEmpty() ? pista : ds;
            valor = n.isPassword() ? (tx.isEmpty() ? "" : "••••") : tx;
            if (valor.equals(pista)) valor = "";
        } else etiqueta = !tx.isEmpty() ? tx : ds;
        if (etiqueta.isEmpty() && (clic || edit) && id != null) etiqueta = "id: " + id.substring(id.indexOf('/') + 1);
        if (!etiqueta.isEmpty() || !valor.isEmpty() || clic || edit || desliza) {
            String tipo = edit ? "campo" : desliza ? "lista" : marca ? "casilla" : clic ? "botón" : "texto";
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            int i = p.nodos.size();
            p.nodos.add(n);
            p.etiquetas.add(etiqueta);
            p.texto.append(ReglasControl.linea(i, tipo, etiqueta, valor, clic, edit, desliza, marca && n.isChecked(), ReglasControl.zona(r.centerY(), alto))).append('\n');
            if (edit && !valor.isEmpty() && !n.isPassword()) p.borrador = valor;
        }
        for (int k = 0; k < n.getChildCount(); k++) recorrer(n.getChild(k), p, alto, prof + 1);
    }

    private static String str(CharSequence c) { return c == null ? "" : c.toString().trim(); }

    private void esperarCalma(int gen) {
        long hasta = SystemClock.uptimeMillis() + 3000;
        while (vivo(gen) && SystemClock.uptimeMillis() < hasta && SystemClock.uptimeMillis() - ultimoCambio < 600) dormir(150);
    }

    private static void dormir(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }

    // ---------- hacer una acción

    private String hacer(int gen, JSONObject a, Pantalla p) {
        switch (a.optString("tipo")) {
            case "atras": return performGlobalAction(GLOBAL_ACTION_BACK) ? "✓ atrás" : "✗ no pude ir atrás";
            case "inicio": return performGlobalAction(GLOBAL_ACTION_HOME) ? "✓ inicio" : "✗ no pude ir al inicio";
            case "esperar": dormir(1800); return "✓ esperé";
            case "abrir": {
                String app = a.optString("app", "").trim();
                if (app.isEmpty()) return "✗ faltó el nombre de la app";
                String r = abrirApp(app);
                if (r == null) { dormir(1200); return "✓ abrí " + app; }
                return r.contains("no toco") ? "⛔ " + r : "✗ " + r;
            }
            case "deslizar": return deslizar(p, a.optString("direccion", "abajo"));
            case "tocar": return tocar(gen, a.optInt("n", -1), p);
            case "escribir": return escribir(a.optInt("n", -1), a.optString("texto", ""), p);
            case "enter": return enter(p);
        }
        return "✗ no conozco la acción «" + a.optString("tipo") + "»";
    }

    private static AccessibilityNodeInfo nodo(Pantalla p, int i) { return p == null || i < 0 || i >= p.nodos.size() ? null : p.nodos.get(i); }

    private static String etiqueta(AccessibilityNodeInfo n) {
        if (n == null) return "";
        String t = str(n.getText());
        return t.isEmpty() ? str(n.getContentDescription()) : t;
    }

    private static AccessibilityNodeInfo tocable(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo x = n;
        for (int k = 0; x != null && k < 8; k++) { if (x.isClickable()) return x; x = x.getParent(); }
        return null;
    }

    private String tocar(int gen, int i, Pantalla p) {
        AccessibilityNodeInfo n = nodo(p, i);
        if (n == null) return "✗ no hay un elemento [" + i + "] en la pantalla";
        AccessibilityNodeInfo blanco = tocable(n);
        String txt = p.etiquetas.get(i), txtBlanco = etiqueta(blanco);
        String id = n.getViewIdResourceName(), idBlanco = blanco == null ? null : blanco.getViewIdResourceName();
        String nombre = txt.isEmpty() ? txtBlanco : txt;
        if (ReglasControl.esDelicado(txt, id) || (blanco != n && ReglasControl.esDelicado(txtBlanco, idBlanco))) {
            if (!tienePin(this)) return "⛔ Para tocar «" + nombre + "» necesito tu PIN, y todavía no lo creaste: Zeus › Ajustes › Control del teléfono.";
            if (!pedirPin(gen, "Para tocar «" + ReglasControl.corto(nombre, 40) + "» en " + p.app + ", poné tu PIN.")) return "⛔ No toqué «" + nombre + "»: no se confirmó con tu PIN.";
        } else if (ReglasControl.esEnviar(txt, id) || (blanco != n && ReglasControl.esEnviar(txtBlanco, idBlanco))) {
            if (!preguntar(gen, ReglasControl.preguntaEnviar(nombre, p.app, p.borrador))) return "⛔ Listo, no lo mandé.";
        }
        if (!vivo(gen)) return "✗ parado";
        boolean ok = blanco != null && blanco.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (!ok) ok = tocarEn(n);
        return ok ? "✓ toqué «" + ReglasControl.corto(nombre, 40) + "»" : "✗ no pude tocar [" + i + "]";
    }

    private String escribir(int i, String texto, Pantalla p) {
        AccessibilityNodeInfo n = nodo(p, i);
        if (n == null || !n.isEditable()) {
            AccessibilityNodeInfo foco = getRootInActiveWindow() == null ? null : getRootInActiveWindow().findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (foco != null && foco.isEditable()) n = foco;
            else return "✗ el [" + i + "] no es un campo para escribir";
        }
        String pista = (Build.VERSION.SDK_INT >= 26 ? str(n.getHintText()) : "") + " " + str(n.getContentDescription()) + " " + (n.isPassword() ? "" : str(n.getText()));
        if (ReglasControl.campoSecreto(n.isPassword(), pista, n.getViewIdResourceName()))
            return "⛔ Ese campo es para contraseñas, códigos o datos de tarjeta: ahí no escribo. Hacelo vos.";
        if (ReglasControl.pareceCodigo(texto)) return "⛔ No escribo códigos ni claves. Ese ponelo vos.";
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto);
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b) ? "✓ escribí «" + ReglasControl.corto(texto, 60) + "»" : "✗ no pude escribir ahí";
    }

    /** La tecla «Enter» o «Buscar» del teclado en el campo donde está escribiendo. */
    private String enter(Pantalla p) {
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        AccessibilityNodeInfo foco = raiz == null ? null : raiz.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (foco == null && p != null) for (AccessibilityNodeInfo n : p.nodos) if (n.isEditable()) { foco = n; break; }
        if (foco == null) return "✗ no hay un campo para darle Enter";
        if (Build.VERSION.SDK_INT >= 30 && foco.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId())) return "✓ Enter";
        return "✗ este teléfono no dejó darle Enter: buscá el botón de buscar o enviar en la pantalla";
    }

    private String deslizar(Pantalla p, String dir) {
        boolean abajo = !"arriba".equals(dir);
        AccessibilityNodeInfo mejor = null;
        long area = 0;
        if (p != null) for (AccessibilityNodeInfo n : p.nodos) {
            if (!n.isScrollable()) continue;
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            long a = (long) r.width() * r.height();
            if (a > area) { area = a; mejor = n; }
        }
        if (mejor != null && mejor.performAction(abajo ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))
            return "✓ deslicé hacia " + (abajo ? "abajo" : "arriba");
        int an = getResources().getDisplayMetrics().widthPixels, al = getResources().getDisplayMetrics().heightPixels;
        Path c = new Path();
        c.moveTo(an / 2f, abajo ? al * 0.72f : al * 0.32f);
        c.lineTo(an / 2f, abajo ? al * 0.32f : al * 0.72f);
        return gesto(c, 350) ? "✓ deslicé hacia " + (abajo ? "abajo" : "arriba") : "✗ no pude deslizar";
    }

    private boolean tocarEn(AccessibilityNodeInfo n) {
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty()) return false;
        Path c = new Path();
        c.moveTo(r.exactCenterX(), r.exactCenterY());
        return gesto(c, 60);
    }

    /** Un toque o un deslizón con el dedo de Zeus. Se llama fuera del hilo principal. */
    private boolean gesto(Path camino, long ms) {
        if (Looper.myLooper() == Looper.getMainLooper()) return false;
        GestureDescription g = new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(camino, 0, ms)).build();
        final CountDownLatch listo = new CountDownLatch(1);
        final boolean[] ok = {false};
        boolean va = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription x) { ok[0] = true; listo.countDown(); }
            @Override public void onCancelled(GestureDescription x) { listo.countDown(); }
        }, h);
        if (!va) return false;
        try { listo.await(3, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        return ok[0];
    }

    // ---------- el «sí» y el PIN de Jose (solo él los da: con su voz o tocando la barrita de Zeus)

    private void soltarEspera(int r) {
        respuesta = r;
        CountDownLatch e = espera;
        if (e != null) e.countDown();
    }

    private boolean esperarRespuesta(int gen, long ms) {
        try { espera.await(ms, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { }
        boolean si = vivo(gen) && respuesta == 1;
        h.post(() -> { oirAlCallar = false; if (oido != null) oido.cancel(); limpiarExtra(); });
        return si;
    }

    /** Le pregunta a Jose antes de mandar, publicar o llamar. Espera hasta 60 segundos. */
    private boolean preguntar(int gen, String pregunta) {
        respuesta = 0;
        espera = new CountDownLatch(1);
        h.post(() -> {
            barra(pregunta);
            limpiarExtra();
            if (extra == null) return;
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            Button si = botonBarra("Sí, dale", true), no = botonBarra("No", false);
            si.setOnClickListener(v -> soltarEspera(1));
            no.setOnClickListener(v -> soltarEspera(2));
            fila.addView(si, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(0, -2, 1);
            lpNo.leftMargin = (int) (8 * d);
            fila.addView(no, lpNo);
            extra.addView(fila);
            oirAlCallar = true;
            voz.decir(pregunta.split("\n")[0] + " Decime sí o no.");
        });
        return esperarRespuesta(gen, 60000);
    }

    /** Pide el PIN de Jose en un teclado propio de Zeus (no en la app de atrás). Hasta 3 intentos. */
    private boolean pedirPin(int gen, String pregunta) {
        for (int intento = 0; intento < 3 && vivo(gen); intento++) {
            respuesta = 0;
            espera = new CountDownLatch(1);
            final String titulo = intento == 0 ? pregunta : "PIN incorrecto. Probá otra vez (" + (3 - intento) + ").";
            h.post(() -> mostrarTeclado(titulo));
            if (intento == 0) voz.decir("Para eso necesito tu PIN.");
            boolean listo = esperarRespuesta(gen, 90000);
            String pin;
            synchronized (pinEscrito) { pin = pinEscrito.toString(); pinEscrito.setLength(0); }
            if (!listo) return false;
            if (pinCorrecto(this, pin)) return true;
        }
        return false;
    }

    private void mostrarTeclado(String titulo) {
        barra(titulo);
        limpiarExtra();
        if (extra == null) return;
        synchronized (pinEscrito) { pinEscrito.setLength(0); }
        TextView puntos = new TextView(this);
        puntos.setTextSize(22);
        puntos.setGravity(Gravity.CENTER);
        puntos.setTextColor(pal().brillo);
        puntos.setText("—");
        extra.addView(puntos);
        String[] teclas = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK"};
        for (int f = 0; f < 4; f++) {
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                String t = teclas[f * 3 + c];
                Button b = botonBarra(t, "OK".equals(t));
                b.setOnClickListener(v -> {
                    synchronized (pinEscrito) {
                        if ("OK".equals(t)) { soltarEspera(1); return; }
                        if ("⌫".equals(t)) { if (pinEscrito.length() > 0) pinEscrito.setLength(pinEscrito.length() - 1); }
                        else if (pinEscrito.length() < 8) pinEscrito.append(t);
                        StringBuilder s = new StringBuilder();
                        for (int k = 0; k < pinEscrito.length(); k++) s.append("● ");
                        puntos.setText(s.length() == 0 ? "—" : s.toString().trim());
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (48 * d), 1);
                lp.setMargins((int) (3 * d), (int) (3 * d), (int) (3 * d), (int) (3 * d));
                fila.addView(b, lp);
            }
            extra.addView(fila);
        }
        Button cancelar = botonBarra("Cancelar", false);
        cancelar.setOnClickListener(v -> soltarEspera(2));
        extra.addView(cancelar);
    }

    /** Escucha un «sí» o un «no» mientras la pregunta está en pantalla. */
    private void escucharSiNo() {
        if (respuesta != 0 || !trabajando) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED || !SpeechRecognizer.isRecognitionAvailable(this)) return;
        if (oido == null) oido = SpeechRecognizer.createSpeechRecognizer(this);
        oido.setRecognitionListener(new RecognitionListener() {
            @Override public void onResults(Bundle r) {
                ArrayList<String> t = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String q = t != null && !t.isEmpty() ? t.get(0) : "";
                if (Logica.esSi(q)) soltarEspera(1);
                else if (Logica.esNo(q)) soltarEspera(2);
            }
            @Override public void onError(int e) { }
            @Override public void onReadyForSpeech(Bundle b) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float v) { }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle b) { }
            @Override public void onEvent(int t, Bundle b) { }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try { oido.startListening(i); } catch (Exception ignored) { }
    }

    // ---------- la barrita de arriba (una ventana de accesibilidad: no necesita otro permiso)

    private Paleta pal() { return Paleta.porId(Red.prefs(this).getString("paleta", "lima")); }

    private Button botonBarra(String t, boolean lleno) {
        Paleta pa = pal();
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(lleno ? pa.fondo : pa.texto);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(14 * d);
        g.setColor(lleno ? pa.acento : Paleta.conAlfa(pa.superficie, 0xF0));
        g.setStroke((int) (1 * d), pa.acento);
        b.setBackground(g);
        b.setMinHeight(0);
        b.setMinimumHeight((int) (42 * d));
        return b;
    }

    private void mostrarBarra(String t) {
        if (barra == null) {
            Paleta pa = pal();
            barra = new LinearLayout(this);
            barra.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (12 * d);
            barra.setPadding(pad, pad, pad, pad);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(18 * d);
            g.setColor(Paleta.conAlfa(pa.fondo2, 0xF2));
            g.setStroke((int) (1.5f * d), pa.acento);
            barra.setBackground(g);
            barra.setElevation(12 * d);
            LinearLayout fila = new LinearLayout(this);
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(Gravity.CENTER_VERTICAL);
            TextView z = new TextView(this);
            z.setText("Z");
            z.setTextSize(18);
            z.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
            z.setTextColor(pa.brillo);
            fila.addView(z, new LinearLayout.LayoutParams(-2, -2));
            barraTxt = new TextView(this);
            barraTxt.setTextColor(pa.texto);
            barraTxt.setTextSize(14);
            barraTxt.setMaxLines(4);
            LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(0, -2, 1);
            lpT.leftMargin = (int) (10 * d);
            lpT.rightMargin = (int) (8 * d);
            fila.addView(barraTxt, lpT);
            Button parar = botonBarra("Parar", false);
            parar.setOnClickListener(v -> parar("Listo, paré."));
            fila.addView(parar, new LinearLayout.LayoutParams(-2, (int) (40 * d)));
            barra.addView(fila);
            extra = new LinearLayout(this);
            extra.setOrientation(LinearLayout.VERTICAL);
            barra.addView(extra);
            lpBarra = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
            lpBarra.gravity = Gravity.TOP;
            lpBarra.y = (int) (34 * d);
            lpBarra.horizontalMargin = 0.03f;
            try { wm.addView(barra, lpBarra); } catch (Exception e) { barra = null; extra = null; barraTxt = null; return; }
        }
        barraTxt.setText(t);
    }

    /** Cambia el texto de la barrita (desde cualquier hilo). */
    private void barra(String t) {
        if (Looper.myLooper() != Looper.getMainLooper()) { h.post(() -> barra(t)); return; }
        if (barra == null) mostrarBarra(t); else barraTxt.setText(t);
    }

    private void limpiarExtra() { if (extra != null) extra.removeAllViews(); }

    private void terminarBarra(String t) {
        if (barra == null) return;
        limpiarExtra();
        barraTxt.setText(t);
        final View b = barra;
        h.postDelayed(() -> { if (barra == b && !trabajando) quitarBarra(); }, 6000);
    }

    private void quitarBarra() {
        if (barra != null) { try { wm.removeView(barra); } catch (Exception ignored) { } }
        barra = null;
        extra = null;
        barraTxt = null;
    }
}
