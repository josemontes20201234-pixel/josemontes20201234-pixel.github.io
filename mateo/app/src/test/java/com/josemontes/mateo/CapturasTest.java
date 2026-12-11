package com.josemontes.mateo;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.ByteArrayOutputStream;
import java.util.Base64;

/**
 * Fotos de la pantalla de Zeus sin emulador: Robolectric dibuja las vistas de verdad (Skia) en la compu de pruebas.
 * Imprime cada foto en base64 entre CAPTURA_x_INICIO y CAPTURA_x_FIN. Solo datos inventados y sin internet.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CapturasTest {
    private static final String AGENDA = "{\"citas\":[{\"t\":" + (System.currentTimeMillis() + 7_200_000L) + ",\"nombre\":\"Ana Prueba\",\"tel\":\"7000-0000\",\"servicio\":\"Corte moderno\"}],"
            + "\"cumple\":[{\"nombre\":\"Beto Prueba\",\"tel\":\"\"}],\"toca\":[{\"nombre\":\"Carlos Prueba\",\"tel\":\"7000-0001\",\"dias\":29}],"
            + "\"bajo\":[{\"n\":\"Café\",\"stock\":2}],\"fiados\":12,\"hoy\":{\"vendido\":18.5,\"cobros\":4,\"gastado\":2.25},"
            + "\"mes\":{\"vendido\":420.5,\"gastado\":180},\"programa\":{\"meta\":8,\"premio\":\"corte gratis\"},"
            + "\"premios\":[{\"nombre\":\"Rosa Prueba\",\"tel\":\"7000-0002\",\"sellos\":8}],\"gastado\":0.09,\"limite\":3}";

    private Activity abrir(String estilo, boolean elegido, String paleta) throws Exception { return abrir(estilo, elegido, paleta, false); }

    private Activity abrir(String estilo, boolean elegido, String paleta, boolean animado) throws Exception {
        SharedPreferences.Editor e = RuntimeEnvironment.getApplication().getSharedPreferences("mateo", 0).edit().clear();
        e.putString("clave", "0123456789abcdef0123456789abcdef0123456789abcdef").putBoolean("vinculado", true)
                .putBoolean("estilo_elegido", elegido).putBoolean("permisos_zeus", true)
                .putString("agenda", AGENDA).putLong("agenda_hora", System.currentTimeMillis() + 3_600_000L) // no pide la agenda (sin internet)
                .putString("recordatorios", "[{\"id\":1,\"t\":" + (System.currentTimeMillis() + 10_800_000L) + ",\"texto\":\"Comprar navajas\"}]").putInt("recordatorio_sig", 2)
                .putString("correo_estado", "{\"cliente\":true,\"cuentas\":{\"meraki\":{\"email\":\"meraki.prueba@gmail.com\",\"agente\":true,\"enviar\":true},\"personal\":null},\"agente\":{\"gastado\":0.12,\"limite\":3}}");
        if (estilo != null) e.putString("estilo", estilo);
        if (paleta != null) e.putString("paleta", paleta);
        e.commit();
        // sin animaciones: fondos quietos y sin entrada (con «animado», como en el teléfono: entrada, encendido de cabina, fondos vivos)
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, animado ? 1f : 0f);
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper(animado ? 3000 : 0, java.util.concurrent.TimeUnit.MILLISECONDS);
        return a;
    }

    private static ScrollView buscarScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            ScrollView s = buscarScroll(((ViewGroup) v).getChildAt(i));
            if (s != null) return s;
        }
        return null;
    }

    private void foto(Activity a, String nombre, int bajarDp) {
        View raiz = a.getWindow().getDecorView();
        float d = a.getResources().getDisplayMetrics().density;
        int w = Math.round(384 * d), h = Math.round(832 * d);
        raiz.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        raiz.layout(0, 0, w, h);
        ScrollView s = buscarScroll(raiz);
        if (s != null && bajarDp > 0) s.scrollTo(0, Math.round(bajarDp * d));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        raiz.draw(new Canvas(b));
        imprimir(nombre, Bitmap.createScaledBitmap(b, w / 2, h / 2, true));
    }

    private static void imprimir(String nombre, Bitmap chica) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        chica.compress(Bitmap.CompressFormat.JPEG, 85, o);
        String t = Base64.getEncoder().encodeToString(o.toByteArray());
        StringBuilder sb = new StringBuilder("CAPTURA_" + nombre + "_INICIO\n");
        for (int i = 0; i < t.length(); i += 76) sb.append(t, i, Math.min(t.length(), i + 76)).append('\n');
        sb.append("CAPTURA_").append(nombre).append("_FIN");
        System.out.println(sb);
    }

    @Test
    public void estilos() throws Exception {
        for (String e : new String[]{"hud", "cabina", "holo", "vidrio"}) {
            Activity a = abrir(e, true, null);
            foto(a, e + "_arriba", 0);
            foto(a, e + "_medio", 640);
            foto(a, e + "_ajustes", 1500);
        }
        Activity h = abrir("hud", true, null);
        foto(h, "hud_correos", 1950);
        foto(h, "hud_whatsapp", 2420);
        foto(abrir(null, false, null), "selector", 0);
        foto(abrir("cabina", true, "neon"), "cabina_neon", 0);
        foto(abrir("hud", true, "dorado"), "hud_dorado", 0);
    }

    /** El widget de la pantalla de inicio, en cada estilo, dibujado con su RemoteViews de verdad. */
    @Test
    public void widget() throws Exception {
        for (String e : new String[]{"hud", "cabina", "holo", "vidrio"}) {
            Activity a = abrir(e, true, null);
            android.widget.RemoteViews rv = ZeusWidget.armar(a, 320, 120);
            android.widget.FrameLayout caja = new android.widget.FrameLayout(a);
            caja.setBackgroundColor(0xFF33404F); // como un fondo de pantalla
            View w = rv.apply(a, caja);
            float d = a.getResources().getDisplayMetrics().density;
            int ancho = Math.round(340 * d), alto = Math.round(140 * d);
            caja.addView(w, new android.widget.FrameLayout.LayoutParams(Math.round(320 * d), Math.round(120 * d), android.view.Gravity.CENTER));
            caja.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(alto, View.MeasureSpec.EXACTLY));
            caja.layout(0, 0, ancho, alto);
            Bitmap b = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888);
            caja.draw(new Canvas(b));
            imprimir("widget_" + e, b);
        }
    }

    /** Con animaciones: la entrada «INICIANDO ZEUS», el encendido de la cabina y los fondos vivos corren sin romper nada. */
    @Test
    public void conAnimaciones() throws Exception {
        for (String e : new String[]{"hud", "cabina", "holo", "vidrio"}) foto(abrir(e, true, null, true), e + "_animado", 0);
        foto(abrir("hud", false, null, true), "selector_animado", 0);
    }
}
