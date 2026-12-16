package com.josemontes.mateo;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;

/**
 * El sonido de Zeus junto a tu música:
 *  - cuando Zeus habla pide el audio «de paso, bajando a los demás» (la música baja un momento y sigue, no se pausa);
 *  - si Jose lo escoge, Zeus usa el micrófono de los audífonos Bluetooth (modo de llamada de Bluetooth).
 *    Ojo: en muchos teléfonos ese modo calla la música de la bocina mientras dura; por eso viene apagado.
 */
final class Audio {
    private Audio() {}

    private static AudioFocusRequest pedido;
    private static boolean conAudifonos;

    /** Cómo suena la voz de Zeus: como asistente, o como llamada si va por los audífonos. */
    static AudioAttributes atributos() {
        return new AudioAttributes.Builder()
                .setUsage(conAudifonos ? AudioAttributes.USAGE_VOICE_COMMUNICATION : AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
    }

    /** Zeus va a hablar: la música baja (no se pausa). */
    static synchronized void bajarMusica(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null) return;
        if (pedido == null)
            pedido = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(atributos())
                    .setOnAudioFocusChangeListener(f -> { })
                    .build();
        try { am.requestAudioFocus(pedido); } catch (RuntimeException ignored) { }
    }

    /** Zeus terminó de hablar: la música vuelve a su volumen. */
    static synchronized void devolverMusica(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null || pedido == null) return;
        try { am.abandonAudioFocusRequest(pedido); } catch (RuntimeException ignored) { }
    }

    static boolean quiereAudifonos(Context c) { return Red.prefs(c).getBoolean("bt_audifonos", false); }

    /** Los audífonos Bluetooth disponibles para hablar (o null). */
    static AudioDeviceInfo audifonos(Context c) {
        if (Build.VERSION.SDK_INT < 31) return null;
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null) return null;
        for (AudioDeviceInfo d : am.getAvailableCommunicationDevices())
            if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || d.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET) return d;
        return null;
    }

    /** Durante la llamada con Zeus: micrófono y voz por los audífonos, si Jose lo activó y están conectados. Devuelve su nombre o null. */
    static synchronized String usarAudifonos(Context c) {
        if (!quiereAudifonos(c) || Build.VERSION.SDK_INT < 31) return null;
        AudioDeviceInfo d = audifonos(c);
        AudioManager am = c.getSystemService(AudioManager.class);
        if (d == null || am == null) return null;
        try {
            if (!am.setCommunicationDevice(d)) return null;
        } catch (RuntimeException e) { return null; }
        conAudifonos = true;
        pedido = null; // el próximo pedido usa los atributos de llamada
        return String.valueOf(d.getProductName());
    }

    static synchronized void soltarAudifonos(Context c) {
        if (!conAudifonos) return;
        conAudifonos = false;
        pedido = null;
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am != null && Build.VERSION.SDK_INT >= 31) try { am.clearCommunicationDevice(); } catch (RuntimeException ignored) { }
    }
}
