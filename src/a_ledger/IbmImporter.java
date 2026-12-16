/*
 * CC-232 G02 - Módulo A: importador de la carga externa IBM AML (HI-Small_Trans.csv).
 *
 * Adaptación fijada en el enunciado G02 (sección "Integridad de datos"):
 *  - calibración: filas con Timestamp en [2022/09/02 12:00, 12:01);
 *    evaluación: filas con Timestamp en [2022/09/09 12:00, 12:01).
 *  - se retienen filas con "US Dollar" en Receiving Currency y en Payment Currency.
 *  - cuenta = (banco, cuenta). Las dos columnas "Account" se concilian por posición:
 *    columnas 2-3 = (From Bank, Account) origen; columnas 4-5 = (To Bank, Account) destino.
 *  - id de transferencia = número de fila de datos del archivo original (la primera es 1).
 *  - monto = Amount Paid en céntimos con aritmética decimal exacta (sin double).
 *  - evaluación excluye toda fila con alguna cuenta que aparezca en calibración.
 *  - etiqueta de cuenta = 1 si participa en alguna fila con Is Laundering = 1 de su partición.
 *  - tick = minutos desde 2022/09/01 00:00.
 * Las cuentas (banco:cuenta) se traducen a enteros 1..N en orden de primera aparición
 * con una tabla lineal (a lo sumo unos cientos de cuentas por minuto).
 *
 * Salida por partición: accounts.csv, tx.csv, labels.csv, account_map.csv;
 * y un resumen_importacion.txt con los conteos.
 */
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

public class IbmImporter {
    static final String CALIBRATION = "2022/09/02 12:00";
    static final String EVALUATION = "2022/09/09 12:00";
    static final String HEADER =
            "Timestamp,From Bank,Account,To Bank,Account,Amount Received,Receiving Currency,"
            + "Amount Paid,Payment Currency,Payment Format,Is Laundering";

    // Tabla lineal texto -> entero (id = posición + 1).
    static class StringTable {
        private String[] keys = new String[16];
        private int n;

        int idOf(String key) {
            for (int i = 0; i < n; i++) {
                if (keys[i].equals(key)) return i + 1;
            }
            if (n == keys.length) {
                String[] bigger = new String[2 * n];
                for (int i = 0; i < n; i++) bigger[i] = keys[i];
                keys = bigger;
            }
            keys[n++] = key;
            return n;
        }

        String keyOf(int id) {
            return keys[id - 1];
        }
    }

    // Filas aceptadas de una partición.
    static class Part {
        final String name;
        final String prefix;
        Transfer[] rows = new Transfer[16];
        int[] laundering = new int[16];
        int n;
        int read;          // filas del minuto (cualquier moneda)
        int notUsd;        // descartadas por moneda
        int badAmount;     // importe no representable en céntimos
        int excluded;      // (evaluación) filas con alguna cuenta de calibración

        Part(String name, String prefix) {
            this.name = name;
            this.prefix = prefix;
        }

        void add(Transfer t, int label) {
            if (n == rows.length) {
                Transfer[] r = new Transfer[2 * n];
                int[] l = new int[2 * n];
                for (int i = 0; i < n; i++) {
                    r[i] = rows[i];
                    l[i] = laundering[i];
                }
                rows = r;
                laundering = l;
            }
            rows[n] = t;
            laundering[n] = label;
            n++;
        }
    }

    // "7687.95" -> 768795. Devuelve -1 si no es un decimal no negativo representable en céntimos.
    static long parseCents(String text) {
        int dot = text.indexOf('.');
        String whole = dot < 0 ? text : text.substring(0, dot);
        String frac = dot < 0 ? "" : text.substring(dot + 1);
        if (whole.isEmpty() || whole.length() > 15) return -1;
        for (int i = 0; i < whole.length(); i++) {
            if (whole.charAt(i) < '0' || whole.charAt(i) > '9') return -1;
        }
        for (int i = 0; i < frac.length(); i++) {
            char c = frac.charAt(i);
            if (c < '0' || c > '9') return -1;
            if (i >= 2 && c != '0') return -1;   // fracciones de céntimo: no exacto
        }
        long cents = Long.parseLong(whole) * 100;
        if (frac.length() >= 1) cents += (frac.charAt(0) - '0') * 10;
        if (frac.length() >= 2) cents += frac.charAt(1) - '0';
        return cents;
    }

    // "2022/09/02 12:00" -> minutos desde 2022/09/01 00:00 (solo septiembre de 2022).
    static int minuteTick(String timestamp) {
        int day = Integer.parseInt(timestamp.substring(8, 10));
        int hour = Integer.parseInt(timestamp.substring(11, 13));
        int minute = Integer.parseInt(timestamp.substring(14, 16));
        return (day - 1) * 1440 + hour * 60 + minute;
    }

