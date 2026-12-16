#!/bin/bash
# Prueba de humo antes de publicar: instala Zeus en un emulador Android 14, lo abre de varias formas y falla
# si la app se cierra, si hay un error en el registro o si los trabajos en segundo plano no quedaron programados.
# Solo usa datos de prueba inventados; el servidor responde «No autorizado» a la clave falsa.
set -x
FALLO=0
# Ningún comando de adb puede quedarse esperando para siempre (si el emulador se cae, «adb logcat» espera el dispositivo sin fin)
ADB_BIN=$(type -P adb)
adb() { timeout 120 "$ADB_BIN" "$@"; }
revisar() { # $1 = nombre del caso
  sleep 1
  # el emulador de GitHub a veces se cae solo (pasa hasta con versiones viejas): eso no es una falla de la app
  adb get-state >/dev/null 2>&1 || { echo "EMULADOR CAÍDO en $1: se cayó el emulador de pruebas, no la app"; exit 3; }
  sin_red || { echo "FALLA en $1: volvió el internet; se cierra la app y se para la prueba"; adb shell am force-stop $P; exit 1; }
  adb shell pidof $P >/dev/null || { echo "FALLA en $1: la app no está corriendo"; FALLO=1; }
  local c; c=$(adb logcat -d -b crash)
  [ -n "$c" ] && { echo "FALLA en $1: hubo un error"; echo "$c"; FALLO=1; }
}
P=com.josemontes.mateo
APK=mateo/app/build/outputs/apk/debug/app-debug.apk
adb wait-for-device
adb shell getprop ro.build.version.sdk

# La prueba nunca habla con el servidor de verdad: sin internet, la app no puede vincularse en lugar del teléfono
# de Jose ni gastar nada. Se mira la red que Android les da a las apps: antes debe haber una y después ninguna.
red() { adb shell dumpsys connectivity | grep -m1 "Active default network" | tr -d '\r'; }
sin_red() { case "$(red)" in *"network: none"*) return 0;; esac; return 1; }
for i in $(seq 1 30); do antes=$(red); case "$antes" in *"network: "[0-9]*) break;; esac; sleep 3; done
echo "Red antes: $antes"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
for i in 1 2 3 4 5 6; do sleep 3; sin_red && break; done
echo "Red después: $(red)"
sin_red || { echo "FALLA: el emulador sigue con internet; por seguridad no se abre la app"; exit 1; }
echo "Emulador sin internet: listo para probar"

# El emulador de GitHub descompone el dibujo con Vulkan (desde dic. 2026 pasa hasta con la 1.0.6): que dibuje con OpenGL.
# Solo cambia el emulador de prueba; el teléfono de Jose dibuja como siempre.
adb shell setprop debug.hwui.renderer skiagl
adb install -r -g "$APK" || exit 1

echo "=== CASO 1: primera vez, sin vincular ==="
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 12
revisar "caso 1"

echo "=== CASO 2: como el telefono de Jose (vinculado y con agenda guardada) ==="
adb shell am force-stop $P
T1=$(( ($(date +%s) + 7200) * 1000 ))
T2=$(( ($(date +%s) + 10800) * 1000 ))
cat > /tmp/mateo.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="clave">0123456789abcdef0123456789abcdef0123456789abcdef</string>
    <boolean name="vinculado" value="true" />
    <boolean name="estilo_elegido" value="true" />
    <string name="recordatorios">[{&quot;id&quot;:1,&quot;t&quot;:$T2,&quot;texto&quot;:&quot;Comprar navajas&quot;}]</string>
    <int name="recordatorio_sig" value="2" />
    <int name="bx" value="900" />
    <int name="by" value="800" />
    <string name="agenda">{&quot;citas&quot;:[{&quot;t&quot;:$T1,&quot;nombre&quot;:&quot;Ana Prueba&quot;,&quot;tel&quot;:&quot;7000-0000&quot;,&quot;servicio&quot;:&quot;Corte&quot;}],&quot;cumple&quot;:[{&quot;nombre&quot;:&quot;Beto Prueba&quot;,&quot;tel&quot;:&quot;&quot;}],&quot;toca&quot;:[{&quot;nombre&quot;:&quot;Carlos Prueba&quot;,&quot;tel&quot;:&quot;7000-0001&quot;,&quot;dias&quot;:29}],&quot;bajo&quot;:[{&quot;n&quot;:&quot;Cafe&quot;,&quot;stock&quot;:-10}],&quot;fiados&quot;:12,&quot;hoy&quot;:{&quot;vendido&quot;:18.5,&quot;cobros&quot;:4,&quot;gastado&quot;:2.25},&quot;mes&quot;:{&quot;vendido&quot;:420.5,&quot;gastado&quot;:180},&quot;programa&quot;:{&quot;meta&quot;:8,&quot;premio&quot;:&quot;corte gratis&quot;},&quot;premios&quot;:[{&quot;nombre&quot;:&quot;Rosa Prueba&quot;,&quot;tel&quot;:&quot;7000-0002&quot;,&quot;sellos&quot;:8}],&quot;gastado&quot;:0.09,&quot;limite&quot;:3}</string>
