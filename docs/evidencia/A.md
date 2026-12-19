# Evidencia del rol A: ledger, deduplicación y ventana

- **Código evaluado:** `4195bed`. El aporte propio está en `src/a_ledger/` y `src/comun/` (commits `f0cda70`, `9f2219e`, `6c2bff8`, `c371c75`, `a084422`, `b8b3e6e`, `8573188` y `ec46d55`).
- **Semanas propias:** 1, 2, 4, 8 y 9, más el aporte CS166-A.
- **Pruebas propias:** `bash test.sh --case S01|S02|S04|S08|S09|CS166A`.
- **Registro:** [results/logs/tests.log](../../results/logs/tests.log).
- **Matriz común:** [docs/Matriz_CC232.md](../Matriz_CC232.md).
- **Demostración del módulo:** `bash run.sh`. La reversión de un lote deja el ledger y la tabla de ids iguales al último lote confirmado (`results/demo/rows.csv`: filas 32–35).

Todas las trazas se comprobaron ejecutando el código.

| Sem. | Concepto | Operación | Código | Prueba | Traza o predicción propia |
|---|---|---|---|---|---|
| 1 ★ | Tamaño frente a capacidad; crecimiento geométrico | Anexar transferencias | `TransferLedger.appendTransfer` | S01 | Con 5 altas, la capacidad pasa por 1 → 2 → 4 → 8 (crece en las altas 2, 3 y 5). Las copias son 1 + 2 + 4 = **7**, y el registro 5 queda en `a[4]` |
| 2 ★ | SLList frente a DLList con centinela | Retirar una transferencia anulada | `TransferWindow.expireTransfer` | S02 | Ventana con ids [1, 2, 3, 4, 5] y ticks (1, 5, 5, 5, 9). Al retirar 3 queda [1, 2, 4, 5], el total baja a 1200 y en DL `prev(4) = 2`. Retirar 3 en SL exige guardar el predecesor 2 durante el recorrido |
| 3 | Cola circular y pila | Procesar un lote | `TransferBatch.replayBatch` (B) | S03 | Si se aplican 3, 4 y 5 y luego hay un conflicto, el orden de deshacer es 5, 4, 3 (LIFO) |
| 4 ★ | Búsqueda en BST | Auditar por id | `AccountOrder.findAccount` | S04 | Con la alta barajada 4, 2, 6, 1, 3, 5, 7 la altura es 3, y buscar 5 compara con 4, 6 y 5: **3** comparaciones. Con la alta creciente 1..7, buscar 7 cuesta **7** |
| 5 | Baja en BST | Sacar una cuenta del corte | `AccountOrder.deactivateAccount` (C) | S05 | Al dar de baja la raíz 40 en {40, 20, 60}, sube el sucesor 60 y el inorder queda [20, 60] |
| 6 | AVL | Indexar el corte | `BalancedAccounts.loadAccountCut` (B) | S06 | Altas 10, 30, 20: caso RL, con 2 rotaciones y raíz 20 |
| 7 | Heap con desempate | Top-k | `AlertRanking.extractTop` (C) | S07 | Puntajes (30: 5000), (10: 5000), (20: 5000) y (40: 7000) con k = 3 dan 40, 10, 20 |
| 8 ★ | Encadenamiento e igualdad | Reenvío frente a conflicto | `TransferIds.registerId`, `ChainedHashMap` | S08 | Con d = 1 hay 2 buckets. Si 1 y otro id comparten bucket y se borra 1, el otro sigue (`get` devuelve su valor). El id 7 visto de nuevo con el mismo contenido es RESEND; con otro monto es CONFLICT, y en ambos casos el ledger no cambia |
| 9 ★ | Factor de carga y rehash | Lote largo | `ChainedHashMap.resize` | S09 | Con m = 8 y n = 8, la alta de la clave 9 cumple n + 1 = 9 > 8, así que m pasa a 16 y se hacen **8** reinserciones (una por clave). Un duplicado no cambia m |
| 10 | Map de frecuencias | Contrapartes | `AccountStats.updateCounts` (C) | S10 | Con 1→2 tres veces y 2→1 una vez, `pairCount(1, 2) = 3` y N(1) ∋ 2 con conteo no dirigido 4 |
| 11 | BFS | Alcance | `AccountGraph.traceReachability` (B) | S11 | Con los arcos 0→1, 0→2, 1→3, 2→3 y 4→0, las distancias desde 0 son [0, 1, 1, 2, −1, −1] |
| 12 | DFS y componentes | Ciclos | `AccountGraph.findCycleIterative` (B) | S12 | En el triángulo 0→1→2→0 con 2→3, el ciclo es [0, 1, 2] |
| 13 | Integración | Publicar alertas | `FraudEngine.publishAlerts` (C) | S13 | Un lote con conflicto deja `snapshot()` igual: el ledger y los ids conservan la revisión |

★ = operación propia del rol A.

## Aporte CS166-A: materialización exacta de vecindarios

`ExactNeighborhoods.materialize` reconstruye N(u) desde la ventana sin usar Map: lista de contrapartes con deduplicación lineal. Es el **baseline** contra el que se mide el Odd Sketch y el **oráculo** de I2.

La prueba `CS166A` comprueba que el reenvío del id 1 y la inversa 2→1 no duplican contrapartes: N(1) = {2, 3}.

Análisis en [docs/research/A.md](../research/A.md).
