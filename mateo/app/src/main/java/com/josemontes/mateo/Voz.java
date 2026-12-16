package com.josemontes.mateo;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** La voz de Zeus: la del teléfono (gratis), en español. En Ajustes, Jose escoge cuál, el tono y la velocidad. */
final class Voz implements TextToSpeech.OnInitListener {
    static final float TONO = 0.9f, VELOCIDAD = 1.0f; // un poco más grave que la normal, estilo JARVIS
    private final Context ctx;
    private final TextToSpeech tts;
    private boolean lista;
    private String pendiente;
    private Runnable alEmpezar, alTerminar;

    /** Lo que se hace cuando empieza y cuando termina de hablar (llega en otro hilo). */
    void alHablar(Runnable empezar, Runnable terminar) { alEmpezar = empezar; alTerminar = terminar; }

    Voz(Context c) { ctx = c.getApplicationContext(); tts = new TextToSpeech(ctx, this); }

    @Override
    public void onInit(int estado) {
        if (estado != TextToSpeech.SUCCESS) return;
        int r = tts.setLanguage(new Locale("es", "US"));
        if (r < 0) tts.setLanguage(new Locale("es"));
        aplicarAjustes();
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { if (alEmpezar != null) alEmpezar.run(); }
            @Override public void onDone(String id) { Audio.devolverMusica(ctx); if (alTerminar != null) alTerminar.run(); }
            @Override public void onError(String id) { Audio.devolverMusica(ctx); if (alTerminar != null) alTerminar.run(); }
            @Override public void onStop(String id, boolean interrumpido) { Audio.devolverMusica(ctx); if (alTerminar != null) alTerminar.run(); }
        });
        lista = true;
        if (pendiente != null) { decir(pendiente); pendiente = null; }
    }

    void decir(String t) {
        if (t == null || t.isEmpty()) return;
        if (!lista) { pendiente = t; return; }
        // la música baja mientras Zeus habla y vuelve sola (no se pausa)
        tts.setAudioAttributes(Audio.atributos());
        Audio.bajarMusica(ctx);
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "zeus");
    }

    /** Si la voz del teléfono ya está lista para hablar. */
    boolean lista() { return lista; }

    /** Si está hablando (o tiene algo en cola para decir). */
    boolean hablando() { return lista && tts.isSpeaking(); }

    /** La voz, el tono y la velocidad que escogió Jose en Ajustes. */
    void aplicarAjustes() {
        SharedPreferences p = Red.prefs(ctx);
        String nombre = p.getString("voz", "");
        if (nombre.isEmpty()) { if (tts.setLanguage(new Locale("es", "US")) < 0) tts.setLanguage(new Locale("es")); } // la normal del teléfono
        else for (Voice v : vocesEnEspanol()) if (v.getName().equals(nombre)) { tts.setVoice(v); break; }
        tts.setPitch(p.getFloat("voz_tono", TONO));
        tts.setSpeechRate(p.getFloat("voz_velocidad", VELOCIDAD));
    }

    /** Las voces en español instaladas en el teléfono: primero las que funcionan sin internet. */
    List<Voice> vocesEnEspanol() {
        List<Voice> l = new ArrayList<Voice>();
        Set<Voice> todas;
        try { todas = tts.getVoices(); } catch (RuntimeException e) { todas = null; }
        if (todas == null) return l;
        for (Voice v : todas) {
            if (v == null || v.getLocale() == null || !"es".equals(v.getLocale().getLanguage())) continue;
            Set<String> f = v.getFeatures();
            if (f != null && f.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
            l.add(v);
        }
        Collections.sort(l, (a, b) -> a.isNetworkConnectionRequired() != b.isNetworkConnectionRequired()
                ? (a.isNetworkConnectionRequired() ? 1 : -1) : a.getName().compareTo(b.getName()));
        return l;
    }

    void callar() { if (lista) tts.stop(); }

    void cerrar() { tts.shutdown(); }
}
