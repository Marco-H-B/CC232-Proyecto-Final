/*
 * CC-232 G02 - Módulo C: interfaz de consola (integración del flujo).
 *
 *   java -cp out Main run --input DIR --output DIR [opciones]
 *   java -cp out Main generate --accounts N --regime R --seed S --output DIR
 *   java -cp out Main import-ibm --raw ARCHIVO --output DIR
 *   java -cp out Main benchmark --profile P --seeds F --config F --output F [--sha SHA]
 *   java -cp out Main summarize --input-dir results/raw --output-dir results/summary
 *
 * Opciones de run (todas con valor por defecto):
 *   --start 0 --end 2147483647   ventana [start, end)
 *   --k 5 --theta 2 --rule sim    regla: act | sim | sketch
 *   --batch 100                   filas bien formadas por lote (una fila con formato inválido
 *                                 se rechaza al leerla y no ocupa lugar en ningún lote)
 *   --window dll|sll  --graph list|matrix  --set hash|avl  --dfs iter|rec  --index bst|avl
 *   --sketch-k 128 --sketch-bits 256 --sketch-ratio 0.63 --sketch-seed 1
 *
 * Códigos de salida: 0 correcto; 2 archivo ilegible o inválido, o argumentos inválidos.
 */
import java.io.IOException;
import java.io.PrintWriter;

