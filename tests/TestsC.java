/*
 * CC-232 G02 - Pruebas del módulo C: S05, S07, S10, S13, CS166-C y bordes del CLI.
 */
public class TestsC {
    // ------------------------------------------------------------------ S05
    static void s05() {
        Check.begin("S05 AccountOrder.deactivateAccount (bajas en BST)",
                "n que baja dos veces o ninguna, parent colgante tras splice, raíz perdida");
        AccountOrder t = new AccountOrder();
        for (int id : new int[] {40, 20, 60, 10, 30, 50, 70, 55}) t.addAccount(id);
        Check.isTrue(!t.deactivateAccount(99) && t.size() == 8, "cuenta ausente: false y n no cambia");
        Check.isTrue(t.deactivateAccount(10) && t.size() == 7 && t.invariantHolds(), "baja de una hoja (10)");
        Check.isTrue(t.deactivateAccount(50) && t.size() == 6 && t.invariantHolds(), "baja de un nodo con un hijo (50 -> 55)");
        Check.isTrue(t.root.right.left.x == 55 && t.root.right.left.parent == t.root.right,
                "splice: 55 sube y su parent es 60");
        Check.isTrue(t.deactivateAccount(40) && t.root.x == 55 && t.size() == 5 && t.invariantHolds(),
                "baja de la raíz con dos hijos: copia el sucesor 55 y n baja una sola vez");
        Check.equal("[20, 30, 55, 60, 70]", t.inorder().toString(), "inorder tras las tres formas de baja");
        for (int id : new int[] {20, 30, 55, 60, 70}) t.deactivateAccount(id);
        Check.isTrue(t.root == null && t.size() == 0 && t.invariantHolds(), "dar de baja todo deja el árbol vacío");
        AccountOrder single = new AccountOrder();
        single.addAccount(7);
        Check.isTrue(single.deactivateAccount(7) && single.root == null && single.size() == 0, "singleton: la raíz se retira");

        FraudEngine e = new FraudEngine(new int[] {1, 2, 3}, 0, 100, "dll");
        e.appendBatch(new Transfer[] {new Transfer(1, 1, 1, 2, 10), new Transfer(2, 50, 2, 3, 10)});
        Check.isTrue(e.auditCut.findAccount(1), "la cuenta 1 está en el corte mientras tiene actividad");
        e.expire(10);
        Check.isTrue(!e.auditCut.findAccount(1) && e.auditCut.findAccount(2) && e.auditCut.findAccount(3),
                "al expirar su única transferencia, la cuenta 1 sale del corte (deactivateAccount)");
        Check.isTrue(e.verifyAgainstRecompute().isEmpty(), "corte = cuentas con actividad > 0 (recálculo)");
    }

    // ------------------------------------------------------------------ S07
    static AlertRanking.Alert[] alerts(int[][] pairs) {
        AlertRanking.Alert[] out = new AlertRanking.Alert[pairs.length];
        for (int i = 0; i < pairs.length; i++) out[i] = new AlertRanking.Alert(pairs[i][0], pairs[i][1]);
        return out;
    }

    static void s07() {
        Check.begin("S07 AlertRanking.extractTop (heap con desempate por id)",
                "empates resueltos de forma no determinista, cuenta repetida, heap roto tras heapify");
        int[][] data = {{30, 5000}, {10, 5000}, {20, 5000}, {40, 7000}, {50, 1000}};
        AlertRanking.TopK h = AlertRanking.extractTop(alerts(data), 3, true);
        AlertRanking.TopK s = AlertRanking.extractTop(alerts(data), 3, false);
        Check.equal("40,10,20", Check.alerts(h.alerts), "heapify: 40 (mayor puntaje) y luego empate 5000 por id 10, 20");
        Check.equal("40,10,20", Check.alerts(s.alerts), "altas sucesivas: mismo resultado");
        Check.isTrue(new AlertRanking.AlertHeap(alerts(data)).invariantHolds(), "heapify deja la propiedad del heap");
        AlertRanking.Alert[] rest = h.heap.remaining();
        int sum = 0;
        for (AlertRanking.Alert a : h.alerts) sum += a.account;
        for (AlertRanking.Alert a : rest) sum += a.account;
        Check.isTrue(h.alerts.length + rest.length == 5 && sum == 150 && h.heap.invariantHolds(),
                "multiconjunto: extraídas + pendientes = las 5 cuentas, sin repetir; el heap sigue válido");
        Check.equal(0, AlertRanking.extractTop(alerts(data), 0, true).alerts.length, "k = 0: ninguna alerta");
        Check.equal(5, AlertRanking.extractTop(alerts(data), 9, true).alerts.length, "k > n: devuelve las n");
        Check.equal(0, AlertRanking.extractTop(new AlertRanking.Alert[0], 3, true).alerts.length, "sin candidatos: vacío");
        Check.equal("7", Check.alerts(AlertRanking.extractTop(alerts(new int[][] {{7, 1}}), 3, true).alerts), "singleton");

        int n = 1023;
        int[][] increasing = new int[n][];
        for (int i = 0; i < n; i++) increasing[i] = new int[] {i + 1, i + 1};   // cada alta es la mejor: sube a la raíz
        AlertRanking.TopK hb = AlertRanking.extractTop(alerts(increasing), 0, true);
        AlertRanking.TopK sb = AlertRanking.extractTop(alerts(increasing), 0, false);
        Check.isTrue(hb.buildComparisons < sb.buildComparisons,
                "construir con heapify: " + hb.buildComparisons + " comparaciones (O(n)) frente a "
                        + sb.buildComparisons + " con altas sucesivas (O(n log n) en este orden)");
    }

