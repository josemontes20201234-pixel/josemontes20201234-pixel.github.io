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
    static final String ENCENDER = "encender", APAGAR = "apagar", CAPTURA_OK = "captura_ok", CAPTURA_NO = "captura_no", SUB_APAGAR = "sub_apagar";
    /** Si los subtítulos están encendidos (lo lee el botón del panel rápido). */
    static volatile boolean subActivo;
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

    // subtítulos (el botón «Bitácora Trader» del panel rápido)
    private boolean modoSub;
    private LinearLayout tira, tiraDetalle;
    private TextView tiraTexto, tiraCuenta;
    private WindowManager.LayoutParams pTira;
    private static final String PROTEGIDA = "PROTEGIDA";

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
        if (SUB_APAGAR.equals(a)) { apagarSub(); return START_NOT_STICKY; }
        boolean pideSub = i != null && i.getBooleanExtra("sub", false);
        if (pideSub) modoSub = true;
        primerPlano(false);
        if (!modoSub && bola == null) mostrarBola();
        if (pideSub && tira == null) encenderSub();
        if (CAPTURA_OK.equals(a)) {
            try { primerPlano(true); }
            catch (RuntimeException e) { capturaPendiente = false; error("Android no dejó ver la pantalla", e.getMessage()); return START_NOT_STICKY; }
            iniciarProyeccion(i.getIntExtra("codigo", Activity.RESULT_CANCELED), i.getParcelableExtra("datos"));
        } else if (CAPTURA_NO.equals(a)) {
            capturaPendiente = false;
            mostrarAviso(ORO_C, "Sin permiso no puedo ver la pantalla", modoSub ? "Los subtítulos con los precios del mercado sí siguen. Para que Claude mire, tocá «Mirar» y dale el permiso." : "El análisis gratis sí funciona sin ese permiso.", null);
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
                .setContentTitle(modoSub ? "Bitácora Trader: subtítulos encendidos" : "Burbuja de Bitácora encendida")
                .setContentText(modoSub ? "La pantalla no sale del teléfono. Solo cuando tocás «Mirar» se manda una foto a Claude." : conPantalla ? "Solo mira la pantalla cuando tocás «Que Claude mire»" : "No lee nada hasta que la tocás")
                .setStyle(new Notification.BigTextStyle().bigText(modoSub ? "Los subtítulos salen de los precios del mercado y se calculan en tu teléfono, gratis. La imagen de tu pantalla no sale del teléfono: solo cuando tocás «Mirar» se toma una foto y se manda a Claude con tu clave. Bitácora no toca tu app de trading ni opera por vos." : conPantalla ? "Solo mira la pantalla cuando tocás «Que Claude mire»" : "No lee nada hasta que la tocás"))
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Apagar", modoSub ? PendingIntent.getService(this, 2, new Intent(this, Burbuja.class).setAction(SUB_APAGAR), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT) : apagar).build())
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
        quitarTira();
        cerrarProyeccion();
        try { if (panel != null) wm.removeView(panel); } catch (Exception ignored) { }
        try { if (bola != null) wm.removeView(bola); } catch (Exception ignored) { }
        panel = null; bola = null;
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() { try { if (voz != null) voz.shutdown(); } catch (Exception ignored) { } cerrarProyeccion(); if (hiloCaptura != null) hiloCaptura.quitSafely(); super.onDestroy(); }

    private void estadoBola(int color, boolean ocupado) { if (bola != null) bola.estado(color, ocupado); }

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
        otroPar.setHint("Otro: DOGEUSDT, EUR/USD, AAPL…");
        otroPar.setOnEditorActionListener((v, act, ev) -> { String t = parDatos(v.getText().toString()); if (t != null) { pr.edit().putString("par", t).apply(); pintarChips(); } return false; });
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

    private static String claveDia() { return "miradas_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()); }
    private static String claveGastoDia() { return "gasto_dia_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()); }

    /** Lo que se escribe o se lee en la pantalla, convertido al símbolo para bajar velas:
     *  cripto → Binance (BTCUSDT); oro, plata, divisas y acciones → Twelve Data (XAU/USD, EUR/USD, AAPL). */
    static String parDatos(String escrito) { return Tamano.simboloDatos(escrito); }

    private static String claveMes() { return "gasto_" + new SimpleDateFormat("yyyyMM", Locale.US).format(new Date()); }

    // ---------------- análisis gratis ----------------

    private void analizarGratis() {
        if (ocupado) return;
        ocupado = true; estadoBola(ORO_C, true);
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
        if (modoSub && tiraDetalle != null) { tiraDetalle.removeAllViews(); tiraDetalle.addView(texto(t, 13, GRIS, false)); tiraDetalle.setVisibility(View.VISIBLE); }
        if (resultado == null) return;
        resultado.removeAllViews();
        resultado.addView(margen(texto(t, 13, GRIS, false), 8));
    }

    private void error(String t, String detalle) {
        estadoBola(ORO_C, false);
        mostrarAviso(ORO_C, t, detalle, null);
    }

    /** Pinta un resultado (gratis o de Claude). Si el panel está cerrado, lo abre para que lo veás encima de la gráfica. */
    private void pintarGuardado(JSONObject g) {
        int ver = g.optInt("veredicto", 0);
        int col = ver > 0 ? VERDE : ver < 0 ? ROJO : ORO_C;
        estadoBola(col, false);
        if (modoSub && tira != null) { pintarEnTira(g); if (panel == null) return; }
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
        String sc = g.optString("se_cae_si", "");
        if (!sc.isEmpty()) caja.addView(margen(texto("La idea se cae si: " + sc, 13, BLANCO, false), 6));
        if ("claude".equals(g.optString("fuente"))) caja.addView(margen(numeros(g), 8));
        String extra = g.optString("extra", "");
        if (!extra.isEmpty()) caja.addView(margen(texto(extra, 11, GRIS, false), 6));
        resultado.addView(caja);
        pintarPrecio();
    }

    private void mostrarAviso(int col, String titulo, String detalle, String pie) {
        if (modoSub && tiraDetalle != null) {
            tiraDetalle.removeAllViews();
            tiraDetalle.addView(texto(titulo, 14, col, true));
            if (detalle != null) tiraDetalle.addView(margen(texto(detalle, 13, BLANCO, false), 2));
            if (pie != null) tiraDetalle.addView(margen(texto(pie, 11, GRIS, false), 2));
            tiraDetalle.setVisibility(View.VISIBLE);
            if (panel == null) return;
        }
        if (panel == null) abrirPanel();
        resultado.removeAllViews();
        LinearLayout caja = new LinearLayout(this); caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(12), dp(10), dp(12), dp(10)); caja.setBackground(fondo(0xFF15181C, col, 12));
        caja.addView(texto(titulo, 15, col, true));
        if (detalle != null) caja.addView(margen(texto(detalle, 13, BLANCO, false), 4));
        if (pie != null) caja.addView(margen(texto(pie, 11, GRIS, false), 4));
        resultado.addView(caja);
    }

    // ---------------- subtítulos ----------------

    private void encenderSub() {
        subActivo = true;
        mostrarTira();
        ui.removeCallbacks(ciclo);
        ui.post(ciclo);
        avisarMosaico();
    }

    private void apagarSub() {
        modoSub = false; subActivo = false;
        ui.removeCallbacks(ciclo);
        quitarTira();
        cerrarProyeccion();
        avisarMosaico();
        if (bola == null) { if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE); else stopForeground(true); stopSelf(); }
        else primerPlano(false);
    }

    private void avisarMosaico() {
        try { android.service.quicksettings.TileService.requestListeningState(this, new android.content.ComponentName(this, Mosaico.class)); } catch (Exception ignored) { }
    }

    private void quitarTira() {
        try { if (tira != null) wm.removeView(tira); } catch (Exception ignored) { }
        tira = null; tiraDetalle = null; tiraTexto = null; tiraCuenta = null;
    }

    private TextView botonChico(String t, boolean principal, View.OnClickListener l) {
        TextView v = texto(t, 13, principal ? 0xFF0F1114 : BLANCO, true);
        v.setGravity(Gravity.CENTER); v.setPadding(dp(10), dp(6), dp(10), dp(6));
        v.setBackground(fondo(principal ? ORO_C : 0xFF1B1E23, principal ? 0 : BORDE, 14));
        v.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(6); v.setLayoutParams(lp);
        return v;
    }

    /** La tira de subtítulos: una o dos líneas, se arrastra hacia arriba o abajo, y no tapa los botones de comprar y vender
     *  (arranca arriba, debajo de la barra del teléfono). Los toques fuera de la tira pasan a tu app de trading. */
    @SuppressLint("ClickableViewAccessibility")
    private void mostrarTira() {
        if (tira != null) return;
        tira = new LinearLayout(this); tira.setOrientation(LinearLayout.VERTICAL);
        tira.setPadding(dp(12), dp(8), dp(8), dp(8));
        tira.setBackground(fondo(0xE60F1114, ORO_C, 14));
        LinearLayout fila = new LinearLayout(this); fila.setGravity(Gravity.CENTER_VERTICAL);
        tiraTexto = texto("Bitácora: leyendo el mercado de " + nombre(par()) + " " + tf() + "…", 15, BLANCO, false);
        tiraTexto.setMaxLines(2); tiraTexto.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tiraTexto.setShadowLayer(3, 0, 1, 0xFF000000);
        fila.addView(tiraTexto, new LinearLayout.LayoutParams(0, -2, 1));
        fila.addView(botonChico("Mirar", true, v -> pedirClaude()));
        fila.addView(botonChico("⋯", false, v -> alternarPanel()));
        fila.addView(botonChico("✕", false, v -> apagarSub()));
        tira.addView(fila);
        tiraCuenta = texto("", 11, GRIS, false);
        tira.addView(margen(tiraCuenta, 2));
        tiraDetalle = new LinearLayout(this); tiraDetalle.setOrientation(LinearLayout.VERTICAL); tiraDetalle.setVisibility(View.GONE);
        tira.addView(margen(tiraDetalle, 6));
        pintarCuentaTira();
        DisplayMetrics m = getResources().getDisplayMetrics();
        pTira = new WindowManager.LayoutParams(m.widthPixels - dp(16), -2, tipoVentana(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        pTira.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pTira.y = pr.getInt("sub_y", (int) (m.heightPixels * 0.09));
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        tiraTexto.setOnTouchListener(new View.OnTouchListener() {
            float y0r; int y0; boolean movio;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: y0r = e.getRawY(); y0 = pTira.y; movio = false; return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawY() - y0r) > slop) movio = true;
                        if (movio) { pTira.y = Math.max(0, y0 + (int) (e.getRawY() - y0r)); try { wm.updateViewLayout(tira, pTira); } catch (Exception ignored) { } }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (movio) pr.edit().putInt("sub_y", pTira.y).apply();
                        else if (tiraDetalle != null) { // tocar el texto muestra u oculta lo último que dijo Claude
                            boolean ver = tiraDetalle.getVisibility() != View.VISIBLE && tiraDetalle.getChildCount() > 0;
                            tiraDetalle.setVisibility(ver ? View.VISIBLE : View.GONE);
                            tiraTexto.setMaxLines(ver ? 6 : 2);
                        }
                        return true;
                }
                return false;
            }
        });
        wm.addView(tira, pTira);
    }

    private void pintarCuentaTira() {
        if (tiraCuenta == null) return;
        tiraCuenta.setText(String.format(Locale.US, "Gratis, con precios del mercado · Claude solo al tocar «Mirar»: hoy %d de %d, $%.3f",
                pr.getInt(claveDia(), 0), pr.getInt("tope_dia", 10), pr.getFloat(claveGastoDia(), 0f)));
    }

    /** Cada minuto (cada 2 con Twelve Data, que da 8 consultas por minuto gratis) recalcula en el teléfono. Gratis. */
    private final Runnable ciclo = new Runnable() {
        @Override public void run() {
            if (!modoSub || tira == null) return;
            tickGratis();
            ui.postDelayed(this, par().contains("/") || par().matches("[A-Z]{1,5}") ? 120_000 : 60_000);
        }
    };

    private void tickGratis() {
        final String par = par(), tf = tf(), twelve = pr.getString("twelve", "");
        new Thread(() -> {
            String linea;
            try {
                List<Indicadores.Vela> v = Datos.velas(par, tf, twelve);
                linea = Subtitulo.linea(nombre(par), tf, v, Indicadores.analizar(v));
            } catch (Exception e) {
                linea = "No pude leer " + nombre(par) + ": " + e.getMessage();
            }
            final String l = linea;
            ui.post(() -> { if (tiraTexto != null) tiraTexto.setText(l); });
        }).start();
    }

    private void pintarEnTira(JSONObject g) {
        if (tiraDetalle == null) return;
        int ver = g.optInt("veredicto", 0);
        int col = ver > 0 ? VERDE : ver < 0 ? ROJO : ORO_C;
        tiraDetalle.removeAllViews();
        boolean claude = "claude".equals(g.optString("fuente"));
        tiraDetalle.addView(texto((claude ? "Claude miró " : "Análisis gratis ") + g.optString("par") + " " + g.optString("tf") + " · " + g.optString("hora"), 11, GRIS, false));
        tiraDetalle.addView(margen(texto(g.optString("titulo"), 16, col, true), 2));
        String res = g.optString("resumen", "");
        if (!res.isEmpty()) tiraDetalle.addView(margen(texto(res, 13, BLANCO, false), 2));
        String sc = g.optString("se_cae_si", "");
        if (!sc.isEmpty()) tiraDetalle.addView(margen(texto("La idea se cae si: " + sc, 13, BLANCO, false), 2));
        if (claude) tiraDetalle.addView(margen(numeros(g), 6));
        tiraDetalle.addView(margen(texto("Es una lectura, no una orden. Vos decidís y tocás comprar o vender en tu app.", 11, GRIS, false), 6));
        tiraDetalle.setVisibility(View.VISIBLE);
        if (tiraTexto != null) { tiraTexto.setText(g.optString("titulo") + (res.isEmpty() ? "" : ". " + res)); tiraTexto.setMaxLines(6); }
        pintarCuentaTira();
    }

    private JSONObject plan() {
        try { return new JSONObject(pr.getString("plan", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    /** Los números listos para copiar. El tamaño y los dólares salen de la calculadora (Tamano), no del texto de Claude.
     *  Si no hay entrada clara, no hay números. */
    private View numeros(JSONObject g) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        int ver = g.optInt("veredicto", 0);
        double e = Tamano.numero(g.optString("entrada", g.optString("precio"))), st = Tamano.numero(g.optString("stop")), ob = Tamano.numero(g.optString("objetivo"));
        if (ver == 0 || Double.isNaN(e) || Double.isNaN(st)) return c;
        Tamano.Resultado t = Tamano.calcular(plan(), g.optString("par_leido", g.optString("par")), ver > 0, e, st, ob);
        if (t.cabe) c.addView(texto(String.format(Locale.US, "Si toca el stop perdés −$%.2f", t.perdida), 18, ROJO, true));
        c.addView(filaCopiar("Entrada", Indicadores.num(e)));
        c.addView(filaCopiar("Stop", Indicadores.num(st)));
        if (!Double.isNaN(ob)) c.addView(filaCopiar("Objetivo", Indicadores.num(ob)));
        if (t.cabe) {
            c.addView(filaCopiar("Tamaño (" + t.unidad + ")", stripCeros(t.unidades)));
            c.addView(margen(texto(String.format(Locale.US, "Margen $%.2f a 1:%d%s", t.margen, t.lev, t.ganancia > 0 ? String.format(Locale.US, " · si llega al objetivo ganás $%.2f", t.ganancia) : ""), 12, GRIS, false), 2));
            if (!t.mensaje.isEmpty()) c.addView(margen(texto(t.mensaje, 12, ORO_C, false), 2));
            final Tamano.Resultado tt = t;
            c.addView(margen(boton("Anotar en el diario", false, v -> anotar(g, ver > 0, e, st, tt)), 8));
        } else c.addView(margen(texto(t.mensaje, 13, ORO_C, true), 4));
        return c;
    }

    private static String stripCeros(double x) {
        String t = String.format(Locale.US, "%.8f", x);
        t = t.replaceAll("0+$", ""); return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }

    private View filaCopiar(String nombre, String valor) {
        LinearLayout f = new LinearLayout(this); f.setGravity(Gravity.CENTER_VERTICAL);
        f.addView(texto(nombre, 13, GRIS, false), new LinearLayout.LayoutParams(0, -2, 1));
        f.addView(texto(valor, 15, BLANCO, true));
        f.addView(botonChico("copiar", false, v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(nombre, valor));
            ((TextView) v).setText("✓");
            ui.postDelayed(() -> ((TextView) v).setText("copiar"), 1500);
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(4); f.setLayoutParams(lp);
        return f;
    }

    /** Abre Bitácora y deja la operación anotada en el Diario (abierta, sin resultado). No toca tu app de trading. */
    private void anotar(JSONObject g, boolean largo, double e, double st, Tamano.Resultado t) {
        try {
            JSONObject p = plan();
            boolean capital = "capital".equals(p.optString("broker"));
            JSONObject op = new JSONObject()
                .put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()))
                .put("pair", t.id).put("mkt", capital ? "fut" : "spot").put("side", largo ? "long" : "short")
                .put("amt", Math.round(t.margen * 100) / 100.0).put("lev", t.lev).put("entry", e).put("stop", st)
                .put("pat", "").put("why", "Lectura de Claude en la burbuja: " + g.optString("resumen") + " · " + stripCeros(t.unidades) + " " + t.unidad)
                .put("mood", "Tranquilo").put("rules", "si").put("pnl", JSONObject.NULL)
                .put("broker", capital ? "capital" : "binance").put("cuenta", p.optString("cuenta", "demo"));
            startActivity(new Intent(this, Main.class).putExtra("anotar", op.toString()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Exception ex) { mostrarAviso(ORO_C, "No pude anotarla", ex.getMessage(), null); }
    }

    /** Si casi toda la imagen está negra, la app de trading protege su pantalla (FLAG_SECURE). */
    private static boolean protegida(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(), negros = 0, total = 0;
        for (int y = h / 10; y < h * 9 / 10; y += Math.max(1, h / 60))
            for (int x = 0; x < w; x += Math.max(1, w / 40)) {
                int c = b.getPixel(x, y); total++;
                if (((c >> 16) & 0xFF) < 8 && ((c >> 8) & 0xFF) < 8 && (c & 0xFF) < 8) negros++;
            }
        return total > 0 && negros > total * 0.98;
    }

    // ---------------- «Que Claude mire» ----------------

    private void pedirClaude() {
        if (ocupado) return;
        if (pr.getString("claude", "").isEmpty()) {
            mostrarAviso(ORO_C, "Falta tu clave de Claude", "Abrí Bitácora Trader una vez: la burbuja toma la clave que ya pusiste en Ajustes › Tu equipo de IA.", null);
            return;
        }
        int tope = pr.getInt("tope_dia", 10);
        if (pr.getInt(claveDia(), 0) >= tope) {
            mostrarAviso(ORO_C, "Ya usaste tus " + tope + " miradas de Claude de hoy", String.format(Locale.US, "Hoy gastaste $%.3f. Mañana se vuelven a poner. Los subtítulos gratis siguen.", pr.getFloat(claveGastoDia(), 0f)), null);
            return;
        }
        if (pantalla == null) {
            capturaPendiente = true;
            mostrarAviso(ORO_C, "Te voy a pedir permiso para ver la pantalla", "Escogé «Pantalla completa». Solo se toma una foto cuando tocás este botón, y esa foto es lo único que sale del teléfono.", null);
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
                @Override public void onStop() { ui.post(() -> { cerrarProyeccion(); if (bola != null || modoSub) primerPlano(false); }); }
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
                ui.post(() -> { if (bola != null) bola.setVisibility(View.INVISIBLE); if (panel != null) panel.setVisibility(View.INVISIBLE); if (tira != null) tira.setVisibility(View.INVISIBLE); listo.countDown(); });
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
                    try { Bitmap bm = aBitmap(im); if (protegida(bm)) err = PROTEGIDA; else b64 = aJpeg(bm); } finally { im.close(); }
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
        if (turno != turnoCaptura || (bola == null && tira == null)) return;
        turnoCaptura++; // lo que llegue tarde de esta captura se ignora
        if (bola != null) bola.setVisibility(View.VISIBLE);
        if (panel != null) panel.setVisibility(View.VISIBLE);
        if (tira != null) tira.setVisibility(View.VISIBLE);
        if (PROTEGIDA.equals(err)) {
            ocupado = false;
            mostrarAviso(ORO_C, "Esa app no deja ver su pantalla", "La app de trading protege su pantalla y Android me la da en negro. No le doy la vuelta: te muestro lo que dicen los precios del mercado de " + nombre(par()) + ". No se gastó nada.", null);
            if (!modoSub) ui.postDelayed(this::analizarGratis, 1500);
            return;
        }
        if (b64 == null) { ocupado = false; error("No pude tomar la captura", err); return; }
        pr.edit().putInt(claveDia(), pr.getInt(claveDia(), 0) + 1).apply();
        estadoBola(ORO_C, true);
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
                if (o.costo > 0) pr.edit().putFloat(claveMes(), (float) (pr.getFloat(claveMes(), 0f) + o.costo)).putFloat(claveGastoDia(), (float) (pr.getFloat(claveGastoDia(), 0f) + o.costo)).apply();
                pintarCuentaTira();
                if (o.error != null || o.r == null) { error("Claude no pudo", o.error); pintarPrecio(); return; }
                JSONObject r = o.r;
                if (!r.optBoolean("se_ve_grafica", true)) {
                    estadoBola(ORO_C, false);
                    mostrarAviso(ORO_C, "No veo una gráfica", r.optString("resumen"), String.format(Locale.US, "Costó $%.4f", o.costo));
                    hablar("No veo una gráfica en la pantalla.");
                    pintarPrecio(); return;
                }
                // si Claude leyó el par en la pantalla, lo dejo escogido para el análisis gratis
                String parLeido = parDatos(r.optString("par", ""));
                if (parLeido != null) { pr.edit().putString("par", parLeido).apply(); pintarChips(); }
                String v = r.optString("veredicto");
                int ver = "comprar".equals(v) ? 1 : "vender".equals(v) ? -1 : 0;
                try {
                    JSONObject g = new JSONObject().put("fuente", "claude").put("par", r.optString("par")).put("tf", r.optString("temporalidad"))
                            .put("veredicto", ver)
                            .put("titulo", (ver > 0 ? "Se ve una posible compra" : ver < 0 ? "Se ve una posible venta" : "No hay entrada clara") + (ver != 0 ? "  ·  confianza " + r.optInt("confianza") + "/5" : ""))
                            .put("se_cae_si", r.optString("se_cae_si", "")).put("entrada", r.optString("entrada")).put("par_leido", r.optString("par")).put("costo", o.costo)
                            .put("resumen", r.optString("resumen")).put("precio", r.optString("precio", r.optString("entrada")))
                            .put("soporte", r.optString("soporte")).put("resistencia", r.optString("resistencia"))
                            .put("stop", r.optString("stop")).put("objetivo", r.optString("objetivo"))
                            .put("razones", r.optJSONArray("razones")).put("hora", hora())
                            .put("extra", (comp.isEmpty() ? "" : comp + "\n") + String.format(Locale.US, "Tendencia %s · este análisis costó $%.4f", r.optString("tendencia"), o.costo));
                    pr.edit().putString("ultimo", g.toString()).apply();
                    pintarGuardado(g);
                    String dicho = parHablado(r.optString("par")) + ". " + (ver > 0 ? "Se ve una posible compra" : ver < 0 ? "Se ve una posible venta" : "No hay entrada clara") + ". " + r.optString("resumen");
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
