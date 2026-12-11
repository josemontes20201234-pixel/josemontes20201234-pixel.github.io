package com.josemontes.piloto;

/** Pruebas de la venta de práctica y del recibo, sin teléfono: javac + java (las corre el flujo piloto.yml). */
public class ReciboPrueba {
    static int pasaron = 0;

    static void igual(Object esperado, Object real, String que) {
        if (esperado == null ? real != null : !esperado.equals(real)) {
            System.out.println("✗ " + que + ": esperaba «" + esperado + "» y salió «" + real + "»");
            System.exit(1);
        }
        pasaron++;
    }

    public static void main(String[] a) {
        boolean[] los2 = {true, true}, corte = {true, false}, gaseosa = {false, true}, nada = {false, false};

        igual(470, Recibo.total(los2), "corte y gaseosa");
        igual(400, Recibo.total(corte), "solo el corte");
        igual(70, Recibo.total(gaseosa), "solo la gaseosa");
        igual(0, Recibo.total(nada), "nada escogido");

        igual("$4.70", Recibo.plata(470), "plata con centavos");
        igual("$0.70", Recibo.plata(70), "menos de un dólar");
        igual("$0.00", Recibo.plata(0), "cero");
        igual("$12.05", Recibo.plata(1205), "dos cifras");

        igual("Guardar PDF · $4.70", Recibo.boton(470), "el botón dice el total");
        igual(true, Recibo.algoEscogido(gaseosa), "con algo escogido se puede guardar");
        igual(false, Recibo.algoEscogido(nada), "sin nada escogido no se guarda");

        igual(2, Recibo.lineas(los2).length, "dos líneas en el recibo");
        igual("1 × Estilo Meraki", Recibo.lineas(los2)[0], "la línea del corte");
        igual("1 × Gaseosa", Recibo.lineas(gaseosa)[0], "solo la gaseosa");
        igual("$0.70", Recibo.precios(gaseosa)[0], "el precio de la línea");
        igual(0, Recibo.lineas(nada).length, "sin nada, sin líneas");

        igual("Meraki-prueba-1765480000000.pdf", Recibo.archivo(1765480000000L), "el nombre del PDF");
        igual("Estilo Meraki   ·   $4.00", Recibo.casilla(0), "la casilla del estilo clásico");
        igual("Gaseosa, $0.70, escogido", Recibo.descripcion(1, true), "lo que lee TalkBack");
        igual("Estilo Meraki, $4.00, sin escoger", Recibo.descripcion(0, false), "sin escoger");

        System.out.println("✓ " + pasaron + " pruebas pasaron");
    }
}