    // ------------------------------------------------------------------ S10
    static void s10() {
        Check.begin("S10 AccountStats.updateCounts (Map de frecuencias, Set hash frente a AVL)",
                "frecuencias por contraparte en vez de por transferencia, inversa que duplica, ceros que quedan en el Map");
        FraudEngine e = new FraudEngine(new int[] {1, 2, 3}, 0, 100, "dll");
        e.appendBatch(new Transfer[] {
            new Transfer(1, 1, 1, 2, 10), new Transfer(2, 2, 1, 2, 10), new Transfer(3, 3, 1, 2, 10),
            new Transfer(4, 4, 2, 1, 10), new Transfer(5, 5, 1, 3, 10)});
        AccountStats st = e.stats;
        int i1 = e.indexOf(1);
        int i2 = e.indexOf(2);
        Check.equal(3, st.pairCount(1, 2), "frecuencia 1->2 = 3 (put y actualización con get)");
        Check.equal(1, st.pairCount(2, 1), "la inversa 2->1 es otro par: 1");
        Check.isTrue(!st.pairCount.containsKey(AccountStats.pairKey(3, 1)) && st.pairCount.get(AccountStats.pairKey(3, 1)) == null,
                "par ausente 3->1: containsKey false y get null");
        Check.equal(2, st.neighbors[i1].size(), "N(1) = {2, 3}: contrapartes únicas (no 5)");
        Check.equal(1, st.neighbors[i2].size(), "N(2) = {1} aunque haya envíos en ambos sentidos");
        Check.equal(4, st.neighbors[i1].get(2), "conteo no dirigido 1<->2 = 3 + 1");
        Check.equal(5, st.activity[i1], "actividad(1) = 5 transferencias");
        IntList hashKeys = st.counterparts(i1);
        BalancedAccounts tree = st.orderedCounterparts(i1);
        Check.isTrue(hashKeys.size() == 2 && hashKeys.contains(2) && hashKeys.contains(3), "Set hash de N(1) = {2, 3}");
        Check.equal("[2, 3]", tree.inorder().toString(), "Set ordenado AVL de N(1) = [2, 3]");
        NeighborhoodSimilarity.HashNeighbors hs = new NeighborhoodSimilarity.HashNeighbors(st.neighbors[i1]);
        boolean same = true;
        for (int x : new int[] {1, 2, 3, 4}) same &= hs.contains(x) == tree.contains(x);
        Check.isTrue(same, "pertenencia idéntica en hash y AVL para 1, 2, 3 y 4");
        e.expire(4);   // retira las tres 1->2
        Check.isTrue(!st.pairCount.containsKey(AccountStats.pairKey(1, 2)), "al llegar a 0 el par 1->2 sale del Map");
        Check.isTrue(st.neighbors[i1].containsKey(2) && st.neighbors[i1].get(2) == 1,
                "2 sigue en N(1) por la inversa 2->1 (ambos sentidos)");
        e.expire(5);   // retira 2->1
        Check.isTrue(!st.neighbors[i1].containsKey(2) && st.neighbors[i1].size() == 1, "sin transferencias, 2 sale de N(1)");
        Check.isTrue(e.verifyAgainstRecompute().isEmpty(), "Map y Sets = recálculo tras las actualizaciones");
    }

    // ------------------------------------------------------------------ S13
    static String compare(FraudEngine e, FraudEngine.Query q) {
        String check = e.verifyAgainstRecompute();
        if (!check.isEmpty()) return check;
        AlertRanking.Alert[] incremental = e.publishAlerts(q).alerts;
        AlertRanking.Alert[] recomputed = e.rebuiltFromLedger().publishAlerts(q).alerts;
        return Check.sameAlerts(incremental, recomputed) ? "" : "alertas distintas del recálculo";
    }

