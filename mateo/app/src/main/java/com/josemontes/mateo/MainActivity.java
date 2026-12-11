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
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla de Zeus, en vidrio sobre nubes de color: un menú lateral de vidrio para saltar entre secciones,
 * cajitas de distintos tamaños (el núcleo, tus números y las acciones rápidas), la conversación,
 * lo de hoy con mensajes listos, el estado del sistema, los ajustes (colores) y la burbuja.
 * Abajo queda siempre la barra para escribirle o hablarle.
 */
public class MainActivity extends Activity {
    static final int PEDIR_PANTALLA = 41, ESCUCHAR = 51, PERMISOS_BURBUJA = 7, PERMISOS_ZEUS = 8, PERMISO_MICRO = 9;
    private static final int ROJO = 0xFFFF5A5A, AMBAR = 0xFFFFB020;

    // colores de la paleta escogida en Ajustes › Colores
    private Paleta P;
    private int FONDO, ACENTO, BRILLO, TEXTO, SUAVE, TENUE;
    private Typeface techoSemi, techoTitulo;

    private TextView estado, respuesta, pendienteTxt, horaTxt, saludo, pregunta, relojTxt, segTxt, fechaTxt, chip, nucleoTxt;
    private TextView vendidoTxt, vendidoSub, citasTxt, citasSub, debenTxt, debenSub, zeusTxt, zeusSub;
    private TextView sisTelefono, sisCaja, sisVoz, sisPresupuesto, sisResumen;
    private View barraLlena, barraResto, velo;
    private LinearLayout pendienteCaja, hoy, riel;
    private FrameLayout raiz;
    private EditText campo;
    private ScrollView scroll;
    private Button encender;
    private Nucleo nucleo;
    private boolean yaPedi, vinculando, sinConexion, cajaOk, rielAbierto;
    private String errorVinculo, errorCaja;
    private double gastado = -1, limite = 3;
    private Voz voz;
    private SpeechRecognizer oido;
    private String pendienteId;
    private final JSONArray historial = new JSONArray();
    private final List<Item> items = new ArrayList<>();
    private final List<View> soloAbierto = new ArrayList<>();
    private float d;
    private final Runnable tic = new Runnable() {
        @Override public void run() { pintarReloj(); relojTxt.postDelayed(this, 1000 - System.currentTimeMillis() % 1000); }
    };

    /** Un botón del menú lateral y la sección a la que lleva. */
    private static final class Item {
        LinearLayout fila; ImageView icono; TextView nombre; View destino;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        P = Paleta.porId(Red.prefs(this).getString("paleta", "lima"));
        FONDO = P.fondo; ACENTO = P.acento; BRILLO = P.brillo; TEXTO = P.texto;
        SUAVE = P.suave(); TENUE = P.tenue();
        getWindow().setStatusBarColor(FONDO);
        getWindow().setNavigationBarColor(FONDO);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        techoSemi = fuente(R.font.chakra_semi, Typeface.create("sans-serif-condensed", Typeface.BOLD));
        techoTitulo = fuente(R.font.chakra_negra_italica, Typeface.create("sans-serif-black", Typeface.ITALIC));
        voz = new Voz(this);
        voz.alHablar(() -> runOnUiThread(() -> estadoNucleo(Nucleo.HABLANDO)),
                () -> runOnUiThread(() -> { if (nucleo.estado() == Nucleo.HABLANDO) estadoNucleo(Nucleo.REPOSO); }));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(84), dp(12), dp(14), dp(100)); // a la izquierda el menú; abajo, la barra para escribir
        col.setFocusableInTouchMode(true); // que el cuadro de escribir no se abra solo al entrar

