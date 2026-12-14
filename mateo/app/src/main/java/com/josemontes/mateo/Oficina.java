package com.josemontes.mateo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * La oficina de Zeus vista desde arriba, por departamentos (salas): cada ayudante en su escritorio y Zeus caminando
 * entre los que te esperan. Verde y tecleando = trabajando; naranja con «?» = te espera; gris con ✓ = listo;
 * silla vacía = no hay nada. Los estados salen de Logica (lo que Zeus ya tiene guardado); aquí solo se dibujan.
 */
final class Oficina extends View {
    interface AlTocar { void escritorio(String nombre); } // null = el escritorio de Zeus

    /** Un departamento: su nombre y sus escritorios {nombre, estado, detalle}. */
    static final class Sala {
        final String nombre;
        final String[][] escritorios;
        Sala(String nombre, String[][] escritorios) { this.nombre = nombre; this.escritorios = escritorios; }
    }

    private static final int MADERA = 0xFFB98E62, MADERA_CLARA = 0xFFCBA57C, PELO = 0xFF3A2A1E, PIEL = 0xFFE8B48A, SILLA = 0xFF4A4A55,
            AMBAR = 0xFFFFB020, GRIS = 0xFF8C8C8C, PANTALLA = 0xFF26262B,
            VERDE = 0xFF2BB673, VERDE_BRILLO = 0xFF9FE1CB; // verde fijo: con cualquier paleta, trabajar se ve distinto de esperar
    private final Paleta p;
    private final boolean animar;
    private final float d, sp;
    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint letra = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Rect visible = new Rect();
    private final Path camino = new Path();
    private List<Sala> salas = new ArrayList<>();
    private String zeusDetalle = "";
    private final List<RectF> zonas = new ArrayList<>();
    private final List<String> zonaNombre = new ArrayList<>();
    private AlTocar alTocar;
    private boolean corriendo = true;
    private final long inicio = System.currentTimeMillis();
    private float fijo = -1;
    private final Typeface negrita, normal;

    Oficina(Context c, Paleta p, boolean animar, Typeface negrita) {
        super(c);
        this.p = p;
        this.animar = animar;
        this.d = c.getResources().getDisplayMetrics().density;
        this.sp = c.getResources().getDisplayMetrics().scaledDensity;
        this.negrita = negrita != null ? negrita : Typeface.create("sans-serif-medium", Typeface.NORMAL);
        this.normal = Typeface.create("sans-serif", Typeface.NORMAL);
        letra.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        setContentDescription("Oficina de Zeus");
    }

    void alTocar(AlTocar a) { alTocar = a; }

    /** Los departamentos y la línea de Zeus (lo que lleva gastado). */
    void poner(List<Sala> s, String zeus) {
        List<Sala> nuevas = s == null ? new ArrayList<>() : s;
        boolean cambia = salas.size() != nuevas.size() || filas(nuevas) != filas(salas);
        salas = nuevas;
        zeusDetalle = zeus == null ? "" : zeus;
        StringBuilder sb = new StringBuilder("Oficina de Zeus. ");
        for (Sala x : salas) {
            sb.append("Departamento de ").append(x.nombre).append(". ");
            for (String[] e : x.escritorios) sb.append(e[0]).append(": ").append(e[2]).append(". ");
        }
        setContentDescription(sb.toString());
        if (cambia) requestLayout();
        invalidate();
    }

    /** Para las fotos de prueba: dibuja siempre el mismo instante (segundos desde que abrió). */
    void fijarTiempo(float segundos) { fijo = segundos; invalidate(); }

    void pausar() { corriendo = false; }

    void seguir() { corriendo = true; invalidate(); }

    // ---------- medidas: arriba el escritorio de Zeus; abajo cada sala con su letrero y sus escritorios en dos columnas
    private static final float FILA_ZEUS = 124, FILA = 112, CABEZA = 40, BORDE = 10;

    private static int filas(List<Sala> s) {
        int n = 0;
        for (Sala x : s) n += (x.escritorios.length + 1) / 2;
        return n;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int ancho = MeasureSpec.getSize(w);
        int alto = (int) ((BORDE * 2 + FILA_ZEUS + salas.size() * CABEZA + filas(salas) * FILA + 6) * d);
        setMeasuredDimension(ancho, alto);
    }

