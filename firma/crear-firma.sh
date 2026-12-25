#!/usr/bin/env bash
# Crea la clave con la que se firma la app y la deja, junto con la configuración de Firebase, en un
# solo archivo de texto. Se corre UNA sola vez. Necesita keytool (viene con Java).
#
#   firma/crear-firma.sh google-services.json carpeta-de-salida
#
# El contenido de publicacion.txt se pega en GitHub: Settings > Secrets and variables > Actions >
# New repository secret, con el nombre PUBLICACION. Ese mismo archivo es la copia de seguridad.
set -euo pipefail

[ $# -eq 2 ] || { echo "Uso: $0 google-services.json carpeta-de-salida"; exit 1; }
SALIDA="$2/publicacion.txt"
[ ! -e "$SALIDA" ] || { echo "Ya existe $SALIDA. No la reemplazo: la app instalada no se podría actualizar más."; exit 1; }

umask 077
DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT
CLAVE="$(openssl rand -hex 24)"
export CLAVE

keytool -genkeypair -storetype PKCS12 -alias lista-domestica -keyalg RSA -keysize 4096 -validity 18250 \
  -dname "CN=Lista Domestica" -storepass:env CLAVE -keypass:env CLAVE -keystore "$DIR/firma.p12"
printf '%s\n' "$CLAVE" > "$DIR/clave.txt"
cp "$1" "$DIR/google-services.json"

mkdir -p "$2"
tar -cz -C "$DIR" firma.p12 clave.txt google-services.json | base64 | tr -d '\n' > "$SALIDA"

echo "Guardá una copia de $SALIDA en un lugar privado. Si se pierde, no vas a poder actualizar la app."
echo "Huella de la firma, para registrar la app en Firebase App Check (no es secreta):"
openssl pkcs12 -in "$DIR/firma.p12" -passin env:CLAVE -clcerts -nokeys 2>/dev/null \
  | openssl x509 -noout -fingerprint -sha256 | cut -d= -f2