        // ---------- cabecera: ZEUS, su estado y el reloj
        LinearLayout cabeza = new LinearLayout(this);
        cabeza.setOrientation(LinearLayout.HORIZONTAL);
        cabeza.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout izq = new LinearLayout(this);
        izq.setOrientation(LinearLayout.VERTICAL);
        TextView titulo = texto("ZEUS", 34, BRILLO);
        titulo.setTypeface(techoTitulo);
        titulo.setPadding(0, 0, dp(10), 0);
        titulo.setShadowLayer(dp(12), 0, 0, Paleta.conAlfa(ACENTO, 0xDD)); // brillo neón
        izq.addView(titulo);
        chip = texto("", 11, TENUE);
        chip.setTypeface(techoSemi);
        chip.setLetterSpacing(0.14f);
        izq.addView(chip);
        cabeza.addView(izq, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout der = new LinearLayout(this);
        der.setOrientation(LinearLayout.VERTICAL);
        der.setGravity(Gravity.END);
        LinearLayout hora = new LinearLayout(this);
        hora.setOrientation(LinearLayout.HORIZONTAL);
        relojTxt = texto("", 30, TEXTO);
        relojTxt.setTypeface(techoSemi);
        segTxt = texto("", 16, BRILLO);
        segTxt.setTypeface(techoSemi);
        hora.addView(relojTxt);
        hora.addView(segTxt);
        der.addView(hora);
        fechaTxt = texto("", 11, TENUE);
        fechaTxt.setTypeface(techoSemi);
        fechaTxt.setLetterSpacing(0.14f);
        der.addView(fechaTxt);
        cabeza.addView(der, new LinearLayout.LayoutParams(-2, -2));
        col.addView(cabeza, margen(0));
        saludo = texto("", 22, TEXTO);
        saludo.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(saludo, margen(14));
        estado = texto("", 13, TENUE);
        estado.setVisibility(View.GONE);
        col.addView(estado, margen(2));

        // ---------- cajitas: el núcleo grande y dos números a la par
        int ancho = getResources().getDisplayMetrics().widthPixels - dp(84 + 14);
        int alto = Math.min((int) (ancho * 0.62f), dp(260));
        LinearLayout filaA = filaDeCajitas();
        FrameLayout cajaNucleo = new FrameLayout(this);
        cajaNucleo.setBackground(vidrio(26, true));
        nucleo = new Nucleo(this, P);
        nucleo.setOnClickListener(v -> { if (nucleo.estado() != Nucleo.PENSANDO) escuchar(); });
        FrameLayout.LayoutParams lpN = new FrameLayout.LayoutParams(-1, -1);
        lpN.setMargins(dp(6), dp(6), dp(6), dp(22));
        cajaNucleo.addView(nucleo, lpN);
        nucleoTxt = texto("SISTEMA LISTO", 10, BRILLO);
        nucleoTxt.setTypeface(techoSemi);
        nucleoTxt.setLetterSpacing(0.26f);
        FrameLayout.LayoutParams lpNT = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lpNT.bottomMargin = dp(8);
        cajaNucleo.addView(nucleoTxt, lpNT);
        filaA.addView(cajaNucleo, peso(1.6f, true));
        LinearLayout colDer = new LinearLayout(this);
        colDer.setOrientation(LinearLayout.VERTICAL);
        vendidoTxt = texto("—", 22, TEXTO); vendidoSub = texto("", 11, TENUE);
        citasTxt = texto("—", 22, TEXTO); citasSub = texto("", 11, TENUE);
        colDer.addView(dato("VENDIDO HOY", vendidoTxt, vendidoSub), new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout.LayoutParams lpC = new LinearLayout.LayoutParams(-1, 0, 1f);
        lpC.topMargin = dp(10);
        colDer.addView(dato("CITAS HOY", citasTxt, citasSub), lpC);
        filaA.addView(colDer, peso(1f, false));
        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(-1, alto);
        lpA.topMargin = dp(14);
        col.addView(filaA, lpA);

        // ---------- la conversación con Zeus
        LinearLayout charla = new LinearLayout(this);
        charla.setOrientation(LinearLayout.VERTICAL);
        charla.setBackground(vidrio(22, false));
        charla.setPadding(dp(16), dp(12), dp(16), dp(14));
        pregunta = texto("", 13, TENUE);
        pregunta.setVisibility(View.GONE);
        charla.addView(pregunta);
        respuesta = texto("Tocá el núcleo para hablarle, o escribile abajo.", 16, SUAVE);
        respuesta.setOnClickListener(v -> { if (pregunta.getVisibility() == View.VISIBLE) voz.decir(respuesta.getText().toString()); });
        charla.addView(respuesta, margen(2));
        pendienteCaja = new LinearLayout(this);
        pendienteCaja.setOrientation(LinearLayout.VERTICAL);
        pendienteTxt = texto("", 15, TEXTO);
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
        charla.addView(pendienteCaja, margen(12));
        col.addView(charla, margen(10));

        // ---------- más cajitas: lo que te deben, el resumen, las acciones rápidas y el gasto de Zeus
        debenTxt = texto("—", 22, TEXTO); debenSub = texto("", 11, TENUE);
        LinearLayout filaC = filaDeCajitas();
        filaC.addView(dato("TE DEBEN", debenTxt, debenSub), peso(1f, true));
        filaC.addView(cajitaResumen(), peso(1.6f, false));
        col.addView(filaC, margen(10));
        LinearLayout filaD = filaDeCajitas();
        filaD.addView(accion("¿Cómo voy hoy?", () -> oir("¿Cómo voy hoy en la Caja?")), peso(1f, true));
        filaD.addView(accion("¿Quién me debe?", () -> oir("¿Quién me debe?")), peso(1f, false));
        col.addView(filaD, margen(10));
        zeusTxt = texto("—", 22, TEXTO); zeusSub = texto("", 11, TENUE);
        LinearLayout cz = dato("ZEUS ESTE MES", zeusTxt, zeusSub);
        LinearLayout barraZ = new LinearLayout(this);
        barraZ.setOrientation(LinearLayout.HORIZONTAL);
        barraLlena = new View(this);
        barraLlena.setBackground(redondo(ACENTO, 4));
        barraResto = new View(this);
        barraResto.setBackground(redondo(0x26FFFFFF, 4));
        barraZ.addView(barraLlena, new LinearLayout.LayoutParams(0, dp(5), 0f));
        barraZ.addView(barraResto, new LinearLayout.LayoutParams(0, dp(5), 100f));
        cz.addView(barraZ, margen(8));
        LinearLayout filaE = filaDeCajitas();
        filaE.addView(cz, peso(1.6f, true));
        filaE.addView(accion("¿A quién le toca?", () -> oir("¿A quién le toca corte?")), peso(1f, false));
        col.addView(filaE, margen(10));

        // ---------- lo de hoy, con mensajes listos
        View secHoy = seccion("HOY");
        col.addView(secHoy);
        hoy = new LinearLayout(this);
        hoy.setOrientation(LinearLayout.VERTICAL);
        col.addView(hoy);
        Button actualizar = boton("↻  Actualizar", false);
        actualizar.setOnClickListener(v -> actualizar(true));
        col.addView(actualizar, margen(12));

        // ---------- estado del sistema
        View secSistema = seccion("SISTEMA");
        col.addView(secSistema);
        LinearLayout sis = new LinearLayout(this);
        sis.setOrientation(LinearLayout.VERTICAL);
        sis.setBackground(vidrio(22, false));
        sis.setPadding(dp(16), dp(4), dp(16), dp(4));
        sisTelefono = filaSistema(sis, "Teléfono", false);
        sisCaja = filaSistema(sis, "Caja (CRM)", true);
        sisVoz = filaSistema(sis, "Voz", true);
        sisPresupuesto = filaSistema(sis, "Presupuesto", true);
        sisResumen = filaSistema(sis, "Resumen", true);
        col.addView(sis);

        // ---------- ajustes: hora del resumen y colores
        View secAjustes = seccion("AJUSTES");
        col.addView(secAjustes);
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
            LinearLayout fp = filaDeCajitas();
            fp.addView(colorBoton(Paleta.TODAS[i]), peso(1f, true));
            if (i + 1 < Paleta.TODAS.length) fp.addView(colorBoton(Paleta.TODAS[i + 1]), peso(1f, false));
            col.addView(fp, margen(8));
        }

        // ---------- la burbuja
        View secBurbuja = seccion("LA BURBUJA");
        col.addView(secBurbuja);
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

        // ---------- todo junto: fondo de nubes, contenido, velo, barra para escribir y menú lateral
        raiz = new FrameLayout(this);
        raiz.setBackground(fondoNubes());
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.addView(col);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> marcarSeccion(y));
        raiz.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        velo = new View(this);
        velo.setBackgroundColor(0x99000000);
        velo.setVisibility(View.GONE);
        velo.setOnClickListener(v -> abrirRiel(false));
        raiz.addView(velo, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams lpB = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lpB.setMargins(dp(84), 0, dp(14), dp(12));
        raiz.addView(barraParaEscribir(), lpB);
        riel = new LinearLayout(this);
        riel.setOrientation(LinearLayout.VERTICAL);
        riel.setBackground(vidrioRiel());
        riel.setPadding(dp(7), dp(10), dp(7), dp(10));
        armarRiel(new View[]{null, secHoy, secSistema, secAjustes, secBurbuja});
        FrameLayout.LayoutParams lpR = new FrameLayout.LayoutParams(-2, -1, Gravity.START);
        lpR.setMargins(dp(10), dp(10), 0, dp(10));
        raiz.addView(riel, lpR);
        setContentView(raiz);

        Avisos.canales(this);
        pedirPermisos();
        Alarmas.programarTodo(this);
        pintarHora();
        try { JSONObject guardada = new JSONObject(Red.prefs(this).getString("agenda", "{}")); pintarAgenda(guardada); pintarGasto(guardada); } catch (Exception ignored) {}
        scroll.post(() -> marcarSeccion(scroll.getScrollY()));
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
        if (oido != null && nucleo.estado() == Nucleo.ESCUCHANDO) { oido.cancel(); estadoNucleo(Nucleo.REPOSO); }
        nucleo.pausar();
        relojTxt.removeCallbacks(tic);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (rielAbierto) abrirRiel(false); else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (oido != null) oido.destroy();
        voz.cerrar();
        super.onDestroy();
    }

