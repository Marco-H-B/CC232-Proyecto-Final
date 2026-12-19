# Ficha de investigación CS166: rol B (Odd Sketch, saturación e identidad)

- **Código:**
  - `src/b_grafo/OddSketch.java`;
  - la consulta con respaldo en `src/b_grafo/NeighborhoodSimilarity.java` (`bestMatches`);
  - commits `c1ecf93` (OddSketch) y `12e6d9d` (NeighborhoodSimilarity); código evaluado `4195bed`.
- **Prueba:** `bash test.sh --case CS166B`.
- **Resultados:** [cs166_calibracion.md](../../results/summary/cs166_calibracion.md) y [cs166.md](../../results/summary/cs166.md).

## 1. Las tres opciones (CS166, Handout 09)

| Opción | Página | Lectura del rol B |
|---|---|---|
| **Odd Sketches** (seleccionada) | p. 15 | El catálogo la describe como "hash the items… and keep track of the parity of the hash collisions within each bucket" y menciona dos análisis: cadenas de Markov y poissonización. Es la única opción que cambia la *señal* del ranking |
| Tabulation Hashing | p. 12 | Da 3-independencia y es fácil de programar, pero solo cambia el costo del índice, no el grafo ni la similitud |
| HyperLogLog | p. 12 | Estima cardinalidades, no intersecciones. El catálogo advierte que su análisis es "extremely challenging" y no admite borrado (expiración de la ventana) |

## 2. Qué leí (Mitzenmacher, Pagh y Pham, 2014)

**§2.1 Construcción.**
- El bit i es la paridad de los elementos que caen en i: s_i = ⊕ 1[h(x) = i].
- Lema 1: odd(S₁) ⊕ odd(S₂) = odd(S₁ Δ S₂).

**§2.2.**
- Con m elementos en n bits, E[z] = n(1 − (1 − 2/n)^m)/2. Por poissonización (Lema 2), m̂ = −(n/2)·ln(1 − 2z/n).
- **§2.2.2.** Aplicado a los *minhashes*, E|S₁ Δ S₂| = 2k(1 − J), así que **Ĵ = 1 + (n/4k)·ln(1 − 2z/n)**.

**§3.1 Parámetros.**
- Hace falta 2z/n < 1. Si más de la mitad de los bits difieren, J es muy bajo.
- Elegir k con α = 2k(1 − J₀)/n ≈ 1/2. Con eso el XOR tiene ≈ 30 % de unos en J₀.
- **§3.2:** k_odd = n/(4(1 − J)), y el sketch gana a b-bit minwise para J ≥ 0.8.

**Supuestos.**
- h es totalmente aleatoria; la aproximo con SplitMix64 y una sal por índice.
- Los conjuntos son grandes y dispersos (D = 10 000 en sus experimentos).

Este segundo supuesto **no** se cumple en G02, donde los vecindarios tienen unas 7 contrapartes.

## 3. Contrato, invariante y complejidad

**Contrato.**
- Precondiciones: k ≥ 1; n múltiplo de 64; 0 < maxRatio < 1; S no vacío (el MinHash de ∅ no está definido y se rechaza).
- Poscondiciones de `estimate(z)`:
  - devuelve un valor en [0, 1] si 2z < n;
  - devuelve **NaN si 2z ≥ n** (sketch saturado);
  - `inRegime(z)` ⇔ 2z/n ≤ maxRatio. Fuera del régimen, la consulta usa el **Jaccard exacto**.

**Régimen declarado.**
- Elijo 4k/n = 2, que es k = n/2, justo la regla k = n/(4(1 − J₀)) de §3.2 con J₀ = 0.5.
- Entonces E[1 − 2z/n] = e^{−2(1−J)}, de modo que maxRatio = 0.63 ≈ 1 − e^{−1} equivale a Ĵ ≥ 0.5.
- A ese J₀ corresponde z/n ≈ 0.32, que coincide con el "≈ 30 %" de §3.1.

**Invariante.**
- El bit i del sketch es la paridad de #{j : pos(j, m_j(S)) = i}.
- Por el Lema 1, `differingBits(build(A), build(B))` = |odd(A Δ B)|.
- Identidad: A = B ⇒ z = 0 ⇒ Ĵ = 1, independientemente del orden de los elementos.

**Complejidad.**

| Operación | Costo |
|---|---|
| `build` | k · \|S\| evaluaciones de hash |
| Comparar | O(n/64) palabras con `bitCount` |
| Memoria | n bits por cuenta |
| Consulta | O(pares candidatos · n/64) + respaldo O(d) por par fuera del régimen |

## 4. Traza propia (k = 4, n = 64, semilla 3; se obtiene ejecutando el código)

A = {7, 8} y B = {7, 9}, con J exacto = 1/3.

| i | min(A) = min(B) | bit de A | bit de B |
|---|---|---|---|
| 0 | no | 40 | 4 |
| 1 | no | 61 | 15 |
| 2 | no | 24 | 16 |
| 3 | no | 11 | 61 |

Ningún mínimo coincide (con k = 4, una probabilidad de (2/3)⁴ ≈ 0.2), lo que haría |Δ| = 8. Pero A (i = 1) y B (i = 3) caen ambos en el **bit 61**, y sus paridades se cancelan en el XOR. El resultado es **z = 6**, no 8.

Ĵ = 1 + (64/16)·ln(1 − 12/64) = **0.169**. La colisión de paridad es justamente la que corrige el logaritmo; con k tan pequeño, el error del MinHash domina.

## 5. Contraejemplo: falsos dentro del régimen

Con 400 pares disjuntos (J = 0) de 8 elementos y el régimen 0.63, **10 de 400** pares quedan dentro del régimen con (32, 64), es decir se "estiman" con Ĵ ≥ 0.5. Con (128, 256), ninguno (prueba `CS166B`).

En la campaña ocurre lo mismo a escala: la mayoría de los pares candidatos tiene J ≈ 0, de modo que los pocos falsos dominan el conjunto estimado.
- MAE de calibración: 0.42 con (32, 64) frente a 0.19 con (128, 256).
- Como J\* es un **máximo** sobre candidatos, un solo falso alto basta para inflar el puntaje de una cuenta.

## 6. Resultado y recomendación

Con la configuración calibrada (128, 256) y las semillas 201–205:
- la coincidencia del top-k fue de 0.90 a 0.96;
- Δ precisión fue de 0 a −0.025;
- la cobertura fue ≤ 0.2 % (casi todo va al respaldo exacto);
- la memoria fue 1.04 a 1.10 veces la del exacto.

La hipótesis de *menos memoria* se **rechaza** en este dominio.

**Mi recomendación.** El Odd Sketch tiene sentido como **filtro de alta similitud** cuando los vecindarios son grandes (d̄ ≫ n/32), por ejemplo con ventanas más largas o cuentas muy activas. En G02 elegiría el exacto. Si se mantiene el sketch, conviene un régimen más estricto (J₀ = 0.8, como en §3.2) para reducir los falsos, aceptando menos cobertura.

**Limitación.** Las funciones hash son pseudoaleatorias (SplitMix64), no "fully random" como supone el artículo. Además, la prueba de identidad depende de que `minHashes` no dependa del orden, lo que se cumple porque calcula un mínimo.
