#!/usr/bin/env bash
# Crea la clave con la que se firma la app y la deja, junto con la configuración de Firebase si hay,
# en un solo archivo de texto. Se corre UNA sola vez. Necesita keytool (viene con Java).
#
#   firma/crear-firma.sh carpeta-de-salida [google-services.json]
#
# El contenido de publicacion.txt se pega en GitHub: Settings > Secrets and variables > Actions >
# New repository secret, con el nombre PUBLICACION. Ese mismo archivo es la copia de seguridad.
set -euo pipefail

[ $# -ge 1 ] || { echo "Uso: $0 carpeta-de-salida [google-services.json]"; exit 1; }
SALIDA="$1/publicacion.txt"
[ ! -e "$SALIDA" ] || { echo "Ya existe $SALIDA. No la reemplazo: la app instalada no se podría actualizar más."; exit 1; }

umask 077
DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT
CLAVE="$(openssl rand -hex 24)"
export CLAVE

keytool -genkeypair -storetype PKCS12 -alias lista-domestica -keyalg RSA -keysize 4096 -validity 18250 \
  -dname "CN=Lista Domestica" -storepass:env CLAVE -keypass:env CLAVE -keystore "$DIR/firma.p12"
printf '%s\n' "$CLAVE" > "$DIR/clave.txt"
if [ -n "${2:-}" ]; then cp "$2" "$DIR/google-services.json"; fi

mkdir -p "$1"
tar -cz -C "$DIR" . | base64 | tr -d '\n' > "$SALIDA"

echo "Guardá una copia de $SALIDA en un lugar privado. Si se pierde, no vas a poder actualizar la app."
echo "Huella de la firma, para registrar la app en Firebase App Check (no es secreta):"
openssl pkcs12 -in "$DIR/firma.p12" -passin env:CLAVE -clcerts -nokeys 2>/dev/null \
  | openssl x509 -noout -fingerprint -sha256 | cut -d= -f2
