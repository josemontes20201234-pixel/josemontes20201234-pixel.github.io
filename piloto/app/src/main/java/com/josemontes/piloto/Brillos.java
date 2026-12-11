package com.josemontes.piloto;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** El fondo del «Bento de vidrio»: casi negro con resplandores dorados y vino que se ven a través de las tarjetas. Se queda quieto. */
final class Brillos extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Brillos(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawColor(0xFF0E0C0A);
        if (w <= 0 || h <= 0) return;
        brillo(c, w, h, 0.92f, 0.04f, 0.55f, 0.30f, 0x6BD9B55C); // dorado, arriba a la derecha
        brillo(c, w, h, 0.00f, 0.34f, 0.62f, 0.34f, 0x9E8C2650); // vino, a la izquierda
        brillo(c, w, h, 1.00f, 0.66f, 0.55f, 0.30f, 0x4DD6AA50); // dorado, abajo a la derecha
        brillo(c, w, h, 0.12f, 1.00f, 0.70f, 0.36f, 0x758C2650); // vino, abajo
    }

    /** Un resplandor ovalado: centro (fx, fy) y radios (rx, ry) en fracciones del ancho y del alto. */
    private void brillo(Canvas c, int w, int h, float fx, float fy, float rx, float ry, int color) {
        float cx = fx * w, cy = fy * h, ax = rx * w, ay = ry * h;
        p.setShader(new RadialGradient(cx, cy, ax, new int[]{color, color & 0x00FFFFFF}, new float[]{0f, 0.72f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, ay / ax, cx, cy);
        c.drawCircle(cx, cy, ax, p);
        c.restore();
    }
}
