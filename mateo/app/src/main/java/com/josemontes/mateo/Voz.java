package com.josemontes.mateo;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/** La voz de Zeus: la del teléfono (gratis), en español. */
final class Voz implements TextToSpeech.OnInitListener {
    private final TextToSpeech tts;
    private boolean lista;
    private String pendiente;

    Voz(Context c) { tts = new TextToSpeech(c.getApplicationContext(), this); }

    @Override
    public void onInit(int estado) {
        if (estado != TextToSpeech.SUCCESS) return;
        int r = tts.setLanguage(new Locale("es", "US"));
        if (r < 0) tts.setLanguage(new Locale("es"));
        lista = true;
        if (pendiente != null) { decir(pendiente); pendiente = null; }
    }

    void decir(String t) {
        if (t == null || t.isEmpty()) return;
        if (!lista) { pendiente = t; return; }
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "zeus");
    }

    void callar() { if (lista) tts.stop(); }

    void cerrar() { tts.shutdown(); }
}