    private float colX(int col) { float a = getWidth() - 2 * BORDE * d; return BORDE * d + a * (col == 0 ? 0.25f : 0.75f); }

    @Override
    protected void onDraw(Canvas c) {
        float t = fijo >= 0 ? fijo : (System.currentTimeMillis() - inicio) / 1000f;
        if (!animar && fijo < 0) t = 0.6f;
        int w = getWidth(), h = getHeight();
        // el piso: baldosas oscuras con líneas finas
        r.set(0, 0, w, h);
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(p.superficie);
        c.drawRoundRect(r, 18 * d, 18 * d, pincel);
        pincel.setColor(Paleta.conAlfa(p.borde, 0x99));
        pincel.setStrokeWidth(Math.max(1, d));
        float baldosa = 44 * d;
        for (float x = baldosa; x < w; x += baldosa) c.drawLine(x, 4 * d, x, h - 4 * d, pincel);
        for (float y = baldosa; y < h; y += baldosa) c.drawLine(4 * d, y, w - 4 * d, y, pincel);
        // el pasillo del centro, por donde camina Zeus
        pincel.setColor(Paleta.conAlfa(p.medio, 0x33));
        r.set(w / 2f - 14 * d, (BORDE + FILA_ZEUS - 14) * d, w / 2f + 14 * d, h - 8 * d);
        c.drawRoundRect(r, 10 * d, 10 * d, pincel);
        planta(c, 24 * d, 24 * d);
        planta(c, w - 24 * d, 24 * d);

        zonas.clear();
        zonaNombre.clear();
        // el escritorio de Zeus, arriba al centro (vacío: Zeus anda caminando)
        float zx = w / 2f, zy = (BORDE + 30) * d;
        escritorio(c, zx, zy, 1.15f, Logica.LIBRE, t, true);
        etiqueta(c, zx, zy + 58 * d, "Zeus", zeusDetalle, p.brillo);
        zona(new RectF(zx - 70 * d, zy - 22 * d, zx + 70 * d, zy + 92 * d), null);

        List<float[]> esperan = new ArrayList<>(), trabajan = new ArrayList<>();
        float y0 = (BORDE + FILA_ZEUS) * d;
        float mitad = (getWidth() - 2 * BORDE * d) / 4f;
        for (Sala s : salas) {
            letrero(c, y0, s);
            y0 += CABEZA * d;
            for (int i = 0; i < s.escritorios.length; i++) {
                String[] e = s.escritorios[i];
                float x = colX(i % 2), y = y0 + (i / 2) * FILA * d + 24 * d;
                escritorio(c, x, y, 1f, e[1], t + (x + y) * 0.003f, false);
                etiqueta(c, x, y + 46 * d, e[0], e[2], color(e[1]));
                zona(new RectF(x - mitad, y - 22 * d, x + mitad, y + 82 * d), e[0]);
                float[] lugar = {i % 2 == 0 ? x + 48 * d : x - 48 * d, y + 36 * d};
                if (Logica.ESPERA.equals(e[1])) esperan.add(lugar);
                else if (Logica.TRABAJA.equals(e[1])) trabajan.add(lugar);
            }
            y0 += ((s.escritorios.length + 1) / 2) * FILA * d;
        }
        zeusCaminando(c, t, zx, zy + 30 * d, esperan.isEmpty() ? trabajan : esperan, h);

        if (animar && corriendo && isShown()) postInvalidateDelayed(getGlobalVisibleRect(visible) ? 40 : 500);
    }

    private void zona(RectF z, String nombre) { zonas.add(z); zonaNombre.add(nombre); }

