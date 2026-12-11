package com.josemontes.mateo;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.IntentFilter;
import android.os.Bundle;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;
import org.robolectric.shadows.ShadowSpeechRecognizer;

import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

/**
 * La llamada con Zeus: se queda escuchando hasta que Jose cuelga, junta lo que dice entre pausas, el silencio no la corta
 * enseguida, y «adiós» o el botón Colgar sí la cuelgan. Sin internet: nada de esto le pregunta a Claude.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LlamadaTest {
    private Activity a;

    @Before
    public void abrir() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        // un servicio de dictado de mentiras: así la app cree que el teléfono puede escuchar
        ComponentName dictado = new ComponentName("com.prueba.dictado", "com.prueba.dictado.Servicio");
        ShadowPackageManager pm = shadowOf(app.getPackageManager());
        pm.addServiceIfNotPresent(dictado);
        pm.addIntentFilterForService(dictado, new IntentFilter(RecognitionService.SERVICE_INTERFACE));
        app.getSharedPreferences("mateo", 0).edit().clear()
                .putString("clave", "0123456789abcdef0123456789abcdef0123456789abcdef").putBoolean("vinculado", true)
                .putBoolean("estilo_elegido", true).putBoolean("permisos_zeus", true)
                .putString("agenda", "{\"citas\":[],\"cumple\":[],\"toca\":[],\"bajo\":[],\"fiados\":0,\"hoy\":{\"vendido\":0,\"cobros\":0,\"gastado\":0},"
                        + "\"mes\":{\"vendido\":0,\"gastado\":0},\"premios\":[],\"gastado\":0.5,\"limite\":30}")
                .putLong("agenda_hora", System.currentTimeMillis() + 3_600_000L) // no pide la agenda (sin internet)
                .commit();
        a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
    }

    private View porDescripcion(String d) {
        ArrayList<View> l = new ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(l, d, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        return l.isEmpty() ? null : l.get(0);
    }

    private static void esperar(long ms) { ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); }

    private ShadowSpeechRecognizer oido() { return shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()); }

    private static Bundle dijo(String t) {
        Bundle b = new Bundle();
        ArrayList<String> l = new ArrayList<>();
        l.add(t);
        b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, l);
        return b;
    }

    private void llamar() {
        View mic = porDescripcion("Llamar a Zeus");
        assertNotNull("el micrófono de la barra", mic);
        mic.performClick();
        esperar(2500); // saluda y se pone a escuchar
        assertNotNull("se ve la llamada, con su botón Colgar", porDescripcion("Colgar"));
    }

    @Test
    public void elMicrofonoAbreLaLlamadaYSeQuedaEscuchando() {
        llamar();
        assertNotNull("ya está escuchando", oido().getLastRecognizerIntent());
        assertEquals("es-US", oido().getLastRecognizerIntent().getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE));
        esperar(20_000);
        assertNotNull("20 segundos después la llamada sigue: nada la corta sola", porDescripcion("Colgar"));
    }

    @Test
    public void colgarCierraLaLlamada() {
        llamar();
        porDescripcion("Colgar").performClick();
        esperar(500);
        assertNull("ya no hay llamada", porDescripcion("Colgar"));
        assertNotNull("vuelve la portada", porDescripcion("Llamar a Zeus"));
    }

    @Test
    public void juntaLoQueDecisEntrePausasYAdiosCuelga() {
        llamar();
        oido().triggerOnResults(dijo("adiós"));
        esperar(600);
        assertNotNull("una pausa cortita no manda ni cuelga a media frase", porDescripcion("Colgar"));
        oido().triggerOnResults(dijo("Zeus"));
        esperar(6000); // se manda «adiós Zeus», se despide y cuelga
        assertNull("«adiós, Zeus» cuelga la llamada", porDescripcion("Colgar"));
    }

    @Test
    public void elSilencioNoCuelgaEnseguidaPeroAlFinalSi() {
        llamar();
        for (int i = 1; i <= 11; i++) {
            oido().triggerOnError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT);
            esperar(2500); // a la octava pregunta «¿Seguís ahí?» y vuelve a escuchar
            assertNotNull("con " + i + " silencios seguidos la llamada sigue", porDescripcion("Colgar"));
        }
        oido().triggerOnError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT);
        esperar(4000);
        assertNull("con 12 silencios seguidos (más de un minuto) cuelga", porDescripcion("Colgar"));
    }

    @Test
    public void sinInternetTresVecesCuelgaYAvisa() {
        llamar();
        for (int i = 0; i < 3; i++) {
            oido().triggerOnError(SpeechRecognizer.ERROR_NETWORK);
            esperar(1500);
        }
        assertNull("sin internet no se queda trabada: cuelga", porDescripcion("Colgar"));
    }
}
