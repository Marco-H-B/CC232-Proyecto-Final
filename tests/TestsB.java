/*
 * CC-232 G02 - Pruebas del módulo B: S03, S06, S11, S12 y CS166-B.
 */
public class TestsB {
    static Transfer t(int id) {
        return new Transfer(id, id, 1, 2, id);
    }

    // ------------------------------------------------------------------ S03
    static void s03() {
        Check.begin("S03 TransferBatch.replayBatch (cola FIFO circular y reversión LIFO)",
                "orden de llegada alterado, reversión que no es LIFO o que toca lotes confirmados, índice modular roto");
        TransferBatch.ArrayQueue q = new TransferBatch.ArrayQueue();
        q.add(t(1));
        q.add(t(2));
        q.add(t(3));
        Check.isTrue(q.remove().id == 1 && q.remove().id == 2, "FIFO: salen 1 y 2 en orden de llegada");
        q.add(t(4));
        q.add(t(5));
        Check.isTrue(q.headIndex() == 2 && q.capacity() == 4, "llegada y drenaje alternados: j = 2, capacidad 4");
        Check.equal(5, q.get(2).id, "elemento lógico 2 en a[(j + 2) % 4] = a[0]: vuelta del índice");
        q.add(t(6));
        q.add(t(7));   // n = 5 > 4: resize con j != 0
        Check.isTrue(q.resizes == 1 && q.headIndex() == 0 && q.capacity() == 8, "resize circular: capacidad 8 y j = 0");
        Check.isTrue(q.get(0).id == 3 && q.get(1).id == 4 && q.get(2).id == 5 && q.get(3).id == 6 && q.get(4).id == 7,
                "tras el resize el orden lógico es 3, 4, 5, 6, 7");

        TransferBatch.LinkedStack s = new TransferBatch.LinkedStack();
        s.push(t(1));
        s.push(t(2));
        s.push(t(3));
        Check.isTrue(s.pop().id == 3 && s.pop().id == 2 && s.pop().id == 1 && s.isEmpty(), "pila LIFO: 3, 2, 1");

        FraudEngine e = new FraudEngine(new int[] {1, 2, 3, 4}, 0, 100, "dll");
        e.appendBatch(new Transfer[] {new Transfer(1, 1, 1, 2, 100), new Transfer(2, 1, 2, 3, 200)});
        String confirmed = e.snapshot();
        TransferBatch.BatchResult r = e.appendBatch(new Transfer[] {
            new Transfer(3, 2, 3, 4, 300), new Transfer(4, 2, 4, 1, 400), new Transfer(5, 3, 1, 3, 500),
            new Transfer(6, 3, 2, 4, 600), new Transfer(7, 4, 3, 1, 700),
            new Transfer(1, 9, 3, 2, 999),     // conflicto tardío: id 1 con otro contenido
            new Transfer(8, 9, 1, 4, 800)});   // no se procesa
        Check.isTrue(r.failed, "el conflicto tardío hace fallar el lote");
        Check.equal("[7, 6, 5, 4, 3]", r.undoOrder.toString(), "reversión LIFO: del último aplicado al primero");
        Check.isTrue(r.status[0].equals("REVERTIDA") && r.status[5].equals("CONFLICTO") && r.status[6].equals("NO_PROCESADA"),
                "estados por fila: REVERTIDA, CONFLICTO y NO_PROCESADA");
        Check.equal(confirmed, e.snapshot(), "el estado vuelve exactamente al del lote confirmado (incluida revision)");
        Check.isTrue(e.verifyAgainstRecompute().isEmpty(), "vistas = recálculo tras revertir");

        TransferBatch.BatchResult ok = e.appendBatch(new Transfer[] {
            new Transfer(9, 5, 1, 99, 10), new Transfer(10, 5, 2, 1, 20), new Transfer(2, 1, 2, 3, 200)});
        Check.isTrue(!ok.failed && ok.rejected == 1 && ok.applied == 1 && ok.resent == 1,
                "una fila rechazada (cuenta 99) y un reenvío no detienen el lote");
        Check.equal("[1, 2, 10]", Check.ids(e.window.toArray()), "los eventos confirmados respetan FIFO");
        Transfer[] w = e.window.toArray();
        Check.isTrue(w[0].id == 1 && w[w.length - 1].id == 10,
                "deque: la ventana DLList expone el frente (expirar) y el final (revertir)");
    }

