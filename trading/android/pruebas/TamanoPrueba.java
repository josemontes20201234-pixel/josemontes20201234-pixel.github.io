package com.josemontes.bitacora;

import org.json.JSONObject;

public class TamanoPrueba {
    static void debe(boolean c, String m) { if (!c) { System.out.println("FALLA: " + m); System.exit(1); } System.out.println("ok: " + m); }
    public static void main(String[] a) throws Exception {
        JSONObject plan = new JSONObject().put("cap", 20).put("risk", 1).put("monto", 5).put("broker", "capital");
        Tamano.Resultado r = Tamano.calcular(plan, "XAUUSD", true, 2600, 2595, 2615);
        debe(r.cabe && r.id.equals("XAU/USD") && Math.abs(r.unidades - 0.03) < 1e-9 && Math.abs(r.perdida - 0.165) < 1e-6 && r.lev == 20, "oro igual que la calculadora: 0.03, pierde 0.165 con spread 0.5: " + r.unidades + " " + r.perdida);
        r = Tamano.calcular(plan, "EURUSD", true, 1.08, 1.078, 1.085);
        debe(!r.cabe && r.mensaje.contains("No te subo el riesgo"), "euro/dólar con mínimo 100: no cabe");
        r = Tamano.calcular(plan, "EUR/USD", true, 1.08, 1.0785, 1.085);
        debe(r.cabe && r.unidades == 127, "euro/dólar 15 pips: 127 unidades");
        r = Tamano.calcular(plan, "BTCUSDT", false, 100000, 101000, 98000);
        debe(r.cabe && r.id.equals("BTC/USD") && Math.abs(r.unidades - 0.0001) < 1e-12 && Math.abs(r.perdida - 0.105) < 1e-6, "BTC venta: recorta por el margen de 5, pierde 0.105: " + r.unidades + " " + r.perdida);
        r = Tamano.calcular(plan, "USDJPY", true, 150, 149.7, 150.6);
        debe(r.cabe && r.unidades == 100, "dólar/yen: 100 unidades");
        r = Tamano.calcular(plan, "EURGBP", true, 0.86, 0.858, 0.864);
        debe(!r.cabe && r.mensaje.contains("Operar"), "cruce sin cambio: manda a la calculadora");
        r = Tamano.calcular(plan, "BTCUSDT", true, 100, 101, 102);
        debe(!r.cabe, "stop del lado equivocado: no calcula");
        debe(Math.abs(Tamano.numero("98,450.5") - 98450.5) < 1e-9 && Math.abs(Tamano.numero("98.450,5") - 98450.5) < 1e-9 && Math.abs(Tamano.numero("1.0832") - 1.0832) < 1e-12 && Math.abs(Tamano.numero("2,600") - 2600) < 1e-9, "lee números de la gráfica");
        debe(Tamano.simboloDatos("EURUSD").equals("EUR/USD") && Tamano.simboloDatos("btc/usd").equals("BTCUSDT") && Tamano.simboloDatos("AAPL").equals("AAPL") && Tamano.simboloDatos("GOLD").equals("XAU/USD"), "convierte lo leído al símbolo de datos");
    }
}
