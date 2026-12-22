package com.josemontes.bitacora;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Pruebas del análisis gratis: el RSI da lo mismo que el ejemplo clásico de Wilder (StockCharts)
 *  y las señales salen del lado correcto en tendencias armadas a propósito. */
public class IndicadoresPrueba {
    static int fallas = 0;
    static void ok(boolean c, String m) { System.out.println((c ? "OK   " : "FALLA ") + m); if (!c) fallas++; }

    static List<Indicadores.Vela> serie(double inicio, double paso, double ruido, int n, long semilla) {
        Random r = new Random(semilla); List<Indicadores.Vela> v = new ArrayList<>(); double p = inicio;
        for (int i = 0; i < n; i++) {
            double o = p; p = p + paso + (r.nextDouble() - 0.5) * ruido;
            double h = Math.max(o, p) + r.nextDouble() * ruido * 0.5, l = Math.min(o, p) - r.nextDouble() * ruido * 0.5;
            v.add(new Indicadores.Vela(i, o, h, l, p, 100 + r.nextInt(50)));
        }
        return v;
    }

    public static void main(String[] a) {
        double[] c = {44.34,44.09,44.15,43.61,44.33,44.83,45.10,45.42,45.84,46.08,45.89,46.03,45.61,46.28,46.28,46.00,46.03,46.41,46.22,45.64};
        double[] r = Indicadores.rsi(c, 14);
        ok(Math.abs(r[14] - 70.46) < 0.1, "RSI 14 primer valor = " + r[14] + " (esperado 70.46, StockCharts)");
        ok(Math.abs(r[15] - 66.25) < 0.1, "RSI 14 segundo valor = " + r[15] + " (esperado 66.25)");
        double[] e = Indicadores.ema(new double[]{1,2,3,4,5,6}, 3);
        ok(Math.abs(e[2] - 2) < 1e-9 && Math.abs(e[3] - 3) < 1e-9 && Math.abs(e[5] - 5) < 1e-9, "EMA arranca con el promedio y sigue bien");

        int compras = 0, ventas = 0, errores = 0;
        for (long s = 1; s <= 40; s++) {
            Indicadores.Senal up = Indicadores.analizar(serie(100, 0.25, 1.2, 300, s));
            Indicadores.Senal dn = Indicadores.analizar(serie(200, -0.25, 1.2, 300, s));
            if (up.veredicto == Indicadores.COMPRA) compras++;
            if (dn.veredicto == Indicadores.VENTA) ventas++;
            if (up.veredicto == Indicadores.VENTA || dn.veredicto == Indicadores.COMPRA) errores++;
            if (up.veredicto == Indicadores.COMPRA) ok(up.stop < up.precio && up.objetivo > up.precio, "compra con stop abajo y objetivo arriba (semilla " + s + ")");
        }
        ok(errores == 0, "nunca dice comprar en bajada ni vender en subida (" + errores + " errores)");
        ok(!"lateral".equals(Indicadores.analizar(serie(100, 0.25, 1.2, 300, 7)).tendencia), "ve la tendencia en una subida");
        System.out.println("subidas con señal de compra: " + compras + "/40, bajadas con señal de venta: " + ventas + "/40");
        int rebotes = 0, malos = 0;
        for (long s = 1; s <= 40; s++) {
            List<Indicadores.Vela> v = serie(100, 0.3, 1.0, 240, s);
            double ult = v.get(v.size() - 1).c;
            List<Indicadores.Vela> b = serie(ult, -0.35, 1.0, 22, s + 100); v.addAll(b);
            List<Indicadores.Vela> c2 = serie(v.get(v.size() - 1).c, 0.4, 0.8, 6, s + 200); v.addAll(c2);
            Indicadores.Senal x = Indicadores.analizar(v);
            if (x.veredicto == Indicadores.COMPRA) rebotes++;
            if (x.veredicto == Indicadores.VENTA) malos++;
        }
        System.out.println("subida con retroceso y rebote que dice COMPRA: " + rebotes + "/40");
        ok(malos == 0, "en un rebote alcista nunca dice vender");
        ok(rebotes > 0, "a veces ve la compra en un rebote de tendencia");
        int laterales = 0;
        for (long s = 1; s <= 40; s++) if (Indicadores.analizar(serie(100, 0, 1.2, 300, s)).veredicto == Indicadores.ESPERA) laterales++;
        System.out.println("mercado lateral que dice ESPERÁ: " + laterales + "/40");
        ok(laterales >= 25, "en lateral casi siempre dice esperar");
        Indicadores.Senal x = Indicadores.analizar(serie(100, 0.25, 1.2, 300, 3));
        System.out.println(x.titulo() + " | " + x.resumen()); for (String z : x.razones) System.out.println("  - " + z);
        if (fallas > 0) { System.out.println(fallas + " fallas"); System.exit(1); }
        System.out.println("Todas las pruebas pasaron");
    }
}
