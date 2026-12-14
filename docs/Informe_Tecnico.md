# Informe técnico: G02, detección experimental de fraude financiero sintético

CC-232 Algoritmos y Estructuras de Datos en Java, 2026-2. Roles A, B y C (versión de práctica; ver [DECLARACIONES.md](../DECLARACIONES.md)).

- **Código que produjo los resultados:** `7248a4b`.
- **Datos:** [data/SOURCES.md](../data/SOURCES.md).
- **Protocolo:** [experiments/protocol.md](../experiments/protocol.md).

Cada número de este informe enlaza a un archivo de `results/` y al comando que lo reproduce (§8).

## 1. Problema, preguntas e hipótesis

Un equipo de analistas puede revisar **k cuentas** por ventana de tiempo. El sistema recibe transferencias (`tx.csv`), las valida, mantiene agregados por cuenta y un grafo dirigido de transferencias, y publica un **ranking explicable**: cada alerta lleva su puntaje, sus motivos y tres transferencias vigentes como evidencia.

El objetivo es detectar patrones plantados (anillos con mulas) y estudiar los falsos positivos que provoca el comercio legítimo concentrado.

| Id | Pregunta | Hipótesis (declarada en el protocolo antes de medir) |
|---|---|---|
| P | Con el mismo k, ¿la similitud de vecindarios mejora la precision@k frente al umbral de actividad? | SIM > ACT en el régimen estructurado. El efecto puede desaparecer en redes concentradas |
| SP1 | ¿Se conserva la precisión con comercios muy activos? | ACT cae en adversarial y SIM cae menos |
| SP2 | ¿Cuánto pesa la representación del vecindario en el costo? | Set hash < Set AVL en comparaciones, con alertas idénticas |
| CS166 | ¿Conserva el Odd Sketch la salida de revisión con menos memoria? | Memoria < exacto, Δ precision@k ≥ −0.05 y coincidencia del top-k ≥ 0.80 |

## 2. Literatura

- **Broder (1997)**, *On the Resemblance and Containment of Documents*.
  - §2: semejanza como intersección de conjuntos, J = |A ∩ B| / |A ∪ B|.
  - §3, Teorema 1: el mínimo de una permutación coincide con probabilidad J (MinHash).
- **Mitzenmacher, Pagh y Pham (2014)**, *Efficient Estimation for High Similarities Using Odd Sketches*.
  - §2.1: construcción por paridad y Lema 1 (XOR = sketch de la diferencia simétrica).
  - §2.2: estimador por poissonización.
  - §2.2.2: Ĵ = 1 + (n/4k)·ln(1 − 2z/n).
  - §3.1–3.2: parámetros k = n/(4(1 − J₀)) y ventaja solo con similitudes altas.
- **Stanford CS166, Suggested Project Topics (2021).** Odd Sketches (p. 15), Tabulation Hashing (p. 12) y HyperLogLog (p. 12). Las tres opciones se analizan en las fichas [A](research/A.md), [B](research/B.md) y [C](research/C.md).
- **Morin, Open Data Structures (Java).** §2.1 ArrayStack, §5.1 ChainedHashTable y hashing multiplicativo, cap. 12 grafos y recorridos. Es la base de las estructuras del curso adaptadas.
- **Suzumura y Kanezashi, IBM AMLSim** (referencia de dominio) y **Altman et al. (2023)**, que generó el benchmark IBM AML usado como carga externa.

## 3. Diseño y contratos

### 3.1 Flujo y módulos

```text
tx.csv ──► [A] validación + TransferIds (hash) + TransferLedger (arreglo)   fuente de verdad
              │  lotes: [B] TransferBatch (cola circular + pila LIFO)
              ▼
           [A] ventana DLList ──► [C] AccountStats (Map de pares, Sets de vecinos)
              │                    [A/C] corte de auditoría BST (cuentas activas)
              ▼  en cada consulta
           [B] AccountGraph (lista) ─ BFS alcance, DFS ciclo, componentes débiles
           [B] NeighborhoodSimilarity (Jaccard exacto u Odd Sketch con respaldo)
              ▼
           [C] AlertRanking (heap top-k) ──► alerts.csv, graph.csv, audit.csv
           [C] Evaluator (labels.csv, canal separado) ──► metrics.csv
```

