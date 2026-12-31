package com.josemontes.piloto;

import android.net.Uri;

import com.google.androidbrowserhelper.trusted.LauncherActivity;

/**
 * Meraki Piloto: el ícono que abre la caja de verdad, la de la página web, en pantalla completa.
 * No guarda nada aquí: la cuenta, las ventas por subir y el respaldo viven en el navegador del teléfono, los mismos de siempre.
 * Conserva el nombre «Main» para que el ícono que ya estaba en la pantalla de inicio siga funcionando al actualizar.
 */
public class Main extends LauncherActivity {
    static final String PAGINA = "https://josemontes20201234-pixel.github.io/meraki-piloto/";

    /** Siempre la misma página: ninguna otra app puede pedirle que abra otra cosa. */
    @Override
    protected Uri getLaunchingUrl() { return Uri.parse(PAGINA); }
}
