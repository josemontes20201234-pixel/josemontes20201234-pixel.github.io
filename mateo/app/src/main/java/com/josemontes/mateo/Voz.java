package com.josemontes.mateo;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** La voz de Zeus: la del teléfono (gratis), en español. */
final class Voz implements TextToSpeech.OnInitListener {
    private final TextToSpeech tts;
    private boolean lista;
    private String pendiente;
    private Runnable alEmpezar, alTerminar;

    /** Lo que se hace cuando empieza y cuando termina de hablar (llega en otro hilo). */
    void alHablar(Runnable empezar, Runnable terminar) { alEmpezar = empezar; alTerminar = terminar; }

    Voz(Context c) { tts = new TextToSpeech(c.getApplicationContext(), this); }

    @Override
    public void onInit(int estado) {
        if (estado != TextToSpeech.SUCCESS) return;
        int r = tts.setLanguage(new Locale("es", "US"));
        if (r < 0) tts.setLanguage(new Locale("es"));
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { if (alEmpezar != null) alEmpezar.run(); }
            @Override public void onDone(String id) { if (alTerminar != null) alTerminar.run(); }
            @Override public void onError(String id) { if (alTerminar != null) alTerminar.run(); }
            @Override public void onStop(String id, boolean interrumpido) { if (alTerminar != null) alTerminar.run(); }
        });
        lista = true;
        if (pendiente != null) { decir(pendiente); pendiente = null; }
    }

    void decir(String t) {
        if (t == null || t.isEmpty()) return;
        if (!lista) { pendiente = t; return; }
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "zeus");
    }

    /** Si la voz del teléfono ya está lista para hablar. */
    boolean lista() { return lista; }

    void callar() { if (lista) tts.stop(); }

    void cerrar() { tts.shutdown(); }
}
