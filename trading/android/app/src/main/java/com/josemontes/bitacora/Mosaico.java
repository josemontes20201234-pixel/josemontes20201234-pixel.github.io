package com.josemontes.bitacora;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** El botón «Bitácora Trader» del panel rápido (como «Grabar pantalla»): enciende o apaga los subtítulos.
 *  Al encender, Android pide cada vez el permiso de ver la pantalla. */
public class Mosaico extends TileService {
    @Override public void onStartListening() { pintar(); }
    @Override public void onTileAdded() { pintar(); }

    private void pintar() {
        Tile t = getQsTile(); if (t == null) return;
        t.setLabel("Bitácora Trader");
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_noti));
        t.setState(Burbuja.subActivo ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(Burbuja.subActivo ? "Subtítulos encendidos" : "Subtítulos");
        t.updateTile();
    }

    @Override public void onClick() {
        if (Burbuja.subActivo) {
            try { startService(new Intent(this, Burbuja.class).setAction(Burbuja.SUB_APAGAR)); } catch (Exception e) { Burbuja.subActivo = false; }
            Burbuja.subActivo = false;
            pintar();
            return;
        }
        Intent i = new Intent(this, Settings.canDrawOverlays(this) ? Permiso.class : Encender.class).putExtra("sub", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 3, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        else startActivityAndCollapse(i);
    }
}
