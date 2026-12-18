# Investigación CS166: Rol C

- **SHA del código evaluado:** `96ffa25` (repositorio personal del Rol C, [Heny-EP/cc232-g02-rol-c](https://github.com/Heny-EP/cc232-g02-rol-c)). `Evaluator` entró en `e02cf7b`; `Benchmark` y `Summarize`, en `39dc803`.
- **Tema:** comparación de rankings exacto y con sketch, con k predeclarado y sin fuga de etiquetas.
- **Prueba:** `bash test.sh --case CS166C`.
- **Resultados:** [cs166_calibracion.md](https://github.com/Marco-H-B/CC232-Proyecto-Final/blob/main/results/summary/cs166_calibracion.md) y [cs166.md](https://github.com/Marco-H-B/CC232-Proyecto-Final/blob/main/results/summary/cs166.md), en el repositorio global.

## 1. Las tres opciones de CS166

| Opción | Página | ¿Cambia la salida de revisión? | ¿Se mide con precision@k? |
|---|---|---|---|
| **Odd Sketches** (elegida por el grupo) | p. 15 | Sí: cambia J\* y por eso el puntaje de la regla SIM | Sí: diferencia de precisión, coincidencia del top-k y cambios de orden |
| Tabulation Hashing | p. 12 | No: solo cambia el bucket de cada clave | No: solo costo (longitud de bucket) |
| HyperLogLog | p. 12 | Solo si la regla usara \|N(u)\|; SIM necesita intersecciones | De forma indirecta, y sin borrado dentro de la ventana |

## 2. Opción elegida y por qué

Desde la evaluación, Odd Sketches es la única opción cuya pregunta ("¿el ranking con sketch conserva la salida del ranking exacto?") se responde con las métricas del dominio. Por eso el aporte del Rol C es el **protocolo de comparación**: misma entrada, mismo k y etiquetas que el motor nunca ve.

## 3. Referencias consultadas

- **Mitzenmacher, Pagh y Pham (2014), "Efficient Estimation for High Similarities Using Odd Sketches".**
  - Sección 3.2 (precisión de la estimación): miden el error cuadrático medio contra J. Aquí se reporta el **error absoluto medio** solo sobre los pares estimados, junto con la cobertura y el error máximo.
  - Sección 3.4 (detección de duplicados web): evalúan la recuperación de pares con J > J₀, que es lo análogo a la coincidencia del top-k.
- **Broder (1997), sección 3.** La estimación es insesgada para un par, pero la regla usa el **máximo** sobre candidatos (J\*). El máximo de estimaciones ruidosas tiende a sobreestimar; por eso también se miden los cambios de orden.
- **CC-232, guía de entrega, sección 5.** Semillas emparejadas, 5 pares por configuración, y k y criterios fijados antes de medir.

## 4. Hipótesis

Declarada antes de medir: con el sketch, la **memoria es menor** que con el exacto, la diferencia de precision@k es ≥ −0.05 de media y la coincidencia del top-k es ≥ 0.80.

## 5. Contrato

- **Misma entrada:** el ranking exacto y el ranking con sketch consultan el mismo `FraudEngine` ya ingerido (`Benchmark.ingest` una sola vez por semilla).
- **k predeclarado:** k = ⌊V/16⌋ (4, 16 y 48), fijado en `experiments/configuration.json` antes de medir.
- **Sin fuga:** `Evaluator.loadLabels` se llama después de `publishAlerts`; el motor no recibe etiquetas.
- **Selección del sketch** solo con las semillas de calibración (101 a 105) y con una regla declarada: menos bits con error absoluto medio ≤ 0.10; si no hay, el menor error.
- **Métricas:**
  - `overlap(a, b)` = \|cuentas(a) ∩ cuentas(b)\| / \|a\|, y NA si a está vacío;
  - `orderChanges(a, b)` = posiciones con distinta cuenta + diferencia de largo;
  - precisión = VP / alertas, y NA si no hay alertas.

## 6. Invariante

Las alertas no dependen de las etiquetas. `CS166C` invierte las etiquetas y comprueba que las alertas son idénticas y que VP(etiquetas) + VP(invertidas) = número de alertas.

## 7. Complejidad

- `overlap` es O(k²) con k ≤ 48, así que no hace falta otra estructura.
- `orderChanges` es O(k).
- Evaluar es O(k) con el índice hash de cuentas (`ChainedHashMap`).

## 8. Limitación

- Con 5 semillas solo se describen el signo y la magnitud, sin pruebas de significancia.
- Los datos sintéticos definen el fraude como anillo + mulas, lo que favorece por construcción a las señales de vecindario.
- La coincidencia del top-k ignora qué cuenta concreta entra o sale; los cambios de orden lo complementan.

## 9. Traza o contraejemplo

**Ejemplo de la prueba.** Exacto = [1, 2, 3, 4] y sketch = [1, 3, 5, 6].
- Coincidencia: {1, 3} = 2/4 = **0.5**.
- Cambios de orden: la posición 1 coincide (1 = 1); las posiciones 2, 3 y 4 no (2 ≠ 3, 3 ≠ 5, 4 ≠ 6). Total: **3**.

**Una fila real** de la campaña `cs166` (256 cuentas, régimen estructurado, semilla 201, semilla del sketch 1201), obtenida al ejecutar `Main benchmark --profile cs166` con el código del repositorio personal del Rol C:
- el exacto y el sketch tienen la misma precisión, **0.3125** (5/16), y coincidencia **1.0000**, pero hay **7** cambios de orden;
- solo 3 de 6658 pares candidatos se estimaron con el sketch; el resto fue al respaldo exacto.

Son las mismas cuentas en otro orden: la coincidencia del top-k no basta, porque el analista las revisaría en otro orden.

## 10. Código, prueba y resultado

- **Código:** `src/c_ranking/Benchmark.java` (`cs166`, `overlap`, `orderChanges`), `src/c_ranking/Evaluator.java` y `src/c_ranking/Summarize.java` (`cs166`, regla de selección).
- **Prueba:** `bash test.sh --case CS166C` (7 aserciones correctas).
- **Resultado** (medias de 5 semillas; [cs166.md](https://github.com/Marco-H-B/CC232-Proyecto-Final/blob/main/results/summary/cs166.md)). Al regenerar el resumen con el código del repositorio personal del Rol C se obtiene la misma tabla.

| Configuración | Diferencia de precisión | Coincidencia | Cambios de orden | Memoria sketch/exacto |
|---|---|---|---|---|
| 64 normal | 0.000 | 0.900 | 1.6 | 1.10 |
| 256 estructurado | −0.025 | 0.963 | 7.6 | 1.04 |
| 768 adversarial | 0.000 | 0.950 | 22.6 | 1.06 |

- Las condiciones de precisión y coincidencia **se cumplen**; la de memoria **no**. La hipótesis se rechaza tal como se declaró.
- En calibración se ve el otro lado del compromiso: con (32, 64) la memoria baja a 0.26–0.27 veces la del exacto, pero la precisión cae hasta −0.24 y la coincidencia queda entre 0.70 y 0.81.
- **Recomendación:** para decidir entre exacto y sketch hay que fijar el compromiso antes de medir y declarar juntas las dos condiciones (memoria y precisión). En G02 gana el exacto.
