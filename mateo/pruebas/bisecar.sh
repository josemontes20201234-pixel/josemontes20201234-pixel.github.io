#!/bin/bash
# TEMPORAL: abre Zeus con una sola variante del dibujo ($VARIANTE) en un emulador SIN internet, saca capturas,
# baja la pantalla y revisa que el emulador siga vivo. Sirve para saber qué pieza nueva rompe el GPU del emulador.
set -x
P=com.josemontes.mateo
APK=mateo/app/build/outputs/apk/debug/app-debug.apk
adb wait-for-device
red() { adb shell dumpsys connectivity | grep -m1 "Active default network" | tr -d '\r'; }
sin_red() { case "$(red)" in *"network: none"*) return 0;; esac; return 1; }
for i in $(seq 1 30); do antes=$(red); case "$antes" in *"network: "[0-9]*) break;; esac; sleep 3; done
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
for i in 1 2 3 4 5 6; do sleep 3; sin_red && break; done
sin_red || { echo "FALLA: el emulador sigue con internet; por seguridad no se abre la app"; exit 1; }
# El emulador de GitHub descompone el dibujo con Vulkan (pasa hasta con la 1.0.6): las apps dibujan con OpenGL.
adb shell setprop debug.hwui.renderer skiagl
adb shell getprop debug.hwui.renderer
adb install -r -g "$APK" || exit 1
case "$VARIANTE" in
  vidrio) EXTRA='<string name="estilo">vidrio</string>';;
  base)   EXTRA='<string name="estilo">hud</string><boolean name="prueba_sin_fondo" value="true" /><boolean name="prueba_sin_marcos" value="true" />';;
  fondo)  EXTRA='<string name="estilo">hud</string><boolean name="prueba_sin_marcos" value="true" />';;
  marcos) EXTRA='<string name="estilo">hud</string><boolean name="prueba_sin_fondo" value="true" />';;
  hud)    EXTRA='<string name="estilo">hud</string>';;
  cabina) EXTRA='<string name="estilo">cabina</string>';;
  holo)   EXTRA='<string name="estilo">holo</string>';;
esac
cat > /tmp/mateo.xml <<EOX
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="clave">0123456789abcdef0123456789abcdef0123456789abcdef</string>
    <boolean name="vinculado" value="true" />
    <boolean name="estilo_elegido" value="true" />
    $EXTRA
    <string name="agenda">{&quot;citas&quot;:[],&quot;cumple&quot;:[],&quot;toca&quot;:[],&quot;bajo&quot;:[],&quot;fiados&quot;:12,&quot;hoy&quot;:{&quot;vendido&quot;:18.5,&quot;cobros&quot;:4,&quot;gastado&quot;:2.25},&quot;mes&quot;:{&quot;vendido&quot;:420.5,&quot;gastado&quot;:180},&quot;gastado&quot;:0.09,&quot;limite&quot;:3}</string>
</map>
EOX
adb push /tmp/mateo.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
adb shell run-as $P mkdir -p shared_prefs
adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
python3 -c "import PIL" 2>/dev/null || pip3 install -q pillow >/dev/null 2>&1 || pip3 install -q --break-system-packages pillow >/dev/null 2>&1
foto() { adb exec-out screencap -p > /tmp/$1.png && python3 -c "import sys; from PIL import Image; im = Image.open(sys.argv[1]).convert('RGB'); im.save(sys.argv[2], quality=80)" /tmp/$1.png /tmp/$1.jpg && echo "CAPTURA_$1_INICIO" && base64 /tmp/$1.jpg && echo "CAPTURA_$1_FIN"; }
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 8
sin_red || { echo "FALLA: volvió el internet"; adb shell am force-stop $P; exit 1; }
foto "${VARIANTE}_arriba"
adb shell input swipe 160 512 160 128 500; sleep 3
adb get-state >/dev/null 2>&1 || { echo "RESULTADO $VARIANTE: el emulador se cayó al bajar"; exit 1; }
foto "${VARIANTE}_abajo"
adb logcat -d | grep -iE "AndroidRuntime|OpenGLRenderer|HWUI|zeus|$P" | tail -40
echo "RESULTADO $VARIANTE: el emulador sigue vivo"
