package com.josemontes.mateo;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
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
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla de Zeus: la portada (reloj, núcleo, respuesta y cuadro para escribirle), el tablero del día,
 * las acciones rápidas, el estado del sistema, lo de hoy con mensajes listos, los ajustes y la burbuja.
 */
public class MainActivity extends Activity {
    static final int PEDIR_PANTALLA = 41, ESCUCHAR = 51, PERMISOS_BURBUJA = 7, PERMISOS_ZEUS = 8, PERMISO_MICRO = 9;
    private static final int ROJO = 0xFFFF5A5A, AMBAR = 0xFFFFB020;

    // colores de la paleta escogida en Ajustes › Colores
    private Paleta P;
    private int FONDO, BORDE, ACENTO, BRILLO, TEXTO, SUPERFICIE, SUAVE, TENUE;
    private Typeface techo, techoSemi, techoTitulo;

    private TextView estado, respuesta, pendienteTxt, horaTxt, saludo, pregunta, dia, relojTxt, segTxt, fechaTxt, chip, nucleoTxt;
    private TextView vendidoTxt, vendidoSub, citasTxt, citasSub, debenTxt, debenSub, zeusTxt, zeusSub;
    private TextView sisTelefono, sisCaja, sisVoz, sisPresupuesto, sisResumen;
    private View barraLlena, barraResto;
    private LinearLayout pendienteCaja, hoy, portada;
    private EditText campo;
    private ScrollView scroll;
    private Button encender;
    private Nucleo nucleo;
    private boolean yaPedi, vinculando, sinConexion, cajaOk;
    private String errorVinculo, errorCaja;
    private double gastado = -1, limite = 3;
    private Voz voz;
    private String pendienteId;
    private final JSONArray historial = new JSONArray();
    private float d;
    private final Runnable tic = new Runnable() {
        @Override public void run() { pintarReloj(); relojTxt.postDelayed(this, 1000 - System.currentTimeMillis() % 1000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        P = Paleta.porId(Red.prefs(this).getString("paleta", "lima"));
        FONDO = P.fondo; BORDE = P.borde; ACENTO = P.acento; BRILLO = P.brillo; TEXTO = P.texto; SUPERFICIE = P.superficie;
        SUAVE = P.suave(); TENUE = P.tenue();
        getWindow().setStatusBarColor(FONDO);
        getWindow().setNavigationBarColor(FONDO);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        techo = fuente(R.font.chakra_medio, Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        techoSemi = fuente(R.font.chakra_semi, Typeface.create("sans-serif-condensed", Typeface.BOLD));
        techoTitulo = fuente(R.font.chakra_negra_italica, Typeface.create("sans-serif-black", Typeface.ITALIC));
        voz = new Voz(this);
        voz.alHablar(() -> runOnUiThread(() -> estadoNucleo(Nucleo.HABLANDO)),
                () -> runOnUiThread(() -> { if (nucleo.estado() == Nucleo.HABLANDO) estadoNucleo(Nucleo.REPOSO); }));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(10), dp(20), dp(32));
        col.setFocusableInTouchMode(true); // que el cuadro de escribir no se abra solo al entrar

        // ---------- portada
        portada = new LinearLayout(this);
        portada.setOrientation(LinearLayout.VERTICAL);
        portada.setGravity(Gravity.CENTER_HORIZONTAL);
        portada.setMinimumHeight(getResources().getDisplayMetrics().heightPixels - dp(90));

        // cabecera de tablero: ZEUS y su estado a la izquierda, el reloj a la derecha
        LinearLayout cabeza = new LinearLayout(this);
        cabeza.setOrientation(LinearLayout.HORIZONTAL);
        cabeza.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout izq = new LinearLayout(this);
        izq.setOrientation(LinearLayout.VERTICAL);
        TextView titulo = texto("ZEUS", 40, BRILLO);
        titulo.setTypeface(techoTitulo);
        titulo.setLetterSpacing(0.04f);
        titulo.setPadding(0, 0, dp(12), 0);
        titulo.setShadowLayer(dp(14), 0, 0, Paleta.conAlfa(ACENTO, 0xDD)); // brillo neón
        izq.addView(titulo);
        chip = texto("", 11, TENUE);
        chip.setTypeface(techoSemi);
        chip.setLetterSpacing(0.16f);
        izq.addView(chip);
        cabeza.addView(izq, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout der = new LinearLayout(this);
        der.setOrientation(LinearLayout.VERTICAL);
        der.setGravity(Gravity.END);
        LinearLayout hora = new LinearLayout(this);
        hora.setOrientation(LinearLayout.HORIZONTAL);
        relojTxt = texto("", 34, TEXTO);
        relojTxt.setTypeface(techo);
        segTxt = texto("", 18, BRILLO);
        segTxt.setTypeface(techo);
        hora.addView(relojTxt);
        hora.addView(segTxt);
        der.addView(hora);
        fechaTxt = texto("", 11, TENUE);
        fechaTxt.setTypeface(techoSemi);
        fechaTxt.setLetterSpacing(0.16f);
        der.addView(fechaTxt);
        cabeza.addView(der, new LinearLayout.LayoutParams(-2, -2));
        portada.addView(cabeza, margen(6));
        portada.addView(rayaHud(), margen(10));

        saludo = texto("", 22, TEXTO);
        saludo.setGravity(Gravity.CENTER);
        portada.addView(saludo, margen(18));
        estado = texto("", 14, TENUE);
        estado.setGravity(Gravity.CENTER);
        portada.addView(estado, margen(2));
        portada.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));

        int lado = Math.min((int) (getResources().getDisplayMetrics().widthPixels * 0.8f), dp(340));
        nucleo = new Nucleo(this, P);
        nucleo.setOnClickListener(v -> { if (nucleo.estado() != Nucleo.PENSANDO) escuchar(); });
        portada.addView(nucleo, new LinearLayout.LayoutParams(lado, lado));
        nucleoTxt = texto("SISTEMA LISTO", 12, BRILLO);
        nucleoTxt.setTypeface(techoSemi);
        nucleoTxt.setLetterSpacing(0.3f);
        nucleoTxt.setGravity(Gravity.CENTER);
        portada.addView(nucleoTxt, margen(2));

        pregunta = texto("", 14, TENUE);
        pregunta.setGravity(Gravity.CENTER);
        pregunta.setVisibility(View.GONE);
        portada.addView(pregunta, margen(10));
        respuesta = texto("Tocá el núcleo y hablale, o escribile abajo.", 17, SUAVE);
        respuesta.setGravity(Gravity.CENTER);
        respuesta.setOnClickListener(v -> { if (pregunta.getVisibility() == View.VISIBLE) voz.decir(respuesta.getText().toString()); });
        portada.addView(respuesta, margen(6));

        pendienteCaja = new LinearLayout(this);
        pendienteCaja.setOrientation(LinearLayout.VERTICAL);
        pendienteCaja.setPadding(dp(16), dp(14), dp(16), dp(14));
        pendienteCaja.setBackground(panel(true));
        pendienteTxt = texto("", 16, TEXTO);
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

        // barra de comandos: escribirle a Zeus cuando no se puede hablar
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        barra.setBackground(new Panel(Paleta.conAlfa(SUPERFICIE, 0xE6), BORDE, ACENTO, dp(10), Math.max(1, dp(1)), false));
        barra.setPadding(dp(14), dp(4), dp(6), dp(4));
        TextView prompt = texto(">", 18, BRILLO);
        prompt.setTypeface(techoSemi);
        barra.addView(prompt);
        campo = new EditText(this);
        campo.setHint("Escribile a Zeus…");
        campo.setHintTextColor(TENUE);
        campo.setTextColor(TEXTO);
        campo.setTextSize(16);
        campo.setBackground(null);
        campo.setSingleLine(true);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEND);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        campo.setOnEditorActionListener((v, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_SEND) { enviar(); return true; }
            return false;
        });
        LinearLayout.LayoutParams lpCampo = new LinearLayout.LayoutParams(0, -2, 1);
        lpCampo.leftMargin = dp(8);
        barra.addView(campo, lpCampo);
        Button mandar = new Button(this);
        mandar.setText("↑");
        mandar.setTypeface(techoSemi);
        mandar.setTextSize(20);
        mandar.setTextColor(FONDO);
        mandar.setStateListAnimator(null);
        mandar.setMinWidth(0);
        mandar.setMinimumWidth(0);
        mandar.setMinHeight(0);
        mandar.setMinimumHeight(0);
        mandar.setPadding(0, 0, 0, 0);
        mandar.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(FONDO, 0x33)), new Panel(ACENTO, ACENTO, 0, dp(8), Math.max(1, dp(1)), false), null));
        mandar.setContentDescription("Mandar a Zeus");
        mandar.setOnClickListener(v -> enviar());
        barra.addView(mandar, new LinearLayout.LayoutParams(dp(46), dp(42)));
        portada.addView(barra, margen(14));

        portada.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        dia = texto("", 15, SUAVE);
        dia.setGravity(Gravity.CENTER);
        portada.addView(dia, margen(12));
        TextView mas = texto("⌄", 26, ACENTO);
        mas.setGravity(Gravity.CENTER);
        mas.setContentDescription("Más abajo: tu día, acciones rápidas, sistema y ajustes");
        portada.addView(mas, margen(0));
        col.addView(portada, new LinearLayout.LayoutParams(-1, -2));

        // ---------- tu día en números
        col.addView(seccion("TU DÍA"));
        vendidoTxt = texto("—", 26, TEXTO); vendidoSub = texto("", 12, TENUE);
        citasTxt = texto("—", 26, TEXTO); citasSub = texto("", 12, TENUE);
        debenTxt = texto("—", 26, TEXTO); debenSub = texto("", 12, TENUE);
        zeusTxt = texto("—", 26, TEXTO); zeusSub = texto("", 12, TENUE);
        LinearLayout f1 = new LinearLayout(this);
        f1.setOrientation(LinearLayout.HORIZONTAL);
        f1.addView(dato("VENDIDO HOY", vendidoTxt, vendidoSub), peso(true));
        f1.addView(dato("CITAS HOY", citasTxt, citasSub), peso(false));
        col.addView(f1, margen(0));
        LinearLayout f2 = new LinearLayout(this);
        f2.setOrientation(LinearLayout.HORIZONTAL);
        f2.addView(dato("TE DEBEN", debenTxt, debenSub), peso(true));
        LinearLayout cz = dato("ZEUS ESTE MES", zeusTxt, zeusSub);
        LinearLayout barraZ = new LinearLayout(this);
        barraZ.setOrientation(LinearLayout.HORIZONTAL);
        barraLlena = new View(this);
        barraLlena.setBackgroundColor(ACENTO);
        barraResto = new View(this);
        barraResto.setBackgroundColor(BORDE);
        barraZ.addView(barraLlena, new LinearLayout.LayoutParams(0, dp(4), 0f));
        barraZ.addView(barraResto, new LinearLayout.LayoutParams(0, dp(4), 100f));
        cz.addView(barraZ, margen(8));
        f2.addView(cz, peso(false));
        col.addView(f2, margen(10));

        // ---------- acciones rápidas (como las habilidades de un Jarvis)
        col.addView(seccion("ACCIONES RÁPIDAS"));
        LinearLayout a1 = new LinearLayout(this);
        a1.setOrientation(LinearLayout.HORIZONTAL);
        a1.addView(accion("¿Cómo voy hoy?", () -> oir("¿Cómo voy hoy en la Caja?")), peso(true));
        a1.addView(accion("¿Quién me debe?", () -> oir("¿Quién me debe?")), peso(false));
        col.addView(a1, margen(0));
        LinearLayout a2 = new LinearLayout(this);
        a2.setOrientation(LinearLayout.HORIZONTAL);
        a2.addView(accion("Resumen del día", () -> escucharResumen(true)), peso(true));
        a2.addView(accion("¿A quién le toca?", () -> oir("¿A quién le toca corte?")), peso(false));
        col.addView(a2, margen(10));

        // ---------- estado del sistema
        col.addView(seccion("SISTEMA"));
        LinearLayout sis = new LinearLayout(this);
        sis.setOrientation(LinearLayout.VERTICAL);
        sis.setBackground(panel(false));
        sis.setPadding(dp(16), dp(6), dp(16), dp(6));
        sisTelefono = filaSistema(sis, "Teléfono", false);
        sisCaja = filaSistema(sis, "Caja (CRM)", true);
        sisVoz = filaSistema(sis, "Voz", true);
        sisPresupuesto = filaSistema(sis, "Presupuesto", true);
        sisResumen = filaSistema(sis, "Resumen de la mañana", true);
        col.addView(sis, margen(0));

        // ---------- lo de hoy, con mensajes listos
        col.addView(seccion("HOY"));
        hoy = new LinearLayout(this);
        hoy.setOrientation(LinearLayout.VERTICAL);
        col.addView(hoy);
        Button actualizar = boton("↻  Actualizar", false);
        actualizar.setOnClickListener(v -> actualizar(true));
        col.addView(actualizar, margen(12));

        // ---------- ajustes: hora del resumen y colores
        col.addView(seccion("AJUSTES"));
        horaTxt = texto("", 15, TEXTO);
        col.addView(horaTxt);
        Button cambiarHora = boton("Cambiar la hora del resumen", false);
        cambiarHora.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            Red.prefs(this).edit().putInt("hora_manana", h).putInt("min_manana", m).apply();
            Alarmas.programarManana(this);
            pintarHora();
            pintarSistema();
        }, Alarmas.horaManana(this), Alarmas.minManana(this), false).show());
        col.addView(cambiarHora, margen(10));
        TextView colores = texto("COLORES DE ZEUS", 11, TENUE);
        colores.setTypeface(techoSemi);
        colores.setLetterSpacing(0.16f);
        col.addView(colores, margen(18));
        for (int i = 0; i < Paleta.TODAS.length; i += 2) {
            LinearLayout fp = new LinearLayout(this);
            fp.setOrientation(LinearLayout.HORIZONTAL);
            fp.addView(colorBoton(Paleta.TODAS[i]), peso(true));
            if (i + 1 < Paleta.TODAS.length) fp.addView(colorBoton(Paleta.TODAS[i + 1]), peso(false));
            col.addView(fp, margen(8));
        }

        // ---------- la burbuja
        col.addView(seccion("LA BURBUJA"));
        col.addView(texto("Tocá la burbuja en cualquier app y Zeus te dice lo que ve en tu pantalla. Dejala apretada para preguntarle con tu voz.", 15, SUAVE));
        encender = boton("Encender la burbuja", true);
        encender.setOnClickListener(v -> encender());
        col.addView(encender, margen(12));
        Button apagar = boton("Apagar la burbuja", false);
        apagar.setOnClickListener(v -> { stopService(new Intent(this, Ojo.class)); pintar(); });
        col.addView(apagar, margen(10));

        TextView nota = texto("Zeus nunca le manda mensajes a nadie: los deja listos en WhatsApp y vos tocás enviar. Para anotar en la Caja siempre te pregunta primero. Tiene un tope de $3 al mes y te avisa cuando va usando cada cuarto.", 13, TENUE);
        nota.setPadding(0, dp(24), 0, 0);
        col.addView(nota);

        scroll = new ScrollView(this);
        scroll.setBackground(fondoNeon());
        scroll.addView(col);
        setContentView(scroll);
        scroll.post(() -> { int alto = scroll.getHeight() - col.getPaddingTop(); if (alto > 0) portada.setMinimumHeight(alto); });

        Avisos.canales(this);
        pedirPermisos();
        Alarmas.programarTodo(this);
        pintarHora();
        try { JSONObject guardada = new JSONObject(Red.prefs(this).getString("agenda", "{}")); pintarAgenda(guardada); pintarGasto(guardada); } catch (Exception ignored) {}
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
        if (nucleo.estado() == Nucleo.ESCUCHANDO) estadoNucleo(Nucleo.REPOSO);
        nucleo.seguir();
        relojTxt.removeCallbacks(tic);
        tic.run();
        vincular();
        pintar();
        actualizar(false);
    }

    @Override
    protected void onPause() {
        nucleo.pausar();
        relojTxt.removeCallbacks(tic);
        super.onPause();
    }

    @Override
    protected void onDestroy() { voz.cerrar(); super.onDestroy(); }

    // ---------- hablar o escribirle a Zeus
    private void estadoNucleo(int e) {
        nucleo.estado(e);
        nucleoTxt.setText(e == Nucleo.ESCUCHANDO ? "ESCUCHANDO…" : e == Nucleo.PENSANDO ? "PENSANDO…" : e == Nucleo.HABLANDO ? "HABLANDO…" : "SISTEMA LISTO");
    }

    private void escuchar() {
        voz.callar();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PERMISO_MICRO);
            return;
        }
        estadoNucleo(Nucleo.ESCUCHANDO);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, pendienteId != null ? "¿Lo anoto? Decí sí o no" : "Hablale a Zeus");
        try { startActivityForResult(i, ESCUCHAR); }
        catch (ActivityNotFoundException e) { estadoNucleo(Nucleo.REPOSO); respuesta.setText("Tu teléfono no tiene activo el dictado por voz de Google. Activalo en Ajustes y probá otra vez."); }
    }

    private void enviar() {
        String t = campo.getText().toString().trim();
        if (t.isEmpty() || nucleo.estado() == Nucleo.PENSANDO) return;
        campo.setText("");
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(campo.getWindowToken(), 0);
        campo.clearFocus();
        scroll.smoothScrollTo(0, 0);
        oir(t);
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
        respuesta.setTextColor(TEXTO);
        respuesta.setText("Pensando…");
        estadoNucleo(Nucleo.PENSANDO);
        JSONArray copia;
        try { copia = new JSONArray(historial.toString()); } catch (Exception e) { copia = new JSONArray(); }
        JSONArray h = copia;
        new Thread(() -> {
            JSONObject r = Zeus.chat(this, texto, h);
            runOnUiThread(() -> {
                estadoNucleo(Nucleo.REPOSO);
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
        estadoNucleo(Nucleo.PENSANDO);
        new Thread(() -> {
            JSONObject r = Zeus.confirmar(this, id, si);
            runOnUiThread(() -> {
                estadoNucleo(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                respuesta.setText(t);
                voz.decir(t);
                recordar("zeus", t);
                if (si) actualizar(true);
            });
        }).start();
    }

    // ---------- resumen, tablero y lo de hoy
    private void escucharResumen(boolean decirlo) {
        scroll.smoothScrollTo(0, 0);
        pregunta.setText(Logica.esLunesSV(System.currentTimeMillis()) ? "Resumen de la semana" : "Resumen de hoy");
        pregunta.setVisibility(View.VISIBLE);
        respuesta.setTextColor(TEXTO);
        String hoyT = Zeus.resumenDeHoy(this);
        if (hoyT != null) {
            respuesta.setText(hoyT);
            if (decirlo) voz.decir(hoyT);
            return;
        }
        respuesta.setText("Preparando tu resumen…");
        estadoNucleo(Nucleo.PENSANDO);
        new Thread(() -> {
            JSONObject r = Zeus.pedirResumen(this, false);
            runOnUiThread(() -> {
                estadoNucleo(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                respuesta.setText(t);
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
                String e = r.optString("error", "");
                cajaOk = r.has("citas");
                sinConexion = e.contains("Sin conexión");
                errorCaja = cajaOk || sinConexion ? null : (e.isEmpty() ? "No respondió" : e);
                if (cajaOk) pintarAgenda(r);
                else if (hoy.getChildCount() == 0) hoy.addView(texto("No pude leer la agenda: " + error(r), 15, SUAVE));
                pintarGasto(r);
                pintar();
            });
        }).start();
    }

    private void pintarAgenda(JSONObject a) {
        if (!a.has("citas")) return;
        hoy.removeAllViews();
        int filas = 0;
        long ahora = System.currentTimeMillis();
        String diaHoy = Zeus.diaSV();
        JSONArray citas = a.optJSONArray("citas");
        List<Long> tiempos = new ArrayList<>();
        if (citas != null) for (int i = 0; i < citas.length(); i++) {
            JSONObject c = citas.optJSONObject(i);
            if (c == null) continue;
            long t = c.optLong("t");
            tiempos.add(t);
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
        hoy.addView(fila(fiados > 0.001 ? "💵 Te deben " + Red.dinero(fiados) : "💵 Nadie te debe nada", null, null));
        if (filas == 0) hoy.addView(texto("Hoy no hay citas, cumpleaños ni clientes pendientes.", 15, SUAVE), 0);

        // portada y tablero
        int nCitas = Logica.citasDeHoy(tiempos, ahora);
        dia.setText(Logica.lineaDelDia(nCitas, fiados));
        JSONObject h = a.optJSONObject("hoy");
        if (h != null) {
            int n = h.optInt("cobros");
            vendidoTxt.setText(Red.dinero(h.optDouble("vendido")));
            vendidoSub.setText(n == 0 ? "Sin cobros todavía" : n == 1 ? "1 cobro" : n + " cobros");
        } else {
            vendidoTxt.setText("—");
            vendidoSub.setText("Tocá Actualizar");
        }
        String prox = Logica.proximaCita(tiempos, ahora);
        citasTxt.setText(String.valueOf(nCitas));
        citasSub.setText(nCitas == 0 ? "Ninguna hoy" : prox.isEmpty() ? "Ya pasaron todas" : "Próxima " + prox);
        debenTxt.setText(Red.dinero(fiados));
        debenSub.setText(fiados > 0.001 ? "por cobrar" : "Nadie te debe");
    }

    private LinearLayout fila(String t, String boton, String enlace) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(14), dp(10), dp(10), dp(10));
        f.setBackground(panel(false));
        TextView tv = texto(t, 15, TEXTO);
        f.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        if (boton != null && enlace != null) {
            Button b = boton(boton, false);
            b.setTextSize(14);
            b.setMinHeight(dp(40));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(14), 0, dp(14), 0);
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
        if (!r.has("gastado")) return;
        gastado = r.optDouble("gastado");
        limite = r.optDouble("limite", 3);
        int pct = Logica.porcentaje(gastado, limite);
        zeusTxt.setText(Red.dinero(gastado));
        zeusSub.setText("de " + Red.dinero(limite) + " · " + pct + " %");
        ((LinearLayout.LayoutParams) barraLlena.getLayoutParams()).weight = pct;
        ((LinearLayout.LayoutParams) barraResto.getLayoutParams()).weight = 100 - pct;
        barraLlena.requestLayout();
        pintarSistema();
    }

    private void pintarHora() {
        String h = String.format(Locale.US, "%02d:%02d", Alarmas.horaManana(this), Alarmas.minManana(this));
        horaTxt.setText("El resumen te llega a las " + h + " de martes a domingo. El lunes, a las 8:00, te llega el de la semana.");
    }

    private void pintarReloj() {
        long ahora = System.currentTimeMillis();
        String[] r = Logica.reloj(ahora, android.text.format.DateFormat.is24HourFormat(this));
        relojTxt.setText(r[0]);
        segTxt.setText(":" + r[1]);
        fechaTxt.setText(Logica.fechaCorta(ahora) + (r[2].isEmpty() ? "" : " · " + r[2]));
    }

    /** El cuadro de SISTEMA y la lucecita de la cabecera. */
    private void pintarSistema() {
        boolean ok = Red.prefs(this).getBoolean("vinculado", false);
        punto(sisTelefono, ok ? ACENTO : errorVinculo != null ? ROJO : AMBAR, ok ? "Vinculado" : errorVinculo != null ? "Sin vincular" : "Vinculando…");
        if (!ok) punto(sisCaja, TENUE, "Esperando vínculo");
        else if (sinConexion) punto(sisCaja, AMBAR, "Sin internet");
        else if (errorCaja != null) punto(sisCaja, ROJO, errorCaja.length() > 28 ? errorCaja.substring(0, 28) + "…" : errorCaja);
        else punto(sisCaja, cajaOk ? ACENTO : AMBAR, cajaOk ? "Conectada" : "Revisando…");
        punto(sisVoz, voz.lista() ? ACENTO : AMBAR, voz.lista() ? "Lista" : "Cargando…");
        if (gastado < 0) punto(sisPresupuesto, TENUE, "—");
        else {
            int pct = Logica.porcentaje(gastado, limite);
            punto(sisPresupuesto, pct >= 100 ? ROJO : pct >= 75 ? AMBAR : ACENTO, Red.dinero(gastado) + " de " + Red.dinero(limite));
        }
        punto(sisResumen, ACENTO, String.format(Locale.US, "%02d:%02d · lunes 08:00", Alarmas.horaManana(this), Alarmas.minManana(this)));
        String texto = !ok ? (errorVinculo != null ? "SIN VINCULAR" : "VINCULANDO") : sinConexion ? "SIN INTERNET" : errorCaja != null ? "REVISAR CAJA" : "EN LÍNEA";
        punto(chip, !ok ? (errorVinculo != null ? ROJO : AMBAR) : sinConexion || errorCaja != null ? AMBAR : ACENTO, texto);
    }

    private void punto(TextView v, int color, String texto) {
        SpannableString s = new SpannableString("● " + texto);
        s.setSpan(new ForegroundColorSpan(color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        v.setText(s);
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
        estado.setText(!ok ? (errorVinculo != null ? "No se pudo vincular: " + errorVinculo : "Vinculando este teléfono…") : Ojo.encendido ? "La burbuja está encendida." : "");
        encender.setEnabled(ok && !Ojo.encendido);
        encender.setAlpha(encender.isEnabled() ? 1f : 0.5f);
        pintarSistema();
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
            if (nucleo.estado() == Nucleo.ESCUCHANDO) estadoNucleo(Nucleo.REPOSO);
            if (res != RESULT_OK || data == null) return;
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty() && !r.get(0).trim().isEmpty()) oir(r.get(0).trim());
            return;
        }
        if (code != PEDIR_PANTALLA) return;
        if (res != RESULT_OK || data == null) { estado.setText("Sin permiso para ver la pantalla, la burbuja no puede ayudarte."); return; }
        Intent i = new Intent(this, Ojo.class).putExtra("codigo", res).putExtra("datos", data);
        startForegroundService(i);
        estado.postDelayed(this::pintar, 600);
        moveTaskToBack(true);
    }

    // ---------- piezas de la pantalla
    private int dp(float v) { return (int) (v * d); }

    private Typeface fuente(int id, Typeface reserva) {
        try { return getResources().getFont(id); } catch (Exception e) { return reserva; }
    }

    private LinearLayout.LayoutParams margen(int arriba) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(arriba);
        return lp;
    }

    /** Media columna para las cuadrículas de dos (izquierda o derecha), del mismo alto. */
    private LinearLayout.LayoutParams peso(boolean izquierda) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        if (izquierda) lp.rightMargin = dp(5); else lp.leftMargin = dp(5);
        return lp;
    }

    /** Título de sección de tablero: letras tecnológicas separadas y una raya hasta el borde. */
    private LinearLayout seccion(String t) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(30), 0, dp(12));
        TextView v = texto(t, 14, BRILLO);
        v.setTypeface(techoSemi);
        v.setLetterSpacing(0.2f);
        f.addView(v);
        View r = new View(this);
        r.setBackgroundColor(BORDE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f);
        lp.leftMargin = dp(12);
        f.addView(r, lp);
        return f;
    }

    /** Raya de tablero: un tramo con el color de acento y el resto en borde. */
    private LinearLayout rayaHud() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        View a = new View(this);
        a.setBackgroundColor(ACENTO);
        f.addView(a, new LinearLayout.LayoutParams(dp(56), Math.max(1, dp(2))));
        View r = new View(this);
        r.setBackgroundColor(BORDE);
        f.addView(r, new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f));
        return f;
    }

    private Panel panel(boolean activo) {
        return new Panel(Paleta.conAlfa(SUPERFICIE, 0xE6), activo ? ACENTO : BORDE, ACENTO, dp(12), Math.max(1, dp(1)), activo);
    }

    /** Tarjeta de un número del tablero: etiqueta, valor grande y una línea de detalle. */
    private LinearLayout dato(String etiqueta, TextView valor, TextView sub) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(panel(false));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView e = texto(etiqueta, 11, TENUE);
        e.setTypeface(techoSemi);
        e.setLetterSpacing(0.16f);
        c.addView(e);
        valor.setTypeface(techoSemi);
        c.addView(valor);
        c.addView(sub);
        return c;
    }

    /** Fila del cuadro de SISTEMA; devuelve el texto de la derecha (con su lucecita). */
    private TextView filaSistema(LinearLayout cuadro, String nombre, boolean raya) {
        if (raya) {
            View r = new View(this);
            r.setBackgroundColor(BORDE);
            cuadro.addView(r, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        }
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(10), 0, dp(10));
        f.addView(texto(nombre, 15, TEXTO), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = texto("", 14, SUAVE);
        v.setGravity(Gravity.END);
        f.addView(v, new LinearLayout.LayoutParams(-2, -2));
        cuadro.addView(f);
        return v;
    }

    /** Botón de acción rápida: hace la pregunta y sube a la portada para ver a Zeus responder. */
    private Button accion(String t, Runnable r) {
        Button b = new Button(this);
        b.setText(t + "  →");
        b.setAllCaps(false);
        b.setTypeface(techoSemi);
        b.setTextSize(15);
        b.setTextColor(TEXTO);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(dp(16), dp(10), dp(12), dp(10));
        b.setMinHeight(dp(58));
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), panel(false), null));
        b.setOnClickListener(v -> {
            if (nucleo.estado() == Nucleo.PENSANDO) return;
            scroll.smoothScrollTo(0, 0);
            r.run();
        });
        return b;
    }

    /** Botón de una paleta: se ve con sus propios colores; la escogida brilla. */
    private Button colorBoton(Paleta pa) {
        boolean es = pa.id.equals(P.id);
        Button b = new Button(this);
        b.setText((es ? "✓  " : "") + pa.nombre);
        b.setAllCaps(false);
        b.setTypeface(techoSemi);
        b.setTextSize(14);
        b.setTextColor(pa.brillo);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(50));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(pa.brillo, 0x40)),
                new Panel(pa.superficie, es ? pa.acento : pa.borde, pa.acento, dp(10), Math.max(1, dp(es ? 2 : 1)), es), null));
        b.setOnClickListener(v -> {
            if (es) return;
            Red.prefs(this).edit().putString("paleta", pa.id).apply();
            recreate();
        });
        return b;
    }

    /** Fondo casi negro con cuatro luces suaves del color de acento a los lados (no se mueve al bajar). */
    private Drawable fondoNeon() {
        float[][] luces = {{0f, 0.14f}, {1f, 0.14f}, {0f, 0.68f}, {1f, 0.68f}};
        Drawable[] capas = new Drawable[luces.length + 1];
        capas[0] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{FONDO, P.fondo2});
        for (int i = 0; i < luces.length; i++) {
            GradientDrawable luz = new GradientDrawable();
            luz.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            luz.setColors(new int[]{Paleta.conAlfa(ACENTO, i < 2 ? 0x60 : 0x3C), Paleta.conAlfa(ACENTO, 0)});
            luz.setGradientCenter(luces[i][0], luces[i][1]);
            luz.setGradientRadius(dp(170));
            capas[i + 1] = luz;
        }
        return new LayerDrawable(capas);
    }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    /** Botón de esquinas cortadas: el lleno es del color de acento y brilla; el otro, borde de acento sobre transparente. */
    private Button boton(String t, boolean lleno) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(techoSemi);
        b.setTextColor(lleno ? FONDO : BRILLO);
        Panel forma = lleno ? new Panel(ACENTO, BRILLO, 0, dp(10), Math.max(1, dp(1)), false)
                : new Panel(Paleta.conAlfa(ACENTO, 0x1A), ACENTO, BRILLO, dp(10), Math.max(1, dp(1)), false);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(lleno ? Paleta.conAlfa(FONDO, 0x33) : Paleta.conAlfa(BRILLO, 0x40)), forma, null));
        b.setMinHeight(dp(54));
        b.setStateListAnimator(null);
        if (lleno) {
            b.setElevation(dp(10));
            if (Build.VERSION.SDK_INT >= 28) { b.setOutlineAmbientShadowColor(ACENTO); b.setOutlineSpotShadowColor(ACENTO); }
        }
        return b;
    }
}