### 3.2 Contrato de entrada y salida (H1)

**Ventana y validación.**
- La ventana es **[inicio, fin)**.
- Validación por fila, en orden: formato, id > 0, tick ≥ 0, monto ≥ 0, tick dentro de la ventana, cuentas conocidas, sin autotransferencia y, por último, el id.
- Una fila rechazada queda en `rows.csv` con su estado y su motivo, y **no muta** el estado.

**Duplicados.**
- **Reenvío** (mismo id y mismo contenido): se cuenta una vez y no muta.
- **Conflicto** (mismo id y otro contenido): el lote falla y sus filas aplicadas se deshacen en orden LIFO (`REVERTIDA`). Las filas restantes pasan a `NO_PROCESADA` y los lotes confirmados no se tocan.
- Los lotes son bloques consecutivos de B filas bien formadas.

**Salida y códigos.**
- Salidas: `alerts.csv` (`posicion,cuenta,puntaje,motivos`), `graph.csv` (`origen,destino,conteo`) y `metrics.csv` (precisión, recall y FP, con NA si el denominador es 0).
- Un archivo ilegible o inválido termina con código 2.

**Reglas.**
- N(u) = contrapartes distintas en **ambas direcciones**, con J(∅, ∅) = 0.
- Elegibilidad: actividad ≥ θ.
- ACT: actividad·1000.
- SIM: actividad·(1000 + J\*), con J\* en milésimas sobre los candidatos a distancia 2 en la proyección no dirigida.
- Desempate: puntaje descendente y luego id ascendente.
- Una cuenta sin actividad sigue siendo un vértice: cuenta en las componentes, pero no es elegible.

### 3.3 Selección por operación dominante (S13)

| Necesidad | Operación dominante | Elegida | Por qué |
|---|---|---|---|
| Historial aceptado | Anexar y leer por posición | Arreglo dinámico ×2 | O(1) amortizado; las copias totales son < 2n (S01: 1000 altas, < 2000 copias) |
| Deduplicación | `contains(id)` en cada fila | Hash encadenado 2^d | O(1) esperado frente a O(log n) en un árbol; el orden no hace falta |
| Ventana | Expirar el frente y revertir el final | DLList con centinela | Ambos extremos en O(1); en SLList, `removeLast` es O(n) (S02) |
| Lotes | FIFO de llegada y LIFO para deshacer | Cola circular y pila | O(1) amortizado y O(1) |
| Frecuencias y vecinos | put, get y containsKey | Map y Set hash | 2.6–4.3 veces menos comparaciones que con AVL (SP2) |
| Auditoría ordenada | Inorder y búsqueda por id | BST | Basta para auditar; el AVL se mide como variante (S06) |
| Alcance y ciclos | Recorrer vecinos | Lista de adyacencia | O(V + E) con E ≈ 4V ≪ V² (S11) |
| Top-k | k extracciones de n candidatos | Heap con heapify | O(n + k log n) frente a O(n log n) al ordenar todo |

## 4. Correctitud y costos

Las invariantes se comprueban en dos lugares: en cada corrida, con `FraudEngine.verifyAgainstRecompute` (I1–I5, ver README), y en las pruebas S01–S13. En el registro hay **198 aserciones correctas y 0 fallidas** ([results/logs/tests.log](../results/logs/tests.log), comando `bash test.sh`).

Contratos y terminación de las semanas que el reglamento exige justificar:

**S06 AVL (`BalancedAccounts.add`).**
- Pre: el árbol es AVL (|fb| ≤ 1 y alturas correctas).
- Post: el árbol es AVL, contiene x y el tamaño crece en 1 si x no estaba (un duplicado no cambia nada).
- Termina porque la recursión desciende un nivel por llamada, con h = O(log n) niveles. Cada rotación es O(1) y hay a lo sumo una rotación simple o doble por inserción.
- Costo: O(log n) peor caso.
- Verificador independiente: recalcula las alturas sin leer las almacenadas.

