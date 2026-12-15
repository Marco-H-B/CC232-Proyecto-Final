/*
 * CC-232 G02 - Módulo C, semana 10 (S10, P): frecuencias y contrapartes de la ventana.
 *
 * Map encadenado (ChainedHashMap del módulo A, reutilizado porque comparte contrato):
 *  - pairCount: (origen, destino) -> nº de transferencias dirigidas del par (multiconjunto
 *    por id: un reenvío nunca llega aquí, así que no se cuenta dos veces).
 *  - neighbors[i]: contraparte -> nº de transferencias entre la cuenta i y esa contraparte
 *    en cualquier sentido. Sus CLAVES son el Set N(i) de contrapartes distintas.
 *  - activity[i]: nº de transferencias de la ventana en que participa la cuenta i.
 * Set ordenado: orderedCounterparts(i) carga N(i) en el AVL de B para comparar (--set avl).
 *
 * Invariante: todo coincide con recalcular desde las transferencias vigentes;
 * v está en N(u) si y solo si u está en N(v) y su conteo es > 0 (nunca se guardan ceros).
 * Costo de updateCounts: 3 operaciones de Map, O(1) esperado cada una.
 */
public class AccountStats {
    final ChainedHashMap pairCount = new ChainedHashMap();
    final ChainedHashMap[] neighbors;
    final int[] activity;

    AccountStats(int accounts) {
        neighbors = new ChainedHashMap[accounts];
        for (int i = 0; i < accounts; i++) neighbors[i] = new ChainedHashMap();
        activity = new int[accounts];
    }

    static long pairKey(int source, int destination) {
        return ((long) source << 32) | (destination & 0xFFFFFFFFL);
    }

    static int pairSource(long key) {
        return (int) (key >>> 32);
    }

    static int pairDestination(long key) {
        return (int) key;
    }

    // S10 (C): aplica delta (+1 alta, -1 expiración o reversión) a todas las vistas de t.
    // iu, iv: índices de origen y destino. Precondición: iu != iv; con delta = -1, t está vigente.
    void updateCounts(Transfer t, int iu, int iv, int delta) {
        addTo(pairCount, pairKey(t.source, t.destination), delta);
        addTo(neighbors[iu], t.destination, delta);
        addTo(neighbors[iv], t.source, delta);
        activity[iu] += delta;
        activity[iv] += delta;
    }

    // get + put/remove: suma delta; si el conteo llega a 0, la clave sale del Map.
    private static void addTo(ChainedHashMap map, long key, int delta) {
        Integer count = map.get(key);
        int updated = (count == null ? 0 : count) + delta;
        if (updated < 0) {
            throw new IllegalStateException("conteo negativo para la clave " + key);
        }
        if (updated == 0) {
            map.remove(key);
        } else {
            map.put(key, updated);
        }
    }

    int pairCount(int source, int destination) {
        Integer c = pairCount.get(pairKey(source, destination));
        return c == null ? 0 : c;
    }

    // Contrapartes únicas de la cuenta (orden de buckets, determinista).
    IntList counterparts(int index) {
        return neighbors[index].keysAsInts();
    }

    // Variante: las mismas contrapartes en un Set ordenado AVL.
    BalancedAccounts orderedCounterparts(int index) {
        BalancedAccounts tree = new BalancedAccounts();
        tree.loadAccountCut(counterparts(index));
        return tree;
    }

    long totalProbes() {
        long total = pairCount.probes;
        for (ChainedHashMap m : neighbors) total += m.probes;
        return total;
    }

    // Compara con otro AccountStats (p. ej., recalculado). "" si coinciden; si no, la diferencia.
    String diff(AccountStats other, int[] accountIds) {
        if (pairCount.size() != other.pairCount.size()) {
            return "pares distintos: " + pairCount.size() + " vs " + other.pairCount.size();
        }
        long[] keys = pairCount.keys();
        for (long key : keys) {
            Integer a = pairCount.get(key);
            Integer b = other.pairCount.get(key);
            if (b == null || a.intValue() != b.intValue()) {
                return "conteo del par " + pairSource(key) + "->" + pairDestination(key) + " distinto";
            }
        }
        for (int i = 0; i < activity.length; i++) {
            if (activity[i] != other.activity[i]) return "actividad distinta en la cuenta " + accountIds[i];
            if (neighbors[i].size() != other.neighbors[i].size()) {
                return "nº de contrapartes distinto en la cuenta " + accountIds[i];
            }
            long[] ks = neighbors[i].keys();
            for (long key : ks) {
                Integer a = neighbors[i].get(key);
                Integer b = other.neighbors[i].get(key);
                if (b == null || a.intValue() != b.intValue()) {
                    return "contraparte " + key + " distinta en la cuenta " + accountIds[i];
                }
            }
        }
        return "";
    }
}
