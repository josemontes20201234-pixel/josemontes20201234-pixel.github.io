package com.josemontes.piloto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * Meraki Piloto: venta de práctica con recibo PDF (no toca la caja ni el inventario) y el acceso a la caja compartida.
 * Dos estilos, en «Estilo de la app»: «Bento de vidrio» (tarjetas de vidrio de distintos tamaños) y «Clásico» (como la primera versión).
 */
public class Main extends Activity {
    static final String CAJA = "https://meraki-caja-montes.khakichicory5.chatgpt.site/";
    // los colores de la primera versión
    static final int NEGRO = 0xFF121211, ORO = 0xFFE5C574, BLANCO = 0xFFF8F6EF, BORDE = 0xFF655437, TARJETA = 0xFF24221F;
    static final int CREMA_TENUE = 0xB8F8F6EF, ORO_TENUE = 0xB3E5C574, FONDO_BENTO = 0xFF0E0C0A;

    private final boolean[] escogidos = {true, true};
    private SharedPreferences prefs;
    private float d;
    private TextView totalTxt, estado;
    private Button guardar;
    private final View[] cuadros = new View[2];
    private final TextView[] marcas = new TextView[2];
    private final CheckBox[] casillas = new CheckBox[2];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("piloto", MODE_PRIVATE);
        pintar();
    }

    boolean bento() { return !"clasico".equals(prefs.getString("estilo", "bento")); }

    /** Arma la pantalla con el estilo escogido (se arma de nuevo al cambiarlo; lo escogido se mantiene). */
    void pintar() {
        totalTxt = null;
        estado = null;
        guardar = null;
        Arrays.fill(cuadros, null);
        Arrays.fill(marcas, null);
        Arrays.fill(casillas, null);
        int barra = bento() ? FONDO_BENTO : NEGRO;
        getWindow().setStatusBarColor(barra);
        getWindow().setNavigationBarColor(barra);
        setContentView(bento() ? armarBento() : armarClasico());
        actualizar();
    }

    // ---------- estilo «Clásico»: como la primera versión, una cosa debajo de la otra
    private View armarClasico() {
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(NEGRO);
        LinearLayout col = columna();
        col.setPadding(dp(22), dp(22), dp(22), dp(22));
        s.addView(col);
        texto(col, "MERAKI", 36, ORO, 0, 12).setTypeface(Typeface.SERIF);
        texto(col, "B A R B E R S H O P     /     PILOTO " + version(), 13, ORO, 0, 12);
        texto(col, "Venta de práctica", 23, BLANCO, 0, 12);
        texto(col, "Elegí los artículos. El recibo se guarda en Descargas sin modificar la caja ni el inventario.", 16, BLANCO, 0, 12);
        for (int i = 0; i < 2; i++) {
            final int k = i;
            CheckBox c = new CheckBox(this);
            c.setText(Recibo.casilla(i));
            c.setTextColor(BLANCO);
            c.setTextSize(17);
            c.setMinHeight(dp(60));
            c.setButtonTintList(ColorStateList.valueOf(ORO));
            c.setBackground(plano(TARJETA));
            c.setChecked(escogidos[i]);
            c.setOnClickListener(v -> { escogidos[k] = c.isChecked(); actualizar(); });
            casillas[i] = c;
            agregar(col, c, 0, 12);
        }
        guardar = boton(col, "", true);
        guardar.setOnClickListener(v -> guardarPdf());
        estado = texto(col, "", 15, ORO, 0, 12);
        texto(col, "Caja compartida", 21, BLANCO, 0, 12);
        texto(col, "Abre el sitio privado con internet. Allí los movimientos sí se registran.", 15, BLANCO, 0, 12);
        boton(col, "Ir a caja compartida", false).setOnClickListener(v -> abrirCaja());
        selectorEstilo(col);
        return s;
    }

    // ---------- estilo «Bento de vidrio»: la venta grande, los artículos en cuadritos y la caja a lo ancho
    private View armarBento() {
        FrameLayout raiz = new FrameLayout(this);
        raiz.addView(new Brillos(this), new FrameLayout.LayoutParams(-1, -1));
        ScrollView s = new ScrollView(this);
        LinearLayout col = columna();
        col.setPadding(dp(20), dp(26), dp(20), dp(28));
        s.addView(col);
        raiz.addView(s, new FrameLayout.LayoutParams(-1, -1));

        // la cabecera: el logo y la marca
        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.HORIZONTAL);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        logo.setClipToOutline(true);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cab.addView(logo, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout marca = columna();
        TextView m = texto(marca, "MERAKI", 28, ORO, 0, 0);
        m.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        m.setLetterSpacing(0.08f);
        texto(marca, "BARBERSHOP · PILOTO " + version(), 11, ORO_TENUE, 0, 0).setLetterSpacing(0.2f);
        LinearLayout.LayoutParams lpM = new LinearLayout.LayoutParams(0, -2, 1);
        lpM.leftMargin = dp(14);
        cab.addView(marca, lpM);
        col.addView(cab);

        // la venta: la tarjeta grande, con el total y el botón
        LinearLayout venta = tarjeta(true);
        etiqueta(venta, "VENTA DE PRÁCTICA", 0);
        totalTxt = texto(venta, "", 52, BLANCO, 2, 0);
        totalTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        totalTxt.setLetterSpacing(-0.01f);
        texto(venta, "Elegí los artículos. El recibo se guarda en Descargas sin tocar la caja ni el inventario.", 14, CREMA_TENUE, 2, 0);
        guardar = boton(venta, "", true);
        guardar.setOnClickListener(v -> guardarPdf());
        estado = texto(venta, "", 13, ORO, 10, 0);
        agregar(col, venta, 20, 0);

        // los dos artículos: cuadritos que se tocan para escogerlos o quitarlos
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i == 1) lp.leftMargin = dp(12);
            fila.addView(cuadro(i), lp);
        }
        agregar(col, fila, 12, 0);

        // la caja compartida, a lo ancho
        LinearLayout caja = tarjeta(false);
        etiqueta(caja, "CAJA COMPARTIDA", 0);
        texto(caja, "Abre el sitio privado con internet. Allí los movimientos sí se registran.", 14, CREMA_TENUE, 6, 0);
        boton(caja, "Ir a caja compartida", false).setOnClickListener(v -> abrirCaja());
        agregar(col, caja, 12, 0);

        selectorEstilo(col);
        return raiz;
    }

    /** Un artículo en su cuadrito: el ícono, la marca de escogido, el nombre y el precio. */
    private View cuadro(int i) {
        LinearLayout q = columna();
        q.setPadding(dp(16), dp(14), dp(16), dp(16));
        q.setMinimumHeight(dp(140));
        LinearLayout arriba = new LinearLayout(this);
        arriba.setOrientation(LinearLayout.HORIZONTAL);
        arriba.setGravity(Gravity.CENTER_VERTICAL);
        TextView icono = new TextView(this);
        icono.setText(i == 0 ? "✂️" : "🥤");
        icono.setTextSize(22);
        icono.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arriba.addView(icono, new LinearLayout.LayoutParams(0, -2, 1));
        TextView marca = new TextView(this);
        marca.setGravity(Gravity.CENTER);
        marca.setTextColor(NEGRO);
        marca.setTextSize(14);
        marca.setTypeface(Typeface.DEFAULT_BOLD);
        marca.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arriba.addView(marca, new LinearLayout.LayoutParams(dp(26), dp(26)));
        q.addView(arriba);
        q.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1)); // empuja el nombre y el precio hacia abajo
        TextView n = texto(q, Recibo.NOMBRES[i], 16, BLANCO, 16, 0);
        n.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView p = texto(q, Recibo.plata(Recibo.CENTAVOS[i]), 24, ORO, 2, 0);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        q.setClickable(true);
        q.setFocusable(true);
        q.setOnClickListener(v -> { escogidos[i] = !escogidos[i]; actualizar(); });
        cuadros[i] = q;
        marcas[i] = marca;
        return q;
    }

    /** El total, el botón y cómo se ve cada artículo (escogido o no), en los dos estilos. */
    private void actualizar() {
        int t = Recibo.total(escogidos);
        boolean hay = Recibo.algoEscogido(escogidos);
        if (totalTxt != null) totalTxt.setText(Recibo.plata(t));
        if (guardar != null) {
            guardar.setText(Recibo.boton(t));
            guardar.setEnabled(hay);
            guardar.setAlpha(hay ? 1f : 0.45f);
        }
        if (estado != null) avisar("");
        for (int i = 0; i < 2; i++) {
            if (cuadros[i] != null) {
                cuadros[i].setBackground(tocable(new Vidrio(d, 24, escogidos[i], false), 24));
                cuadros[i].setSelected(escogidos[i]);
                cuadros[i].setContentDescription(Recibo.descripcion(i, escogidos[i]));
                marcas[i].setText(escogidos[i] ? "✓" : "");
                marcas[i].setBackground(escogidos[i] ? circulo(ORO, 0) : circulo(0, 0x80FFF2D4));
            }
            if (casillas[i] != null && casillas[i].isChecked() != escogidos[i]) casillas[i].setChecked(escogidos[i]);
        }
    }

    private void selectorEstilo(LinearLayout col) {
        boolean b = bento();
        TextView t = texto(col, "ESTILO DE LA APP", 11, b ? ORO_TENUE : ORO, b ? 28 : 12, 0);
        t.setLetterSpacing(0.2f);
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        chip(fila, "Bento de vidrio", "bento", b);
        chip(fila, "Clásico", "clasico", !b);
        agregar(col, fila, 10, 0);
    }

    private void chip(LinearLayout fila, String nombre, String clave, boolean on) {
        TextView c = new TextView(this);
        c.setText(nombre);
        c.setTextSize(14);
        c.setTextColor(on ? NEGRO : BLANCO);
        c.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(99));
        if (on) g.setColor(ORO);
        else { g.setColor(0x14FFF6DE); g.setStroke(Math.max(1, dp(1)), 0x40FFF2D4); }
        c.setBackground(tocable(g, 99));
        c.setContentDescription("Estilo " + nombre + (on ? ", escogido" : ""));
        c.setOnClickListener(v -> {
            if (on) return;
            prefs.edit().putString("estilo", clave).apply();
            pintar();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        if (fila.getChildCount() > 0) lp.leftMargin = dp(8);
        fila.addView(c, lp);
    }

    // ---------- el recibo en PDF (igual que en la primera versión) y la caja compartida
    private void guardarPdf() {
        if (!Recibo.algoEscogido(escogidos)) return;
        ContentResolver cr = getContentResolver();
        PdfDocument pdf = new PdfDocument();
        Uri uri = null;
        String nombre = Recibo.archivo(System.currentTimeMillis());
        try {
            PdfDocument.Page pg = pdf.startPage(new PdfDocument.PageInfo.Builder(227, 315, 1).create());
            Canvas c = pg.getCanvas();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF000000);
            p.setTypeface(Typeface.SERIF);
            p.setTextSize(23);
            c.drawText("MERAKI", 16, 36, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(10);
            c.drawText("B A R B E R S H O P", 16, 54, p);
            c.drawLine(16, 68, 211, 68, p);
            c.drawText("RECIBO DE PRÁCTICA", 16, 91, p);
            c.drawText("Simulación en efectivo", 16, 112, p);
            String[] lineas = Recibo.lineas(escogidos), precios = Recibo.precios(escogidos);
            int y = 153;
            for (int i = 0; i < lineas.length; i++) {
                c.drawText(lineas[i], 16, y, p);
                c.drawText(precios[i], 174, y, p);
                y += 23;
            }
            c.drawLine(16, 204, 211, 204, p);
            p.setTextSize(15);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText("TOTAL USD", 16, 232, p);
            c.drawText(Recibo.plata(Recibo.total(escogidos)), 161, 232, p);
            p.setTextSize(10);
            c.drawText("Muestra · Sin validez fiscal", 16, 281, p);
            pdf.finishPage(pg);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            pdf.writeTo(bytes);
            byte[] datos = bytes.toByteArray();

            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, nombre);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("Descargas no respondió");
            try (OutputStream o = cr.openOutputStream(uri)) {
                if (o == null) throw new IOException("no se pudo escribir");
                o.write(datos);
            }
            byte[] leido = new byte[datos.length]; // se revisa que el archivo quedó igualito
            try (InputStream in = cr.openInputStream(uri)) {
                if (in == null) throw new IOException("no se pudo leer");
                new DataInputStream(in).readFully(leido);
            }
            if (!Arrays.equals(leido, datos)) throw new IOException("el archivo no quedó igual");
            v.clear();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (cr.update(uri, v, null, null) != 1) throw new IOException("no se pudo terminar");
            avisar("Guardado en Descargas · " + nombre);
            Uri listo = uri;
            new AlertDialog.Builder(this)
                    .setTitle("PDF guardado")
                    .setMessage(nombre)
                    .setPositiveButton("Abrir", (dl, w) -> abrir(new Intent(Intent.ACTION_VIEW).setDataAndType(listo, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)))
                    .setNeutralButton("Compartir", (dl, w) -> abrir(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("application/pdf")
                            .putExtra(Intent.EXTRA_STREAM, listo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartir PDF")))
                    .setNegativeButton("Cerrar", null)
                    .show();
        } catch (Exception e) {
            if (uri != null) { try { cr.delete(uri, null, null); } catch (Exception ignored) {} }
            avisar("No se pudo verificar el archivo · " + e.getClass().getSimpleName());
        } finally {
            pdf.close();
        }
    }

    /** El aviso debajo del botón; en el bento no ocupa lugar mientras no dice nada. */
    private void avisar(String t) {
        estado.setText(t);
        if (bento()) estado.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void abrirCaja() { abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(CAJA))); }

    private void abrir(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "No hay una aplicación disponible para abrirlo.", Toast.LENGTH_LONG).show(); }
    }

    // ---------- piezas
    private String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return ""; }
    }

    private int dp(float v) { return Math.round(v * d); }

    private LinearLayout columna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void agregar(LinearLayout padre, View v, int arribaDp, int abajoDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(arribaDp);
        lp.bottomMargin = dp(abajoDp);
        padre.addView(v, lp);
    }

    private TextView texto(LinearLayout padre, String t, int sp, int color, int arribaDp, int abajoDp) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.12f);
        agregar(padre, v, arribaDp, abajoDp);
        return v;
    }

    private void etiqueta(LinearLayout padre, String t, int arribaDp) {
        TextView v = texto(padre, t, 11, ORO, arribaDp, 0);
        v.setLetterSpacing(0.2f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
    }

    /** Tarjeta de vidrio vertical; «brillo» es la grande (con el resplandor dorado). */
    private LinearLayout tarjeta(boolean brillo) {
        LinearLayout l = columna();
        l.setBackground(new Vidrio(d, 26, false, brillo));
        l.setPadding(dp(20), dp(18), dp(20), dp(20));
        return l;
    }

    private Button boton(LinearLayout padre, String t, boolean lleno) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(t);
        b.setTextSize(16);
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setMinHeight(dp(52));
        b.setTextColor(lleno ? NEGRO : ORO);
        if (bento()) {
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            GradientDrawable g;
            if (lleno) g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF1D58A, 0xFFC9A24A});
            else { g = new GradientDrawable(); g.setColor(0x0FFFF6DE); g.setStroke(Math.max(1, dp(1)), 0x99E5C574); }
            g.setCornerRadius(dp(16));
            b.setBackground(tocable(g, 16));
            agregar(padre, b, 16, 0);
        } else {
            b.setBackground(plano(lleno ? ORO : TARJETA));
            agregar(padre, b, 0, 12);
        }
        return b;
    }

    /** El fondo de la primera versión: color sólido, borde dorado oscuro y esquinas de 15. */
    private GradientDrawable plano(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setStroke(dp(1), BORDE);
        g.setCornerRadius(dp(15));
        return g;
    }

    private Drawable tocable(Drawable fondo, int radioDp) {
        GradientDrawable mascara = new GradientDrawable();
        mascara.setColor(0xFFFFFFFF);
        mascara.setCornerRadius(dp(radioDp));
        return new RippleDrawable(ColorStateList.valueOf(0x33E5C574), fondo, mascara);
    }

    private GradientDrawable circulo(int relleno, int borde) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(relleno);
        if (borde != 0) g.setStroke(Math.max(1, dp(1.5f)), borde);
        return g;
    }
}