**S07 Heap (`AlertHeap`).**
- Pre de `remove`: n > 0.
- Post: devuelve la mejor alerta según (puntaje desc, id asc); el resto mantiene la propiedad del heap y el multiconjunto.
- `bubbleUp` y `trickleDown` terminan porque el índice sube o baja estrictamente, con ≤ log₂ n pasos.
- Costos: heapify O(n) peor caso (suma de alturas); `extractTop` O(n + k log n).
- Medido: 2026 frente a 8194 comparaciones con 1023 altas crecientes (S07).

**S09 Rehash (`ChainedHashMap.resize`).**
- Pre: n + 1 > m al insertar una clave nueva.
- Post: m = 2^d con 2^d > n; cada clave está en `hash_d(clave)`; n y los valores no cambian.
- Termina porque recorre m buckets viejos y cada nodo una vez: Θ(n + m).
- La duplicación hace que el costo de reconstruir sea O(1) amortizado por alta. Las búsquedas son O(1) *esperado*, bajo hash multiplicativo y carga ≤ 1, y O(n) peor caso con todas las claves en un bucket.

**S11 BFS (`traceReachability`).**
- Pre: 0 ≤ fuente < V.
- Post: dist[v] = longitud del camino dirigido más corto, o −1 si no hay; cada vértice se encola a lo sumo una vez (marcado al encolar).
- Termina porque hay ≤ V encolados y cada lista de salida se recorre una vez.
- Costo: O(V + E) con lista y O(V²) con matriz. Espacio auxiliar O(V).

**S12 DFS (`findCycleIterative`).**
- Post: hay ciclo si y solo si existe un arco hacia un vértice GRAY (en el camino activo); d[v] < f[v] y los intervalos están anidados.
- Termina porque cada vértice pasa WHITE → GRAY → BLACK una sola vez y cada marco avanza su índice de vecino.
- Costo: O(V + E).
- La versión iterativa usa una pila de marcos explícita: con una cadena de 200 000 vértices termina, mientras que la recursiva desborda la pila de la JVM (S12).

**S13 Motor (`apply`, `undo`, `expire`, `publishAlerts`).**
- Pre de `undo`: la transferencia es la última aplicada (LIFO).
- Post de cualquier operación rechazada: `snapshot()` idéntico (I5).
- Post de `publishAlerts`: ≤ k alertas, cuentas distintas, orden total y evidencia vigente.
- Costos:
  - mutación O(1) esperado por fila (hash, arreglo amortizado, DLList);
  - expiración O(W), porque `expireBefore` recorre toda la ventana de W transferencias, más O(h) del BST por cada cuenta que queda sin actividad;
  - consulta O(V + E) para el grafo + O(Σ grado²) para los candidatos + O(V + k log V) para el top-k.

**Extensión (Odd Sketch).**
- Contrato: S ≠ ∅; Ĵ definido si y solo si 2z < n; se estima solo dentro del régimen 2z/n ≤ 0.63 y, fuera de él, se usa el exacto.
- Invariante: XOR de sketches = sketch de la diferencia simétrica (Lema 1).
- Costo: k·|S| hashes al construir y O(n/64) palabras por par.
- Detalle en [research/B.md](research/B.md).

## 5. Matriz de las 13 semanas

La matriz completa, con operación, archivo y método, invariante, costo, prueba y responsable por semana, está en [Matriz_CC232.md](Matriz_CC232.md). Resumen:

- **Operaciones del producto (P):** S01, S03, S07, S08, S09, S10, S11 y S13.
- **Variantes (V):** S02, S04, S05, S06 y S12. Todas se pueden elegir por CLI: `--window`, `--index`, `--set`, `--graph` y `--dfs`.

Con las cinco variantes alternativas a la vez (`--graph matrix --dfs rec --set avl --index avl --window sll`) la demo publica **las mismas alertas**: equivalencia semántica.

## 6. Extensión avanzada: Odd Sketch con respaldo exacto

**Baseline.** Jaccard exacto con Sets de vecinos.

