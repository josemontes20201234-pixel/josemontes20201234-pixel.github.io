package com.josemontes.bitacora;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** El ícono «Burbuja Trader»: pide el permiso de mostrarse encima de otras apps y enciende la burbuja. */
public class Encender extends Activity {
    private boolean pidioNotis;

    @Override protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= 33 && !pidioNotis && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pidioNotis = true; requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1); return;
        }
        if (Settings.canDrawOverlays(this)) {
            if (getIntent() != null && getIntent().getBooleanExtra("sub", false)) {
                startActivity(new Intent(this, Permiso.class).putExtra("sub", true));
                finish();
                return;
            }
            startForegroundService(new Intent(this, Burbuja.class).setAction(Burbuja.ENCENDER));
            finish();
            return;
        }
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER);
        c.setPadding(60, 60, 60, 60); c.setBackgroundColor(0xFF0F1114);
        TextView t = new TextView(this); t.setText("Burbuja de Bitácora"); t.setTextColor(Burbuja.ORO_C); t.setTextSize(24); t.setTypeface(Typeface.DEFAULT_BOLD); t.setGravity(Gravity.CENTER);
        TextView d = new TextView(this); d.setTextColor(0xFFE6E6E6); d.setTextSize(16); d.setGravity(Gravity.CENTER); d.setPadding(0, 30, 0, 40);
        d.setText("Para que Bitácora se vea encima de tu app de trading, Android te pide un permiso.\n\nTocá el botón, buscá «Bitácora Trader» y activá «Mostrar sobre otras apps». Después regresá aquí.");
        TextView b = new TextView(this); b.setText("Dar permiso"); b.setTextColor(0xFF0F1114); b.setTextSize(17); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER); b.setPadding(40, 30, 40, 30); b.setBackgroundColor(Burbuja.ORO_C);
        b.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        c.addView(t); c.addView(d); c.addView(b);
        setContentView(c);
    }
}
