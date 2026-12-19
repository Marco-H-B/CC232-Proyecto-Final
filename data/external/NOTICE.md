# Aviso de origen y modificación (CDLA-Sharing-1.0, §3.1 y §3.3)

Los archivos de esta carpeta (`calibracion/*.csv`, `evaluacion/*.csv`, `resumen_importacion.txt`)
**son datos modificados** derivados de:

- **IBM Transactions for Anti Money Laundering (AML)**, archivo `HI-Small_Trans.csv`.
  Proveedor: IBM (E. Altman et al.). Distribución oficial:
  https://www.kaggle.com/api/v1/datasets/download/ealtman2019/ibm-transactions-for-anti-money-laundering-aml/HI-Small_Trans.csv
  Condiciones del publicador: https://github.com/IBM/AML-Data
- Artículo de referencia: E. Altman, J. Blanuša, L. von Niederhäusern, B. Egressy, A. Anghel y K. Atasu,
  *Realistic Synthetic Financial Transactions for Anti-Money Laundering Models*, NeurIPS 2023
  (Datasets and Benchmarks), arXiv:2306.16424.

Son datos **simulados por terceros** (no son transacciones reales ni contienen datos personales).

Modificaciones hechas por el proyecto CC-232 G02 con `scripts/prepare_ibm.sh`
(`src/a_ledger/IbmImporter.java`): selección de dos minutos, filtro de moneda USD,
renumeración de cuentas (banco, cuenta) a enteros, conversión de importes a céntimos,
exclusión en evaluación de filas con cuentas de calibración y etiquetas por cuenta.
El detalle está en `data/SOURCES.md`.

Estos datos se publican bajo la misma licencia, sin modificarla: Community Data License
Agreement – Sharing – Version 1.0 (texto completo en `LICENSE-CDLA-Sharing-1.0.txt`,
https://cdla.dev/sharing-1-0/).