**Variante.**
- MinHash con k funciones (SplitMix64 con sal).
- Sketch de paridad de n bits.
- Estimador de §2.2.2, con respaldo exacto fuera del régimen.

**Calibración.**
- Tres candidatos con la misma razón 4k/n = 2, es decir k = n/(4(1 − J₀)) con J₀ = 0.5, como en §3.2 del artículo: (32, 64), (64, 128) y (128, 256).
- Se usan las semillas 101–105 y la regla "menos bits con MAE ≤ 0.10; si ninguno, menor MAE". Ninguno alcanzó 0.10, así que se eligió **(128, 256)**.

**Evaluación.** Tres configuraciones predefinidas (64 normal, 256 estructurado y 768 adversarial), con 5 pares de semillas (entrada 201–205 y sketch 1201–1205). Los resultados están en §8.3.

## 7. Datos y método

**Entradas.**
- **Controles sintéticos** (`Generator`, con reglas fijas):
  - V ∈ {64, 256, 768} y 4 transferencias por cuenta;
  - max(1, V/64) grupos de 6 cuentas (anillo de 4 + 2 mulas), con etiqueta 1;
  - normal: mulas sin contrapartes compartidas;
  - estructurado: mulas compartidas con retorno;
  - adversarial: además, comercios que reciben el 70 % del fondo, ~10 % de reenvíos y ~1 % de filas inválidas.
- **Carga externa:** IBM AML HI-Small, CDLA-Sharing-1.0.
  - Calibración: minuto 2022/09/02 12:00, con 186 filas USD y 347 cuentas.
  - Evaluación: minuto 2022/09/09 12:00, con 155 filas, 301 cuentas y sin cuentas de calibración.
  - Importes en céntimos exactos; dos cuentas positivas por partición ([SOURCES.md](../data/SOURCES.md)).

**Método.**
- k = ⌊V/16⌋, fijado a priori.
- θ ∈ {1, 2, 3}, calibrado en las semillas 101–105:
  - en los datos sintéticos los tres candidatos empatan en ACT (0.154), así que se mantiene θ = 2;
  - en IBM gana θ = 1 ([calibracion.md](../results/summary/calibracion.md), [externa_calibracion.md](../results/summary/externa_calibracion.md)).
- Evaluación con 5 semillas emparejadas (201–205): ACT y SIM sobre la misma entrada. Son 90 filas.
- La eficiencia se reporta en conteos de operaciones. No se mide tiempo de reloj (es opcional según la guía).
- Cada fila del CSV registra semilla, huella de la entrada, huella de la configuración, SHA del código, verificación y estado.

**Piloto (H3).** Se corrió solo con semillas de calibración y mostró dos problemas:
1. Un régimen 0.8 demasiado permisivo (MAE 0.27, dominado por pares con J bajo).
2. La necesidad de separar la calibración externa.

Ambos cambios quedaron en la bitácora del protocolo (versión 2) **antes** de usar las semillas de evaluación.

## 8. Resultados

Comandos:
- `bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/raw/principal.csv`;
- lo mismo con `cs166` y `externa`;
- `java -cp out Main summarize`.

Todas las corridas terminaron con verificación OK: 90/90, 30/30 y 2/2.

### 8.1 Comparación principal (P y SP1): [principal.md](../results/summary/principal.md)

Precision@k: media de 5 semillas, con [mín, máx]. Δ = SIM − ACT por semilla.

