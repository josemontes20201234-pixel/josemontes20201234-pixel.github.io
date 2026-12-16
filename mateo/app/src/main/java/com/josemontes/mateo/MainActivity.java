package com.josemontes.mateo;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.graphics.Outline;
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
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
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
    static final int PEDIR_PANTALLA = 41, ESCUCHAR = 51, PERMISOS_BURBUJA = 7, PERMISOS_ZEUS = 8, PERMISO_MICRO = 9, PERMISO_MANOS = 10, PERMISO_LLAMADA = 11;
    private static final int ROJO = 0xFFFF5A5A, AMBAR = 0xFFFFB020;

    // colores de la paleta escogida en Ajustes › Colores, y el estilo (forma de las cajitas, fondo y efectos)
    private Paleta P;
    private Estilo E;
    private Piel piel;
    private boolean animar; // false si el teléfono tiene las animaciones apagadas
    private int FONDO, ACENTO, BRILLO, TEXTO, SUAVE, TENUE;
    private Typeface techoSemi, techoTitulo;

    private TextView estado, respuesta, pendienteTxt, horaTxt, cierreTxt, metaAjusteTxt, saludo, pregunta, relojTxt, segTxt, fechaTxt, chip, nucleoTxt;
    private TextView vendidoTxt, vendidoSub, citasTxt, citasSub, debenTxt, debenSub, zeusTxt, zeusSub, metaTxt, metaSub;
    private TextView sisTelefono, sisCaja, sisVoz, sisPresupuesto, sisResumen;
    private View barraLlena, barraResto, metaLlena, metaResto, velo, selector;
    private final List<View> tarjetas = new ArrayList<>(); // las cajitas: se inclinan (holograma) o se encienden (cabina)
    private final List<FondoVivo> vivos = new ArrayList<>(), vivosSelector = new ArrayList<>();
    private Inclinacion inclinacion, inclinacionSelector;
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
    private String pendienteId, pendienteTipo, respuestaPedida;
    private JSONObject pendienteWa; // la respuesta de WhatsApp que espera el «sí» (se manda desde este teléfono)
    private final List<String> porLeer = new ArrayList<>(); // WhatsApp que llegaron mientras Zeus escuchaba, pensaba o hablaba
    private TextView correoTxt, waTxt, controlTxt;
    private Button controlPinBoton;
    // la oficina: cada ayudante de Zeus en su escritorio, visto desde arriba
    private Oficina oficina;
    private TextView oficinaTxt;
    private View secHoyV, secSistemaV, subCorreos, subWhatsApp, filaCajaV, filaMetaV, filaDebenV, secBurbujaV;
    private Button llaveBoton, correoMerakiBoton, correoPersonalBoton, agenteMerakiBoton, agentePersonalBoton, waLeerBoton;
    private boolean enPantalla; // Zeus a la vista: solo así escucha manos libres
    private ManosLibres manos;
    // la llamada con Zeus: pantalla completa con el núcleo grande, hasta que Jose cuelga
    private Llamada llamada;
    private FrameLayout capaLlamada;
    private Nucleo nucleoLlamada;
    private FondoVivo fondoLlamada;
    private TextView llamadaEstado, llamadaTiempo, llamadaVos, llamadaZeus, llamadaPendienteTxt;
    private LinearLayout llamadaPendiente;
    private Button llamadaSi;
    private long llamadaInicio, llamadaNum, vigiaDesde;
    private boolean colgarAlTerminar;
    // la llamada en segundo plano: sigue con la app escondida; si te quedás callado, queda en espera (sin micrófono) hasta «Hablar»
    private boolean enEspera, enFondo;
    private TextView fondoTxt;
    private Button fondoBoton, audifonosBoton;
    // Ajustes de Zeus: cerebro, forma de hablar, voz y tope del mes
    private LinearLayout cerebroOpciones, personalidadOpciones, topeOpciones;
    private TextView vozTxt, topeTxt;
    private ImageView manosBoton;
    private Button siBoton;
    private final JSONArray historial = new JSONArray();
    private final List<Item> items = new ArrayList<>();
    private final List<View> soloAbierto = new ArrayList<>();
    private float d;
    private final Runnable tic = new Runnable() {
        @Override public void run() { pintarReloj(); relojTxt.postDelayed(this, 1000 - System.currentTimeMillis() % 1000); }
    };

    /** Un botón del menú lateral y la sección a la que lleva. */
    private static final class Item {
        LinearLayout fila; ImageView icono; TextView nombre; View destino; Drawable marca;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        P = Paleta.porId(Red.prefs(this).getString("paleta", "lima"));
        E = Estilo.porId(Red.prefs(this).getString("estilo", Estilo.HUD.id));
        piel = new Piel(this, E, P);
        animar = ValueAnimator.areAnimatorsEnabled();
        boolean deAviso = getIntent() != null && (getIntent().getStringExtra("leer") != null || getIntent().getStringExtra("accion") != null);
        FONDO = P.fondo; ACENTO = P.acento; BRILLO = P.brillo; TEXTO = P.texto;
        SUAVE = P.suave(); TENUE = P.tenue();
        getWindow().setStatusBarColor(FONDO);
        getWindow().setNavigationBarColor(FONDO);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        techoSemi = fuente(R.font.chakra_semi, Typeface.create("sans-serif-condensed", Typeface.BOLD));
        techoTitulo = fuente(R.font.chakra_negra_italica, Typeface.create("sans-serif-black", Typeface.ITALIC));
        voz = new Voz(this);
        manos = new ManosLibres(this, new ManosLibres.Oyente() {
            @Override public void dijeronZeus(String orden) {
                if (orden.isEmpty()) { pitar(); raiz.postDelayed(() -> { if (enPantalla) escuchar(); }, 450); } // solo «Zeus»: te escucha la orden
                else oir(orden);
            }

            @Override public void noSePuede(String motivo) {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                pintarManos();
                respuesta.setText(motivo);
            }
        });
        llamada = new Llamada(this, new Llamada.Oyente() {
            @Override public void escuchando() { estadoNucleo(Nucleo.ESCUCHANDO); }
            @Override public void nivel(float n) { nucleo.nivel(n); if (nucleoLlamada != null) nucleoLlamada.nivel(n); }
            @Override public void oyendo(String t) { if (llamadaVos != null) llamadaVos.setText("Vos: «" + t + "…»"); }
            @Override public void dijo(String t) { dijoEnLlamada(t); }
            @Override public void silencio(int accion) {
                if (enFondo && !enPantalla) { ponerEnEspera(); return; } // con la música sonando no pregunta ni cuelga: espera
                if (accion == Logica.LLAMADA_PREGUNTAR) decirEnLlamada("¿Seguís ahí?");
                else despedirse("Como ya no te oigo, cuelgo. " + Logica.despedidaLlamada(Zeus.personalidad(MainActivity.this)));
            }
            @Override public void problema(String motivo) { colgar(); contestar(motivo, true); }
        });
        voz.alHablar(() -> runOnUiThread(() -> { if (enLlamada()) llamada.pausar(); estadoNucleo(Nucleo.HABLANDO); }),
                () -> runOnUiThread(this::terminoDeHablar));
        limite = Red.prefs(this).getFloat("limite", 3f);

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
        cajaNucleo.setBackground(piel.tarjeta(26, true));
        tarjetas.add(cajaNucleo);
        nucleo = new Nucleo(this, P);
        nucleo.setOnClickListener(v -> tocarMicrofono());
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
        filaCajaV = filaA;

        // ---------- la conversación con Zeus
        LinearLayout charla = new LinearLayout(this);
        charla.setOrientation(LinearLayout.VERTICAL);
        charla.setBackground(piel.tarjeta(22, false));
        tarjetas.add(charla);
        charla.setPadding(dp(16), dp(12), dp(16), dp(14));
        pregunta = texto("", 13, TENUE);
        pregunta.setVisibility(View.GONE);
        charla.addView(pregunta);
        respuesta = texto("Tocá el núcleo para llamar a Zeus, o escribile abajo.", 16, SUAVE);
        respuesta.setOnClickListener(v -> { if (pregunta.getVisibility() == View.VISIBLE) voz.decir(respuesta.getText().toString()); });
        charla.addView(respuesta, margen(2));
        pendienteCaja = new LinearLayout(this);
        pendienteCaja.setOrientation(LinearLayout.VERTICAL);
        pendienteTxt = texto("", 15, TEXTO);
        pendienteCaja.addView(pendienteTxt);
        LinearLayout siNo = new LinearLayout(this);
        siNo.setOrientation(LinearLayout.HORIZONTAL);
        Button si = boton("Sí, anotalo", true), no = boton("No", false);
        siBoton = si;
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

        // ---------- la meta del mes: lo que Meraki te va dejando (ventas − gastos) y cuánto falta por día
        metaTxt = texto("—", 22, TEXTO); metaSub = texto("", 11, TENUE);
        LinearLayout cm = dato("META DEL MES", metaTxt, metaSub);
        unaLinea(metaSub, 8, 11);
        LinearLayout barraM = new LinearLayout(this);
        barraM.setOrientation(LinearLayout.HORIZONTAL);
        metaLlena = new View(this);
        metaLlena.setBackground(redondo(ACENTO, 4));
        metaResto = new View(this);
        metaResto.setBackground(redondo(0x26FFFFFF, 4));
        barraM.addView(metaLlena, new LinearLayout.LayoutParams(0, dp(5), 0f));
        barraM.addView(metaResto, new LinearLayout.LayoutParams(0, dp(5), 100f));
        cm.addView(barraM, margen(8));
        cm.setContentDescription("Meta del mes. Dejá apretado para cambiarla.");
        cm.setOnLongClickListener(v -> { cambiarMeta(); return true; });
        LinearLayout filaM = filaDeCajitas();
        filaMetaV = filaM;
        filaM.addView(cm, peso(1.6f, true));
        filaM.addView(accion("¿Cómo voy en el mes?", () -> oir("¿Cómo voy con mi meta del mes?")), peso(1f, false));
        col.addView(filaM, margen(10));

        // ---------- más cajitas: lo que te deben, el resumen, las acciones rápidas y el gasto de Zeus
        debenTxt = texto("—", 22, TEXTO); debenSub = texto("", 11, TENUE);
        LinearLayout filaC = filaDeCajitas();
        filaDebenV = filaC;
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

        // ---------- la oficina: los ayudantes de Zeus en sus escritorios, vistos desde arriba
        View secOficina = seccion("OFICINA");
        col.addView(secOficina);
        oficinaTxt = texto("", 13, SUAVE);
        col.addView(oficinaTxt);
        oficina = new Oficina(this, P, animar, techoSemi);
        oficina.alTocar(this::tocarEscritorio);
        col.addView(oficina, margen(10));
        col.addView(texto("Verde tecleando: trabajando. Naranja con «?»: te espera. Gris con ✓: listo. Silla vacía: no hay nada. Tocá un escritorio para ir a lo suyo; el de Posts del día le pide a Zeus que te proponga uno, y los de Programadores abren sus compilaciones en GitHub.", 12, TENUE), margen(8));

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
        secHoyV = secHoy;
        secSistemaV = secSistema;
        LinearLayout sis = new LinearLayout(this);
        sis.setOrientation(LinearLayout.VERTICAL);
        sis.setBackground(piel.tarjeta(22, false));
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
        cierreTxt = texto("", 15, TEXTO);
        col.addView(cierreTxt, margen(18));
        Button cambiarCierre = boton("Cambiar la hora del cierre", false);
        cambiarCierre.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            Red.prefs(this).edit().putInt("hora_cierre", h).putInt("min_cierre", m).apply();
            Alarmas.programarCierre(this);
            pintarHora();
            pintarMeta();
        }, Alarmas.horaCierre(this), Alarmas.minCierre(this), false).show());
        col.addView(cambiarCierre, margen(10));
        metaAjusteTxt = texto("", 15, TEXTO);
        col.addView(metaAjusteTxt, margen(18));
        Button cambiarMetaB = boton("Cambiar la meta del mes", false);
        cambiarMetaB.setOnClickListener(v -> cambiarMeta());
        col.addView(cambiarMetaB, margen(10));

        // Zeus: con qué cerebro piensa, cómo te habla, con qué voz, su tope del mes y lo que sabe hacer
        col.addView(subtitulo("CEREBRO DE ZEUS"), margen(22));
        cerebroOpciones = new LinearLayout(this);
        cerebroOpciones.setOrientation(LinearLayout.VERTICAL);
        col.addView(cerebroOpciones);
        col.addView(subtitulo("CÓMO TE HABLA"), margen(22));
        personalidadOpciones = new LinearLayout(this);
        personalidadOpciones.setOrientation(LinearLayout.VERTICAL);
        col.addView(personalidadOpciones);
        col.addView(subtitulo("VOZ DE ZEUS"), margen(22));
        vozTxt = texto("", 15, TEXTO);
        col.addView(vozTxt, margen(8));
        Button escogerVoz = boton("Escoger la voz", false);
        escogerVoz.setOnClickListener(v -> escogerVoz());
        col.addView(escogerVoz, margen(10));
        col.addView(deslizador("Tono (a la izquierda, más grave)", "voz_tono", Voz.TONO, 0.5f, 1.5f), margen(14));
        col.addView(deslizador("Velocidad", "voz_velocidad", Voz.VELOCIDAD, 0.6f, 1.6f), margen(8));
        LinearLayout filaVoz = new LinearLayout(this);
        filaVoz.setOrientation(LinearLayout.HORIZONTAL);
        Button probarVoz = boton("Probar", true), masVoces = boton("Bajar más voces", false);
        probarVoz.setOnClickListener(v -> { voz.aplicarAjustes(); voz.decir(Logica.saludoLlamada(Zeus.personalidad(this))); });
        masVoces.setOnClickListener(v -> bajarVoces());
        filaVoz.addView(probarVoz, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lpMas = new LinearLayout.LayoutParams(0, -2, 1.4f);
        lpMas.leftMargin = dp(10);
        filaVoz.addView(masVoces, lpMas);
        col.addView(filaVoz, margen(10));
        col.addView(subtitulo("TOPE DEL MES"), margen(22));
        topeTxt = texto("", 15, TEXTO);
        col.addView(topeTxt, margen(8));
        topeOpciones = new LinearLayout(this);
        topeOpciones.setOrientation(LinearLayout.HORIZONTAL);
        col.addView(topeOpciones, margen(10));
        col.addView(subtitulo("LO QUE SABE HACER ZEUS"), margen(22));
        Button sabe = boton("Ver la lista", false);
        sabe.setOnClickListener(v -> verHabilidades());
        col.addView(sabe, margen(10));
        pintarAjustesZeus();

        // los correos de Gmail (con la app de Google de Jose): sus datos se pegan aquí y nunca se guardan en el teléfono
        subCorreos = subtitulo("CORREOS");
        col.addView(subCorreos, margen(22));
        correoTxt = texto("", 15, TEXTO);
        col.addView(correoTxt, margen(8));
        llaveBoton = boton("Pegar los datos de tu app de Google", true);
        llaveBoton.setOnClickListener(v -> pegarAppGoogle());
        col.addView(llaveBoton, margen(10));
        correoMerakiBoton = boton("Conectar el correo de Meraki", false);
        correoMerakiBoton.setOnClickListener(v -> tocarCorreo("meraki"));
        col.addView(correoMerakiBoton, margen(10));
        agenteMerakiBoton = boton("", false);
        agenteMerakiBoton.setOnClickListener(v -> cambiarAgente("meraki"));
        col.addView(agenteMerakiBoton, margen(10));
        correoPersonalBoton = boton("Conectar tu correo personal", false);
        correoPersonalBoton.setOnClickListener(v -> tocarCorreo("personal"));
        col.addView(correoPersonalBoton, margen(10));
        agentePersonalBoton = boton("", false);
        agentePersonalBoton.setOnClickListener(v -> cambiarAgente("personal"));
        col.addView(agentePersonalBoton, margen(10));
        Button revisarCorreo = boton("Revisar", false);
        revisarCorreo.setOnClickListener(v -> refrescarCorreo());
        col.addView(revisarCorreo, margen(10));

        // WhatsApp Business, por el acceso a las notificaciones
        subWhatsApp = subtitulo("WHATSAPP");
        col.addView(subWhatsApp, margen(22));
        waTxt = texto("", 15, TEXTO);
        col.addView(waTxt, margen(8));
        Button accesoWa = boton("Dar acceso a las notificaciones", false);
        accesoWa.setOnClickListener(v -> darAccesoWhatsApp());
        col.addView(accesoWa, margen(10));
        waLeerBoton = boton("", false);
        waLeerBoton.setOnClickListener(v -> {
            SharedPreferences pr = Red.prefs(this);
            pr.edit().putBoolean("wa_leer", !pr.getBoolean("wa_leer", true)).apply();
            pintarWhatsApp();
        });
        col.addView(waLeerBoton, margen(10));

        // el control del teléfono (Accesibilidad): Zeus abre y maneja apps por voz, con tu PIN para lo delicado
        col.addView(subtitulo("CONTROL DEL TELÉFONO"), margen(22));
        controlTxt = texto("", 15, TEXTO);
        col.addView(controlTxt, margen(8));
        Button activarControl = boton("Activar en Accesibilidad", true);
        activarControl.setOnClickListener(v -> abrirAccesibilidad());
        col.addView(activarControl, margen(10));
        controlPinBoton = boton("", false);
        controlPinBoton.setOnClickListener(v -> cambiarPin());
        col.addView(controlPinBoton, margen(10));

        // la llamada en segundo plano, con la música sonando
        col.addView(subtitulo("LLAMADA EN SEGUNDO PLANO"), margen(22));
        fondoTxt = texto("", 15, TEXTO);
        col.addView(fondoTxt, margen(8));
        fondoBoton = boton("", false);
        fondoBoton.setOnClickListener(v -> {
            SharedPreferences pr = Red.prefs(this);
            pr.edit().putBoolean("fondo", !pr.getBoolean("fondo", true)).apply();
            pintarFondo();
        });
        col.addView(fondoBoton, margen(10));
        audifonosBoton = boton("", false);
        audifonosBoton.setOnClickListener(v -> {
            SharedPreferences pr = Red.prefs(this);
            pr.edit().putBoolean("bt_audifonos", !pr.getBoolean("bt_audifonos", false)).apply();
            pintarFondo();
        });
        col.addView(audifonosBoton, margen(10));
        Button dormir = boton("Que Android no duerma a Zeus", false);
        dormir.setOnClickListener(v -> noDormirZeus());
        col.addView(dormir, margen(10));

        col.addView(subtitulo("ESTILO DE ZEUS"), margen(22));
        for (int i = 0; i < Estilo.TODOS.length; i += 2) {
            LinearLayout fe = filaDeCajitas();
            fe.addView(tarjetaEstilo(Estilo.TODOS[i], false), peso(1f, true));
            if (i + 1 < Estilo.TODOS.length) fe.addView(tarjetaEstilo(Estilo.TODOS[i + 1], false), peso(1f, false));
            col.addView(fe, margen(8));
        }
        col.addView(subtitulo("COLORES DE ZEUS"), margen(22));
        for (int i = 0; i < Paleta.TODAS.length; i += 2) {
            LinearLayout fp = filaDeCajitas();
            fp.addView(colorBoton(Paleta.TODAS[i]), peso(1f, true));
            if (i + 1 < Paleta.TODAS.length) fp.addView(colorBoton(Paleta.TODAS[i + 1]), peso(1f, false));
            col.addView(fp, margen(8));
        }

        // ---------- la burbuja
        View secBurbuja = seccion("LA BURBUJA");
        secBurbujaV = secBurbuja;
        col.addView(secBurbuja);
        col.addView(texto("Tocá la burbuja en cualquier app y Zeus te dice lo que ve en tu pantalla. Dejala apretada para preguntarle con tu voz.", 15, SUAVE));
        encender = boton("Encender la burbuja", true);
        encender.setOnClickListener(v -> encender());
        col.addView(encender, margen(12));
        Button apagar = boton("Apagar la burbuja", false);
        apagar.setOnClickListener(v -> { stopService(new Intent(this, Ojo.class)); pintar(); });
        col.addView(apagar, margen(10));
        TextView nota = texto("Las respuestas de WhatsApp y de correo que le pedís a Zeus salen solo cuando le decís que sí. Si encendés el agente de correos, contesta solo lo sencillo y te avisa; lo de plata, bancos, Hacienda y lo delicado siempre te lo deja a vos. Para anotar en la Caja siempre te pregunta primero. Tiene el tope del mes que escogés en Ajustes y te avisa cuando va usando cada cuarto.", 13, TENUE);
        nota.setPadding(0, dp(24), 0, 0);
        col.addView(nota);

        // ---------- todo junto: fondo (nubes o el del estilo), contenido, velo, barra para escribir y menú lateral
        raiz = new FrameLayout(this);
        FondoVivo fondo = null;
        if (E == Estilo.VIDRIO) raiz.setBackground(piel.nubes());
        else {
            raiz.setBackgroundColor(FONDO);
            fondo = new FondoVivo(this, E, P, animar);
            vivos.add(fondo);
            if (E.inclina) { fondo.setScaleX(1.06f); fondo.setScaleY(1.06f); } // un poco más grande: al correrse no se ven las orillas
            raiz.addView(fondo, new FrameLayout.LayoutParams(-1, -1));
        }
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
        riel.setBackground(piel.riel());
        riel.setPadding(dp(7), dp(10), dp(7), dp(10));
        armarRiel(new View[]{null, secOficina, secHoy, secSistema, secAjustes, secBurbuja});
        FrameLayout.LayoutParams lpR = new FrameLayout.LayoutParams(-2, -1, Gravity.START);
        lpR.setMargins(dp(10), dp(10), 0, dp(10));
        raiz.addView(riel, lpR);
        setContentView(raiz);

        // efectos del estilo: las cajitas que se inclinan (holograma), la entrada y el selector de la primera vez
        if (E.inclina && animar) {
            inclinacion = new Inclinacion(this);
            for (View t : tarjetas) inclinacion.agregar(t);
            inclinacion.fondo(fondo);
        }
        boolean elegido = Red.prefs(this).getBoolean("estilo_elegido", false);
        if (!elegido && !deAviso) mostrarSelector();
        else if (b == null && !deAviso && animar && E.arranque) {
            Arranque a = new Arranque(this, P, techoTitulo, techoSemi, null);
            raiz.addView(a, new FrameLayout.LayoutParams(-1, -1));
            a.empezar();
        } else if (b == null && animar && E.cabina) encenderCabina();

        Avisos.canales(this);
        pedirPermisos();
        Alarmas.programarTodo(this);
        pintarHora();
        repintarHoy();
        try { pintarGasto(new JSONObject(Red.prefs(this).getString("agenda", "{}"))); } catch (Exception ignored) {}
        pintarMeta();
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
        if (i != null && "orden".equals(i.getStringExtra("accion"))) { // solo órdenes sencillas («abrí Contactos»); nunca el cerebro
            String t = i.getStringExtra("texto");
            i.removeExtra("accion");
            if (t != null) raiz.postDelayed(() -> ordenLocal(t), 300);
            return;
        }
        if (i != null && "escuchar".equals(i.getStringExtra("accion"))) { // desde el widget: te escucha apenas abre
            i.removeExtra("accion");
            raiz.postDelayed(this::llamar, 500);
            return;
        }
        String leer = i == null ? null : i.getStringExtra("leer");
        if ("manana".equals(leer)) {
            i.removeExtra("leer");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Avisos.ID_MANANA);
            escucharResumen(true);
        } else if ("cierre".equals(leer)) {
            i.removeExtra("leer");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Avisos.ID_CIERRE);
            String t = Red.prefs(this).getString("cierre_texto", "");
            if (t.isEmpty()) return;
            scroll.smoothScrollTo(0, 0);
            pregunta.setText("Cierre del día");
            pregunta.setVisibility(View.VISIBLE);
            respuesta.setTextColor(TEXTO);
            respuesta.setText(t);
            voz.decir(t);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        enPantalla = true;
        Notis.oyente = this::llegaronWhatsApp;
        pintarWhatsApp();
        pintarControl();
        pintarFondo();
        if (enLlamada() && enEspera) despertarLlamada(); // volviste a Zeus: te escucha otra vez
        pintarCorreo();
        if (System.currentTimeMillis() - Red.prefs(this).getLong("correo_conectando", 0) < 15 * 60000L) refrescarCorreo(); // volvió de conectar un correo
        saludo.setText(Logica.saludo(System.currentTimeMillis()) + ", Jose");
        if (nucleo.estado() == Nucleo.ESCUCHANDO) estadoNucleo(Nucleo.REPOSO);
        nucleo.seguir();
        for (FondoVivo f : vivos) f.seguir();
        for (FondoVivo f : vivosSelector) f.seguir();
        oficina.seguir();
        pintarOficina();
        if (inclinacion != null) inclinacion.empezar();
        if (inclinacionSelector != null) inclinacionSelector.empezar();
        if (manos.encendido() && nucleo.estado() == Nucleo.REPOSO) manos.seguir();
        relojTxt.removeCallbacks(tic);
        tic.run();
        vincular();
        pintar();
        pintarMeta();
        actualizar(false);
    }

    @Override
    protected void onPause() {
        // con la app escondida (o la pantalla apagada) la llamada sigue si está en segundo plano; si no, se cuelga
        if (capaLlamada != null && !(enFondo && EnFondo.corriendo)) colgar();
        enPantalla = false; // con la app escondida el micrófono descansa, aunque Zeus termine de hablar después
        Notis.oyente = null; // y los WhatsApp no se leen en voz alta
        porLeer.clear();
        if (raiz != null) raiz.removeCallbacks(oirRespuesta);
        if (oido != null && nucleo.estado() == Nucleo.ESCUCHANDO) { oido.cancel(); estadoNucleo(Nucleo.REPOSO); }
        nucleo.pausar();
        for (FondoVivo f : vivos) f.pausar();
        for (FondoVivo f : vivosSelector) f.pausar();
        oficina.pausar();
        if (inclinacion != null) inclinacion.parar();
        if (inclinacionSelector != null) inclinacionSelector.parar();
        if (manos.encendido()) manos.pausar();
        relojTxt.removeCallbacks(tic);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (capaLlamada != null) colgar();
        else if (selector != null) quitarSelector(true);
        else if (rielAbierto) abrirRiel(false);
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (oido != null) oido.destroy();
        llamada.colgar();
        terminarFondo();
        manos.apagar();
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

        String[] nombres = {"Inicio", "Oficina", "Hoy", "Sistema", "Ajustes", "La burbuja"};
        int[] iconos = {R.drawable.ic_inicio, R.drawable.ic_oficina, R.drawable.ic_hoy, R.drawable.ic_sistema, R.drawable.ic_ajustes, R.drawable.ic_burbuja};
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
            if (es && it.marca == null) it.marca = piel.escogido();
            if (it.fila.getBackground() != (es ? it.marca : null)) it.fila.setBackground(es ? it.marca : null);
            it.icono.setImageTintList(ColorStateList.valueOf(es ? piel.colorEscogido() : SUAVE));
            it.nombre.setTextColor(es ? piel.colorEscogido() : TEXTO);
        }
    }

    // ---------- hablar o escribirle a Zeus
    private void estadoNucleo(int e) {
        if (enLlamada()) { estadoEnLlamada(e); return; }
        nucleo.estado(e);
        boolean libres = manos != null && manos.encendido();
        nucleoTxt.setText(e == Nucleo.ESCUCHANDO ? "ESCUCHANDO…" : e == Nucleo.PENSANDO ? "PENSANDO…" : e == Nucleo.HABLANDO ? "HABLANDO…" : libres ? "DECÍ «ZEUS»" : "SISTEMA LISTO");
        if (e == Nucleo.REPOSO && !porLeer.isEmpty() && raiz != null) { raiz.removeCallbacks(leerWhatsAppLuego); raiz.postDelayed(leerWhatsAppLuego, 500); }
        if (!libres || raiz == null) return;
        // mientras Zeus escucha, piensa o habla, no se oye a sí mismo; si quedó preguntando «¿Lo anoto?», escucha el sí o el no una vez
        raiz.removeCallbacks(oirRespuesta);
        int q = Logica.queHaceManos(e == Nucleo.REPOSO, enPantalla, pendienteId, respuestaPedida);
        if (q == Logica.MANOS_PAUSA) manos.pausar();
        else if (q == Logica.MANOS_RESPUESTA) raiz.postDelayed(oirRespuesta, 900);
        else manos.seguir();
    }

    /** Manos libres con algo pendiente: cuando Zeus termina de preguntar, escucha la respuesta sin que digás «Zeus». */
    private final Runnable oirRespuesta = () -> {
        if (!manos.encendido()) return;
        int q = Logica.queHaceManos(nucleo.estado() == Nucleo.REPOSO, enPantalla, pendienteId, respuestaPedida);
        if (q == Logica.MANOS_PAUSA) { manos.pausar(); return; }
        if (q == Logica.MANOS_ZEUS) { manos.seguir(); return; } // ya no hay qué preguntar: nunca se queda sordo
        respuestaPedida = pendienteId;
        escuchar();
    };

    /** Enciende o apaga manos libres: con la app abierta, decís «Zeus…» sin tocar el teléfono (la pantalla se queda encendida). */
    private void alternarManos() {
        if (manos.encendido()) {
            manos.apagar();
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            pintarManos();
            estadoNucleo(nucleo.estado());
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PERMISO_MANOS);
            return;
        }
        manos.encender();
        if (!manos.encendido()) return;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        pintarManos();
        respuesta.setTextColor(SUAVE);
        respuesta.setText("Manos libres encendido: decí «Zeus» y lo que necesités. La pantalla se queda encendida mientras tanto.");
        voz.decir("Manos libres. Decí Zeus y lo que necesités.");
    }

    private void pintarManos() {
        boolean on = manos.encendido();
        manosBoton.setImageTintList(ColorStateList.valueOf(on ? BRILLO : SUAVE));
        manosBoton.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), on ? redondo(Paleta.conAlfa(ACENTO, 0x40), 22) : null, redondo(0xFFFFFFFF, 22)));
        manosBoton.setContentDescription(on ? "Apagar manos libres" : "Encender manos libres");
        if (nucleo.estado() == Nucleo.REPOSO) nucleoTxt.setText(on ? "DECÍ «ZEUS»" : "SISTEMA LISTO");
    }

    /** Un pitido cortito: Zeus te oyó decir su nombre. */
    private void pitar() {
        try {
            ToneGenerator t = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70);
            t.startTone(ToneGenerator.TONE_PROP_ACK, 150);
            raiz.postDelayed(t::release, 400);
        } catch (RuntimeException ignored) {}
    }

    // ---------- la llamada con Zeus: escucha, contesta y vuelve a escuchar hasta que Jose cuelga
    private boolean enLlamada() { return llamada != null && llamada.activa(); }

    /** El núcleo o el micrófono: llaman a Zeus (si estaba escuchando una sola vez, ese toque es «ya terminé»). */
    private void tocarMicrofono() {
        int e = nucleo.estado();
        if (e == Nucleo.ESCUCHANDO) escuchar();
        else if (e != Nucleo.PENSANDO) llamar();
    }

    /** La llamada: pantalla completa con el núcleo grande; las partículas se quedan hasta que colgás. */
    private void llamar() {
        if (enLlamada() || capaLlamada != null) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PERMISO_LLAMADA);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { escuchar(); return; } // sin dictado dentro de la app: la ventana de Google, una pregunta a la vez
        voz.callar();
        if (oido != null && nucleo.estado() == Nucleo.ESCUCHANDO) oido.cancel();
        raiz.removeCallbacks(oirRespuesta);
        if (manos.encendido()) manos.pausar();
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(campo.getWindowToken(), 0);
        campo.clearFocus();
        if (rielAbierto) abrirRiel(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mostrarLlamada();
        llamadaInicio = System.currentTimeMillis();
        llamadaNum++;
        colgarAlTerminar = false;
        enEspera = false;
        llamada.empezar();
        empezarFondo();
        nucleo.estado(Nucleo.REPOSO);
        nucleoLlamada.estado(Nucleo.REPOSO);
        llamadaEstado.setText("Conectando…");
        pintarReloj();
        nucleo.pausar(); // la portada queda tapada: no se dibuja
        for (FondoVivo f : vivos) f.pausar();
        decirEnLlamada(Logica.saludoLlamada(Zeus.personalidad(this)));
    }

    private void mostrarLlamada() {
        capaLlamada = new FrameLayout(this);
        capaLlamada.setClickable(true); // lo de abajo no se toca durante la llamada
        capaLlamada.setElevation(dp(40)); // encima de todo, también de la barra de vidrio (que tiene sombra)
        if (E == Estilo.VIDRIO) capaLlamada.setBackground(piel.nubes());
        else {
            capaLlamada.setBackgroundColor(FONDO);
            fondoLlamada = new FondoVivo(this, E, P, animar);
            capaLlamada.addView(fondoLlamada, new FrameLayout.LayoutParams(-1, -1));
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(22), dp(26), dp(22), dp(22));
        TextView titulo = texto("LLAMADA CON ZEUS", 12, TENUE);
        titulo.setTypeface(techoSemi);
        titulo.setLetterSpacing(0.22f);
        col.addView(titulo);
        llamadaTiempo = texto("00:00", 16, BRILLO);
        llamadaTiempo.setTypeface(techoSemi);
        col.addView(llamadaTiempo, margen(2));
        int lado = Math.min(getResources().getDisplayMetrics().widthPixels - dp(44), dp(320));
        nucleoLlamada = new Nucleo(this, P);
        nucleoLlamada.setContentDescription("Núcleo de Zeus: tocalo para interrumpirlo, o para mandar lo que dijiste");
        nucleoLlamada.setOnClickListener(v -> tocarNucleoLlamada());
        LinearLayout.LayoutParams lpN = new LinearLayout.LayoutParams(lado, lado);
        lpN.topMargin = dp(14);
        col.addView(nucleoLlamada, lpN);
        llamadaEstado = texto("", 14, BRILLO);
        llamadaEstado.setTypeface(techoSemi);
        llamadaEstado.setGravity(Gravity.CENTER);
        col.addView(llamadaEstado, margen(8));
        ScrollView sv = new ScrollView(this);
        LinearLayout charla = new LinearLayout(this);
        charla.setOrientation(LinearLayout.VERTICAL);
        llamadaVos = texto("", 14, TENUE);
        llamadaZeus = texto("", 17, TEXTO);
        charla.addView(llamadaVos);
        charla.addView(llamadaZeus, margen(6));
        sv.addView(charla);
        LinearLayout.LayoutParams lpS = new LinearLayout.LayoutParams(-1, 0, 1f);
        lpS.topMargin = dp(14);
        col.addView(sv, lpS);
        llamadaPendiente = new LinearLayout(this);
        llamadaPendiente.setOrientation(LinearLayout.VERTICAL);
        llamadaPendiente.setBackground(piel.tarjeta(22, false));
        llamadaPendiente.setPadding(dp(16), dp(12), dp(16), dp(14));
        llamadaPendienteTxt = texto("", 15, TEXTO);
        llamadaPendiente.addView(llamadaPendienteTxt);
        LinearLayout siNo = new LinearLayout(this);
        siNo.setOrientation(LinearLayout.HORIZONTAL);
        llamadaSi = boton("Sí", true);
        llamadaSi.setOnClickListener(v -> confirmar(true));
        Button no = boton("No", false);
        no.setOnClickListener(v -> confirmar(false));
        siNo.addView(llamadaSi, new LinearLayout.LayoutParams(0, -2, 2));
        LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(0, -2, 1);
        lpNo.leftMargin = dp(10);
        siNo.addView(no, lpNo);
        llamadaPendiente.addView(siNo, margen(10));
        col.addView(llamadaPendiente, margen(10));
        LinearLayout colgarB = new LinearLayout(this);
        colgarB.setOrientation(LinearLayout.HORIZONTAL);
        colgarB.setGravity(Gravity.CENTER);
        colgarB.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), redondo(ROJO, 28), null));
        ImageView tel = new ImageView(this);
        tel.setImageResource(R.drawable.ic_colgar);
        tel.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
        colgarB.addView(tel, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView colgarTxt = texto("Colgar", 17, 0xFFFFFFFF);
        colgarTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lpCt = new LinearLayout.LayoutParams(-2, -2);
        lpCt.leftMargin = dp(10);
        colgarB.addView(colgarTxt, lpCt);
        colgarB.setClickable(true);
        colgarB.setFocusable(true);
        colgarB.setContentDescription("Colgar");
        colgarB.setOnClickListener(v -> colgar());
        LinearLayout.LayoutParams lpC = new LinearLayout.LayoutParams(-1, dp(56));
        lpC.topMargin = dp(14);
        col.addView(colgarB, lpC);
        capaLlamada.addView(col, new FrameLayout.LayoutParams(-1, -1));
        raiz.addView(capaLlamada, new FrameLayout.LayoutParams(-1, -1));
        pintarPendienteLlamada();
    }

    /** El núcleo grande: si Zeus habla, lo interrumpís; si te está escuchando, ya terminaste de hablar. */
    private void tocarNucleoLlamada() {
        int e = nucleoLlamada.estado();
        if (e == Nucleo.HABLANDO) voz.callar(); // al callarse vuelve a escuchar
        else if (e == Nucleo.ESCUCHANDO) llamada.mandarYa();
        else if (e == Nucleo.REPOSO) { if (enEspera) despertarLlamada(); else llamada.aEscuchar(0); }
    }

    /** En la llamada el núcleo grande muestra lo que pasa; cuando Zeus queda libre, vuelve a escuchar (nunca se queda dormido). */
    private void estadoEnLlamada(int e) {
        nucleo.estado(e);
        if (nucleoLlamada == null) return;
        nucleoLlamada.estado(e);
        llamadaEstado.setText(Logica.textoLlamada(e));
        if (manos.encendido()) manos.pausar();
        if (e == Nucleo.REPOSO) vigilar(800);
    }

    private void vigilar(long ms) {
        vigiaDesde = android.os.SystemClock.uptimeMillis();
        raiz.removeCallbacks(vigiaLlamada);
        raiz.postDelayed(vigiaLlamada, ms);
    }

    /** Cuida que la llamada nunca se quede sorda: cuando Zeus deja de hablar o de pensar, vuelve a escuchar (o cuelga si se despidió). */
    private final Runnable vigiaLlamada = new Runnable() {
        @Override public void run() {
            if (!enLlamada()) return;
            if (voz.hablando()) {
                if (android.os.SystemClock.uptimeMillis() - vigiaDesde < 120_000) { raiz.postDelayed(this, 400); return; }
                voz.callar(); // nadie habla dos minutos seguidos: la voz del teléfono se trabó
            }
            if (colgarAlTerminar) { colgar(); return; }
            if (enEspera || nucleo.estado() == Nucleo.PENSANDO || llamada.atenta()) return;
            llamada.aEscuchar(0);
        }
    };

    private final Runnable colgarYa = this::colgar;

    /** Zeus terminó de hablar (o lo interrumpiste): en la llamada vuelve a escuchar al ratito. */
    private void terminoDeHablar() {
        if (enLlamada()) { vigilar(250); return; }
        if (nucleo.estado() == Nucleo.HABLANDO) estadoNucleo(Nucleo.REPOSO);
    }

    private void dijoEnLlamada(String t) {
        if (llamadaVos != null) llamadaVos.setText("Vos: «" + t + "»");
        if (Logica.esColgar(t)) despedirse(Logica.despedidaLlamada(Zeus.personalidad(this)));
        else oir(t);
    }

    /** Zeus dice algo en la llamada; cuando termina, vuelve a escuchar. */
    private void decirEnLlamada(String t) {
        llamada.pausar();
        if (llamadaZeus != null) llamadaZeus.setText(t);
        voz.decir(t);
        vigilar(1500); // por si la voz del teléfono no avisa (o todavía no está lista): igual vuelve a escuchar
    }

    private void despedirse(String t) {
        colgarAlTerminar = true;
        decirEnLlamada(t);
        raiz.removeCallbacks(colgarYa);
        raiz.postDelayed(colgarYa, 8000); // por si la voz no avisa que terminó
    }

    // ---------- la llamada en segundo plano (EnFondo)

    private void empezarFondo() {
        enFondo = false;
        if (!Red.prefs(this).getBoolean("fondo", true)) return;
        EnFondo.oyente = new EnFondo.Oyente() {
            @Override public void hablar() { runOnUiThread(() -> { if (enLlamada()) { pitar(); despertarLlamada(); } }); }
            @Override public void colgar() { runOnUiThread(MainActivity.this::colgar); }
        };
        Control.alTerminar = () -> { if (enLlamada() && enEspera) raiz.postDelayed(this::despertarLlamada, 600); };
        String bt = Audio.usarAudifonos(this);
        enFondo = EnFondo.empezar(this, bt == null ? "Zeus te escucha aunque salgás de la app." : "Zeus te escucha por " + bt + ".");
    }

    private void terminarFondo() {
        enFondo = false;
        enEspera = false;
        EnFondo.oyente = null;
        Control.alTerminar = null;
        EnFondo.parar(this);
        Audio.soltarAudifonos(this);
    }

    /** Te quedaste callado (o Zeus está manejando el teléfono): el micrófono descansa para que la música siga, hasta «Hablar». */
    private void ponerEnEspera() {
        if (!enLlamada()) return;
        enEspera = true;
        llamada.pausar();
        estadoEnLlamada(Nucleo.REPOSO);
        if (llamadaEstado != null) llamadaEstado.setText("En espera: tocá el núcleo o «Hablar» en la notificación");
        EnFondo.aviso(this, "En espera. Tocá «Hablar» cuando me necesités.");
    }

    private void despertarLlamada() {
        if (!enLlamada()) return;
        enEspera = false;
        EnFondo.aviso(this, "Zeus te escucha aunque salgás de la app.");
        if (voz.hablando()) return; // cuando termine de hablar vuelve a escuchar solo
        llamada.despertar();
    }

    private void pintarFondo() {
        if (fondoTxt == null) return;
        boolean f = Red.prefs(this).getBoolean("fondo", true), bt = Audio.quiereAudifonos(this);
        fondoTxt.setText("Con esto podés hablar con Zeus mientras usás otras apps o con la pantalla apagada: empezá la llamada (el micrófono de abajo) y salite de Zeus. Cuando Zeus habla, tu música baja un momento y sigue; no se pausa. Si te quedás callado un rato, Zeus queda en espera para no estorbar la música: tocá «Hablar» en la notificación o la burbuja."
                + "\n\nPara que Android no lo duerma: Settings › Battery › Background usage limits › Never sleeping apps › agregá Zeus y tu app de música."
                + "\nMúsica en la bocina y Zeus en los audífonos: Settings › Sounds and vibration › Separate app sound › encendelo, escogé tu app de música y la bocina."
                + "\n\nMicrófono de los audífonos: " + (bt ? "SÍ" : "NO") + ". Si lo encendés, Zeus te oye por los audífonos Bluetooth, pero en muchos teléfonos ese modo calla la música de la bocina mientras dura la llamada. Con NO, Zeus te oye por el micrófono del teléfono y te habla por los audífonos.");
        fondoBoton.setText("Llamada en segundo plano: " + (f ? "SÍ" : "NO"));
        audifonosBoton.setText("Micrófono de los audífonos Bluetooth: " + (bt ? "SÍ" : "NO"));
    }

    private void noDormirZeus() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        catch (ActivityNotFoundException e) { fondoTxt.setText("No pude abrir los ajustes de batería. Buscá «Never sleeping apps» en Settings › Battery."); }
    }

    /** Cuelga: se quita la pantalla de la llamada, el micrófono descansa y la portada vuelve a como estaba. */
    private void colgar() {
        raiz.removeCallbacks(vigiaLlamada);
        raiz.removeCallbacks(colgarYa);
        boolean despedida = colgarAlTerminar;
        colgarAlTerminar = false;
        llamada.colgar();
        terminarFondo();
        if (capaLlamada == null) return;
        if (!despedida) voz.callar(); // colgaste mientras hablaba: se calla
        if (nucleoLlamada != null) nucleoLlamada.pausar();
        if (fondoLlamada != null) fondoLlamada.pausar();
        raiz.removeView(capaLlamada);
        capaLlamada = null;
        nucleoLlamada = null;
        fondoLlamada = null;
        llamadaEstado = llamadaTiempo = llamadaVos = llamadaZeus = llamadaPendienteTxt = null;
        llamadaPendiente = null;
        llamadaSi = null;
        if (enPantalla) { nucleo.seguir(); for (FondoVivo f : vivos) f.seguir(); }
        if (!manos.encendido()) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        estadoNucleo(Nucleo.REPOSO);
    }

    /** La respuesta de Zeus: en la portada, en la llamada (si hay una) y en voz alta. */
    private void contestar(String t, boolean hablar) {
        respuesta.setTextColor(TEXTO);
        respuesta.setText(t);
        if (llamadaZeus != null) llamadaZeus.setText(t);
        if (hablar) voz.decir(t);
    }

    /** Si la respuesta que llega es de esta misma llamada: si colgaste mientras Zeus pensaba, ya no te la dice. */
    private boolean sigueLaLlamada(boolean deLlamada, long num) { return !deLlamada || (enLlamada() && num == llamadaNum); }

    private void pintarPendienteLlamada() {
        if (llamadaPendiente == null) return;
        boolean hay = pendienteId != null;
        llamadaPendiente.setVisibility(hay ? View.VISIBLE : View.GONE);
        if (hay) { llamadaPendienteTxt.setText(pendienteTxt.getText()); llamadaSi.setText(Logica.botonSi(pendienteTipo)); }
    }

    // ---------- Ajustes de Zeus: cerebro, forma de hablar, voz y tope del mes
    private void pintarAjustesZeus() {
        String c = Zeus.cerebro(this), p = Zeus.personalidad(this);
        cerebroOpciones.removeAllViews();
        for (String x : Logica.CEREBROS)
            cerebroOpciones.addView(opcion(Logica.nombreCerebro(x), Logica.detalleCerebro(x), x.equals(c), () -> {
                Red.prefs(this).edit().putString("cerebro", x).apply();
                pintarAjustesZeus();
            }), margen(8));
        personalidadOpciones.removeAllViews();
        for (String x : Logica.PERSONALIDADES)
            personalidadOpciones.addView(opcion(Logica.nombrePersonalidad(x), Logica.detallePersonalidad(x), x.equals(p), () -> {
                Red.prefs(this).edit().putString("personalidad", x).apply();
                pintarAjustesZeus();
                voz.decir(Logica.saludoLlamada(x)); // para que oigás cómo te va a hablar
            }), margen(8));
        pintarVoz();
        pintarTope();
    }

    /** Una opción de Ajustes (cerebro o forma de hablar): nombre y detalle; la escogida va llena y con ✓. */
    private View opcion(String nombre, String detalle, boolean escogida, Runnable alTocar) {
        LinearLayout o = new LinearLayout(this);
        o.setOrientation(LinearLayout.VERTICAL);
        o.setBackground(piel.tocable(piel.boton(escogida)));
        o.setPadding(dp(20), dp(12), dp(20), dp(13));
        TextView n = texto((escogida ? "✓  " : "") + nombre, 16, escogida ? FONDO : TEXTO);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        o.addView(n);
        o.addView(texto(detalle, 13, escogida ? FONDO : SUAVE), margen(2));
        o.setClickable(true);
        o.setFocusable(true);
        o.setContentDescription(nombre + (escogida ? ", escogido. " : ". ") + detalle);
        o.setOnClickListener(v -> alTocar.run());
        return o;
    }

    private void pintarVoz() {
        String n = Red.prefs(this).getString("voz", "");
        vozTxt.setText("Voz: " + (n.isEmpty() ? "la normal del teléfono" : Logica.nombreVoz(n))
                + "\nPara una voz grave y serena, tipo JARVIS: escogé una voz de hombre y bajá un poco el tono. Las que dicen «sin internet» contestan más rápido.");
    }

    private void escogerVoz() {
        List<Voice> vs = voz.vocesEnEspanol();
        if (vs.isEmpty()) { vozTxt.setText("Todavía no encuentro voces en español en el teléfono. Tocá «Bajar más voces», o esperá un ratito a que cargue la voz."); return; }
        String actual = Red.prefs(this).getString("voz", "");
        String[] nombres = new String[vs.size() + 1];
        nombres[0] = "La normal del teléfono";
        int escogida = 0;
        for (int i = 0; i < vs.size(); i++) {
            nombres[i + 1] = Logica.nombreVoz(vs.get(i).getName());
            if (vs.get(i).getName().equals(actual)) escogida = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle("Voz de Zeus")
                .setSingleChoiceItems(nombres, escogida, (dl, w) -> {
                    Red.prefs(this).edit().putString("voz", w == 0 ? "" : vs.get(w - 1).getName()).apply();
                    voz.aplicarAjustes();
                    voz.decir("Así sueno yo, Jose.");
                    pintarVoz();
                })
                .setPositiveButton("Listo", null)
                .show();
    }

    /** Un deslizador de Ajustes › Voz: se guarda al soltarlo y Zeus dice algo para que oigás cómo quedó. */
    private View deslizador(String nombre, String clave, float normal, float min, float max) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        TextView t = texto("", 14, SUAVE);
        SeekBar s = new SeekBar(this);
        s.setMax(100);
        s.setProgress(Math.round((Red.prefs(this).getFloat(clave, normal) - min) / (max - min) * 100f));
        s.setProgressTintList(ColorStateList.valueOf(ACENTO));
        s.setThumbTintList(ColorStateList.valueOf(BRILLO));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(TENUE));
        s.setContentDescription(nombre);
        Runnable pintarT = () -> t.setText(nombre + ": " + Math.round((min + (max - min) * s.getProgress() / 100f) * 100) + " %");
        pintarT.run();
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean deUsuario) { pintarT.run(); }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) {
                Red.prefs(MainActivity.this).edit().putFloat(clave, min + (max - min) * b.getProgress() / 100f).apply();
                voz.aplicarAjustes();
                voz.decir("Así sueno yo, Jose.");
            }
        });
        f.addView(t);
        f.addView(s, margen(2));
        return f;
    }

    /** Abre la pantalla del teléfono para instalar más voces (las de Google), con los ajustes de voz de respaldo. */
    private void bajarVoces() {
        try { startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); }
        catch (ActivityNotFoundException e) {
            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
            catch (ActivityNotFoundException x) { vozTxt.setText("No pude abrir los ajustes de voz. Buscá «Texto a voz» en los Ajustes del teléfono."); }
        }
    }

    private void pintarTope() {
        topeTxt.setText(Logica.textoTope(limite, Math.max(0, gastado)) + "\nAl llegar al tope, Zeus deja de contestar hasta el otro mes. Te avisa al usar cada cuarto.");
        topeOpciones.removeAllViews();
        for (int i = 0; i < Logica.TOPES.length; i++) {
            int t = Logica.TOPES[i];
            Button b = boton("$" + t, Math.abs(limite - t) < 0.01);
            b.setTextSize(15);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(0, 0, 0, 0);
            b.setContentDescription("Tope de " + t + " dólares al mes");
            b.setOnClickListener(v -> cambiarTope(t));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(6);
            topeOpciones.addView(b, lp);
        }
    }

    private void cambiarTope(int t) {
        if (Math.abs(limite - t) < 0.01) return;
        topeTxt.setText("Cambiando el tope a $" + t + "…");
        new Thread(() -> {
            JSONObject r = Zeus.ajustes(this, t);
            runOnUiThread(() -> {
                if (!r.has("tope")) { pintarTope(); topeTxt.setText(error(r)); return; }
                try { pintarGasto(new JSONObject().put("gastado", r.optDouble("gastado", Math.max(0, gastado))).put("limite", r.optDouble("tope", t))); }
                catch (Exception ignored) {}
            });
        }).start();
    }

    private void verHabilidades() {
        new AlertDialog.Builder(this)
                .setTitle("Lo que sabe hacer Zeus")
                .setMessage(Logica.habilidades())
                .setPositiveButton("Listo", null)
                .show();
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
                .putExtra(RecognizerIntent.EXTRA_PROMPT, pendienteId != null ? Logica.preguntaPendiente(pendienteTipo) + " Decí sí o no" : "Hablale a Zeus");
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
        if (ordenLocal(texto)) return;
        preguntar(texto);
    }

    /** «abrí WhatsApp», «regresá», «andá al inicio»: con el control del teléfono activado se hacen aquí mismo, sin gastar. */
    private boolean ordenLocal(String texto) {
        Control c = Control.activo;
        String orden = c == null ? null : ReglasControl.ordenLocal(texto);
        if (orden == null) return false;
        pregunta.setText("Vos: «" + texto + "»");
        pregunta.setVisibility(View.VISIBLE);
        String t = c.ordenRapida(orden);
        respuesta.setTextColor(TEXTO);
        respuesta.setText(t);
        recordar("jose", texto);
        recordar("zeus", t);
        if (!t.startsWith("Abriendo") && !"Listo.".equals(t)) voz.decir(t);
        return true;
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
        JSONObject wa = WhatsApp.paraZeus(this, System.currentTimeMillis());
        boolean deLlamada = enLlamada();
        long num = llamadaNum;
        new Thread(() -> {
            JSONObject r = Zeus.chat(this, texto, h, meta(), wa, deLlamada, Control.activo != null || Control.activado(this));
            runOnUiThread(() -> {
                estadoNucleo(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                contestar(t, sigueLaLlamada(deLlamada, num));
                recordar("jose", texto);
                recordar("zeus", t);
                JSONObject p = r.optJSONObject("pendiente");
                if (p != null) {
                    mostrarPendiente(p.optString("id"), p.optString("resumen"), p.optString("tipo", "caja"));
                    if ("whatsapp".equals(pendienteTipo)) pendienteWa = p;
                }
                else ocultarPendiente();
                // recordatorios por voz: Zeus devuelve el texto y la hora; suenan en este teléfono
                JSONArray rs = r.optJSONArray("recordatorios");
                if (rs != null && rs.length() > 0) {
                    for (int i = 0; i < rs.length(); i++) {
                        JSONObject o = rs.optJSONObject(i);
                        if (o != null) Recordatorios.agregar(this, o.optString("texto"), o.optLong("t"));
                    }
                    repintarHoy();
                }
                pintarGasto(r);
                // «abrí Spotify y poné…»: Zeus maneja el teléfono (Control) para cumplirlo
                JSONObject mn = r.optJSONObject("manos");
                if (mn != null) {
                    Control c = Control.activo;
                    if (c != null && enLlamada()) ponerEnEspera(); // que la llamada no oiga lo que hace el control
                    String no = c != null ? c.empezar(mn.optString("meta"))
                            : Control.activado(this) ? "El control está encendido, pero Android todavía no lo arrancó. Apagalo y encendelo otra vez en Accesibilidad y probá de nuevo."
                            : "Para manejar el teléfono, activá a Zeus en Ajustes de Zeus › Control del teléfono.";
                    if (no != null) contestar(no, false);
                }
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

    /** Lo que Zeus va a anotar en la Caja, la cita que va a apartar o el mensaje que va a mandar, esperando el «sí» de Jose. */
    private void mostrarPendiente(String id, String resumenTxt, String tipo) {
        pendienteId = id;
        pendienteTipo = tipo;
        pendienteWa = null;
        pendienteTxt.setText(resumenTxt + "\n" + Logica.preguntaPendiente(tipo));
        siBoton.setText(Logica.botonSi(tipo));
        pendienteCaja.setVisibility(View.VISIBLE);
        pintarPendienteLlamada();
    }

    private void ocultarPendiente() {
        pendienteId = null;
        pendienteWa = null;
        pendienteCaja.setVisibility(View.GONE);
        pintarPendienteLlamada();
    }

    private void confirmar(boolean si) {
        String id = pendienteId;
        if (id == null) return;
        if ("whatsapp".equals(pendienteTipo)) { mandarWhatsApp(si); return; }
        String tipo = pendienteTipo;
        ocultarPendiente();
        contestar(Logica.textoConfirmando(tipo, si), false);
        estadoNucleo(Nucleo.PENSANDO);
        boolean deLlamada = enLlamada();
        long num = llamadaNum;
        new Thread(() -> {
            JSONObject r = Zeus.confirmar(this, id, si);
            runOnUiThread(() -> {
                estadoNucleo(Nucleo.REPOSO);
                String t = r.optString("texto", "");
                if (t.isEmpty()) t = error(r);
                contestar(t, sigueLaLlamada(deLlamada, num));
                recordar("zeus", t);
                if (si && !"correo".equals(tipo)) actualizar(true);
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
            Revisor.contarCorreosDeHoy(this);
            Revisor.github(this);
            runOnUiThread(() -> {
                String e = r.optString("error", "");
                cajaOk = r.has("citas");
                sinConexion = e.contains("Sin conexión");
                errorCaja = cajaOk || sinConexion ? null : (e.isEmpty() ? "No respondió" : e);
                if (cajaOk) pintarAgenda(r);
                else if (hoy.getChildCount() == 0) hoy.addView(texto("No pude leer la agenda: " + error(r), 15, SUAVE));
                pintarGasto(r);
                pintar();
                pintarOficina();
            });
        }).start();
    }

    /** Vuelve a pintar la lista de HOY con la agenda guardada (o solo los recordatorios si todavía no hay agenda). */
    private void repintarHoy() {
        JSONObject g = null;
        try { g = new JSONObject(Red.prefs(this).getString("agenda", "{}")); } catch (Exception ignored) {}
        if (g != null && g.has("citas")) { pintarAgenda(g); return; }
        hoy.removeAllViews();
        filasRecordatorios();
        pintarOficina();
    }

    /** Los recordatorios por voz que faltan, con su botón para quitarlos. */
    private int filasRecordatorios() {
        int n = 0;
        long ahora = System.currentTimeMillis();
        for (JSONObject o : Recordatorios.pendientes(this)) {
            int id = o.optInt("id");
            hoy.addView(fila("⏰ " + Logica.cuandoTxt(o.optLong("t"), ahora) + " · " + o.optString("texto"), "Quitar", null,
                    () -> { Recordatorios.quitar(this, id); repintarHoy(); }));
            n++;
        }
        return n;
    }

    private void pintarAgenda(JSONObject a) {
        if (!a.has("citas")) return;
        hoy.removeAllViews();
        int filas = filasRecordatorios();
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
        // Tarjeta Meraki: los que ya llenaron su tarjeta, con el aviso del premio listo para mandar (Jose toca enviar)
        JSONObject prog = a.optJSONObject("programa");
        String premio = prog == null ? "" : prog.optString("premio");
        int sellosMeta = prog == null ? 0 : prog.optInt("meta");
        JSONArray premios = a.optJSONArray("premios");
        if (premios != null) for (int i = 0; i < premios.length(); i++) {
            JSONObject c = premios.optJSONObject(i);
            if (c == null) continue;
            String tel = c.optString("tel"), num = Logica.waNumero(tel);
            String clave = "premio_avisado:" + (num != null ? num : c.optString("nombre"));
            boolean avisado = ahora - Red.prefs(this).getLong(clave, 0) < 7 * Logica.DIA;
            String linea = "🏆 " + c.optString("nombre") + " llenó su Tarjeta" + (sellosMeta > 0 ? " (" + c.optInt("sellos") + "/" + sellosMeta + ")" : "") + (avisado ? " · ya le avisaste" : "");
            hoy.addView(fila(linea, avisado ? "Otra vez" : "Avisarle", Logica.waLink(tel, Logica.msgPremio(c.optString("nombre"), premio)),
                    () -> { Red.prefs(this).edit().putLong(clave, System.currentTimeMillis()).apply(); repintarHoy(); }));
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
        if (filas == 0) hoy.addView(texto("Hoy no hay citas, cumpleaños, premios ni clientes pendientes.", 15, SUAVE), 0);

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
        pintarMeta();
        pintarOficina();
    }

    private LinearLayout fila(String t, String boton, String enlace) { return fila(t, boton, enlace, null); }

    /** Una fila de HOY; el botón abre el enlace (WhatsApp) y/o hace «alTocar». */
    private LinearLayout fila(String t, String boton, String enlace, Runnable alTocar) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(dp(14), dp(10), dp(10), dp(10));
        f.setBackground(piel.fila());
        TextView tv = texto(t, 15, TEXTO);
        f.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        if (boton != null && (enlace != null || alTocar != null)) {
            Button b = boton(boton, false);
            b.setTextSize(14);
            b.setMinHeight(dp(40));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(14), 0, dp(14), 0);
            b.setOnClickListener(v -> {
                if (enlace != null) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(enlace))); }
                    catch (ActivityNotFoundException e) { respuesta.setText("No encontré WhatsApp en este teléfono."); return; }
                }
                if (alTocar != null) alTocar.run();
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
        if (topeTxt != null) pintarTope();
        pintarOficina();
    }

    /** La oficina con lo que Zeus ya tiene guardado: la agenda de la Caja, los recordatorios, los correos de hoy y los WhatsApp. */
    private void pintarOficina() {
        if (oficina == null) return;
        SharedPreferences pr = Red.prefs(this);
        long ahora = System.currentTimeMillis();
        JSONObject a = new JSONObject();
        try { a = new JSONObject(pr.getString("agenda", "{}")); } catch (Exception ignored) {}
        boolean hayAgenda = a.has("citas");
        List<Long> tiempos = new ArrayList<>();
        JSONArray citas = a.optJSONArray("citas");
        if (citas != null) for (int i = 0; i < citas.length(); i++) { JSONObject c = citas.optJSONObject(i); if (c != null) tiempos.add(c.optLong("t")); }
        List<JSONObject> recs = Recordatorios.pendientes(this);
        String proxRec = recs.isEmpty() ? "" : Logica.horaSV(recs.get(0).optLong("t"));
        if (!recs.isEmpty() && !Zeus.diaSV().equals(Zeus.diaSV(recs.get(0).optLong("t")))) proxRec = "otro día";
        JSONObject ec = estadoCorreo(), cs = ec.optJSONObject("cuentas");
        boolean agente = false;
        if (cs != null) for (String k : new String[]{"meraki", "personal"}) { JSONObject x = cs.optJSONObject(k); if (x != null && x.optBoolean("agente")) agente = true; }
        boolean sabido = Zeus.diaSV().equals(pr.getString("oficina_correo_dia", ""));
        String[][] e = Logica.escritorios(Logica.citasDeHoy(tiempos, ahora), Logica.proximaCita(tiempos, ahora), recs.size(), proxRec,
                largo(a, "toca"), largo(a, "cumple"), largo(a, "bajo"), largo(a, "premios"),
                agente, sabido, pr.getInt("oficina_respondidos", 0), pr.getInt("oficina_dejados", 0),
                WhatsApp.tieneAcceso(this), WhatsApp.recientes(this, ahora).length());
        JSONObject mes = a.optJSONObject("mes"), h = a.optJSONObject("hoy");
        double llevado = mes == null ? 0 : mes.optDouble("vendido", 0) - mes.optDouble("gastado", 0);
        String hoySV = Zeus.diaSV();
        e = Logica.juntar(e, Logica.escritoriosCaja(hayAgenda, a.optDouble("fiados", 0), meta(), llevado,
                Logica.diasDeTrabajoQuedan(ahora, Alarmas.horaCierre(this) * 60 + Alarmas.minCierre(this)),
                h == null ? 0 : h.optDouble("vendido", 0), h == null ? 0 : h.optInt("cobros", 0),
                Zeus.resumenDeHoy(this) != null, hoySV.equals(pr.getString("cierre_dia", "")),
                Logica.horaTxt(Alarmas.horaCierre(this), Alarmas.minCierre(this)), hoySV.equals(pr.getString("post_dia", "")), Ojo.encendido));
        JSONObject gh = new JSONObject();
        try { gh = new JSONObject(pr.getString("gh_runs", "{}")); } catch (Exception ignored) {}
        String[][] web = github(gh, Logica.MARKETING_WEB, ahora), progra = github(gh, Logica.PROGRAMADORES, ahora);
        String[][] legal = Logica.escritoriosLegal(agente, Zeus.diaSV().equals(pr.getString("oficina_correo_dia", "")),
                pr.getInt("legal_hacienda", 0), pr.getInt("legal_cnr", 0), pr.getInt("legal_bancos", 0));
        List<Oficina.Sala> salas = new ArrayList<>();
        salas.add(new Oficina.Sala("Operación", elegir(e, "Citas", "Recordatorios", "Caja de hoy", "Te deben", "Meta del mes", "Inventario",
                "Resumen y cierre", "Correos", "WhatsApp", "La burbuja")));
        salas.add(new Oficina.Sala("Marketing", Logica.juntar(elegir(e, "Posts del día", "Por volver", "Cumpleaños", "Tarjeta Meraki"), web)));
        salas.add(new Oficina.Sala("Legal", legal));
        salas.add(new Oficina.Sala("Programadores", progra));
        String[][] todos = Logica.juntar(Logica.juntar(e, web), Logica.juntar(legal, progra));
        oficina.poner(salas, gastado < 0 ? "Gasto del mes: —" : Red.dinero(gastado) + " de " + Red.dinero(limite) + " este mes");
        long cuando = pr.getLong("agenda_hora", 0);
        oficinaTxt.setText(todos.length + " escritorios · " + Logica.resumenOficina(todos) + (hayAgenda && cuando > 0 ? " · datos de la Caja de las " + Logica.horaSV(cuando) : " · todavía no traje la agenda de la Caja"));
    }

    /** Los escritorios de GitHub (Marketing web o Programadores) con la última corrida guardada de cada uno. */
    private static String[][] github(JSONObject gh, String[][] lista, long ahora) {
        String[][] r = new String[lista.length][];
        for (int i = 0; i < lista.length; i++) {
            JSONObject x = gh.optJSONObject(lista[i][0]);
            r[i] = Logica.escritorioGitHub(lista[i][1], x != null, x == null ? "" : x.optString("s"), x == null ? "" : x.optString("c"),
                    x == null ? 0 : x.optInt("n"), x == null ? 0 : x.optLong("t"), ahora);
        }
        return r;
    }

    /** Los escritorios con esos nombres, en ese orden. */
    private static String[][] elegir(String[][] e, String... nombres) {
        List<String[]> l = new ArrayList<>();
        for (String n : nombres) { String[] x = Logica.porNombre(e, n); if (x != null) l.add(x); }
        return l.toArray(new String[0][]);
    }

    /** Abre en GitHub las compilaciones de esa app. */
    private void abrirGitHub(String archivo) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/josemontes20201234-pixel/josemontes20201234-pixel.github.io/actions/workflows/" + archivo)));
        } catch (ActivityNotFoundException ignored) {}
    }

    private static int largo(JSONObject a, String clave) { JSONArray x = a.optJSONArray(clave); return x == null ? 0 : x.length(); }

    /** Tocar un escritorio lleva a su sección: lo de hoy, los correos, WhatsApp o (el de Zeus) el sistema. */
    private void tocarEscritorio(String n) {
        if ("Posts del día".equals(n)) { // Zeus propone uno (usa un poquito del tope del mes, como cualquier pregunta)
            Red.prefs(this).edit().putString("post_dia", Zeus.diaSV()).apply();
            scroll.smoothScrollTo(0, 0);
            oir("Proponeme el post de hoy para las redes de Meraki Barbershop: corto, con su texto listo para copiar.");
            pintarOficina();
            return;
        }
        for (String[] app : Logica.PROGRAMADORES) if (app[1].equals(n)) { abrirGitHub(app[0]); return; }
        for (String[] app : Logica.MARKETING_WEB) if (app[1].equals(n)) { abrirGitHub(app[0]); return; }
        View destino = n == null ? secSistemaV : "Correos".equals(n) || "Hacienda".equals(n) || "CNR".equals(n) || "Bancos".equals(n) ? subCorreos
                : "WhatsApp".equals(n) ? subWhatsApp : "Te deben".equals(n) || "Resumen y cierre".equals(n) ? filaDebenV
                : "Meta del mes".equals(n) ? filaMetaV : "Caja de hoy".equals(n) ? filaCajaV : "La burbuja".equals(n) ? secBurbujaV : secHoyV;
        if (destino == null) return;
        int y = 0;
        for (View v = destino; v != null && v != scroll; v = v.getParent() instanceof View ? (View) v.getParent() : null) y += v.getTop();
        scroll.smoothScrollTo(0, Math.max(0, y - dp(8)));
    }

    private void pintarHora() {
        String h = String.format(Locale.US, "%02d:%02d", Alarmas.horaManana(this), Alarmas.minManana(this));
        horaTxt.setText("El resumen te llega a las " + h + " de martes a domingo. El lunes, a las 8:00, te llega el de la semana.");
        cierreTxt.setText("El cierre del día (lo vendido, lo gastado y cómo va tu meta) te llega a las "
                + Logica.horaTxt(Alarmas.horaCierre(this), Alarmas.minCierre(this)) + ", de martes a domingo.");
    }

    /** La meta del mes que escogió Jose (lo que quiere que Meraki le deje: ventas − gastos). */
    private double meta() { return Red.prefs(this).getFloat("meta", (float) Logica.META_POR_DEFECTO); }

    /** La cajita de la meta, con lo del mes que trajo la última agenda guardada. */
    private void pintarMeta() {
        double meta = meta();
        metaAjusteTxt.setText("Tu meta del mes: que Meraki te deje " + Logica.plataCorta(meta) + " (ventas menos gastos). Dejá apretada la cajita de la meta para cambiarla rápido.");
        JSONObject mes = null;
        try { mes = new JSONObject(Red.prefs(this).getString("agenda", "{}")).optJSONObject("mes"); } catch (Exception ignored) {}
        if (mes == null) {
            metaTxt.setText("—");
            metaSub.setText("de " + Logica.plataCorta(meta) + " · tocá Actualizar");
            ((LinearLayout.LayoutParams) metaLlena.getLayoutParams()).weight = 0;
            ((LinearLayout.LayoutParams) metaResto.getLayoutParams()).weight = 100;
            metaLlena.requestLayout();
            return;
        }
        double llevado = mes.optDouble("vendido", 0) - mes.optDouble("gastado", 0);
        int dias = Logica.diasDeTrabajoQuedan(System.currentTimeMillis(), Alarmas.horaCierre(this) * 60 + Alarmas.minCierre(this));
        int pct = Logica.porcentaje(Math.max(0, llevado), meta);
        metaTxt.setText(Logica.plata(llevado));
        metaSub.setText(Logica.lineaMeta(meta, llevado, dias));
        ((LinearLayout.LayoutParams) metaLlena.getLayoutParams()).weight = pct;
        ((LinearLayout.LayoutParams) metaResto.getLayoutParams()).weight = 100 - pct;
        metaLlena.requestLayout();
    }

    /** Cambiar la meta del mes: se escribe el monto (por ejemplo 800 o 1,000). */
    private void cambiarMeta() {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(String.format(Locale.US, "%.0f", meta()));
        e.setSelectAllOnFocus(true);
        FrameLayout caja = new FrameLayout(this);
        caja.setPadding(dp(22), dp(8), dp(22), 0);
        caja.addView(e);
        new AlertDialog.Builder(this)
                .setTitle("Meta del mes")
                .setMessage("¿Cuánto querés que Meraki te deje este mes (ventas menos gastos)?")
                .setView(caja)
                .setPositiveButton("Guardar", (dl, w) -> {
                    double v = Logica.leerMonto(e.getText().toString());
                    if (v <= 0) { respuesta.setText("Esa meta no la entendí. Escribí solo el monto, por ejemplo 800."); return; }
                    Red.prefs(this).edit().putFloat("meta", (float) v).apply();
                    pintarMeta();
                    ZeusWidget.actualizar(this);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void pintarReloj() {
        long ahora = System.currentTimeMillis();
        String[] r = Logica.reloj(ahora, android.text.format.DateFormat.is24HourFormat(this));
        relojTxt.setText(r[0]);
        segTxt.setText(":" + r[1]);
        fechaTxt.setText(Logica.fechaCorta(ahora) + (r[2].isEmpty() ? "" : " · " + r[2]));
        if (llamadaTiempo != null) llamadaTiempo.setText(Logica.duracionLlamada(ahora - llamadaInicio));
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
        pintarOficina();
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
        else if (code == PERMISO_MANOS && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) alternarManos();
        else if (code == PERMISO_LLAMADA && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) llamar();
        else if (code == PERMISO_LLAMADA) respuesta.setText("Sin permiso para el micrófono no te puedo escuchar. Activalo en Ajustes › Apps › Zeus › Permisos.");
        else if (code == PERMISO_MANOS) respuesta.setText("Sin permiso para el micrófono no puedo estar atento a que digás «Zeus».");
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

    /** El título de cada sección: en el HUD lleva un rombo y una línea de neón; en la cabina, una etiqueta y una línea. */
    private View seccion(String t) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.HORIZONTAL);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(dp(4), dp(30), 0, dp(10));
        TextView v = texto(t, 12, E.neon ? Paleta.conAlfa(BRILLO, 0xD9) : E.cabina ? BRILLO : TENUE);
        v.setTypeface(techoSemi);
        v.setLetterSpacing(0.22f);
        if (E.neon) {
            View rombo = new View(this);
            rombo.setBackgroundColor(ACENTO);
            rombo.setRotation(45f);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(dp(6), dp(6));
            lpR.rightMargin = dp(10);
            s.addView(rombo, lpR);
        }
        if (E.cabina) {
            v.setBackground(piel.etiqueta());
            v.setPadding(dp(12), dp(4), dp(14), dp(4));
        }
        s.addView(v);
        if (E.neon || E.cabina) {
            View linea = new View(this);
            linea.setBackgroundColor(Paleta.conAlfa(E.cabina ? P.medio : ACENTO, 0x66));
            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f);
            lpL.leftMargin = dp(12);
            s.addView(linea, lpL);
        }
        s.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return s;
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
        c.setBackground(piel.tarjeta(22, false));
        tarjetas.add(c);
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
        c.setBackground(piel.tocable(piel.tarjeta(22, true)));
        tarjetas.add(c);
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
        b.setBackground(piel.tocable(piel.tarjeta(22, false)));
        tarjetas.add(b);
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
        barra.setBackground(piel.barra());
        if (E == Estilo.VIDRIO) barra.setElevation(dp(8));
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
        mic.setContentDescription("Llamar a Zeus");
        manosBoton = new ImageView(this);
        manosBoton.setImageResource(R.drawable.ic_manos);
        manosBoton.setImageTintList(ColorStateList.valueOf(SUAVE));
        manosBoton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        manosBoton.setPadding(dp(10), dp(10), dp(10), dp(10));
        manosBoton.setBackground(new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(BRILLO, 0x40)), null, redondo(0xFFFFFFFF, 22)));
        manosBoton.setContentDescription("Encender manos libres");
        manosBoton.setOnClickListener(v -> alternarManos());
        barra.addView(manosBoton, new LinearLayout.LayoutParams(dp(44), dp(44)));
        mic.setOnClickListener(v -> tocarMicrofono());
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
            ZeusWidget.actualizar(this);
            recreate();
        });
        return b;
    }

    // ---------- estilos: el selector de la primera vez y las tarjetas de Ajustes › Estilo

    /**
     * Una muestra de un estilo: su fondo de verdad con una cajita de ejemplo, el nombre y (en grande) qué tiene.
     * La del Holograma 3D, en grande, se inclina de verdad cuando movés el teléfono.
     */
    private View tarjetaEstilo(Estilo e, boolean grande) {
        boolean es = e == E && Red.prefs(this).getBoolean("estilo_elegido", false);
        Piel pe = new Piel(this, e, P);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        FrameLayout vista = new FrameLayout(this);
        if (e == Estilo.VIDRIO) vista.setBackground(pe.nubes());
        else {
            FondoVivo f = new FondoVivo(this, e, P, animar && grande);
            (grande ? vivosSelector : vivos).add(f);
            vista.addView(f, new FrameLayout.LayoutParams(-1, -1));
        }
        float radio = dp(16);
        vista.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radio); }
        });
        vista.setClipToOutline(true);
        GradientDrawable marco = new GradientDrawable();
        marco.setCornerRadius(radio);
        marco.setStroke(Math.max(1, dp(es ? 2 : 1)), es ? BRILLO : 0x33FFFFFF);
        vista.setForeground(marco);
        LinearLayout mini = new LinearLayout(this);
        mini.setOrientation(LinearLayout.VERTICAL);
        mini.setBackground(pe.tarjeta(18, false));
        mini.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView et = texto("VENDIDO HOY", 9, TENUE);
        et.setTypeface(techoSemi);
        et.setLetterSpacing(0.12f);
        mini.addView(et);
        TextView va = texto("$18.50", grande ? 22 : 16, TEXTO);
        va.setTypeface(techoSemi);
        mini.addView(va);
        FrameLayout.LayoutParams lpM = new FrameLayout.LayoutParams(grande ? dp(180) : -1, -2, Gravity.CENTER);
        if (!grande) lpM.setMargins(dp(12), 0, dp(12), 0);
        vista.addView(mini, lpM);
        c.addView(vista, new LinearLayout.LayoutParams(-1, dp(grande ? 136 : 96)));
        TextView n = texto((es ? "✓  " : "") + e.nombre, grande ? 17 : 14, TEXTO);
        n.setTypeface(techoSemi);
        c.addView(n, margen(8));
        if (grande) c.addView(texto(e.descripcion, 13, TENUE), margen(2));
        c.setClickable(true);
        c.setFocusable(true);
        c.setContentDescription("Estilo " + e.nombre + (es ? ", escogido" : ""));
        c.setOnClickListener(v -> elegirEstilo(e));
        if (grande && e.inclina && animar) {
            if (inclinacionSelector == null) inclinacionSelector = new Inclinacion(this);
            inclinacionSelector.agregar(mini);
        }
        return c;
    }

    /** La primera vez: escoger cómo se ve Zeus entre los estilos (se puede cambiar luego en Ajustes). */
    private void mostrarSelector() {
        FrameLayout capa = new FrameLayout(this);
        capa.setBackgroundColor(FONDO); // opaco: que no se transparente el tablero de atrás
        capa.setClickable(true); // que los toques no pasen a lo de atrás
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(22), dp(34), dp(22), dp(30));
        TextView t = texto("ELEGÍ TU ESTILO", 28, BRILLO);
        t.setTypeface(techoTitulo);
        t.setShadowLayer(dp(12), 0, 0, Paleta.conAlfa(ACENTO, 0xDD));
        col.addView(t);
        col.addView(texto("Así se va a ver Zeus. Tocá el que más te guste; lo podés cambiar cuando querás en Ajustes › Estilo.", 15, SUAVE), margen(6));
        for (Estilo e : Estilo.TODOS) col.addView(tarjetaEstilo(e, true), margen(20));
        Button despues = boton("Después", false);
        despues.setOnClickListener(v -> quitarSelector(true));
        col.addView(despues, margen(24));
        sv.addView(col);
        capa.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        raiz.addView(capa, new FrameLayout.LayoutParams(-1, -1));
        selector = capa;
        if (inclinacionSelector != null) inclinacionSelector.empezar();
    }

    /** Cierra el selector; «yaVio» lo marca como visto para que no vuelva a salir. */
    private void quitarSelector(boolean yaVio) {
        if (selector == null) return;
        if (yaVio) Red.prefs(this).edit().putBoolean("estilo_elegido", true).apply();
        raiz.removeView(selector);
        selector = null;
        for (FondoVivo f : vivosSelector) f.pausar();
        vivosSelector.clear();
        if (inclinacionSelector != null) { inclinacionSelector.parar(); inclinacionSelector = null; }
    }

    private void elegirEstilo(Estilo e) {
        boolean igual = e == E && Red.prefs(this).getBoolean("estilo_elegido", false);
        Red.prefs(this).edit().putString("estilo", e.id).putBoolean("estilo_elegido", true).apply();
        if (igual) return;
        if (selector != null && e == E) { quitarSelector(true); return; }
        ZeusWidget.actualizar(this);
        recreate();
    }

    /** Cabina de nave: al abrir, los paneles se encienden uno por uno, parpadeando como en una nave. */
    private void encenderCabina() {
        int i = 0;
        for (View v : tarjetas) {
            v.setAlpha(0f);
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ALPHA, 0f, 0.8f, 0.15f, 0.9f, 0.45f, 1f);
            a.setDuration(460);
            a.setStartDelay(80L + 65L * i++);
            a.start();
        }
    }

    /** Que el texto quepa en una sola línea: se achica entre «min» y «max» (sp) según el espacio. */
    private void unaLinea(TextView v, int min, int max) {
        v.setMaxLines(1);
        v.setAutoSizeTextTypeUniformWithConfiguration(min, max, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    }

    /** Subtítulo de Ajustes (ESTILO DE ZEUS, CORREOS…): letra del techo, espaciada. */
    private TextView subtitulo(String t) {
        TextView v = texto(t, 11, TENUE);
        v.setTypeface(techoSemi);
        v.setLetterSpacing(0.16f);
        return v;
    }

    // ---------- WhatsApp Business: leer en voz alta lo que llega y mandar la respuesta solo con el «sí»

    /** Llegaron WhatsApp nuevos (Notis): con Zeus a la vista se leen en voz alta; si Zeus está ocupado, cuando termina. */
    private void llegaronWhatsApp(List<JSONObject> nuevos) {
        pintarOficina();
        if (!enPantalla || !Red.prefs(this).getBoolean("wa_leer", true)) return;
        for (JSONObject m : nuevos) porLeer.add(Logica.waVoz(m.optString("chat"), m.optString("de"), m.optString("texto"), m.optBoolean("grupo")));
        if (nucleo.estado() == Nucleo.REPOSO && !enLlamada()) leerWhatsApp();
    }

    private final Runnable leerWhatsAppLuego = this::leerWhatsApp;

    private void leerWhatsApp() {
        if (porLeer.isEmpty() || !enPantalla || nucleo.estado() != Nucleo.REPOSO || enLlamada()) return;
        String t = Logica.waAnuncio(porLeer);
        porLeer.clear();
        pregunta.setVisibility(View.GONE);
        respuesta.setTextColor(TEXTO);
        respuesta.setText(t);
        voz.decir(t);
    }

    /** La respuesta de WhatsApp se manda desde este teléfono, por la respuesta rápida de la notificación, solo con el «sí». */
    private void mandarWhatsApp(boolean si) {
        JSONObject w = pendienteWa;
        ocultarPendiente();
        String t;
        if (!si || w == null) t = "Listo, no lo mando.";
        else {
            String clave = w.optString("clave"), chat = w.optString("chat"), tx = w.optString("texto");
            String r = WhatsApp.contestar(this, clave, tx);
            t = r == null ? "Listo, se lo mandé a " + chat + "." : WhatsApp.SIN_NOTIFICACION.equals(r) ? WhatsApp.abrirParaMandar(this, clave, chat, tx) : r;
        }
        contestar(t, true);
        recordar("zeus", t);
    }

    private void pintarControl() {
        if (controlTxt == null) return;
        boolean on = Control.activo != null || Control.activado(this), pin = Control.tienePin(this);
        String ultimo = Red.prefs(this).getString("control_ultimo", "");
        controlTxt.setText((on ? "Zeus puede manejar tu teléfono ✓\nDecile «abrí Spotify y poné música de Bad Bunny», «buscá cortes fade en YouTube» o «escribile a Carlos por WhatsApp que ya voy». También desde la burbuja: dejala apretada y decíselo."
                        : "Zeus todavía no puede manejar tu teléfono. Tocá «Activar en Accesibilidad», entrá a «Installed apps» › «Zeus: manejar el teléfono» y encendelo.\nSi sale «ajuste restringido»: Ajustes › Aplicaciones › Zeus › ⋮ (arriba a la derecha) › Permitir ajustes restringidos, y probá otra vez.")
                + "\n\nNunca toca bancos, pagos, cripto, contraseñas, códigos ni los Ajustes del teléfono. Antes de mandar, publicar o llamar te pregunta; para borrar, pagar, comprar o instalar te pide tu PIN. Arriba ves lo que hace y el botón «Parar»."
                + (pin ? "\nTu PIN ✓" : "\nTodavía no tenés PIN: creálo para que Zeus pueda hacer lo delicado cuando vos lo confirmés.")
                + (ultimo.isEmpty() ? "" : "\n\nLo último: " + ReglasControl.corto(ultimo, 220)));
        controlPinBoton.setText(pin ? "Cambiar tu PIN" : "Crear tu PIN");
    }

    private void abrirAccesibilidad() {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { controlTxt.setText("No pude abrir los ajustes. Buscá «Accesibilidad» en los Ajustes del teléfono y encendé «Zeus: manejar el teléfono»."); }
    }

    /** El PIN de Jose para lo delicado: de 4 a 8 números. En el teléfono solo queda su huella. */
    private void cambiarPin() {
        boolean hay = Control.tienePin(this);
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        caja.setPadding(pad, dp(8), pad, 0);
        EditText actual = hay ? campoPin("Tu PIN de ahora") : null, nuevo = campoPin("PIN nuevo (4 a 8 números)"), otra = campoPin("Repetí el PIN nuevo");
        if (actual != null) caja.addView(actual);
        caja.addView(nuevo);
        caja.addView(otra);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(hay ? "Cambiar tu PIN" : "Crear tu PIN")
                .setMessage("Zeus te lo pide antes de borrar, pagar, comprar, instalar o aceptar algo en tus apps. No lo usés en otro lado.")
                .setView(caja)
                .setPositiveButton("Guardar", null)
                .setNegativeButton("Cancelar", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = actual == null ? "" : actual.getText().toString(), n = nuevo.getText().toString(), o = otra.getText().toString();
            if (actual != null && !Control.pinCorrecto(this, a)) { actual.setError("Ese no es tu PIN"); return; }
            if (!ReglasControl.pinValido(n)) { nuevo.setError("De 4 a 8 números"); return; }
            if (!n.equals(o)) { otra.setError("No es igual"); return; }
            Control.guardarPin(this, n);
            dlg.dismiss();
            pintarControl();
        }));
        dlg.show();
    }

    private EditText campoPin(String pista) {
        EditText e = new EditText(this);
        e.setHint(pista);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        return e;
    }

    private void pintarWhatsApp() {
        if (waTxt == null) return;
        boolean acceso = WhatsApp.tieneAcceso(this);
        waTxt.setText(acceso
                ? "Zeus ve los mensajes nuevos de WhatsApp Business ✓ (las demás apps ni las mira).\nPreguntale «¿quién me escribió?» o decile «contestale a Carlos que…»: lo manda solo cuando le decís que sí."
                : "Zeus todavía no ve tus WhatsApp. Tocá «Dar acceso a las notificaciones» y activá Zeus (solo va a mirar WhatsApp Business).\nSi el teléfono dice «ajuste restringido»: Ajustes › Aplicaciones › Zeus › ⋮ › Permitir ajustes restringidos, y probá otra vez.");
        waLeerBoton.setText("Leer en voz alta los que llegan: " + (Red.prefs(this).getBoolean("wa_leer", true) ? "SÍ" : "NO"));
    }

    private void darAccesoWhatsApp() {
        try { startActivity(WhatsApp.ajustesDeAcceso(this, true)); }
        catch (ActivityNotFoundException e) {
            try { startActivity(WhatsApp.ajustesDeAcceso(this, false)); }
            catch (ActivityNotFoundException x) { waTxt.setText("No pude abrir los ajustes. Buscá «Acceso a notificaciones» en los Ajustes del teléfono y activá Zeus."); }
        }
    }

    // ---------- los correos: todo pasa por el servidor de Zeus; los datos de la app de Google y los permisos nunca se guardan en el teléfono

    private JSONObject estadoCorreo() {
        try { return new JSONObject(Red.prefs(this).getString("correo_estado", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    private static String emailDe(JSONObject cuenta) { return cuenta == null ? null : cuenta.optString("email", ""); }

    private void pintarCorreo() {
        if (correoTxt == null) return;
        JSONObject e = estadoCorreo(), cs = e.optJSONObject("cuentas"), ag = e.optJSONObject("agente");
        boolean app = e.optBoolean("cliente");
        JSONObject m = cs == null ? null : cs.optJSONObject("meraki"), p = cs == null ? null : cs.optJSONObject("personal");
        correoTxt.setText(Logica.textoCorreos(app, emailDe(m), m != null && m.optBoolean("agente"), emailDe(p), p != null && p.optBoolean("agente"),
                ag == null ? 0 : ag.optDouble("gastado", 0), ag == null ? 3 : ag.optDouble("limite", 3)));
        llaveBoton.setText(app ? "Cambiar los datos de tu app de Google" : "Pegar los datos de tu app de Google");
        correoMerakiBoton.setText(m != null ? "Quitar el correo de Meraki" : "Conectar el correo de Meraki");
        correoPersonalBoton.setText(p != null ? "Quitar tu correo personal" : "Conectar tu correo personal");
        for (Button b : new Button[]{correoMerakiBoton, correoPersonalBoton}) { b.setEnabled(app); b.setAlpha(app ? 1f : 0.45f); }
        pintarAgente(agenteMerakiBoton, "meraki", m);
        pintarAgente(agentePersonalBoton, "personal", p);
    }

    /** El interruptor del agente: solo con la cuenta conectada y con permiso de mandar. */
    private void pintarAgente(Button b, String cuenta, JSONObject c) {
        boolean puede = c != null && c.optBoolean("enviar", true);
        b.setText(Logica.botonAgente(cuenta, puede && c.optBoolean("agente")));
        b.setVisibility(c == null ? View.GONE : View.VISIBLE);
        b.setEnabled(puede);
        b.setAlpha(puede ? 1f : 0.45f);
    }

    private void refrescarCorreo() {
        if (correoTxt == null) return;
        correoTxt.setText("Revisando tus correos…");
        new Thread(() -> {
            JSONObject r = Zeus.correo(this, "estado", null);
            runOnUiThread(() -> {
                if (r.has("cliente")) Red.prefs(this).edit().putString("correo_estado", r.toString()).apply();
                pintarCorreo();
                if (!r.has("cliente")) correoTxt.setText(r.optString("error", "No pude revisar los correos.") + "\n" + correoTxt.getText());
            });
        }).start();
    }

    private EditText campoSecreto(String pista) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setSingleLine(true);
        e.setHint(pista);
        return e;
    }

    /** Los datos de la app «Zeus» de Google Cloud: se revisan con Google, se guardan en el servidor y no se vuelven a mostrar. */
    private void pegarAppGoogle() {
        EditText id = campoSecreto("Client ID (…apps.googleusercontent.com)"), secreto = campoSecreto("Client secret (GOCSPX-…)");
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(22), dp(8), dp(22), 0);
        caja.addView(id);
        caja.addView(secreto);
        new AlertDialog.Builder(this)
                .setTitle("Tu app de Google")
                .setMessage("Pegá el Client ID y el Client secret de tu app «Zeus» (Google Cloud › Clientes). Se guardan en el servidor de Zeus y no se vuelven a mostrar.")
                .setView(caja)
                .setPositiveButton("Guardar", (dl, w) -> {
                    String i = id.getText().toString().trim(), s = secreto.getText().toString().trim();
                    id.setText("");
                    secreto.setText("");
                    if (i.isEmpty() || s.isEmpty()) { correoTxt.setText("Faltó pegar uno de los dos datos. Probá otra vez."); return; }
                    correoTxt.setText("Revisando los datos con Google…");
                    new Thread(() -> {
                        JSONObject b = new JSONObject();
                        try { b.put("id", i); b.put("secreto", s); } catch (Exception ignored) {}
                        JSONObject r = Zeus.correo(this, "google/llave", b);
                        runOnUiThread(() -> {
                            if (r.optBoolean("ok")) refrescarCorreo();
                            else correoTxt.setText(r.optString("error", "No pude guardar los datos."));
                        });
                    }).start();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Conecta la cuenta, o la quita si ya está conectada (preguntando antes). */
    private void tocarCorreo(String cuenta) {
        JSONObject cs = estadoCorreo().optJSONObject("cuentas");
        boolean meraki = "meraki".equals(cuenta);
        if (cs != null && cs.optJSONObject(cuenta) != null) {
            new AlertDialog.Builder(this)
                    .setTitle(meraki ? "Quitar el correo de Meraki" : "Quitar tu correo personal")
                    .setMessage("Zeus le quita el permiso en Google y ya no lo va a poder leer ni contestar. Lo podés volver a conectar cuando querás.")
                    .setPositiveButton("Quitar", (dl, w) -> correoAccion("quitar", cuenta))
                    .setNegativeButton("Cancelar", null)
                    .show();
        } else correoAccion("conectar", cuenta);
    }

    private void correoAccion(String que, String cuenta) {
        boolean meraki = "meraki".equals(cuenta);
        correoTxt.setText("conectar".equals(que) ? "Armando el enlace…" : "Quitando…");
        new Thread(() -> {
            JSONObject b = new JSONObject();
            try { b.put("cuenta", cuenta); } catch (Exception ignored) {}
            JSONObject r = Zeus.correo(this, que, b);
            runOnUiThread(() -> {
                String url = r.optString("url", "");
                if (!url.isEmpty()) {
                    Red.prefs(this).edit().putLong("correo_conectando", System.currentTimeMillis()).apply();
                    correoTxt.setText("Escogé " + (meraki ? "el correo de Meraki" : "tu correo personal") + ". Si Google dice que la app no está verificada, tocá «Avanzado» › «Ir a Zeus». Marcá las dos casillas (ver y mandar correos) y tocá «Continuar». Después volvé a Zeus.");
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                    catch (ActivityNotFoundException x) { correoTxt.setText("No encontré un navegador para abrir el enlace."); }
                } else if (r.optBoolean("ok")) refrescarCorreo();
                else correoTxt.setText(r.optString("error", "No se pudo. Probá otra vez."));
            });
        }).start();
    }

    /** Enciende o apaga el agente de una cuenta (al encenderlo solo ve lo que llegue desde ese momento). */
    private void cambiarAgente(String cuenta) {
        JSONObject cs = estadoCorreo().optJSONObject("cuentas"), c = cs == null ? null : cs.optJSONObject(cuenta);
        if (c == null) return;
        boolean activo = !c.optBoolean("agente");
        correoTxt.setText(activo ? "Encendiendo el agente…" : "Apagando el agente…");
        new Thread(() -> {
            JSONObject b = new JSONObject();
            try { b.put("cuenta", cuenta); b.put("activo", activo); } catch (Exception ignored) {}
            JSONObject r = Zeus.correo(this, "agente", b);
            runOnUiThread(() -> {
                if (r.optBoolean("ok")) refrescarCorreo();
                else correoTxt.setText(r.optString("error", "No se pudo. Probá otra vez."));
            });
        }).start();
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
        if (!lleno && E.neon) b.setTypeface(techoSemi);
        b.setBackground(piel.tocable(piel.boton(lleno)));
        b.setMinHeight(dp(52));
        b.setStateListAnimator(null);
        if (lleno && E == Estilo.VIDRIO) {
            b.setElevation(dp(8));
            if (Build.VERSION.SDK_INT >= 28) { b.setOutlineAmbientShadowColor(ACENTO); b.setOutlineSpotShadowColor(ACENTO); }
        }
        return b;
    }
}