    // ---------- menú lateral de vidrio
    private void armarRiel(View[] destinos) {
        // arriba: el logo de Zeus, que abre y cierra el menú
        LinearLayout logo = new LinearLayout(this);
        logo.setOrientation(LinearLayout.HORIZONTAL);
        logo.setGravity(Gravity.CENTER_VERTICAL);
        TextView z = texto("Z", 22, FONDO);
        z.setTypeface(techoTitulo);
        z.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{BRILLO, ACENTO});
        g.setShape(GradientDrawable.OVAL);
        z.setBackground(g);
        logo.addView(z, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout marca = new LinearLayout(this);
        marca.setOrientation(LinearLayout.VERTICAL);
        TextView n1 = texto("ZEUS", 16, TEXTO);
        n1.setTypeface(techoTitulo);
        marca.addView(n1);
        marca.addView(texto("Tu asistente", 12, TENUE));
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(-2, -2);
        lpM.leftMargin = dp(12);
        lpM.rightMargin = dp(14);
        marca.setVisibility(View.GONE);
        soloAbierto.add(marca);
        logo.addView(marca, lpM);
        logo.setContentDescription("Abrir o cerrar el menú");
        logo.setOnClickListener(v -> abrirRiel(!rielAbierto));
        riel.addView(logo);
        View raya = new View(this);
        raya.setBackgroundColor(0x26FFFFFF);
        LinearLayout.LayoutParams lpRaya = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        lpRaya.setMargins(dp(6), dp(12), dp(6), dp(6));
        riel.addView(raya, lpRaya);

        String[] nombres = {"Inicio", "Hoy", "Sistema", "Ajustes", "La burbuja"};
        int[] iconos = {R.drawable.ic_inicio, R.drawable.ic_hoy, R.drawable.ic_sistema, R.drawable.ic_ajustes, R.drawable.ic_burbuja};
        for (int i = 0; i < nombres.length; i++) {
            Item it = new Item();
            it.destino = destinos[i];
            it.fila = new LinearLayout(this);
            it.fila.setOrientation(LinearLayout.HORIZONTAL);
            it.fila.setGravity(Gravity.CENTER_VERTICAL);
            it.fila.setPadding(dp(11), dp(11), dp(11), dp(11));
            it.fila.setContentDescription(nombres[i]);
            it.icono = new ImageView(this);
            it.icono.setImageResource(iconos[i]);
            it.fila.addView(it.icono, new LinearLayout.LayoutParams(dp(22), dp(22)));
            it.nombre = texto(nombres[i], 15, TEXTO);
            it.nombre.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            it.nombre.setVisibility(View.GONE);
            LinearLayout.LayoutParams lpN = new LinearLayout.LayoutParams(-2, -2);
            lpN.leftMargin = dp(12);
            lpN.rightMargin = dp(18);
            it.fila.addView(it.nombre, lpN);
            it.fila.setOnClickListener(v -> {
                scroll.smoothScrollTo(0, it.destino == null ? 0 : Math.max(0, it.destino.getTop() - dp(8)));
                abrirRiel(false);
            });
            LinearLayout.LayoutParams lpF = new LinearLayout.LayoutParams(-2, -2);
            lpF.topMargin = dp(6);
            riel.addView(it.fila, lpF);
            items.add(it);
        }
        riel.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // abajo: Jose
        LinearLayout yo = new LinearLayout(this);
        yo.setOrientation(LinearLayout.HORIZONTAL);
        yo.setGravity(Gravity.CENTER_VERTICAL);
        TextView j = texto("J", 17, TEXTO);
        j.setTypeface(techoSemi);
        j.setGravity(Gravity.CENTER);
        GradientDrawable gj = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{P.nube2, P.nube3});
        gj.setShape(GradientDrawable.OVAL);
        gj.setStroke(Math.max(1, dp(1)), 0x55FFFFFF);
        j.setBackground(gj);
        yo.addView(j, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout quien = new LinearLayout(this);
        quien.setOrientation(LinearLayout.VERTICAL);
        quien.addView(texto("Jose", 15, TEXTO));
        quien.addView(texto("Meraki Barbershop", 12, TENUE));
        LinearLayout.LayoutParams lpQ = new LinearLayout.LayoutParams(-2, -2);
        lpQ.leftMargin = dp(12);
        lpQ.rightMargin = dp(14);
        quien.setVisibility(View.GONE);
        soloAbierto.add(quien);
        yo.addView(quien, lpQ);
        riel.addView(yo);
    }

