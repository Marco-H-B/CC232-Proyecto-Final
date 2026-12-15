/*
 * CC-232 G02 - Módulo C, semana 7 (S07, P): extraer hasta k alertas con un heap.
 *
 * Origen: BinaryHeap de la semana 7 (Semana07_Heap0 y Heap1: bubbleUp, trickleDown,
 * remove, heapify) y el comparador con desempate de Semana13_Integracion1.
 * Cambios: elementos Alert, orden total (puntaje mayor primero y, si empatan,
 * id menor), contadores de comparaciones e intercambios, dos formas de construir.
 *
 * Invariante del heap: para todo i > 0, a[parent(i)] va antes o igual que a[i]
 * según before(); el arreglo a[0..n-1] es el multiconjunto de alertas pendientes.
 * Contrato de extractTop: candidates tiene a lo sumo una alerta por cuenta y k >= 0;
 * devuelve min(k, n) alertas en orden total, sin repetir cuentas.
 * Costos: peek O(1); add/remove O(log n); heapify O(n); altas sucesivas O(n log n) peor caso.
 * Top-k con heap: O(n + k log n) frente a ordenar todo O(n log n).
 */
public class AlertRanking {
    static class Alert {
        final int account;   // id de la cuenta
        final long score;    // puntaje en milésimas
        String reasons = "";

        Alert(int account, long score) {
            this.account = account;
            this.score = score;
        }
    }

    // Orden total: mayor puntaje primero; con igual puntaje, menor id primero.
    static boolean before(Alert a, Alert b) {
        if (a.score != b.score) return a.score > b.score;
        return a.account < b.account;
    }

    static class AlertHeap {
        private Alert[] a = new Alert[1];
        private int n;
        long comparisons;
        long swaps;

        AlertHeap() {
        }

        // Construcción con heapify: copia y aplica trickleDown desde n/2-1 hasta 0. O(n).
        AlertHeap(Alert[] values) {
            a = new Alert[Math.max(1, values.length)];
            for (int i = 0; i < values.length; i++) a[i] = values[i];
            n = values.length;
            for (int i = n / 2 - 1; i >= 0; i--) {
                trickleDown(i);
            }
        }

        int size() {
            return n;
        }

        Alert peek() {
            return n == 0 ? null : a[0];
        }

        private int parent(int i) {
            return (i - 1) / 2;
        }

        private boolean less(int i, int j) {
            comparisons++;
            return before(a[i], a[j]);
        }

        private void swap(int i, int j) {
            Alert x = a[i];
            a[i] = a[j];
            a[j] = x;
            swaps++;
        }

        private void resize() {
            Alert[] b = new Alert[Math.max(1, 2 * n)];
            for (int i = 0; i < n; i++) b[i] = a[i];
            a = b;
        }

        private void bubbleUp(int i) {
            while (i > 0 && less(i, parent(i))) {
                int p = parent(i);
                swap(i, p);
                i = p;
            }
        }

        private void trickleDown(int i) {
            while (true) {
                int best = i;
                int l = 2 * i + 1;
                int r = 2 * i + 2;
                if (l < n && less(l, best)) best = l;
                if (r < n && less(r, best)) best = r;
                if (best == i) return;
                swap(i, best);
                i = best;
            }
        }

        void add(Alert x) {
            if (n + 1 > a.length) resize();
            a[n++] = x;
            bubbleUp(n - 1);
        }

        Alert remove() {
            if (n == 0) throw new IndexOutOfBoundsException("el heap está vacío");
            Alert top = a[0];
            n--;
            a[0] = a[n];
            a[n] = null;
            if (n > 0) trickleDown(0);
            return top;
        }

        // Pendientes (para comprobar el multiconjunto tras extraer).
        Alert[] remaining() {
            Alert[] out = new Alert[n];
            for (int i = 0; i < n; i++) out[i] = a[i];
            return out;
        }

        boolean invariantHolds() {
            for (int i = 1; i < n; i++) {
                if (before(a[i], a[parent(i)])) return false;
            }
            return true;
        }
    }

    static class TopK {
        Alert[] alerts;
        AlertHeap heap;      // heap con las alertas no extraídas
        long buildComparisons;
        long comparisons;    // total (construcción + extracciones)
        long swaps;
    }

    // S07 (C): extrae hasta k alertas. useHeapify: true = heapify O(n); false = altas sucesivas.
    static TopK extractTop(Alert[] candidates, int k, boolean useHeapify) {
        if (k < 0) throw new IllegalArgumentException("k debe ser >= 0");
        AlertHeap heap;
        if (useHeapify) {
            heap = new AlertHeap(candidates);
        } else {
            heap = new AlertHeap();
            for (Alert x : candidates) heap.add(x);
        }
        TopK r = new TopK();
        r.buildComparisons = heap.comparisons;
        int m = Math.min(k, heap.size());
        r.alerts = new Alert[m];
        for (int i = 0; i < m; i++) r.alerts[i] = heap.remove();
        r.heap = heap;
        r.comparisons = heap.comparisons;
        r.swaps = heap.swaps;
        return r;
    }
}
