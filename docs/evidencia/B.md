# Evidencia del rol B: grafo, vecindarios y similitud

- **Código evaluado:** `4195bed`. El aporte propio está en `src/b_grafo/` (commits `bee41b6`, `c1ecf93`, `12e6d9d`, `1f629f1`, `ac09690` y `16a0e0c`).
- **Semanas propias:** 3, 6, 11 y 12, más el aporte CS166-B y la consulta de similitud (`NeighborhoodSimilarity`).
- **Pruebas propias:** `bash test.sh --case S03|S06|S11|S12|CS166B`.
- **Registro:** [results/logs/tests.log](../../results/logs/tests.log).
- **Matriz común:** [docs/Matriz_CC232.md](../Matriz_CC232.md).
- **Demostración del módulo:**
  - `bash run.sh --graph matrix --dfs rec` da las mismas alertas que con `list` e `iter`;
  - `results/demo/summary.txt` muestra `ciclo_dirigido=si ejemplo=101->104->101` y `componentes_debiles=3`.

Todas las trazas se comprobaron ejecutando el código.

| Sem. | Concepto | Operación | Código | Prueba | Traza o predicción propia |
|---|---|---|---|---|---|
| 1 | Arreglo dinámico | Ledger | `TransferLedger.appendTransfer` (A) | S01 | Con 3 altas, la capacidad pasa por 1 → 2 → 4, con 1 + 2 = **3** copias |
| 2 | DLList con centinela | Ventana | `TransferWindow` (A) | S02 | Tras anexar t1 y t2, `dummy.next = t1` y `dummy.prev = t2`. Con `removeLast`, `dummy.prev = t1` en O(1) |
| 3 ★ | Cola circular, pila y deque | Procesar el lote y revertir | `TransferBatch.replayBatch` | S03 | Capacidad 4. Tras add 1, 2, 3, un remove y add 4, 5, queda j = 1 y `a = [5, 2, 3, 4]`. La posición lógica 3 está en `a[(1 + 3) % 4] = a[0]` = **5**. El deque es la ventana DLList: el frente sirve para expirar y el final para revertir |
| 4 | BST | Auditoría | `AccountOrder.findAccount` (A) | S04 | En {2, 1, 3}, buscar 3 cuesta **2** comparaciones |
| 5 | Baja en BST | Corte | `AccountOrder.deactivateAccount` (C) | S05 | En {40, 20, 10}, al dar de baja 20 (un hijo) el 10 sube por splice y su parent es 40 |
| 6 ★ | AVL y rotaciones | Indexar el corte | `BalancedAccounts.loadAccountCut` | S06 | Altas 30, 10, 20: caso LR. Primero rotación izquierda en 10 y luego derecha en 30: raíz 20, **2** rotaciones, altura 2. Con 1000 ids crecientes, el AVL tiene altura 10 y el BST 1000 |
| 7 | Heap | Top-k | `AlertRanking` (C) | S07 | Al hacer heapify con los puntajes 3, 9 y 5 (cuentas 1, 2, 3), `peek` devuelve la cuenta 2 |
| 8 | Hash | ids | `TransferIds.registerId` (A) | S08 | El mismo id con el mismo contenido es RESEND y no muta |
| 9 | Rehash | ids | `ChainedHashMap.resize` (A) | S09 | Con n = m no crece |
| 10 | Set | Vecindario | `AccountStats` (C) | S10 | Con 1→3 y 3→1, N(1) = {3}: tamaño 1, no 2 |
| 11 ★ | BFS: marcado al encolar | Alcance | `AccountGraph.traceReachability` | S11 | En el ciclo 0→1→2→0, desde 1 las distancias son [2, 0, 1]. Con matriz, cada vértice desencolado inspecciona V entradas: O(V²) |
| 12 ★ | DFS con colores, tiempos y componentes | Ciclo y componentes | `findCycleIterative`, `scanIslands` | S12 | Con los arcos 0→1 y 1→2 y la cuenta 3 aislada: d = [0, 1, 2, 6], f = [5, 4, 3, 7], sin ciclo y 2 componentes débiles ({0, 1, 2} y {3}). Con 200 000 vértices encadenados, el recursivo desborda la pila |
| 13 | Integración | Publicar | `FraudEngine` (C) | S13 | Con un lote en conflicto, el grafo de la consulta siguiente es el mismo |

★ = operación propia del rol B.

## Aporte CS166-B: Odd Sketch, saturación e identidad

`OddSketch` implementa MinHash con k funciones (SplitMix64 con sal por índice), el arreglo de paridad de n bits y el estimador Ĵ = 1 + (n/4k)·ln(1 − 2z/n). Además:
- `inRegime` aplica el régimen declarado (2z/n ≤ 0.63);
- `estimate` devuelve NaN si el sketch está saturado (2z ≥ n).

`NeighborhoodSimilarity.bestMatches` usa el sketch y recurre al Jaccard exacto fuera del régimen.

La prueba `CS166B` comprueba:
- identidad: el mismo conjunto en otro orden da z = 0 y Ĵ = 1;
- un par disjunto queda fuera del régimen;
- saturación: z = n/2 da NaN;
- un conjunto vacío se rechaza;
- sesgo: la media de Ĵ es 0.806 cuando J = 0.818;
- la tasa de falsos dentro del régimen es 10/400 con (32, 64) y 0/400 con (128, 256).

Análisis en [docs/research/B.md](../research/B.md).
