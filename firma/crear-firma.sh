#!/usr/bin/env bash
# Prepara lo que GitHub necesita para publicar la app: la clave de firma y, si hay, la configuración de
# Firebase. Queda todo en un solo archivo de texto, publicacion.txt. Necesita keytool (viene con Java).
#
#   firma/crear-firma.sh carpeta                         la primera vez, sin listas en vivo
#   firma/crear-firma.sh carpeta google-services.json    la primera vez, con listas en vivo
#
# Si la carpeta ya tiene un publicacion.txt, conserva la clave y solo agrega o cambia Firebase.
#
# El contenido se pega en GitHub: Settings > Secrets and variables > Actions > New repository secret, con
# el nombre PUBLICACION. Ese mismo archivo es la copia de seguridad: no va en el repositorio.
set -euo pipefail

[ $# -ge 1 ] || { echo "Uso: $0 carpeta [google-services.json]"; exit 1; }
SALIDA="$1/publicacion.txt"
FIREBASE="${2:-}"

umask 077
DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT

if [ -e "$SALIDA" ]; then
  [ -n "$FIREBASE" ] || { echo "Ya existe $SALIDA. No cambio la clave: la app instalada no se podría actualizar más."; exit 1; }
  base64 -d < "$SALIDA" | tar -xz -C "$DIR"
  echo "Conservo la clave que ya tenías."
else
  CLAVE="$(openssl rand -hex 24)" && printf '%s\n' "$CLAVE" > "$DIR/clave.txt"
  export CLAVE
  keytool -genkeypair -storetype PKCS12 -alias lista-domestica -keyalg RSA -keysize 4096 -validity 18250 \
    -dname "CN=Lista Domestica" -storepass:env CLAVE -keypass:env CLAVE -keystore "$DIR/firma.p12"
fi
CLAVE="$(cat "$DIR/clave.txt")"
export CLAVE
if [ -n "$FIREBASE" ]; then cp "$FIREBASE" "$DIR/google-services.json"; fi

mkdir -p "$1"
tar -cz -C "$DIR" . | base64 | tr -d '\n' > "$SALIDA.nuevo" && mv "$SALIDA.nuevo" "$SALIDA"

echo "Pegá el contenido de $SALIDA en el secreto PUBLICACION, y guardá una copia en un lugar privado."
echo "Si se pierde, no vas a poder actualizar la app."
echo "Huella de la firma, para registrar la app en Firebase App Check (no es secreta):"
openssl pkcs12 -in "$DIR/firma.p12" -passin env:CLAVE -clcerts -nokeys 2>/dev/null \
  | openssl x509 -noout -fingerprint -sha256 | cut -d= -f2