    // ------------------------------------------------------------------ S06
    static void s06() {
        Check.begin("S06 BalancedAccounts.loadAccountCut (AVL)",
                "rotación equivocada (LL/RR/LR/RL), altura almacenada desactualizada, duplicado que cambia la forma");
        int[][] orders = {{30, 20, 10}, {10, 20, 30}, {30, 10, 20}, {10, 30, 20}};
        String[] names = {"LL", "RR", "LR", "RL"};
        int[] rotations = {1, 1, 2, 2};
        for (int c = 0; c < orders.length; c++) {
            BalancedAccounts t = new BalancedAccounts();
            IntList cut = Check.list(orders[c][0], orders[c][1], orders[c][2], 20);   // cuarto id duplicado
            int inserted = t.loadAccountCut(cut);
            Check.isTrue(inserted == 3 && t.size() == 3, names[c] + ": 3 altas, el duplicado 20 se rechaza");
            Check.isTrue(t.root.x == 20 && t.height() == 2 && t.rotations == rotations[c],
                    names[c] + ": raíz 20, altura 2, " + rotations[c] + " rotación(es)");
            Check.isTrue(t.invariantHolds(), names[c] + ": verificador independiente (alturas recalculadas, |fb| <= 1)");
        }
        BalancedAccounts fake = new BalancedAccounts();
        fake.loadAccountCut(Check.list(10, 20, 30));
        fake.root.height = 5;
        Check.isTrue(!fake.invariantHolds(), "el verificador detecta una altura almacenada falsa");

        AccountOrder bst = new AccountOrder();
        BalancedAccounts avl = new BalancedAccounts();
        for (int id = 1; id <= 1000; id++) {
            bst.addAccount(id);
            avl.add(id);
        }
        Check.isTrue(bst.height() == 1000 && avl.height() <= 14,
                "mismo corte creciente de 1000 cuentas: BST altura " + bst.height() + ", AVL altura " + avl.height());
        long b0 = bst.comparisons;
        long a0 = avl.comparisons;
        bst.findAccount(1000);
        avl.contains(1000);
        Check.isTrue(bst.comparisons - b0 == 1000 && avl.comparisons - a0 <= 14,
                "buscar 1000: " + (bst.comparisons - b0) + " comparaciones en BST frente a " + (avl.comparisons - a0) + " en AVL");
        Check.equal(bst.inorder().toString(), avl.inorder().toString(), "BST y AVL dan la misma auditoría ordenada");
        Check.isTrue(new BalancedAccounts().height() == 0 && !new BalancedAccounts().contains(1), "AVL vacío");
    }

    // ------------------------------------------------------------------ S11
    static void s11() {
        Check.begin("S11 AccountGraph.traceReachability (BFS en lista y matriz)",
                "vértice encolado dos veces, distancia mal calculada con dos caminos, arco usado en sentido inverso");
        String[] kinds = {"list", "matrix"};
        String[] orders = new String[2];
        long[] steps = new long[2];
        for (int c = 0; c < 2; c++) {
            AccountGraph.Graph g = AccountGraph.create(kinds[c], 6);
            g.addEdge(0, 1);
            g.addEdge(0, 2);
            g.addEdge(1, 3);
            g.addEdge(2, 3);   // dos caminos hacia 3
            g.addEdge(4, 0);   // arco solo inverso: 0 no alcanza a 4
            g.addEdge(0, 1);   // transferencia repetida: un solo arco
            Check.equal(2, g.outDegree(0), kinds[c] + ": el arco repetido no duplica (grado de salida 2)");
            Check.isTrue(g.hasEdge(4, 0) && !g.hasEdge(0, 4), kinds[c] + ": hasEdge respeta la dirección");
            AccountGraph.BfsResult r = AccountGraph.traceReachability(g, 0);
            Check.equal("[0, 1, 1, 2, -1, -1]", Check.arr(r.distance),
                    kinds[c] + ": fuente 0, niveles 1 y 2; 4 (solo inverso) y 5 (aislado) inalcanzables");
            Check.equal(4, r.enqueued, kinds[c] + ": 3 se encola una sola vez (marcado al encolar)");
            orders[c] = r.order.toString();
            steps[c] = g.steps();
            g.removeEdge(1, 3);
            Check.equal(2, AccountGraph.traceReachability(g, 0).distance[3], kinds[c] + ": sin 1->3 sigue el camino 0->2->3");
            g.removeEdge(2, 3);
            Check.equal(-1, AccountGraph.traceReachability(g, 0).distance[3], kinds[c] + ": sin ambos arcos 3 es inalcanzable");
        }
        Check.equal(orders[0], orders[1], "misma traza BFS en lista y matriz (mismo orden de vecinos)");
        Check.isTrue(steps[1] > steps[0], "la matriz inspecciona más entradas (" + steps[1] + ") que la lista (" + steps[0] + ")");
        AccountGraph.AdjacencyListGraph u = new AccountGraph.AdjacencyListGraph(3);
        u.addUndirectedEdge(0, 2);
        Check.isTrue(u.hasEdge(0, 2) && u.hasEdge(2, 0), "una mutación no dirigida preserva ambas orientaciones");
        boolean thrown = false;
        try {
            AccountGraph.traceReachability(u, 7);
        } catch (IndexOutOfBoundsException e) {
            thrown = true;
        }
        Check.isTrue(thrown, "fuente fuera de rango: excepción");
        AccountGraph.Graph single = AccountGraph.create("list", 1);
        Check.equal("[0]", Check.arr(AccountGraph.traceReachability(single, 0).distance), "singleton: distancia 0");
    }

