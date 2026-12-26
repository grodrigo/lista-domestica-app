#!/usr/bin/env bash
# Pone un proyecto Firebase inventado, con el applicationId que tenga la app, para compilar las pruebas.
set -euo pipefail
ID="$(sed -n 's/.*applicationId = "\(.*\)".*/\1/p' app/build.gradle.kts)"
sed "s/ar\.com\.listadomestica/$ID/" firebase/google-services.prueba.json > "${1:-.}/app/google-services.json"
