/*
 * CC-232 G02 - Módulo C: campañas experimentales. Los CSV crudos salen del programa.
 *
 * Perfiles (ver experiments/protocol.md):
 *  calibracion        semillas de calibración: ACT y SIM con cada theta candidato.
 *  principal          semillas de evaluación: 3 tamaños x 3 regímenes x {ACT, SIM}.
 *                     En SIM se repite la similitud con Set AVL (subpregunta 2) y se
 *                     comprueba que las alertas sean idénticas.
 *  cs166_calibracion  semillas de calibración: Jaccard exacto vs Odd Sketch para cada
 *                     configuración (k, bits) candidata.
 *  cs166              semillas de evaluación: 3 configuraciones, exacto vs Odd Sketch.
 *  externa_calibracion IBM, partición de calibración: ACT y SIM con cada theta candidato.
 *  externa            IBM, partición de evaluación: ACT y SIM con el theta congelado.
 * Costo: conteos de operaciones (no se mide tiempo de reloj). Cada fila registra
 * semilla, huella SHA-256 de la entrada, huella de la configuración, SHA del código y estado.
 */
import java.io.IOException;
import java.io.PrintWriter;

public class Benchmark {
    // ------------------------------------------------------------ configuración JSON plana
    static class Config {
        private final String text;

        Config(String text) {
            this.text = text;
        }

        static Config load(String path) throws IOException {
            String[] lines = CsvIO.readLines(path);
            StringBuilder s = new StringBuilder();
            for (String line : lines) s.append(line).append('\n');
            return new Config(s.toString());
        }

        // Texto del valor de "key": número, "texto" o el interior de [lista].
        String raw(String key) {
            String pattern = "\"" + key + "\"";
            int i = text.indexOf(pattern);
            if (i < 0) throw new IllegalArgumentException("la configuración no tiene la clave " + key);
            int j = text.indexOf(':', i + pattern.length()) + 1;
            while (j < text.length() && Character.isWhitespace(text.charAt(j))) j++;
            if (text.charAt(j) == '[') return text.substring(j + 1, text.indexOf(']', j)).trim();
            if (text.charAt(j) == '"') return text.substring(j + 1, text.indexOf('"', j + 1));
            int e = j;
            while (e < text.length() && ",}\n".indexOf(text.charAt(e)) < 0) e++;
            return text.substring(j, e).trim();
        }

        int getInt(String key) {
            return Integer.parseInt(raw(key));
        }

        double getDouble(String key) {
            return Double.parseDouble(raw(key));
        }

        String[] getList(String key) {
            String r = raw(key);
            if (r.isEmpty()) return new String[0];
            String[] parts = r.split(",");
            for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim().replace("\"", "");
            return parts;
        }

