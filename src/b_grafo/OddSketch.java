/*
 * CC-232 G02 - Módulo B, extensión CS166 (opción 1 seleccionada): Odd Sketch.
 * Fuente: Mitzenmacher, Pagh y Pham (2014), "Efficient Estimation for High
 * Similarities Using Odd Sketches", secciones 2 y 3. Ver docs/research/B.md.
 *
 * Idea:
 *  1) MinHash: para i = 0..k-1, m_i(S) = mínimo de h_i(x) sobre x en S.
 *     Para dos conjuntos, P[m_i(A) = m_i(B)] = J(A, B).
 *  2) Odd sketch de S: arreglo de n bits; por cada i se invierte el bit pos(i, m_i(S)).
 *     Cada bit guarda la PARIDAD de cuántos pares (i, m_i) cayeron en él.
 *  3) XOR de dos sketches = sketch de la diferencia simétrica de los pares, cuyo tamaño
 *     esperado es 2k(1 - J). Con z = bits en 1 del XOR:
 *         Ĵ = 1 + (n / (4k)) · ln(1 - 2z/n)
 * Contrato: S no vacío; n múltiplo de 64; k >= 1; 0 < maxRatio < 1.
 * El estimador solo está definido si 2z/n < 1 (si no, el sketch está SATURADO).
 * Régimen declarado: se estima solo si 2z/n <= maxRatio; fuera de él se usa el
 * Jaccard exacto como respaldo (alta similitud = pocos bits distintos).
 * Costos: construir O(k · |S|) evaluaciones de hash; comparar O(n/64) palabras.
 * Memoria: n bits por cuenta (frente a 32 bits por contraparte en el exacto).
 */
public class OddSketch {
    final int k;
    final int bits;
    final double maxRatio;
    private final long[] salt;
    private final long[] positionSalt;
    long hashEvaluations;

    OddSketch(int k, int bits, double maxRatio, long seed) {
        if (k < 1 || bits < 64 || bits % 64 != 0 || maxRatio <= 0 || maxRatio >= 1) {
            throw new IllegalArgumentException("parámetros de sketch inválidos");
        }
        this.k = k;
        this.bits = bits;
        this.maxRatio = maxRatio;
        salt = new long[k];
        positionSalt = new long[k];
        long state = seed;
        for (int i = 0; i < k; i++) {
            state += 0x9E3779B97F4A7C15L;
            salt[i] = mix64(state);
            state += 0x9E3779B97F4A7C15L;
            positionSalt[i] = mix64(state);
        }
    }

    // Finalizador de SplitMix64: función de mezcla fija de 64 bits.
    static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    // MinHash del conjunto. Precondición: set no vacío.
    long[] minHashes(IntList set) {
        if (set.isEmpty()) throw new IllegalArgumentException("conjunto vacío: el MinHash no está definido");
        long[] mins = new long[k];
        for (int i = 0; i < k; i++) {
            long min = Long.MAX_VALUE;
            for (int j = 0; j < set.size(); j++) {
                long h = mix64(set.get(j) ^ salt[i]);
                hashEvaluations++;
                if (h < min) min = h;
            }
            mins[i] = min;
        }
        return mins;
    }

    // Posición del par (i, m) en el arreglo de bits.
    int position(int i, long min) {
        long h = mix64(min ^ positionSalt[i]);
        return (int) ((h >>> 1) % bits);
    }

    long[] build(IntList set) {
        long[] mins = minHashes(set);
        long[] sketch = new long[bits / 64];
        for (int i = 0; i < k; i++) {
            int pos = position(i, mins[i]);
            sketch[pos >>> 6] ^= 1L << (pos & 63);   // invertir el bit: paridad
        }
        return sketch;
    }

    // z = número de bits distintos (unos del XOR).
    static int differingBits(long[] a, long[] b) {
        int z = 0;
        for (int i = 0; i < a.length; i++) z += Long.bitCount(a[i] ^ b[i]);
        return z;
    }

    boolean inRegime(int z) {
        return 2.0 * z / bits <= maxRatio;
    }

    // Estimador recortado a [0, 1]; NaN si el sketch está saturado (2z >= n).
    double estimate(int z) {
        double ratio = 2.0 * z / bits;
        if (ratio >= 1.0) return Double.NaN;
        double j = 1.0 + (bits / (4.0 * k)) * Math.log(1.0 - ratio);
        if (j < 0) return 0;
        if (j > 1) return 1;
        return j;
    }
}
