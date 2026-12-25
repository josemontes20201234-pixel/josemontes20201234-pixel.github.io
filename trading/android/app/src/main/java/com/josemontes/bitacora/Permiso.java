package com.josemontes.bitacora;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;

/** Pantallita invisible que solo muestra el permiso de Android para ver la pantalla. */
public class Permiso extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), 9);
    }
    @Override protected void onActivityResult(int pedido, int codigo, Intent datos) {
        Intent i = new Intent(this, Burbuja.class);
        if (codigo == RESULT_OK && datos != null) i.setAction(Burbuja.CAPTURA_OK).putExtra("codigo", codigo).putExtra("datos", datos);
        else i.setAction(Burbuja.CAPTURA_NO);
        if (getIntent() != null && getIntent().getBooleanExtra("sub", false)) i.putExtra("sub", true);
        startForegroundService(i);
        finish();
    }
}
