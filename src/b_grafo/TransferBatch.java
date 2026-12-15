/*
 * CC-232 G02 - Módulo B, semana 3 (S03, P): procesamiento de un lote con cola FIFO
 * y reversión LIFO.
 *
 * Origen: ArrayQueue circular (Semana03_PilasColas1) y LinkedStack (Semana03_PilasColas0).
 * Cambios: elementos Transfer, get(k) lógico para comprobar el índice modular y
 * contador de resize; la pila guarda las transferencias aplicadas del lote.
 * Deque: la ventana DLList del módulo A ya actúa como deque (alta al final,
 * expiración al frente y reversión al final); no se implementa otro.
 *
 * Contrato de replayBatch (política H1):
 *  - Las filas se aplican en orden FIFO (orden de llegada).
 *  - Una fila RECHAZADA o un REENVIO no mutan el estado y el lote continúa.
 *  - Un CONFLICTO de id hace fallar el lote: se deshacen en orden LIFO las filas
 *    aplicadas de ESTE lote y las filas que quedaban en la cola no se procesan.
 *  - Los lotes anteriores (ya confirmados) no cambian.
 * Invariante de la cola: el elemento lógico k está en a[(j + k) % a.length], 0 <= n <= a.length.
 * Costos: add/remove de la cola O(1) amortizado (resize O(n)); push/pop O(1).
 */
public class TransferBatch {
    static final int APPLIED = 0;
    static final int RESEND = 1;
    static final int REJECTED = 2;
    static final int CONFLICT = 3;
    static final String[] STATUS = {"ACEPTADA", "REENVIO", "RECHAZADA", "CONFLICTO"};

    // Quien aplica las filas (el motor del módulo C).
    interface BatchTarget {
        int apply(Transfer t);   // APPLIED, RESEND, REJECTED o CONFLICT

        void undo(Transfer t);   // deshace un APPLIED (siempre el último vigente)

        String lastReason();     // motivo de la última decisión de apply
    }

    // ------------------------------------------------ cola FIFO circular
    static class ArrayQueue {
        private Transfer[] a = new Transfer[4];
        private int j;
        private int n;
        int resizes;

        int size() {
            return n;
        }

        int capacity() {
            return a.length;
        }

        int headIndex() {
            return j;
        }

        // Elemento lógico k (0 = el más antiguo). Precondición: 0 <= k < n.
        Transfer get(int k) {
            if (k < 0 || k >= n) throw new IndexOutOfBoundsException("k=" + k + ", tamaño=" + n);
            return a[(j + k) % a.length];
        }

        boolean add(Transfer x) {
            if (n + 1 > a.length) resize();
            a[(j + n) % a.length] = x;
            n++;
            return true;
        }

        Transfer remove() {
            if (n == 0) throw new IndexOutOfBoundsException("la cola está vacía");
            Transfer x = a[j];
            a[j] = null;
            j = (j + 1) % a.length;
            n--;
            if (a.length >= 3 * n && a.length > 4) resize();
            return x;
        }

        // Copia los n elementos en orden lógico a un arreglo de capacidad max(4, 2n) y fija j = 0.
        private void resize() {
            Transfer[] b = new Transfer[Math.max(4, 2 * n)];
            for (int k = 0; k < n; k++) {
                b[k] = a[(j + k) % a.length];
            }
            a = b;
            j = 0;
            resizes++;
        }
    }

    // ------------------------------------------------ pila LIFO enlazada
    static class LinkedStack {
        static class Node {
            Transfer x;
            Node next;

            Node(Transfer x, Node next) {
                this.x = x;
                this.next = next;
            }
        }

        private Node head;
        private int n;

        int size() {
            return n;
        }

        boolean isEmpty() {
            return n == 0;
        }

        void push(Transfer x) {
            head = new Node(x, head);
            n++;
        }

        Transfer pop() {
            if (n == 0) throw new IndexOutOfBoundsException("la pila está vacía");
            Transfer x = head.x;
            head = head.next;
            n--;
            return x;
        }
    }

    // ------------------------------------------------ resultado por fila
    static class BatchResult {
        final Transfer[] rows;
        final String[] status;
        final String[] reason;
        int processed;
        int applied;
        int resent;
        int rejected;
        int reverted;
        boolean failed;
        final IntList undoOrder = new IntList();   // ids en el orden en que se deshicieron

        BatchResult(int size) {
            rows = new Transfer[size];
            status = new String[size];
            reason = new String[size];
        }
    }

    // S03 (B): drena la cola en FIFO y aplica cada fila; ante un conflicto revierte en LIFO.
    static BatchResult replayBatch(ArrayQueue queue, BatchTarget target) {
        BatchResult r = new BatchResult(queue.size());
        LinkedStack undo = new LinkedStack();
        int k = 0;
        while (queue.size() > 0) {
            Transfer t = queue.remove();
            int code = target.apply(t);
            r.rows[k] = t;
            r.status[k] = STATUS[code];
            r.reason[k] = target.lastReason();
            k++;
            if (code == APPLIED) {
                undo.push(t);
                r.applied++;
            } else if (code == RESEND) {
                r.resent++;
            } else if (code == REJECTED) {
                r.rejected++;
            } else {
                r.failed = true;
                break;
            }
        }
        if (r.failed) {
            int conflictId = r.rows[k - 1].id;
            // Inversión LIFO: lo último aplicado se deshace primero.
            while (!undo.isEmpty()) {
                Transfer t = undo.pop();
                target.undo(t);
                r.undoOrder.add(t.id);
                r.reverted++;
            }
            for (int i = 0; i < k; i++) {
                if (r.status[i].equals("ACEPTADA")) {
                    r.status[i] = "REVERTIDA";
                    r.reason[i] = "lote revertido por conflicto del id " + conflictId;
                }
            }
            while (queue.size() > 0) {
                r.rows[k] = queue.remove();
                r.status[k] = "NO_PROCESADA";
                r.reason[k] = "lote fallido por conflicto del id " + conflictId;
                k++;
            }
            r.applied = 0;
        }
        r.processed = k;
        return r;
    }
}
