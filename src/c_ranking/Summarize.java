/*
 * CC-232 G02 - Módulo C: regenera las tablas de resumen desde los CSV crudos.
 *   java -cp out Main summarize --input-dir results/raw --output-dir results/summary
 * Medias sobre semillas; los valores NA (denominador cero) no entran en la media.
 */
import java.io.IOException;
import java.io.PrintWriter;

public class Summarize {
    static class Table {
        String[] header;
        String[][] rows;

        static Table load(String path) throws IOException {
            String[] lines = CsvIO.readLines(path);
            Table t = new Table();
            t.header = lines[0].split(",", -1);
            int n = 0;
            for (int i = 1; i < lines.length; i++) if (!lines[i].trim().isEmpty()) n++;
            t.rows = new String[n][];
            int k = 0;
            for (int i = 1; i < lines.length; i++) {
                if (!lines[i].trim().isEmpty()) t.rows[k++] = lines[i].split(",", -1);
            }
            return t;
        }

        int col(String name) {
            for (int i = 0; i < header.length; i++) if (header[i].equals(name)) return i;
            throw new IllegalArgumentException("columna inexistente: " + name);
        }

        String get(int r, String name) {
            return rows[r][col(name)];
        }

        double num(int r, String name) {
            String v = get(r, name);
            try {
                return Double.parseDouble(v);
            } catch (NumberFormatException e) {
                return Double.NaN;
            }
        }
    }

    // Acumulador de media, mínimo y máximo (ignora NaN).
    static class Stat {
        double sum;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int n;

        void add(double x) {
            if (Double.isNaN(x)) return;
            sum += x;
            n++;
            min = Math.min(min, x);
            max = Math.max(max, x);
        }

        double mean() {
            return n == 0 ? Double.NaN : sum / n;
        }

        String show(int digits) {
            if (n == 0) return "NA";
            return CsvIO.fmt(mean(), digits) + " [" + CsvIO.fmt(min, digits) + ", " + CsvIO.fmt(max, digits) + "]";
        }
    }

    static int run(String[] args) throws IOException {
        String in = Main.arg(args, "--input-dir", "results/raw");
        String out = Main.arg(args, "--output-dir", "results/summary");
        int done = 0;
        if (CsvIO.exists(in + "/calibracion.csv")) {
            calibration(Table.load(in + "/calibracion.csv"), out + "/calibracion.md");
            done++;
        }
        if (CsvIO.exists(in + "/principal.csv")) {
            principal(Table.load(in + "/principal.csv"), out + "/principal.md");
            done++;
        }
        if (CsvIO.exists(in + "/cs166_calibracion.csv")) {
            cs166(Table.load(in + "/cs166_calibracion.csv"), out + "/cs166_calibracion.md", "cs166_calibracion");
            done++;
        }
        if (CsvIO.exists(in + "/cs166.csv")) {
            cs166(Table.load(in + "/cs166.csv"), out + "/cs166.md", "cs166");
            done++;
        }
        if (CsvIO.exists(in + "/externa_calibracion.csv")) {
            external(Table.load(in + "/externa_calibracion.csv"), out + "/externa_calibracion.md", "externa_calibracion");
            done++;
        }
        if (CsvIO.exists(in + "/externa.csv")) {
            external(Table.load(in + "/externa.csv"), out + "/externa.md", "externa");
            done++;
        }
        System.out.println("Resúmenes generados: " + done + " -> " + out);
        return 0;
    }

    // Claves distintas en orden de aparición (linealmente: pocas combinaciones).
    static String[] distinct(Table t, String[] cols) {
        String[] keys = new String[t.rows.length];
        int n = 0;
        for (int r = 0; r < t.rows.length; r++) {
            String key = key(t, r, cols);
            boolean found = false;
            for (int i = 0; i < n; i++) if (keys[i].equals(key)) found = true;
            if (!found) keys[n++] = key;
        }
        String[] out = new String[n];
        for (int i = 0; i < n; i++) out[i] = keys[i];
        return out;
    }

