package com.josemontes.bitacora;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** El análisis gratis de la burbuja: con las velas de Binance (o Twelve Data para el oro) calcula
 *  en el teléfono lo mismo que mirarías en TradingView: medias (EMA 20/50/200), RSI 14 de Wilder,
 *  MACD 12/26/9, ATR 14, volumen y los soportes y resistencias más cercanos. No usa Claude: cuesta cero.
 *  Es Java puro (sin Android) para poder probarlo en la compu. */
public final class Indicadores {
    private Indicadores() { }

    public static final class Vela {
        public final long t; public final double o, h, l, c, v;
        public Vela(long t, double o, double h, double l, double c, double v) { this.t = t; this.o = o; this.h = h; this.l = l; this.c = c; this.v = v; }
    }

    public static final int COMPRA = 1, ESPERA = 0, VENTA = -1;

    public static final class Senal {
        public int veredicto = ESPERA;
        public int puntos;
        public double precio, ema20, ema50, ema200, rsi, macdHist, atr;
        public double soporte = Double.NaN, resistencia = Double.NaN, stop = Double.NaN, objetivo = Double.NaN;
        public String tendencia = "lateral";
        public final List<String> razones = new ArrayList<>();
        public String titulo() {
            return veredicto == COMPRA ? "Posible COMPRA" : veredicto == VENTA ? "Posible VENTA (solo Futuros)" : "ESPERÁ";
        }
        /** Resumen corto para pasárselo a Claude como contexto. */
        public String resumen() {
            return String.format(Locale.US, "precio %s, EMA20 %s, EMA50 %s, EMA200 %s, RSI14 %.1f, MACD hist %s, ATR14 %s, soporte %s, resistencia %s, tendencia %s, puntaje %d",
                    num(precio), num(ema20), num(ema50), num(ema200), rsi, num(macdHist), num(atr), num(soporte), num(resistencia), tendencia, puntos);
        }
    }

    public static double[] ema(double[] x, int n) {
        double[] r = new double[x.length];
        if (x.length == 0) return r;
        double k = 2.0 / (n + 1);
        // arranca con el promedio simple de las primeras n, como TradingView
        int m = Math.min(n, x.length);
        double s = 0; for (int i = 0; i < m; i++) { s += x[i]; r[i] = Double.NaN; }
        r[m - 1] = s / m;
        for (int i = m; i < x.length; i++) r[i] = x[i] * k + r[i - 1] * (1 - k);
        return r;
    }

    /** RSI de Wilder (el de TradingView). */
    public static double[] rsi(double[] c, int n) {
        double[] r = new double[c.length];
        java.util.Arrays.fill(r, Double.NaN);
        if (c.length <= n) return r;
        double g = 0, p = 0;
        for (int i = 1; i <= n; i++) { double d = c[i] - c[i - 1]; if (d > 0) g += d; else p -= d; }
        g /= n; p /= n;
        r[n] = p == 0 ? 100 : 100 - 100 / (1 + g / p);
        for (int i = n + 1; i < c.length; i++) {
            double d = c[i] - c[i - 1];
            g = (g * (n - 1) + Math.max(d, 0)) / n;
            p = (p * (n - 1) + Math.max(-d, 0)) / n;
            r[i] = p == 0 ? 100 : 100 - 100 / (1 + g / p);
        }
        return r;
    }

    /** ATR de Wilder. */
    public static double[] atr(List<Vela> v, int n) {
        double[] r = new double[v.size()];
        java.util.Arrays.fill(r, Double.NaN);
        if (v.size() <= n) return r;
        double s = 0;
        for (int i = 1; i <= n; i++) s += rango(v, i);
        r[n] = s / n;
        for (int i = n + 1; i < v.size(); i++) r[i] = (r[i - 1] * (n - 1) + rango(v, i)) / n;
        return r;
    }

    private static double rango(List<Vela> v, int i) {
        Vela a = v.get(i); double pc = v.get(i - 1).c;
        return Math.max(a.h - a.l, Math.max(Math.abs(a.h - pc), Math.abs(a.l - pc)));
    }

