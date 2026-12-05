#!/usr/bin/env bash
# Firma la APK de Meraki Enfoque con la llave nueva (meraki-enfoque-2026.jks) más la prueba de
# rotación enfoque-rotacion.lineage, en la que la llave vieja (retirada el 14 nov 2026 por estar
# pública) da fe de la nueva. Así Android deja instalar esta versión encima de una firmada con la
# llave vieja sin borrar los datos, y después ya no acepta APKs firmadas solo con la llave vieja.
#
# Uso: bash .github/scripts/enfoque-firmar.sh entrada.apk salida.apk
# Necesita ENFOQUE_KEY_PASSWORD y el Android SDK del runner (ANDROID_HOME).
set -euo pipefail
ENTRADA="$1"
SALIDA="$2"
LINAJE=enfoque/app/enfoque-rotacion.lineage
if [ ! -s "$LINAJE" ]; then
  echo "::error::Falta $LINAJE (la prueba de rotación de la llave vieja a la nueva)"
  exit 1
fi
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
"$BT/apksigner" sign \
  --ks enfoque/app/meraki-enfoque-2026.jks --ks-key-alias meraki \
  --ks-pass env:ENFOQUE_KEY_PASSWORD --key-pass env:ENFOQUE_KEY_PASSWORD \
  --lineage "$LINAJE" --rotation-min-sdk-version 28 \
  --v1-signing-enabled false --v2-signing-enabled false \
  --v3-signing-enabled true --v4-signing-enabled false \
  --out "$SALIDA" "$ENTRADA"
echo "== Verificación de la firma"
"$BT/apksigner" verify -v --print-certs "$SALIDA" | grep -E "^Verifie|Number of signers|certificate SHA-256"
echo "== Linaje dentro de la APK"
"$BT/apksigner" lineage --in "$SALIDA" --print-certs -v