    static String key(Table t, int r, String[] cols) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) s.append('|');
            s.append(t.get(r, cols[i]));
        }
        return s.toString();
    }

    static Stat stat(Table t, String[] cols, String key, String variantCol, String variant, String metric) {
        Stat s = new Stat();
        for (int r = 0; r < t.rows.length; r++) {
            if (!key(t, r, cols).equals(key)) continue;
            if (variantCol != null && !t.get(r, variantCol).equals(variant)) continue;
            s.add(t.num(r, metric));
        }
        return s;
    }

    static String cell(String key, int i) {
        return key.split("\\|", -1)[i];
    }

    // ------------------------------------------------------------ principal
    static void principal(Table t, String path) throws IOException {
        String[] cols = {"cuentas", "regimen"};
        String[] groups = distinct(t, cols);
        PrintWriter w = CsvIO.writer(path);
        w.println("# Comparación principal: ACT frente a ACT + Jaccard exacto (SIM)");
        w.println();
        w.println("Generado con `bash benchmark.sh --profile principal` y `java -cp out Main summarize` desde "
                + "`results/raw/principal.csv`. Media sobre las semillas de evaluación, con [mínimo, máximo].");
        w.println("Δ = precisión SIM − precisión ACT emparejada por semilla.");
        w.println();
        w.println("| Cuentas | Régimen | k | Precisión ACT | Precisión SIM | Δ media | SIM>ACT / = / < | Recall ACT | Recall SIM | FP ACT | FP SIM |");
        w.println("|---|---|---|---|---|---|---|---|---|---|---|");
        for (String g : groups) {
            Stat diff = new Stat();
            int better = 0;
            int equal = 0;
            int worse = 0;
            for (int r = 0; r < t.rows.length; r++) {
                if (!key(t, r, cols).equals(g) || !t.get(r, "variante").equals("SIM")) continue;
                for (int q = 0; q < t.rows.length; q++) {
                    if (key(t, q, cols).equals(g) && t.get(q, "variante").equals("ACT")
                            && t.get(q, "semilla").equals(t.get(r, "semilla"))
                            && t.get(q, "theta").equals(t.get(r, "theta"))) {
                        double d = t.num(r, "precision") - t.num(q, "precision");
                        diff.add(d);
                        if (!Double.isNaN(d)) {
                            if (d > 1e-9) better++;
                            else if (d < -1e-9) worse++;
                            else equal++;
                        }
                    }
                }
            }
            String k = "";
            for (int r = 0; r < t.rows.length; r++) if (key(t, r, cols).equals(g)) k = t.get(r, "k");
            w.println("| " + cell(g, 0) + " | " + cell(g, 1) + " | " + k
                    + " | " + stat(t, cols, g, "variante", "ACT", "precision").show(3)
                    + " | " + stat(t, cols, g, "variante", "SIM", "precision").show(3)
                    + " | " + CsvIO.fmt(diff.mean(), 3)
                    + " | " + better + " / " + equal + " / " + worse
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ACT", "recall").mean(), 3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "SIM", "recall").mean(), 3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ACT", "fp").mean(), 1)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "SIM", "fp").mean(), 1) + " |");
        }
        w.println();
        w.println("## Costo en conteos de operaciones (medias)");
        w.println();
        w.println("| Cuentas | Régimen | Sondeos hash (ingesta) | Copias ledger | Comparaciones heap | Pares candidatos | Pasos candidatos | Comparaciones Set hash | Comparaciones Set AVL | AVL / hash | Alertas iguales hash/AVL |");
        w.println("|---|---|---|---|---|---|---|---|---|---|---|");
        for (String g : groups) {
            double hash = stat(t, cols, g, "variante", "SIM", "comparaciones_set_hash").mean();
            double avl = stat(t, cols, g, "variante", "SIM", "comparaciones_set_avl").mean();
            int same = 0;
            int total = 0;
            for (int r = 0; r < t.rows.length; r++) {
                if (key(t, r, cols).equals(g) && t.get(r, "variante").equals("SIM")) {
                    total++;
                    if (t.get(r, "alertas_iguales_avl").equals("si")) same++;
                }
            }
            w.println("| " + cell(g, 0) + " | " + cell(g, 1)
                    + " | " + CsvIO.fmt(stat(t, cols, g, null, null, "sondeos_hash_ingesta").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, null, null, "copias_ledger").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, null, null, "comparaciones_heap").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "SIM", "pares_candidatos").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "SIM", "pasos_candidatos").mean(), 0)
                    + " | " + CsvIO.fmt(hash, 0) + " | " + CsvIO.fmt(avl, 0)
                    + " | " + CsvIO.fmt(hash == 0 ? Double.NaN : avl / hash, 2)
                    + " | " + same + "/" + total + " |");
        }
        w.println();
        int failures = 0;
        for (int r = 0; r < t.rows.length; r++) if (!t.get(r, "estado").equals("OK")) failures++;
        w.println("Filas: " + t.rows.length + ". Filas con estado distinto de OK: " + failures + ".");
        w.close();
    }

    // ------------------------------------------------------------ calibración de theta
    static void calibration(Table t, String path) throws IOException {
        String[] cols = {"variante", "theta"};
        String[] groups = distinct(t, cols);
        PrintWriter w = CsvIO.writer(path);
        w.println("# Calibración de theta (semillas de calibración)");
        w.println();
        w.println("Media de precisión@k sobre todos los tamaños y regímenes. Criterio declarado: el theta con mayor "
                + "precisión media de la regla base ACT; en empate se conserva el valor a priori (2).");
        w.println();
        w.println("| Variante | Theta | Precisión media | Recall medio | Filas |");
        w.println("|---|---|---|---|---|");
        String bestTheta = "2";
        double best = -1;
        for (String g : groups) {
            Stat p = stat(t, cols, g, null, null, "precision");
            Stat rc = stat(t, cols, g, null, null, "recall");
            w.println("| " + cell(g, 0) + " | " + cell(g, 1) + " | " + p.show(3) + " | "
                    + CsvIO.fmt(rc.mean(), 3) + " | " + p.n + " |");
            if (cell(g, 0).equals("ACT")) {
                double m = p.mean();
                if (m > best + 1e-12 || (Math.abs(m - best) < 1e-12 && cell(g, 1).equals("2"))) {
                    best = m;
                    bestTheta = cell(g, 1);
                }
            }
        }
        w.println();
        w.println("Theta recomendado por el criterio: **" + bestTheta + "**.");
        w.close();
    }

    // ------------------------------------------------------------ CS166
    static void cs166(Table t, String path, String profile) throws IOException {
        String[] cols = {"cuentas", "regimen", "sketch_k", "sketch_bits"};
        String[] groups = distinct(t, cols);
        PrintWriter w = CsvIO.writer(path);
        w.println("# Extensión CS166: Jaccard exacto frente a Odd Sketch con respaldo (" + profile + ")");
        w.println();
        w.println("Generado desde `results/raw/" + profile + ".csv`. Media sobre semillas emparejadas "
                + "(misma entrada; la semilla del sketch varía). Memoria: bits de la representación de vecindarios.");
        w.println();
        w.println("| Cuentas | Régimen | k sketch | bits | Precisión exacto | Precisión sketch | Δ | Coincidencia top-k | Cambios de orden | Cobertura | MAE | Error máx | Memoria exacto | Memoria sketch | sketch/exacto |");
        w.println("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|");
        for (String g : groups) {
            double pe = stat(t, cols, g, "variante", "JACCARD_EXACTO", "precision").mean();
            double ps = stat(t, cols, g, "variante", "ODD_SKETCH", "precision").mean();
            double me = stat(t, cols, g, "variante", "JACCARD_EXACTO", "memoria_bits").mean();
            double ms = stat(t, cols, g, "variante", "ODD_SKETCH", "memoria_bits").mean();
            w.println("| " + cell(g, 0) + " | " + cell(g, 1) + " | " + cell(g, 2) + " | " + cell(g, 3)
                    + " | " + CsvIO.fmt(pe, 3) + " | " + CsvIO.fmt(ps, 3) + " | " + CsvIO.fmt(ps - pe, 3)
                    + " | " + stat(t, cols, g, "variante", "ODD_SKETCH", "coincidencia_topk").show(3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "cambios_orden").mean(), 1)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "cobertura").mean(), 3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "mae").mean(), 3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "error_max").max, 3)
                    + " | " + CsvIO.fmt(me, 0) + " | " + CsvIO.fmt(ms, 0)
                    + " | " + CsvIO.fmt(me == 0 ? Double.NaN : ms / me, 2) + " |");
        }
        w.println();
        w.println("## Costo (medias)");
        w.println();
        w.println("| Cuentas | Régimen | k sketch | bits | Pares candidatos | Estimados | Respaldo exacto | Comparaciones Set exacto | Comparaciones Set con sketch | Evaluaciones de hash del sketch |");
        w.println("|---|---|---|---|---|---|---|---|---|---|");
        for (String g : groups) {
            w.println("| " + cell(g, 0) + " | " + cell(g, 1) + " | " + cell(g, 2) + " | " + cell(g, 3)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "pares_candidatos").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "pares_estimados").mean(), 1)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "pares_respaldo").mean(), 1)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "JACCARD_EXACTO", "comparaciones_set").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "comparaciones_set").mean(), 0)
                    + " | " + CsvIO.fmt(stat(t, cols, g, "variante", "ODD_SKETCH", "evaluaciones_hash").mean(), 0) + " |");
        }
        if (profile.equals("cs166_calibracion")) {
            String[] scols = {"sketch_k", "sketch_bits"};
            String[] sgroups = distinct(t, scols);
            w.println();
            w.println("## Elección de (k, bits)");
            w.println();
            w.println("Criterio declarado: la configuración con menos bits cuyo MAE medio sea <= 0.10; si ninguna "
                    + "lo cumple, la de menor MAE.");
            w.println();
            w.println("| k sketch | bits | MAE medio | Cobertura media | Δ precisión media |");
            w.println("|---|---|---|---|---|");
            String chosen = "";
            int chosenBits = Integer.MAX_VALUE;
            String fallback = "";
            double fallbackMae = Double.POSITIVE_INFINITY;
            for (String g : sgroups) {
                double mae = stat(t, scols, g, "variante", "ODD_SKETCH", "mae").mean();
                double cov = stat(t, scols, g, "variante", "ODD_SKETCH", "cobertura").mean();
                double d = stat(t, scols, g, "variante", "ODD_SKETCH", "precision").mean()
                        - stat(t, scols, g, "variante", "JACCARD_EXACTO", "precision").mean();
                w.println("| " + cell(g, 0) + " | " + cell(g, 1) + " | " + CsvIO.fmt(mae, 3) + " | "
                        + CsvIO.fmt(cov, 3) + " | " + CsvIO.fmt(d, 3) + " |");
                int bits = Integer.parseInt(cell(g, 1));
                if (!Double.isNaN(mae) && mae <= 0.10 && bits < chosenBits) {
                    chosen = g;
                    chosenBits = bits;
                }
                if (!Double.isNaN(mae) && mae < fallbackMae) {
                    fallbackMae = mae;
                    fallback = g;
                }
            }
            String pick = chosen.isEmpty() ? fallback : chosen;
            w.println();
            w.println("Configuración elegida por el criterio: **k = " + cell(pick, 0) + ", bits = " + cell(pick, 1) + "**.");
        }
        w.close();
    }

    // ------------------------------------------------------------ carga externa
    static void external(Table t, String path, String profile) throws IOException {
        PrintWriter w = CsvIO.writer(path);
        boolean calibration = profile.equals("externa_calibracion");
        w.println("# Carga externa IBM AML: partición de " + (calibration ? "calibración (2022/09/02 12:00)"
                : "evaluación (2022/09/09 12:00)"));
        w.println();
        w.println("Generado desde `results/raw/" + profile + ".csv`. Benchmark simulado por terceros; solo dos cuentas "
                + "positivas por partición: la precisión y el recall comprueban el flujo y no generalizan.");
        w.println();
        w.println("| Variante | Theta | k | Cuentas | Filas | Aceptadas | Rechazadas | Positivos | Alertas | VP | FP | Precisión | Recall | Pares candidatos | Verificación |");
        w.println("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|");
        String bestTheta = "2";
        double best = -1;
        for (int r = 0; r < t.rows.length; r++) {
            w.println("| " + t.get(r, "variante") + " | " + t.get(r, "theta") + " | " + t.get(r, "k") + " | "
                    + t.get(r, "cuentas") + " | " + t.get(r, "filas") + " | " + t.get(r, "aceptadas") + " | "
                    + t.get(r, "rechazadas") + " | " + t.get(r, "positivos") + " | " + t.get(r, "alertas") + " | "
                    + t.get(r, "vp") + " | " + t.get(r, "fp") + " | " + t.get(r, "precision") + " | "
                    + t.get(r, "recall") + " | " + t.get(r, "pares_candidatos") + " | " + t.get(r, "verificacion") + " |");
            if (calibration && t.get(r, "variante").equals("ACT") && !t.get(r, "precision").equals("NA")) {
                double m = Double.parseDouble(t.get(r, "precision"));
                if (m > best + 1e-12 || (Math.abs(m - best) < 1e-12 && t.get(r, "theta").equals("2"))) {
                    best = m;
                    bestTheta = t.get(r, "theta");
                }
            }
        }
        if (calibration) {
            w.println();
            w.println("Criterio declarado (el mismo de la campaña): el theta con mayor precisión de ACT; en empate, 2.");
            w.println("Theta recomendado para la evaluación externa: **" + bestTheta + "**.");
        }
        w.close();
    }
}
