# Requerimientos Oficiales — Proyecto Final CC232 (Grupo 2)

> **Fuente oficial:** `00_Reglamento_CC232.md`, `01_Entrega_Obligatoria_CC232.md` y `G02_Proyecto.md` (publicados el 29/11/2026 en UNI Virtual).
> **Grupo:** G02 — Detección experimental de fraude financiero sintético (*Synthetic Financial Fraud Detection*).
> **Integrantes (3):** Enrique Alejandro Paul Flores (`20222166G`), Steven Alexander Villanueva Navarro (`20244660D`), Marco Antonio Huamani Bonifacio (`20232741D`).

---

## 1. Fechas e Hitos (Hora de Lima, Perú)

| Hito | Fecha límite | Estado / Requisito |
| :--- | :--- | :--- |
| **H1** (sugerido) | **02/12/2026, 23:59** | Diseño, reparto de roles (A/B/C), lectura de CS166, fuente de datos, hipótesis y plan de pruebas. |
| **H2** (sugerido) | **07/12/2026, 23:59** | Módulo personal compilable, prueba propia, SHA, importador de datos y verificador validados. |
| **H3** (sugerido) | **13/12/2026, 23:59** | Integración, prueba conjunta, piloto y configuración experimental congelada antes de medir. |
| **H4 (OBLIGATORIO)** | **16/12/2026, 23:59** | Entrega individual en Moodle (URL + SHA personal e integrado, video, informe, `DECLARACIONES.md`, manifiesto y protocolo). |
| **Sustentación** | **18/12/2026, 08:00+** | Presencial, 15 min evaluables por estudiante sobre el SHA final entregado (sin IA ni Internet). |

---

## 2. Brechas Críticas frente al `README.md` actual

El `README.md` inicial del repositorio fue redactado antes de la publicación del enunciado oficial `G02_Proyecto.md`. Se debe alinear lo siguiente:

1. **Enfoque del motor:** El enunciado oficial evalúa reglas explicables sobre un grafo de transferencias en una ventana `[inicio, fin)` y un `k` válido: **regla de actividad** vs. **regla con similitud Jaccard de vecindarios** (no se exige GNN/GCN ni Dijkstra).
2. **Estructuras propias:** `ArrayList`, `LinkedList`, `ArrayDeque`, `TreeMap`, `TreeSet`, `PriorityQueue`, `HashMap`, `HashSet` y librerías de grafos de Java **no sustituyen** las implementaciones propias; solo se permiten como verificadores/referencia declarados por separado.
3. **Extensión CS166 obligatoria:** **Odd Sketches** (Stanford CS166 Handout 09, p. 15) comparado frente a Jaccard exacto con respaldo.
4. **Carga externa obligatoria:** Dataset `IBM HI-Small_Trans.csv` (licencia `CDLA-Sharing-1.0`), además del generador sintético propio.
5. **Repositorios:** Cada integrante debe mantener un **repositorio personal privado** con acceso de lectura para el docente, además de este **repositorio integrado**.

---

## 3. Restricciones Técnicas y Compilación

- **Java:** JDK 17 o posterior compatible con `javac --release 17`.
- **Ejecución:** Por consola (CLI), determinista, sin conexión a Internet tras obtener los datos, sin GUI ni servicios externos.
- **Convenciones:** Identificadores técnicos en inglés; comentarios y mensajes en español.
- **Scripts obligatorios en la raíz del proyecto integrado:**
  - `bash run.sh --input data/demo --output results/demo`
  - `bash test.sh --case S13` (soporta `--case S01` hasta `--case S13`)
  - `bash test.sh`
  - `bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/principal.csv`
  - `bash benchmark.sh --profile cs166 --seeds data/seeds.csv --output results/cs166.csv`

---

## 4. Contrato de Datos e Interfaces

