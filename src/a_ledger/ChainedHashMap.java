/*
 * CC-232 G02 - Módulo A, semanas 8 y 9 (S08 y S09, P): tabla hash con
 * encadenamiento separado y rehashing. Es el Map/Set del proyecto: lo reutilizan
 * TransferIds (A), AccountStats (C) y el catálogo de cuentas del motor.
 *
 * Origen: ChainedHashSet (Semana08_Hashing1), ChainedHashTable con resize
 * (Semana09_Rehashing1) y el hash multiplicativo de Semana08_Hashing0.
 * Cambios: claves long con valor int (Map), buckets como listas enlazadas
 * propias (sin java.util) y contadores de sondeos y reinserciones.
 *
 * Invariantes: t.length == 2^d; cada clave está en el bucket hash(clave);
 * no hay claves repetidas; n == suma de las longitudes de los buckets.
 * Política de carga: antes de insertar una clave NUEVA, si n+1 > t.length
 * (factor de carga α = n/m pasaría de 1) se reconstruye con el menor d tal que
 * 2^d > n. Un duplicado no cambia n ni la capacidad. No se reduce al borrar.
 *
 * Costos: get/put/remove O(1 + k) con k = longitud del bucket; esperado O(1)
 * con buena dispersión y α <= 1; peor caso O(n). resize Θ(n + m): reinserta cada
 * nodo una sola vez sin buscar duplicados (ya son únicos).
 */
public class ChainedHashMap {
    static class Node {
        final long key;
        int value;
        Node next;

        Node(long key, int value, Node next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private static final int W = 32;
    private static final int Z = 0x9E3779B9;   // impar fijo: resultados reproducibles

    private Node[] t;
    private int d;
    private int n;
    long probes;        // nodos inspeccionados en buckets (costo de colisiones)
    long rehashMoves;   // nodos reinsertados por resize
    int resizes;

    ChainedHashMap() {
        this(1);
    }

    ChainedHashMap(int initialDimension) {
        if (initialDimension < 1 || initialDimension > 30) {
            throw new IllegalArgumentException("dimensión inválida: " + initialDimension);
        }
        d = initialDimension;
        t = new Node[1 << d];
    }

    int size() {
        return n;
    }

    int capacity() {
        return t.length;
    }

    int dimension() {
        return d;
    }

    double loadFactor() {
        return (double) n / t.length;
    }

    // Hash multiplicativo: pliega la clave a 32 bits y toma los d bits altos de Z*h.
    // La multiplicación int ya es mod 2^32; >>> toma los bits altos sin signo.
    int hash(long key) {
        int h = (int) (key ^ (key >>> 32));
        return (Z * h) >>> (W - d);
    }

    private Node findNode(long key) {
        for (Node u = t[hash(key)]; u != null; u = u.next) {
            probes++;
            if (u.key == key) return u;
        }
        return null;
    }

    boolean containsKey(long key) {
        return findNode(key) != null;
    }

    // Devuelve el valor o null si la clave no está.
    Integer get(long key) {
        Node u = findNode(key);
        return u == null ? null : u.value;
    }

    // Si la clave existe actualiza su valor (n no cambia) y retorna false.
    // Si es nueva, crece si hace falta, la inserta al inicio de su bucket y retorna true.
    boolean put(long key, int value) {
        Node u = findNode(key);
        if (u != null) {
            u.value = value;
            return false;
        }
        if (n + 1 > t.length) {
            resize();
        }
        int i = hash(key);
        t[i] = new Node(key, value, t[i]);
        n++;
        return true;
    }

    // Retira la clave de su bucket (único lugar posible por el invariante).
    // Devuelve el valor retirado o null si no estaba.
    Integer remove(long key) {
        int i = hash(key);
        Node prev = null;
        Node u = t[i];
        while (u != null) {
            probes++;
            if (u.key == key) {
                if (prev == null) {
                    t[i] = u.next;
                } else {
                    prev.next = u.next;
                }
                n--;
                return u.value;
            }
            prev = u;
            u = u.next;
        }
        return null;
    }

    // S09 (growSeen): elige d con 2^d > n, crea buckets nuevos y reinserta cada nodo
    // en su bucket según el d NUEVO. No cambia el conjunto de claves ni n.
    private void resize() {
        int newD = 1;
        while ((1 << newD) <= n) {
            newD++;
        }
        Node[] old = t;
        d = newD;
        t = new Node[1 << d];   // hash() ya usa el d nuevo
        for (int i = 0; i < old.length; i++) {
            Node u = old[i];
            while (u != null) {
                Node next = u.next;
                int j = hash(u.key);
                u.next = t[j];
                t[j] = u;
                rehashMoves++;
                u = next;
            }
        }
        resizes++;
    }

    // Claves en orden de buckets (determinista para una misma secuencia de operaciones).
    long[] keys() {
        long[] out = new long[n];
        int k = 0;
        for (int i = 0; i < t.length; i++) {
            for (Node u = t[i]; u != null; u = u.next) out[k++] = u.key;
        }
        return out;
    }

    // Claves como enteros (para conjuntos de ids de cuenta).
    IntList keysAsInts() {
        IntList out = new IntList();
        for (int i = 0; i < t.length; i++) {
            for (Node u = t[i]; u != null; u = u.next) out.add((int) u.key);
        }
        return out;
    }

    int bucketOf(long key) {
        return hash(key);
    }

    int bucketLength(int i) {
        int count = 0;
        for (Node u = t[i]; u != null; u = u.next) count++;
        return count;
    }

    int maxBucketLength() {
        int max = 0;
        for (int i = 0; i < t.length; i++) max = Math.max(max, bucketLength(i));
        return max;
    }

    boolean invariantHolds() {
        if (t.length != (1 << d)) return false;
        int count = 0;
        for (int i = 0; i < t.length; i++) {
            for (Node u = t[i]; u != null; u = u.next) {
                count++;
                if (hash(u.key) != i) return false;                  // ubicación
                for (Node w = u.next; w != null; w = w.next) {
                    if (w.key == u.key) return false;                // unicidad
                }
            }
        }
        return count == n;
    }
}