    static void s13() {
        Check.begin("S13 FraudEngine.publishAlerts (integración y recálculo)",
                "vista derivada desincronizada tras reenvío o expiración, evidencia vencida, operación inválida que muta");
        int[] accounts = {101, 102, 103, 104, 105, 106};
        FraudEngine e = new FraudEngine(accounts, 0, 100, "dll");
        FraudEngine.Query q = new FraudEngine.Query();
        q.rule = "sim";
        q.k = 3;
        q.theta = 1;
        e.appendBatch(new Transfer[] {
            new Transfer(1, 1, 101, 102, 900), new Transfer(2, 2, 102, 103, 900), new Transfer(3, 3, 103, 101, 900),
            new Transfer(4, 4, 101, 104, 500), new Transfer(5, 5, 102, 104, 500), new Transfer(6, 6, 103, 104, 500),
            new Transfer(7, 7, 105, 106, 50)});
        Check.equal("", compare(e, q), "alta: vistas y alertas = recálculo");
        TransferBatch.BatchResult r = e.appendBatch(new Transfer[] {new Transfer(2, 2, 102, 103, 900), new Transfer(8, 8, 106, 105, 60)});
        Check.isTrue(r.resent == 1 && r.applied == 1, "reenvío de tx2 (se cuenta una vez) y alta de tx8");
        Check.equal("", compare(e, q), "reenvío: vistas y alertas = recálculo");
        Check.equal(4, e.expire(5), "expiración a [5, 100): salen tx1 a tx4");
        Check.equal("", compare(e, q), "expiración: vistas y alertas = recálculo");
        FraudEngine.Publication p = e.publishAlerts(q);
        boolean current = true;
        for (AlertRanking.Alert a : p.alerts) {
            String ev = a.reasons.substring(a.reasons.indexOf("evidencia=") + 10);
            if (ev.equals("-")) continue;
            for (String id : ev.split("\\|")) {
                int tx = Integer.parseInt(id);
                boolean inWindow = false;
                for (Transfer t : e.window.toArray()) if (t.id == tx && t.tick >= e.start) inWindow = true;
                current &= inWindow && e.ids.contains(tx) && e.indexOf(a.account) >= 0;
            }
        }
        Check.isTrue(current && p.alerts.length == 3, "consulta: cada alerta cita cuentas y transferencias vigentes");

        String before = e.snapshot();
        Check.equal(-1, e.expire(2), "operación inválida: expirar hacia atrás se rechaza");
        Check.equal(before, e.snapshot(), "la fuente de verdad y los índices conservan la revisión anterior");
        TransferBatch.BatchResult bad = e.appendBatch(new Transfer[] {
            new Transfer(9, 9, 104, 105, 70), new Transfer(8, 8, 106, 105, 61)});
        Check.isTrue(bad.failed, "lote con conflicto (tx8 con otro monto) falla");
        Check.equal(before, e.snapshot(), "tras revertir el lote, estado y revisión idénticos");
        Check.equal("", compare(e, q), "las vistas siguen iguales al recálculo");
    }

    // ------------------------------------------------------------------ CS166-C
    static void cs166() {
        Check.begin("CS166-C Comparación de rankings exacto y sketch (k predeclarado, sin fuga)",
                "selección que usa etiquetas, k elegido mirando resultados, coincidencia mal calculada");
        Generator.Dataset ds = Generator.generate(64, "estructurado", 11, 4, 1000);
        int k = 64 / 16;   // k_divisor = 16 fijado en experiments/configuration.json antes de medir
        Benchmark.Run r = Benchmark.ingest(ds.accountIds, ds.rows, 0, 1000, 100);
        FraudEngine.Query q = Benchmark.query("sim", k, 2);
        AlertRanking.Alert[] first = r.engine.publishAlerts(q).alerts;
        int[] inverted = new int[ds.labels.length];
        for (int i = 0; i < inverted.length; i++) inverted[i] = 1 - ds.labels[i];
        Evaluator.Metrics m1 = Evaluator.evaluate(first, k, ds.labels, r.engine.accountIndex);
        AlertRanking.Alert[] second = r.engine.publishAlerts(q).alerts;
        Evaluator.Metrics m2 = Evaluator.evaluate(second, k, inverted, r.engine.accountIndex);
        Check.isTrue(Check.sameAlerts(first, second), "las alertas no cambian al invertir las etiquetas (el motor no las lee)");
        Check.equal(first.length, m1.truePositives + m2.truePositives, "VP con etiquetas + VP con etiquetas invertidas = alertas");
        Check.equal(k, first.length, "se publican exactamente k = " + k + " alertas");

        FraudEngine.Query qs = Benchmark.query("sketch", k, 2);
        qs.sketch = new OddSketch(32, 64, 0.8, 99);
        AlertRanking.Alert[] s1 = r.engine.publishAlerts(qs).alerts;
        qs.sketch = new OddSketch(32, 64, 0.8, 99);
        AlertRanking.Alert[] s2 = r.engine.publishAlerts(qs).alerts;
        Check.isTrue(Check.sameAlerts(s1, s2), "misma semilla de sketch: mismo ranking (reproducible)");
        Check.isTrue(Benchmark.overlap(first, first) == 1.0 && Benchmark.orderChanges(first, first) == 0,
                "comparar un ranking consigo mismo: coincidencia 1 y 0 cambios");
        AlertRanking.Alert[] a = alerts(new int[][] {{1, 9}, {2, 8}, {3, 7}, {4, 6}});
        AlertRanking.Alert[] b = alerts(new int[][] {{1, 9}, {3, 8}, {5, 7}, {6, 6}});
        Check.isTrue(Benchmark.overlap(a, b) == 0.5 && Benchmark.orderChanges(a, b) == 3,
                "top-4 {1,2,3,4} frente a {1,3,5,6}: coincidencia 0.5 y 3 posiciones cambiadas");
        Check.equal("NA", CsvIO.fmt(Evaluator.evaluate(new AlertRanking.Alert[0], k, ds.labels, r.engine.accountIndex).precision, 4),
                "sin alertas la precisión es NA (denominador cero)");
    }

