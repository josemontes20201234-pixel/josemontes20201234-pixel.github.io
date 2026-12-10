#!/bin/bash
# Diagnóstico temporal: instala Zeus en un emulador Android 14 y junta los errores. Solo datos de prueba inventados.
set -x
P=com.josemontes.mateo
APK=mateo/app/build/outputs/apk/debug/app-debug.apk
adb wait-for-device
adb shell getprop ro.build.version.sdk
adb install -r -g "$APK" || exit 1

echo "=== CASO 1: primera vez, sin vincular ==="
adb logcat -c
adb shell am start -W -n $P/.MainActivity
sleep 12
adb shell pidof $P || echo "CASO 1: LA APP NO ESTA CORRIENDO"
adb logcat -d -b crash

echo "=== CASO 2: como el telefono de Jose (vinculado y con agenda guardada) ==="
adb shell am force-stop $P
T1=$(( ($(date +%s) + 7200) * 1000 ))
cat > /tmp/mateo.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="clave">0123456789abcdef0123456789abcdef0123456789abcdef</string>
    <boolean name="vinculado" value="true" />
    <int name="bx" value="900" />
    <int name="by" value="800" />
    <string name="agenda">{&quot;citas&quot;:[{&quot;t&quot;:$T1,&quot;nombre&quot;:&quot;Ana Prueba&quot;,&quot;tel&quot;:&quot;7000-0000&quot;,&quot;servicio&quot;:&quot;Corte&quot;}],&quot;cumple&quot;:[{&quot;nombre&quot;:&quot;Beto Prueba&quot;,&quot;tel&quot;:&quot;&quot;}],&quot;toca&quot;:[{&quot;nombre&quot;:&quot;Carlos Prueba&quot;,&quot;tel&quot;:&quot;7000-0001&quot;,&quot;dias&quot;:29}],&quot;bajo&quot;:[{&quot;n&quot;:&quot;Cafe&quot;,&quot;stock&quot;:-10}],&quot;fiados&quot;:0,&quot;gastado&quot;:0.09,&quot;limite&quot;:3}</string>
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
adb shell pidof $P || echo "CASO 2: LA APP NO ESTA CORRIENDO"
adb logcat -d -b crash

echo "=== CASO 3: reinstalar encima (como la actualizacion) y abrir ==="
adb logcat -c
adb install -r "$APK"
sleep 6
adb shell am start -W -n $P/.MainActivity
sleep 12
adb shell pidof $P || echo "CASO 3: LA APP NO ESTA CORRIENDO"
adb logcat -d -b crash

echo "=== CASO 4: trabajos en segundo plano ==="
adb logcat -c
adb shell cmd jobscheduler run -f $P 77
sleep 10
adb shell cmd jobscheduler run -f $P 78
sleep 10
adb logcat -d -b crash

echo "=== ALARMAS ==="
adb shell dumpsys alarm | grep -B1 -A4 "$P" | head -40
echo "=== REGISTRO ==="
adb logcat -d | grep -iE "AndroidRuntime|$P|zeus" | tail -80
mkdir -p /tmp/salida && adb exec-out screencap -p > /tmp/salida/pantalla.png