| V | Régimen | k | ACT | SIM | Δ media | Semillas SIM>ACT / = / < |
|---|---|---|---|---|---|---|
| 64 | normal | 4 | 0.100 [0, 0.25] | 0.150 [0, 0.50] | +0.050 | 1 / 4 / 0 |
| 64 | estructurado | 4 | 0.250 [0, 0.50] | 0.300 [0, 0.75] | +0.050 | 1 / 4 / 0 |
| 64 | adversarial | 4 | 0.050 [0, 0.25] | 0.050 [0, 0.25] | 0.000 | 1 / 3 / 1 |
| 256 | normal | 16 | 0.063 [0, 0.125] | 0.063 [0, 0.125] | 0.000 | 0 / 5 / 0 |
| 256 | estructurado | 16 | 0.150 [0.063, 0.25] | 0.313 [0.25, 0.438] | **+0.163** | 5 / 0 / 0 |
| 256 | adversarial | 16 | 0.063 [0, 0.188] | 0.213 [0.125, 0.313] | **+0.150** | 5 / 0 / 0 |
| 768 | normal | 48 | 0.046 [0, 0.104] | 0.063 [0, 0.125] | +0.017 | 3 / 2 / 0 |
| 768 | estructurado | 48 | 0.158 [0.125, 0.25] | 0.421 [0.375, 0.458] | **+0.263** | 5 / 0 / 0 |
| 768 | adversarial | 48 | 0.071 [0.021, 0.104] | 0.263 [0.208, 0.313] | **+0.192** | 5 / 0 / 0 |

**P (se confirma en estructurado).**
- Con 256 y 768 cuentas, SIM supera a ACT en las 5 semillas, y el efecto crece con el tamaño.
- Con 64 cuentas, k = 4 es demasiado pequeño para distinguir: 4 de 5 semillas empatan.
- En normal, sin contrapartes compartidas, el efecto es nulo o mínimo, como se esperaba.

**SP1.**
- ACT cae en adversarial (0.05–0.07) porque los comercios concentran la actividad: ese es el falso positivo que estudia el enunciado.
- SIM **conserva** 0.21–0.26 con 256 y 768 cuentas, incluso por encima de ACT en estructurado.
- La parte de la hipótesis que decía que "el efecto puede desaparecer en redes concentradas" **no se observa** en estos tamaños; solo en V = 64 el efecto es nulo.

**Recall.** Va de 0.03 a 0.28, porque k = V/16 es menor que el número de positivos (6·V/64 = 1.5·k). El recall máximo alcanzable es k / positivos ≈ 0.67.

### 8.2 Costo de la representación del vecindario (SP2)

| V | Régimen | Comparaciones Set hash | Comparaciones Set AVL | AVL/hash | Alertas iguales |
|---|---|---|---|---|---|
| 64 | normal | 5 639 | 23 980 | 4.25 | 5/5 |
| 256 | estructurado | 37 384 | 161 214 | 4.31 | 5/5 |
| 768 | adversarial | 322 696 | 1 343 580 | 4.16 | 5/5 |

El rango completo en las 9 celdas va de 2.57 a 4.31. En las 45 corridas SIM las alertas fueron idénticas con hash y con AVL.

La razón crece como log₂ d: el AVL compara O(log d) por pertenencia, frente a ≈ 1–2 sondeos del hash. En adversarial con V = 64 la razón baja a 2.57, porque los comercios tienen vecindarios grandes y la búsqueda en hash también recorre más.

Otros conteos ([principal.md](../results/summary/principal.md)):
- copias del ledger: 255, 1023 y 4095, es decir < 2n para n = 4V;
- comparaciones del heap: ≈ 150, ≈ 680 y ≈ 2 240, lineales en V.

### 8.3 Extensión CS166: [cs166.md](../results/summary/cs166.md)

| Config. | Δ precisión | Coincidencia top-k | Cambios de orden | Cobertura | MAE | Memoria sketch/exacto |
|---|---|---|---|---|---|---|
| 64 normal | 0.000 | 0.900 [0.75, 1] | 1.6 | 0.002 | 0.220 | 1.10 |
| 256 estructurado | −0.025 | 0.963 [0.875, 1] | 7.6 | 0.000 | 0.257 | 1.04 |
| 768 adversarial | 0.000 | 0.950 [0.938, 0.958] | 22.6 | 0.002 | 0.156 | 1.06 |

**Veredicto.**
- Las condiciones de precisión (≥ −0.05) y de coincidencia (≥ 0.80) **se cumplen**.
- La de memoria (< 1) **no se cumple**, así que la hipótesis CS166 se **rechaza**.

**Causa.** Los vecindarios tienen ≈ 7 contrapartes, unos 233–246 bits exactos por cuenta, frente a los 256 bits del sketch.

