package com.josemontes.bitacora;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.InputType;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** La burbuja flotante de Bitácora Trader.
 *  - Mientras está quieta en la pantalla NO lee nada.
 *  - Al tocarla se abre el panel. «Analizar gratis» baja las velas públicas de Binance y calcula los
 *    indicadores en el teléfono (cero costo). «Que Claude mire» toma UNA captura en ese momento y se la manda
 *    a Claude con tu clave; la pantalla deja de mandarse apenas se toma la foto.
 *  - Nunca toca tu cuenta de Binance: no compra, no vende, no retira. */
public class Burbuja extends Service {
    static final String ENCENDER = "encender", APAGAR = "apagar", CAPTURA_OK = "captura_ok", CAPTURA_NO = "captura_no";
    static final String PREFS = "burbuja";
    private static final String CANAL = "burbuja";
    private static final int NOTI = 7;

    static final int ORO_C = 0xFFE0B44C, NEGRO = 0xF20F1114, GRIS = 0xFF9AA0A6, BLANCO = 0xFFF2F2F2, VERDE = 0xFF3BC47F, ROJO = 0xFFE5534B, BORDE = 0xFF2A2D33;
    private static final String[][] PARES = {{"BTC", "BTCUSDT"}, {"ETH", "ETHUSDT"}, {"SOL", "SOLUSDT"}, {"BNB", "BNBUSDT"}, {"XRP", "XRPUSDT"}, {"ORO", Datos.ORO}};
    private static final String[] TFS = {"5m", "15m", "1h", "4h", "1d"};

    private WindowManager wm;
    private SharedPreferences pr;
    private final Handler ui = new Handler(Looper.getMainLooper());
    /** Hilo aparte para la captura: así el teléfono nunca se traba esperando la imagen de la pantalla. */
    private android.os.HandlerThread hiloCaptura;
    private Handler fondo;
    private Bola bola;
    private WindowManager.LayoutParams pBola, pPanel;
    private View panel;
    private LinearLayout filaPares, filaTf, resultado;
    private TextView precioClaude, botonModelo;
    private EditText otroPar;
    private TextView botonVoz;
    /** La voz del teléfono (gratis, sin Claude) que lee el veredicto. */
    private android.speech.tts.TextToSpeech voz;
    private boolean vozLista;
    private boolean ocupado;

