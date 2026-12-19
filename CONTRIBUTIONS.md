# Contribuciones por rol — Grupo 2 (CC-232 G02)

| Rol | Integrante | Código | Semanas que coordina | Código | Pruebas (`bash test.sh --case …`) | Repo personal |
|---|---|---|---|---|---|---|
| **A**: ledger, deduplicación y ventana | Marco Antonio Huamani Bonifacio | `20232741D` | 1, 2, 4, 8, 9 + CS166-A | `src/a_ledger/` (+ `src/comun/`) | `S01, S02, S04, S08, S09, CS166A` | [cc232-g02-rol-a](https://github.com/Marco-H-B/cc232-g02-rol-a) |
| **B**: grafo, vecindarios y similitud | Steven Alexander Villanueva Navarro | `20244660D` | 3, 6, 11, 12 + CS166-B | `src/b_grafo/` | `S03, S06, S11, S12, CS166B` | [CC232-G2-Rol-B](https://github.com/TerroncitoDev08/CC232-G2-Rol-B) |
| **C**: ranking, evaluación e integración | Enrique Alejandro Paul Flores | `20222166G` | 5, 7, 10, 13 + CS166-C | `src/c_ranking/` | `S05, S07, S10, S13, CS166C, BORDES` | [cc232-g02-rol-c](https://github.com/Heny-EP/cc232-g02-rol-c) |

## Atribución cruzada (contrato H1)
- `src/a_ledger/AccountOrder.java` incluye `deactivateAccount` y `splice` (semana **S05**), cuyo diseño y lógica corresponden al **Rol C** (Enrique Alejandro Paul Flores).

## Commits de integración en el repositorio global
| SHA | Rol / Bloque | Contenido |
|---|---|---|
| `f0cda7056` | Rol A (Bloque 1) | `src/comun/{Transfer,IntList,CsvIO}.java` |
| `9f2219e34` | Rol A (Bloque 1) | `src/a_ledger/{ChainedHashMap,ExactNeighborhoods}.java` |
| `f42c83130` | Común | `tests/Check.java` |
| `7c4a922b6` | Datos | `data/demo/{accounts,labels,tx}.csv` |
| `6c2bff86f` | Rol A (Bloque 2 parcial) | `src/a_ledger/AccountOrder.java` |
| `c371c7584` | Rol A (Bloque 2 parcial) | `src/a_ledger/TransferLedger.java` |
| `ac7d069c0` | Rol C (S07) | `src/c_ranking/AlertRanking.java` (repo personal `8818be4`) |
| `1d74f8947` | Rol C (S10) | `src/c_ranking/AccountStats.java` (repo personal `6ac4311`) |
| `a084422e9` | Rol A (Bloque 2) | `src/a_ledger/TransferIds.java` |
| `b8b3e6e23` | Rol A (Bloque 2) | `src/a_ledger/TransferWindow.java` |
| `bee41b66f` | Rol B (Bloque 1) | `src/b_grafo/{AccountGraph,BalancedAccounts}.java` (repo personal `bee41b6`) |
| `1f629f1fa` | Rol B (Bloque 1) | `src/b_grafo/BalancedAccounts.java` (repo personal `ac09690`) |
| `c1ecf93a0` | Rol B (Bloque 1) | `src/b_grafo/OddSketch.java` (repo personal `2933110`) |
| `12e6d9dc5` | Rol B (Bloque 1) | `src/b_grafo/NeighborhoodSimilarity.java` (repo personal `d0357f1`) |
| `16a0e0cf2` | Rol B (Bloque 2) | `src/b_grafo/TransferBatch.java` (repo personal `f69cbee`) |
| `879c940a9` | Rol B (Bloque 2) | `tests/TestsB.java` (repo personal `3b06acc`) |
| `3e5bd0a6f` | Rol B (Bloque 2) | `docs/evidencia/B.md` (repo personal `97573e8`) |
| `3eb1bcc88` | Rol B (Bloque 2) | `docs/research/B.md` (repo personal `003d73e`) |
| `6f02779d9` | Rol B (Bloque 2) | `CONTRIBUTIONS.md` (repo personal `569ac5a`) |
| `85731880b` | Rol A (Bloque 3) | `src/a_ledger/Generator.java` |
| `ec46d5544` | Rol A (Bloque 3) | `src/a_ledger/IbmImporter.java` |
| `afe783877` | Rol A (Bloque 3) | `tests/TestsA.java` |
| `ce81b5de7`, `487eeb0b0` | Rol A (Bloque 3) | `docs/{evidencia,research}/A.md` |
| `c08c14b33` | Rol C (S13) | `src/c_ranking/FraudEngine.java` (repo personal `655f5f8`) |
| `4b5ec5eab` | Rol C | `src/c_ranking/Evaluator.java` (repo personal `e02cf7b`) |
| `7f2a21764` | Rol C | `src/c_ranking/{Main,Benchmark,Summarize}.java` (repo personal `39dc803`) |
| `d377f5ae1` | Rol C | `tests/TestsC.java` y el ejecutor común `tests/Tests.java` (repo personal `96ffa25`) |
| `31fadec9f` | Rol C | `docs/{research,evidencia}/C.md` (repo personal `a4b2245`) |

## Interfaces compartidas (contrato H1)

| Interfaz | Productor | Consumidor | Contrato |
|---|---|---|---|
| `Transfer` | A (lectura y validación) | B y C | id, tick, origen, destino, monto en céntimos (`long`) y fila |
| `TransferBatch.BatchTarget` (`apply`, `undo`) | C (`FraudEngine`) | B (`replayBatch`) | `apply` devuelve APPLIED, RESEND, REJECTED o CONFLICT. `undo` solo acepta la última aplicada (LIFO) |
| `TransferWindow.WindowList` | A | C | Orden temporal; `expireBefore(t, retirados)` deja en un `TransferLedger` los retirados, en orden |
| `NeighborhoodSimilarity.NeighborSet` | B (AVL) y C (Map hash) | B | `contains` y `size`, más un contador de comparaciones |
| `AlertRanking.Alert` | C | CLI y evaluación | Cuenta, puntaje en milésimas y motivos con evidencia |