</map>
EOF
adb push /tmp/mateo.xml /data/local/tmp/mateo.xml
adb shell chmod 644 /data/local/tmp/mateo.xml
adb shell run-as $P mkdir -p shared_prefs
adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
adb shell run-as $P ls -la shared_prefs
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 15
revisar "caso 2"

tam=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); AN=${tam%x*}; AL=${tam#*x}
bajar() { adb shell input swipe $((AN / 2)) $((AL * 4 / 5)) $((AN / 2)) $((AL / 5)) 500; sleep 2; }
foto() { adb exec-out screencap -p > /tmp/$1.png && achicar /tmp/$1.png /tmp/$1.jpg && echo "CAPTURA_$1_INICIO" && base64 /tmp/$1.jpg && echo "CAPTURA_$1_FIN"; }
if [ "${CAPTURAS:-0}" = "1" ]; then
  achicar() { # $1 png -> $2 jpg más liviano
    if command -v ffmpeg >/dev/null; then ffmpeg -loglevel error -y -i "$1" -vf "scale=iw*0.4:-1" -q:v 5 "$2"; return; fi
    python3 -c "import PIL" 2>/dev/null || pip3 install -q pillow >/dev/null 2>&1 || pip3 install -q --break-system-packages pillow >/dev/null 2>&1
    python3 -c "import sys; from PIL import Image; im = Image.open(sys.argv[1]).convert('RGB'); im = im.resize((im.width * 2 // 5, im.height * 2 // 5)); im.save(sys.argv[2], quality=72)" "$1" "$2"
  }
  foto arriba
  bajar; foto medio
  bajar; foto abajo
  bajar; foto final
  # el menú lateral abierto (se toca el logo de arriba a la izquierda) y se cierra con «atrás»
  DEN=$(adb shell wm density | grep -o '[0-9]*' | tail -1)
  adb shell input swipe $((AN / 2)) $((AL / 5)) $((AN / 2)) $((AL * 4 / 5)) 300; adb shell input swipe $((AN / 2)) $((AL / 5)) $((AN / 2)) $((AL * 4 / 5)) 300; sleep 1
  adb shell input tap $((39 * DEN / 160)) $((42 * DEN / 160)); sleep 2; foto menu
  adb shell input keyevent 4; sleep 1
  # la misma pantalla con otra paleta (Neón JARVIS)
  adb shell am force-stop $P
  sed 's#<boolean name="vinculado" value="true" />#<boolean name="vinculado" value="true" />\n    <string name="paleta">neon</string>#' /tmp/mateo.xml > /tmp/mateo2.xml
  adb push /tmp/mateo2.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
  adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
  adb logcat -c
  adb shell am start -W -n $P/.MainActivity
  sleep 10
  foto neon
  revisar "otra paleta"
  adb shell am force-stop $P
  adb push /tmp/mateo.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
  adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
fi

echo "=== CASO 5: cada estilo abre bien y el selector de la primera vez ==="
poner_prefs() { # $1 = lo que se agrega después de «vinculado»
  sed "s#<boolean name=\"vinculado\" value=\"true\" />#<boolean name=\"vinculado\" value=\"true\" />$1#" /tmp/mateo.xml > /tmp/mateo_e.xml
  adb shell am force-stop $P
  adb push /tmp/mateo_e.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
  adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
}
# Sin animaciones: el emulador de GitHub se cae con el holograma animado (se cae el emulador, no la app).
# Las animaciones se prueban en las fotos de Robolectric (CapturasTest.conAnimaciones).
for e in hud cabina holo vidrio; do
  poner_prefs "<string name=\"estilo\">$e</string>"
  adb logcat -c
  adb shell am start -W -n $P/.MainActivity
  sleep 7
  [ "${CAPTURAS:-0}" = "1" ] && { foto "estilo_$e"; bajar; foto "estilo_${e}_abajo"; }
  revisar "estilo $e"
done
# la primera vez: el selector de estilos (sin «estilo_elegido»)
sed '/estilo_elegido/d' /tmp/mateo.xml > /tmp/mateo_s.xml
adb shell am force-stop $P
adb push /tmp/mateo_s.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 7
[ "${CAPTURAS:-0}" = "1" ] && { foto selector; bajar; foto selector_abajo; }
revisar "selector de estilos"
adb shell settings put global animator_duration_scale 0
adb shell am force-stop $P
adb push /tmp/mateo.xml /data/local/tmp/mateo.xml && adb shell chmod 644 /data/local/tmp/mateo.xml
adb shell run-as $P cp /data/local/tmp/mateo.xml shared_prefs/mateo.xml

echo "=== CASO 6: el widget está registrado y el micrófono del widget abre Zeus escuchando ==="
# dumpsys escribe el nombre completo (com.josemontes.mateo/com.josemontes.mateo.ZeusWidget), no el corto con punto
W=$(adb shell dumpsys appwidget | tr -d '\r' | grep -m1 "com.josemontes.mateo/.*ZeusWidget")
if [ -n "$W" ]; then echo "Widget registrado: $(echo "$W" | sed 's/^ *//')"
else
  echo "FALLA: el widget de Zeus no aparece en la lista de widgets"
  adb shell dumpsys appwidget | tr -d '\r' | grep -i -m8 "provider\|mateo"
  adb logcat -d | grep -i -m10 "appwidget"
  FALLO=1
fi
adb logcat -c
adb shell am start -W -n $P/.MainActivity --es accion escuchar
sleep 6
revisar "abrir desde el micrófono del widget"

echo "=== CASO 7: acceso a notificaciones (WhatsApp): Zeus queda como lector y no se cae con notificaciones de otras apps ==="
adb shell cmd notification allow_listener $P/$P.Notis
sleep 4
L=$(adb shell dumpsys notification | tr -d '\r' | grep -m3 "mateo.*Notis")
if [ -n "$L" ]; then echo "Lector de notificaciones: $(echo "$L" | head -1 | sed 's/^ *//')"
else echo "FALLA: Zeus no quedó como lector de notificaciones"; adb shell dumpsys notification | tr -d '\r' | grep -i -m8 "listener"; FALLO=1; fi
adb logcat -c
adb shell cmd notification post -t "Prueba" zeus_prueba "Hola desde la prueba (no es WhatsApp)"
adb shell am start -W -n $P/.MainActivity
sleep 6
revisar "con acceso a notificaciones"
adb shell cmd notification disallow_listener $P/$P.Notis

echo "=== CASO 8: control del teléfono (accesibilidad): el servicio arranca y «abrí Contacts» abre otra app sin el cerebro ==="
adb logcat -c
adb shell settings put secure enabled_accessibility_services $P/$P.Control
adb shell settings put secure accessibility_enabled 1
sleep 5
A=$(adb shell dumpsys accessibility | tr -d '\r' | grep -m2 "mateo.*Control")
if [ -n "$A" ]; then echo "Servicio de accesibilidad: $(echo "$A" | head -1 | sed 's/^ *//' | cut -c1-200)"
else echo "FALLA: el control del teléfono no quedó activo"; adb shell dumpsys accessibility | tr -d '\r' | grep -i -m10 "service\|bound"; FALLO=1; fi
adb shell am start -W -n $P/.MainActivity
sleep 5
revisar "con el control activado"
adb shell am start -W -n $P/.MainActivity --es accion orden --es texto "'abri Contacts'"
sleep 6
F=$(adb shell dumpsys activity activities | tr -d '\r' | grep -m1 -E "mResumedActivity|ResumedActivity")
echo "Al frente: $F"
case "$F" in *contacts*|*Contacts*) echo "El control abrió Contactos ✓";; *) echo "FALLA: «abrí Contacts» no abrió Contactos"; FALLO=1;;esac
adb shell pidof $P >/dev/null || { echo "FALLA: Zeus se cerró con el control activado"; FALLO=1; }
c=$(adb logcat -d -b crash); [ -n "$c" ] && { echo "FALLA: hubo un error con el control"; echo "$c"; FALLO=1; }
adb shell settings delete secure enabled_accessibility_services
adb shell settings put secure accessibility_enabled 0

