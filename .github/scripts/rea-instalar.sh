#!/bin/bash
# Instala REA (github.com/morluto/rea, paquete oficial rea-agents) con sus motores gratis en el espacio de Claude (Linux):
#   - jadx + apktool para apps de Android (APK)
#   - Ghidra 12.2 (con Java 25) para programas de compu (.exe, .so, ELF)
#   - páginas web: con el Chrome de aquí (o el flujo rea-web.yml para páginas en línea)
# Uso: bash .github/scripts/rea-instalar.sh   (tarda unos 3 minutos; baja ~760 MB)
set -euo pipefail
B=/home/claude/rea
mkdir -p "$B/descargas" "$B/motores/jadx" "$B/motores/apktool"

npm install --global rea-agents@7.0.0 >/dev/null
echo "REA $(rea --version)"

cd "$B/descargas"
bajar() {   # dirección, archivo, SHA-256 esperado
  [ -f "$2" ] || curl -sSL --max-time 1800 -o "$2" "$1"
  echo "$3  $2" | sha256sum -c -
}
bajar https://github.com/1013503897/jadx-headless-mcp/releases/download/v0.8.0/jadx-headless-mcp-0.8.0-all.jar \
  jadx-headless-mcp-0.8.0-all.jar 4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372   # el que pide REA
bajar https://github.com/iBotPeaches/Apktool/releases/download/v3.0.3/apktool_3.0.3.jar \
  apktool_3.0.3.jar dbf930b076c6b9be08d57c449cacefc3bdd6b71ebd59b3066fc0e1f5b14f9423                 # apktool.org
bajar https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.4%2B7/OpenJDK25U-jdk_x64_linux_hotspot_25.0.4_7.tar.gz \
  OpenJDK25U-jdk_x64_linux_hotspot_25.0.4_7.tar.gz e58fcdcd637b25c03ca84cbbcefc70d11efb8f4b4cbd05decc9f661769d77f94  # Adoptium
# Ghidra 12.2 del release oficial de la NSA; huella tomada de la descarga del 4 dic 2026 (pesa 569712708 bytes)
bajar https://github.com/NationalSecurityAgency/ghidra/releases/download/Ghidra_12.2_build/ghidra_12.2_PUBLIC_20261016.zip \
  ghidra_12.2_PUBLIC_20261016.zip 2c2cd776db3c1f6a097ba418922378ac3649cadd5e844a6f5f088ae628a7be67

cd "$B/motores"
cp -f "$B/descargas/jadx-headless-mcp-0.8.0-all.jar" jadx/
cp -f "$B/descargas/apktool_3.0.3.jar" apktool/apktool.jar
[ -d jdk-25 ] || { tar -xzf "$B/descargas/OpenJDK25U-jdk_x64_linux_hotspot_25.0.4_7.tar.gz" && mv jdk-25.0.4+7 jdk-25; }
[ -d ghidra_12.2_PUBLIC ] || unzip -q "$B/descargas/ghidra_12.2_PUBLIC_20261016.zip"
cat > apktool/apktool <<EOF
#!/bin/sh
exec $B/motores/jdk-25/bin/java -Xmx2g -Duser.language=en -jar $B/motores/apktool/apktool.jar "\$@"
EOF
chmod +x apktool/apktool

cat > "$B/entorno.sh" <<EOF
export JAVA_HOME=$B/motores/jdk-25
export REA_APKTOOL_COMMAND=$B/motores/apktool/apktool
EOF
grep -q "rea/entorno.sh" ~/.bashrc 2>/dev/null || echo "[ -f $B/entorno.sh ] && . $B/entorno.sh" >> ~/.bashrc
. "$B/entorno.sh"
rea config --set JAVA_HOME="$B/motores/jdk-25" \
  --set REA_JADX_MCP_JAR="$B/motores/jadx/jadx-headless-mcp-0.8.0-all.jar" \
  --set GHIDRA_INSTALL_DIR="$B/motores/ghidra_12.2_PUBLIC" >/dev/null
rea doctor --format json 2>/dev/null | python3 -c "
import json, sys
j = json.load(sys.stdin)
for p in j.get('providerInspections', []):
    print(p['id'] + ':', 'listo' if p.get('available') else 'no')
" || true
echo "apktool: $(rea inspect-apktool-client --format json 2>/dev/null | python3 -c 'import json,sys; print(json.load(sys.stdin)["provider"]["version"])' || echo no)"
