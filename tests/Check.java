/*
 * CC-232 G02 - Aserciones mínimas para las pruebas (sin bibliotecas externas).
 * Cada prueba anuncia qué defecto detectaría; cada aserción es falsable e imprime ok/FALLA.
 */
public class Check {
    static int passed;
    static int failed;

    static void begin(String name, String defect) {
        System.out.println();
        System.out.println("== " + name);
        System.out.println("   defecto que detecta: " + defect);
    }

    static void isTrue(boolean condition, String what) {
        if (condition) {
            passed++;
            System.out.println("   ok     " + what);
        } else {
            failed++;
            System.out.println("   FALLA  " + what);
        }
    }

    static void equal(long expected, long actual, String what) {
        isTrue(expected == actual, what + " (esperado " + expected + ", obtenido " + actual + ")");
    }

    static void equal(String expected, String actual, String what) {
        isTrue(expected.equals(actual), what + " (esperado " + expected + ", obtenido " + actual + ")");
    }

    static void info(String text) {
        System.out.println("   info   " + text);
    }

    static IntList list(int... values) {
        IntList out = new IntList();
        for (int v : values) out.add(v);
        return out;
    }

    static String ids(Transfer[] rows) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) s.append(", ");
            s.append(rows[i].id);
        }
        return s.append("]").toString();
    }

    static String arr(int[] values) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) s.append(", ");
            s.append(values[i]);
        }
        return s.append("]").toString();
    }

    static String alerts(AlertRanking.Alert[] alerts) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < alerts.length; i++) {
            if (i > 0) s.append(",");
            s.append(alerts[i].account);
        }
        return s.toString();
    }

    // Igualdad completa de dos publicaciones: cuenta, puntaje y motivos.
    static boolean sameAlerts(AlertRanking.Alert[] a, AlertRanking.Alert[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (a[i].account != b[i].account || a[i].score != b[i].score || !a[i].reasons.equals(b[i].reasons)) {
                return false;
            }
        }
        return true;
    }
}
