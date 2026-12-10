package com.josemontes.mateo;

/**
 * Los colores de Zeus. Toda la pantalla, el núcleo, la burbuja y los avisos toman sus colores de aquí,
 * así que cambiar de paleta es escoger otra en Ajustes. Para agregar una, se suma una línea en TODAS.
 */
final class Paleta {
    final String id, nombre;
    /** fondo y su parte más oscura, paneles, bordes, tono medio, acento, acento brillante y texto. */
    final int fondo, fondo2, superficie, borde, medio, acento, brillo, texto;
    /** los tres colores de las nubes del fondo (gradient mesh) */
    final int nube1, nube2, nube3;

    private Paleta(String id, String nombre, int fondo, int fondo2, int superficie, int borde, int medio, int acento, int brillo, int texto,
                   int nube1, int nube2, int nube3) {
        this.id = id; this.nombre = nombre;
        this.fondo = fondo; this.fondo2 = fondo2; this.superficie = superficie; this.borde = borde;
        this.medio = medio; this.acento = acento; this.brillo = brillo; this.texto = texto;
        this.nube1 = nube1; this.nube2 = nube2; this.nube3 = nube3;
    }

    static final Paleta LIMA = new Paleta("lima", "Cyber Lime", 0xFF0B1405, 0xFF060C02, 0xFF13240A, 0xFF1F3D0D, 0xFF4A7C0E, 0xFF8FD728, 0xFFC7F45B, 0xFFEAFED6,
            0xFF8FD728, 0xFF0E7C61, 0xFF2F5F0A);
    static final Paleta[] TODAS = {
            LIMA,
            new Paleta("neon", "Neón JARVIS", 0xFF05070D, 0xFF020308, 0xFF0B1222, 0xFF17243F, 0xFF1C5F94, 0xFF19C3F0, 0xFF8BEBFF, 0xFFE6F7FF,
                    0xFF19C3F0, 0xFFC2187A, 0xFF3B2BD9),
            new Paleta("dorado", "Dorado Meraki", 0xFF0D0C0A, 0xFF070605, 0xFF1A1712, 0xFF2E2A22, 0xFF7A5F24, 0xFFC9A24A, 0xFFE9C46A, 0xFFF4EEE0,
                    0xFFC9A24A, 0xFF7A3E12, 0xFF4A3A10),
            new Paleta("naranja", "Naranja", 0xFF0A1120, 0xFF050913, 0xFF111B2F, 0xFF22314F, 0xFF8A4A12, 0xFFF28C28, 0xFFFFB25B, 0xFFEAF0FA,
                    0xFFF28C28, 0xFF1E4DB7, 0xFF7C2D12),
    };

    static Paleta porId(String id) {
        for (Paleta p : TODAS) if (p.id.equals(id)) return p;
        return LIMA;
    }

    /** El mismo color con otra transparencia (0 = invisible, 255 = sólido). */
    static int conAlfa(int color, int alfa) { return (color & 0x00FFFFFF) | (alfa << 24); }

    int suave() { return conAlfa(texto, 0xCC); }

    int tenue() { return conAlfa(texto, 0x99); }
}
