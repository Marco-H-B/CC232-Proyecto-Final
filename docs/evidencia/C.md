# Ficha de evidencia: Rol C

- **SHA del código evaluado:** `96ffa25` (repositorio personal del Rol C, [Heny-EP/cc232-g02-rol-c](https://github.com/Heny-EP/cc232-g02-rol-c)).
- **Aporte propio:** semanas 5, 7, 10 y 13, más la extensión CS166-C, la evaluación con etiquetas separadas y la consola (`Main`).
- **Matriz común del grupo:** [docs/Matriz_CC232.md del repositorio global](https://github.com/Marco-H-B/CC232-Proyecto-Final/blob/main/docs/Matriz_CC232.md)
- **Cómo ejecutar las pruebas:** `bash test.sh --case <prueba>` (S05, S07, S10, S13, CS166C o BORDES). Los 6 casos del Rol C suman 62 aserciones correctas; `bash test.sh` corre las 198 del grupo, con 0 fallidas.
- **Demostración del módulo:**
  - `bash run.sh` procesa `data/demo` y publica 5 alertas con evidencia vigente; `results/demo/metrics.csv` da precisión 0.6. La cuenta 110 (comercio concentrado) aparece primera: es un falso positivo y queda documentado;
  - `bash run.sh --rule act` permite comparar con la regla ACT, que con los mismos datos da precisión 0.4.

Todas las trazas propias se comprobaron ejecutando el código. En las semanas de otros roles se enlaza la matriz común.

| Semana | Concepto | Operación | Código | Prueba | Traza o predicción propia |
|---|---|---|---|---|---|
| 1 | Arreglo dinámico | Rol A: ver matriz común | | | |
| 2 | SLList y DLList | Rol A: ver matriz común | | | |
| 3 | Cola, pila y deque | Rol B: ver matriz común | | | |
| 4 | BST: búsqueda e inserción | Rol A: ver matriz común | | | |
| **5 (propia)** | Baja en BST: hoja, un hijo (splice) y dos hijos (sucesor) | Sacar del corte de auditoría una cuenta sin actividad | `AccountOrder.deactivateAccount` y `splice`; lo llama `FraudEngine` al expirar | S05 | En {50, 30, 70, 20, 40, 60, 80}, al dar de baja la raíz 50 se copia el sucesor 60 y se hace splice de su nodo. El inorder queda [20, 30, 40, 60, 70, 80] y n = 6 (baja una sola vez) |
| 6 | AVL | Rol B: ver matriz común | | | |
| **7 (propia)** | Heap con comparador total | Top-k de alertas | `AlertRanking.extractTop` | S07 | Con las alertas (cuenta 5: 100), (3: 100) y (8: 50) y k = 2, salen **3 y 5**: el empate se resuelve por id menor. Con 1023 altas crecientes, heapify hace 2026 comparaciones y las altas sucesivas, 8194 |
| 8 | Tabla hash con encadenamiento | Rol A: ver matriz común | | | |
| 9 | Factor de carga y rehash | Rol A: ver matriz común | | | |
| **10 (propia)** | Map de frecuencias y Set de contrapartes | Actualizar conteos al entrar o salir una transferencia | `AccountStats.updateCounts` | S10 | Con 1→2, 1→2 y 2→1: `pairCount(1, 2) = 2`, `pairCount(2, 1) = 1` y N(1) = {2} con conteo 3. Al expirar las dos 1→2, el par (1, 2) **sale** del Map y 2 sigue en N(1) con conteo 1 |
| 11 | Grafo y BFS | Rol B: ver matriz común | | | |
| 12 | DFS y componentes | Rol B: ver matriz común | | | |
| **13 (propia)** | Fuente de verdad y vistas derivadas | Publicar alertas | `FraudEngine.publishAlerts` y `verifyAgainstRecompute` | S13 | Secuencia: 7 altas; reenvío de tx2 y alta de tx8; `expire(5)`, que retira **4** (tx1 a tx4); consulta. Después de cada paso, las vistas coinciden con el recálculo. `expire(2)` devuelve −1 y un lote con tx8 en conflicto no cambia `snapshot()` |

## Aporte CS166-C: comparación de rankings con k predeclarado y sin fuga

`Benchmark.cs166` corre el ranking exacto y el ranking con sketch **sobre la misma entrada**, con k = ⌊V/16⌋ fijado antes de medir. Registra precisión, coincidencia del top-k (`overlap`), cambios de orden (`orderChanges`), cobertura, error absoluto medio y memoria. `Evaluator` lee las etiquetas por otro canal y solo después de publicar.

La prueba `CS166C` comprueba:
- **invertir las etiquetas no cambia las alertas**, y VP con las etiquetas originales + VP con las invertidas = alertas;
- se publican exactamente k = 4 alertas;
- la misma semilla de sketch da el mismo ranking;
- top-4 {1, 2, 3, 4} frente a {1, 3, 5, 6} da coincidencia 0.5 y 3 cambios de orden;
- sin alertas, la precisión vale NA.

Análisis en [docs/research/C.md](../research/C.md).
