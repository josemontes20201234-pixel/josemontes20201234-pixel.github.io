#!/bin/bash
# Prueba en un Android 14 de mentira: instala la app, toca el ícono y revisa que abra la caja a pantalla completa.
set -x; mkdir -p fotos; export ANDROID_AVD_HOME=$HOME/.android/avd; mkdir -p $ANDROID_AVD_HOME
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules; sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
S=$ANDROID_HOME; B=$S/cmdline-tools/latest/bin; IMG="system-images;android-34;google_apis;x86_64"
yes | $B/sdkmanager "$IMG" emulator platform-tools >/dev/null
echo no | $B/avdmanager create avd -f -n p -k "$IMG" -d pixel_6; ls $ANDROID_AVD_HOME; df -h / | tail -1
$S/emulator/emulator -avd p -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -memory 4096 -partition-size 4096 >fotos/emu.log 2>&1 &
E=$!; sleep 20; kill -0 $E || { cat fotos/emu.log; exit 1; }
A=$S/platform-tools/adb; timeout 300 $A wait-for-device; timeout 300 bash -c "until [ \"\$($A shell getprop sys.boot_completed | tr -d '\r')\" = 1 ]; do sleep 3; done"; sleep 15
$A root; sleep 3
# Chrome sin su bienvenida. La segunda vez se le da por confirmada la página, como quedará al publicar assetlinks.json.
abrir() { $A shell "echo 'chrome --disable-fre --no-first-run $2' > /data/local/tmp/chrome-command-line; chmod 644 /data/local/tmp/chrome-command-line; am set-debug-app --persistent com.android.chrome; am force-stop com.android.chrome; am force-stop com.josemontes.piloto"
  $A shell monkey -p com.josemontes.piloto -c android.intent.category.LAUNCHER 1
  for n in 1 2 3 4 5 6 7 8; do sleep 12; $A shell uiautomator dump /sdcard/u.xml; $A pull /sdcard/u.xml fotos/$1.xml; grep -q 'Entrar con Google' fotos/$1.xml && break; done
  $A exec-out screencap -p > fotos/$1.png; $A shell dumpsys activity activities | grep -E "topResumedActivity|ResumedActivity|baseIntent|intent=\{" | head -20 > fotos/$1.txt; cat fotos/$1.txt; echo "== pantalla $1"; grep -oE '(text|content-desc|resource-id)="[^"]+"' fotos/$1.xml | sort -u | head -60; $A shell dumpsys package com.android.chrome | grep -m1 versionName; }
$A install -r piloto/app/build/outputs/apk/debug/app-debug.apk || exit 1
abrir sin-confirmar ""
abrir confirmada '--disable-digital-asset-link-verification-for-url=https://josemontes20201234-pixel.github.io'
grep -q "Entrar con Google" fotos/confirmada.xml || { echo "::error::no abrió la caja"; exit 1; }
grep -q "id/url_bar" fotos/confirmada.xml && { echo "::error::se ve la barra del navegador"; exit 1; }
echo "BIEN: abre la caja sin la barra del navegador"
set +x
# ---------- Junto a la app Tarjeta Meraki ----------
TM=io.github.josemontes20201234_pixel.twa; PI=com.josemontes.piloto; H=josemontes20201234-pixel.github.io; L=https://$H/meraki-piloto/
casa() { $A shell input keyevent 3 >/dev/null; sleep 3; }
icono() { $A shell monkey -p $1 -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
que() { local r=nada; for n in 1 2 3 4 5; do sleep 8; $A shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; $A shell cat /sdcard/u.xml > fotos/u.xml 2>/dev/null
    if grep -q "Panel de tarjetas" fotos/u.xml; then r=TARJETA; break; elif grep -q "Solo esa cuenta puede ver la caja" fotos/u.xml; then r=PILOTO; break; fi; done
    local d=$($A shell dumpsys activity activities | grep -m1 -A40 "topResumedActivity\|ResumedActivity" | grep -oE "A=[0-9]+:[a-zA-Z0-9_.]+" | head -1); echo "RESULTADO $1: se ve $r · ventana de ${d:-?}"; }
limpio() { $A shell am force-stop $TM; $A shell am force-stop $PI; $A shell am force-stop com.android.chrome; casa; }
$A install -r piloto/pruebas/tarjeta/build/outputs/apk/debug/tarjeta-debug.apk
$A shell pm set-app-links --package $TM 2 $H; limpio
icono $TM; que "1 ícono de Tarjeta, recién instalada"
casa; $A shell am start -a android.intent.action.VIEW -d $L -p $TM >/dev/null; que "2 enlace de Piloto abierto dentro de Tarjeta"
node -e '
const {execSync}=require("child_process");execSync(process.argv[1]+" forward tcp:9333 localabstract:chrome_devtools_remote");
fetch("http://127.0.0.1:9333/json").then(r=>r.json()).then(l=>{for(const p of l.filter(p=>p.type==="page"&&/github/.test(p.url))){const w=new WebSocket(p.webSocketDebuggerUrl);w.onopen=()=>w.send(JSON.stringify({id:1,method:"Runtime.evaluate",params:{expression:"document.referrer+\" | \"+location.href+\" | \"+matchMedia(\"(display-mode: standalone)\").matches"}}));w.onmessage=m=>{console.log("REFERRER",JSON.parse(m.data).result?.result?.value);w.close()}}}).catch(e=>console.log("REFERRER error",e.message));setTimeout(()=>process.exit(),6000)' $A
casa; icono $TM; que "3 ícono de Tarjeta después de ese enlace"
casa; $A shell am force-stop com.android.chrome; icono $TM; que "4 igual, con Chrome cerrado antes"
$A shell am start -a android.intent.action.VIEW -d $L -p $TM >/dev/null; sleep 12; casa; $A shell am force-stop $TM; sleep 2; icono $TM; que "5 después de Forzar detención de Tarjeta"
$A shell am start -a android.intent.action.VIEW -d $L -p $TM >/dev/null; sleep 12; casa
for t in $($A shell dumpsys activity recents | grep -oE "Task\{[^}]*" | grep "$TM" | grep -oE "#[0-9]+" | tr -d '#' | sort -u); do $A shell am stack remove $t; done; sleep 2; icono $TM; que "6 después de cerrarla en recientes"
echo "--- quién abre el enlace de Piloto"
$A shell pm set-app-links --package $PI 1 $H; $A shell cmd package resolve-activity --brief -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d $L | tail -1 | sed 's/^/ENLACE sin el arreglo: /'
$A shell pm set-app-links --package $PI 2 $H; $A shell pm get-app-links $PI | tail -4
$A shell cmd package resolve-activity --brief -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d $L | tail -1 | sed 's/^/ENLACE con el arreglo, Tarjeta instalada DESPUÉS: /'
$A uninstall $PI >/dev/null; $A install piloto/app/build/outputs/apk/debug/app-debug.apk >/dev/null; $A shell pm set-app-links --package $PI 2 $H
for u in meraki-piloto/ index.html caja/ meraki/; do $A shell cmd package resolve-activity --brief -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d https://$H/$u | tail -1 | sed "s#^#ENLACE con el arreglo, Piloto instalada después (como en su teléfono), $u: #"; done
limpio; icono $TM; que "7 Tarjeta"; casa; $A shell am start -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d $L >/dev/null; que "8 enlace de Piloto, con el arreglo"
casa; icono $TM; que "9 ícono de Tarjeta después, con el arreglo"; casa; icono $PI; que "10 ícono de Piloto"; casa; icono $TM; que "11 otra vez Tarjeta"
exit 0
