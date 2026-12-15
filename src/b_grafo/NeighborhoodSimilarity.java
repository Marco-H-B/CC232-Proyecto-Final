/*
 * CC-232 G02 - Módulo B: consulta de similitud de vecindarios.
 *
 * Vecindario N(u): contrapartes distintas de u en la ventana, en AMBOS sentidos
 * (orientación declarada en H1). Similitud de Jaccard:
 *     J(A, B) = |A ∩ B| / |A ∪ B|, con la definición J(∅, ∅) = 0 (sin evidencia).
 * Señal de cada cuenta: J*(u) = máximo de J(N(u), N(w)) sobre los candidatos w,
 * que son las cuentas a dos saltos de u en la proyección no dirigida (comparten al
 * menos una contraparte; con cualquier otra cuenta J = 0). Empate: socio de menor id.
 * Se guarda en milésimas enteras (floor(1000 J)) para que los empates sean exactos.
 *
 * Variantes de representación (subpregunta 2): Set hash (ChainedHashMap, S08-S10)
 * o Set ordenado AVL (S06). Con Odd Sketch (extensión) se estima J y se usa el exacto
 * como respaldo fuera del régimen declarado.
 * Costo exacto: sum_pares O(min(|A|,|B|)) consultas contains: O(1) esperado en hash,
 * O(log) en AVL. Generación de candidatos O(sum_x grado(x)^2).
 */
public class NeighborhoodSimilarity {
    // Conjunto de contrapartes (ids de cuenta) con pertenencia.
    interface NeighborSet {
        boolean contains(int x);

        int size();

        long comparisons();   // comparaciones de clave acumuladas
    }

    // Set hash: envuelve el ChainedHashMap de contrapartes de AccountStats.
    static class HashNeighbors implements NeighborSet {
        private final ChainedHashMap map;

        HashNeighbors(ChainedHashMap map) {
            this.map = map;
        }

        public boolean contains(int x) {
            return map.containsKey(x);
        }

        public int size() {
            return map.size();
        }

        public long comparisons() {
            return map.probes;
        }
    }

    static class Result {
        int[] bestMilli;        // J*(u) en milésimas (0..1000)
        int[] bestPartner;      // id del mejor socio, -1 si J* = 0
        long candidatePairs;    // pares no ordenados evaluados
        long candidateSteps;    // pasos de la generación de candidatos (dos saltos)
        long keyComparisons;    // comparaciones de clave en los Sets (exacto y respaldo)
        long estimatedPairs;    // (sketch) pares resueltos por el estimador
        long fallbackPairs;     // (sketch) pares resueltos por el exacto de respaldo
        long sketchBits;        // memoria total de los sketches
        long hashEvaluations;   // (sketch) evaluaciones de hash al construir
        double absErrorSum;     // (medición) suma de |Ĵ - J| en pares estimados
        double maxAbsError;

        double coverage() {
            return candidatePairs == 0 ? Double.NaN : (double) estimatedPairs / candidatePairs;
        }

        double meanAbsError() {
            return estimatedPairs == 0 ? Double.NaN : absErrorSum / estimatedPairs;
        }
    }

    // Jaccard exacto en milésimas: recorre el conjunto menor y consulta en el mayor.
    static int exactMilli(IntList itemsA, NeighborSet setA, IntList itemsB, NeighborSet setB) {
        IntList small = itemsA;
        NeighborSet big = setB;
        if (itemsB.size() < itemsA.size()) {
            small = itemsB;
            big = setA;
        }
        int common = 0;
        for (int i = 0; i < small.size(); i++) {
            if (big.contains(small.get(i))) common++;
        }
        int union = itemsA.size() + itemsB.size() - common;
        return union == 0 ? 0 : (int) (1000L * common / union);
    }

    // Calcula J* de todas las cuentas.
    // items[i]: contrapartes (ids) de la cuenta i; sets[i]: el mismo conjunto con contains.
    // sketch == null: Jaccard exacto. sketch != null: Odd Sketch con respaldo exacto.
    // measureError: además mide |Ĵ - J| (fuera del conteo de costo de la variante).
    static Result bestMatches(IntList[] items, NeighborSet[] sets, int[] accountIds,
                              ChainedHashMap accountIndex, OddSketch sketch, boolean measureError) {
        int vertices = items.length;
        Result r = new Result();
        r.bestMilli = new int[vertices];
        r.bestPartner = new int[vertices];
        for (int i = 0; i < vertices; i++) r.bestPartner[i] = -1;

        // Vecinos como índices (una sola traducción id -> índice por contraparte).
        IntList[] near = new IntList[vertices];
        for (int i = 0; i < vertices; i++) {
            near[i] = new IntList();
            for (int j = 0; j < items[i].size(); j++) near[i].add(accountIndex.get(items[i].get(j)));
        }

        long[][] sketches = null;
        if (sketch != null) {
            long before = sketch.hashEvaluations;
            sketches = new long[vertices][];
            for (int i = 0; i < vertices; i++) {
                if (!items[i].isEmpty()) {
                    sketches[i] = sketch.build(items[i]);
                    r.sketchBits += sketch.bits;
                }
            }
            r.hashEvaluations = sketch.hashEvaluations - before;
        }

        long comparisonsBefore = totalComparisons(sets);
        int[] stamp = new int[vertices];
        for (int i = 0; i < vertices; i++) stamp[i] = -1;
        for (int u = 0; u < vertices; u++) {
            for (int a = 0; a < near[u].size(); a++) {
                int x = near[u].get(a);
                for (int b = 0; b < near[x].size(); b++) {
                    int w = near[x].get(b);
                    r.candidateSteps++;
                    if (w <= u || stamp[w] == u) continue;   // cada par no ordenado una sola vez
                    stamp[w] = u;
                    r.candidatePairs++;
                    int milli;
                    if (sketch == null) {
                        milli = exactMilli(items[u], sets[u], items[w], sets[w]);
                    } else {
                        int z = OddSketch.differingBits(sketches[u], sketches[w]);
                        if (sketch.inRegime(z)) {
                            double estimate = sketch.estimate(z);
                            milli = (int) Math.floor(1000 * estimate);
                            r.estimatedPairs++;
                            if (measureError) {
                                double error = Math.abs(estimate - ExactNeighborhoods.jaccard(items[u], items[w]));
                                r.absErrorSum += error;
                                r.maxAbsError = Math.max(r.maxAbsError, error);
                            }
                        } else {
                            milli = exactMilli(items[u], sets[u], items[w], sets[w]);
                            r.fallbackPairs++;
                        }
                    }
                    update(r, u, w, milli, accountIds);
                    update(r, w, u, milli, accountIds);
                }
            }
        }
        r.keyComparisons = totalComparisons(sets) - comparisonsBefore;
        return r;
    }

    // Conserva el máximo; en empate (con J > 0) el socio de menor id.
    private static void update(Result r, int u, int w, int milli, int[] accountIds) {
        if (milli > r.bestMilli[u]
                || (milli == r.bestMilli[u] && milli > 0 && accountIds[w] < r.bestPartner[u])) {
            r.bestMilli[u] = milli;
            r.bestPartner[u] = accountIds[w];
        }
    }

    private static long totalComparisons(NeighborSet[] sets) {
        long total = 0;
        for (NeighborSet s : sets) total += s.comparisons();
        return total;
    }
}
