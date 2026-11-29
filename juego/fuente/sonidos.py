# Sonidos de Operación Lobo, sintetizados a mano (sin descargar nada): disparos con eco, pasos, recargas,
# explosiones, impactos, música y voces de radio (meSpeak + filtro de radio).
import numpy as np, subprocess, os, json, wave
from scipy import signal
SR = 32000; rng = np.random.default_rng(7)
OUT = 'recursos/sonidos/'
def ruido(n): return rng.standard_normal(n)
def env_exp(n, tau): return np.exp(-np.arange(n) / (tau * SR))
def lp(x, f, o=2): b, a = signal.butter(o, min(f, SR / 2 - 100) / (SR / 2)); return signal.lfilter(b, a, x)
def hp(x, f, o=2): b, a = signal.butter(o, f / (SR / 2), 'high'); return signal.lfilter(b, a, x)
def bp(x, f1, f2, o=2): b, a = signal.butter(o, [f1 / (SR / 2), f2 / (SR / 2)], 'band'); return signal.lfilter(b, a, x)
def seg(s): return int(s * SR)
def reverb(x, dur=1.4, mezcla=0.35, brillo=2500, tempranas=True):
    n = seg(dur); ir = ruido(n) * env_exp(n, dur / 6); ir = lp(ir, brillo)
    if tempranas:   # ecos de paredes de la ciudad
        for d, g in [(0.045, 0.5), (0.09, 0.35), (0.16, 0.25), (0.27, 0.18)]:
            k = seg(d)
            if k + 200 < n: ir[k:k + 200] += g * np.hanning(200) * 4
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    w = signal.fftconvolve(x, ir)[:len(x) + n]
    y = np.zeros(len(w)); y[:len(x)] += x; return y * (1 - mezcla) + w * mezcla * 2.2
