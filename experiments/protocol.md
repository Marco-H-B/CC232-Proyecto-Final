# Protocolo experimental: G02, detección de fraude sintético

Versión 2, congelada el 2026-12-13 antes de las corridas definitivas (las de las semillas de evaluación). Los cambios respecto al piloto están en la [bitácora](#bitácora-de-cambios) al final.

## 1. Preguntas e hipótesis

| Id | Pregunta | Hipótesis declarada antes de medir |
|---|---|---|
| P | Con el mismo presupuesto de revisión k, ¿la similitud de vecindarios mejora la precision@k frente al umbral de actividad? | Con el mismo k, SIM supera a ACT en precision@k en el régimen **estructurado** (contrapartes compartidas). El efecto puede desaparecer en redes concentradas (adversarial). |
| SP1 | ¿Se conserva la precisión cuando hay comercios legítimos muy activos? | ACT pierde precisión en **adversarial**, porque los comercios encabezan la actividad. SIM pierde menos. |
| SP2 | ¿Cuánto pesa la representación del vecindario en el costo? | El Set hash hace menos comparaciones de clave que el Set AVL (O(1) esperado frente a O(log d)), con alertas idénticas. |
| CS166 | Frente al Jaccard exacto, ¿conserva el Odd Sketch la salida de revisión bajo un presupuesto de memoria? | El Odd Sketch usa **menos memoria** que el vecindario exacto (cociente < 1) y la precision@k cae **como mucho 0.05** en promedio, con una coincidencia media del top-k **≥ 0.80**. |

Un resultado negativo se informa tal cual (reglamento §8).

## 2. Las dos decisiones comparadas

1. **Comparación principal.** Regla ACT frente a regla SIM, con el mismo universo de cuentas, la misma ventana, el mismo k y la misma θ.
2. **Segunda decisión (extensión CS166).** Jaccard exacto (baseline: Set de vecinos) frente a Odd Sketch con respaldo exacto.

### Reglas congeladas (implementadas en `src/c_ranking/FraudEngine.java`)

- **Vecindario N(u):** contrapartes distintas de u en **ambas direcciones** dentro de la ventana [inicio, fin).
- **Elegibilidad:** actividad(u) ≥ θ. Actividad = número de transferencias vigentes en las que participa u.
- **ACT:** puntaje = actividad × 1000.
- **SIM:** puntaje = actividad × (1000 + J\*). J\* = max J(N(u), N(w)) en milésimas (piso de 1000·J), sobre los candidatos w a distancia 2 de u en la proyección no dirigida. J(∅, ∅) = 0. Si hay empate de J, el par es el w de id menor.
- **Desempate final:** mayor puntaje primero; con igual puntaje, el id de cuenta menor.
- **k = ⌊V / 16⌋**, fijado a priori: k = 4, 16 y 48 para V = 64, 256 y 768. Las etiquetas no intervienen en la selección.

## 3. Variables

- **Independientes:** variante (ACT, SIM), tamaño V ∈ {64, 256, 768} y régimen ∈ {normal, estructurado, adversarial}.
- **Dependientes de calidad (dominio):** precision@k, recall@k, VP y FP. Si el denominador es 0, la métrica vale NA.
- **Dependientes de costo (conteos deterministas):**
  - sondeos hash en la ingesta;
  - copias del ledger al crecer;
  - comparaciones del corte BST;
  - comparaciones del heap;
  - pares candidatos y pasos para generarlos;
  - comparaciones de clave del Set hash y del Set AVL;
  - bits de la representación de vecindarios.
- **Tiempo de reloj:** no se mide. Es opcional según la guía, y los conteos son la métrica principal de eficiencia. El "tiempo por lote" del enunciado se reemplaza por los conteos por lote de ingesta, que son reproducibles.

## 4. Entradas

### Generador sintético

Las reglas están en el encabezado de `src/a_ledger/Generator.java`. Estas entradas son controles de correctitud y escala, no evidencia del dominio.

| Parámetro | Valor |
|---|---|
| `tx_por_cuenta` | 4 (razón transacciones/cuenta) |
| `ventana_ticks` | 1000 |
| `lote` | 100 |
| Grupos de fraude | max(1, V/64), cada uno con 4 cuentas de anillo y 2 mulas |

Regímenes:
- **normal:** anillo + mulas sin contrapartes compartidas.
- **estructurado:** anillo + mulas compartidas + retorno al anillo.
- **adversarial:** lo mismo que estructurado, más max(1, V/32) comercios que reciben el 70 % del fondo, ~10 % de reenvíos exactos y ~1 % de filas inválidas.

### Semillas (`data/seeds.csv`)

| Partición | Semillas | Uso |
|---|---|---|
| desarrollo | 1, 2, 3 | pruebas y exploración |
| calibracion | 101–105 | elegir θ y la configuración del sketch |
| evaluacion | 201–205 | resultados reportados |

Cada semilla lleva emparejada una semilla de sketch: 1101–1105 en calibración y 1201–1205 en evaluación. Las semillas de evaluación no se usan hasta congelar esta versión.

### Carga externa

IBM AML `HI-Small_Trans.csv`. La adaptación está en `data/SOURCES.md`:
- calibración: minuto 2022/09/02 12:00;
- evaluación: minuto 2022/09/09 12:00.

Se aplican la misma regla de k (⌊V/16⌋) y el mismo criterio de θ.

## 5. Repeticiones y emparejamiento

| Campaña | Diseño | Filas |
|---|---|---|
| Principal | 3 tamaños × 3 regímenes × 2 variantes × 5 semillas emparejadas | 90 |
| CS166 | 3 configuraciones predefinidas × 5 pares de semillas (entrada, sketch) | 30 (15 exactas + 15 sketch) |
| Externa | Una configuración pertinente | — |

**Principal.** ACT y SIM usan la misma entrada para cada semilla. SIM se repite con el Set AVL (SP2) y se comprueba que las alertas sean idénticas.

**CS166.** Configuraciones predefinidas, con tamaños y regímenes distintos: 64:normal, 256:estructurado y 768:adversarial. Exacto y sketch usan la misma entrada.

**Externa.** Una configuración pertinente: una partición y un θ. Como la entrada es fija, los conteos son deterministas.

## 6. Reglas de selección (en semillas de calibración, antes de evaluar)

- **θ:** se prueban los candidatos {1, 2, 3}. Gana el de mayor precision@k media de ACT; en empate se conserva el valor a priori 2. La implementación está en `Summarize.calibration` (`results/summary/calibracion.md`). En la carga externa se aplica el mismo criterio en su partición de calibración (`externa_calibracion.md`).
- **Odd Sketch:** candidatos (k, bits) ∈ {(32, 64), (64, 128), (128, 256)}. Los tres usan la misma razón 4k/n = 2. Gana la configuración con menos bits cuyo MAE medio sea ≤ 0.10; si ninguna cumple, la de menor MAE (`cs166_calibracion.md`).
- **Régimen del estimador:** se estima solo si 2z/n ≤ 0.63; fuera de él se usa el Jaccard exacto como respaldo. Con 4k/n = 2 se cumple E[1 − 2z/n] = e^{−2(1−J)}, de modo que 0.63 ≈ 1 − e^{−1} corresponde a Ĵ ≥ 0.5 ("alta similitud", que es el uso que propone la fuente). La cobertura (fracción estimada) y el costo del respaldo se registran en cada fila.

## 7. Criterios de exclusión y control

- No se excluyen semillas ni filas. Una corrida que falla deja su fila con `estado` = FALLO y las métricas en NA.
- Cada fila registra lo siguiente:
  - verificación contra recálculo (`verificacion`);
  - huella SHA-256 de la entrada (`huella_entrada`) y de la configuración (`huella_config`);
  - SHA del código (`sha_codigo`, con `-dirty` si hay cambios sin commit en `src`, `tests`, `experiments` o `data/seeds.csv`);
  - semilla.
- Oráculos independientes:
  - `ExactNeighborhoods`: vecindarios materializados sin Map;
  - `FraudEngine.rebuiltFromLedger`: recálculo desde la fuente de verdad;
  - las pruebas S01–S13 y CS166A/B/C (`bash test.sh`).

## 8. Análisis

- Medias por celda (tamaño × régimen × variante), con rango [mín, máx] sobre las 5 semillas.
- Δ emparejado por semilla (SIM − ACT y sketch − exacto) y el número de semillas en que Δ > 0, = 0 y < 0.
- No se hacen pruebas de significancia: con 5 semillas solo se describe el signo y la magnitud. No se afirma superioridad si los rangos se solapan y el signo no es consistente.

## 9. Presupuesto de CPU y memoria

Un núcleo y el heap por defecto de la JVM. En el piloto, cada campaña completa terminó en menos de 2 s y la importación de IBM en unos 2 s (lectura en flujo de 475 MB). La prueba S12 usa una cadena de 200 000 vértices; es el único caso pesado y está aislado en `test.sh`.

## 10. Comandos

```bash
bash benchmark.sh --profile calibracion         --seeds data/seeds.csv --output results/raw/calibracion.csv
bash benchmark.sh --profile cs166_calibracion   --seeds data/seeds.csv --output results/raw/cs166_calibracion.csv
bash benchmark.sh --profile externa_calibracion --seeds data/seeds.csv --output results/raw/externa_calibracion.csv
# congelar theta, sketch_k, sketch_bits y externa_theta en experiments/configuration.json (commit)
bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/raw/principal.csv
bash benchmark.sh --profile cs166     --seeds data/seeds.csv --output results/raw/cs166.csv
bash benchmark.sh --profile externa   --seeds data/seeds.csv --output results/raw/externa.csv
java -cp out Main summarize --input-dir results/raw --output-dir results/summary
```

## Bitácora de cambios

| Fecha | Versión | Cambio | Motivo |
|---|---|---|---|
| 2026-12-13 | 1 (piloto) | Primera configuración: `sketch_max_ratio` = 0.8, candidatos (32, 64) y (64, 128), y un perfil `externa` que corría ambas particiones con k = 10. | Piloto del hito H3, solo con semillas de calibración. |
| 2026-12-13 | 2 | `sketch_max_ratio` pasa de 0.8 a 0.63. | Con 0.8 el régimen admitía pares con Ĵ ≈ 0.2 y el MAE del piloto (0.27) lo dominaban pares de baja similitud. 0.63 equivale a Ĵ ≥ 0.5, que es el régimen de alta similitud del enunciado. |
| 2026-12-13 | 2 | Se añade el candidato (128, 256). | En el piloto, con J = 0, entre el 1 % y el 4 % de los pares caían dentro del régimen por ruido (prueba CS166B). Se añade un tamaño mayor para cubrir el caso en que ese ruido desaparece. |
| 2026-12-13 | 2 | El perfil externo se divide en `externa_calibracion` y `externa`, y k = ⌊V/16⌋. | La evaluación no debe correr antes de congelar θ, y se usa la misma regla de k que en la campaña principal (sin un número aparte). |
| 2026-12-13 | 2 (congelado) | Valores congelados por los criterios de §6 en semillas de calibración (código `2e01140`): θ = 2 (los tres candidatos empatan en ACT), sketch (k, bits) = (128, 256) (ningún candidato alcanza MAE ≤ 0.10; es el de menor MAE) y θ externa = 1. También se actualizan los valores por defecto del CLI (`--sketch-k 128 --sketch-bits 256`). | Aplicación de las reglas de selección; ver `results/summary/calibracion.md`, `cs166_calibracion.md` y `externa_calibracion.md`. |
| 2026-12-18 | 2 | Se vuelven a ejecutar las seis campañas con el código integrado `4195bed`, sin cambiar configuración, semillas ni criterios. Los resultados son idénticos a los de la ejecución del 2026-12-13. | Los CSV crudos y los registros no estaban en este repositorio, y los SHA de la primera ejecución (`2e01140` y `7248a4b`) son del repositorio de trabajo previo a la integración. |