    /** El letrero de cada departamento: una pared con su puerta en el pasillo, el nombre y cuántos te esperan. */
    private void letrero(Canvas c, float y, Sala s) {
        int w = getWidth();
        float medio = y + CABEZA * d / 2;
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(Paleta.conAlfa(p.medio, 0x99));
        float puerta = 20 * d, grosor = 3 * d;
        r.set(6 * d, medio - grosor / 2, w / 2f - puerta, medio + grosor / 2);
        c.drawRoundRect(r, grosor, grosor, pincel);
        r.set(w / 2f + puerta, medio - grosor / 2, w - 6 * d, medio + grosor / 2);
        c.drawRoundRect(r, grosor, grosor, pincel);
        int espera = 0;
        for (String[] e : s.escritorios) if (Logica.ESPERA.equals(e[1])) espera++;
        letra.setTypeface(negrita);
        letra.setTextSize(11 * sp);
        String nombre = s.nombre.toUpperCase(java.util.Locale.ROOT);
        float an = letra.measureText(nombre) + 20 * d;
        float x = 16 * d + an / 2;
        pincel.setColor(p.fondo2);
        r.set(x - an / 2, medio - 11 * d, x + an / 2, medio + 11 * d);
        c.drawRoundRect(r, 11 * d, 11 * d, pincel);
        pincel.setStyle(Paint.Style.STROKE);
        pincel.setStrokeWidth(Math.max(1, d));
        pincel.setColor(p.acento);
        c.drawRoundRect(r, 11 * d, 11 * d, pincel);
        pincel.setStyle(Paint.Style.FILL);
        letra.setColor(p.brillo);
        c.drawText(nombre, x, medio + 4 * d, letra);
        if (espera > 0) {
            letra.setTypeface(normal);
            letra.setTextSize(10 * sp);
            String txt = espera == 1 ? "1 te espera" : espera + " te esperan";
            float an2 = letra.measureText(txt) + 16 * d, x2 = w - 16 * d - an2 / 2;
            pincel.setColor(p.fondo2);
            r.set(x2 - an2 / 2, medio - 10 * d, x2 + an2 / 2, medio + 10 * d);
            c.drawRoundRect(r, 10 * d, 10 * d, pincel);
            letra.setColor(AMBAR);
            c.drawText(txt, x2, medio + 3.5f * d, letra);
        }
    }

    private int color(String estado) {
        return Logica.TRABAJA.equals(estado) ? VERDE : Logica.ESPERA.equals(estado) ? AMBAR : Logica.LISTO.equals(estado) ? GRIS : Paleta.conAlfa(p.texto, 0x88);
    }

    private void planta(Canvas c, float x, float y) {
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(0xFF4F7F1C);
        c.drawCircle(x, y, 13 * d, pincel);
        pincel.setColor(0xFF7FB23A);
        c.drawCircle(x - 4 * d, y - 4 * d, 6 * d, pincel);
    }

