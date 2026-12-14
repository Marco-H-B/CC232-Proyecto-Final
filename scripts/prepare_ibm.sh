#!/usr/bin/env bash
# CC-232 G02 - Convierte el CSV crudo de IBM al formato del proyecto (data/external).
# Particiones fijas (ver data/SOURCES.md): calibración 2022/09/02 12:00 y evaluación 2022/09/09 12:00.
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f data/raw/HI-Small_Trans.csv ]] || { echo "falta data/raw/HI-Small_Trans.csv: ejecute scripts/get_ibm.sh" >&2; exit 2; }
mkdir -p out
javac --release 17 -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main import-ibm --raw data/raw/HI-Small_Trans.csv --output data/external
