/*
 * CC-232 G02 - Módulo C: evaluación separada de etiquetas.
 *
 * Las etiquetas llegan por un canal distinto (labels.csv) y SOLO las lee este
 * evaluador, después de publicar las alertas: el motor nunca las recibe (sin fuga).
 * Contrato: mismo universo (catálogo de cuentas), mismo k y misma verdad para las
 * variantes comparadas. Cuentas del catálogo sin fila en labels.csv valen 0.
 *  precision = VP / alertas publicadas (NA si no hay alertas)
 *  recall    = VP / positivos del universo (NA si no hay positivos)
 *  FP        = alertas publicadas - VP
 */
public class Evaluator {
    static class Metrics {
        int k;
        int alerts;
        int positives;
        int truePositives;
        int falsePositives;
        double precision = Double.NaN;
        double recall = Double.NaN;

        static String header() {
            return "k,alertas,positivos,verdaderos_positivos,falsos_positivos,precision,recall";
        }

        String toCsv() {
            return k + "," + alerts + "," + positives + "," + truePositives + "," + falsePositives + ","
                    + CsvIO.fmt(precision, 4) + "," + CsvIO.fmt(recall, 4);
        }
    }

    // Lee labels.csv (cuenta,etiqueta). Archivo inválido -> IllegalArgumentException.
    static int[] loadLabels(String path, int[] accountIds, ChainedHashMap accountIndex) throws java.io.IOException {
        String[] lines = CsvIO.readLines(path);
        if (lines.length == 0 || !lines[0].trim().equals("cuenta,etiqueta")) {
            throw new IllegalArgumentException("labels.csv debe empezar con la cabecera cuenta,etiqueta");
        }
        int[] labels = new int[accountIds.length];
        boolean[] seen = new boolean[accountIds.length];
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] f = line.split(",", -1);
            if (f.length != 2) throw new IllegalArgumentException("labels.csv fila " + i + ": se esperan 2 campos");
            int account = Integer.parseInt(f[0].trim());
            int label = Integer.parseInt(f[1].trim());
            if (label != 0 && label != 1) throw new IllegalArgumentException("labels.csv fila " + i + ": etiqueta no es 0/1");
            Integer index = accountIndex.get(account);
            if (index == null) throw new IllegalArgumentException("labels.csv fila " + i + ": cuenta desconocida " + account);
            if (seen[index]) throw new IllegalArgumentException("labels.csv fila " + i + ": cuenta repetida " + account);
            seen[index] = true;
            labels[index] = label;
        }
        return labels;
    }

    static Metrics evaluate(AlertRanking.Alert[] alerts, int k, int[] labels, ChainedHashMap accountIndex) {
        Metrics m = new Metrics();
        m.k = k;
        m.alerts = alerts.length;
        for (int label : labels) m.positives += label;
        for (AlertRanking.Alert a : alerts) {
            if (labels[accountIndex.get(a.account)] == 1) m.truePositives++;
        }
        m.falsePositives = m.alerts - m.truePositives;
        if (m.alerts > 0) m.precision = (double) m.truePositives / m.alerts;
        if (m.positives > 0) m.recall = (double) m.truePositives / m.positives;
        return m;
    }
}
