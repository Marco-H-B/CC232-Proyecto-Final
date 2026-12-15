public class AccountGraph {
    interface Graph {
        int nVertices();
        void addEdge(int source, int destination);
        void removeEdge(int source, int destination);
        boolean hasEdge(int source, int destination);
        IntList outEdges(int vertex);                       //solo lectura: no modificar la lista devuelta
        int outDegree(int vertex);
        long steps();                                       //Entradas inspeccionadas
    }

    static Graph create(String kind, int vertices){
        if (kind.equals("list")) return new AdjacencyListGraph(vertices);
        if (kind.equals("matrix")) return new AdjacencyMatrixGraph(vertices);
        throw new IllegalArgumentException("representación desconocida: " + kind);
    }

    static class AdjacencyListGraph implements Graph {
        private final IntList[] adjacency;
        private long steps;

        AdjacencyListGraph(int vertices){
            if(vertices < 0) throw new IllegalArgumentException("numero de vertices negativo");
            matrix = new boolean[vertices][vertices];
        }
        
        public int nVertices() {
            return matrix.length;
        }

        private void checkVertex(int v) {
            if (v < 0 || v >= matrix.length) throw new IndexOutOfBoundsException("vértice fuera de rango: " + v);
        }

        public void addEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            steps++;
            matrix[source][destination] = true;
        }

        public void removeEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            steps++;
            matrix[source][destination] = false;
        }

        public boolean hasEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            steps++;
            return matrix[source][destination];
        }

        public IntList outEdges(int vertex) {
            checkVertex(vertex);
            IntList out = new IntList();
            for (int d = 0; d < matrix.length; d++) {
                steps++;
                if (matrix[vertex][d]) out.add(d);
            }
            return out;
        }

        public int outDegree(int vertex) {
            return outEdges(vertex).size();
        }

        public long steps() {
            return steps;
        }
    }

    // ------------------------------------------------ S11: BFS por niveles
    static class BfsResult {
        int[] distance;     // -1 si no es alcanzable
        IntList order = new IntList();
        int enqueued;
        long inspected;     // arcos revisados
    }

    // S11 (B). Precondición: 0 <= source < V. Poscondición: distance[source] = 0,
    // distance[v] = número mínimo de arcos de source a v, o -1 si es inalcanzable.
    // Invariante: un vértice se marca (recibe distancia) al ENCOLARSE, así entra a la cola
    // a lo sumo una vez; la cola cabe en un arreglo de V posiciones.
    // Costo: O(V + E) con listas; O(V^2) con matriz. Espacio auxiliar O(V).
    static BfsResult traceReachability(Graph g, int source) {
        int vertices = g.nVertices();
        if (source < 0 || source >= vertices) throw new IndexOutOfBoundsException("fuente fuera de rango: " + source);
        BfsResult r = new BfsResult();
        r.distance = new int[vertices];
        for (int i = 0; i < vertices; i++) r.distance[i] = -1;
        int[] queue = new int[vertices];
        int head = 0;
        int tail = 0;
        r.distance[source] = 0;
        queue[tail++] = source;
        while (head < tail) {
            int u = queue[head++];
            r.order.add(u);
            IntList out = g.outEdges(u);
            for (int i = 0; i < out.size(); i++) {
                int v = out.get(i);
                r.inspected++;
                if (r.distance[v] == -1) {
                    r.distance[v] = r.distance[u] + 1;
                    queue[tail++] = v;
                }
            }
        }
        r.enqueued = tail;
        return r;
    }

    // Cuántos vértices están a distancia 1..maxLevel (alcance en pocos saltos).
    static int countWithin(int[] distance, int maxLevel) {
        int count = 0;
        for (int d : distance) {
            if (d >= 1 && d <= maxLevel) count++;
        }
        return count;
    }

    // ------------------------------------------------ S12: DFS de tres colores
    static final byte WHITE = 0;
    static final byte GRAY = 1;
    static final byte BLACK = 2;

    static class DfsResult {
        boolean hasCycle;
        IntList cycle;       // vértices del primer ciclo hallado (en orden de los arcos) o null
        byte[] color;
        int[] discovery;     // reloj al abrir (GRAY)
        int[] finish;        // reloj al cerrar (BLACK)
        int maxDepth;        // profundidad máxima del camino activo
        long inspected;
    }

    private static DfsResult newResult(int vertices) {
        DfsResult r = new DfsResult();
        r.color = new byte[vertices];
        r.discovery = new int[vertices];
        r.finish = new int[vertices];
        return r;
    }

    // Arco de retroceso u -> v (v GRAY): el ciclo es v -> ... -> u -> v por los padres.
    private static IntList buildCycle(int[] parent, int u, int v) {
        IntList reversed = new IntList();
        for (int w = u; w != v; w = parent[w]) reversed.add(w);
        reversed.add(v);
        IntList cycle = new IntList();
        for (int i = reversed.size() - 1; i >= 0; i--) cycle.add(reversed.get(i));
        return cycle;
    }

    // S12 recursivo. Contrato: recorre todos los vértices; hasCycle es true si y solo si
    // aparece un arco hacia un vértice GRAY (camino activo). Termina: cada vértice
    // pasa una vez de WHITE a GRAY y de GRAY a BLACK. Costo O(V + E) con listas.
    // Riesgo: la profundidad de recursión puede llegar a V (cadena profunda).
    static DfsResult findCycleRecursive(Graph g) {
        int vertices = g.nVertices();
        DfsResult r = newResult(vertices);
        int[] parent = new int[vertices];
        int[] clock = new int[1];
        for (int v = 0; v < vertices; v++) {
            if (r.color[v] == WHITE) {
                parent[v] = -1;
                visit(g, v, 1, r, parent, clock);
            }
        }
        r.hasCycle = r.cycle != null;
        return r;
    }

    private static void visit(Graph g, int u, int depth, DfsResult r, int[] parent, int[] clock) {
        r.color[u] = GRAY;
        r.discovery[u] = clock[0]++;
        r.maxDepth = Math.max(r.maxDepth, depth);
        IntList out = g.outEdges(u);
        for (int i = 0; i < out.size(); i++) {
            int v = out.get(i);
            r.inspected++;
            if (r.color[v] == WHITE) {
                parent[v] = u;
                visit(g, v, depth + 1, r, parent, clock);
            } else if (r.color[v] == GRAY && r.cycle == null) {
                r.cycle = buildCycle(parent, u, v);
            }
        }
        r.color[u] = BLACK;
        r.finish[u] = clock[0]++;
    }

    // S12 iterativo: pila de marcos (vértice, siguiente vecino). Mismo orden de vecinos
    // que el recursivo, por eso produce los mismos órdenes de entrada y salida.
    // Cada vértice entra a la pila una sola vez (al pasar de WHITE a GRAY): pila <= V.
    static DfsResult findCycleIterative(Graph g) {
        int vertices = g.nVertices();
        DfsResult r = newResult(vertices);
        int[] parent = new int[vertices];
        int[] stack = new int[vertices];
        int[] nextIndex = new int[vertices];
        IntList[] neighbors = new IntList[vertices];
        int clock = 0;
        for (int root = 0; root < vertices; root++) {
            if (r.color[root] != WHITE) continue;
            int top = 0;
            parent[root] = -1;
            r.color[root] = GRAY;
            r.discovery[root] = clock++;
            neighbors[root] = g.outEdges(root);
            nextIndex[root] = 0;
            stack[top++] = root;
            r.maxDepth = Math.max(r.maxDepth, top);
            while (top > 0) {
                int u = stack[top - 1];
                if (nextIndex[u] < neighbors[u].size()) {
                    int v = neighbors[u].get(nextIndex[u]);
                    nextIndex[u]++;
                    r.inspected++;
                    if (r.color[v] == WHITE) {
                        parent[v] = u;
                        r.color[v] = GRAY;
                        r.discovery[v] = clock++;
                        neighbors[v] = g.outEdges(v);
                        nextIndex[v] = 0;
                        stack[top++] = v;
                        r.maxDepth = Math.max(r.maxDepth, top);
                    } else if (r.color[v] == GRAY && r.cycle == null) {
                        r.cycle = buildCycle(parent, u, v);
                    }
                } else {
                    r.color[u] = BLACK;
                    r.finish[u] = clock++;
                    neighbors[u] = null;
                    top--;
                }
            }
        }
        r.hasCycle = r.cycle != null;
        return r;
    }

    // ------------------------------------------------ S12: componentes débiles
    static class Islands {
        int[] component;   // id de componente por vértice (0..count-1, en orden de descubrimiento)
        int count;
        int[] sizes;
    }

    // S12 (B). Proyección no dirigida: u -- v si hay arco u -> v o v -> u. Las cuentas
    // sin eventos quedan como componentes de un vértice. DFS iterativo marcando al apilar.
    // Contrato: component define una partición de 0..V-1. Costo O(V + E) más la construcción.
    static Islands scanIslands(Graph g) {
        int vertices = g.nVertices();
        AdjacencyListGraph undirected = new AdjacencyListGraph(vertices);
        for (int u = 0; u < vertices; u++) {
            IntList out = g.outEdges(u);
            for (int i = 0; i < out.size(); i++) undirected.addUndirectedEdge(u, out.get(i));
        }
        Islands r = new Islands();
        r.component = new int[vertices];
        for (int i = 0; i < vertices; i++) r.component[i] = -1;
        IntList stack = new IntList();
        IntList sizes = new IntList();
        for (int s = 0; s < vertices; s++) {
            if (r.component[s] != -1) continue;
            int size = 0;
            r.component[s] = r.count;
            stack.add(s);
            while (!stack.isEmpty()) {
                int u = stack.removeLast();
                size++;
                IntList out = undirected.outEdges(u);
                for (int i = 0; i < out.size(); i++) {
                    int v = out.get(i);
                    if (r.component[v] == -1) {
                        r.component[v] = r.count;
                        stack.add(v);
                    }
                }
            }
            sizes.add(size);
            r.count++;
        }
        r.sizes = sizes.toArray();
        return r;
    }

}