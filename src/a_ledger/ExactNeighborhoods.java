/*
 * CC-232 G02 - Módulo A, extensión CS166: materialización exacta de vecindarios.
 *
 * Construye, desde las transferencias vigentes (fuente de verdad), el conjunto
 * exacto N(u) de contrapartes distintas de cada cuenta, en ambos sentidos.
 * Es el baseline "Jaccard exacto de vecinos por Set" contra el que se compara el
 * Odd Sketch y sirve de oráculo independiente: no usa los mapas incrementales de
 * AccountStats (deduplica con búsqueda lineal en IntList).
 *
 * Contrato: transfers son las transferencias vigentes, cada id una sola vez;
 * accountIndex traduce id de cuenta -> índice 0..accounts-1.
 * Poscondición: v está en N(u) si y solo si hay al menos una transferencia u->v o v->u.
 * Un reenvío no cambia N(u) porque nunca llega aquí dos veces.
 * Costo: O(W * g) con W transferencias y g el grado máximo; espacio O(V + E).
 */
public class ExactNeighborhoods {
    static IntList[] materialize(Transfer[] transfers, ChainedHashMap accountIndex, int accounts) {
        IntList[] sets = new IntList[accounts];
        for (int i = 0; i < accounts; i++) {
            sets[i] = new IntList();
        }
        for (Transfer t : transfers) {
            int iu = accountIndex.get(t.source);
            int iv = accountIndex.get(t.destination);
            if (!sets[iu].contains(t.destination)) sets[iu].add(t.destination);
            if (!sets[iv].contains(t.source)) sets[iv].add(t.source);
        }
        return sets;
    }

    // Jaccard exacto entre dos listas sin repetidos: |A∩B| / |A∪B|. Definición: J(∅,∅) = 0.
    static double jaccard(IntList a, IntList b) {
        int common = 0;
        for (int i = 0; i < a.size(); i++) {
            if (b.contains(a.get(i))) common++;
        }
        int union = a.size() + b.size() - common;
        return union == 0 ? 0.0 : (double) common / union;
    }

    // Memoria del baseline exacto: cada contraparte se guarda como un int de 32 bits.
    static long memoryBits(IntList[] sets) {
        long bits = 0;
        for (IntList s : sets) bits += 32L * s.size();
        return bits;
    }
}
