# Meraki Control

El bot de Telegram de Meraki Barbershop que vive en el servidor meraki-nube.

- `bot.py`: el bot. Solo le responde a su dueño (owner.txt en el servidor) y lee la Caja con una dirección de solo lectura.
- `actualizar.sh`: lo corre /actualizar. Baja esta carpeta, revisa que el bot nuevo compile, reinicia el servicio y, si no arranca bien, vuelve solo a la versión anterior.
- `requirements.txt`: lo que el bot necesita instalar.

Nada secreto vive aquí: el token, el dueño y la dirección de la Caja están solo en el servidor (.env y owner.txt).