### Entradas (CSV con cabecera y orden de columnas fijo)
- `accounts.csv`: IDs válidos para representar cuentas (una cuenta sin transacciones permanece como vértice).
- `tx.csv`: `id,tick,origen,destino,monto_céntimos` (aritmética decimal exacta en céntimos; rechazar negativos, clientes desconocidos y conflictos de `id`; `id` idéntico se cuenta una vez como multiconjunto).
- `labels.csv`: `cuenta,etiqueta` (cargado por canal separado, reservado exclusivamente a evaluación; prohibida fuga de etiquetas hacia el motor de selección).
- **Errores en lotes:** Archivos ilegibles/inválidos terminan con código distinto de cero. Orden rechazada dentro de un lote válido se registra por fila con estado y motivo sin mutar el estado ni dejar índices inconsistentes.

### Salidas
- `alerts.csv`: `posición,cuenta,puntaje,motivos` (con desempate por `id` y referencia a evidencias).
- `graph.csv`: `pares,conteos`.
- `metrics.csv`: `precisión,recobrado,falsos positivos` (marcar `NA` si denominador es cero).

### Carga externa obligatoria (`IBM HI-Small_Trans.csv`)
- Ventanas por reloj del archivo: `[12:00, 12:01)` del **2 de septiembre de 2022** (calibración) y `[12:00, 12:01)` del **9 de septiembre de 2022** (evaluación).
- Filtrar filas en USD en ambos campos de moneda; excluir de evaluación cuentas de calibración.
- Identificar cuentas por `(banco, cuenta)`, usar número de fila de origen como `id`, y convertir `Amount Paid` a céntimos exactos.

---

## 5. Roles y Matriz de las 13 Semanas (`S01`–`S13`)

**Flujo obligatorio:** Eventos validados -> Agregados por cuenta -> Grafo y atributos -> Ranking explicable.

### Reparto de responsabilidades
- **Rol A (`TransferLedger`, deduplicación y ventana):** Semanas **1, 2, 4, 8, 9**. Prueba transferencia reenviada sin duplicar importe; en CS166 implementa materialización exacta de vecindarios y prueba reenvío.
- **Rol B (`AccountGraph` y vecindarios):** Semanas **3, 6, 11, 12**. Prueba dirección y temporalidad; implementa consulta de similitud; en CS166 programa Odd Sketches y detección de saturación.
- **Rol C (`AlertRanking`, evaluación y estabilidad top-k):** Semanas **5, 7, 10, 13**. Prueba empates y denominadores cero; en CS166 implementa comparación de los dos rankings con `k` predeclarado y sin fuga.

### Cobertura curricular (`P` = operación principal, `V` = variante comparativa)
- **S01 (P, Rol A):** Arreglo dinámico propio (`TransferLedger.appendTransfer`), tamaño vs capacidad, resize geométrico, O(1) amortizado.
- **S02 (V, Rol A):** SLList vs DLList con centinela (`TransferWindow.expireTransfer`), inserción/eliminación local O(1) y localización O(n).
- **S03 (P, Rol B):** Pila LIFO, cola circular FIFO y Deque (`TransferBatch.replayBatch`), reversión LIFO de lote fallido.
- **S04 (V, Rol A):** BST con `root`, `parent`, `n` (`AccountOrder.findAccount`), búsqueda/inserción/inorder.
- **S05 (V, Rol C):** Eliminación en BST 0/1/2 hijos y raíz (`AccountOrder.deactivateAccount`).
- **S06 (V, Rol B):** AVL con alturas y rotaciones LL/RR/LR/RL (`BalancedAccounts.loadAccountCut`) + contratos y terminación.
- **S07 (P, Rol C):** Min-heap propio sobre arreglo (`AlertRanking.extractTop`), `heapify` O(n) vs inserciones O(n log n), desempate total por `id` + contratos.
- **S08 (P, Rol A):** Tabla hash con encadenamiento propio (`TransferIds.registerId`), colisiones, `add/contains/remove`.
- **S09 (P, Rol A):** Factor de carga `alpha = n/m` y rehash geométrico (`TransferIds.growSeen`) + contratos.
- **S10 (P, Rol C):** `Map` encadenado y `Set` hash vs `Set` AVL (`AccountStats.updateCounts`), frecuencias y contrapartes únicas.
- **S11 (P, Rol B):** Grafo simple (lista vs matriz de adyacencia) y BFS (`AccountGraph.traceReachability`), marcado al encolar + contratos.
- **S12 (V, Rol B):** DFS recursivo e iterativo (`WHITE/GRAY/BLACK`), ciclos dirigidos y componentes débiles en vista no dirigida (`AccountGraph.scanIslands`) + contratos.
- **S13 (P, Rol C):** Integración y selección por operación dominante (`FraudEngine.publishAlerts`), fuente de verdad e índices consistentes ante fallos + contratos.