    // pantalla (solo para «Que Claude mire»)
    private MediaProjection proyeccion;
    private VirtualDisplay pantalla;
    private ImageReader lector;
    private boolean capturaPendiente;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, MODE_PRIVATE); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        pr = prefs(this);
        hiloCaptura = new android.os.HandlerThread("captura");
        hiloCaptura.start();
        fondo = new Handler(hiloCaptura.getLooper());
        voz = new android.speech.tts.TextToSpeech(this, st -> {
            if (st != android.speech.tts.TextToSpeech.SUCCESS) return;
            int r = voz.setLanguage(new Locale("es", "US"));
            if (r < 0) r = voz.setLanguage(new Locale("es", "ES"));
            if (r < 0) voz.setLanguage(new Locale("es"));
            vozLista = true;
        });
    }

    private boolean vozActiva() { return pr.getBoolean("voz", true); }

    /** Lee en voz alta, si la voz está encendida en el panel. */
    private void hablar(String t) {
        if (!vozActiva() || !vozLista || t == null || t.isEmpty()) return;
        try { voz.speak(t, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "burbuja"); } catch (Exception ignored) { }
    }

    /** Convierte la temporalidad que Claude leyó (ej. «15 min», «1H», «4h») a una de las nuestras. */
    static String tfDe(String t, String porDefecto) {
        String x = t == null ? "" : t.toLowerCase(Locale.ROOT).replace(" ", "").replace("min", "m").replace("hora", "h").replace("horas", "h");
        if (x.startsWith("15m")) return "15m"; if (x.startsWith("5m")) return "5m";
        if (x.startsWith("1h") || x.equals("60m")) return "1h"; if (x.startsWith("4h")) return "4h";
        if (x.startsWith("1d") || x.startsWith("d") || x.contains("dia")) return "1d";
        return porDefecto;
    }

    private static String tfHablado(String tf) {
        switch (tf == null ? "" : tf) {
            case "5m": return "5 minutos"; case "15m": return "15 minutos"; case "1h": return "1 hora";
            case "4h": return "4 horas"; case "1d": return "diario"; default: return tf == null ? "" : tf;
        }
    }

    private static String parHablado(String par) {
        return par == null ? "" : par.replace("/USDT", "").replace("USDT", "").replace("Oro", "oro");
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? ENCENDER : String.valueOf(i.getAction());
        if (APAGAR.equals(a)) { apagar(); return START_NOT_STICKY; }
        primerPlano(false);
        if (bola == null) mostrarBola();
        if (CAPTURA_OK.equals(a)) {
            try { primerPlano(true); }
            catch (RuntimeException e) { capturaPendiente = false; error("Android no dejó ver la pantalla", e.getMessage()); return START_NOT_STICKY; }
            iniciarProyeccion(i.getIntExtra("codigo", Activity.RESULT_CANCELED), i.getParcelableExtra("datos"));
        } else if (CAPTURA_NO.equals(a)) {
            capturaPendiente = false;
            mostrarAviso(ORO_C, "Sin permiso no puedo ver la pantalla", "El análisis gratis sí funciona sin ese permiso.", null);
        }
        return START_NOT_STICKY;
    }

    private void primerPlano(boolean conPantalla) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL, "Burbuja de análisis", NotificationManager.IMPORTANCE_LOW));
        PendingIntent apagar = PendingIntent.getService(this, 1, new Intent(this, Burbuja.class).setAction(APAGAR), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_noti)
                .setContentTitle("Burbuja de Bitácora encendida")
                .setContentText(conPantalla ? "Solo mira la pantalla cuando tocás «Que Claude mire»" : "No lee nada hasta que la tocás")
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Apagar", apagar).build())
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                int tipo = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE | (conPantalla ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION : 0);
                startForeground(NOTI, n, tipo);
            } else if (Build.VERSION.SDK_INT >= 29 && conPantalla) {
                startForeground(NOTI, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else startForeground(NOTI, n);
        } catch (RuntimeException e) {
            // si Android no deja el modo pantalla, sigo como burbuja normal en vez de trabarme
            if (conPantalla) { primerPlano(false); throw e; }
            throw e;
        }
    }

    private void apagar() {
        cerrarProyeccion();
        try { if (panel != null) wm.removeView(panel); } catch (Exception ignored) { }
        try { if (bola != null) wm.removeView(bola); } catch (Exception ignored) { }
        panel = null; bola = null;
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() { try { if (voz != null) voz.shutdown(); } catch (Exception ignored) { } cerrarProyeccion(); if (hiloCaptura != null) hiloCaptura.quitSafely(); super.onDestroy(); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static int tipoVentana() { return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE; }

    // ---------------- la bola ----------------

    @SuppressLint("ClickableViewAccessibility")
    private void mostrarBola() {
        bola = new Bola(this);
        int t = dp(58);
        pBola = new WindowManager.LayoutParams(t, t, tipoVentana(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        pBola.gravity = Gravity.TOP | Gravity.START;
        pBola.x = pr.getInt("x", getResources().getDisplayMetrics().widthPixels - t - dp(6));
        pBola.y = pr.getInt("y", dp(220));
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        bola.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int x0, y0; boolean movio;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: dx = e.getRawX(); dy = e.getRawY(); x0 = pBola.x; y0 = pBola.y; movio = false; return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawX() - dx) > slop || Math.abs(e.getRawY() - dy) > slop) movio = true;
                        if (movio) { pBola.x = x0 + (int) (e.getRawX() - dx); pBola.y = y0 + (int) (e.getRawY() - dy); wm.updateViewLayout(bola, pBola); }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!movio) alternarPanel();
                        else { // se pega al borde más cercano
                            int ancho = getResources().getDisplayMetrics().widthPixels;
                            pBola.x = pBola.x + bola.getWidth() / 2 < ancho / 2 ? dp(6) : ancho - bola.getWidth() - dp(6);
                            wm.updateViewLayout(bola, pBola);
                            pr.edit().putInt("x", pBola.x).putInt("y", pBola.y).apply();
                        }
                        return true;
                }
                return false;
            }
        });
        wm.addView(bola, pBola);
    }

    /** La bola dorada con dos velitas; el anillo cambia de color según el último aviso. */
    static class Bola extends View {
        int anillo = ORO_C; boolean pensando; float giro;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Bola(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), r = w / 2f, d = getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF0F1114); c.drawCircle(r, r, r - 2 * d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(anillo);
            if (pensando) { c.drawArc(3 * d, 3 * d, w - 3 * d, w - 3 * d, giro, 260, false, p); giro = (giro + 12) % 360; postInvalidateDelayed(30); }
            else c.drawCircle(r, r, r - 3.5f * d, p);
            // dos velas: una verde y una dorada
            p.setStrokeWidth(1.6f * d);
            vela(c, r - 7 * d, r - 12 * d, r + 10 * d, r - 6 * d, r + 5 * d, VERDE, d);
            vela(c, r + 7 * d, r - 9 * d, r + 13 * d, r - 3 * d, r + 8 * d, ORO_C, d);
        }
        private void vela(Canvas c, float x, float top, float bot, float cTop, float cBot, int col, float d) {
            p.setColor(col); p.setStyle(Paint.Style.STROKE); c.drawLine(x, top, x, bot, p);
            p.setStyle(Paint.Style.FILL); c.drawRect(x - 3.5f * d, cTop, x + 3.5f * d, cBot, p);
        }
        void estado(int color, boolean ocupado) { anillo = color; pensando = ocupado; invalidate(); }
    }

    // ---------------- el panel ----------------

    private void alternarPanel() {
        if (panel != null) { cerrarPanel(); return; }
        abrirPanel();
    }

    private void cerrarPanel() {
        try { if (panel != null) wm.removeView(panel); } catch (Exception ignored) { }
        panel = null;
    }

    private TextView texto(String t, float sp, int color, boolean negrita) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(sp); v.setTextColor(color);
        if (negrita) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private GradientDrawable fondo(int relleno, int borde, float radio) {
        GradientDrawable g = new GradientDrawable(); g.setColor(relleno); g.setCornerRadius(dp(radio));
        if (borde != 0) g.setStroke(dp(1), borde);
        return g;
    }

    private TextView chip(String t, boolean activo, View.OnClickListener l) {
        TextView v = texto(t, 13, activo ? 0xFF0F1114 : BLANCO, true);
        v.setPadding(dp(12), dp(7), dp(12), dp(7));
        v.setBackground(fondo(activo ? ORO_C : 0xFF1B1E23, activo ? 0 : BORDE, 16));
        v.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(6); v.setLayoutParams(lp);
        return v;
    }

    private TextView boton(String t, boolean principal, View.OnClickListener l) {
        TextView v = texto(t, 15, principal ? 0xFF0F1114 : ORO_C, true);
        v.setGravity(Gravity.CENTER); v.setPadding(dp(10), dp(12), dp(10), dp(12));
        v.setBackground(fondo(principal ? ORO_C : 0x00000000, principal ? 0 : ORO_C, 12));
        v.setOnClickListener(l);
        return v;
    }

    private String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    private String par() { return pr.getString("par", "BTCUSDT"); }
    private String tf() { return pr.getString("tf", "15m"); }
    private String modelo() { return pr.getString("modelo", Datos.ECONOMICO); }

    private void abrirPanel() {
        ScrollView sv = new ScrollView(this);
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(fondo(NEGRO, ORO_C, 18));
        sv.addView(c);

        LinearLayout tope = new LinearLayout(this); tope.setGravity(Gravity.CENTER_VERTICAL);
        TextView tit = texto("BITÁCORA · ANÁLISIS · v" + version(), 13, ORO_C, true); tit.setLetterSpacing(0.12f);
        tope.addView(tit, new LinearLayout.LayoutParams(0, -2, 1));
        TextView x = texto("✕", 20, GRIS, false); x.setPadding(dp(10), 0, dp(4), 0); x.setOnClickListener(v -> cerrarPanel());
        tope.addView(x);
        c.addView(tope);

        c.addView(margen(texto("Par", 12, GRIS, false), 10));
        HorizontalScrollView h1 = new HorizontalScrollView(this); h1.setHorizontalScrollBarEnabled(false);
        filaPares = new LinearLayout(this); h1.addView(filaPares); c.addView(h1);
        otroPar = new EditText(this);
        otroPar.setHint("Otro par de Binance, ej. DOGEUSDT"); otroPar.setHintTextColor(0xFF5F646B); otroPar.setTextColor(BLANCO); otroPar.setTextSize(14);
        otroPar.setSingleLine(true); otroPar.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        otroPar.setImeOptions(EditorInfo.IME_ACTION_DONE);
        otroPar.setBackground(fondo(0xFF1B1E23, BORDE, 10)); otroPar.setPadding(dp(12), dp(8), dp(12), dp(8));
        otroPar.setOnEditorActionListener((v, act, ev) -> { String t = v.getText().toString().trim().toUpperCase(Locale.ROOT).replace("/", ""); if (!t.isEmpty()) { pr.edit().putString("par", t).apply(); pintarChips(); } return false; });
        c.addView(margen(otroPar, 8));

        c.addView(margen(texto("Temporalidad", 12, GRIS, false), 10));
        filaTf = new LinearLayout(this); c.addView(filaTf);
        pintarChips();

        TextView gratis = boton("Analizar gratis", true, v -> analizarGratis());
        c.addView(margen(gratis, 14));
        TextView conClaude = boton("Que Claude mire la pantalla", false, v -> pedirClaude());
        c.addView(margen(conClaude, 8));
        LinearLayout fm = new LinearLayout(this); fm.setGravity(Gravity.CENTER_VERTICAL);
        precioClaude = texto("", 12, GRIS, false);
        fm.addView(precioClaude, new LinearLayout.LayoutParams(0, -2, 1));
        botonModelo = texto("", 12, ORO_C, true); botonModelo.setPadding(dp(8), dp(6), 0, dp(6));
        botonModelo.setOnClickListener(v -> { pr.edit().putString("modelo", Datos.ECONOMICO.equals(modelo()) ? Datos.FUERTE : Datos.ECONOMICO).apply(); pintarPrecio(); });
        fm.addView(botonModelo);
        c.addView(margen(fm, 4));
        pintarPrecio();

        resultado = new LinearLayout(this); resultado.setOrientation(LinearLayout.VERTICAL);
        c.addView(margen(resultado, 6));

        botonVoz = texto("", 13, ORO_C, true); botonVoz.setPadding(0, dp(8), 0, 0);
        botonVoz.setOnClickListener(v -> { pr.edit().putBoolean("voz", !vozActiva()).apply(); pintarVoz(); if (!vozActiva() && voz != null) voz.stop(); else hablar("Voz encendida"); });
        c.addView(margen(botonVoz, 6));
        pintarVoz();

        TextView nota = texto("Es una ayuda para decidir, no un consejo financiero. Nadie puede asegurar ganancias: la decisión y el riesgo son tuyos. Nunca toca tu cuenta de Binance.", 11, 0xFF7A8088, false);
        c.addView(margen(nota, 12));
        TextView ap = texto("Apagar burbuja", 13, GRIS, true); ap.setGravity(Gravity.CENTER); ap.setPadding(0, dp(10), 0, 0);
        ap.setOnClickListener(v -> apagar());
        c.addView(ap);

        DisplayMetrics m = getResources().getDisplayMetrics();
        pPanel = new WindowManager.LayoutParams(Math.min(m.widthPixels - dp(20), dp(420)), -2, tipoVentana(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT);
        pPanel.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pPanel.y = dp(40);
        pPanel.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN;
        sv.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1, -2));
        // alto máximo: 80 % de la pantalla
        sv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
            int max = (int) (m.heightPixels * 0.8);
            if (b - t > max && pPanel.height != max) { pPanel.height = max; try { wm.updateViewLayout(panel, pPanel); } catch (Exception ignored) { } }
        });
        panel = sv;
        wm.addView(panel, pPanel);
        // el último análisis se pinta DESPUÉS de tener el panel: antes, pintarlo volvía a abrir el panel sin fin (la traba de la 1.0.6 a la 1.0.8)
        String ultimo = pr.getString("ultimo", null);
        if (ultimo != null) try { pintarGuardado(new JSONObject(ultimo)); } catch (Exception ignored) { }
    }

    private View margen(View v, int arriba) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(arriba); v.setLayoutParams(lp); return v;
    }

    private void pintarChips() {
        if (filaPares == null) return;
        filaPares.removeAllViews(); filaTf.removeAllViews();
        boolean conocido = false;
        for (String[] p : PARES) {
            boolean a = p[1].equals(par()); conocido |= a;
            filaPares.addView(chip(p[0], a, v -> { pr.edit().putString("par", p[1]).apply(); otroPar.setText(""); pintarChips(); }));
        }
        if (!conocido) filaPares.addView(chip(par(), true, v -> { }));
        for (String t : TFS) filaTf.addView(chip(t, t.equals(tf()), v -> { pr.edit().putString("tf", t).apply(); pintarChips(); }));
    }

    private void pintarVoz() {
        if (botonVoz != null) botonVoz.setText(vozActiva() ? "🔊 Leer el resultado en voz alta: sí (tocá para apagar)" : "🔇 Leer el resultado en voz alta: no (tocá para encender)");
    }

    private void pintarPrecio() {
        if (precioClaude == null) return;
        boolean eco = Datos.ECONOMICO.equals(modelo());
        // estimado: ~2,300 tokens de entrada (captura reducida + instrucciones) y ~1,500 de salida
        double[] t = Datos.tarifa(modelo());
        double c = (2300 * t[0] + 1500 * t[1]) / 1e6;
        precioClaude.setText(String.format(Locale.US, "≈ $%.3f por toque · este mes $%.2f", c, pr.getFloat(claveMes(), 0f)));
        botonModelo.setText(eco ? "Económico (Haiku) ⇄" : "Fuerte (Opus) ⇄");
    }

    private static String claveMes() { return "gasto_" + new SimpleDateFormat("yyyyMM", Locale.US).format(new Date()); }

    // ---------------- análisis gratis ----------------

    private void analizarGratis() {
        if (ocupado) return;
        ocupado = true; bola.estado(ORO_C, true);
        final String par = par(), tf = tf(), twelve = pr.getString("twelve", "");
        mostrarCargando("Bajando velas de " + nombre(par) + " " + tf + "…");
        new Thread(() -> {
            try {
                List<Indicadores.Vela> v = Datos.velas(par, tf, twelve);
                Indicadores.Senal s = Indicadores.analizar(v);
                JSONObject g = new JSONObject().put("fuente", "gratis").put("par", nombre(par)).put("tf", tf)
                        .put("veredicto", s.veredicto).put("titulo", s.titulo()).put("precio", Indicadores.num(s.precio))
                        .put("soporte", Indicadores.num(s.soporte)).put("resistencia", Indicadores.num(s.resistencia))
                        .put("stop", Indicadores.num(s.stop)).put("objetivo", Indicadores.num(s.objetivo))
                        .put("razones", new JSONArray(s.razones)).put("hora", hora())
                        .put("extra", String.format(Locale.US, "RSI %.0f · EMA20 %s · EMA50 %s · EMA200 %s", s.rsi, Indicadores.num(s.ema20), Indicadores.num(s.ema50), Indicadores.num(s.ema200)));
                pr.edit().putString("ultimo", g.toString()).putString("contexto", nombre(par) + " " + tf + ": " + s.resumen()).apply();
                StringBuilder dicho = new StringBuilder(parHablado(nombre(par)) + ", " + tfHablado(tf) + ". " + s.titulo().replace("(solo Futuros)", "en Futuros") + ".");
                if (s.veredicto != Indicadores.ESPERA) dicho.append(" Stop en ").append(Indicadores.num(s.stop)).append(", objetivo en ").append(Indicadores.num(s.objetivo)).append(".");
                if (!s.razones.isEmpty()) dicho.append(" ").append(s.razones.get(0)).append(".");
                final String frase = dicho.toString();
                ui.post(() -> { ocupado = false; pintarGuardado(g); hablar(frase); });
            } catch (Exception e) {
                ui.post(() -> { ocupado = false; error("No pude analizar " + nombre(par), e.getMessage()); });
            }
        }).start();
    }

    private static String nombre(String par) { return Datos.ORO.equals(par) ? "Oro" : par.replace("USDT", "/USDT"); }

    private static String hora() { return new SimpleDateFormat("h:mm a", Locale.US).format(new Date()); }

    private void mostrarCargando(String t) {
        if (resultado == null) return;
        resultado.removeAllViews();
        resultado.addView(margen(texto(t, 13, GRIS, false), 8));
    }

    private void error(String t, String detalle) {
        bola.estado(ORO_C, false);
        mostrarAviso(ORO_C, t, detalle, null);
    }

    /** Pinta un resultado (gratis o de Claude). Si el panel está cerrado, lo abre para que lo veás encima de la gráfica. */
    private void pintarGuardado(JSONObject g) {
        int ver = g.optInt("veredicto", 0);
        int col = ver > 0 ? VERDE : ver < 0 ? ROJO : ORO_C;
        bola.estado(col, false);
        if (panel == null) abrirPanel();
        resultado.removeAllViews();
        LinearLayout caja = new LinearLayout(this); caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(12), dp(10), dp(12), dp(10));
        caja.setBackground(fondo(0xFF15181C, col, 12));
        String fuente = "claude".equals(g.optString("fuente")) ? "Claude miró tu pantalla" : "Análisis gratis con Binance";
        caja.addView(texto(fuente + " · " + g.optString("par") + " " + g.optString("tf") + " · " + g.optString("hora"), 11, GRIS, false));
        caja.addView(margen(texto(g.optString("titulo"), 20, col, true), 4));
        String res = g.optString("resumen", "");
        if (!res.isEmpty()) caja.addView(margen(texto(res, 14, BLANCO, false), 4));
        caja.addView(margen(texto("Precio " + g.optString("precio", "—") + "   ·   Soporte " + g.optString("soporte") + "   ·   Resistencia " + g.optString("resistencia"), 12, BLANCO, false), 8));
        if (ver != 0) caja.addView(margen(texto("Stop " + g.optString("stop") + "   ·   Objetivo " + g.optString("objetivo"), 13, col, true), 4));
        JSONArray r = g.optJSONArray("razones");
        if (r != null) for (int i = 0; i < r.length(); i++) caja.addView(margen(texto("• " + r.optString(i), 13, 0xFFD6D8DB, false), 4));
        String extra = g.optString("extra", "");
        if (!extra.isEmpty()) caja.addView(margen(texto(extra, 11, GRIS, false), 6));
        resultado.addView(caja);
        pintarPrecio();
    }

    private void mostrarAviso(int col, String titulo, String detalle, String pie) {
        if (panel == null) abrirPanel();
        resultado.removeAllViews();
        LinearLayout caja = new LinearLayout(this); caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(12), dp(10), dp(12), dp(10)); caja.setBackground(fondo(0xFF15181C, col, 12));
        caja.addView(texto(titulo, 15, col, true));
        if (detalle != null) caja.addView(margen(texto(detalle, 13, BLANCO, false), 4));
        if (pie != null) caja.addView(margen(texto(pie, 11, GRIS, false), 4));
        resultado.addView(caja);
    }

    // ---------------- «Que Claude mire» ----------------

    private void pedirClaude() {
        if (ocupado) return;
        if (pr.getString("claude", "").isEmpty()) {
            mostrarAviso(ORO_C, "Falta tu clave de Claude", "Abrí Bitácora Trader una vez: la burbuja toma la clave que ya pusiste en Ajustes › Tu equipo de IA.", null);
            return;
        }
        if (pantalla == null) {
            capturaPendiente = true;
            mostrarAviso(ORO_C, "Te voy a pedir permiso para ver la pantalla", "Escogé «Pantalla completa» (o la app de Binance). Solo se toma una foto cuando tocás este botón.", null);
            ui.postDelayed(() -> startActivity(new Intent(this, Permiso.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)), 600);
            return;
        }
        tomarCaptura();
    }

    private void iniciarProyeccion(int codigo, Intent datos) {
        try {
            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            proyeccion = mpm.getMediaProjection(codigo, datos);
            if (proyeccion == null) throw new Exception("Android no dio el permiso");
            proyeccion.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { ui.post(() -> { cerrarProyeccion(); primerPlano(false); }); }
            }, ui);
            Rect b = tamPantalla();
            lector = ImageReader.newInstance(b.width(), b.height(), PixelFormat.RGBA_8888, 2);
            // La pantalla virtual arranca SIN superficie: no se dibuja nada para la app hasta que toqués.
            pantalla = proyeccion.createVirtualDisplay("bitacora-burbuja", b.width(), b.height(), getResources().getDisplayMetrics().densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, fondo);
            if (capturaPendiente) { capturaPendiente = false; ui.postDelayed(this::tomarCaptura, 400); }
        } catch (Exception e) {
            cerrarProyeccion();
            error("No pude preparar la captura", e.getMessage());
        }
    }

    private Rect tamPantalla() {
        if (Build.VERSION.SDK_INT >= 30) return wm.getCurrentWindowMetrics().getBounds();
        DisplayMetrics m = new DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(m);
        return new Rect(0, 0, m.widthPixels, m.heightPixels);
    }

    private void cerrarProyeccion() {
        try { if (pantalla != null) pantalla.release(); } catch (Exception ignored) { }
        try { if (lector != null) lector.close(); } catch (Exception ignored) { }
        try { if (proyeccion != null) proyeccion.stop(); } catch (Exception ignored) { }
        pantalla = null; lector = null; proyeccion = null;
    }

    private int turnoCaptura;

    private void tomarCaptura() {
        if (pantalla == null || ocupado) return;
        ocupado = true;
        final int turno = ++turnoCaptura;
        // si en 7 segundos no hay foto, me rindo y te aviso (nunca se queda trabada)
        ui.postDelayed(() -> { if (turno == turnoCaptura && ocupado) terminarCaptura(turno, null, "La pantalla no mandó la imagen a tiempo. Probá otra vez."); }, 7000);
        final VirtualDisplay vd = pantalla; final ImageReader lr = lector;
        fondo.post(() -> {
            String err = null, b64 = null;
            try {
                for (int i = 0; i < 4; i++) { Image r = null; try { r = lr.acquireLatestImage(); } catch (Exception ignored) { } if (r == null) break; r.close(); }
                // Primero conecto la pantalla y DESPUÉS escondo la burbuja y el panel: ese cambio obliga a Android a
                // mandar una imagen nueva aunque la gráfica esté quieta (mercado cerrado). Antes era al revés y no llegaba nada.
                vd.setSurface(lr.getSurface());
                final java.util.concurrent.CountDownLatch listo = new java.util.concurrent.CountDownLatch(1);
                ui.post(() -> { if (bola != null) bola.setVisibility(View.INVISIBLE); if (panel != null) panel.setVisibility(View.INVISIBLE); listo.countDown(); });
                listo.await(1, java.util.concurrent.TimeUnit.SECONDS);
                Thread.sleep(350);
                Image im = null;
                long fin = System.currentTimeMillis() + 2500;
                while (true) {
                    try { im = lr.acquireLatestImage(); } catch (IllegalStateException ignored) { }
                    if (im != null || System.currentTimeMillis() > fin) break;
                    Thread.sleep(100);
                }
                try { vd.setSurface(null); } catch (Exception ignored) { } // deja de ver la pantalla al instante
                if (im == null) err = "Android no mandó la imagen de la pantalla. Si al dar el permiso escogiste «Una sola app», apagá la burbuja, encendela otra vez y escogé «Pantalla completa».";
                else {
                    try { b64 = aJpeg(aBitmap(im)); } finally { im.close(); }
                }
            } catch (Throwable t) {
                try { vd.setSurface(null); } catch (Exception ignored) { }
                err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            }
            final String e = err, foto = b64;
            ui.post(() -> terminarCaptura(turno, foto, e));
        });
    }

    private void terminarCaptura(int turno, String b64, String err) {
        if (turno != turnoCaptura || bola == null) return;
        turnoCaptura++; // lo que llegue tarde de esta captura se ignora
        bola.setVisibility(View.VISIBLE);
        if (panel != null) panel.setVisibility(View.VISIBLE);
        if (b64 == null) { ocupado = false; error("No pude tomar la captura", err); return; }
        bola.estado(ORO_C, true);
        mostrarCargando("Claude está mirando tu gráfica…");
        // ya no le paso a Claude los datos del último análisis gratis: podían ser de otro par (ej. BTC cuando mirabas DISUSDT)
        final String clave = pr.getString("claude", ""), modelo = modelo(), contexto = null, tfActual = tf(), twelve = pr.getString("twelve", "");
        new Thread(() -> {
            Datos.Opinion o = Datos.claude(clave, modelo, b64, contexto);
            // con el par que Claude leyó en tu pantalla, hago el análisis gratis de ESE par para compararlo
            String comparacion = "";
            if (o.r != null) {
                String parL = o.r.optString("par", "").toUpperCase(Locale.ROOT).replace("PERP", "").replaceAll("[^A-Z0-9]", "");
                String tfL = tfDe(o.r.optString("temporalidad", ""), tfActual);
                if (parL.matches("[A-Z0-9]{2,20}USDT")) {
                    try {
                        Indicadores.Senal sg = Indicadores.analizar(Datos.velas(parL, tfL, twelve));
                        comparacion = "Análisis gratis de " + nombre(parL) + " " + tfL + ": " + sg.titulo()
                                + String.format(Locale.US, " (RSI %.0f, tendencia %s)", sg.rsi, sg.tendencia);
                    } catch (Exception e) { comparacion = "No pude hacer el análisis gratis de " + nombre(parL) + ": " + e.getMessage(); }
                }
            }
            final String comp = comparacion;
            ui.post(() -> {
                ocupado = false;
                if (o.costo > 0) pr.edit().putFloat(claveMes(), (float) (pr.getFloat(claveMes(), 0f) + o.costo)).apply();
                if (o.error != null || o.r == null) { error("Claude no pudo", o.error); pintarPrecio(); return; }
                JSONObject r = o.r;
                if (!r.optBoolean("se_ve_grafica", true)) {
                    bola.estado(ORO_C, false);
                    mostrarAviso(ORO_C, "No veo una gráfica", r.optString("resumen"), String.format(Locale.US, "Costó $%.4f", o.costo));
                    hablar("No veo una gráfica en la pantalla.");
                    pintarPrecio(); return;
                }
                // si Claude leyó el par en la pantalla, lo dejo escogido para el análisis gratis
                String parLeido = r.optString("par", "").toUpperCase(Locale.ROOT).replace("PERP", "").replaceAll("[^A-Z0-9]", "");
                if (parLeido.matches("[A-Z0-9]{2,20}USDT")) { pr.edit().putString("par", parLeido).apply(); pintarChips(); }
                String v = r.optString("veredicto");
                int ver = "comprar".equals(v) ? 1 : "vender".equals(v) ? -1 : 0;
                try {
                    JSONObject g = new JSONObject().put("fuente", "claude").put("par", r.optString("par")).put("tf", r.optString("temporalidad"))
                            .put("veredicto", ver)
                            .put("titulo", (ver > 0 ? "Posible COMPRA" : ver < 0 ? "Posible VENTA (solo Futuros)" : "ESPERÁ") + "  ·  confianza " + r.optInt("confianza") + "/5")
                            .put("resumen", r.optString("resumen")).put("precio", r.optString("precio", r.optString("entrada")))
                            .put("soporte", r.optString("soporte")).put("resistencia", r.optString("resistencia"))
                            .put("stop", r.optString("stop")).put("objetivo", r.optString("objetivo"))
                            .put("razones", r.optJSONArray("razones")).put("hora", hora())
                            .put("extra", (comp.isEmpty() ? "" : comp + "\n") + String.format(Locale.US, "Tendencia %s · este análisis costó $%.4f", r.optString("tendencia"), o.costo));
                    pr.edit().putString("ultimo", g.toString()).apply();
                    pintarGuardado(g);
                    String dicho = parHablado(r.optString("par")) + ". " + (ver > 0 ? "Posible compra" : ver < 0 ? "Posible venta en Futuros" : "Esperá") + ", confianza " + r.optInt("confianza") + " de 5. " + r.optString("resumen");
                    if (ver != 0) dicho += " Stop en " + r.optString("stop") + ", objetivo en " + r.optString("objetivo") + ".";
                    hablar(dicho);
                } catch (Exception e) { error("Claude respondió raro", e.getMessage()); }
            });
        }).start();
    }

    private static Bitmap aBitmap(Image im) {
        Image.Plane pl = im.getPlanes()[0];
        ByteBuffer buf = pl.getBuffer();
        int ancho = im.getWidth(), alto = im.getHeight(), paso = pl.getPixelStride(), fila = pl.getRowStride();
        int extra = (fila - paso * ancho) / paso;
        Bitmap b = Bitmap.createBitmap(ancho + extra, alto, Bitmap.Config.ARGB_8888);
        b.copyPixelsFromBuffer(buf);
        return extra > 0 ? Bitmap.createBitmap(b, 0, 0, ancho, alto) : b;
    }

    /** Reduce la captura a 720 px de ancho (se ve nítida y gasta ~4 veces menos que la original). */
    private static String aJpeg(Bitmap b) {
        int w = Math.min(720, b.getWidth()), h = Math.round(b.getHeight() * (w / (float) b.getWidth()));
        Bitmap chica = Bitmap.createScaledBitmap(b, w, h, true);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        chica.compress(Bitmap.CompressFormat.JPEG, 82, o);
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }
}
