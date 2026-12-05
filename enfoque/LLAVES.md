# Firma de la app

La llave (`*-2026.jks`) está cifrada con AES-256. Su contraseña **no** está en este repositorio:
vive en los secretos de GitHub Actions (`LAUNCHER_KEY_PASSWORD` para Launcher y Panel,
`ENFOQUE_KEY_PASSWORD` para Enfoque). Respaldo: Google Drive › Apps Meraki › Llaves-apps-Meraki-2026.zip.

Las llaves anteriores (`meraki-launcher.jks`, `meraki-enfoque.jks`) quedaron retiradas el 14 nov 2026
porque estaban públicas.

## Puente de la llave vieja a la nueva (desde la 1.0.4)

Las versiones 1.0.1 y 1.0.2 se firmaron con la llave vieja, así que Android no dejaba instalar la 1.0.3
encima (error `failureConflict`). Desde la 1.0.4, cada APK va firmada con la llave nueva más
`app/enfoque-rotacion.lineage`, la prueba de rotación (APK Signature Scheme v3) en la que la llave vieja da
fe de la nueva. Con eso, la app instalada con la llave vieja se actualiza sin perder sus datos, y después
Android ya no acepta APKs firmadas solo con la llave vieja. El archivo `.lineage` no es secreto: solo trae
certificados y firmas. La firma la hace `.github/scripts/enfoque-firmar.sh`.

La prueba se creó una sola vez el 5 dic 2026 con el flujo `enfoque-puente.yml`, que además la probó en un
emulador con Android 14 (la 1.0.2 se actualizó sin perder datos y una APK firmada solo con la llave vieja
fue rechazada). Ese flujo se borró después de usarlo; queda en el historial (commit 3269646).