    // ------------------------------------------------------------------ bordes del CLI
    static void write(String path, String text) {
        try {
            java.io.PrintWriter w = CsvIO.writer(path);
            w.print(text);
            w.close();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String read(String path) {
        try {
            String[] lines = CsvIO.readLines(path);
            StringBuilder s = new StringBuilder();
            for (String l : lines) s.append(l).append('\n');
            return s.toString();
        } catch (java.io.IOException e) {
            return "";
        }
    }

    static void edges() {
        Check.begin("BORDES Entradas vacías, singleton e inválidas por CLI",
                "salida 0 con archivos inválidos, métricas con denominador cero no marcadas NA, filas inválidas que mutan");
        String base = "out/test-tmp";
        write(base + "/vacio/accounts.csv", "cuenta\n");
        write(base + "/vacio/tx.csv", Main.TX_HEADER + "\n");
        write(base + "/vacio/labels.csv", "cuenta,etiqueta\n");
        Check.equal(0, Main.run(new String[] {"run", "--input", base + "/vacio", "--output", base + "/vacio_out"}),
                "catálogo y transferencias vacíos: salida 0");
        Check.isTrue(read(base + "/vacio_out/metrics.csv").contains(",0,0,0,0,NA,NA"),
                "sin alertas ni positivos: precision y recall NA");

        write(base + "/single/accounts.csv", "cuenta\n5\n");
        write(base + "/single/tx.csv", Main.TX_HEADER + "\nabc,1,5,5,10\n1,1,5,5,10\n2,1,5,9,10\n3,1,5,5,-1\n");
        Check.equal(0, Main.run(new String[] {"run", "--input", base + "/single", "--output", base + "/single_out", "--theta", "1"}),
                "una cuenta y solo filas inválidas: salida 0");
        String rows = read(base + "/single_out/rows.csv");
        Check.isTrue(rows.contains("formato inválido") && rows.contains("autotransferencia")
                && rows.contains("cuenta de destino desconocida") && rows.contains("monto negativo"),
                "cada fila inválida queda registrada con su motivo");
        Check.isTrue(read(base + "/single_out/alerts.csv").trim().equals("posicion,cuenta,puntaje,motivos"),
                "las filas rechazadas no mutan: no hay alertas");

        write(base + "/dup/accounts.csv", "cuenta\n1\n1\n");
        write(base + "/dup/tx.csv", Main.TX_HEADER + "\n");
        Check.equal(2, Main.run(new String[] {"run", "--input", base + "/dup", "--output", base + "/dup_out"}),
                "cuenta duplicada en accounts.csv: salida 2");
        write(base + "/head/accounts.csv", "id\n1\n");
        Check.equal(2, Main.run(new String[] {"run", "--input", base + "/head", "--output", base + "/head_out"}),
                "cabecera inválida: salida 2");
        Check.equal(2, Main.run(new String[] {"run", "--input", base + "/no-existe", "--output", base + "/x"}),
                "archivo ilegible: salida 2");
        write(base + "/lab/accounts.csv", "cuenta\n1\n2\n");
        write(base + "/lab/tx.csv", Main.TX_HEADER + "\n1,1,1,2,10\n");
        write(base + "/lab/labels.csv", "cuenta,etiqueta\n3,1\n");
        Check.equal(2, Main.run(new String[] {"run", "--input", base + "/lab", "--output", base + "/lab_out"}),
                "etiqueta de una cuenta desconocida: salida 2");
        Check.equal(2, Main.run(new String[] {"run", "--input", base + "/lab", "--output", base + "/lab_out", "--rule", "xyz"}),
                "regla desconocida: salida 2");
    }
}
