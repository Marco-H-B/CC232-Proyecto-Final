# Fuentes de datos: G02

Este archivo describe qué datos usa el proyecto, de dónde salen, cómo se obtienen y verifican, cómo se transforman y qué significa cada campo. Las huellas SHA-256 están en `SHA256SUMS.txt`; el inventario con licencia, tamaño y partición está en `manifest.csv`.

## 1. Tipos de datos (reglamento §8)

| Carpeta | Tipo | Origen | ¿Real? |
|---|---|---|---|
| `data/demo/` | Entrada de prueba escrita a mano | Proyecto G02 | No: ejemplo pequeño con casos borde |
| `data/seeds.csv` | Semillas del generador y del sketch | Proyecto G02 | — |
| (en memoria) generador | Entradas sintéticas de control | `src/a_ledger/Generator.java`, con reglas y semilla fijas | No: controles de correctitud y escala |
| `data/raw/HI-Small_Trans.csv` | Benchmark simulado por terceros (IBM AML) | IBM, CDLA-Sharing-1.0 | No: simulación de IBM. No se versiona (475 MB) |
| `data/external/` | Extractos transformados del benchmark IBM | `scripts/prepare_ibm.sh` | No: derivado de la simulación |

Ningún archivo contiene datos personales ni transacciones reales.

## 2. Carga externa: IBM AML `HI-Small_Trans.csv`

| Campo | Valor |
|---|---|
| Distribución oficial | https://www.kaggle.com/api/v1/datasets/download/ealtman2019/ibm-transactions-for-anti-money-laundering-aml/HI-Small_Trans.csv |
| Condiciones del publicador | https://github.com/IBM/AML-Data |
| Licencia | CDLA-Sharing-1.0 (texto en `external/LICENSE-CDLA-Sharing-1.0.txt`; aviso en `external/NOTICE.md`) |
| Versión | La que sirve la URL anterior, descargada el 2026-12-13 |
| Tamaño | 475 664 283 bytes; 5 078 345 filas de datos más la cabecera |
| SHA-256 | `b19d39f515523373f991b689c07e11e7b0b95c17a2c27a87d91584ae16c5b040` |
| Referencia | Altman et al., *Realistic Synthetic Financial Transactions for Anti-Money Laundering Models*, NeurIPS 2023, arXiv:2306.16424 |

### Cómo obtener, verificar y transformar

```bash
bash scripts/get_ibm.sh        # descarga (si falta) y verifica el SHA-256 del crudo
bash scripts/prepare_ibm.sh    # genera data/external/{calibracion,evaluacion}
bash scripts/verify_data.sh    # comprueba las huellas de todo lo versionado
```

Los extractos de `data/external/` ya están versionados, así que no hace falta descargar el crudo para reproducir los experimentos: `verify_data.sh` omite los archivos que faltan (`--ignore-missing`).

### Campos del archivo original (cabecera exacta)

`Timestamp,From Bank,Account,To Bank,Account,Amount Received,Receiving Currency,Amount Paid,Payment Currency,Payment Format,Is Laundering`

| Columna | Significado | Uso en G02 |
|---|---|---|
| 1 Timestamp | `AAAA/MM/DD HH:MM` (reloj de la simulación) | Partición por minuto; tick = minutos desde 2022/09/01 00:00 |
| 2 From Bank, 3 Account | Banco y cuenta de origen | Cuenta origen = (banco, cuenta) |
| 4 To Bank, 5 Account | Banco y cuenta de destino | Cuenta destino = (banco, cuenta). Las dos columnas `Account` se distinguen por su posición |
| 6 Amount Received, 7 Receiving Currency | Importe y moneda recibidos | Solo el filtro de moneda |
| 8 Amount Paid, 9 Payment Currency | Importe y moneda pagados | Importe en céntimos y filtro de moneda |
| 10 Payment Format | Medio de pago | No se usa |
| 11 Is Laundering | 1 si la fila es lavado simulado | Solo para las etiquetas de evaluación |