    // ------------------------------------------------------------------ S12
    static void s12() {
        Check.begin("S12 AccountGraph.findCycle* y scanIslands (DFS y componentes débiles)",
                "ciclo no detectado o falso ciclo por un arco sin retorno, cuentas aisladas perdidas, órdenes rec/iter distintos");
        AccountGraph.Graph g = AccountGraph.create("list", 5);
        g.addEdge(0, 1);
        g.addEdge(1, 2);
        g.addEdge(2, 0);   // triángulo dirigido
        g.addEdge(2, 3);   // arco sin retorno; 4 no tiene eventos
        AccountGraph.DfsResult rec = AccountGraph.findCycleRecursive(g);
        AccountGraph.DfsResult it = AccountGraph.findCycleIterative(g);
        Check.isTrue(rec.hasCycle && it.hasCycle, "ambos DFS detectan el triángulo");
        Check.equal("[0, 1, 2]", it.cycle.toString(), "ciclo reconstruido por padres: 0 -> 1 -> 2 -> 0");
        Check.isTrue(Check.arr(rec.discovery).equals(Check.arr(it.discovery)) && Check.arr(rec.finish).equals(Check.arr(it.finish)),
                "órdenes de entrada y salida idénticos en recursivo e iterativo: d=" + Check.arr(it.discovery)
                        + " f=" + Check.arr(it.finish));
        boolean black = true;
        boolean nested = true;
        for (int v = 0; v < 5; v++) {
            black &= it.color[v] == AccountGraph.BLACK;
            nested &= it.discovery[v] < it.finish[v];
        }
        Check.isTrue(black && nested, "al terminar todos son BLACK y entrada < salida");
        Check.isTrue(it.discovery[0] < it.discovery[3] && it.finish[3] < it.finish[0],
                "paréntesis: 3 abre y cierra dentro del intervalo de 0 (camino activo)");
        AccountGraph.Islands isl = AccountGraph.scanIslands(g);
        Check.isTrue(isl.count == 2 && isl.sizes[0] == 4 && isl.sizes[1] == 1 && isl.component[4] == 1,
                "componentes débiles {0,1,2,3} y {4}: la cuenta sin eventos se conserva");
        g.removeEdge(2, 0);
        Check.isTrue(!AccountGraph.findCycleRecursive(g).hasCycle && !AccountGraph.findCycleIterative(g).hasCycle,
                "sin el arco de retorno no hay ciclo (2->3 no lo crea)");

        int n = 200000;
        AccountGraph.Graph chain = AccountGraph.create("list", n);
        for (int i = 0; i + 1 < n; i++) chain.addEdge(i, i + 1);
        AccountGraph.DfsResult deep = AccountGraph.findCycleIterative(chain);
        Check.isTrue(!deep.hasCycle && deep.maxDepth == n, "cadena profunda de " + n + ": iterativo sin ciclo, profundidad " + deep.maxDepth);
        Check.equal(1, AccountGraph.scanIslands(chain).count, "la cadena es una sola componente débil");
        try {
            AccountGraph.DfsResult r = AccountGraph.findCycleRecursive(chain);
            Check.info("el DFS recursivo terminó en esta JVM (profundidad " + r.maxDepth + ")");
        } catch (StackOverflowError e) {
            Check.info("el DFS recursivo desborda la pila con " + n + " niveles: por eso el motor usa el iterativo");
        }
        chain.addEdge(n - 1, 0);
        AccountGraph.DfsResult cyc = AccountGraph.findCycleIterative(chain);
        Check.isTrue(cyc.hasCycle && cyc.cycle.size() == n, "con el arco de vuelta el iterativo halla el ciclo de " + n);
    }