    /** Un escritorio con su pantalla y, si hay alguien, la personita vista desde arriba. */
    private void escritorio(Canvas c, float x, float y, float tam, String estado, float t, boolean deZeus) {
        float mw = 50 * d * tam, mh = 17 * d;
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(0x40000000);
        r.set(x - mw + 3 * d, y - mh + 4 * d, x + mw + 3 * d, y + mh + 4 * d);
        c.drawRoundRect(r, 5 * d, 5 * d, pincel);
        pincel.setColor(MADERA);
        r.set(x - mw, y - mh, x + mw, y + mh);
        c.drawRoundRect(r, 5 * d, 5 * d, pincel);
        pincel.setColor(MADERA_CLARA);
        r.set(x - mw, y - mh, x + mw, y - mh + 4 * d);
        c.drawRoundRect(r, 3 * d, 3 * d, pincel);
        boolean trabaja = Logica.TRABAJA.equals(estado);
        float brillo = trabaja ? 0.5f + 0.5f * (float) Math.sin(t * 3.9f) : 0f;
        pincel.setColor(trabaja ? mezclar(VERDE, VERDE_BRILLO, brillo) : PANTALLA);
        r.set(x - 21 * d * tam, y - mh + 3 * d, x + 21 * d * tam, y - mh + 9 * d);
        c.drawRoundRect(r, 2 * d, 2 * d, pincel);
        if (trabaja) {
            pincel.setColor(Paleta.conAlfa(VERDE, (int) (0x30 + 0x30 * brillo)));
            r.set(x - 26 * d, y - mh + 8 * d, x + 26 * d, y + 3 * d);
            c.drawRoundRect(r, 6 * d, 6 * d, pincel);
        }
        pincel.setColor(0xFF3B3B42);
        r.set(x - 14 * d, y + 2 * d, x + 14 * d, y + 8 * d);
        c.drawRoundRect(r, 2 * d, 2 * d, pincel);

        float py = y + mh + 13 * d;
        if (Logica.LIBRE.equals(estado) || deZeus) { // silla vacía
            pincel.setColor(SILLA);
            r.set(x - 14 * d, py - 9 * d, x + 14 * d, py + 11 * d);
            c.drawRoundRect(r, 7 * d, 7 * d, pincel);
            pincel.setColor(0xFF5C5C68);
            r.set(x - 15 * d, py + 8 * d, x + 15 * d, py + 14 * d);
            c.drawRoundRect(r, 3 * d, 3 * d, pincel);
            return;
        }
        float tecleo = trabaja ? (float) Math.abs(Math.sin(t * 9f)) * 3 * d : 0;
        float tecleo2 = trabaja ? (float) Math.abs(Math.cos(t * 9f)) * 3 * d : 0;
        pincel.setColor(PIEL);
        r.set(x - 17 * d, py - 15 * d - tecleo, x - 9 * d, py - 2 * d);
        c.drawRoundRect(r, 4 * d, 4 * d, pincel);
        r.set(x + 9 * d, py - 15 * d - tecleo2, x + 17 * d, py - 2 * d);
        c.drawRoundRect(r, 4 * d, 4 * d, pincel);
        pincel.setColor(color(estado));
        r.set(x - 20 * d, py - 9 * d, x + 20 * d, py + 11 * d);
        c.drawOval(r, pincel);
        pincel.setColor(PELO);
        c.drawCircle(x, py - 1 * d, 9 * d, pincel);
        if (Logica.ESPERA.equals(estado) || Logica.LISTO.equals(estado)) {
            boolean espera = Logica.ESPERA.equals(estado);
            float bx = x + 26 * d, by = py - 18 * d + (espera ? (float) Math.sin(t * 3.1f) * 3 * d : 0);
            pincel.setColor(0xFFFFFFFF);
            c.drawCircle(bx, by, 10 * d, pincel);
            pincel.setStyle(Paint.Style.STROKE);
            pincel.setStrokeWidth(1.5f * d);
            pincel.setColor(espera ? AMBAR : 0xFF639922);
            c.drawCircle(bx, by, 10 * d, pincel);
            if (espera) {
                pincel.setStyle(Paint.Style.FILL);
                letra.setTypeface(negrita);
                letra.setTextSize(13 * sp);
                letra.setColor(0xFF633806);
                c.drawText("?", bx, by + 4.5f * d, letra);
            } else {
                pincel.setStrokeWidth(2 * d);
                pincel.setStrokeCap(Paint.Cap.ROUND);
                pincel.setColor(0xFF3B6D11);
                camino.reset();
                camino.moveTo(bx - 5 * d, by);
                camino.lineTo(bx - 1 * d, by + 4 * d);
                camino.lineTo(bx + 5 * d, by - 4 * d);
                c.drawPath(camino, pincel);
            }
            pincel.setStyle(Paint.Style.FILL);
        }
    }

    /** La etiqueta de cada escritorio: el nombre y lo que está pasando, encogido o cortado si no cabe. */
    private void etiqueta(Canvas c, float x, float y, String nombre, String detalle, int punto) {
        float ancho = Math.min((getWidth() - 2 * BORDE * d) / 2f - 8 * d, 170 * d);
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(Paleta.conAlfa(p.fondo2, 0xE6));
        r.set(x - ancho / 2, y, x + ancho / 2, y + 34 * d);
        c.drawRoundRect(r, 10 * d, 10 * d, pincel);
        pincel.setStyle(Paint.Style.STROKE);
        pincel.setStrokeWidth(Math.max(1, d));
        pincel.setColor(Paleta.conAlfa(punto, 0x88));
        c.drawRoundRect(r, 10 * d, 10 * d, pincel);
        pincel.setStyle(Paint.Style.FILL);
        float util = ancho - 12 * d;
        letra.setTypeface(negrita);
        letra.setColor(punto);
        letra.setTextSize(11 * sp);
        c.drawText(TextUtils.ellipsize(nombre, letra, util, TextUtils.TruncateAt.END).toString(), x, y + 14 * d, letra);
        letra.setTypeface(normal);
        letra.setColor(p.texto);
        float tam = 10 * sp;
        letra.setTextSize(tam);
        while (letra.measureText(detalle) > util && tam > 8 * sp) { tam -= 0.5f * sp; letra.setTextSize(tam); }
        c.drawText(TextUtils.ellipsize(detalle, letra, util, TextUtils.TruncateAt.END).toString(), x, y + 28 * d, letra);
    }

