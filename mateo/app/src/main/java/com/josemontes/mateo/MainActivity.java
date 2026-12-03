package com.josemontes.mateo;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** Pantalla de Mateo: vincular este teléfono, encender o apagar la burbuja y ver cuánto se ha gastado en el mes. */
public class MainActivity extends Activity {
    static final int PEDIR_PANTALLA = 41;
    private TextView estado, saldo;
    private Button encender;
    private boolean yaPedi;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding((int) (24 * d), (int) (40 * d), (int) (24 * d), (int) (32 * d));

        TextView titulo = new TextView(this);
        titulo.setText("Mateo");
        titulo.setTextColor(0xFFE9C46A);
        titulo.setTextSize(40);
        titulo.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        col.addView(titulo);

        TextView sub = texto("Tu asistente que mira la pantalla con vos. Tocá la burbuja dorada en cualquier app y Mateo te dice lo que ve. Dejala apretada para hacerle una pregunta con tu voz.", 16, 0xFFCFC8B8);
        sub.setPadding(0, (int) (8 * d), 0, (int) (24 * d));
        col.addView(sub);

        estado = texto("", 15, 0xFFF4EEE0);
        col.addView(estado);
        saldo = texto("", 15, 0xFFE9C46A);
        saldo.setPadding(0, (int) (6 * d), 0, (int) (20 * d));
        col.addView(saldo);

        encender = boton("Encender a Mateo", true);
        encender.setOnClickListener(v -> encender());
        col.addView(encender);
        Button apagar = boton("Apagar", false);
        apagar.setOnClickListener(v -> { stopService(new Intent(this, Ojo.class)); pintar(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) (12 * d);
        col.addView(apagar, lp);

        TextView nota = texto("Cada vez que lo encendés, Android te pregunta si Mateo puede ver tu pantalla: es normal, decile que sí («Toda la pantalla»). Mateo solo mira cuando vos tocás la burbuja. Cada vistazo cuesta menos de un centavo, con un tope de $3 al mes.", 13, 0xFF9C958A);
        nota.setPadding(0, (int) (24 * d), 0, 0);
        col.addView(nota);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0D0C0A);
        sv.addView(col);
        setContentView(sv);
        vincular();
    }

    @Override
    protected void onResume() { super.onResume(); pintar(); verSaldo(); }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    private Button boton(String t, boolean lleno) {
        float d = getResources().getDisplayMetrics().density;
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(lleno ? 0xFF14110B : 0xFFE9C46A);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(14 * d);
        if (lleno) g.setColors(new int[]{0xFFE9C46A, 0xFFC9A24A});
        else { g.setColor(Color.TRANSPARENT); g.setStroke((int) (1.5f * d), 0xFFC9A24A); }
        b.setBackground(g);
        b.setMinHeight((int) (54 * d));
        return b;
    }

    private void pintar() {
        boolean ok = Red.prefs(this).getBoolean("vinculado", false);
        String e = Ojo.encendido ? "● Mateo está encendido. Tocá la burbuja dorada." : "○ Mateo está apagado.";
        if (!ok) e = "Vinculando este teléfono…";
        estado.setText(e);
        encender.setEnabled(ok && !Ojo.encendido);
        encender.setAlpha(encender.isEnabled() ? 1f : 0.5f);
    }

    private void vincular() {
        if (Red.prefs(this).getBoolean("vinculado", false)) return;
        new Thread(() -> {
            JSONObject r = Red.post(this, "/ojo/vincular", null);
            runOnUiThread(() -> {
                if (r.optBoolean("ok")) { Red.prefs(this).edit().putBoolean("vinculado", true).apply(); verSaldo(); }
                else estado.setText("No se pudo vincular: " + r.optString("error", "error"));
                if (r.optBoolean("ok")) pintar();
            });
        }).start();
    }

    private void verSaldo() {
        if (!Red.prefs(this).getBoolean("vinculado", false)) return;
        new Thread(() -> {
            JSONObject r = Red.post(this, "/ojo/saldo", null);
            runOnUiThread(() -> {
                if (r.has("gastado")) saldo.setText("Este mes: " + Red.dinero(r.optDouble("gastado")) + " de " + Red.dinero(r.optDouble("limite", 3)));
            });
        }).start();
    }

    private void encender() {
        if (!Settings.canDrawOverlays(this)) {
            estado.setText("Primero activá «Mostrar sobre otras apps» para Mateo y volvé aquí.");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        java.util.ArrayList<String> faltan = new java.util.ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) faltan.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!faltan.isEmpty() && !yaPedi) { yaPedi = true; requestPermissions(faltan.toArray(new String[0]), 7); return; }
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        startActivityForResult(m.createScreenCaptureIntent(), PEDIR_PANTALLA);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        encender(); // sigue con el permiso de pantalla (si dijo que no al micrófono, solo no podrá preguntar con voz)
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (code != PEDIR_PANTALLA) return;
        if (res != RESULT_OK || data == null) { estado.setText("Sin permiso para ver la pantalla, Mateo no puede ayudarte."); return; }
        Intent i = new Intent(this, Ojo.class).putExtra("codigo", res).putExtra("datos", data);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        estado.postDelayed(this::pintar, 600);
        moveTaskToBack(true);
    }
}