    static void run(String rawPath, String outDir) throws IOException {
        Part cal = new Part("calibracion", CALIBRATION);
        Part eva = new Part("evaluacion", EVALUATION);
        StringTable table = new StringTable();
        int dataRows = 0;
        int malformed = 0;
        BufferedReader in = new BufferedReader(new FileReader(rawPath, StandardCharsets.UTF_8));
        try {
            String header = in.readLine();
            if (header == null || !header.equals(HEADER)) {
                throw new IllegalArgumentException("cabecera inesperada en " + rawPath);
            }
            String line;
            while ((line = in.readLine()) != null) {
                dataRows++;
                Part part = null;
                if (line.startsWith(CALIBRATION + ",")) part = cal;
                else if (line.startsWith(EVALUATION + ",")) part = eva;
                if (part == null) continue;
                String[] f = line.split(",", -1);
                if (f.length != 11) {
                    malformed++;
                    continue;
                }
                part.read++;
                if (!f[6].equals("US Dollar") || !f[8].equals("US Dollar")) {
                    part.notUsd++;
                    continue;
                }
                long cents = parseCents(f[7]);
                if (cents < 0) {
                    part.badAmount++;
                    continue;
                }
                int source = table.idOf(f[1] + ":" + f[2]);
                int destination = table.idOf(f[3] + ":" + f[4]);
                Transfer t = new Transfer(dataRows, minuteTick(f[0]), source, destination, cents, dataRows);
                part.add(t, f[10].equals("1") ? 1 : 0);
            }
        } finally {
            in.close();
        }

        // Cuentas de calibración (marcadas por id).
        boolean[] inCalibration = new boolean[2];
        for (int i = 0; i < cal.n; i++) {
            inCalibration = mark(inCalibration, cal.rows[i].source);
            inCalibration = mark(inCalibration, cal.rows[i].destination);
        }
        // Evaluación sin cuentas de calibración.
        Part evaClean = new Part(eva.name, eva.prefix);
        evaClean.read = eva.read;
        evaClean.notUsd = eva.notUsd;
        evaClean.badAmount = eva.badAmount;
        for (int i = 0; i < eva.n; i++) {
            Transfer t = eva.rows[i];
            if (isMarked(inCalibration, t.source) || isMarked(inCalibration, t.destination)) {
                evaClean.excluded++;
            } else {
                evaClean.add(t, eva.laundering[i]);
            }
        }

        writePart(cal, table, outDir + "/calibracion");
        writePart(evaClean, table, outDir + "/evaluacion");

        PrintWriter summary = CsvIO.writer(outDir + "/resumen_importacion.txt");
        summary.println("archivo_origen=HI-Small_Trans.csv");
        summary.println("filas_de_datos_leidas=" + dataRows);
        summary.println("filas_mal_formadas_en_los_minutos=" + malformed);
        for (Part p : new Part[] {cal, evaClean}) {
            summary.println(p.name + ".minuto=[" + p.prefix + ", +1 min)");
            summary.println(p.name + ".filas_del_minuto=" + p.read);
            summary.println(p.name + ".descartadas_por_moneda=" + p.notUsd);
            summary.println(p.name + ".importe_no_representable=" + p.badAmount);
            summary.println(p.name + ".excluidas_por_cuenta_de_calibracion=" + p.excluded);
            summary.println(p.name + ".filas_retenidas=" + p.n);
        }
        summary.close();
    }

    private static boolean[] mark(boolean[] flags, int id) {
        if (id >= flags.length) {
            boolean[] bigger = new boolean[Math.max(2 * flags.length, id + 1)];
            for (int i = 0; i < flags.length; i++) bigger[i] = flags[i];
            flags = bigger;
        }
        flags[id] = true;
        return flags;
    }

    private static boolean isMarked(boolean[] flags, int id) {
        return id < flags.length && flags[id];
    }

    private static void writePart(Part p, StringTable table, String dir) throws IOException {
        // Cuentas de la partición en orden de primera aparición.
        IntList accounts = new IntList();
        IntList labels = new IntList();
        for (int i = 0; i < p.n; i++) {
            Transfer t = p.rows[i];
            for (int id : new int[] {t.source, t.destination}) {
                int k = accounts.indexOf(id);
                if (k < 0) {
                    accounts.add(id);
                    labels.add(0);
                    k = accounts.size() - 1;
                }
                if (p.laundering[i] == 1) labels.set(k, 1);
            }
        }
        PrintWriter acc = CsvIO.writer(dir + "/accounts.csv");
        acc.println("cuenta");
        PrintWriter map = CsvIO.writer(dir + "/account_map.csv");
        map.println("cuenta,banco,cuenta_externa");
        PrintWriter lab = CsvIO.writer(dir + "/labels.csv");
        lab.println("cuenta,etiqueta");
        for (int i = 0; i < accounts.size(); i++) {
            int id = accounts.get(i);
            String key = table.keyOf(id);
            int colon = key.indexOf(':');
            acc.println(id);
            map.println(id + "," + key.substring(0, colon) + "," + key.substring(colon + 1));
            lab.println(id + "," + labels.get(i));
        }
        acc.close();
        map.close();
        lab.close();
        PrintWriter tx = CsvIO.writer(dir + "/tx.csv");
        tx.println("id,tick,origen,destino,monto_centimos");
        for (int i = 0; i < p.n; i++) tx.println(p.rows[i].toCsv());
        tx.close();
    }
}
