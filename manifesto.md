# Conceptos que no están en clase

Glosario breve de lo que el proyecto usa y que no se vio en las 13 semanas. Cada concepto indica dónde aparece en el código.

## Similitud de Jaccard

J(A, B) = |A ∩ B| / |A ∪ B|. Vale 1 si los conjuntos son iguales y 0 si no comparten nada. Por convención del proyecto, **J(∅, ∅) = 0** (el enunciado pide definirlo).

En G02, A y B son las **contrapartes** de dos cuentas. Si dos cuentas envían y reciben de las mismas cuentas, J es alto, y eso es típico de las mulas que comparte un anillo.

Código: `ExactNeighborhoods.jaccard` y `NeighborhoodSimilarity.exactMilli`.

## MinHash (Broder, 1997)

Se elige una función hash h y se toma el mínimo de h(x) sobre los elementos del conjunto. Para dos conjuntos A y B:

**P[min h(A) = min h(B)] = J(A, B)**

El elemento de A ∪ B con el menor hash está en ambos conjuntos con probabilidad |A ∩ B| / |A ∪ B|.

Con k funciones independientes, la fracción de mínimos iguales estima J.

Código: `OddSketch.minHashes`.

## Odd Sketch (Mitzenmacher, Pagh y Pham, 2014)

Comprime los k pares (i, mínimo_i) en un arreglo de **n bits**. Por cada par se **invierte** un bit, así que cada bit guarda la *paridad* (par o impar) de cuántos pares cayeron en él.

- El XOR de dos sketches es el sketch de la **diferencia simétrica**, que tiene en promedio 2k(1 − J) pares.
- Con z = número de bits en 1 del XOR, el estimador es **Ĵ = 1 + (n / 4k) · ln(1 − 2z/n)**.
- Si 2z/n ≥ 1, el logaritmo no está definido y el sketch está **saturado**.
- El método solo es preciso para **similitudes altas** (z pequeño). Por eso se declara un régimen (2z/n ≤ 0.63, es decir Ĵ ≥ 0.5) y fuera de él se usa el Jaccard exacto.

Código: `OddSketch` y `NeighborhoodSimilarity.bestMatches`.

## SplitMix64

Es una función de mezcla de 64 bits (tres XOR con desplazamiento y dos multiplicaciones). Se usa para obtener funciones hash distintas a partir de una semilla. No es la función del curso, que es la multiplicativa `Z · x >>> (w − d)` de `ChainedHashMap`: el sketch necesita k funciones independientes y de 64 bits.

Código: `OddSketch.mix64`.

## precision@k y recall@k

Se publican k alertas.

- **precision@k** = verdaderos positivos / alertas publicadas.
- **recall@k** = verdaderos positivos / positivos totales.

Si un denominador es 0, la métrica vale **NA**. Las etiquetas se leen **después** de publicar, por un archivo distinto (`labels.csv`), para que no haya fuga de información.

Código: `Evaluator`.

## Semillas emparejadas, calibración y evaluación

**Emparejar** significa que dos variantes (ACT y SIM, o exacto y sketch) se miden sobre **la misma** entrada, generada con la misma semilla, para comparar la diferencia por semilla (Δ).

- **Calibración** (semillas 101–105): solo sirve para elegir parámetros (θ y el sketch).
- **Evaluación** (semillas 201–205): solo se usa después de congelarlos.

Así los parámetros no se ajustan a los datos con los que se informa el resultado.

Archivos: `data/seeds.csv` y `experiments/protocol.md`.

## Componentes débilmente conexas

En un grafo dirigido, dos cuentas están en la misma componente **débil** si se conectan ignorando la dirección de los arcos. Se calculan con DFS sobre la proyección no dirigida y conservan los vértices aislados.

Código: `AccountGraph.scanIslands`.

## Huella SHA-256 y licencia CDLA-Sharing-1.0

- **SHA-256** resume un archivo en 64 dígitos hexadecimales. Si cambia un solo byte, cambia la huella, y así se comprueba que los datos son los mismos. Código: `CsvIO.sha256File`; uso en `data/SHA256SUMS.txt`.
- **CDLA-Sharing-1.0** es la licencia de los datos de IBM. Permite redistribuirlos (también modificados) si se conserva la atribución, se avisa de los cambios y se publican bajo la misma licencia (`data/external/NOTICE.md`).

## Aritmética decimal exacta para importes

Un `double` no representa exactamente 0.1. Por eso los importes se leen como texto y se convierten a **céntimos enteros** (`long`) sumando dígitos, sin pasar por coma flotante.

Código: `IbmImporter.parseCents`.
