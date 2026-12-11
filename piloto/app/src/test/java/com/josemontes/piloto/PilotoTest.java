package com.josemontes.piloto;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.Button;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * La pantalla de Meraki Piloto en los dos estilos: los cuadritos escogen y quitan, el total y el botón cambian, el estilo
 * se guarda y la caja compartida abre su sitio. Imprime fotos (CAPTURA_x_INICIO … _FIN). Sin internet.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PilotoTest {
    private SharedPreferences prefs() { return RuntimeEnvironment.getApplication().getSharedPreferences("piloto", 0); }

    private Activity abrir(String estilo) {
        SharedPreferences.Editor e = prefs().edit().clear();
        if (estilo != null) e.putString("estilo", estilo);
        e.commit();
        return Robolectric.buildActivity(Main.class).setup().get();
    }

    private static View buscar(Activity a, String t, int como) {
        ArrayList<View> l = new ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(l, t, como);
        return l.isEmpty() ? null : l.get(0);
    }

    private static View porDescripcion(Activity a, String t) { return buscar(a, t, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION); }

    private static View porTexto(Activity a, String t) { return buscar(a, t, View.FIND_VIEWS_WITH_TEXT); }

    @Test
    public void abreEnBentoConLosDosArticulosEscogidos() {
        Activity a = abrir(null);
        assertNotNull("el botón dice el total de los dos", porTexto(a, "Guardar PDF · $4.70"));
        assertNotNull(porDescripcion(a, "Estilo Meraki, $4.00, escogido"));
        assertNotNull(porDescripcion(a, "Gaseosa, $0.70, escogido"));
        assertNotNull("el bento es el estilo de entrada", porDescripcion(a, "Estilo Bento de vidrio, escogido"));
        foto(a, "bento");
    }

    @Test
    public void tocarUnCuadritoLoQuitaYCambiaElTotal() {
        Activity a = abrir(null);
        porDescripcion(a, "Gaseosa, $0.70, escogido").performClick();
        assertNotNull(porTexto(a, "Guardar PDF · $4.00"));
        assertNotNull("la gaseosa quedó sin escoger", porDescripcion(a, "Gaseosa, $0.70, sin escoger"));
        foto(a, "bento_solo_corte");
        porDescripcion(a, "Estilo Meraki, $4.00, escogido").performClick();
        Button g = (Button) porTexto(a, "Guardar PDF · $0.00");
        assertNotNull(g);
        assertFalse("sin nada escogido no se puede guardar el recibo", g.isEnabled());
        porDescripcion(a, "Gaseosa, $0.70, sin escoger").performClick();
        assertTrue(porTexto(a, "Guardar PDF · $0.70").isEnabled());
    }

    @Test
    public void elClasicoEsComoAntesYElEstiloSeQuedaGuardado() {
        Activity a = abrir(null);
        porDescripcion(a, "Gaseosa, $0.70, escogido").performClick(); // lo escogido se mantiene al cambiar de estilo
        porDescripcion(a, "Estilo Clásico").performClick();
        assertEquals("clasico", prefs().getString("estilo", ""));
        assertNotNull("las casillas de la primera versión", porTexto(a, "Estilo Meraki   ·   $4.00"));
        assertNull("ya no hay cuadritos", porDescripcion(a, "Gaseosa, $0.70"));
        assertNotNull(porTexto(a, "Guardar PDF · $4.00"));
        foto(a, "clasico");
        Activity otra = Robolectric.buildActivity(Main.class).setup().get();
        assertNotNull("al abrir de nuevo sigue en Clásico", porDescripcion(otra, "Estilo Clásico, escogido"));
        porDescripcion(otra, "Estilo Bento de vidrio").performClick();
        assertEquals("bento", prefs().getString("estilo", ""));
        assertNotNull(porDescripcion(otra, "Gaseosa, $0.70, escogido"));
    }

    @Test
    public void laCajaCompartidaAbreSuSitio() {
        Activity a = abrir(null);
        porTexto(a, "Ir a caja compartida").performClick();
        Intent i = shadowOf(a).getNextStartedActivity();
        assertNotNull(i);
        assertEquals(Intent.ACTION_VIEW, i.getAction());
        assertEquals(Main.CAJA, i.getDataString());
    }

    private static void foto(Activity a, String nombre) {
        View raiz = a.getWindow().getDecorView();
        float d = a.getResources().getDisplayMetrics().density;
        int w = Math.round(384 * d), h = Math.round(832 * d);
        raiz.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        raiz.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        raiz.draw(new Canvas(b));
        Bitmap chica = Bitmap.createScaledBitmap(b, w / 2, h / 2, true);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        chica.compress(Bitmap.CompressFormat.JPEG, 85, o);
        String t = Base64.getEncoder().encodeToString(o.toByteArray());
        StringBuilder sb = new StringBuilder("CAPTURA_" + nombre + "_INICIO\n");
        for (int i = 0; i < t.length(); i += 76) sb.append(t, i, Math.min(t.length(), i + 76)).append('\n');
        sb.append("CAPTURA_").append(nombre).append("_FIN");
        System.out.println(sb);
    }
}
