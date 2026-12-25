package com.josemontes.bitacora;

import java.util.ArrayList;
import java.util.List;

public class SubtituloPrueba {
    static void debe(boolean c, String m) { if (!c) { System.out.println("FALLA: " + m); System.exit(1); } System.out.println("ok: " + m); }
    public static void main(String[] a) {
        List<Indicadores.Vela> v = new ArrayList<>(); double p = 100;
        for (int i = 0; i < 300; i++) { double o = p, c = o * (1 + 0.002 + Math.sin(i) * 0.001); v.add(new Indicadores.Vela(i, o, Math.max(o, c) * 1.001, Math.min(o, c) * 0.999, c, 10)); p = c; }
        Indicadores.Senal s = Indicadores.analizar(v);
        String l = Subtitulo.linea("BTC/USDT", "15m", v, s);
        System.out.println(l);
        debe(l.startsWith("BTC/USDT 15m"), "empieza con el par y la temporalidad");
        debe(l.contains("tendencia alcista"), "dice la tendencia");
        debe(l.contains("cerró verde") || l.contains("cerró roja") || l.contains("casi plana"), "dice cómo cerró la vela");
        String bajo = l.toLowerCase();
        debe(!bajo.contains("comprá") && !bajo.contains("vendé") && !bajo.contains("compra ya") && !bajo.contains("vende ya"), "no da órdenes");
        debe(Subtitulo.linea("X", "1m", new ArrayList<>(), null).contains("todavía no"), "sin velas no inventa");
    }
}
