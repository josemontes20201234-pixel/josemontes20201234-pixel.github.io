package com.josemontes.piloto;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** El ícono abre siempre la caja de la página web y nada más, aunque otra app le pida otra dirección. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PilotoTest {
    private static final String BUENA = "https://josemontes20201234-pixel.github.io/meraki-piloto/";
    private final Application app = RuntimeEnvironment.getApplication();

    @Test
    public void elIconoDeSiempreAbreLaPagina() throws Exception {
        PackageManager pm = app.getPackageManager();
        assertEquals("Meraki Piloto", pm.getApplicationLabel(app.getApplicationInfo()).toString());
        ActivityInfo a = pm.getActivityInfo(new ComponentName(app, "com.josemontes.piloto.Main"), PackageManager.GET_META_DATA);
        assertEquals(BUENA, a.metaData.getString("android.support.customtabs.trusted.DEFAULT_URL"));
        assertEquals(BUENA, Main.PAGINA);
        assertTrue(app.getString(R.string.asset_statements).contains("\"site\": \"https://josemontes20201234-pixel.github.io\""));
    }

    @Test
    public void otraAppNoLePuedeCambiarLaDireccion() {
        Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com/"));
        assertEquals(BUENA, Robolectric.buildActivity(Main.class, i).get().getLaunchingUrl().toString());
    }
}