**Compromiso en calibración** ([cs166_calibracion.md](../results/summary/cs166_calibracion.md)). Con (32, 64) la memoria baja a 0.27×, pero:
- la precisión cae hasta −0.24;
- el MAE sube a 0.42, porque los pares con J ≈ 0 entran por ruido en el régimen (prueba CS166B: 10/400 con 64 bits frente a 0/400 con 256 bits);
- como J\* es un máximo sobre candidatos, esos falsos inflan los puntajes.

### 8.4 Carga externa IBM: [externa.md](../results/summary/externa.md)

Partición de evaluación, θ = 1 (calibrado) y k = ⌊301/16⌋ = 18.

| Variante | Alertas | Positivos | VP | Precisión | Recall |
|---|---|---|---|---|---|
| ACT | 18 | 2 | 1 | 0.056 | 0.50 |
| SIM | 18 | 2 | 2 | 0.111 | 1.00 |

El flujo completo funciona sobre datos externos:
- importación exacta;
- 155 filas aceptadas, 0 rechazadas;
- verificación OK.

**No se generaliza.** Con dos positivos, un VP más duplica la precisión. Además, en la calibración externa SIM obtuvo 0 VP con θ = 1 ([externa_calibracion.md](../results/summary/externa_calibracion.md)), así que el signo no es estable entre particiones.

## 9. Limitaciones y amenazas a la validez

- **Fraude artificial.** El anillo con mulas compartidas favorece por construcción a una señal de vecindarios compartidos. Los controles sintéticos sirven para comprobar la correctitud y la dirección del efecto, no para estimar el desempeño real.
- **Sesgo de clases y k.** Los positivos son 1.5·k, así que el recall está acotado. Las conclusiones se refieren a precision@k con k = V/16.
- **θ no discrimina** en los datos sintéticos: las cuentas que compiten por el top-k tienen actividad muy superior a 3, así que θ ∈ {1, 2, 3} no cambia el ranking y su calibración es poco informativa. En IBM sí cambia el resultado.
- **Carga externa.** Dos positivos por partición, todas las filas de un minuto con el mismo tick y filtro USD (≈ 60 % de las filas de cada minuto se descartan por moneda).
- **Pocas repeticiones.** Con 5 semillas no hay pruebas de significancia: solo se reportan el signo por semilla y el rango.
- **Memoria del sketch.** Con respaldo exacto, los Sets exactos siguen en memoria. La columna compara representaciones, no el proceso completo.
- **Tiempo.** No se midió tiempo de reloj. Los conteos no capturan efectos de caché ni de la JVM.

## 10. Aportes individuales

Los detalles están en [CONTRIBUTIONS.md](../CONTRIBUTIONS.md) y en las fichas de evidencia [A](evidencia/A.md), [B](evidencia/B.md) y [C](evidencia/C.md).

| Rol | Aporte |
|---|---|
| **A** | Ledger dinámico, ventana SLL/DLL, BST de auditoría, ids con hash encadenado y rehash, generador e importador IBM. CS166-A: vecindarios exactos (baseline y oráculo) |
| **B** | Lotes con cola circular y reversión LIFO, AVL, grafo lista/matriz con BFS y DFS (recursivo e iterativo) y componentes débiles. CS166-B: Odd Sketch con régimen y saturación |
| **C** | Map y Set de frecuencias, heap top-k, motor integrado con verificación por recálculo, evaluación separada, CLI y campañas. CS166-C: comparación de rankings sin fuga |

## Anexo: reproducción desde un clon limpio

```bash
bash test.sh                                   # 198 aserciones, salida 0
bash run.sh                                    # demo -> results/demo
bash scripts/verify_data.sh                    # huellas de data/
for p in calibracion cs166_calibracion externa_calibracion principal cs166 externa; do
  bash benchmark.sh --profile $p --seeds data/seeds.csv --output results/raw/$p.csv
done
java -cp out Main summarize                    # results/summary/*.md
```

Entorno de las corridas: Linux (Fedora), OpenJDK 25.0.5 compilando con `--release 17` (registrado en `results/logs/*.log`). Los resultados son deterministas: con el mismo código, configuración y semillas, los CSV son idénticos.
