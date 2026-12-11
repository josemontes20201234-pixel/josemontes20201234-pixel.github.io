package com.josemontes.mateo;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Marco del HUD holográfico: vidrio oscuro, borde de neón con su resplandor y esquinas de mira.
 * En el Holograma 3D el vidrio es más transparente y lleva líneas finas, como de proyección.
 * El resplandor se dibuja con trazos anchos y transparentes (sin desenfoque: no cuesta batería).
 */
final class MarcoHud extends Drawable {
    static final int TARJETA = 0, FILA = 1, BOTON = 2, BOTON_LLENO = 3, RIEL = 4, BARRA = 5, ESCOGIDO = 6;

    private final Paleta p;
    private final float d;
    private final int tipo;
    private final boolean resaltado, holo;
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG),
            lineas = new Paint(), aura = new Paint(Paint.ANTI_ALIAS_FLAG), borde = new Paint(Paint.ANTI_ALIAS_FLAG),
            mira = new Paint(Paint.ANTI_ALIAS_FLAG), barra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final int alfaBorde;
    private int alfa = 255;

    MarcoHud(Paleta p, float d, int tipo, boolean resaltado, boolean holo) {
        this.p = p; this.d = d; this.tipo = tipo; this.resaltado = resaltado; this.holo = holo;
        boolean fuerte = resaltado || tipo == ESCOGIDO || tipo == BOTON_LLENO;
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(Math.max(1f, d));
        borde.setColor(fuerte ? p.brillo : p.acento);
        alfaBorde = tipo == BOTON_LLENO ? 0xFF : fuerte ? 0xD9 : 0x8C;
        aura.setStyle(Paint.Style.STROKE);
        aura.setColor(p.acento);
        mira.setStyle(Paint.Style.STROKE);
        mira.setStrokeCap(Paint.Cap.SQUARE);
        mira.setStrokeWidth(2f * d);
        barra.setColor(p.brillo);
        if (holo && tipo != BOTON_LLENO) lineas.setShader(new BitmapShader(rayas(p, d), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    /** Una línea fina cada 3 dp: el «grano» del holograma. */
    private static Bitmap rayas(Paleta p, float d) {
        Bitmap b = Bitmap.createBitmap(1, Math.max(3, Math.round(3 * d)), Bitmap.Config.ARGB_8888);
        b.setPixel(0, 0, Paleta.conAlfa(p.brillo, 0x18));
        return b;
    }

    /** Espacio entre el borde de la vista y el marco, para que el resplandor y las esquinas quepan. */
    private float margen() {
        return (tipo == TARJETA || tipo == RIEL || tipo == BARRA ? 3f : 2f) * d;
    }

    private float radio() {
        switch (tipo) {
            case RIEL: return 12 * d;
            case BARRA: return 10 * d;
            case TARJETA: return 7 * d;
            default: return 5 * d;
        }
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float m = margen();
        r.set(b.left + m, b.top + m, b.right - m, b.bottom - m);
        if (r.width() <= 0 || r.height() <= 0) return;
        if (tipo == BOTON_LLENO) {
            relleno.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, p.brillo, p.acento, Shader.TileMode.CLAMP));
        } else if (tipo == ESCOGIDO) {
            relleno.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, Paleta.conAlfa(p.acento, 0x47), Paleta.conAlfa(p.acento, 0x1A), Shader.TileMode.CLAMP));
        } else {
            boolean solido = tipo == RIEL || tipo == BARRA;
            int a1 = solido ? 0xE6 : holo ? 0x8C : 0xCC, a2 = solido ? 0xEE : holo ? 0x6B : 0xB3;
            relleno.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, Paleta.conAlfa(p.superficie, a1), Paleta.conAlfa(p.fondo2, a2), Shader.TileMode.CLAMP));
        }
        if (resaltado) luz.setShader(new RadialGradient(r.centerX(), r.centerY(), Math.max(1f, Math.max(r.width(), r.height()) * 0.62f),
                Paleta.conAlfa(p.acento, 0x3D), Paleta.conAlfa(p.acento, 0), Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        if (r.width() <= 0 || r.height() <= 0) return;
        float rad = radio(), m = margen();
        relleno.setAlpha(alfa);
        c.drawRoundRect(r, rad, rad, relleno);
        if (resaltado) { luz.setAlpha(alfa); c.drawRoundRect(r, rad, rad, luz); }
        if (lineas.getShader() != null) { lineas.setAlpha(alfa); c.drawRoundRect(r, rad, rad, lineas); }
        // resplandor: dos trazos anchos y transparentes por debajo del borde
        int fuerza = tipo == BOTON_LLENO ? 0x38 : resaltado ? 0x30 : 0x1E;
        aura.setStrokeWidth(m * 2f);
        aura.setAlpha(fuerza * alfa / 255);
        c.drawRoundRect(r, rad, rad, aura);
        aura.setStrokeWidth(m * 1.1f);
        aura.setAlpha(Math.min(255, fuerza * 2) * alfa / 255);
        c.drawRoundRect(r, rad, rad, aura);
        borde.setAlpha(alfaBorde * alfa / 255);
        c.drawRoundRect(r, rad, rad, borde);
        if (tipo == FILA || tipo == ESCOGIDO) { // una barrita de luz a la izquierda
            barra.setAlpha(0xE6 * alfa / 255);
            c.drawRect(r.left + d, r.top + rad, r.left + 3.5f * d, r.bottom - rad, barra);
        }
        if (tipo == TARJETA || tipo == RIEL || tipo == BARRA) esquinas(c, m);
    }

    /** Las esquinas de mira: arriba a la izquierda y abajo a la derecha, brillantes; las otras dos, cortas y tenues. */
    private void esquinas(Canvas c, float m) {
        float o = m * 0.55f;
        float largo = Math.min((tipo == TARJETA ? 14 : 11) * d, Math.min(r.width(), r.height()) * 0.28f), corto = largo * 0.55f;
        float x0 = r.left - o, y0 = r.top - o, x1 = r.right + o, y1 = r.bottom + o;
        mira.setColor(p.brillo);
        mira.setAlpha(0xF2 * alfa / 255);
        c.drawLine(x0, y0, x0 + largo, y0, mira);
        c.drawLine(x0, y0, x0, y0 + largo, mira);
        c.drawLine(x1, y1, x1 - largo, y1, mira);
        c.drawLine(x1, y1, x1, y1 - largo, mira);
        mira.setColor(p.acento);
        mira.setAlpha(0x8C * alfa / 255);
        c.drawLine(x1, y0, x1 - corto, y0, mira);
        c.drawLine(x1, y0, x1, y0 + corto, mira);
        c.drawLine(x0, y1, x0 + corto, y1, mira);
        c.drawLine(x0, y1, x0, y1 - corto, mira);
    }

    @Override public void setAlpha(int a) { alfa = a; invalidateSelf(); }

    @Override public int getAlpha() { return alfa; }

    @Override
    public void setColorFilter(ColorFilter f) {
        for (Paint x : new Paint[]{relleno, luz, lineas, aura, borde, mira, barra}) x.setColorFilter(f);
        invalidateSelf();
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