    // ------------------------------------------------------------------ CS166-B
    static void cs166() {
        Check.begin("CS166-B OddSketch: identidad, saturación y estimador",
                "sketches distintos para conjuntos iguales, estimación aceptada fuera de régimen, estimador sesgado");
        OddSketch s = new OddSketch(32, 64, 0.8, 7);
        long[] a = s.build(Check.list(1, 2, 3, 4, 5));
        long[] b = s.build(Check.list(5, 4, 3, 2, 1));
        int z = OddSketch.differingBits(a, b);
        Check.isTrue(z == 0 && s.estimate(z) == 1.0, "mismo conjunto en otro orden: z = 0 y Ĵ = 1");
        long[] c = s.build(Check.list(100, 101, 102, 103, 104, 105, 106, 107, 108, 109));
        int zc = OddSketch.differingBits(a, c);
        Check.isTrue(!s.inRegime(zc), "conjuntos disjuntos: z = " + zc + " de 64, fuera de régimen (2z/n > 0.8) -> respaldo exacto");
        Check.isTrue(Double.isNaN(s.estimate(32)), "z = n/2: sketch saturado, el estimador no está definido (NaN)");
        boolean thrown = false;
        try {
            s.build(new IntList());
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        Check.isTrue(thrown, "conjunto vacío: el MinHash no está definido (se rechaza)");

        IntList x = new IntList();
        IntList y = new IntList();
        for (int i = 1; i <= 9; i++) {
            x.add(i);
            y.add(i);
        }
        x.add(10);
        y.add(11);
        double exact = ExactNeighborhoods.jaccard(x, y);   // 9/11
        double sum = 0;
        int inRegime = 0;
        for (int seed = 1; seed <= 50; seed++) {
            OddSketch r = new OddSketch(32, 64, 0.8, seed);
            int zz = OddSketch.differingBits(r.build(x), r.build(y));
            if (r.inRegime(zz)) {
                sum += r.estimate(zz);
                inRegime++;
            }
        }
        double mean = sum / inRegime;
        Check.isTrue(inRegime == 50 && Math.abs(mean - exact) < 0.1,
                "J = " + CsvIO.fmt(exact, 3) + ": media de Ĵ en 50 semillas = " + CsvIO.fmt(mean, 3) + " (error < 0.1, siempre en régimen)");

        // Régimen del protocolo (2z/n <= 0.63, es decir Ĵ >= 0.5): con conjuntos disjuntos (J = 0)
        // el ruido de z deja entrar algunos pares con 64 bits; con 256 bits casi ninguno.
        int false64 = 0;
        int false256 = 0;
        for (int seed = 1; seed <= 400; seed++) {
            IntList p = new IntList();
            IntList r = new IntList();
            for (int i = 0; i < 8; i++) {
                p.add(seed * 1000 + i);
                r.add(seed * 1000 + 100 + i);
            }
            OddSketch small = new OddSketch(32, 64, 0.63, seed);
            OddSketch large = new OddSketch(128, 256, 0.63, seed);
            if (small.inRegime(OddSketch.differingBits(small.build(p), small.build(r)))) false64++;
            if (large.inRegime(OddSketch.differingBits(large.build(p), large.build(r)))) false256++;
        }
        Check.isTrue(false64 > false256,
                "J = 0 aceptado como alta similitud: " + false64 + "/400 con (32, 64) frente a " + false256 + "/400 con (128, 256)");

        OddSketch tiny = new OddSketch(4, 64, 0.8, 3);
        long[] mins = tiny.minHashes(Check.list(7, 8));
        StringBuilder trace = new StringBuilder();
        for (int i = 0; i < 4; i++) trace.append(" i=").append(i).append("->bit ").append(tiny.position(i, mins[i]));
        Check.info("traza k=4 de {7, 8}:" + trace);
    }
}
