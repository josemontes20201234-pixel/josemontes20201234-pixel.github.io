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
$A shell input keyevent 3; sleep 2; $A shell input swipe 500 1900 500 500; sleep 4; $A exec-out screencap -p > fotos/icono.png
grep -q "Entrar con Google" fotos/confirmada.xml || { echo "::error::no abrió la caja"; exit 1; }
grep -q "id/url_bar" fotos/confirmada.xml && { echo "::error::se ve la barra del navegador"; exit 1; }
echo "BIEN: abre la caja sin la barra del navegador"