### Adaptación (fijada en el enunciado G02, "Integridad de datos")

1. **Particiones.**
   - Calibración: filas con Timestamp en [2022/09/02 12:00, 12:01).
   - Evaluación: filas con Timestamp en [2022/09/09 12:00, 12:01).
2. **Moneda.** Se retienen las filas con `US Dollar` en Receiving Currency **y** en Payment Currency. No se convierte ninguna moneda (no hay fuente de tipos de cambio).
3. **Importe.** Amount Paid se convierte a céntimos (`long`) con aritmética decimal exacta, sin `double`. Si un importe no se puede representar en céntimos exactos, la fila se descarta y se cuenta. En los minutos usados hubo 0 casos.
4. **Identidad de cuenta.** El par (banco, cuenta) recibe un entero 1..N según su orden de primera aparición. La numeración de evaluación continúa la de calibración. La correspondencia está en `account_map.csv`.
5. **id de transferencia.** Es el número de fila de datos del archivo original (la primera fila de datos es 1).
6. **Separación.** Se excluye de evaluación toda fila en la que aparezca alguna cuenta de calibración.
7. **Etiqueta de cuenta.** Vale 1 si la cuenta participa en alguna fila con `Is Laundering = 1` de su partición. Se escribe en `labels.csv`, un canal distinto del de `accounts.csv`.
8. **Catálogo.** `accounts.csv` incluye todas las cuentas del minuto, también las que quedaron sin transferencias tras el filtro de moneda. Siguen siendo vértices: el contrato pide que una cuenta sin actividad permanezca en el grafo.

### Resultado de la transformación (`external/resumen_importacion.txt`)

| Partición | Filas del minuto | Descartadas por moneda | Excluidas por cuenta de calibración | Filas retenidas | Cuentas | Cuentas positivas |
|---|---|---|---|---|---|---|
| calibración | 482 | 296 | 0 | 186 | 347 | 2 |
| evaluación | 436 | 257 | 24 | 155 | 301 | 2 |

**Limitación (enunciado G02):** solo hay dos cuentas positivas por partición. Por eso la precisión y el recall externos solo comprueban el flujo y no permiten generalizar. Además, todas las filas de un minuto comparten el mismo tick.

## 3. Formato de entrada del programa (contrato H1)

| Archivo | Cabecera | Reglas |
|---|---|---|
| `accounts.csv` | `cuenta` | Enteros positivos sin repetir. Una cuenta sin transferencias sigue siendo vértice. |
| `tx.csv` | `id,tick,origen,destino,monto_centimos` | Se rechaza la fila con estado y motivo si: id ≤ 0, tick < 0, monto < 0, tick fuera de [inicio, fin), cuenta desconocida, autotransferencia o formato inválido. Un id repetido con el mismo contenido es REENVIO (se cuenta una vez). Un id repetido con otro contenido es CONFLICTO: el lote falla y se revierte en orden LIFO. |
| `labels.csv` | `cuenta,etiqueta` | Solo se lee para evaluar, después de publicar las alertas. Debe contener cuentas del catálogo y etiquetas 0 o 1. |

Un archivo ilegible o inválido, o un argumento inválido, termina con código de salida 2.

## 4. Demo (`data/demo/`)

La demo tiene 12 cuentas (101–112) y 35 filas:
- un anillo 101 → 102 → 103 → 101 con mulas compartidas 104 y 105 (etiqueta 1);
- un comercio concentrado 110 que recibe de varias cuentas legítimas (etiqueta 0);
- la cuenta 112, sin eventos;
- filas inválidas: monto negativo, cuenta desconocida 999, autotransferencia y formato inválido;
- un reenvío exacto del id 5;
- un conflicto tardío del id 5 en el último lote, que con `--batch 10` provoca una reversión LIFO.