*Nota:* Toda prueba `S01`–`S13` debe cubrir vacío, singleton, entrada inválida, duplicados, empates, aserción falsable y explicación del defecto que detectaría.

---

## 6. Protocolo Experimental y CS166

### Comparación Principal
- **Variantes (2):** Regla de actividad vs. Regla de actividad + Jaccard exacto (mismo universo y `k`).
- **Tamaños (3):** `64`, `256`, `768` cuentas (fijar razón transacciones/cuenta).
- **Regímenes (3):** Normal (disperso), Estructurado (anillos ficticios y contrapartes compartidas), Adversarial (comercio legítimo concentrado y duplicados).
- **Repeticiones:** 1 corrida por configuración para conteos deterministas (18 corridas); 5 semillas emparejadas si hay aleatoriedad (90 corridas).
- **Métricas:** Conteos de operaciones (prioritario), `precision@k`, `recall`, falsos positivos, memoria y tiempo por lote (opcional/descriptivo con calentamiento JVM y 5 repeticiones).

### Extensión CS166 (Odd Sketches, p. 15)
- **Comparación:** Jaccard exacto vs. Odd Sketches con respaldo exacto fuera de régimen / denominador nulo.
- **Alcance:** 3 configuraciones predefinidas de tamaño y régimen distintos.
- **Métricas:** MAE, cambios de orden, coincidencia de alertas, uso de memoria, cobertura y costo del respaldo, prueba de saturación.

---

## 7. Estructura Obligatoria de Entregables y Uso de IA

### Repositorio integrado (`CC232-Proyecto-Final`)
- `README.md`, `CONTRIBUTIONS.md`, `DECLARACIONES.md`
- `src/`, `tests/`, `scripts/`, `run.sh`, `test.sh`, `benchmark.sh`
- `data/` (`SOURCES.md`, `manifest.csv`, `SHA256SUMS.txt`)
- `experiments/` (`protocol.md`, `configuration.json`), `results/` (`raw/`, `logs/`, `summary/`)
- `docs/` (`Informe_Tecnico.md` 8–12 págs, `Matriz_CC232.md`, `evidencia/<ROL>.md`, `research/<ROL>.md`)

### Repositorio personal de cada integrante (privado con acceso al docente)
- `README.md`, `CONTRIBUTIONS.md`, `DECLARACIONES.md`, `src/`, `tests/`, `docs/evidencia/<ROL>.md` (13 filas), `docs/research/<ROL>.md` (1–2 págs), `experiments/`, `results/`, `run.sh`, `test.sh`.

### Uso de IA y Evaluación (20 pts)
- **Política de IA:** Permitido solo consultar conceptos generales (sin pasar la consigna ni código evaluado), documentación y corrección ortográfica superficial, declarando todo en `DECLARACIONES.md`. **Prohibido** generar código, pseudocódigo, diseño, invariantes, pruebas, experimentos o informes con IA.
- **Rúbrica:** Trabajo integrado/personal (4 pts) + Video 8–10 min con participación de los 3 (4 pts) + Sustentación presencial individual de 15 min (12 pts).
