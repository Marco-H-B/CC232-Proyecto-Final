/*
 * CC-232 G02 - Lista dinámica de enteros (utilidad común).
 * Origen: ArrayStack de la semana 1 (Semana01_ArraysDinamicos0 y 1).
 * Cambios: tipo primitivo int, removeLast, removeValue (para removeEdge) y toArray.
 * Invariante: 0 <= n <= a.length y los elementos ocupan a[0..n-1].
 * Costos: get/set O(1); add O(1) amortizado; indexOf y removeValue O(n).
 */
public class IntList {
    private int[] a = new int[2];
    private int n;

    int size() {
        return n;
    }

    boolean isEmpty() {
        return n == 0;
    }

    int get(int i) {
        check(i);
        return a[i];
    }

    void set(int i, int x) {
        check(i);
        a[i] = x;
    }

    void add(int x) {
        if (n + 1 > a.length) {
            resize();
        }
        a[n] = x;
        n++;
    }

    int removeLast() {
        if (n == 0) {
            throw new IndexOutOfBoundsException("la lista está vacía");
        }
        n--;
        return a[n];
    }

    int indexOf(int x) {
        for (int i = 0; i < n; i++) {
            if (a[i] == x) {
                return i;
            }
        }
        return -1;
    }

    boolean contains(int x) {
        return indexOf(x) >= 0;
    }

    // Elimina la primera aparición de x desplazando a la izquierda.
    boolean removeValue(int x) {
        int i = indexOf(x);
        if (i < 0) {
            return false;
        }
        for (int j = i; j < n - 1; j++) {
            a[j] = a[j + 1];
        }
        n--;
        return true;
    }

    void clear() {
        n = 0;
    }

    int[] toArray() {
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            out[i] = a[i];
        }
        return out;
    }

    private void resize() {
        int[] b = new int[Math.max(2, 2 * n)];
        for (int i = 0; i < n; i++) {
            b[i] = a[i];
        }
        a = b;
    }

    private void check(int i) {
        if (i < 0 || i >= n) {
            throw new IndexOutOfBoundsException("índice=" + i + ", tamaño=" + n);
        }
    }

    @Override
    public String toString() {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < n; i++) {
            if (i > 0) out.append(", ");
            out.append(a[i]);
        }
        return out.append("]").toString();
    }
}