echo "=== CASO 3: reinstalar encima (como la actualizacion) y abrir ==="
adb logcat -c
adb install -r "$APK"
sleep 6
adb shell am start -W -n $P/.MainActivity
sleep 12
revisar "caso 3"

echo "=== CASO 4: trabajos en segundo plano ==="
adb logcat -c
o=$(adb shell cmd jobscheduler run -f $P 77); echo "$o"
case "$o" in *"Could not find"*) echo "FALLA: la revisión de cada media hora no quedó programada"; FALLO=1;; esac
sleep 10
adb shell am start -W -n $P/.MainActivity
sleep 4
revisar "caso 4 (revisión en segundo plano)"

echo "=== ALARMAS ==="
adb shell dumpsys alarm | grep -B1 -A4 "$P" | head -40
echo "=== REGISTRO ==="
adb logcat -d | grep -iE "AndroidRuntime|$P|zeus" | tail -80
adb shell dumpsys alarm | grep -q "com.josemontes.mateo.ZEUS_MANANA" || { echo "FALLA: no quedó la alarma del resumen"; FALLO=1; }
adb shell dumpsys alarm | grep -q "com.josemontes.mateo.ZEUS_CIERRE" || { echo "FALLA: no quedó la alarma del cierre del día"; FALLO=1; }
adb shell dumpsys alarm | grep -q "com.josemontes.mateo.ZEUS_RECORDATORIO" || { echo "FALLA: no quedó la alarma del recordatorio de prueba"; FALLO=1; }
echo "RESULTADO: $([ $FALLO -eq 0 ] && echo 'todo bien' || echo 'hubo fallas')"
exit $FALLO