public class Main {
    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length == 0) {
            usage();
            return 2;
        }
        try {
            String command = args[0];
            if (command.equals("run")) return runPipeline(args);
            if (command.equals("generate")) return generate(args);
            if (command.equals("import-ibm")) {
                IbmImporter.run(required(args, "--raw"), required(args, "--output"));
                System.out.println("Importación terminada en " + required(args, "--output"));
                return 0;
            }
            if (command.equals("benchmark")) return Benchmark.run(args);
            if (command.equals("summarize")) return Summarize.run(args);
            usage();
            return 2;
        } catch (IOException e) {
            System.err.println("ERROR de lectura o escritura: " + e.getMessage());
            return 2;
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR de entrada: " + e.getMessage());
            return 2;
        }
    }

    static void usage() {
        System.err.println("uso: java Main run|generate|import-ibm|benchmark|summarize [opciones] (ver README.md)");
    }

    // ------------------------------------------------------------ argumentos
    static String arg(String[] args, String name, String def) {
        for (int i = 1; i < args.length - 1; i++) {
            if (args[i].equals(name)) return args[i + 1];
        }
        return def;
    }

    static String required(String[] args, String name) {
        String v = arg(args, name, null);
        if (v == null) throw new IllegalArgumentException("falta el argumento " + name);
        return v;
    }

    static int intArg(String[] args, String name, int def) {
        String v = arg(args, name, null);
        return v == null ? def : Integer.parseInt(v);
    }

    static String choice(String[] args, String name, String def, String[] allowed) {
        String v = arg(args, name, def);
        for (String a : allowed) {
            if (a.equals(v)) return v;
        }
        throw new IllegalArgumentException("valor inválido para " + name + ": " + v);
    }

    // ------------------------------------------------------------ lectura de entradas
    // accounts.csv: cabecera "cuenta" y un id entero >= 0 por fila, sin repetidos.
    static int[] readAccounts(String path) throws IOException {
        String[] lines = CsvIO.readLines(path);
        if (lines.length == 0 || !lines[0].trim().equals("cuenta")) {
            throw new IllegalArgumentException(path + ": la cabecera debe ser 'cuenta'");
        }
        IntList ids = new IntList();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            int id;
            try {
                id = Integer.parseInt(line);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(path + " fila " + i + ": id de cuenta no entero");
            }
            if (id < 0) throw new IllegalArgumentException(path + " fila " + i + ": id de cuenta negativo");
            ids.add(id);
        }
        return ids.toArray();
    }

    static final String TX_HEADER = "id,tick,origen,destino,monto_centimos";

    // Una fila de tx.csv; null si el formato es inválido (se rechaza por fila).
    static Transfer parseTransfer(String line, int row) {
        String[] f = line.split(",", -1);
        if (f.length != 5) return null;
        try {
            return new Transfer(Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim()),
                    Integer.parseInt(f[2].trim()), Integer.parseInt(f[3].trim()),
                    Long.parseLong(f[4].trim()), row);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------ run
    static int runPipeline(String[] args) throws IOException {
        String input = required(args, "--input");
        String output = required(args, "--output");
        int start = intArg(args, "--start", 0);
        int end = intArg(args, "--end", Integer.MAX_VALUE);
        int batch = intArg(args, "--batch", 100);
        if (batch < 1) throw new IllegalArgumentException("--batch debe ser >= 1");
        FraudEngine.Query q = new FraudEngine.Query();
        q.k = intArg(args, "--k", 5);
        q.theta = intArg(args, "--theta", 2);
        q.rule = choice(args, "--rule", "sim", new String[] {"act", "sim", "sketch"});
        q.graphKind = choice(args, "--graph", "list", new String[] {"list", "matrix"});
        q.setKind = choice(args, "--set", "hash", new String[] {"hash", "avl"});
        q.dfsKind = choice(args, "--dfs", "iter", new String[] {"iter", "rec"});
        q.indexKind = choice(args, "--index", "bst", new String[] {"bst", "avl"});
        String windowKind = choice(args, "--window", "dll", new String[] {"dll", "sll"});
        if (q.rule.equals("sketch")) {
            q.sketch = new OddSketch(intArg(args, "--sketch-k", 128), intArg(args, "--sketch-bits", 256),
                    Double.parseDouble(arg(args, "--sketch-ratio", "0.63")), intArg(args, "--sketch-seed", 1));
        }

        int[] accounts = readAccounts(input + "/accounts.csv");
        String[] lines = CsvIO.readLines(input + "/tx.csv");
        if (lines.length == 0 || !lines[0].trim().equals(TX_HEADER)) {
            throw new IllegalArgumentException(input + "/tx.csv: la cabecera debe ser " + TX_HEADER);
        }
        FraudEngine engine = new FraudEngine(accounts, start, end, windowKind);

        // Estado por fila (índice = número de fila de datos).
        String[] status = new String[lines.length];
        String[] reason = new String[lines.length];
        String[] idText = new String[lines.length];
        int[] counts = new int[6];   // aceptadas, reenvíos, rechazadas, conflictos, revertidas, no procesadas
        Transfer[] pending = new Transfer[batch];
        int np = 0;
        int batches = 0;
        int failedBatches = 0;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            Transfer t = parseTransfer(lines[i], i);
            if (t == null) {
                status[i] = "RECHAZADA";
                reason[i] = "formato inválido";
                idText[i] = "";
                counts[2]++;
                continue;
            }
            pending[np++] = t;
            if (np == batch) {
                if (flush(engine, pending, np, status, reason, idText, counts)) failedBatches++;
                batches++;
                np = 0;
            }
        }
        if (np > 0) {
            if (flush(engine, pending, np, status, reason, idText, counts)) failedBatches++;
            batches++;
        }

        FraudEngine.Publication p = engine.publishAlerts(q);
        String check = engine.verifyAgainstRecompute();

        PrintWriter rows = CsvIO.writer(output + "/rows.csv");
        rows.println("fila,id,estado,motivo");
        for (int i = 1; i < lines.length; i++) {
            if (status[i] != null) rows.println(i + "," + idText[i] + "," + status[i] + "," + reason[i]);
        }
        rows.close();

        PrintWriter alerts = CsvIO.writer(output + "/alerts.csv");
        alerts.println("posicion,cuenta,puntaje,motivos");
        for (int i = 0; i < p.alerts.length; i++) {
            AlertRanking.Alert a = p.alerts[i];
            alerts.println((i + 1) + "," + a.account + "," + CsvIO.fmt(a.score / 1000.0, 3) + "," + a.reasons);
        }
        alerts.close();

        PrintWriter graph = CsvIO.writer(output + "/graph.csv");
        graph.println("origen,destino,conteo");
        for (int u = 0; u < accounts.length; u++) {
            IntList out = p.graph.outEdges(u);
            int[] sorted = sortedCopy(out, accounts);
            for (int v : sorted) {
                graph.println(accounts[u] + "," + v + "," + engine.stats.pairCount(accounts[u], v));
            }
        }
        graph.close();

        PrintWriter audit = CsvIO.writer(output + "/audit.csv");
        audit.println("cuenta,actividad,contrapartes,alerta");
        for (int i = 0; i < p.auditOrder.size(); i++) {
            int id = p.auditOrder.get(i);
            int index = engine.indexOf(id);
            boolean alerted = false;
            for (AlertRanking.Alert a : p.alerts) {
                if (a.account == id) alerted = true;
            }
            audit.println(id + "," + engine.stats.activity[index] + "," + engine.stats.neighbors[index].size()
                    + "," + (alerted ? "si" : "no"));
        }
        audit.close();

        PrintWriter metrics = CsvIO.writer(output + "/metrics.csv");
        metrics.println(Evaluator.Metrics.header());
        String labelsPath = input + "/labels.csv";
        Evaluator.Metrics m = null;
        if (CsvIO.exists(labelsPath)) {
            int[] labels = Evaluator.loadLabels(labelsPath, engine.accountIds, engine.accountIndex);
            m = Evaluator.evaluate(p.alerts, q.k, labels, engine.accountIndex);
            metrics.println(m.toCsv());
        } else {
            metrics.println(q.k + "," + p.alerts.length + ",NA,NA,NA,NA,NA");
        }
        metrics.close();

        PrintWriter summary = CsvIO.writer(output + "/summary.txt");
        summary.println("entrada=" + input);
        summary.println("ventana=[" + start + "," + end + ") lote=" + batch + " lotes=" + batches
                + " lotes_fallidos=" + failedBatches);
        summary.println("regla=" + q.rule + " k=" + q.k + " theta=" + q.theta + " ventana_lista=" + windowKind
                + " grafo=" + q.graphKind + " set=" + q.setKind + " dfs=" + q.dfsKind + " indice=" + q.indexKind);
        summary.println("filas: aceptadas=" + counts[0] + " reenvios=" + counts[1] + " rechazadas=" + counts[2]
                + " conflictos=" + counts[3] + " revertidas=" + counts[4] + " no_procesadas=" + counts[5]);
        summary.println("ledger=" + engine.ledger.size() + " capacidad=" + engine.ledger.capacity()
                + " copias_por_crecer=" + engine.ledger.copies());
        summary.println("ids: n=" + engine.ids.size() + " buckets=" + engine.ids.table().capacity()
                + " factor_carga=" + CsvIO.fmt(engine.ids.table().loadFactor(), 3)
                + " bucket_mas_largo=" + engine.ids.table().maxBucketLength()
                + " rehash=" + engine.ids.table().resizes);
        summary.println("ventana: transferencias=" + engine.window.size() + " total_centimos=" + engine.window.totalCents());
        summary.println("cuentas=" + accounts.length + " arcos=" + engine.stats.pairCount.size()
                + " componentes_debiles=" + p.islands.count + " ciclo_dirigido=" + (p.dfs.hasCycle ? "si" : "no")
                + (p.dfs.hasCycle ? " ejemplo=" + cycleIds(p.dfs.cycle, accounts) : ""));
        summary.println("elegibles=" + p.eligible + " alertas=" + p.alerts.length
                + " comparaciones_heap=" + p.rankingComparisons);
        if (p.similarity != null) {
            summary.println("similitud: pares_candidatos=" + p.similarity.candidatePairs
                    + " comparaciones_set=" + p.similarity.keyComparisons
                    + " estimados_sketch=" + p.similarity.estimatedPairs
                    + " respaldo_exacto=" + p.similarity.fallbackPairs);
        }
        summary.println("auditoria: cuentas_activas=" + p.auditOrder.size() + " altura_indice=" + p.auditHeight);
        summary.println("verificacion_contra_recalculo=" + (check.isEmpty() ? "OK" : "FALLO: " + check));
        if (m != null) summary.println("metricas: " + Evaluator.Metrics.header() + " = " + m.toCsv());
        summary.close();

        System.out.println("Filas: aceptadas=" + counts[0] + ", reenvíos=" + counts[1] + ", rechazadas=" + counts[2]
                + ", conflictos=" + counts[3] + ", revertidas=" + counts[4] + ", no procesadas=" + counts[5]);
        System.out.println("Alertas publicadas: " + p.alerts.length + " (regla " + q.rule + ", k=" + q.k + ")");
        for (int i = 0; i < p.alerts.length; i++) {
            System.out.println("  " + (i + 1) + ". cuenta " + p.alerts[i].account + "  puntaje "
                    + CsvIO.fmt(p.alerts[i].score / 1000.0, 3) + "  " + p.alerts[i].reasons);
        }
        if (m != null) System.out.println("Métricas: " + Evaluator.Metrics.header() + " = " + m.toCsv());
        System.out.println("Verificación contra recálculo: " + (check.isEmpty() ? "OK" : "FALLO: " + check));
        System.out.println("Salidas en " + output + "/ (alerts.csv, graph.csv, metrics.csv, rows.csv, audit.csv, summary.txt)");
        return check.isEmpty() ? 0 : 1;
    }

    // Aplica un lote y registra el estado de cada fila. Devuelve true si el lote falló.
    private static boolean flush(FraudEngine engine, Transfer[] pending, int np, String[] status,
                                 String[] reason, String[] idText, int[] counts) {
        TransferBatch.BatchResult r = engine.appendBatch(pending, np);
        for (int j = 0; j < r.processed; j++) {
            Transfer t = r.rows[j];
            status[t.row] = r.status[j];
            reason[t.row] = r.reason[j].isEmpty() ? "-" : r.reason[j];
            idText[t.row] = Integer.toString(t.id);
            String s = r.status[j];
            if (s.equals("ACEPTADA")) counts[0]++;
            else if (s.equals("REENVIO")) counts[1]++;
            else if (s.equals("RECHAZADA")) counts[2]++;
            else if (s.equals("CONFLICTO")) counts[3]++;
            else if (s.equals("REVERTIDA")) counts[4]++;
            else counts[5]++;
        }
        return r.failed;
    }

    // Copia de los vecinos (índices) traducidos a id y ordenados por inserción (listas cortas).
    private static int[] sortedCopy(IntList indices, int[] accounts) {
        int[] out = new int[indices.size()];
        for (int i = 0; i < out.length; i++) {
            int x = accounts[indices.get(i)];
            int j = i - 1;
            while (j >= 0 && out[j] > x) {
                out[j + 1] = out[j];
                j--;
            }
            out[j + 1] = x;
        }
        return out;
    }

    private static String cycleIds(IntList cycle, int[] accounts) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < cycle.size(); i++) {
            if (i > 0) s.append("->");
            s.append(accounts[cycle.get(i)]);
        }
        return s.append("->").append(accounts[cycle.get(0)]).toString();
    }

    // ------------------------------------------------------------ generate
    static int generate(String[] args) throws IOException {
        int accounts = Integer.parseInt(required(args, "--accounts"));
        String regime = required(args, "--regime");
        long seed = Long.parseLong(required(args, "--seed"));
        String out = required(args, "--output");
        Generator.Dataset ds = Generator.generate(accounts, regime, seed,
                intArg(args, "--tx-per-account", 4), intArg(args, "--window", 1000));
        Generator.write(ds, out);
        System.out.println("Generado: " + accounts + " cuentas, régimen " + regime + ", semilla " + seed + ", "
                + ds.rows.length + " filas (" + ds.resends + " reenvíos, " + ds.invalidRows + " inválidas), "
                + ds.fraudAccounts + " cuentas de fraude, " + ds.merchants + " comercios -> " + out);
        return 0;
    }
}
