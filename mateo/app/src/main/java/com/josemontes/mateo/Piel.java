package com.josemontes.mateo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;

/**
 * La «piel» de Zeus: hace el fondo de cada pieza de la pantalla según el estilo y la paleta escogidos.
 * La pantalla no sabe de estilos: pide una cajita, un botón o el menú y la piel se los da del estilo que toca.
 */
final class Piel {
    final Estilo e;
    final Paleta p;
    private final float d;

    Piel(Context c, Estilo estilo, Paleta paleta) {
        e = estilo;
        p = paleta;
        d = c.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    /** Una cajita del tablero (números, conversación, núcleo). «Resaltada» brilla más. */
    Drawable tarjeta(int radio, boolean resaltada) {
        if (e.neon) return new MarcoHud(p, d, MarcoHud.TARJETA, resaltada, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, PanelCabina.TARJETA, resaltada);
        if (e.bento) return new VidrioBento(p, d, VidrioBento.TARJETA, resaltada, radio + 4);
        return vidrio(radio, resaltada);
    }

    /** Una fila de la lista de HOY. */
    Drawable fila() {
        if (e.neon) return new MarcoHud(p, d, MarcoHud.FILA, false, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, PanelCabina.FILA, false);
        if (e.bento) return new VidrioBento(p, d, VidrioBento.FILA, false, 20);
        return vidrio(18, false);
    }

    /** Fondo de botón: «lleno» es el principal (con el acento); el otro es discreto. */
    Drawable boton(boolean lleno) {
        if (e.neon) return new MarcoHud(p, d, lleno ? MarcoHud.BOTON_LLENO : MarcoHud.BOTON, false, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, lleno ? PanelCabina.BOTON_LLENO : PanelCabina.BOTON, false);
        if (e.bento) return new VidrioBento(p, d, lleno ? VidrioBento.BOTON_LLENO : VidrioBento.BOTON, false, 100);
        GradientDrawable g;
        if (lleno) g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{p.brillo, p.acento});
        else {
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x2BFFFFFF, 0x0FFFFFFF});
            g.setStroke(Math.max(1, dp(1)), 0x38FFFFFF);
        }
        g.setCornerRadius(dp(100));
        return g;
    }

    /** El menú lateral. */
    Drawable riel() {
        if (e.neon) return new MarcoHud(p, d, MarcoHud.RIEL, false, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, PanelCabina.RIEL, false);
        if (e.bento) return new VidrioBento(p, d, VidrioBento.RIEL, false, 30);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Paleta.conAlfa(p.fondo, 0xB3), Paleta.conAlfa(p.fondo, 0xD9)});
        g.setCornerRadius(dp(30));
        g.setStroke(Math.max(1, dp(1)), 0x38FFFFFF);
        return g;
    }

    /** La barra de abajo para escribirle o hablarle. */
    Drawable barra() {
        if (e.neon) return new MarcoHud(p, d, MarcoHud.BARRA, false, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, PanelCabina.BARRA, false);
        if (e.bento) return new VidrioBento(p, d, VidrioBento.BARRA, false, 28);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Paleta.conAlfa(p.fondo, 0xE6));
        g.setCornerRadius(dp(28));
        g.setStroke(Math.max(1, dp(1)), 0x40FFFFFF);
        return g;
    }

    /** El botón del menú que está escogido. */
    Drawable escogido() {
        if (e.neon) return new MarcoHud(p, d, MarcoHud.ESCOGIDO, false, e.inclina);
        if (e.cabina) return new PanelCabina(p, d, PanelCabina.ESCOGIDO, false);
        if (e.bento) return new VidrioBento(p, d, VidrioBento.ESCOGIDO, true, 24);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Paleta.conAlfa(p.texto, 0xF2));
        g.setCornerRadius(dp(24));
        return g;
    }

    /** Color del ícono y del nombre del botón escogido del menú. */
    int colorEscogido() { return e.neon || e.cabina || e.bento ? p.brillo : p.fondo; }

    /** La etiqueta de cada sección en la cabina (en los otros estilos no lleva fondo). */
    Drawable etiqueta() { return e.cabina ? new PanelCabina(p, d, PanelCabina.ETIQUETA, false) : null; }

    /** Con el efecto de toque (onda) encima. */
    Drawable tocable(Drawable fondo) {
        return new RippleDrawable(ColorStateList.valueOf(Paleta.conAlfa(p.brillo, 0x40)), fondo, null);
    }

    /** Vidrio: blanco casi transparente con un brillo arriba a la izquierda y un borde fino. «Resaltado» se tiñe del acento. */
    GradientDrawable vidrio(int radio, boolean resaltado) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                resaltado ? new int[]{Paleta.conAlfa(p.acento, 0x3A), 0x14FFFFFF} : new int[]{0x2BFFFFFF, 0x0FFFFFFF});
        g.setCornerRadius(dp(radio));
        g.setStroke(Math.max(1, dp(1)), resaltado ? Paleta.conAlfa(p.brillo, 0x99) : 0x38FFFFFF);
        return g;
    }

    /** Fondo de nubes de color (gradient mesh) del estilo Vidrio; no se mueve al bajar. En Bento de vidrio, las luces de las esquinas. */
    Drawable nubes() {
        if (e.bento) return luces();
        float[][] n = {{0.05f, 0.05f, 280}, {1f, 0.28f, 300}, {0.15f, 0.62f, 320}, {0.9f, 0.86f, 280}, {0.45f, 1.02f, 300}};
        int[] colores = {Paleta.conAlfa(p.nube1, 0x6E), Paleta.conAlfa(p.nube2, 0x88), Paleta.conAlfa(p.nube3, 0xA0), Paleta.conAlfa(p.nube1, 0x48), Paleta.conAlfa(p.nube2, 0x60)};
        Drawable[] capas = new Drawable[n.length + 1];
        capas[0] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{p.fondo, p.fondo2});
        for (int i = 0; i < n.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            g.setColors(new int[]{colores[i], Paleta.conAlfa(colores[i], 0)});
            g.setGradientCenter(n[i][0], n[i][1]);
            g.setGradientRadius(dp(n[i][2]));
            capas[i + 1] = g;
        }
        return new LayerDrawable(capas);
    }

    /** Bento de vidrio: el fondo oscuro con luces de color suaves en las esquinas, como el fondo de las otras apps de Meraki. */
    private Drawable luces() {
        float[][] n = {{0.96f, 0.03f, 300}, {0f, 0.4f, 330}, {1f, 0.74f, 300}, {0.1f, 1f, 340}};
        int[] colores = {Paleta.conAlfa(p.nube1, 0x5E), Paleta.conAlfa(p.nube2, 0x4C), Paleta.conAlfa(p.nube3, 0x52), Paleta.conAlfa(p.nube1, 0x36)};
        Drawable[] capas = new Drawable[n.length + 1];
        capas[0] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{p.fondo, p.fondo2});
        for (int i = 0; i < n.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            g.setColors(new int[]{colores[i], Paleta.conAlfa(colores[i], 0)});
            g.setGradientCenter(n[i][0], n[i][1]);
            g.setGradientRadius(dp(n[i][2]));
            capas[i + 1] = g;
        }
        return new LayerDrawable(capas);
    }
}
