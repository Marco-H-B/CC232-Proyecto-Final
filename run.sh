#!/usr/bin/env bash
# CC-232 G02 - Compila y ejecuta el flujo completo (ingesta -> verificación -> alertas -> métricas).
# Uso: ./run.sh                                  (entrada data/demo, salida results/demo)
#      ./run.sh --input DIR --output DIR [--k 5 --theta 2 --rule act|sim|sketch ...]
set -euo pipefail
cd "$(dirname "$0")"
args=("$@")
[[ " ${args[*]-} " == *" --input "* ]] || args+=(--input data/demo --batch 10)
[[ " ${args[*]-} " == *" --output "* ]] || args+=(--output results/demo)
mkdir -p out
javac --release 17 -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main run "${args[@]}"
