package com.josemontes.mateo;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/**
 * La llamada con Zeus: escucha sin cortarse (junta lo que decís entre pausas cortas), manda lo dicho cuando hacés
 * una pausa de verdad y vuelve a escuchar cuando Zeus termina de hablar, hasta que Jose cuelga.
 * Mientras Zeus piensa o habla, el micrófono descansa (así no se oye a sí mismo). Todo corre en el hilo principal.
 */
final class Llamada implements RecognitionListener {
    interface Oyente {
        /** Empezó a escuchar (el núcleo late con tu voz). */
        void escuchando();
        /** El volumen de tu voz, de 0 a 1. */
        void nivel(float n);
        /** Lo que va entendiendo mientras hablás. */
        void oyendo(String texto);
        /** Lo que dijiste, completo: va para Zeus. */
        void dijo(String texto);
        /** Un silencio largo: Logica.LLAMADA_PREGUNTAR o Logica.LLAMADA_COLGAR. */
        void silencio(int accion);
        /** No se puede seguir escuchando: hay que colgar. */
        void problema(String motivo);
    }

    /** Una pausa así de larga quiere decir que terminaste de hablar. */
    static final long PAUSA_MS = 1500;

    private final Context c;
    private final Oyente o;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SpeechRecognizer oido;
    private boolean activa, escuchando, porEscuchar, apurar; // apurar: Jose tocó el núcleo, lo que llegue se manda de una vez
    private String dicho = "";
    private int vacios, fallos, sinRed;
    private final Runnable escucharYa = this::escuchar;
    private final Runnable mandar = this::mandarLoDicho;

    Llamada(Context c, Oyente o) { this.c = c; this.o = o; }

    boolean activa() { return activa; }

    /** Si está escuchando o a punto de escuchar (o juntando lo que dijiste para mandarlo). */
    boolean atenta() { return activa && (escuchando || porEscuchar || !dicho.isEmpty()); }

    /** Empieza la llamada; la primera escucha arranca cuando Zeus termina de saludar (aEscuchar). */
    void empezar() { activa = true; vacios = 0; fallos = 0; sinRed = 0; apurar = false; dicho = ""; }

    void colgar() {
        activa = false;
        escuchando = false;
        porEscuchar = false;
        apurar = false;
        dicho = "";
        h.removeCallbacksAndMessages(null);
        destruir();
    }

    /** A escuchar otra vez (Zeus terminó de hablar o lo interrumpiste). */
    void aEscuchar(long esperaMs) {
        if (!activa) return;
        porEscuchar = true;
        h.removeCallbacks(escucharYa);
        h.postDelayed(escucharYa, esperaMs);
    }

    /** Sale de la espera (en segundo plano): el silencio vuelve a contar desde cero. */
    void despertar() {
        if (!activa) return;
        vacios = 0;
        fallos = 0;
        sinRed = 0;
        aEscuchar(0);
    }

    /** Zeus va a pensar o a hablar: el micrófono descansa. */
    void pausar() {
        h.removeCallbacks(escucharYa);
        h.removeCallbacks(mandar);
        escuchando = false;
        porEscuchar = false;
        apurar = false;
        dicho = ""; // lo que no alcanzó a mandarse se pierde: Zeus va a hablar
        if (oido != null) { try { oido.cancel(); } catch (RuntimeException ignored) {} }
    }

    /** Jose tocó el núcleo mientras hablaba: ya terminó, se manda lo que haya. */
    void mandarYa() {
        if (!activa) return;
        if (dicho.isEmpty()) { if (oido != null && escuchando) { apurar = true; oido.stopListening(); } return; }
        h.removeCallbacks(mandar);
        mandarLoDicho();
    }

    private void escuchar() {
        porEscuchar = false;
        if (!activa) return;
        try {
            if (oido == null) {
                oido = SpeechRecognizer.createSpeechRecognizer(c);
                oido.setRecognitionListener(this);
            }
            escuchando = true;
            if (dicho.isEmpty()) o.escuchando();
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    // que espere más antes de dar por terminado lo que decís (no todos los teléfonos lo respetan;
                    // por eso además se juntan los pedazos y se manda solo después de PAUSA_MS de silencio)
                    .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                    .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.getPackageName());
            oido.startListening(i);
        } catch (RuntimeException e) {
            otraVez();
        }
    }

    /** El dictado se trabó: se crea de nuevo; a la tercera seguida, se cuelga. */
    private void otraVez() {
        destruir();
        if (++fallos >= 3) { o.problema("No pude seguir escuchando. Cuelgo y probamos otra vez."); return; }
        aEscuchar(600);
    }

    private void mandarLoDicho() {
        String t = dicho.trim();
        dicho = "";
        pausar();
        if (!activa) return;
        if (t.isEmpty()) { aEscuchar(0); return; }
        o.dijo(t);
    }

    private void destruir() {
        if (oido != null) {
            try { oido.destroy(); } catch (RuntimeException ignored) {}
            oido = null;
        }
    }

    // ---------- lo que avisa el dictado
    @Override public void onReadyForSpeech(Bundle b) { fallos = 0; } // el dictado arrancó bien
    @Override public void onBeginningOfSpeech() { h.removeCallbacks(mandar); } // siguió hablando: todavía no se manda
    @Override public void onRmsChanged(float db) { if (escuchando) o.nivel((db + 2f) / 12f); }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onEvent(int tipo, Bundle b) { }

    @Override
    public void onPartialResults(Bundle b) {
        String t = primero(b);
        if (t.isEmpty() || !escuchando) return;
        h.removeCallbacks(mandar);
        o.oyendo(Logica.unirDichos(dicho, t));
    }

    @Override
    public void onResults(Bundle b) {
        if (!activa || !escuchando) return;
        escuchando = false;
        String t = primero(b);
        if (t.isEmpty()) { vacio(); return; }
        vacios = 0;
        fallos = 0;
        sinRed = 0;
        dicho = Logica.unirDichos(dicho, t);
        o.oyendo(dicho);
        if (apurar) { apurar = false; h.removeCallbacks(mandar); mandarLoDicho(); return; } // ya dijo que terminó
        // sigue escuchando por si continúa; si se queda callado PAUSA_MS, se manda
        h.removeCallbacks(mandar);
        h.postDelayed(mandar, PAUSA_MS);
        aEscuchar(60);
    }

    @Override
    public void onError(int e) {
        if (!activa || !escuchando) return; // un error después de cancelar no cuenta
        escuchando = false;
        if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { vacio(); return; }
        if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { o.problema("Necesito permiso para el micrófono."); return; }
        if (!dicho.isEmpty()) { h.removeCallbacks(mandar); mandarLoDicho(); return; } // lo que ya dijiste no se pierde
        if (e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER) {
            if (++sinRed >= 3) o.problema("Se cortó el internet y no te puedo escuchar. Cuelgo por ahora.");
            else aEscuchar(1000);
            return;
        }
        otraVez(); // ocupado u otro: se crea de nuevo
    }

    /** Terminó de escuchar sin oír nada nuevo: si ya habías dicho algo, se manda; si no, cuenta el silencio. */
    private void vacio() {
        apurar = false;
        sinRed = 0; // el dictado sí funciona: solo no hablaste
        if (!dicho.isEmpty()) { h.removeCallbacks(mandar); mandarLoDicho(); return; }
        int a = Logica.silencio(++vacios);
        if (a == Logica.LLAMADA_SEGUIR) aEscuchar(150);
        else o.silencio(a);
    }

    private static String primero(Bundle b) {
        ArrayList<String> t = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return t == null || t.isEmpty() || t.get(0) == null ? "" : t.get(0).trim();
    }
}
