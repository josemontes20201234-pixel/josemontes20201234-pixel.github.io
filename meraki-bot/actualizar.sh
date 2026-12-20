#!/usr/bin/env bash
# Actualiza Meraki Control desde GitHub y, si algo falla, vuelve a la versión anterior.
# Lo arranca /actualizar en Telegram, o se corre a mano: ./actualizar.sh
set -u
DIR="$(cd "$(dirname "$0")" && pwd)"
REPO="josemontes20201234-pixel/josemontes20201234-pixel.github.io"
CARPETA="meraki-bot"
SERVICIO="meraki-bot"
# Repositorio privado: se lee con la llave de solo lectura del servidor (~/.ssh/meraki_deploy, alias github-meraki).
PRIVADO="${PRIVADO_URL:-git@github-meraki:josemontes20201234-pixel/meraki-control.git}"
CODIGO="${CODIGO_DIR:-$HOME/meraki-codigo}"
export GIT_SSH_COMMAND="ssh -o BatchMode=yes -o StrictHostKeyChecking=yes -o ConnectTimeout=20"
cd "$DIR" || exit 1

exec 9>"$DIR/.actualizar.lock"
flock -n 9 || { echo "Ya hay una actualización corriendo."; exit 0; }

avisar() {
  echo "$1"
  local token dueno
  token="$(grep -m1 '^BOT_TOKEN=' .env 2>/dev/null | cut -d= -f2- | tr -d '"'"'"' ')"
  dueno="$(tr -dc '0-9' < owner.txt 2>/dev/null)"
  [ -n "$token" ] && [ -n "$dueno" ] || return 0
  # El token va por la entrada estándar, no en la línea de comandos.
  printf 'url = "https://api.telegram.org/bot%s/sendMessage"\n' "$token" |
    curl -s -m 20 -K - --data-urlencode "chat_id=$dueno" --data-urlencode "text=$1" -o /dev/null || true
}

bajar() { # bajar ARCHIVO DESTINO
  curl -fsS -m 60 -H "Accept: application/vnd.github.raw" \
    "https://api.github.com/repos/$REPO/contents/$CARPETA/$1?ref=main" -o "$2"
}

bajar_privado() {
  [ -f "$HOME/.ssh/meraki_deploy" ] || return 1
  if [ -d "$CODIGO/.git" ]; then
    timeout 90 git -C "$CODIGO" fetch -q --depth 1 origin main 2>>"$T/git.txt" &&
      git -C "$CODIGO" reset -q --hard FETCH_HEAD 2>>"$T/git.txt" || return 1
  else
    rm -rf "$CODIGO"
    timeout 90 git clone -q --depth 1 --branch main "$PRIVADO" "$CODIGO" 2>>"$T/git.txt" || { rm -rf "$CODIGO"; return 1; }
  fi
  local f
  for f in bot.py actualizar.sh requirements.txt; do [ -f "$CODIGO/$f" ] && cp "$CODIGO/$f" "$T/$f"; done
  [ -s "$T/bot.py" ]
}

T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT

if bajar_privado; then
  FUENTE="tu repositorio privado"
  touch .fuente-privada
elif [ -f .fuente-privada ]; then
  # Una vez que el privado funcionó, nunca se vuelve a bajar de la carpeta pública.
  avisar "⚠️ No pude bajar la versión nueva de tu repositorio privado. El bot sigue igual. Detalle: $(tail -c 200 "$T/git.txt" 2>/dev/null)"
  exit 1
else
  FUENTE="GitHub"
  if ! bajar bot.py "$T/bot.py" || [ ! -s "$T/bot.py" ]; then
    avisar "⚠️ No pude bajar la versión nueva de GitHub. El bot sigue igual."; exit 1
  fi
  bajar actualizar.sh "$T/actualizar.sh" 2>/dev/null || true
  bajar requirements.txt "$T/requirements.txt" 2>/dev/null || true
fi

if cmp -s "$T/bot.py" bot.py; then
  [ -s "$T/actualizar.sh" ] && ! cmp -s "$T/actualizar.sh" actualizar.sh && bash -n "$T/actualizar.sh" &&
    chmod +x "$T/actualizar.sh" && mv "$T/actualizar.sh" actualizar.sh
  avisar "✅ Ya tenés la última versión del bot (revisé $FUENTE). No cambié nada."; exit 0
fi

if ! ./venv/bin/python -m py_compile "$T/bot.py" 2>"$T/error.txt"; then
  avisar "⚠️ La versión nueva tiene un error y no la instalé. El bot sigue con la de antes. Detalle: $(tail -c 300 "$T/error.txt")"
  exit 1
fi

if [ -s "$T/requirements.txt" ] && ! cmp -s "$T/requirements.txt" requirements.txt; then
  if ! ./venv/bin/pip install -q -r "$T/requirements.txt" >"$T/pip.txt" 2>&1; then
    avisar "⚠️ No pude instalar lo que pide la versión nueva. El bot sigue con la de antes. Detalle: $(tail -c 300 "$T/pip.txt")"
    exit 1
  fi
  cp "$T/requirements.txt" requirements.txt
fi

cp -p bot.py bot-anterior.py
cp "$T/bot.py" bot.py.nuevo && mv bot.py.nuevo bot.py

antes="$(systemctl show -p NRestarts --value "$SERVICIO" 2>/dev/null || echo 0)"
sudo -n systemctl restart "$SERVICIO"
sleep 25
ahora="$(systemctl show -p NRestarts --value "$SERVICIO" 2>/dev/null || echo 0)"

if systemctl is-active --quiet "$SERVICIO" && [ "$ahora" = "$antes" ]; then
  version="$(grep -m1 '^VERSION' bot.py | cut -d'"' -f2)"
  TZ=America/El_Salvador date '+%d/%m/%Y %I:%M %p' > ultima-actualizacion.txt
  [ -s "$T/actualizar.sh" ] && ! cmp -s "$T/actualizar.sh" actualizar.sh && bash -n "$T/actualizar.sh" &&
    chmod +x "$T/actualizar.sh" && mv "$T/actualizar.sh" actualizar.sh
  avisar "✅ Bot actualizado a la versión ${version:-nueva}, desde $FUENTE. Mandá /ayuda para ver lo que sabe."
  exit 0
fi

journalctl -u "$SERVICIO" -n 15 --no-pager > "$T/registro.txt" 2>/dev/null
cp -p bot-anterior.py bot.py
sudo -n systemctl restart "$SERVICIO"
sleep 10
if systemctl is-active --quiet "$SERVICIO"; then
  avisar "↩️ La versión nueva no arrancó bien, así que volví a la de antes. Todo sigue funcionando. Detalle: $(grep -m1 -iE 'error|exception' "$T/registro.txt" | tail -c 250)"
else
  avisar "🚨 La versión nueva falló y la de antes tampoco arrancó. Entrá a Termius y mandame lo que dice: systemctl status meraki-bot"
fi
exit 1
