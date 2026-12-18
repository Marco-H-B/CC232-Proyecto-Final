/*
 * CC-232 G02 - Ejecutor de pruebas.
 *   java -cp out Tests               todas las pruebas
 *   java -cp out Tests --case S07    una sola (S01..S13, CS166A, CS166B, CS166C, BORDES)
 * Código de salida: 0 si todas las aserciones pasan, 1 si alguna falla, 2 si el caso no existe.
 * Responsables: A (S01, S02, S04, S08, S09, CS166A), B (S03, S06, S11, S12, CS166B),
 *               C (S05, S07, S10, S13, CS166C, BORDES).
 */
public class Tests {
    static final String[] CASES = {"S01", "S02", "S03", "S04", "S05", "S06", "S07", "S08", "S09", "S10", "S11",
        "S12", "S13", "CS166A", "CS166B", "CS166C", "BORDES"};

    public static void main(String[] args) {
        String only = (args.length >= 2 && args[0].equals("--case")) ? args[1].toUpperCase() : null;
        int ran = 0;
        for (String c : CASES) {
            if (only == null || only.equals(c)) {
                runCase(c);
                ran++;
            }
        }
        if (ran == 0) {
            System.err.println("caso desconocido: " + only);
            System.exit(2);
        }
        System.out.println();
        System.out.println("Resultado: " + Check.passed + " aserciones correctas, " + Check.failed + " fallidas.");
        System.exit(Check.failed == 0 ? 0 : 1);
    }

    static void runCase(String c) {
        try {
            if (c.equals("S01")) TestsA.s01();
            else if (c.equals("S02")) TestsA.s02();
            else if (c.equals("S03")) TestsB.s03();
            else if (c.equals("S04")) TestsA.s04();
            else if (c.equals("S05")) TestsC.s05();
            else if (c.equals("S06")) TestsB.s06();
            else if (c.equals("S07")) TestsC.s07();
            else if (c.equals("S08")) TestsA.s08();
            else if (c.equals("S09")) TestsA.s09();
            else if (c.equals("S10")) TestsC.s10();
            else if (c.equals("S11")) TestsB.s11();
            else if (c.equals("S12")) TestsB.s12();
            else if (c.equals("S13")) TestsC.s13();
            else if (c.equals("CS166A")) TestsA.cs166();
            else if (c.equals("CS166B")) TestsB.cs166();
            else if (c.equals("CS166C")) TestsC.cs166();
            else if (c.equals("BORDES")) TestsC.edges();
        } catch (RuntimeException e) {
            Check.isTrue(false, c + ": excepción inesperada " + e);
        }
    }
}
