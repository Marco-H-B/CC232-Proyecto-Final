#!/usr/bin/env bash
# CC-232 G02 - Descarga HI-Small_Trans.csv (IBM AML, CDLA-Sharing-1.0) y verifica su SHA-256.
# El archivo pesa ~475 MB y no se versiona; los extractos usados están en data/external.
set -euo pipefail
cd "$(dirname "$0")/.."
url="https://www.kaggle.com/api/v1/datasets/download/ealtman2019/ibm-transactions-for-anti-money-laundering-aml/HI-Small_Trans.csv"
expected="b19d39f515523373f991b689c07e11e7b0b95c17a2c27a87d91584ae16c5b040"
mkdir -p data/raw
if [[ ! -f data/raw/HI-Small_Trans.csv ]]; then
  curl -L --fail -o data/raw/HI-Small_Trans.csv "$url"
fi
echo "$expected  data/raw/HI-Small_Trans.csv" | sha256sum -c -
