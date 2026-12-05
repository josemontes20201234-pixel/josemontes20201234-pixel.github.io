#!/usr/bin/env bash
# Prueba en un emulador que la versión "puente" de Meraki Enfoque:
#   1) se instala encima de la 1.0.2 (firmada con la llave vieja),
#   2) sin borrar los datos de la app,
#   3) y que después una APK firmada solo con la llave vieja ya no puede reemplazarla.
# Uso: bash .github/scripts/enfoque-probar-puente.sh carpeta-con-las-apk
set -euo pipefail
D="$1"
P=com.josemontes.enfoque
adb wait-for-device
info() {
  adb shell dumpsys package "$P" | grep -E "versionCode=|versionName=|firstInstallTime=|lastUpdateTime=" | sed 's/^ *//' | sort -u || true
}

echo "== 1) Instalo la 1.0.2, firmada con la llave vieja"
adb install "$D/vieja.apk"
info

DATO=no
if adb root >/dev/null 2>&1; then
  sleep 3
  adb wait-for-device
  if adb shell "mkdir -p /data/data/$P/files && echo tareas-de-jose > /data/data/$P/files/prueba.txt"; then
    DATO=si
  fi
fi
echo "Dato de prueba guardado dentro de la app: $DATO"

echo "== 2) Instalo el puente encima, sin desinstalar"
adb install -r "$D/puente.apk"
info
PAQUETE=$(adb shell dumpsys package "$P")
if ! grep -q "versionCode=99 " <<<"$PAQUETE"; then
  echo "::error::La versión puente no quedó instalada"
  exit 1
fi
if [ "$DATO" = si ]; then
  CONTENIDO=$(adb shell cat "/data/data/$P/files/prueba.txt" || true)
  if grep -q tareas-de-jose <<<"$CONTENIDO"; then
    echo "Los datos siguen ahí ✔"
  else
    echo "::error::Se borraron los datos de la app"
    exit 1
  fi
fi

echo "== 3) Una APK firmada solo con la llave vieja ya no debe poder reemplazarla"
if adb install -r "$D/solo-vieja.apk"; then
  echo "::error::La llave vieja todavía puede reemplazar la app"
  exit 1
fi
echo "Rechazada, como debe ser ✔"
echo "Todo bien ✔"
