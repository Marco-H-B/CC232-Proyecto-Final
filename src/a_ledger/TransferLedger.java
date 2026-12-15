/*
 * CC-232 G02 - Módulo A, semana 1 (S01, P): registro de transferencias válidas.
 * Es la FUENTE DE VERDAD del motor: todo lo demás (ventana, agregados, grafo,
 * ranking) se deriva de estas transferencias.
 *
 * Origen: ArrayStack de la semana 1 (Semana01_ArraysDinamicos0).
 * Cambios: guarda Transfer, cuenta copias y crecimientos, removeLast para la
 * reversión LIFO de un lote fallido (S03) y verificación del invariante.
 *
 * Invariante: 0 <= n <= a.length; a[0..n-1] son las transferencias aceptadas en
 * orden de llegada y a[n..a.length-1] es null. Al crecer se conservan el orden,
 * los pares origen/destino, los montos y el tick de cada registro.
 * Costos: get O(1); appendTransfer O(1) amortizado (O(n) en la llamada que crece);
 * removeLast O(1). Espacio O(capacidad) <= O(2n).
 */
public class TransferLedger {
    private Transfer[] a = new Transfer[1];
    private int n;
    private long copies;    // elementos copiados por resize: costo total de crecer
    private int resizes;

    int size() {
        return n;
    }

    int capacity() {
        return a.length;
    }

    long copies() {
        return copies;
    }

    int resizes() {
        return resizes;
    }

    Transfer get(int i) {
        if (i < 0 || i >= n) {
            throw new IndexOutOfBoundsException("índice=" + i + ", tamaño=" + n);
        }
        return a[i];
    }

    // S01. Precondición: t ya pasó la validación (no es null).
    // Poscondición: t queda en a[n-1] y los registros anteriores no cambian.
    void appendTransfer(Transfer t) {
        if (t == null) {
            throw new IllegalArgumentException("transferencia nula");
        }
        if (n + 1 > a.length) {
            resize();
        }
        a[n] = t;
        n++;
    }

    // Deshace el último anexo (lo usa la reversión LIFO de un lote). O(1).
    // No reduce la capacidad: la reversión es rara y así evita oscilar.
    Transfer removeLast() {
        if (n == 0) {
            throw new IndexOutOfBoundsException("el registro está vacío");
        }
        n--;
        Transfer t = a[n];
        a[n] = null;
        return t;
    }

    // Crecimiento geométrico: nueva capacidad max(1, 2n) y copia de a[0..n-1] en orden.
    // Con duplicación, n altas copian en total menos de 2n elementos: O(1) amortizado.
    private void resize() {
        Transfer[] b = new Transfer[Math.max(1, 2 * n)];
        for (int i = 0; i < n; i++) {
            b[i] = a[i];
            copies++;
        }
        a = b;
        resizes++;
    }

    boolean invariantHolds() {
        if (n < 0 || n > a.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (i < n && a[i] == null) return false;
            if (i >= n && a[i] != null) return false;
        }
        return true;
    }
}
