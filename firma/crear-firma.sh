#!/usr/bin/env bash
# Crea la clave con la que se firma la app, la guarda en los secretos de GitHub y pide el APK.
# Se corre UNA sola vez, en tu computadora. Necesita gh (con sesión iniciada) y keytool o Docker.
#
#   firma/crear-firma.sh usuario/repositorio [otro/repositorio ...]
set -euo pipefail

[ $# -gt 0 ] || { echo "Uso: $0 usuario/repositorio [otro/repositorio ...]"; exit 1; }
DIR="${CARPETA:-$HOME/lista-domestica-firma}"
umask 077

command -v gh >/dev/null || { echo "Falta gh: https://cli.github.com"; exit 1; }
if [ -e "$DIR/firma.p12" ]; then
  echo "Ya hay una clave en $DIR. No la reemplazo: la app instalada no se podría actualizar más."; exit 1
fi
for REPO in "$@"; do
  SECRETOS="$(gh secret list --repo "$REPO")" || { echo "No puedo entrar a $REPO"; exit 1; }
  if grep -q '^FIRMA_BASE64' <<< "$SECRETOS"; then echo "$REPO ya tiene una clave. No la reemplazo."; exit 1; fi
done

mkdir -p "$DIR"
CLAVE="$(openssl rand -hex 24)"
export CLAVE
ARGS=(-genkeypair -storetype PKCS12 -alias lista-domestica -keyalg RSA -keysize 4096 -validity 18250
  -dname "CN=Lista Domestica" -storepass:env CLAVE -keypass:env CLAVE)
if command -v keytool >/dev/null; then
  keytool "${ARGS[@]}" -keystore "$DIR/firma.p12"
else
  docker run --rm --user "$(id -u):$(id -g)" -e CLAVE -v "$DIR:/firma" eclipse-temurin:17 \
    keytool "${ARGS[@]}" -keystore /firma/firma.p12
fi
printf '%s\n' "$CLAVE" > "$DIR/clave.txt"

for REPO in "$@"; do
  base64 < "$DIR/firma.p12" | tr -d '\n' | gh secret set FIRMA_BASE64 --repo "$REPO"
  printf '%s' "$CLAVE" | gh secret set FIRMA_CLAVE --repo "$REPO"
  gh workflow run apk.yml --repo "$REPO" --ref main
  echo "En unos minutos: https://github.com/$REPO/releases"
done

echo
echo "Listo. Guardá una copia de estos dos archivos fuera de esta computadora, por ejemplo en tu"
echo "gestor de contraseñas. Si se pierden, no vas a poder actualizar la app:"
echo "  $DIR/firma.p12"
echo "  $DIR/clave.txt"
echo
echo "Huella de la firma, para registrar la app en Firebase App Check (no es secreta):"
openssl pkcs12 -in "$DIR/firma.p12" -passin env:CLAVE -clcerts -nokeys 2>/dev/null \
  | openssl x509 -noout -fingerprint -sha256 | cut -d= -f2
