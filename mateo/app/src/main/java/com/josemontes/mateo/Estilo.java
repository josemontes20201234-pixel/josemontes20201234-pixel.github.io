package com.josemontes.mateo;

/**
 * Los estilos de Zeus (la forma de las cajitas, el fondo y los efectos). Los colores salen de la Paleta;
 * el estilo dice cómo se dibujan. Se escoge la primera vez que se abre y luego en Ajustes › Estilo.
 */
final class Estilo {
    final String id, nombre, descripcion;
    /** marcos de neón con esquinas de mira (HUD y holograma) */
    final boolean neon;
    /** paneles con esquinas cortadas y líneas de circuito */
    final boolean cabina;
    /** las cajitas se inclinan cuando se mueve el teléfono, con líneas de holograma */
    final boolean inclina;
    /** la animación «INICIANDO ZEUS» al abrir */
    final boolean arranque;
    /** de la familia del vidrio: fondo de nubes o luces de color en vez del fondo vivo (Vidrio y Bento de vidrio) */
    final boolean vidrio;
    /** el «Bento de vidrio» de las otras apps: vidrio oscuro con brillo arriba sobre luces de color */
    final boolean bento;

    private Estilo(String id, String nombre, String descripcion, boolean neon, boolean cabina, boolean inclina, boolean arranque, boolean vidrio, boolean bento) {
        this.id = id; this.nombre = nombre; this.descripcion = descripcion;
        this.neon = neon; this.cabina = cabina; this.inclina = inclina; this.arranque = arranque;
        this.vidrio = vidrio; this.bento = bento;
    }

    static final Estilo HUD = new Estilo("hud", "HUD holográfico",
            "Vidrio oscuro con bordes de neón, esquinas de mira, rejilla y partículas que flotan.", true, false, false, true, false, false);
    static final Estilo CABINA = new Estilo("cabina", "Cabina de nave",
            "Paneles con esquinas cortadas y líneas de circuito, como los de JARVIS.", false, true, false, false, false, false);
    static final Estilo HOLO = new Estilo("holo", "Holograma 3D",
            "Lo del HUD con líneas de holograma, y las cajitas se inclinan cuando movés el teléfono.", true, false, true, true, false, false);
    static final Estilo BENTO = new Estilo("bento", "Bento de vidrio",
            "Cajitas de vidrio oscuro con un brillo en la orilla, sobre luces de color. Como las otras apps de Meraki.", false, false, false, false, true, true);
    static final Estilo VIDRIO = new Estilo("vidrio", "Vidrio",
            "El de antes: vidrio claro sobre nubes de color.", false, false, false, false, true, false);
    static final Estilo[] TODOS = {HUD, CABINA, HOLO, BENTO, VIDRIO};

    static Estilo porId(String id) {
        for (Estilo e : TODOS) if (e.id.equals(id)) return e;
        return HUD;
    }
}
