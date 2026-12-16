# Ficha de investigación CS166: rol A (materialización exacta de vecindarios)

- **Código:** `src/a_ledger/ExactNeighborhoods.java` (commit `3d7bbcf`; código evaluado `7248a4b`).
- **Prueba:** `bash test.sh --case CS166A`.
- **Resultado:** [results/summary/cs166.md](../../results/summary/cs166.md), columna "Memoria exacto".

## 1. Las tres opciones del catálogo (Stanford CS166, Handout 09, 2021)

| Opción | Página | Qué haría en G02 | Lectura del rol A |
|---|---|---|---|
| **Odd Sketches** (seleccionada) | p. 15 | Estimar J entre vecindarios con la paridad de colisiones de hash | Necesita un baseline exacto y bien definido. Ese baseline es mi aporte |
| Tabulation Hashing | p. 12 | Cambiar solo la función hash del índice de contrapartes | Es la más cercana a mi módulo (semanas 8 y 9). Solo afectaría a la longitud de los buckets, no a las alertas |
| HyperLogLog | p. 12 | Estimar \|N(u)\| sin borrado dentro del corte | No sirve para la ventana: las expiraciones *borran* contrapartes y HLL no admite borrado. Es el riesgo de "ventanas solapadas" que señala el enunciado |

## 2. Qué leí

- **Mitzenmacher, Pagh y Pham (2014).** *Efficient Estimation for High Similarities Using Odd Sketches.*
  - §1.1 (Minwise Hashing Schemes): P[min π(S₁) = min π(S₂)] = J.
  - §2.2.2: el estimador parte de los *minhashes*, no de los conjuntos crudos. Por eso el baseline debe dar **el mismo conjunto** N(u) que ve el sketch.
- **Broder (1997).** *On the Resemblance and Containment of Documents.*
  - §2: la semejanza se define como un problema de intersección de **conjuntos**: r(A, B) = |A ∩ B| / |A ∪ B|.
  - §3, Teorema 1: estimación por mínimos.
- **Morin, Open Data Structures (Java).** §2.1 (ArrayStack, crecimiento) y §5.1 (ChainedHashTable): base del costo de mi materialización y del Map incremental que la usa como oráculo.

## 3. Pregunta, hipótesis y contrato

- **Pregunta (rol A).** ¿Cuánta memoria ocupa el vecindario exacto en este dominio? ¿Coincide exactamente con el vecindario incremental del motor?
- **Hipótesis.** El vecindario exacto cuesta 32 bits por contraparte. Con ≈ 7 contrapartes por cuenta (4 transferencias por cuenta en ambos sentidos), eso da ≈ 230 bits por cuenta.

**Contrato de `materialize(window, accountIndex, V)`:**
- Precondición: la ventana contiene transferencias aceptadas, sin autotransferencias y con cuentas del catálogo.
- Poscondición: N[i] = {contrapartes distintas de la cuenta i en ambos sentidos}, **sin repetidos**.

**Contrato de `jaccard(A, B)`:**
- Precondición: A y B sin repetidos.
- Devuelve |A ∩ B| / |A ∪ B|, y **0 si A ∪ B = ∅**.

**Invariante (I2 del motor):**
- simetría: v ∈ N(u) ⇔ u ∈ N(v);
- unicidad: cada contraparte aparece una vez;
- igualdad con el Map incremental: `FraudEngine.verifyAgainstRecompute` compara ambos tras cada lote y cada expiración.

## 4. Complejidad

| Operación | Tiempo | Notas |
|---|---|---|
| `materialize` | O(W · d_max) | W = transferencias vigentes. Deduplica con búsqueda lineal en la lista de cada extremo, sin Map, para ser un oráculo *independiente* del hash |
| `jaccard` | O(\|A\| · \|B\|) | Intersección por búsqueda lineal. Con d ≈ 7 es despreciable frente al recorrido de candidatos |
| Memoria | 32 · Σ\|N(u)\| bits | — |

## 5. Contraejemplo propio: por qué deduplicar

Ventana: 1→2, 1→3, 2→1, 4→2 y 4→3, más un **reenvío** de 1→2.

- **Sin deduplicar**, la lista de 1 sería [2, 3, 2, 2] (el envío, la inversa y el reenvío) y la de 4 sería [2, 3]. Una intersección ingenua que cuente los elementos de A presentes en B da 4. La unión |A| + |B| − 4 = 2, así que **J = 2 > 1**: un absurdo que inflaría la regla SIM.
- **Con deduplicar**, N(1) = {2, 3} y N(4) = {2, 3}, así que J = 1. Es lo que comprueba `CS166A`, junto con J(∅, ∅) = 0 y J({2, 3}, {1, 4}) = 0.

## 6. Resultado y recomendación

En la campaña CS166 (`bash benchmark.sh --profile cs166 …`, semillas 201–205), la memoria exacta fue de **14 925, 62 912 y 184 243 bits** para 64, 256 y 768 cuentas: unos 233–246 bits por cuenta, como predecía la hipótesis.

El Odd Sketch calibrado (128, 256) usa 256 bits por cuenta, es decir **más** memoria. Las configuraciones pequeñas (32, 64) sí ahorran (0.27×), pero degradan la precisión en hasta −0.24 ([calibración](../../results/summary/cs166_calibracion.md)).

**Mi recomendación.** En este dominio de vecindarios pequeños conviene mantener el **exacto** como camino principal. El Odd Sketch solo compensa si d̄ > n/32, es decir, con más de 8 contrapartes por cuenta para n = 256. Como mejora de mi propio módulo, Tabulation Hashing sería la opción de menor riesgo, aunque no cambiaría las alertas.

**Limitación.** El baseline exacto también se usa como *respaldo* del sketch, así que en la variante con sketch los Sets exactos siguen en memoria. La comparación de memoria es entre representaciones, no del proceso completo.