        int[] getIntList(String key) {
            String[] parts = getList(key);
            int[] out = new int[parts.length];
            for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i]);
            return out;
        }
    }

    // ------------------------------------------------------------ semillas
    static class Seeds {
        long[] seed;
        long[] sketchSeed;
        String[] partition;

        static Seeds load(String path) throws IOException {
            String[] lines = CsvIO.readLines(path);
            if (lines.length == 0 || !lines[0].trim().equals("semilla,particion,semilla_sketch")) {
                throw new IllegalArgumentException(path + ": cabecera esperada semilla,particion,semilla_sketch");
            }
            Seeds s = new Seeds();
            int n = 0;
            for (int i = 1; i < lines.length; i++) if (!lines[i].trim().isEmpty()) n++;
            s.seed = new long[n];
            s.sketchSeed = new long[n];
            s.partition = new String[n];
            int k = 0;
            for (int i = 1; i < lines.length; i++) {
                if (lines[i].trim().isEmpty()) continue;
                String[] f = lines[i].split(",");
                s.seed[k] = Long.parseLong(f[0].trim());
                s.partition[k] = f[1].trim();
                s.sketchSeed[k] = Long.parseLong(f[2].trim());
                k++;
            }
            return s;
        }

        // Índices de las semillas de una partición (desarrollo, calibracion, evaluacion).
        IntList of(String part) {
            IntList out = new IntList();
            for (int i = 0; i < seed.length; i++) if (partition[i].equals(part)) out.add(i);
            return out;
        }
    }

    // ------------------------------------------------------------ ingesta medida
    static class Run {
        FraudEngine engine;
        int rows;
        int accepted;
        int resends;
        int rejected;
        int reverted;
        long ingestProbes;
        long ledgerCopies;
        long cutComparisons;
        String verification;
    }

    static Run ingest(int[] accounts, Transfer[] rows, int start, int end, int batch) {
        Run r = new Run();
        r.engine = new FraudEngine(accounts, start, end, "dll");
        r.rows = rows.length;
        Transfer[] pending = new Transfer[batch];
        int np = 0;
        for (Transfer t : rows) {
            pending[np++] = t;
            if (np == batch) {
                count(r, r.engine.appendBatch(pending, np));
                np = 0;
            }
        }
        if (np > 0) count(r, r.engine.appendBatch(pending, np));
        FraudEngine e = r.engine;
        r.ingestProbes = e.ids.table().probes + e.accountIndex.probes + e.stats.totalProbes();
        r.ledgerCopies = e.ledger.copies();
        r.cutComparisons = e.auditCut.comparisons;
        r.verification = e.verifyAgainstRecompute();   // después de leer los contadores
        return r;
    }

    private static void count(Run r, TransferBatch.BatchResult b) {
        for (int i = 0; i < b.processed; i++) {
            String s = b.status[i];
            if (s.equals("ACEPTADA")) r.accepted++;
            else if (s.equals("REENVIO")) r.resends++;
            else if (s.equals("RECHAZADA")) r.rejected++;
            else r.reverted++;
        }
    }

    static FraudEngine.Query query(String rule, int k, int theta) {
        FraudEngine.Query q = new FraudEngine.Query();
        q.rule = rule;
        q.k = k;
        q.theta = theta;
        return q;
    }

    static boolean sameAlerts(AlertRanking.Alert[] a, AlertRanking.Alert[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (a[i].account != b[i].account || a[i].score != b[i].score) return false;
        }
        return true;
    }

    // ------------------------------------------------------------ ejecución
    static final String MAIN_HEADER = "perfil,variante,cuentas,regimen,semilla,k,theta,filas,aceptadas,reenvios,"
            + "rechazadas,revertidas,positivos,alertas,vp,fp,precision,recall,sondeos_hash_ingesta,copias_ledger,"
            + "comparaciones_corte,comparaciones_heap,pares_candidatos,pasos_candidatos,comparaciones_set_hash,"
            + "comparaciones_set_avl,alertas_iguales_avl,memoria_bits_vecindarios,verificacion,huella_entrada,"
            + "huella_config,sha_codigo,estado";

    static final String CS166_HEADER = "perfil,variante,cuentas,regimen,semilla,semilla_sketch,k,theta,sketch_k,"
            + "sketch_bits,max_ratio,positivos,alertas,vp,precision,coincidencia_topk,cambios_orden,"
            + "pares_candidatos,pares_estimados,pares_respaldo,cobertura,mae,error_max,memoria_bits,"
            + "evaluaciones_hash,comparaciones_set,huella_entrada,huella_config,sha_codigo,estado";

    static int run(String[] args) throws IOException {
        String profile = Main.required(args, "--profile");
        String configPath = Main.arg(args, "--config", "experiments/configuration.json");
        Config cfg = Config.load(configPath);
        Seeds seeds = Seeds.load(Main.arg(args, "--seeds", "data/seeds.csv"));
        String output = Main.required(args, "--output");
        String sha = Main.arg(args, "--sha", "desconocido");
        String configHash = CsvIO.sha256File(configPath);
        PrintWriter out = CsvIO.writer(output);
        int rows;
        if (profile.equals("calibracion") || profile.equals("principal")) {
            out.println(MAIN_HEADER);
            rows = principal(profile, cfg, seeds, out, configHash, sha);
        } else if (profile.equals("cs166_calibracion") || profile.equals("cs166")) {
            out.println(CS166_HEADER);
            rows = cs166(profile, cfg, seeds, out, configHash, sha);
        } else if (profile.equals("externa_calibracion") || profile.equals("externa")) {
            out.println("particion," + MAIN_HEADER);
            String part = profile.equals("externa") ? "evaluacion" : "calibracion";
            rows = external(part, cfg, out, configHash, sha, Main.arg(args, "--data", "data/external"));
        } else {
            out.close();
            throw new IllegalArgumentException("perfil desconocido: " + profile);
        }
        out.close();
        System.out.println("Perfil " + profile + ": " + rows + " filas -> " + output);
        return 0;
    }

    // calibracion y principal
    static int principal(String profile, Config cfg, Seeds seeds, PrintWriter out, String configHash, String sha) {
        boolean calibration = profile.equals("calibracion");
        int[] sizes = cfg.getIntList("tamanos");
        String[] regimes = cfg.getList("regimenes");
        int[] thetas = calibration ? cfg.getIntList("theta_candidatos") : new int[] {cfg.getInt("theta")};
        IntList chosen = seeds.of(calibration ? "calibracion" : "evaluacion");
        int txPerAccount = cfg.getInt("tx_por_cuenta");
        int window = cfg.getInt("ventana_ticks");
        int batch = cfg.getInt("lote");
        int divisor = cfg.getInt("k_divisor");
        int written = 0;
        for (int size : sizes) {
            for (String regime : regimes) {
                for (int s = 0; s < chosen.size(); s++) {
                    long seed = seeds.seed[chosen.get(s)];
                    int k = size / divisor;
                    Generator.Dataset ds = Generator.generate(size, regime, seed, txPerAccount, window);
                    String inputHash = CsvIO.sha256(Generator.txCsv(ds.rows));
                    String common = size + "," + regime + "," + seed + "," + k + ",";
                    for (int theta : thetas) {
                        for (String variant : new String[] {"ACT", "SIM"}) {
                            String tail = "," + inputHash + "," + configHash + "," + sha;
                            try {
                                Run r = ingest(ds.accountIds, ds.rows, 0, window, batch);
                                String rule = variant.equals("ACT") ? "act" : "sim";
                                FraudEngine.Publication p = r.engine.publishAlerts(query(rule, k, theta));
                                Evaluator.Metrics m = Evaluator.evaluate(p.alerts, k, ds.labels, r.engine.accountIndex);
                                String simCols = "0,0,0,0,NA";
                                if (p.similarity != null) {
                                    FraudEngine.Query qa = query("sim", k, theta);
                                    qa.setKind = "avl";
                                    FraudEngine.Publication pa = r.engine.publishAlerts(qa);
                                    simCols = p.similarity.candidatePairs + "," + p.similarity.candidateSteps + ","
                                            + p.similarity.keyComparisons + "," + pa.similarity.keyComparisons + ","
                                            + (sameAlerts(p.alerts, pa.alerts) ? "si" : "no");
                                }
                                out.println(profile + "," + variant + "," + common + theta + "," + r.rows + ","
                                        + r.accepted + "," + r.resends + "," + r.rejected + "," + r.reverted + ","
                                        + m.positives + "," + m.alerts + "," + m.truePositives + "," + m.falsePositives
                                        + "," + CsvIO.fmt(m.precision, 4) + "," + CsvIO.fmt(m.recall, 4) + ","
                                        + r.ingestProbes + "," + r.ledgerCopies + "," + r.cutComparisons + ","
                                        + p.rankingComparisons + "," + simCols + "," + p.neighborhoodBits + ","
                                        + (r.verification.isEmpty() ? "OK" : "FALLO") + tail + ","
                                        + (r.verification.isEmpty() ? "OK" : "FALLO_INVARIANTE"));
                            } catch (RuntimeException e) {
                                StringBuilder na = new StringBuilder();
                                for (int c = 0; c < 22; c++) na.append(",NA");   // columnas 8 a 29
                                out.println(profile + "," + variant + "," + common + theta + na + tail
                                        + ",FALLO: " + e.getClass().getSimpleName());
                            }
                            written++;
                        }
                    }
                }
            }
        }
        return written;
    }

    // cs166_calibracion y cs166: Jaccard exacto vs Odd Sketch sobre las mismas entradas.
    static int cs166(String profile, Config cfg, Seeds seeds, PrintWriter out, String configHash, String sha) {
        boolean calibration = profile.equals("cs166_calibracion");
        IntList chosen = seeds.of(calibration ? "calibracion" : "evaluacion");
        String[] configs = cfg.getList("cs166_configuraciones");
        String[] sketchConfigs = calibration ? cfg.getList("sketch_candidatos")
                : new String[] {cfg.getInt("sketch_k") + ":" + cfg.getInt("sketch_bits")};
        double ratio = cfg.getDouble("sketch_max_ratio");
        int theta = cfg.getInt("theta");
        int txPerAccount = cfg.getInt("tx_por_cuenta");
        int window = cfg.getInt("ventana_ticks");
        int batch = cfg.getInt("lote");
        int divisor = cfg.getInt("k_divisor");
        int written = 0;
        for (String c : configs) {
            int size = Integer.parseInt(c.substring(0, c.indexOf(':')));
            String regime = c.substring(c.indexOf(':') + 1);
            int k = size / divisor;
            for (int s = 0; s < chosen.size(); s++) {
                long seed = seeds.seed[chosen.get(s)];
                long sketchSeed = seeds.sketchSeed[chosen.get(s)];
                Generator.Dataset ds = Generator.generate(size, regime, seed, txPerAccount, window);
                String inputHash = CsvIO.sha256(Generator.txCsv(ds.rows));
                Run r = ingest(ds.accountIds, ds.rows, 0, window, batch);
                FraudEngine.Publication exact = r.engine.publishAlerts(query("sim", k, theta));
                Evaluator.Metrics me = Evaluator.evaluate(exact.alerts, k, ds.labels, r.engine.accountIndex);
                String tail = "," + inputHash + "," + configHash + "," + sha + ","
                        + (r.verification.isEmpty() ? "OK" : "FALLO_INVARIANTE");
                for (String sc : sketchConfigs) {
                    int sk = Integer.parseInt(sc.substring(0, sc.indexOf(':')));
                    int bits = Integer.parseInt(sc.substring(sc.indexOf(':') + 1));
                    String head = "," + size + "," + regime + "," + seed + "," + sketchSeed + ","
                            + k + "," + theta + "," + sk + "," + bits + "," + CsvIO.fmt(ratio, 2) + ",";
                    out.println(profile + ",JACCARD_EXACTO" + head + me.positives + "," + me.alerts + ","
                            + me.truePositives + "," + CsvIO.fmt(me.precision, 4) + ",1.0000,0,"
                            + exact.similarity.candidatePairs + ",0,NA,NA,NA,NA," + exact.neighborhoodBits + ",0,"
                            + exact.similarity.keyComparisons + tail);
                    FraudEngine.Query q = query("sketch", k, theta);
                    q.sketch = new OddSketch(sk, bits, ratio, sketchSeed);
                    q.measureSketchError = true;
                    FraudEngine.Publication est = r.engine.publishAlerts(q);
                    Evaluator.Metrics ms = Evaluator.evaluate(est.alerts, k, ds.labels, r.engine.accountIndex);
                    NeighborhoodSimilarity.Result sim = est.similarity;
                    out.println(profile + ",ODD_SKETCH" + head + ms.positives + "," + ms.alerts + ","
                            + ms.truePositives + "," + CsvIO.fmt(ms.precision, 4) + ","
                            + CsvIO.fmt(overlap(exact.alerts, est.alerts), 4) + "," + orderChanges(exact.alerts, est.alerts)
                            + "," + sim.candidatePairs + "," + sim.estimatedPairs + "," + sim.fallbackPairs + ","
                            + CsvIO.fmt(sim.coverage(), 4) + "," + CsvIO.fmt(sim.meanAbsError(), 4) + ","
                            + CsvIO.fmt(sim.estimatedPairs == 0 ? Double.NaN : sim.maxAbsError, 4) + ","
                            + sim.sketchBits + "," + sim.hashEvaluations + "," + sim.keyComparisons + tail);
                    written += 2;
                }
            }
        }
        return written;
    }

    // Fracción de cuentas del top-k exacto que también aparecen con el sketch.
    static double overlap(AlertRanking.Alert[] a, AlertRanking.Alert[] b) {
        if (a.length == 0) return Double.NaN;
        int common = 0;
        for (AlertRanking.Alert x : a) {
            for (AlertRanking.Alert y : b) {
                if (x.account == y.account) common++;
            }
        }
        return (double) common / a.length;
    }

    // Posiciones del top-k con distinta cuenta (más la diferencia de largo).
    static int orderChanges(AlertRanking.Alert[] a, AlertRanking.Alert[] b) {
        int m = Math.min(a.length, b.length);
        int changes = Math.abs(a.length - b.length);
        for (int i = 0; i < m; i++) {
            if (a[i].account != b[i].account) changes++;
        }
        return changes;
    }

    // Carga externa IBM: una partición por corrida. Calibración con theta candidatos;
    // evaluación con theta congelado. k = cuentas / k_divisor, la misma regla de la campaña.
    static int external(String part, Config cfg, PrintWriter out, String configHash, String sha, String dataDir)
            throws IOException {
        int divisor = cfg.getInt("k_divisor");
        int batch = cfg.getInt("lote");
        int written = 0;
        String dir = dataDir + "/" + part;
        int[] accounts = Main.readAccounts(dir + "/accounts.csv");
        String[] lines = CsvIO.readLines(dir + "/tx.csv");
        if (lines.length == 0 || !lines[0].trim().equals(Main.TX_HEADER)) {
            throw new IllegalArgumentException(dir + "/tx.csv: cabecera inválida");
        }
        Transfer[] rows = new Transfer[lines.length - 1];
        int minTick = Integer.MAX_VALUE;
        int maxTick = Integer.MIN_VALUE;
        for (int i = 1; i < lines.length; i++) {
            rows[i - 1] = Main.parseTransfer(lines[i], i);
            if (rows[i - 1] == null) throw new IllegalArgumentException(dir + "/tx.csv fila " + i + " inválida");
            minTick = Math.min(minTick, rows[i - 1].tick);
            maxTick = Math.max(maxTick, rows[i - 1].tick);
        }
        String inputHash = CsvIO.sha256File(dir + "/tx.csv");
        int k = accounts.length / divisor;
        int[] thetas = part.equals("calibracion") ? cfg.getIntList("externa_theta_candidatos")
                : new int[] {cfg.getInt("externa_theta")};
        for (int theta : thetas) {
            for (String variant : new String[] {"ACT", "SIM"}) {
                Run r = ingest(accounts, rows, minTick, maxTick + 1, batch);
                int[] labels = Evaluator.loadLabels(dir + "/labels.csv", r.engine.accountIds, r.engine.accountIndex);
                FraudEngine.Publication p = r.engine.publishAlerts(query(variant.equals("ACT") ? "act" : "sim", k, theta));
                Evaluator.Metrics m = Evaluator.evaluate(p.alerts, k, labels, r.engine.accountIndex);
                String simCols = "0,0,0,0,NA";
                if (p.similarity != null) {
                    simCols = p.similarity.candidatePairs + "," + p.similarity.candidateSteps + ","
                            + p.similarity.keyComparisons + ",0,NA";
                }
                out.println(part + "," + (part.equals("calibracion") ? "externa_calibracion" : "externa") + "," + variant + "," + accounts.length + ",ibm_" + part + ",NA," + k + ","
                        + theta + "," + r.rows + "," + r.accepted + "," + r.resends + "," + r.rejected + ","
                        + r.reverted + "," + m.positives + "," + m.alerts + "," + m.truePositives + ","
                        + m.falsePositives + "," + CsvIO.fmt(m.precision, 4) + "," + CsvIO.fmt(m.recall, 4) + ","
                        + r.ingestProbes + "," + r.ledgerCopies + "," + r.cutComparisons + ","
                        + p.rankingComparisons + "," + simCols + "," + p.neighborhoodBits + ","
                        + (r.verification.isEmpty() ? "OK" : "FALLO") + "," + inputHash + "," + configHash
                        + "," + sha + "," + (r.verification.isEmpty() ? "OK" : "FALLO_INVARIANTE"));
                written++;
            }
        }
        return written;
    }
}
