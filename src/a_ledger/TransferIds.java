/*
 * CC-232 G02 - Módulo A, semana 8 (S08, P): deduplicación de ids de transferencia.
 * Usa ChainedHashMap (id -> posición en el ledger) para distinguir:
 *   NEW      id desconocido: se anexa al ledger y se registra.
 *   RESEND   id conocido con contenido idéntico: reenvío, se cuenta una vez, no muta.
 *   CONFLICT id conocido con contenido distinto: no muta; el lote falla (S03).
 * Invariante: cada id registrado apunta a la posición del ledger que tiene ese id;
 * seen.size() == ledger.size().
 * Costo: registerId O(1) esperado (más el resize amortizado de S09).
 */
public class TransferIds {
    static final int NEW = 0;
    static final int RESEND = 1;
    static final int CONFLICT = 2;

    private final ChainedHashMap seen = new ChainedHashMap();

    // S08. Precondición: t pasó la validación por campos.
    int registerId(Transfer t, TransferLedger ledger) {
        Integer pos = seen.get(t.id);
        if (pos == null) {
            seen.put(t.id, ledger.size());   // puede disparar el resize de S09
            ledger.appendTransfer(t);
            return NEW;
        }
        return ledger.get(pos).sameContent(t) ? RESEND : CONFLICT;
    }

    // Reversión de un lote: olvida un id ya registrado.
    boolean removeId(int id) {
        return seen.remove(id) != null;
    }

    boolean contains(int id) {
        return seen.containsKey(id);
    }

    int size() {
        return seen.size();
    }

    ChainedHashMap table() {
        return seen;
    }
}
