package com.josemontes.mateo;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;

/** Pantalla de Zeus (antes Mateo): hablarle, escuchar el resumen, lo de hoy con mensajes listos, ajustes y la burbuja que mira la pantalla. */
public class MainActivity extends Activity {
    static final int PEDIR_PANTALLA = 41, ESCUCHAR = 51, PERMISOS_BURBUJA = 7, PERMISOS_ZEUS = 8, PERMISO_MICRO = 9;
    // Paleta Cyber Lime: casi negro verde, verdes de fondo, lima neón y un blanco verdoso para leer
    static final int FONDO = 0xFF0B1405, BOSQUE = 0xFF1F3D0D, MUSGO = 0xFF4A7C0E, LIMA2 = 0xFF8FD728, LIMA = 0xFFC7F45B, CLARO = 0xFFEAFED6,
            TARJETA = 0xFF13240A, SUAVE = 0xCCEAFED6, TENUE = 0x99EAFED6;

    private TextView estado, gasto, respuesta, resumen, pendienteTxt, horaTxt, saludo, pregunta, dia;
    private LinearLayout pendienteCaja, hoy, portada;
    private Button encender;
    private Nucleo nucleo;
    private boolean yaPedi, vinculando;
    private String errorVinculo;
    private Voz voz;
    private String pendienteId;
    private final JSONArray historial = new JSONArray();
    private float d;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        voz = new Voz(this);
        voz.alHablar(() -> runOnUiThread(() -> nucleo.estado(Nucleo.HABLANDO)),
                () -> runOnUiThread(() -> { if (nucleo.estado() == Nucleo.HABLANDO) nucleo.estado(Nucleo.REPOSO); }));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(12), dp(24), dp(32));

        // ---------- portada: saludo, el núcleo de Zeus y tu día
        portada = new LinearLayout(this);
        portada.setOrientation(LinearLayout.VERTICAL);
        portada.setGravity(Gravity.CENTER_HORIZONTAL);
        portada.setMinimumHeight(getResources().getDisplayMetrics().heightPixels - dp(90));
        portada.addView(lema("TU ASISTENTE PERSONAL"), margen(10));
        TextView titulo = texto("Zeus", 56, LIMA);
        titulo.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        titulo.setGravity(Gravity.CENTER);
        titulo.setPadding(dp(12), dp(4), dp(12), dp(2));
        titulo.setShadowLayer(dp(18), 0, 0, 0xDD8FD728); // brillo neón
        portada.addView(titulo, margen(0));
        saludo = texto("", 20, CLARO);
        saludo.setGravity(Gravity.CENTER);
        portada.addView(saludo, margen(0));
        estado = texto("", 14, TENUE);
        estado.setGravity(Gravity.CENTER);
        portada.addView(estado, margen(4));
        portada.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));

        int lado = Math.min((int) (getResources().getDisplayMetrics().widthPixels * 0.8f), dp(340));
        nucleo = new Nucleo(this);
        nucleo.setOnClickListener(v -> { if (nucleo.estado() != Nucleo.PENSANDO) escuchar(); });
        portada.addView(nucleo, new LinearLayout.LayoutParams(lado, lado));

        pregunta = texto("", 14, TENUE);
        pregunta.setGravity(Gravity.CENTER);
        pregunta.setVisibility(View.GONE);
        portada.addView(pregunta, margen(6));
        respuesta = texto("Tocá el núcleo y hablale", 17, SUAVE);
        respuesta.setGravity(Gravity.CENTER);
        respuesta.setOnClickListener(v -> { if (pregunta.getVisibility() == View.VISIBLE) voz.decir(respuesta.getText().toString()); });
        portada.addView(respuesta, margen(6));

        pendienteCaja = new LinearLayout(this);
        pendienteCaja.setOrientation(LinearLayout.VERTICAL);
        pendienteCaja.setPadding(dp(16), dp(14), dp(16), dp(14));
        pendienteCaja.setBackground(fondoTarjeta(true));
        pendienteTxt = texto("", 16, CLARO);
        pendienteCaja.addView(pendienteTxt);
        LinearLayout siNo = new LinearLayout(this);
        siNo.setOrientation(LinearLayout.HORIZONTAL);
        Button si = boton("Sí, anotalo", true), no = boton("No", false);
        si.setOnClickListener(v -> confirmar(true));
        no.setOnClickListener(v -> confirmar(false));
        siNo.addView(si, new LinearLayout.LayoutParams(0, -2, 2));
        LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(0, -2, 1);
        lpNo.leftMargin = dp(10);
        siNo.addView(no, lpNo);
        pendienteCaja.addView(siNo, margen(10));
        pendienteCaja.setVisibility(View.GONE);
        portada.addView(pendienteCaja, margen(12));

        portada.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        dia = texto("", 15, SUAVE);
        dia.setGravity(Gravity.CENTER);
        portada.addView(dia, margen(12));
        TextView mas = texto("⌄", 26, LIMA2);
        mas.setGravity(Gravity.CENTER);
        mas.setContentDescription("Más abajo: resumen, tu día y ajustes");
        portada.addView(mas, margen(0));
        col.addView(portada, new LinearLayout.LayoutParams(-1, -2));

        col.addView(seccion("Resumen de hoy"));
        Button oirResumen = boton("▶  Escuchar el resumen", false);
        oirResumen.setOnClickListener(v -> escucharResumen(true));
        col.addView(oirResumen);
        resumen = texto("", 15, SUAVE);
        resumen.setPadding(0, dp(10), 0, 0);
        col.addView(resumen);

        col.addView(seccion("Hoy"));
        hoy = new LinearLayout(this);
        hoy.setOrientation(LinearLayout.VERTICAL);
        col.addView(hoy);
        Button actualizar = boton("↻  Actualizar", false);
        actualizar.setOnClickListener(v -> actualizar(true));
        col.addView(actualizar, margen(12));
        gasto = texto("", 15, LIMA);
        gasto.setPadding(0, dp(12), 0, 0);
        col.addView(gasto);

        col.addView(seccion("Ajustes"));
        horaTxt = texto("", 15, CLARO);
        col.addView(horaTxt);
        Button cambiarHora = boton("Cambiar la hora del resumen", false);
        cambiarHora.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            Red.prefs(this).edit().putInt("hora_manana", h).putInt("min_manana", m).apply();
            Alarmas.programarManana(this);
            pintarHora();
        }, Alarmas.horaManana(this), Alarmas.minManana(this), false).show());
        col.addView(cambiarHora, margen(10));

        col.addView(seccion("La burbuja (lo que antes era Mateo)"));
        col.addView(texto("Tocá la burbuja dorada en cualquier app y Zeus te dice lo que ve en tu pantalla. Dejala apretada para preguntarle con tu voz.", 15, SUAVE));
        encender = boton("Encender la burbuja", true);
        encender.setOnClickListener(v -> encender());
        col.addView(encender, margen(12));
        Button apagar = boton("Apagar la burbuja", false);
        apagar.setOnClickListener(v -> { stopService(new Intent(this, Ojo.class)); pintar(); });
        col.addView(apagar, margen(10));

        TextView nota = texto("Zeus nunca le manda mensajes a nadie: los deja listos en WhatsApp y vos tocás enviar. Para anotar en la Caja siempre te pregunta primero. Tiene un tope de $3 al mes y te avisa cuando va usando cada cuarto.", 13, TENUE);
        nota.setPadding(0, dp(24), 0, 0);
        col.addView(nota);

        ScrollView sv = new ScrollView(this);
        sv.setBackground(fondoNeon());
        sv.addView(col);
        setContentView(sv);
        sv.post(() -> { int alto = sv.getHeight() - col.getPaddingTop(); if (alto > 0) portada.setMinimumHeight(alto); });

        Avisos.canales(this);
        pedirPermisos();
        Alarmas.programarTodo(this);
        pintarHora();
        try { pintarAgenda(new JSONObject(Red.prefs(this).getString("agenda", "{}"))); } catch (Exception ignored) {}
        String r = Zeus.resumenDeHoy(this);
        if (r != null) resumen.setText(r);
        manejar(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        manejar(i);
    }

    private void manejar(Intent i) {
        if (i != null && "manana".equals(i.getStringExtra("leer"))) {
            i.removeExtra("leer");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Avisos.ID_MANANA);
            escucharResumen(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        saludo.setText(Logica.saludo(System.currentTimeMillis()) + ", Jose");
        if (nucleo.estado() == Nucleo.ESCUCHANDO) nucleo.estado(Nucleo.REPOSO);
        nucleo.seguir();
        vincular();
        pintar();
        actualizar(false);
    }

    @Override
    protected void onPause() { nucleo.pausar(); super.onPause(); }

    @Override
    protected void onDestroy() { voz.cerrar(); super.onDestroy(); }

    // ---------- hablar con Zeus
    private void escuchar() {
        voz.callar();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PERMISO_MICRO);
            return;
        }
        nucleo.estado(Nucleo.ESCUCHANDO);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, pendienteId != null ? "¿Lo anoto? Decí sí o no" : "Hablale a Zeus");
        try { startActivityForResult(i, ESCUCHAR); }
        catch (ActivityNotFoundException e) { nucleo.estado(Nucleo.REPOSO); respuesta.setText("Tu teléfono no tiene activo el dictado por voz de Google. Activalo en Ajustes y probá otra vez."); }
    }

    private void oir(String texto) {
        if (pendienteId != null) {
            if (Logica.esSi(texto)) { confirmar(true); return; }
            if (Logica.esNo(texto)) { confirmar(false); return; }
        }
        preguntar(texto);
    }

    private void preguntar(String texto) {
        pregunta.setText("Vos: «" + texto + "»");
        pregunta.setVisibility(View.VISIBLE);
        respuesta.setTextColor(CLARO);
        respuesta.setText("Pensando…");
        nucleo.estado(Nucleo.PENSANDO);
        JSONArray copia;
        try { copia = new JSONArray(historial.toString()); } catch (Exception e) { copia = new JSONArray(); }
        JSONArray h = copia;
        new Thread(() -> {
            JSONObject r = Zeus.chat(this, texto, h);
            runOnUiThread(() -> {
                nucleo.estado(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                respuesta.setText(t);
                voz.decir(t);
                recordar("jose", texto);
                recordar("zeus", t);
                JSONObject p = r.optJSONObject("pendiente");
                if (p != null) mostrarPendiente(p.optString("id"), p.optString("resumen"));
                else ocultarPendiente();
                pintarGasto(r);
            });
        }).start();
    }

    private String error(JSONObject r) {
        String e = r.optString("error", "");
        if (e.contains("autorizado")) return "Este teléfono no está vinculado con Zeus. Pedile a Claude que lo vuelva a vincular.";
        return e.isEmpty() ? "No pude conectarme con Zeus. Revisá el internet y probá otra vez." : e;
    }

    private void recordar(String de, String texto) {
        try {
            historial.put(new JSONObject().put("de", de).put("texto", texto));
            while (historial.length() > 8) historial.remove(0);
        } catch (Exception ignored) {}
    }

    private void mostrarPendiente(String id, String resumenTxt) {
        pendienteId = id;
        pendienteTxt.setText(resumenTxt + "\n¿Lo anoto?");
        pendienteCaja.setVisibility(View.VISIBLE);
    }

    private void ocultarPendiente() {
        pendienteId = null;
        pendienteCaja.setVisibility(View.GONE);
    }

    private void confirmar(boolean si) {
        String id = pendienteId;
        if (id == null) return;
        ocultarPendiente();
        respuesta.setText(si ? "Anotando…" : "Listo, no lo anoto.");
        nucleo.estado(Nucleo.PENSANDO);
        new Thread(() -> {
            JSONObject r = Zeus.confirmar(this, id, si);
            runOnUiThread(() -> {
                nucleo.estado(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                respuesta.setText(t);
                voz.decir(t);
                recordar("zeus", t);
                if (si) actualizar(true);
            });
        }).start();
    }

    // ---------- resumen y lo de hoy
    private void escucharResumen(boolean decirlo) {
        String hoyT = Zeus.resumenDeHoy(this);
        if (hoyT != null) {
            resumen.setText(hoyT);
            if (decirlo) voz.decir(hoyT);
            return;
        }
        resumen.setText("Preparando tu resumen…");
        new Thread(() -> {
            JSONObject r = Zeus.pedirResumen(this, false);
            runOnUiThread(() -> {
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                resumen.setText(t);
                if (decirlo) voz.decir(t);
                pintarGasto(r);
            });
        }).start();
    }

    /** Trae la agenda (sin forzar, no más de una vez por minuto: volver del dictado no la pide otra vez). */
    private void actualizar(boolean forzar) {
        if (!Red.prefs(this).getBoolean("vinculado", false)) return;
        if (!forzar && System.currentTimeMillis() - Red.prefs(this).getLong("agenda_hora", 0) < 60_000L) return;
        new Thread(() -> {
            JSONObject r = Revisor.revisar(this);
            runOnUiThread(() -> {
                if (r.has("citas")) pintarAgenda(r);
                else if (hoy.getChildCount() == 0) {
                    hoy.removeAllViews();
                    hoy.addView(texto("No pude leer la agenda: " + error(r), 15, SUAVE));
                }
                pintarGasto(r);
            });
        }).start();
    }

    private void pintarAgenda(JSONObject a) {
        if (!a.has("citas")) return;
        hoy.removeAllViews();
        int filas = 0;
        String diaHoy = Zeus.diaSV();
        JSONArray citas = a.optJSONArray("citas");
        if (citas != null) for (int i = 0; i < citas.length(); i++) {
            JSONObject c = citas.optJSONObject(i);
            if (c == null) continue;
            long t = c.optLong("t");
            boolean deHoy = diaHoy.equals(Zeus.diaSV(t));
            String hora = Logica.horaSV(t);
            String linea = "✂️ " + hora + " · " + c.optString("nombre") + (c.optString("servicio").isEmpty() ? "" : " · " + c.optString("servicio")) + (deHoy ? "" : " (mañana)");
            hoy.addView(fila(linea, deHoy ? "Recordarle" : null, deHoy ? Logica.waLink(c.optString("tel"), Logica.msgRecordatorio(c.optString("nombre"), hora)) : null));
            filas++;
        }
        JSONArray cumple = a.optJSONArray("cumple");
        if (cumple != null) for (int i = 0; i < cumple.length(); i++) {
            JSONObject c = cumple.optJSONObject(i);
            if (c == null) continue;
            hoy.addView(fila("🎂 Hoy cumple " + c.optString("nombre"), "Saludar", Logica.waLink(c.optString("tel"), Logica.msgCumple(c.optString("nombre")))));
            filas++;
        }
        JSONArray toca = a.optJSONArray("toca");
        if (toca != null) for (int i = 0; i < Math.min(toca.length(), 8); i++) {
            JSONObject c = toca.optJSONObject(i);
            if (c == null) continue;
            int dias = c.optInt("dias");
            hoy.addView(fila("💈 " + c.optString("nombre") + " · hace " + dias + " días", "Escribirle", Logica.waLink(c.optString("tel"), Logica.msgRegreso(c.optString("nombre"), dias))));
            filas++;
        }
        JSONArray bajo = a.optJSONArray("bajo");
        if (bajo != null && bajo.length() > 0) {
            StringBuilder sb = new StringBuilder("📦 Se está acabando: ");
            for (int i = 0; i < bajo.length(); i++) {
                JSONObject o = bajo.optJSONObject(i);
                if (o == null) continue;
                if (i > 0) sb.append(", ");
                sb.append(o.optString("n")).append(" (").append(o.optInt("stock")).append(")");
            }
            hoy.addView(fila(sb.toString(), null, null));
            filas++;
        }
        double fiados = a.optDouble("fiados", 0);
        java.util.List<Long> tiempos = new ArrayList<>();
        if (citas != null) for (int i = 0; i < citas.length(); i++) { JSONObject c = citas.optJSONObject(i); if (c != null) tiempos.add(c.optLong("t")); }
        dia.setText(Logica.lineaDelDia(Logica.citasDeHoy(tiempos, System.currentTimeMillis()), fiados));
        hoy.addView(fila(fiados > 0.001 ? "💵 Te deben " + Red.dinero(fiados) : "💵 Nadie te debe nada", null, null));
        if (filas == 0) hoy.addView(texto("Hoy no hay citas, cumpleaños ni clientes pendientes.", 15, SUAVE), 0);
    }

    private LinearLayout fila(String t, String boton, String enlace) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(14), dp(10), dp(10), dp(10));
        f.setBackground(fondoTarjeta(false));
        TextView tv = texto(t, 15, CLARO);
        f.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        if (boton != null && enlace != null) {
            Button b = boton(boton, false);
            b.setTextSize(14);
            b.setMinHeight(dp(40));
            b.setPadding(dp(12), 0, dp(12), 0);
            b.setOnClickListener(v -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(enlace))); }
                catch (ActivityNotFoundException e) { respuesta.setText("No encontré WhatsApp en este teléfono."); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = dp(8);
            f.addView(b, lp);
        }
        LinearLayout.LayoutParams lpF = new LinearLayout.LayoutParams(-1, -2);
        lpF.topMargin = dp(8);
        f.setLayoutParams(lpF);
        return f;
    }

    private void pintarGasto(JSONObject r) {
        if (r.has("gastado")) gasto.setText("Este mes Zeus lleva " + Red.dinero(r.optDouble("gastado")) + " de " + Red.dinero(r.optDouble("limite", 3)) + ".");
    }

    private void pintarHora() {
        String h = String.format(Locale.US, "%02d:%02d", Alarmas.horaManana(this), Alarmas.minManana(this));
        horaTxt.setText("El resumen te llega a las " + h + " de martes a domingo. El lunes, a las 8:00, te llega el de la semana.");
    }

    // ---------- permisos y vinculación
    private void pedirPermisos() {
        if (Red.prefs(this).getBoolean("permisos_zeus", false)) return;
        Red.prefs(this).edit().putBoolean("permisos_zeus", true).apply();
        ArrayList<String> faltan = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!faltan.isEmpty()) requestPermissions(faltan.toArray(new String[0]), PERMISOS_ZEUS);
    }

    private void pintar() {
        boolean ok = Red.prefs(this).getBoolean("vinculado", false);
        estado.setText(!ok ? (errorVinculo != null ? "No se pudo vincular: " + errorVinculo : "Vinculando este teléfono…") : Ojo.encendido ? "● La burbuja está encendida." : "");
        encender.setEnabled(ok && !Ojo.encendido);
        encender.setAlpha(encender.isEnabled() ? 1f : 0.5f);
    }

    private void vincular() {
        if (vinculando || Red.prefs(this).getBoolean("vinculado", false)) return;
        vinculando = true;
        new Thread(() -> {
            JSONObject r = Red.post(this, "/ojo/vincular", null);
            runOnUiThread(() -> {
                vinculando = false;
                if (r.optBoolean("ok")) { errorVinculo = null; Red.prefs(this).edit().putBoolean("vinculado", true).apply(); pintar(); actualizar(true); }
                else { errorVinculo = r.optString("error", "error"); pintar(); }
            });
        }).start();
    }

    private void encender() {
        if (!Settings.canDrawOverlays(this)) {
            estado.setText("Primero activá «Mostrar sobre otras apps» para Zeus y volvé aquí.");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        ArrayList<String> faltan = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!faltan.isEmpty() && !yaPedi) { yaPedi = true; requestPermissions(faltan.toArray(new String[0]), PERMISOS_BURBUJA); return; }
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        startActivityForResult(m.createScreenCaptureIntent(), PEDIR_PANTALLA);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == PERMISOS_BURBUJA) encender(); // sigue con el permiso de pantalla
        else if (code == PERMISO_MICRO && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) escuchar();
        else if (code == PERMISO_MICRO) respuesta.setText("Sin permiso para el micrófono no te puedo escuchar. Activalo en Ajustes › Apps › Zeus › Permisos.");
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (code == ESCUCHAR) {
            if (nucleo.estado() == Nucleo.ESCUCHANDO) nucleo.estado(Nucleo.REPOSO);
            if (res != RESULT_OK || data == null) return;
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty() && !r.get(0).trim().isEmpty()) oir(r.get(0).trim());
            return;
        }
        if (code != PEDIR_PANTALLA) return;
        if (res != RESULT_OK || data == null) { estado.setText("Sin permiso para ver la pantalla, la burbuja no puede ayudarte."); return; }
        Intent i = new Intent(this, Ojo.class).putExtra("codigo", res).putExtra("datos", data);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        estado.postDelayed(this::pintar, 600);
        moveTaskToBack(true);
    }

    // ---------- piezas de la pantalla
    private int dp(float v) { return (int) (v * d); }

    private LinearLayout.LayoutParams margen(int arriba) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(arriba);
        return lp;
    }

    private TextView seccion(String t) {
        TextView v = texto(t, 22, LIMA);
        v.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        v.setPadding(0, dp(30), 0, dp(10));
        return v;
    }

    /** Letras separadas entre dos rayitas lima, como en la paleta Cyber Lime. */
    private LinearLayout lema(String t) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER);
        TextView v = texto(t, 12, SUAVE);
        v.setLetterSpacing(0.32f);
        v.setPadding(dp(12), 0, dp(12), 0);
        f.addView(raya());
        f.addView(v);
        f.addView(raya());
        return f;
    }

    private View raya() {
        View r = new View(this);
        r.setBackgroundColor(LIMA2);
        r.setLayoutParams(new LinearLayout.LayoutParams(dp(32), Math.max(1, dp(1))));
        return r;
    }

    /** Fondo casi negro verde con cuatro luces lima suaves a los lados (no se mueve al bajar). */
    private Drawable fondoNeon() {
        float[][] luces = {{0f, 0.14f}, {1f, 0.14f}, {0f, 0.68f}, {1f, 0.68f}};
        Drawable[] capas = new Drawable[luces.length + 1];
        capas[0] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{FONDO, 0xFF060C02});
        for (int i = 0; i < luces.length; i++) {
            GradientDrawable luz = new GradientDrawable();
            luz.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            luz.setColors(new int[]{i < 2 ? 0x608FD728 : 0x3C8FD728, 0x008FD728});
            luz.setGradientCenter(luces[i][0], luces[i][1]);
            luz.setGradientRadius(dp(170));
            capas[i + 1] = luz;
        }
        return new LayerDrawable(capas);
    }

    private GradientDrawable fondoTarjeta(boolean resaltada) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        g.setColor(TARJETA);
        g.setStroke(Math.max(1, dp(1)), resaltada ? LIMA2 : BOSQUE);
        return g;
    }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    /** Botón en forma de píldora: el lleno es lima con resplandor; el otro, borde lima sobre verde transparente. */
    private Button boton(String t, boolean lleno) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextColor(lleno ? FONDO : LIMA);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(100));
        if (lleno) { g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM); g.setColors(new int[]{LIMA, LIMA2}); }
        else { g.setColor(0x1A8FD728); g.setStroke(Math.max(1, dp(1.5f)), LIMA2); }
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(lleno ? 0x330B1405 : 0x40C7F45B), g, null));
        b.setMinHeight(dp(54));
        b.setStateListAnimator(null);
        if (lleno) {
            b.setElevation(dp(12));
            if (Build.VERSION.SDK_INT >= 28) { b.setOutlineAmbientShadowColor(LIMA2); b.setOutlineSpotShadowColor(LIMA2); }
        }
        return b;
    }
}
