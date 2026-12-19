# CC-232 G02: Detección experimental de fraude financiero sintético

Proyecto final de CC-232 (Algoritmos y Estructuras de Datos en Java, 2026-2), Facultad de Ciencias — UNI, Grupo 2.

| Integrante | Código | Rol | Repo personal |
|---|---|---|---|
| Marco Antonio Huamani Bonifacio | `20232741D` | **Rol A:** Ledger, deduplicación y ventana (`src/comun/`, `src/a_ledger/`) | [cc232-g02-rol-a](https://github.com/Marco-H-B/cc232-g02-rol-a) |
| Steven Alexander Villanueva Navarro | `20244660D` | **Rol B:** Grafo, vecindarios y similitud (`src/b_grafo/`) | [CC232-G2-Rol-B](https://github.com/TerroncitoDev08/CC232-G2-Rol-B) |
| Enrique Alejandro Paul Flores | `20222166G` | **Rol C:** Ranking, evaluación e integración (`src/c_ranking/`) | [cc232-g02-rol-c](https://github.com/Heny-EP/cc232-g02-rol-c) |

Un analista revisa **k cuentas** por ventana. El programa lee transferencias, las valida, arma el grafo de cuentas y publica un **ranking explicable** de alertas. Se comparan dos reglas:

- **ACT**: prioriza por actividad, es decir, por el número de transferencias de la cuenta.
- **SIM**: actividad × (1 + J\*), donde J\* es la mayor similitud de Jaccard entre las contrapartes de la cuenta y las de otra cuenta a distancia 2.

La extensión CS166 reemplaza el Jaccard exacto por un **Odd Sketch** (Mitzenmacher, Pagh y Pham, 2014) con respaldo exacto.

## Requisitos y ejecución rápida

- Linux con JDK 17 o posterior (se compila con `javac --release 17`). No necesita red ni bibliotecas externas.
- Todo se ejecuta desde la raíz del repositorio.

```bash
bash test.sh                       # 17 casos (S01..S13, CS166A/B/C, BORDES); sale 0 si todo pasa
bash test.sh --case S13            # un caso
bash run.sh                        # demo: data/demo -> results/demo (lotes de 10 filas)
bash run.sh --input data/demo --output results/demo_act --rule act --batch 10
bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/raw/principal.csv
bash benchmark.sh --profile cs166     --seeds data/seeds.csv --output results/raw/cs166.csv
java -cp out Main summarize        # regenera results/summary/*.md desde results/raw/*.csv
```

Perfiles de `benchmark.sh`:
- `calibracion`, `principal`;
- `cs166_calibracion`, `cs166`;
- `externa_calibracion`, `externa`.

El orden completo y los comandos están en [experiments/protocol.md](experiments/protocol.md#10-comandos).

Datos externos (opcional, porque los extractos ya están versionados):

```bash
bash scripts/get_ibm.sh       # descarga HI-Small_Trans.csv (475 MB) y verifica su SHA-256
bash scripts/prepare_ibm.sh   # regenera data/external/
bash scripts/verify_data.sh   # verifica las huellas de data/
```

### Opciones de `run.sh` / `java -cp out Main run`

| Opción | Valor por defecto | Significado |
|---|---|---|
| `--input DIR` | `data/demo` | Carpeta con `accounts.csv`, `tx.csv` y (opcional) `labels.csv` |
| `--output DIR` | `results/demo` | Carpeta donde se escriben `alerts.csv`, `graph.csv`, `metrics.csv`, `rows.csv`, `audit.csv` y `summary.txt` |
| `--start`, `--end` | 0, 2147483647 | Ventana **[inicio, fin)**: incluye el inicio y excluye el fin |
| `--k` | 5 | Presupuesto de revisión (número de alertas) |
| `--theta` | 2 | Actividad mínima para ser elegible |
| `--rule` | `sim` | `act`, `sim` o `sketch` |
| `--batch` | 100 (10 en la demo) | Filas bien formadas por lote |
| `--window` | `dll` | Ventana con DLList o `sll` (variante S02) |
| `--graph` | `list` | Lista de adyacencia o `matrix` (variante S11) |
| `--set` | `hash` | Vecindario con Set hash o `avl` (variante S10/S06) |
| `--dfs` | `iter` | DFS iterativo o `rec` (variante S12) |
| `--index` | `bst` | Corte de auditoría con BST o `avl` (variante S04/S06) |
| `--sketch-k/-bits/-ratio/-seed` | 128 / 256 / 0.63 / 1 | Parámetros del Odd Sketch (congelados en calibración) |

Códigos de salida:
- **0**: correcto;
- **1**: la verificación contra el recálculo falló;
- **2**: archivo ilegible o inválido, o argumento inválido.

## Estructura (un módulo por rol)

```text
src/comun/      Transfer, IntList (arreglo dinámico de int), CsvIO (E/S y SHA-256)
src/a_ledger/   Rol A: TransferLedger (S01), TransferWindow (S02), AccountOrder (S04/S05),
                ChainedHashMap + TransferIds (S08/S09), ExactNeighborhoods (CS166-A),
                Generator (datos de control), IbmImporter (carga externa)
src/b_grafo/    Rol B: TransferBatch (S03), BalancedAccounts (S06), AccountGraph (S11/S12),
                OddSketch (CS166-B), NeighborhoodSimilarity (consulta de similitud)
src/c_ranking/  Rol C: AccountStats (S10), AlertRanking (S07), FraudEngine (S13, usa S05),
                Evaluator, Main (CLI), Benchmark y Summarize (CS166-C y campañas)
tests/          Tests (ejecutor), TestsA, TestsB, TestsC, Check (aserciones)
data/           demo/, seeds.csv, external/ (extractos IBM), SOURCES.md, manifest.csv, SHA256SUMS.txt
experiments/    protocol.md, configuration.json (congelada)
results/        raw/ (CSV del programa), summary/ (tablas generadas), logs/, demo/
docs/           Informe_Tecnico.md, Matriz_CC232.md, evidencia/{A,B,C}.md, research/{A,B,C}.md
```

El núcleo no usa colecciones de `java.util`. Solo se usan `java.util.Random` (números aleatorios del generador), `java.io` y `MessageDigest` (huellas), que son utilidades que el reglamento permite. Las estructuras se adaptaron del repositorio del curso y cada archivo indica su origen.

## Contrato (H1)

**Entrada.**

| Archivo | Cabecera | Contenido |
|---|---|---|
| `accounts.csv` | `cuenta` | Catálogo de cuentas |
| `tx.csv` | `id,tick,origen,destino,monto_centimos` | Transferencias |
| `labels.csv` | `cuenta,etiqueta` | Etiquetas. Se cargan por otro canal y solo después de publicar, para evaluar |

**Validación por fila, en este orden:**
1. formato;
2. id > 0;
3. tick ≥ 0;
4. monto ≥ 0 (los negativos se rechazan);
5. tick dentro de [inicio, fin);
6. origen y destino conocidos;
7. sin autotransferencia;
8. id.

Cada fila rechazada queda en `rows.csv` con su estado y su motivo, y **no muta** nada.

**Duplicados.**
- Un id repetido con el mismo contenido es `REENVIO`: se cuenta una vez y no cambia nada.
- Un id repetido con otro contenido es `CONFLICTO`: el lote falla y sus filas aplicadas se **revierten en orden LIFO** (`REVERTIDA`). Las filas que quedaban en la cola pasan a `NO_PROCESADA`. Los lotes anteriores ya confirmados no se tocan.

**Salida.**

| Archivo | Columnas |
|---|---|
| `alerts.csv` | `posicion,cuenta,puntaje,motivos` |
| `graph.csv` | `origen,destino,conteo` |
| `metrics.csv` | k, alertas, positivos, VP, FP, precisión y recall |

Una métrica con denominador cero vale `NA`. Los motivos de cada alerta incluyen actividad, contrapartes, Jaccard, el par, el alcance a dos niveles, la componente y **tres ids de transferencias vigentes** como evidencia.

**Reglas.**
- **Vecindario:** contrapartes distintas en ambas direcciones. J(∅, ∅) = 0.
- **Desempate:** mayor puntaje primero y, con igual puntaje, el **id menor**.
- **k** = ⌊V/16⌋ en los experimentos.
- Una cuenta sin actividad sigue siendo un vértice del grafo.

## Invariantes que se verifican en cada corrida

`FraudEngine.verifyAgainstRecompute` compara las vistas incrementales con un recálculo desde la fuente de verdad (el ledger):

- **I1.** La ventana contiene exactamente las transferencias del ledger con tick en [inicio, fin), en el mismo orden.
- **I2.** Los conteos y vecindarios incrementales coinciden con los de `ExactNeighborhoods`, un oráculo que no usa Map.
- **I3.** El corte de auditoría contiene las cuentas con actividad > 0.
- **I4.** Los ids registrados son los del ledger, y se cumplen las invariantes estructurales de cada pieza: BST, AVL, heap y hash.
- **I5.** Una operación rechazada no cambia la revisión del motor (`snapshot()`).

## Decisiones (selección por operación dominante, S13)

| Operación dominante | Estructura elegida | Alternativa medida |
|---|---|---|
| Anexar y acceder por posición | Arreglo dinámico que duplica su capacidad: O(1) amortizado (S01) | — |
| "¿Ya vi este id?" | Hash encadenado 2^d con rehash: O(1) esperado (S08/S09) | — |
| Expirar y revertir el último | DLList con centinela: O(1) dado el nodo (S02) | SLList: removeLast O(n) |
| Llegada y reversión de lotes | Cola circular + pila LIFO (S03) | — |
| Frecuencias y vecindarios | Map hash | Set AVL: 2.6 a 4.3 veces más comparaciones (S10) |
| Auditoría por id | BST (S04/S05) | AVL: altura 10 frente a 1000 con alta creciente (S06) |
| Alcance y ciclos | Lista de adyacencia: O(V+E) | Matriz: O(V²) (S11/S12) |
| Top-k | Heap con heapify: O(n + k log n) en vez de ordenar todo (S07) | — |

## Resultados (código `4195bed`, semillas de evaluación 201–205)

| Pregunta | Resultado | Hipótesis |
|---|---|---|
| **Principal** | SIM mejora la precision@k en el régimen **estructurado** en los tres tamaños: +0.05, +0.16 y +0.26 para 64, 256 y 768 cuentas. Con 256 y 768 cuentas mejora en 5 de 5 semillas. | Se confirma |
| **SP1** | En **adversarial**, ACT cae (0.05–0.07) porque los comercios encabezan la actividad. SIM conserva 0.21–0.26 en 256 y 768 cuentas. | El efecto **no** desaparece en la red concentrada |
| **SP2** | El Set AVL hace 2.6–4.3 veces más comparaciones de clave que el Set hash, con alertas idénticas en 45/45 corridas. | — |
| **CS166** | Con la configuración calibrada (128, 256), el top-k coincide en 0.90–0.96 y la precisión cambia entre 0 y −0.025. Pero la memoria es **1.04–1.10 veces** la del exacto y la cobertura del estimador es ≤ 0.2 % de los pares. | Se rechaza la parte de memoria |
| **Externa (IBM)** | Con θ = 1 y k = 18: ACT logra 1 VP de 2 positivos y SIM 2 de 2. | Solo comprueba el flujo (dos positivos) |

En CS166, los vecindarios de este dominio son pequeños (≈ 7 contrapartes). Las configuraciones con menos bits sí ahorran memoria (0.27 veces la del exacto), pero degradan la precisión en hasta −0.24 ([calibración](results/summary/cs166_calibracion.md)).

Tablas completas:
- [principal](results/summary/principal.md)
- [cs166](results/summary/cs166.md)
- [externa](results/summary/externa.md)
- [calibración](results/summary/calibracion.md)

Análisis completo en el [informe técnico](docs/Informe_Tecnico.md).

## Limitaciones

- Los datos sintéticos son **controles**: la definición de fraude (anillo + mulas) es artificial y favorece por construcción a las señales de vecindario.
- La carga externa IBM tiene solo dos cuentas positivas por partición y todas las filas de un minuto comparten el mismo tick.
- No se mide tiempo de reloj (es opcional). La eficiencia se reporta en conteos de operaciones.
- El Odd Sketch se compara con respaldo exacto, de modo que los Sets exactos siguen en memoria. La columna de memoria mide solo la representación que usa cada estimador.

## Documentos

- [Informe técnico](docs/Informe_Tecnico.md)
- [Matriz de las 13 semanas](docs/Matriz_CC232.md)
- Evidencia por rol: [A](docs/evidencia/A.md), [B](docs/evidencia/B.md), [C](docs/evidencia/C.md)
- Investigación CS166 por rol: [A](docs/research/A.md), [B](docs/research/B.md), [C](docs/research/C.md)
- [Manifiesto (conceptos que no están en clase)](manifesto.md)
- [Fuentes de datos](data/SOURCES.md)
- [Contribuciones](CONTRIBUTIONS.md)
- Declaraciones, en el repositorio personal de cada integrante: [Rol A](https://github.com/Marco-H-B/cc232-g02-rol-a), [Rol B](https://github.com/TerroncitoDev08/CC232-G2-Rol-B), [Rol C](https://github.com/Heny-EP/cc232-g02-rol-c)