def norm(x, pico=0.9): return x / (np.max(np.abs(x)) + 1e-9) * pico
def guardar(nombre, x, q=3):
    x = np.clip(norm(x), -1, 1); tmp = '/tmp/_s.wav'
    with wave.open(tmp, 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', tmp, '-c:a', 'libvorbis', '-q:a', str(q), OUT + nombre + '.ogg'], check=True)
def disparo(crack=1.0, cuerpo=1.0, grave=110, dur=0.5, brillo=4000, rev=1.3, mezcla=0.35, tail_brillo=2600, mecanico=True, supresor=False):
    n = seg(dur); t = np.arange(n) / SR
    x = np.zeros(n)
    c = ruido(seg(0.004)) * crack * 2.5; x[:len(c)] += c                       # chasquido supersónico
    b = lp(ruido(n), brillo) * env_exp(n, 0.035 if not supresor else 0.02) * cuerpo * 1.6   # boca del cañón
    x += b
    s = np.sin(2 * np.pi * np.cumsum(grave * np.exp(-t * 18) + 38) / SR) * env_exp(n, 0.07) * cuerpo * 1.4   # golpe grave
    x += s
    if mecanico:
        k = seg(0.035); m = hp(ruido(seg(0.012)), 3000) * env_exp(seg(0.012), 0.003) * 0.25; x[k:k + len(m)] += m
    if supresor: x = lp(x, 2200) * 0.7
    x = np.tanh(x * 1.6)
    return reverb(x, rev, mezcla, tail_brillo)
guardar('rifle', disparo(1, 1, 120, 0.4))
guardar('subfusil', disparo(0.3, 0.7, 90, 0.3, 2500, 0.8, 0.25, 1800, supresor=True))
guardar('escopeta', disparo(1.2, 1.6, 75, 0.7, 2600, 1.8, 0.4, 2000))
guardar('franco', disparo(1.6, 1.4, 95, 0.8, 4500, 2.4, 0.45, 2800))
guardar('pistola', disparo(1.0, 0.8, 160, 0.35, 5000, 1.1, 0.3, 3000))
guardar('ametra', disparo(1.1, 1.2, 100, 0.4, 3500, 1.2, 0.35, 2400))
# disparo lejano (enemigos a distancia): sin chasquido, grave y con mucho eco
guardar('lejano', reverb(lp(disparo(0.2, 1, 90, 0.3, 1500, 0.2, 0.1, 1500, False), 1200), 2.2, 0.6, 1200))
# lanzagranadas: golpe hueco
n = seg(0.5); t = np.arange(n) / SR
x = np.sin(2 * np.pi * np.cumsum(220 * np.exp(-t * 25) + 60) / SR) * env_exp(n, 0.05) * 2 + lp(ruido(n), 900) * env_exp(n, 0.03)
guardar('lanza', reverb(np.tanh(x), 1.0, 0.3, 1500))
# explosión
n = seg(3.2); t = np.arange(n) / SR
x = lp(ruido(n), 700, 4) * env_exp(n, 0.45) * 2.2
x += np.sin(2 * np.pi * np.cumsum(70 * np.exp(-t * 3) + 28) / SR) * env_exp(n, 0.5) * 2.5
x[:seg(0.01)] += ruido(seg(0.01)) * 3
for k in range(25):   # escombros cayendo
    p = seg(rng.uniform(0.3, 2.2)); L = seg(0.03); x[p:p + L] += hp(ruido(L), 1500) * env_exp(L, 0.006) * rng.uniform(0.1, 0.4)
guardar('explosion', reverb(np.tanh(x * 1.3), 2.5, 0.4, 900))
n = seg(2.5); x = lp(ruido(n), 260, 4) * env_exp(n, 0.6) * 3; guardar('explosion_lejos', reverb(x, 2.5, 0.6, 500))
# impactos
def impacto(f1, f2, dur, tau, zumb=False):
    n = seg(dur); x = bp(ruido(n), f1, f2) * env_exp(n, tau) * 2
    if zumb: t = np.arange(n) / SR; x += np.sin(2 * np.pi * (2800 - 1800 * t / dur) * t) * env_exp(n, dur / 2) * 0.5
    return x
guardar('imp_concreto', np.concatenate([impacto(1500, 7000, 0.12, 0.015), np.zeros(seg(0.05))]))
guardar('imp_metal', impacto(2500, 9000, 0.3, 0.04) + np.sin(2 * np.pi * 3400 * np.arange(seg(0.3)) / SR) * env_exp(seg(0.3), 0.06) * 0.6)
guardar('imp_carne', lp(ruido(seg(0.12)), 900) * env_exp(seg(0.12), 0.02) * 2)
guardar('zumbido', impacto(2000, 6000, 0.25, 0.1, True))
guardar('rebote', impacto(1500, 6000, 0.45, 0.2, True))
# marcador de impacto y baja confirmada
t = np.arange(seg(0.06)) / SR; guardar('hit', np.sin(2 * np.pi * 2600 * t) * env_exp(len(t), 0.012) + hp(ruido(len(t)), 5000) * env_exp(len(t), 0.004) * 0.3)
t = np.arange(seg(0.25)) / SR; guardar('baja', (np.sin(2 * np.pi * 1300 * t) + 0.6 * np.sin(2 * np.pi * 1950 * t)) * env_exp(len(t), 0.07))
# pasos (concreto y tierra), 4 variantes en un archivo de 4 pasos separados 0.5 s
def paso(tierra=False):
    n = seg(0.12); x = (lp(ruido(n), 500 if tierra else 1200) * env_exp(n, 0.02) * 1.2 + hp(ruido(n), 2500) * env_exp(n, 0.01) * (0.6 if tierra else 0.25))
    return x
for nom, tie in [('pasos', False), ('pasos_tierra', True)]:
    x = np.zeros(seg(2))
    for k in range(4): v = paso(tie) * rng.uniform(0.7, 1); x[seg(0.5 * k):seg(0.5 * k) + len(v)] += v
    guardar(nom, x)
# recarga: sacar cargador, meter, cerrojo
def clack(f, dur=0.05, g=1): n = seg(dur); return bp(ruido(n), f, min(f * 4, 14000)) * env_exp(n, dur / 5) * g
x = np.zeros(seg(1.9))
for tt, s in [(0.15, clack(1800, 0.06)), (0.25, clack(700, 0.08, 0.6)), (0.95, clack(1200, 0.05)), (1.0, clack(2500, 0.04, 1.2)), (1.55, clack(3000, 0.04, 1.3)), (1.62, clack(1500, 0.06, 1.1))]:
    x[seg(tt):seg(tt) + len(s)] += s
guardar('recarga', x)
x = np.zeros(seg(1.6))
for k in range(4): s = clack(2200, 0.06) + clack(900, 0.06, 0.5); x[seg(0.15 + k * 0.28):seg(0.15 + k * 0.28) + len(s)] += s
s = clack(800, 0.1, 1.4); x[seg(1.4):seg(1.4) + len(s)] += s
guardar('recarga_escopeta', x)
guardar("seguro", clack(3000, 0.05) + np.concatenate([np.zeros(seg(0.02)), clack(1800, 0.03)])[:seg(0.05)])
# ambientes
n = seg(12); x = lp(ruido(n), 400) * (0.6 + 0.4 * np.sin(np.arange(n) / SR * 0.5)) + hp(lp(ruido(n), 3000), 1500) * 0.05
guardar('viento', x, 2)
n = seg(12); x = lp(ruido(n), 300) * 0.3
for k in range(40):    # pájaros e insectos de la selva
    p = seg(rng.uniform(0, 11)); L = seg(rng.uniform(0.1, 0.5)); t = np.arange(L) / SR; f = rng.uniform(2500, 5500)
    x[p:p + L] += np.sin(2 * np.pi * (f + 400 * np.sin(2 * np.pi * rng.uniform(15, 40) * t)) * t) * np.hanning(L) * rng.uniform(0.05, 0.2)
x += bp(ruido(n), 4000, 7000) * (0.5 + 0.5 * np.sin(np.arange(n) / SR * 2 * np.pi * 9)) * 0.04
guardar('selva', x, 2)
n = seg(8); guardar('lluvia', hp(lp(ruido(n), 6000), 600) * 0.6 + lp(ruido(n), 300) * 0.3, 2)
# helicóptero (rotor) y avión
n = seg(4); t = np.arange(n) / SR
guardar('heli', lp(ruido(n), 400) * (0.4 + 0.6 * np.abs(np.sin(2 * np.pi * 5.5 * t)) ** 3) * 2 + np.sin(2 * np.pi * 70 * t) * 0.2, 2)
n = seg(5); t = np.arange(n) / SR; doppler = 1 + 0.4 * np.tanh((2.5 - t) * 1.5)
guardar('avion', lp(ruido(n), 1500) * np.exp(-((t - 2.5) / 1.1) ** 2) * 2 + np.sin(2 * np.pi * np.cumsum(600 * doppler) / SR) * np.exp(-((t - 2.5) / 1.2) ** 2) * 0.3, 2)
# ---------- música (procedural): tensión y combate en loops
BPM = 96; BEAT = 60 / BPM
def nota(f, dur, tipo='saw', vol=0.3, ataque=0.01, caida=None):
    n = seg(dur); t = np.arange(n) / SR
    if tipo == 'saw': w = signal.sawtooth(2 * np.pi * f * t) + signal.sawtooth(2 * np.pi * f * 1.004 * t)
    elif tipo == 'sq': w = signal.square(2 * np.pi * f * t, 0.3)
    else: w = np.sin(2 * np.pi * f * t)
    e = np.minimum(1, t / ataque) * (env_exp(n, caida) if caida else np.minimum(1, (dur - t) / 0.08).clip(0, 1))
    return w * e * vol
def tambor(grave=True):
    n = seg(0.6); t = np.arange(n) / SR
    if grave: return np.sin(2 * np.pi * np.cumsum(120 * np.exp(-t * 20) + 45) / SR) * env_exp(n, 0.18) * 1.2 + lp(ruido(n), 400) * env_exp(n, 0.02) * 0.4
    return bp(ruido(n), 800, 5000) * env_exp(n, 0.06) * 0.6 + np.sin(2 * np.pi * 220 * t) * env_exp(n, 0.04) * 0.3
def mezclar(dst, src, pos): pos = int(pos); e = min(len(dst), pos + len(src)); dst[pos:e] += src[:e - pos]
def musica(compases, combate):
    L = seg(compases * 4 * BEAT); x = np.zeros(L + seg(2))
    raiz = [55, 55 * 2 ** (3 / 12), 55 * 2 ** (-2 / 12), 55 * 2 ** (1 / 12)]   # La menor oscuro
    for c in range(compases):
        r = raiz[(c // 2) % 4]; t0 = seg(c * 4 * BEAT)
        mezclar(x, lp(nota(r, 4 * BEAT, 'saw', 0.25, 0.6), 600), t0)                  # bajo drone
        mezclar(x, lp(nota(r * 4, 4 * BEAT, 'saw', 0.06, 1.2) + nota(r * 6, 4 * BEAT, 'saw', 0.04, 1.2), 1800), t0)  # cuerdas
        for k in range(16 if combate else 8):   # ostinato
            f = r * [4, 4, 6, 4, 4.76, 4, 6, 8][k % 8]
            mezclar(x, lp(nota(f, BEAT / 4 if combate else BEAT / 2, 'saw', 0.07 if combate else 0.045, 0.005, 0.08), 2500), t0 + seg(k * BEAT / (4 if combate else 2)))
        pat = [1, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1, 0, 1, 0, 0] if combate else [1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0]
        for k, v in enumerate(pat):
            if v: mezclar(x, tambor(True) * (1 if combate else 0.7), t0 + seg(k * BEAT / 4))
            if combate and k % 4 == 2: mezclar(x, tambor(False) * 0.6, t0 + seg(k * BEAT / 4))
    x = reverb(x, 2.0, 0.25, 3000, False)
    y = x[:L].copy(); y[:seg(2)] += x[L:L + seg(2)]   # cola al inicio para que el loop no corte
    return y
guardar('musica_tension', musica(16, False), 2)
guardar('musica_combate', musica(16, True), 2)
