#!/usr/bin/env bash
# CC-232 G02 - Compila y ejecuta las pruebas.
# Uso: ./test.sh               todas (S01..S13, CS166A/B/C, BORDES)
#      ./test.sh --case S07    una sola
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out
javac --release 17 -encoding UTF-8 -d out $(find src tests -name '*.java')
java -cp out Tests "$@"
