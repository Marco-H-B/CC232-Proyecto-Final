#!/usr/bin/env bash
# CC-232 G02 - Ejecuta una campaña experimental y guarda el CSV crudo y su log.
# Uso: ./benchmark.sh --profile principal --seeds data/seeds.csv --output results/raw/principal.csv
# Perfiles: calibracion, principal, cs166_calibracion, cs166, externa
#           (externa necesita data/external; ver scripts/prepare_ibm.sh)
set -euo pipefail
cd "$(dirname "$0")"
profile=""
prev=""
for a in "$@"; do
  [[ "$prev" == "--profile" ]] && profile="$a"
  prev="$a"
done
[[ -n "$profile" ]] || { echo "falta --profile" >&2; exit 2; }
sha="$(git rev-parse --short HEAD 2>/dev/null || echo sin-git)"
if [[ "$sha" != "sin-git" ]] && [[ -n "$(git status --porcelain -- src tests experiments data/seeds.csv)" ]]; then
  sha="$sha-dirty"
fi
mkdir -p out results/logs
javac --release 17 -encoding UTF-8 -d out $(find src -name '*.java')
{
  echo "# $(date -u +%Y-%m-%dT%H:%M:%SZ) perfil=$profile codigo=$sha java=$(java -version 2>&1 | head -1)"
  java -cp out Main benchmark --sha "$sha" "$@"
} 2>&1 | tee "results/logs/$profile.log"
exit "${PIPESTATUS[0]}"