    /** Zeus visita los escritorios que te esperan (si no hay, los que trabajan; hasta 8 por vuelta) y vuelve a su silla. */
    private void zeusCaminando(Canvas c, float t, float casaX, float casaY, List<float[]> visitar, int alto) {
        List<float[]> puntos = new ArrayList<>();
        float pasillo = getWidth() / 2f;
        puntos.add(new float[]{casaX, casaY, 1.2f});
        for (int i = 0; i < Math.min(8, visitar.size()); i++) {
            float[] v = visitar.get(i);
            puntos.add(new float[]{pasillo, v[1], 0});
            puntos.add(new float[]{v[0], v[1], 1.4f}); // se queda un rato con cada uno
            puntos.add(new float[]{pasillo, v[1], 0});
        }
        if (visitar.isEmpty()) puntos.add(new float[]{pasillo, alto - 40 * d, 0.8f});
        puntos.add(new float[]{pasillo, casaY, 0});
        float vel = 90 * d, total = 0;
        float[] tramos = new float[puntos.size()];
        for (int i = 0; i < puntos.size(); i++) {
            float[] a = puntos.get(i), b = puntos.get((i + 1) % puntos.size());
            tramos[i] = a[2] + (float) Math.hypot(b[0] - a[0], b[1] - a[1]) / vel;
            total += tramos[i];
        }
        float x = casaX, y = casaY, resto = total <= 0 ? 0 : t % total;
        boolean camina = false;
        for (int i = 0; i < puntos.size(); i++) {
            float[] a = puntos.get(i), b = puntos.get((i + 1) % puntos.size());
            if (resto > tramos[i]) { resto -= tramos[i]; continue; }
            if (resto <= a[2]) { x = a[0]; y = a[1]; }
            else {
                float largo = tramos[i] - a[2], f = largo <= 0 ? 1 : (resto - a[2]) / largo;
                x = a[0] + (b[0] - a[0]) * f;
                y = a[1] + (b[1] - a[1]) * f;
                camina = true;
            }
            break;
        }
        float paso = camina ? (float) Math.sin(t * 10f) * 1.5f * d : 0;
        pincel.setStyle(Paint.Style.FILL);
        pincel.setColor(Paleta.conAlfa(p.brillo, 0x40));
        c.drawCircle(x, y, 22 * d, pincel);
        pincel.setColor(p.brillo);
        r.set(x - 18 * d, y - 9 * d + paso, x + 18 * d, y + 9 * d - paso);
        c.drawOval(r, pincel);
        pincel.setColor(0xFF1E1E24);
        c.drawCircle(x, y - 1 * d, 8 * d, pincel);
        pincel.setColor(p.acento);
        camino.reset();
        camino.moveTo(x + 1.5f * d, y - 7 * d);
        camino.lineTo(x - 3 * d, y);
        camino.lineTo(x, y);
        camino.lineTo(x - 1.5f * d, y + 6 * d);
        camino.lineTo(x + 3.5f * d, y - 1.5f * d);
        camino.lineTo(x + 0.5f * d, y - 1.5f * d);
        camino.close();
        c.drawPath(camino, pincel);
    }

    private static int mezclar(int a, int b, float f) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * f) << 16) | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            for (int i = 0; i < zonas.size(); i++) {
                if (zonas.get(i).contains(e.getX(), e.getY())) {
                    if (alTocar != null) alTocar.escritorio(zonaNombre.get(i));
                    performClick();
                    return true;
                }
            }
        }
        return e.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}
