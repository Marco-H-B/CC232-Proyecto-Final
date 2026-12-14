#!/usr/bin/env bash
# CC-232 G02 - Verifica las huellas SHA-256 de los datos versionados (y del crudo si existe).
set -euo pipefail
cd "$(dirname "$0")/.."
sha256sum -c --ignore-missing data/SHA256SUMS.txt
