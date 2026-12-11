package com.josemontes.mateo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * La entrada del HUD y del holograma: «INICIANDO ZEUS» se escribe letra por letra mientras se llena la barra,
 * y luego la pantalla se desvanece. Dura poco más de un segundo y se salta con un toque.
 * Los mensajes no dicen «OK»: solo cuentan lo que va haciendo (sin inventar que algo ya funciona).
 */
final class Arranque extends FrameLayout {
    private static final String TITULO = "INICIANDO ZEUS";
    private static final String[] PASOS = {"CARGANDO NÚCLEO…", "CALIBRANDO VOZ…", "CONECTANDO CON LA CAJA…"};

    private final TextView titulo, paso;
    private final View lleno;
    private final Runnable alTerminar;
    private ValueAnimator animacion;
    private boolean terminado;

    Arranque(Context c, Paleta p, Typeface letraTitulo, Typeface letraSemi, Runnable alTerminar) {
        super(c);
        this.alTerminar = alTerminar;
        float d = c.getResources().getDisplayMetrics().density;
        setBackgroundColor(p.fondo);
        setClickable(true);
        setContentDescription("Iniciando Zeus. Tocá para saltar.");
        setOnClickListener(v -> terminar());

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout rayo = new FrameLayout(c);
        GradientDrawable halo = new GradientDrawable();
        halo.setShape(GradientDrawable.OVAL);
        halo.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        halo.setColors(new int[]{Paleta.conAlfa(p.acento, 0x70), Paleta.conAlfa(p.acento, 0)});
        halo.setGradientRadius(60 * d);
        View brillo = new View(c);
        brillo.setBackground(halo);
        rayo.addView(brillo, new FrameLayout.LayoutParams((int) (120 * d), (int) (120 * d), Gravity.CENTER));
        ImageView icono = new ImageView(c);
        icono.setImageResource(R.drawable.ic_noti);
        icono.setImageTintList(ColorStateList.valueOf(p.brillo));
        rayo.addView(icono, new FrameLayout.LayoutParams((int) (64 * d), (int) (64 * d), Gravity.CENTER));
        col.addView(rayo, new LinearLayout.LayoutParams((int) (120 * d), (int) (120 * d)));

        titulo = new TextView(c);
        titulo.setTypeface(letraTitulo);
        titulo.setTextSize(24);
        titulo.setTextColor(p.brillo);
        titulo.setLetterSpacing(0.16f);
        titulo.setShadowLayer(12 * d, 0, 0, Paleta.conAlfa(p.acento, 0xDD));
        titulo.setSingleLine(true);
        titulo.setText(" ");
        LinearLayout.LayoutParams lpT = new LinearLayout.LayoutParams(-2, -2);
        lpT.topMargin = (int) (8 * d);
        col.addView(titulo, lpT);

        FrameLayout pista = new FrameLayout(c);
        pista.setBackgroundColor(Paleta.conAlfa(p.texto, 0x22));
        lleno = new View(c);
        lleno.setBackgroundColor(p.acento);
        lleno.setPivotX(0);
        lleno.setScaleX(0f);
        pista.addView(lleno, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams lpP = new LinearLayout.LayoutParams((int) (220 * d), Math.max(2, (int) (3 * d)));
        lpP.topMargin = (int) (18 * d);
        col.addView(pista, lpP);

        paso = new TextView(c);
        paso.setTypeface(letraSemi);
        paso.setTextSize(11);
        paso.setLetterSpacing(0.2f);
        paso.setTextColor(p.tenue());
        paso.setText(PASOS[0]);
        LinearLayout.LayoutParams lpS = new LinearLayout.LayoutParams(-2, -2);
        lpS.topMargin = (int) (12 * d);
        col.addView(paso, lpS);

        addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    void empezar() {
        animacion = ValueAnimator.ofFloat(0f, 1f);
        animacion.setDuration(1150);
        animacion.setInterpolator(new LinearInterpolator());
        animacion.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            lleno.setScaleX(f);
            int letras = Math.min(TITULO.length(), (int) Math.ceil(f * 1.5f * TITULO.length()));
            titulo.setText(letras == 0 ? " " : TITULO.substring(0, letras));
            paso.setText(PASOS[f < 0.34f ? 0 : f < 0.68f ? 1 : 2]);
        });
        animacion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { terminar(); }
        });
        animacion.start();
    }

    private void terminar() {
        if (terminado) return;
        terminado = true;
        if (animacion != null) animacion.cancel();
        titulo.setText(TITULO);
        lleno.setScaleX(1f);
        animate().alpha(0f).setDuration(260).withEndAction(() -> {
            ViewGroup padre = (ViewGroup) getParent();
            if (padre != null) padre.removeView(this);
            if (alTerminar != null) alTerminar.run();
        }).start();
    }
}
