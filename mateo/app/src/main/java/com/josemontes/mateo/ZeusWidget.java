package com.josemontes.mateo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * El widget de Zeus en la pantalla de inicio: el núcleo (tocalo para hablarle), lo vendido hoy, las citas
 * y la meta del mes, con el estilo y los colores escogidos. Se repinta cuando Zeus trae la agenda (cada media hora),
 * al cambiar la meta, el estilo o los colores, y al encender el teléfono. No gasta nada: usa la agenda guardada.
 */
public class ZeusWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) pintar(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        pintar(c, m, id);
    }

    /** Repinta todos los widgets de Zeus (desde cualquier hilo: se hace en el principal). */
    static void actualizar(Context c) {
        Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(app);
                if (m == null) return;
                for (int id : m.getAppWidgetIds(new ComponentName(app, ZeusWidget.class))) pintar(app, m, id);
            } catch (Exception e) { Log.w("Zeus", "No se pudo actualizar el widget", e); }
        });
    }

    private static void pintar(Context c, AppWidgetManager m, int id) {
        try {
            Bundle o = m.getAppWidgetOptions(id);
            int anchoDp = Math.max(180, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250));
            int altoDp = Math.max(80, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110));
            m.updateAppWidget(id, armar(c, anchoDp, altoDp));
        } catch (Exception ex) { Log.w("Zeus", "No se pudo pintar el widget", ex); }
    }

    /** El widget de ese tamaño (en dp), con los números guardados y los colores y el estilo escogidos. */
    static RemoteViews armar(Context c, int anchoDp, int altoDp) throws Exception {
        SharedPreferences p = Red.prefs(c);
        Paleta pal = Paleta.porId(p.getString("paleta", "lima"));
        Estilo e = Estilo.porId(p.getString("estilo", Estilo.HUD.id));
        float d = c.getResources().getDisplayMetrics().density;
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_zeus);
        rv.setImageViewBitmap(R.id.w_fondo, fondo(c, e, pal, Math.round(anchoDp * d), Math.round(altoDp * d), d));
        rv.setImageViewBitmap(R.id.w_nucleo, nucleo(c, pal, Math.round(72 * d)));
        rv.setInt(R.id.w_mic, "setColorFilter", pal.brillo);
        rv.setTextColor(R.id.w_titulo, pal.brillo);
        rv.setTextColor(R.id.w_vendido, pal.texto);
        rv.setTextColor(R.id.w_citas, pal.suave());
        rv.setTextColor(R.id.w_meta, pal.tenue());
        long ahora = System.currentTimeMillis();
        rv.setTextViewText(R.id.w_titulo, "ZEUS · " + Logica.fechaCorta(ahora));
        JSONObject a = new JSONObject(p.getString("agenda", "{}"));
        if (!a.has("citas")) {
            rv.setTextViewText(R.id.w_vendido, "Hola, Jose");
            rv.setTextViewText(R.id.w_citas, "Abrí Zeus para traer tus números");
            rv.setTextViewText(R.id.w_meta, "");
            rv.setViewVisibility(R.id.w_meta_barra, View.GONE);
        } else {
            JSONObject h = a.optJSONObject("hoy");
            rv.setTextViewText(R.id.w_vendido, (h == null ? "—" : Logica.plata(h.optDouble("vendido", 0))) + " hoy");
            List<Long> tiempos = new ArrayList<>();
            JSONArray citas = a.optJSONArray("citas");
            if (citas != null) for (int i = 0; i < citas.length(); i++) { JSONObject x = citas.optJSONObject(i); if (x != null) tiempos.add(x.optLong("t")); }
            int n = Logica.citasDeHoy(tiempos, ahora);
            String prox = Logica.proximaCita(tiempos, ahora);
            rv.setTextViewText(R.id.w_citas, n == 0 ? "Sin citas hoy" : (n == 1 ? "1 cita" : n + " citas") + (prox.isEmpty() ? " · ya pasaron" : " · próxima " + prox));
            JSONObject mes = a.optJSONObject("mes");
            double meta = p.getFloat("meta", (float) Logica.META_POR_DEFECTO);
            if (mes != null) {
                double llevado = mes.optDouble("vendido", 0) - mes.optDouble("gastado", 0);
                rv.setViewVisibility(R.id.w_meta_barra, View.VISIBLE);
                rv.setImageViewBitmap(R.id.w_meta_barra, barra(pal, Logica.porcentaje(Math.max(0, llevado), meta)));
                rv.setTextViewText(R.id.w_meta, "Meta: " + Logica.plata(llevado) + " de " + Logica.plataCorta(meta));
            } else {
                rv.setViewVisibility(R.id.w_meta_barra, View.GONE);
                rv.setTextViewText(R.id.w_meta, "");
            }
        }
        rv.setOnClickPendingIntent(R.id.w_raiz, abrir(c, 801, null));
        rv.setOnClickPendingIntent(R.id.w_nucleo, abrir(c, 802, "escuchar"));
        rv.setOnClickPendingIntent(R.id.w_mic, abrir(c, 802, "escuchar"));
        return rv;
    }

    /** Abre Zeus; con «escuchar» empieza a escucharte apenas abre. */
    private static PendingIntent abrir(Context c, int req, String accion) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (accion != null) i.putExtra("accion", accion);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** El panel del estilo escogido; en Vidrio y Bento de vidrio, con una base oscura para que se lea sobre cualquier fondo de pantalla. */
    private static Bitmap fondo(Context c, Estilo e, Paleta pal, int w, int h, float d) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        if (e.vidrio) {
            Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
            base.setColor(Paleta.conAlfa(pal.fondo, 0xD9));
            k.drawRoundRect(new RectF(0, 0, w, h), 22 * d, 22 * d, base);
        }
        Drawable t = new Piel(c, e, pal).tarjeta(22, true);
        t.setBounds(0, 0, w, h);
        t.draw(k);
        return b;
    }

    /** La barrita de la meta: se dibuja aquí (con los colores de la paleta) y el widget la estira a su ancho. */
    private static Bitmap barra(Paleta pal, int pct) {
        int w = 200, h = 8;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setColor(Paleta.conAlfa(pal.texto, 0x33));
        k.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, pt);
        if (pct > 0) {
            pt.setColor(pal.acento);
            k.drawRoundRect(new RectF(0, 0, Math.max(h, w * pct / 100f), h), h / 2f, h / 2f, pt);
        }
        return b;
    }

    /** Una foto del núcleo (sin moverse). */
    private static Bitmap nucleo(Context c, Paleta pal, int s) {
        Nucleo n = new Nucleo(c, pal);
        n.pausar();
        int medida = View.MeasureSpec.makeMeasureSpec(s, View.MeasureSpec.EXACTLY);
        n.measure(medida, medida);
        n.layout(0, 0, s, s);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        n.draw(new Canvas(b));
        return b;
    }
}
