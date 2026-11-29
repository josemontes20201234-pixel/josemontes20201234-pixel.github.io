# Voces: meSpeak (español latino) + filtro de radio para el comandante y grito para enemigos
import subprocess, json, wave, numpy as np
from scipy import signal
SR = 32000; rng = np.random.default_rng(3)
def tts(texto, opc):
    subprocess.run(['node', '/tmp/tts/hablar.js', texto, '/tmp/_v.wav', json.dumps(opc)], check=True, capture_output=True)
    with wave.open('/tmp/_v.wav') as w: sr = w.getframerate(); x = np.frombuffer(w.readframes(w.getnframes()), '<i2').astype(float) / 32768
    return signal.resample_poly(x, SR, sr)
def bp(x, a, b): s = signal.butter(4, [a / (SR / 2), b / (SR / 2)], 'band', output='sos'); return signal.sosfilt(s, x)
def guardar(nombre, x):
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.9
    with wave.open('/tmp/_s.wav', 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', '/tmp/_s.wav', '-c:a', 'libvorbis', '-q:a', '2', 'recursos/sonidos/' + nombre + '.ogg'], check=True)
def radio(x):
    x = bp(x, 380, 3000); x = np.tanh(x * 4) * 0.6
    est = bp(rng.standard_normal(len(x)), 1000, 5000) * 0.03
    clic = lambda: bp(rng.standard_normal(int(0.06 * SR)), 800, 4000) * np.exp(-np.arange(int(0.06 * SR)) / (0.015 * SR)) * 0.5
    return np.concatenate([clic(), np.zeros(int(0.05 * SR)), x + est, np.zeros(int(0.05 * SR)), clic()])
def grito(x): x = bp(x, 180, 4500); return np.tanh(x * 3) * 0.8
RADIO = {
  'r_m0': 'Lobo, aquí Halcón. Hay hostiles en la zona marcada. Eliminalos a todos.',
  'r_m1': 'Lobo, tienen a un civil retenido. Sacalo vivo y traelo a la base.',
  'r_m2': 'Lobo, el helicóptero va en camino. Llegá al punto de extracción y resistí.',
  'r_ok': 'Buen trabajo, Lobo. Misión cumplida.',
  'r_aereo': 'Ataque aéreo disponible. Marcá el objetivo.',
  'r_aereo2': 'Ataque aéreo en camino. ¡Cubrite!',
  'r_caido': 'Lobo caído. Te reagrupamos en la base.',
  'r_rehen': 'Civil asegurado. Llevalo a la base.',
  'r_heli': 'El helicóptero aterrizó. ¡Subí ya!',
}
for k, t in RADIO.items(): guardar(k, radio(tts(t, {'speed': 150, 'pitch': 35, 'variant': 'm3', 'amplitude': 120})))
GRITOS = ['¡Allá está!', '¡Granada!', '¡Cúbranse!', '¡Me dieron!', '¡Recargando!', '¡Fuego, fuego!', '¡Rodéenlo!', '¡Hombre caído!', '¡Contacto!']
for i, t in enumerate(GRITOS):
    for v, (var, pit) in enumerate([('m1', 30), ('m5', 55)]):
        guardar('e%d_%d' % (i, v), grito(tts(t, {'speed': 190, 'pitch': pit, 'variant': var, 'amplitude': 150})))