    public static Senal analizar(List<Vela> v) {
        if (v == null || v.size() < 60) throw new IllegalArgumentException("Hacen falta al menos 60 velas");
        int n = v.size(), u = n - 1;
        double[] c = new double[n];
        for (int i = 0; i < n; i++) c[i] = v.get(i).c;
        double[] e20 = ema(c, 20), e50 = ema(c, 50), e200 = ema(c, Math.min(200, n - 1)), r = rsi(c, 14), a = atr(v, 14);
        double[] e12 = ema(c, 12), e26 = ema(c, 26), macd = new double[n];
        for (int i = 0; i < n; i++) macd[i] = e12[i] - e26[i];
        double[] mSinNaN = new double[n - 25];
        System.arraycopy(macd, 25, mSinNaN, 0, n - 25);
        double[] sig = ema(mSinNaN, 9);
        double hist = macd[u] - sig[sig.length - 1], histAntes = macd[u - 1] - sig[sig.length - 2];

        Senal s = new Senal();
        s.precio = c[u]; s.ema20 = e20[u]; s.ema50 = e50[u]; s.ema200 = e200[u]; s.rsi = r[u]; s.macdHist = hist; s.atr = a[u];
        int p = 0;

        // 1. Tendencia: las medias en orden y el precio de qué lado de la EMA 200
        if (s.precio > s.ema200 && s.ema20 > s.ema50) { p += 2; s.tendencia = "alcista"; s.razones.add("Tendencia alcista: precio arriba de la EMA 200 y EMA 20 sobre la 50"); }
        else if (s.precio < s.ema200 && s.ema20 < s.ema50) { p -= 2; s.tendencia = "bajista"; s.razones.add("Tendencia bajista: precio abajo de la EMA 200 y EMA 20 bajo la 50"); }
        else s.razones.add("Sin tendencia clara: las medias están cruzadas (mercado lateral)");

        // 2. RSI
        if (s.rsi >= 70) { p -= 1; s.razones.add(String.format(Locale.US, "RSI %.0f: sobrecomprado, ojo con comprar arriba", s.rsi)); }
        else if (s.rsi <= 30) { p += 1; s.razones.add(String.format(Locale.US, "RSI %.0f: sobrevendido, ojo con vender abajo", s.rsi)); }
        else if (s.rsi > 50 && p > 0) { p += 1; s.razones.add(String.format(Locale.US, "RSI %.0f acompaña la subida", s.rsi)); }
        else if (s.rsi < 50 && p < 0) { p -= 1; s.razones.add(String.format(Locale.US, "RSI %.0f acompaña la bajada", s.rsi)); }
        else s.razones.add(String.format(Locale.US, "RSI %.0f neutro", s.rsi));

        // 3. MACD: fuerza a favor y creciendo
        if (hist > 0 && hist > histAntes) { p += 1; s.razones.add("MACD positivo y ganando fuerza"); }
        else if (hist < 0 && hist < histAntes) { p -= 1; s.razones.add("MACD negativo y ganando fuerza a la baja"); }
        else s.razones.add("MACD perdiendo fuerza");

        // 4. Soportes y resistencias: pivotes (máximos y mínimos de swing) de las últimas 150 velas
        int desde = Math.max(2, n - 150);
        for (int i = desde; i < n - 2; i++) {
            Vela x = v.get(i);
            boolean alto = x.h >= v.get(i - 1).h && x.h >= v.get(i - 2).h && x.h >= v.get(i + 1).h && x.h >= v.get(i + 2).h;
            boolean bajo = x.l <= v.get(i - 1).l && x.l <= v.get(i - 2).l && x.l <= v.get(i + 1).l && x.l <= v.get(i + 2).l;
            if (alto && x.h > s.precio && (Double.isNaN(s.resistencia) || x.h < s.resistencia)) s.resistencia = x.h;
            if (bajo && x.l < s.precio && (Double.isNaN(s.soporte) || x.l > s.soporte)) s.soporte = x.l;
        }
        boolean cercaSoporte = !Double.isNaN(s.soporte) && s.precio - s.soporte < 0.8 * s.atr;
        boolean cercaResist = !Double.isNaN(s.resistencia) && s.resistencia - s.precio < 0.8 * s.atr;
        if (cercaSoporte && p > 0) { p += 1; s.razones.add("Precio cerca del soporte " + num(s.soporte) + ": buen lugar para un rebote"); }
        if (cercaResist && p > 0) { p -= 1; s.razones.add("Pegado a la resistencia " + num(s.resistencia) + ": poco espacio para subir"); }
        if (cercaResist && p < 0) { p -= 1; s.razones.add("Precio rechazando la resistencia " + num(s.resistencia)); }
        if (cercaSoporte && p < 0) { p += 1; s.razones.add("Pegado al soporte " + num(s.soporte) + ": poco espacio para bajar"); }

        // 5. Volumen
        double prom = 0; for (int i = u - 20; i < u; i++) prom += v.get(i).v; prom /= 20;
        if (prom > 0 && v.get(u).v > 1.5 * prom) s.razones.add("Volumen alto en la última vela (más de 1.5 veces el promedio)");

        s.puntos = p;
        if (p >= 3) s.veredicto = COMPRA; else if (p <= -3) s.veredicto = VENTA;

        // Niveles: stop a 1.5 ATR; objetivo en la resistencia/soporte o a 2 ATR. Si la relación es menor a 1:1.5, mejor esperar.
        if (s.veredicto != ESPERA) {
            int d = s.veredicto;
            s.stop = s.precio - d * 1.5 * s.atr;
            double tope = d > 0 ? s.resistencia : s.soporte;
            s.objetivo = Double.isNaN(tope) ? s.precio + d * 3 * s.atr : tope;
            double riesgo = Math.abs(s.precio - s.stop), premio = Math.abs(s.objetivo - s.precio);
            if (premio < 1.5 * riesgo) {
                s.razones.add(String.format(Locale.US, "La ganancia posible (%s) no paga el riesgo (%s): relación menor a 1:1.5", num(premio), num(riesgo)));
                s.veredicto = ESPERA; s.stop = Double.NaN; s.objetivo = Double.NaN;
            }
        }
        return s;
    }

    public static String num(double x) {
        if (Double.isNaN(x)) return "—";
        double a = Math.abs(x);
        if (a >= 1000) return String.format(Locale.US, "%,.2f", x);
        if (a >= 1) return String.format(Locale.US, "%.4f", x).replaceAll("0+$", "").replaceAll("\\.$", "");
        return String.format(Locale.US, "%.6f", x).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