    /** Abre el menú (con nombres) o lo deja angosto (solo íconos). */
    private void abrirRiel(boolean abrir) {
        if (rielAbierto == abrir) return;
        rielAbierto = abrir;
        TransitionManager.beginDelayedTransition(raiz);
        for (Item it : items) it.nombre.setVisibility(abrir ? View.VISIBLE : View.GONE);
        for (View v : soloAbierto) v.setVisibility(abrir ? View.VISIBLE : View.GONE);
        velo.setVisibility(abrir ? View.VISIBLE : View.GONE);
    }

    /** Pinta como escogido el botón de la sección que se está viendo. */
    private void marcarSeccion(int y) {
        if (items.isEmpty()) return;
        Item actual = items.get(0);
        for (Item it : items) if (it.destino != null && it.destino.getTop() - dp(160) <= y) actual = it;
        for (Item it : items) {
            boolean es = it == actual;
            it.fila.setBackground(es ? redondo(Paleta.conAlfa(TEXTO, 0xF2), 24) : null);
            it.icono.setImageTintList(ColorStateList.valueOf(es ? FONDO : SUAVE));
            it.nombre.setTextColor(es ? FONDO : TEXTO);
        }
    }

    // ---------- hablar o escribirle a Zeus
    private void estadoNucleo(int e) {
        nucleo.estado(e);
        nucleoTxt.setText(e == Nucleo.ESCUCHANDO ? "ESCUCHANDO…" : e == Nucleo.PENSANDO ? "PENSANDO…" : e == Nucleo.HABLANDO ? "HABLANDO…" : "SISTEMA LISTO");
    }

