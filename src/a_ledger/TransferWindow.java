/*
 * CC-232 G02 - Módulo A, semana 2 (S02, variante V): ventana de transferencias vigentes.
 *
 * Origen: SLList (Semana02_ListasEnlazadas0) y DLList con centinela
 * (Semana02_ListasEnlazadas1).
 * Cambios: nodos con Transfer, total en céntimos, retiro por id (anulación),
 * retiro por tick (expiración) y retiro del último (reversión de lote).
 * Las dos listas reciben la misma secuencia de cambios y deben coincidir.
 * El motor usa DLList por defecto (--window dll); SLList es la variante (--window sll).
 *
 * Invariante común: la lista guarda, en orden de llegada, las transferencias de la
 * ventana; size() y totalCents() coinciden con lo que hay en los nodos.
 *  - SLList: n == 0 <=> head == null y tail == null; tail.next == null; tail es el último.
 *  - DLList: para todo nodo u (incluido dummy) u.next.prev == u y u.prev.next == u;
 *    se cuentan n nodos hacia adelante y n hacia atrás.
 * Costos: append O(1) en ambas; retirar O(1) dado el predecesor (SL) o el nodo (DL);
 * localizar por id O(n) peor caso; removeLast O(n) en SL y O(1) en DL.
 */
public class TransferWindow {
    interface WindowList {
        void append(Transfer t);

        Transfer removeLast();

        Transfer expireTransfer(int id);

        int expireBefore(int startTick, TransferLedger removed);

        int size();

        long totalCents();

        Transfer[] toArray();

        boolean invariantHolds();

        long steps();
    }

    static WindowList create(String kind) {
        if (kind.equals("dll"))
            return new DLWindow();
        if (kind.equals("sll"))
            return new SLWindow();
        throw new IllegalArgumentException("tipo de ventana desconocido: " + kind);
    }

    // ---------------------------------------------------------------- SLList
    static class SLWindow implements WindowList {
        static class Node {
            Transfer x;
            Node next;

            Node(Transfer x) {
                this.x = x;
            }
        }

        private Node head;
        private Node tail;
        private int n;
        private long total;
        private long steps; // nodos visitados al localizar

        public void append(Transfer t) {
            Node u = new Node(t);
            if (n == 0) {
                head = u;
            } else {
                tail.next = u;
            }
            tail = u;
            n++;
            total += t.amountCents;
        }

        // Quita el nodo siguiente a prev (prev == null: quita head). O(1) dado el
        // predecesor.
        private Transfer unlinkAfter(Node prev) {
            Node u = (prev == null) ? head : prev.next;
            if (prev == null) {
                head = u.next;
            } else {
                prev.next = u.next;
            }
            if (u == tail) {
                tail = prev; // si era el único, prev es null y la lista queda vacía
            }
            n--;
            total -= u.x.amountCents;
            return u.x;
        }

        // Sin enlace prev hay que localizar el predecesor de tail: O(n).
        public Transfer removeLast() {
            if (n == 0)
                return null;
            Node prev = null;
            Node u = head;

            while (u != tail) {
                steps++;
                prev = u;
                u = u.next;
            }

            return unlinkAfter(prev);
        }

        // S02: recorre la ventana y retira la transferencia anulada (si existe).
        public Transfer expireTransfer(int id) {
            Node prev = null;
            Node u = head;
            while (u != null) {
                steps++;
                if (u.x.id == id) {
                    return unlinkAfter(prev);
                }
                prev = u;
                u = u.next;
            }
            return null;
        }

        // Retira todas las transferencias con tick < startTick y las deja en removed.
        public int expireBefore(int startTick, TransferLedger removed) {
            int count = 0;
            Node prev = null;
            Node u = head;
            while (u != null) {
                steps++;
                Node next = u.next;
                if (u.x.tick < startTick) {
                    removed.appendTransfer(unlinkAfter(prev));
                    count++;
                } else {
                    prev = u;
                }
                u = next;
            }
            return count;
        }

        public int size() {
            return n;
        }

        public long totalCents() {
            return total;
        }

        public long steps() {
            return steps;
        }

        public Transfer[] toArray() {
            Transfer[] out = new Transfer[n];
            int i = 0;
            for (Node u = head; u != null; u = u.next)
                out[i++] = u.x;
            return out;
        }

        public boolean invariantHolds() {
            if (n == 0)
                return head == null && tail == null && total == 0;
            if (head == null || tail == null || tail.next != null)
                return false;
            int count = 0;
            long sum = 0;
            Node last = null;
            for (Node u = head; u != null; u = u.next) {
                count++;
                sum += u.x.amountCents;
                last = u;
                if (count > n)
                    return false; // evita ciclos accidentales
            }
            return count == n && sum == total && last == tail;
        }
    }

    // ---------------------------------------------------------------- DLList
    static class DLWindow implements WindowList {
        static class Node {
            Transfer x;
            Node prev;
            Node next;

            Node(Transfer x) {
                this.x = x;
            }
        }

        private final Node dummy = new Node(null);
        private int n;
        private long total;
        private long steps;

        DLWindow() {
            dummy.next = dummy;
            dummy.prev = dummy;
        }

        // Inserta antes de w (con w == dummy inserta al final).
        private void addBefore(Node w, Transfer t) {
            Node u = new Node(t);
            u.prev = w.prev;
            u.next = w;
            u.next.prev = u;
            u.prev.next = u;
            n++;
            total += t.amountCents;
        }

        // Desconecta w: sus vecinos se apuntan entre sí. O(1) gracias al centinela.
        private Transfer unlink(Node w) {
            w.prev.next = w.next;
            w.next.prev = w.prev;
            n--;
            total -= w.x.amountCents;
            return w.x;
        }

        public void append(Transfer t) {
            addBefore(dummy, t);
        }

        public Transfer removeLast() {
            if (n == 0)
                return null;
            return unlink(dummy.prev);
        }

        public Transfer expireTransfer(int id) {
            for (Node u = dummy.next; u != dummy; u = u.next) {
                steps++;
                if (u.x.id == id) {
                    return unlink(u);
                }
            }
            return null;
        }

        public int expireBefore(int startTick, TransferLedger removed) {
            int count = 0;
            Node u = dummy.next;
            while (u != dummy) {
                steps++;
                Node next = u.next;
                if (u.x.tick < startTick) {
                    removed.appendTransfer(unlink(u));
                    count++;
                }
                u = next;
            }
            return count;
        }

        public int size() {
            return n;
        }

        public long totalCents() {
            return total;
        }

        public long steps() {
            return steps;
        }

        public Transfer[] toArray() {
            Transfer[] out = new Transfer[n];
            int i = 0;
            for (Node u = dummy.next; u != dummy; u = u.next)
                out[i++] = u.x;
            return out;
        }

        public boolean invariantHolds() {
            int forward = 0;
            long sum = 0;
            Node u = dummy;
            do {
                if (u.next.prev != u || u.prev.next != u)
                    return false; // reciprocidad
                u = u.next;
                if (u != dummy) {
                    forward++;
                    sum += u.x.amountCents;
                }
                if (forward > n)
                    return false;
            } while (u != dummy);
            int backward = 0;
            for (Node w = dummy.prev; w != dummy; w = w.prev) {
                backward++;
                if (backward > n)
                    return false;
            }
            return forward == n && backward == n && sum == total;
        }
    }
}
