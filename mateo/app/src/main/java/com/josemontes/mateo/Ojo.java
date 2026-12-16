package com.josemontes.mateo;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Locale;

/**
 * La burbuja de Mateo. Mientras está encendida tiene permiso de ver la pantalla, pero solo toma una captura
 * cuando Jose toca la burbuja (o la deja apretada para preguntar con voz). La respuesta sale escrita y en voz.
 */
public class Ojo extends Service {
    static volatile boolean encendido = false;
    private static final String CANAL = "mateo";
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private TextView burbuja;
    private WindowManager.LayoutParams lpB, lpP;
    private LinearLayout panel;
    private TextView panelTexto;
    private MediaProjection mp;
    private VirtualDisplay vd;
    private ImageReader lector;
    private int ancho, alto;
    private TextToSpeech voz;
    private boolean vozLista, ocupado;
    private SpeechRecognizer oido;
    private final ArrayList<String[]> historial = new ArrayList<>();
    private float d;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CANAL) == null) {
            NotificationChannel ch = new NotificationChannel(CANAL, "Burbuja de Zeus", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent abrir = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_noti)
                .setContentTitle("La burbuja de Zeus está encendida")
                .setContentText("Tocá la burbuja dorada para que mire tu pantalla")
                .setContentIntent(abrir).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(9, n);

        if (mp == null && intent != null && intent.hasExtra("datos")) {
            MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
            Intent datos = intent.getParcelableExtra("datos");
            try { mp = m.getMediaProjection(intent.getIntExtra("codigo", 0), datos); } catch (Exception e) { mp = null; }
            if (mp == null) { stopSelf(); return START_NOT_STICKY; }
            mp.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { h.post(Ojo.this::stopSelf); }
            }, h);
            prepararCaptura();
        }
        if (mp == null) { stopSelf(); return START_NOT_STICKY; }
        if (burbuja == null) mostrarBurbuja();
        if (voz == null) voz = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                int r = voz.setLanguage(new Locale("es", "US"));
                if (r < 0) voz.setLanguage(new Locale("es"));
                voz.setSpeechRate(1.05f);
                vozLista = true;
            }
        });
        encendido = true;
        return START_NOT_STICKY;
    }

    private void prepararCaptura() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        int w = m.widthPixels, hh = m.heightPixels;
        float esc = Math.min(1f, 720f / w); // se ve igual de bien y gasta menos
        ancho = Math.round(w * esc);
        alto = Math.round(hh * esc);
        lector = ImageReader.newInstance(ancho, alto, PixelFormat.RGBA_8888, 2);
        vd = mp.createVirtualDisplay("mateo", ancho, alto, m.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, lector.getSurface(), null, h);
    }

    /* ---------- burbuja y panel ---------- */
    /** Los colores de la paleta escogida en Zeus (Ajustes › Colores). */
    private Paleta pal() { return Paleta.porId(Red.prefs(this).getString("paleta", "lima")); }

    private void mostrarBurbuja() {
        Paleta pa = pal();
        wm = getSystemService(WindowManager.class);
        d = getResources().getDisplayMetrics().density;
        int tam = (int) (58 * d);
        burbuja = new TextView(this);
        burbuja.setText("Z");
        burbuja.setTextSize(26);
        burbuja.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        burbuja.setTextColor(pa.fondo);
        burbuja.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{pa.brillo, pa.acento});
        g.setShape(GradientDrawable.OVAL);
        g.setStroke((int) (2 * d), pa.fondo);
        burbuja.setBackground(g);
        burbuja.setElevation(10 * d);
        if (android.os.Build.VERSION.SDK_INT >= 28) { burbuja.setOutlineAmbientShadowColor(pa.acento); burbuja.setOutlineSpotShadowColor(pa.acento); }
        lpB = new WindowManager.LayoutParams(tam, tam, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        lpB.gravity = Gravity.TOP | Gravity.START;
        int an = getResources().getDisplayMetrics().widthPixels, al = getResources().getDisplayMetrics().heightPixels;
        lpB.x = Red.prefs(this).getInt("bx", an - tam - (int) (10 * d));
        lpB.y = Red.prefs(this).getInt("by", (int) (al * 0.4));
        burbuja.setOnTouchListener(new View.OnTouchListener() {
            int x0, y0; float tx, ty; boolean movio, largo;
            final Runnable alApretar = () -> { largo = true; burbuja.setAlpha(1f); preguntarConVoz(); };
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        x0 = lpB.x; y0 = lpB.y; tx = e.getRawX(); ty = e.getRawY(); movio = false; largo = false;
                        v.setAlpha(0.8f);
                        h.postDelayed(alApretar, 550);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - tx), dy = (int) (e.getRawY() - ty);
                        if (!movio && (Math.abs(dx) > 14 || Math.abs(dy) > 14)) { movio = true; h.removeCallbacks(alApretar); }
                        if (movio) { lpB.x = x0 + dx; lpB.y = y0 + dy; wm.updateViewLayout(burbuja, lpB); }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        h.removeCallbacks(alApretar);
                        v.setAlpha(1f);
                        if (movio) {
                            int w = getResources().getDisplayMetrics().widthPixels;
                            lpB.x = (lpB.x + tam / 2 < w / 2) ? (int) (6 * d) : w - tam - (int) (6 * d);
                            wm.updateViewLayout(burbuja, lpB);
                            Red.prefs(Ojo.this).edit().putInt("bx", lpB.x).putInt("by", lpB.y).apply();
                        } else if (!largo && e.getAction() == MotionEvent.ACTION_UP) {
                            mirar("");
                        }
                        return true;
                }
                return false;
            }
        });
        try { wm.addView(burbuja, lpB); } catch (Exception e) { stopSelf(); }
    }

    private void armarPanel() {
        Paleta pa = pal();
        if (panel != null) return;
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * d);
        panel.setPadding(p, p, p, (int) (10 * d));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Paleta.conAlfa(pa.fondo, 0xF2));
        g.setCornerRadius(20 * d);
        g.setStroke((int) (1.5f * d), pa.acento);
        panel.setBackground(g);
        panel.setElevation(12 * d);

        TextView quien = new TextView(this);
        quien.setText("Zeus");
        quien.setTextColor(pa.brillo);
        quien.setTextSize(16);
        quien.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        panel.addView(quien);

        panelTexto = new TextView(this);
        panelTexto.setTextColor(pa.texto);
        panelTexto.setTextSize(16);
        panelTexto.setLineSpacing(0, 1.15f);
        ScrollView sv = new ScrollView(this);
        sv.addView(panelTexto);
        panel.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.END);
        fila.addView(botonPanel("🎤 Preguntar", v -> preguntarConVoz()));
        fila.addView(botonPanel("🔇 Callar", v -> { if (voz != null) voz.stop(); }));
        fila.addView(botonPanel("✕", v -> cerrarPanel()));
        panel.addView(fila);

        int an = getResources().getDisplayMetrics().widthPixels, al = getResources().getDisplayMetrics().heightPixels;
        lpP = new WindowManager.LayoutParams(an - (int) (24 * d), (int) (al * 0.36), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lpP.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lpP.y = (int) (24 * d);
    }

    private TextView botonPanel(String t, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t);
        b.setTextColor(pal().brillo);
        b.setTextSize(15);
        int p = (int) (12 * d);
        b.setPadding(p, (int) (10 * d), p, (int) (6 * d));
        b.setOnClickListener(l);
        return b;
    }

    private void mostrarPanel(String t) {
        armarPanel();
        panelTexto.setText(t);
        if (panel.getParent() == null) try { wm.addView(panel, lpP); } catch (Exception ignored) { }
        panel.setVisibility(View.VISIBLE);
    }

    private void cerrarPanel() {
        if (voz != null) voz.stop();
        if (panel != null && panel.getParent() != null) try { wm.removeView(panel); } catch (Exception ignored) { }
    }

    /* ---------- voz: preguntar ---------- */
    private void preguntarConVoz() {
        if (ocupado) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED || !SpeechRecognizer.isRecognitionAvailable(this)) {
            mostrarPanel("Para preguntarme con tu voz, abrí la app de Zeus y dale permiso al micrófono.");
            return;
        }
        if (voz != null) voz.stop();
        mostrarPanel("Te escucho… 🎤");
        if (oido == null) oido = SpeechRecognizer.createSpeechRecognizer(this);
        oido.setRecognitionListener(new RecognitionListener() {
            @Override public void onResults(Bundle r) {
                ArrayList<String> t = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String q = (t != null && !t.isEmpty()) ? t.get(0) : "";
                if (q.isEmpty()) mostrarPanel("No te entendí. Dejá apretada la burbuja y probá otra vez.");
                else if (!ordenParaElTelefono(q)) mirar(q);
            }
            @Override public void onError(int e) { mostrarPanel("No te escuché bien. Dejá apretada la burbuja y probá otra vez."); }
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
        oido.startListening(i);
    }

    /** «abrí Spotify y poné…»: si el control del teléfono está activado, la orden se la lleva Control (no se toma captura). */
    private boolean ordenParaElTelefono(String q) {
        Control c = Control.activo;
        if (c == null || !ReglasControl.pareceOrden(q)) return false;
        String rapida = ReglasControl.ordenLocal(q);
        if (rapida != null) { cerrarPanel(); String t = c.ordenRapida(rapida); if (!t.startsWith("Abriendo") && !"Listo.".equals(t)) mostrarPanel(t); return true; }
        cerrarPanel();
        String no = c.empezar(q);
        if (no != null) mostrarPanel(no);
        return true;
    }

    /* ---------- mirar: captura + pregunta → Mateo ---------- */
    private void mirar(String pregunta) {
        if (ocupado) return;
        ocupado = true;
        if (voz != null) voz.stop();
        // se esconde todo lo de Mateo para que no salga en la captura
        burbuja.setVisibility(View.INVISIBLE);
        if (panel != null && panel.getParent() != null) try { wm.removeView(panel); } catch (Exception ignored) { }
        h.postDelayed(() -> tomar(pregunta, 0), 380);
    }

    private void tomar(String pregunta, int intento) {
        Bitmap bm = null;
        Image img = null;
        try {
            img = lector.acquireLatestImage();
            if (img != null) bm = aBitmap(img);
        } catch (Exception ignored) {
        } finally { if (img != null) img.close(); }
        if (bm == null && intento < 4) { h.postDelayed(() -> tomar(pregunta, intento + 1), 200); return; }
        burbuja.setVisibility(View.VISIBLE);
        if (bm == null) { ocupado = false; mostrarPanel("No pude ver la pantalla. Probá otra vez."); return; }
        mostrarPanel(pregunta.isEmpty() ? "Mirando tu pantalla… 👀" : "«" + pregunta + "»\n\nMirando… 👀");
        final Bitmap foto = bm;
        new Thread(() -> {
            String texto;
            try {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                foto.compress(Bitmap.CompressFormat.JPEG, 72, o);
                foto.recycle();
                JSONObject c = new JSONObject();
                c.put("imagen", Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP));
                c.put("pregunta", pregunta);
                JSONArray hist = new JSONArray();
                synchronized (historial) {
                    for (String[] x : historial) hist.put(new JSONObject().put("de", x[0]).put("texto", x[1]));
                }
                c.put("historial", hist);
                JSONObject r = Red.post(this, "/ojo", c);
                if (r.has("texto")) {
                    texto = r.optString("texto");
                    synchronized (historial) {
                        historial.add(new String[]{"jose", pregunta.isEmpty() ? "(Le mostré esta pantalla)" : pregunta});
                        historial.add(new String[]{"mateo", texto});
                        while (historial.size() > 6) historial.remove(0);
                    }
                } else texto = "Ups: " + r.optString("error", "algo falló") + ".";
            } catch (Exception e) { texto = "Ups, algo falló. Probá otra vez."; }
            final String t = texto;
            h.post(() -> {
                ocupado = false;
                mostrarPanel(t);
                if (vozLista) voz.speak(t, TextToSpeech.QUEUE_FLUSH, null, "mateo");
            });
        }).start();
    }

    private Bitmap aBitmap(Image img) {
        Image.Plane pl = img.getPlanes()[0];
        ByteBuffer buf = pl.getBuffer();
        int ps = pl.getPixelStride(), rs = pl.getRowStride();
        int anchoConRelleno = rs / ps;
        Bitmap b = Bitmap.createBitmap(anchoConRelleno, img.getHeight(), Bitmap.Config.ARGB_8888);
        b.copyPixelsFromBuffer(buf);
        if (anchoConRelleno == img.getWidth()) return b;
        Bitmap c = Bitmap.createBitmap(b, 0, 0, img.getWidth(), img.getHeight());
        b.recycle();
        return c;
    }

    @Override
    public void onDestroy() {
        encendido = false;
        cerrarPanel();
        if (burbuja != null && wm != null) try { wm.removeView(burbuja); } catch (Exception ignored) { }
        burbuja = null;
        if (oido != null) oido.destroy();
        if (voz != null) voz.shutdown();
        if (vd != null) vd.release();
        if (lector != null) lector.close();
        if (mp != null) try { mp.stop(); } catch (Exception ignored) { }
        mp = null;
        super.onDestroy();
    }
}