    /** Escucha dentro de Zeus (sin la ventana de Google): el núcleo late con tu voz y vas viendo lo que decís. */
    private void escuchar() {
        voz.callar();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PERMISO_MICRO);
            return;
        }
        if (nucleo.estado() == Nucleo.ESCUCHANDO) { if (oido != null) oido.stopListening(); return; } // otro toque: ya terminé
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { escucharConGoogle(); return; }
        if (oido == null) {
            oido = SpeechRecognizer.createSpeechRecognizer(this);
            oido.setRecognitionListener(oyente);
        }
        scroll.smoothScrollTo(0, 0);
        estadoNucleo(Nucleo.ESCUCHANDO);
        pregunta.setText(pendienteId != null ? "Te escucho… decí sí o no" : "Te escucho… (tocá el núcleo cuando termines)");
        pregunta.setVisibility(View.VISIBLE);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        oido.startListening(i);
    }

    private final RecognitionListener oyente = new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle b) { }
        @Override public void onBeginningOfSpeech() { }
        @Override public void onRmsChanged(float db) { nucleo.nivel((db + 2f) / 12f); }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { nucleoTxt.setText("ENTENDIENDO…"); }
        @Override public void onEvent(int tipo, Bundle b) { }

        @Override public void onPartialResults(Bundle b) {
            ArrayList<String> t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (t != null && !t.isEmpty() && !t.get(0).trim().isEmpty()) pregunta.setText("Vos: «" + t.get(0).trim() + "…»");
        }

        @Override public void onResults(Bundle b) {
            estadoNucleo(Nucleo.REPOSO);
            ArrayList<String> t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (t != null && !t.isEmpty() && !t.get(0).trim().isEmpty()) oir(t.get(0).trim());
            else noTeEscuche("No te escuché bien. Tocá el núcleo y probá otra vez.");
        }

        @Override public void onError(int e) {
            if (nucleo.estado() != Nucleo.ESCUCHANDO) return; // ya se canceló
            estadoNucleo(Nucleo.REPOSO);
            noTeEscuche(e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ? "Sin internet no te puedo escuchar."
                    : e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ? "Necesito permiso para el micrófono."
                    : "No te escuché bien. Tocá el núcleo y probá otra vez.");
        }
    };

    private void noTeEscuche(String t) {
        pregunta.setVisibility(View.GONE);
        respuesta.setTextColor(SUAVE);
        respuesta.setText(t);
    }

    /** Respaldo si el teléfono no deja escuchar desde la app: la ventana de dictado de Google. */
    private void escucharConGoogle() {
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

    // ---------- resumen, números y lo de hoy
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

        // las cajitas de números
        int nCitas = Logica.citasDeHoy(tiempos, ahora);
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
        citasSub.setText(nCitas == 0 ? "Ninguna hoy" : prox.isEmpty() ? "Ya pasaron" : "Próxima " + prox);
        debenTxt.setText(Red.dinero(fiados));
        debenSub.setText(fiados > 0.001 ? "por cobrar" : "Nadie te debe");
    }

    private LinearLayout fila(String t, String boton, String enlace) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(14), dp(10), dp(10), dp(10));
        f.setBackground(vidrio(18, false));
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
        else if (errorCaja != null) punto(sisCaja, ROJO, errorCaja.length() > 26 ? errorCaja.substring(0, 26) + "…" : errorCaja);
        else punto(sisCaja, cajaOk ? ACENTO : AMBAR, cajaOk ? "Conectada" : "Revisando…");
        punto(sisVoz, voz.lista() ? ACENTO : AMBAR, voz.lista() ? "Lista" : "Cargando…");
        if (gastado < 0) punto(sisPresupuesto, TENUE, "—");
        else {
            int pct = Logica.porcentaje(gastado, limite);
            punto(sisPresupuesto, pct >= 100 ? ROJO : pct >= 75 ? AMBAR : ACENTO, Red.dinero(gastado) + " de " + Red.dinero(limite));
        }
        punto(sisResumen, ACENTO, String.format(Locale.US, "%02d:%02d · lunes 08:00", Alarmas.horaManana(this), Alarmas.minManana(this)));
        String txt = !ok ? (errorVinculo != null ? "SIN VINCULAR" : "VINCULANDO") : sinConexion ? "SIN INTERNET" : errorCaja != null ? "REVISAR CAJA" : "EN LÍNEA";
        punto(chip, !ok ? (errorVinculo != null ? ROJO : AMBAR) : sinConexion || errorCaja != null ? AMBAR : ACENTO, txt);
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
        estado.setVisibility(estado.getText().length() == 0 ? View.GONE : View.VISIBLE);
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
            estado.setVisibility(View.VISIBLE);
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
        if (res != RESULT_OK || data == null) { estado.setText("Sin permiso para ver la pantalla, la burbuja no puede ayudarte."); estado.setVisibility(View.VISIBLE); return; }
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

    /** Un pedazo de una fila de cajitas: «cuanto» es su ancho relativo; todas quedan del mismo alto. */
    private LinearLayout.LayoutParams peso(float cuanto, boolean izquierda) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, cuanto);
        if (izquierda) lp.rightMargin = dp(5); else lp.leftMargin = dp(5);
        return lp;
    }

    private LinearLayout filaDeCajitas() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        return f;
    }

    private View seccion(String t) {
        TextView v = texto(t, 12, TENUE);
        v.setTypeface(techoSemi);
        v.setLetterSpacing(0.22f);
        v.setPadding(dp(4), dp(30), 0, dp(10));
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    /** Vidrio: blanco casi transparente con un brillo arriba a la izquierda y un borde fino. «Resaltado» se tiñe del acento. */
    private GradientDrawable vidrio(int radio, boolean resaltado) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                resaltado ? new int[]{Paleta.conAlfa(ACENTO, 0x3A), 0x14FFFFFF} : new int[]{0x2BFFFFFF, 0x0FFFFFFF});
        g.setCornerRadius(dp(radio));
        g.setStroke(Math.max(1, dp(1)), resaltado ? Paleta.conAlfa(BRILLO, 0x99) : 0x38FFFFFF);
        return g;
    }

    /** El menú lateral: vidrio un poco más oscuro para que se lea sobre lo que pase por detrás. */
    private GradientDrawable vidrioRiel() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Paleta.conAlfa(FONDO, 0xB3), Paleta.conAlfa(FONDO, 0xD9)});
        g.setCornerRadius(dp(30));
        g.setStroke(Math.max(1, dp(1)), 0x38FFFFFF);
        return g;
    }

    private GradientDrawable redondo(int color, int radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radio));
        return g;
    }

    /** Cajita de un número: etiqueta, valor grande y una línea de detalle. */
    private LinearLayout dato(String etiqueta, TextView valor, TextView sub) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(vidrio(22, false));
        c.setPadding(dp(14), dp(12), dp(12), dp(12));
        TextView e = texto(etiqueta, 10, TENUE);
        e.setTypeface(techoSemi);
        e.setLetterSpacing(0.12f);
        unaLinea(e, 7, 10);
        c.addView(e, new LinearLayout.LayoutParams(-1, -2));
        valor.setTypeface(techoSemi);
        unaLinea(valor, 14, 22);
        c.addView(valor, margen(2));
        c.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        return c;
    }

    /** Cajita del resumen del día, con su botón de reproducir. */
    private LinearLayout cajitaResumen() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), dp(12), dp(12), dp(12));
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), vidrio(22, true), null));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView e = texto("RESUMEN DEL DÍA", 10, TENUE);
        e.setTypeface(techoSemi);
        e.setLetterSpacing(0.12f);
        unaLinea(e, 7, 10);
        t.addView(e, new LinearLayout.LayoutParams(-1, -2));
        TextView s = texto("Escuchalo en voz alta", 15, TEXTO);
        s.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.addView(s, margen(4));
        c.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView play = texto("▶", 16, FONDO);
        play.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{BRILLO, ACENTO});
        g.setShape(GradientDrawable.OVAL);
        play.setBackground(g);
        c.addView(play, new LinearLayout.LayoutParams(dp(42), dp(42)));
        c.setContentDescription("Escuchar el resumen del día");
        c.setOnClickListener(v -> { if (nucleo.estado() != Nucleo.PENSANDO) escucharResumen(true); });
        return c;
    }

    /** Cajita-botón de acción rápida: hace la pregunta y sube para ver a Zeus responder. */
    private Button accion(String t, Runnable r) {
        Button b = new Button(this);
        b.setText(t + "\n→");
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextSize(15);
        b.setTextColor(TEXTO);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(dp(14), dp(12), dp(12), dp(12));
        b.setMinHeight(dp(76));
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), vidrio(22, false), null));
        b.setOnClickListener(v -> {
            if (nucleo.estado() == Nucleo.PENSANDO) return;
            scroll.smoothScrollTo(0, 0);
            r.run();
        });
        return b;
    }

    /** La barra de abajo, siempre a la vista: escribirle, hablarle o mandar. */
    private LinearLayout barraParaEscribir() {
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Paleta.conAlfa(FONDO, 0xE6));
        g.setCornerRadius(dp(28));
        g.setStroke(Math.max(1, dp(1)), 0x40FFFFFF);
        barra.setBackground(g);
        barra.setElevation(dp(8));
        barra.setPadding(dp(18), dp(4), dp(6), dp(4));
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
        barra.addView(campo, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView mic = new ImageView(this);
        mic.setImageResource(R.drawable.ic_mic);
        mic.setImageTintList(ColorStateList.valueOf(SUAVE));
        mic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mic.setPadding(dp(10), dp(10), dp(10), dp(10));
        mic.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), null, redondo(0xFFFFFFFF, 22)));
        mic.setContentDescription("Hablarle a Zeus");
        mic.setOnClickListener(v -> { if (nucleo.estado() != Nucleo.PENSANDO) escuchar(); });
        barra.addView(mic, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView mandar = texto("↑", 20, FONDO);
        mandar.setTypeface(techoSemi);
        mandar.setGravity(Gravity.CENTER);
        GradientDrawable gm = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{BRILLO, ACENTO});
        gm.setShape(GradientDrawable.OVAL);
        mandar.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(FONDO, 0x33)), gm, null));
        mandar.setContentDescription("Mandar a Zeus");
        mandar.setOnClickListener(v -> enviar());
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(dp(44), dp(44));
        lpM.leftMargin = dp(4);
        barra.addView(mandar, lpM);
        return barra;
    }

    /** Fila del cuadro de SISTEMA; devuelve el texto de la derecha (con su lucecita). */
    private TextView filaSistema(LinearLayout cuadro, String nombre, boolean raya) {
        if (raya) {
            View r = new View(this);
            r.setBackgroundColor(0x26FFFFFF);
            cuadro.addView(r, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        }
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(11), 0, dp(11));
        f.addView(texto(nombre, 15, TEXTO), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = texto("", 14, SUAVE);
        v.setGravity(Gravity.END);
        f.addView(v, new LinearLayout.LayoutParams(-2, -2));
        cuadro.addView(f);
        return v;
    }

    /** Botón de una paleta: se ve con sus propias nubes; la escogida tiene ✓ y borde blanco. */
    private Button colorBoton(Paleta pa) {
        boolean es = pa.id.equals(P.id);
        Button b = new Button(this);
        b.setText((es ? "✓  " : "") + pa.nombre);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextSize(14);
        b.setTextColor(pa.texto);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(52));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Paleta.conAlfa(pa.nube1, 0xCC), Paleta.conAlfa(pa.nube2, 0xCC)});
        g.setCornerRadius(dp(18));
        g.setStroke(Math.max(1, dp(es ? 2 : 1)), es ? 0xFFFFFFFF : 0x38FFFFFF);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), g, null));
        b.setOnClickListener(v -> {
            if (es) return;
            Red.prefs(this).edit().putString("paleta", pa.id).apply();
            recreate();
        });
        return b;
    }

    /** Fondo de nubes de color (gradient mesh) con los colores de la paleta; no se mueve al bajar. */
    private Drawable fondoNubes() {
        float[][] nubes = {{0.05f, 0.05f, 280}, {1f, 0.28f, 300}, {0.15f, 0.62f, 320}, {0.9f, 0.86f, 280}, {0.45f, 1.02f, 300}};
        int[] colores = {Paleta.conAlfa(P.nube1, 0x6E), Paleta.conAlfa(P.nube2, 0x88), Paleta.conAlfa(P.nube3, 0xA0), Paleta.conAlfa(P.nube1, 0x48), Paleta.conAlfa(P.nube2, 0x60)};
        Drawable[] capas = new Drawable[nubes.length + 1];
        capas[0] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{FONDO, P.fondo2});
        for (int i = 0; i < nubes.length; i++) {
            GradientDrawable n = new GradientDrawable();
            n.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            n.setColors(new int[]{colores[i], Paleta.conAlfa(colores[i], 0)});
            n.setGradientCenter(nubes[i][0], nubes[i][1]);
            n.setGradientRadius(dp(nubes[i][2]));
            capas[i + 1] = n;
        }
        return new LayerDrawable(capas);
    }

    /** Que el texto quepa en una sola línea: se achica entre «min» y «max» (sp) según el espacio. */
    private void unaLinea(TextView v, int min, int max) {
        v.setMaxLines(1);
        v.setAutoSizeTextTypeUniformWithConfiguration(min, max, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    /** Botón en forma de píldora: el lleno con el degradado de acento; el otro, de vidrio. */
    private Button boton(String t, boolean lleno) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(lleno ? FONDO : TEXTO);
        GradientDrawable g;
        if (lleno) {
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{BRILLO, ACENTO});
        } else {
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x2BFFFFFF, 0x0FFFFFFF});
            g.setStroke(Math.max(1, dp(1)), 0x38FFFFFF);
        }
        g.setCornerRadius(dp(100));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(lleno ? Paleta.conAlfa(FONDO, 0x33) : 0x33FFFFFF), g, null));
        b.setMinHeight(dp(52));
        b.setStateListAnimator(null);
        if (lleno) {
            b.setElevation(dp(8));
            if (Build.VERSION.SDK_INT >= 28) { b.setOutlineAmbientShadowColor(ACENTO); b.setOutlineSpotShadowColor(ACENTO); }
        }
        return b;
    }
}
