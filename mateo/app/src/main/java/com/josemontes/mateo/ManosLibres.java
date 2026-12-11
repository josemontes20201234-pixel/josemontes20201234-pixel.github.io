package com.josemontes.mateo;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;

/**
 * Manos libres: con el modo encendido y Zeus a la vista, escucha seguido esperando la palabra «Zeus».
 * Cuando la oye, avisa con lo que se dijo después (la orden) y se queda en pausa mientras Zeus escucha,
 * piensa o habla. Si el teléfono puede, reconoce la voz dentro del teléfono (sin mandar audio a internet).
 */
final class ManosLibres implements RecognitionListener {
    interface Oyente {
        /** Se dijo «Zeus»; «orden» es lo que vino después ("" si solo dijo el nombre). */
        void dijeronZeus(String orden);

        /** No se puede escuchar (sin permiso o sin reconocimiento de voz): se apagó solo. */
        void noSePuede(String motivo);
    }

    private final Context c;
    private final Oyente oyente;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable empezar = this::escuchar;
    private SpeechRecognizer r;
    private boolean encendido, pausado, enTelefono;

    ManosLibres(Context c, Oyente oyente) {
        this.c = c;
        this.oyente = oyente;
    }

    boolean encendido() { return encendido; }

    void encender() {
        if (encendido) return;
        if (!SpeechRecognizer.isRecognitionAvailable(c)) { oyente.noSePuede("Este teléfono no tiene reconocimiento de voz para escuchar seguido."); return; }
        encendido = true;
        pausado = false;
        crear(true);
        escucharEn(300);
    }

    void apagar() {
        encendido = false;
        h.removeCallbacks(empezar);
        destruir();
    }

    /** Mientras Zeus escucha la orden, piensa o habla (y con la app escondida). */
    void pausar() {
        pausado = true;
        h.removeCallbacks(empezar);
        if (r != null) r.cancel();
    }

    void seguir() {
        if (!encendido) return;
        pausado = false;
        escucharEn(700);
    }

    private void crear(boolean dentroDelTelefono) {
        destruir();
        enTelefono = dentroDelTelefono && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(c);
        r = enTelefono ? SpeechRecognizer.createOnDeviceSpeechRecognizer(c) : SpeechRecognizer.createSpeechRecognizer(c);
        r.setRecognitionListener(this);
    }

    private void destruir() {
        if (r != null) { r.destroy(); r = null; }
    }

    private void escucharEn(long ms) {
        h.removeCallbacks(empezar);
        h.postDelayed(empezar, ms);
    }

    private void escuchar() {
        if (!encendido || pausado || r == null) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.getPackageName());
        try { r.startListening(i); } catch (RuntimeException e) { crear(enTelefono); escucharEn(2000); }
    }

    @Override
    public void onResults(Bundle b) {
        if (!encendido || pausado) return;
        ArrayList<String> t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (t != null) for (String s : t) {
            String orden = Logica.despuesDeZeus(s);
            if (orden != null) { pausar(); oyente.dijeronZeus(orden); return; }
        }
        escucharEn(150);
    }

    @Override
    public void onError(int e) {
        if (!encendido || pausado) return;
        if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { apagar(); oyente.noSePuede("Necesito permiso para el micrófono."); return; }
        if (enTelefono && (e == 12 || e == 13)) { crear(false); escucharEn(300); return; } // el español no está dentro del teléfono: se usa el de Google
        if (e == SpeechRecognizer.ERROR_CLIENT || e == 11) { crear(enTelefono); escucharEn(800); return; } // 11: se desconectó el servicio
        boolean red = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT;
        escucharEn(red ? 4000 : e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1000 : 200);
    }

    @Override public void onReadyForSpeech(Bundle b) { }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onRmsChanged(float db) { }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onPartialResults(Bundle b) { }
    @Override public void onEvent(int tipo, Bundle b) { }
}
