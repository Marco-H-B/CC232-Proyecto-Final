/*
 * CC-232 G02 - Módulo A: generador de datos sintéticos de control (reglas fijas y semilla).
 * Estas entradas son controles de correctitud y escala, NO evidencia externa del dominio.
 * java.util.Random se usa solo como fuente de números aleatorios (permitido, sección 2).
 *
 * Reglas congeladas (experiments/protocol.md):
 *  - V cuentas con ids 1001..1000+V. Los roles (fraude, comercio, normal) se asignan
 *    con una permutación aleatoria: el id no revela la etiqueta.
 *  - Grupos de fraude: g = max(1, V/64); cada grupo = anillo de 4 cuentas + 2 mulas
 *    (6 cuentas con etiqueta 1).
 *  - Anillo F0->F1->F2->F3->F0 con dos transferencias por arco (todos los regímenes).
 *  - normal: M0 recibe 2 transferencias de F0 y M1 recibe 2 de F2 (sin contrapartes compartidas).
 *  - estructurado y adversarial: cada Fi envía 1 transferencia a cada mula y cada mula
 *    devuelve 1 a F0 (contrapartes compartidas y retorno al anillo).
 *  - Fondo legítimo hasta completar txPerAccount * V transferencias: origen uniforme
 *    entre cuentas no fraudulentas y destino uniforme entre las demás cuentas.
 *    En adversarial hay max(1, V/32) comercios y el 70 % del fondo va a un comercio.
 *  - Se barajan las transferencias y se asigna id = i + 1 y tick = i * window / total
 *    (ticks no decrecientes dentro de [0, window)).
 *  - adversarial: además ~10 % de reenvíos exactos al final y ~1 % de filas inválidas
 *    (monto negativo o cuenta desconocida 999999).
 */
import java.util.Random;

public class Generator {
    static final int RING = 4;
    static final int MULES = 2;
    static final int GROUP = RING + MULES;
    static final int UNKNOWN_ACCOUNT = 999999;

    static class Dataset {
        int[] accountIds;
        int[] labels;        // por índice de cuenta: 1 fraude, 0 legítima
        Transfer[] rows;     // orden de llegada (incluye reenvíos e inválidas)
        int fraudAccounts;
        int merchants;
        int resends;
        int invalidRows;
        String regime;
        long seed;
    }

    static Dataset generate(int accounts, String regime, long seed, int txPerAccount, int window) {
        boolean normal = regime.equals("normal");
        boolean adversarial = regime.equals("adversarial");
        if (!normal && !adversarial && !regime.equals("estructurado")) {
            throw new IllegalArgumentException("régimen desconocido: " + regime);
        }
        if (accounts < GROUP + 2) {
            throw new IllegalArgumentException("se necesitan al menos " + (GROUP + 2) + " cuentas");
        }
        Random rnd = new Random(seed);
        Dataset ds = new Dataset();
        ds.regime = regime;
        ds.seed = seed;
        ds.accountIds = new int[accounts];
        ds.labels = new int[accounts];
        for (int i = 0; i < accounts; i++) {
            ds.accountIds[i] = 1001 + i;
        }

        int[] perm = shuffledIndices(accounts, rnd);
        int groups = Math.max(1, accounts / 64);
        int fraud = groups * GROUP;
        int merchants = adversarial ? Math.max(1, accounts / 32) : 0;
        ds.fraudAccounts = fraud;
        ds.merchants = merchants;
        for (int i = 0; i < fraud; i++) {
            ds.labels[perm[i]] = 1;
        }

        IntList src = new IntList();
        IntList dst = new IntList();
        IntList amount = new IntList();

        // Motivo de fraude de cada grupo.
        for (int g = 0; g < groups; g++) {
            int base = g * GROUP;
            int m0 = perm[base + RING];
            int m1 = perm[base + RING + 1];
            for (int i = 0; i < RING; i++) {
                int from = perm[base + i];
                int to = perm[base + (i + 1) % RING];
                addEvent(src, dst, amount, from, to, fraudAmount(rnd));
                addEvent(src, dst, amount, from, to, fraudAmount(rnd));
            }
            if (normal) {
                addEvent(src, dst, amount, perm[base], m0, fraudAmount(rnd));
                addEvent(src, dst, amount, perm[base], m0, fraudAmount(rnd));
                addEvent(src, dst, amount, perm[base + 2], m1, fraudAmount(rnd));
                addEvent(src, dst, amount, perm[base + 2], m1, fraudAmount(rnd));
            } else {
                for (int i = 0; i < RING; i++) {
                    addEvent(src, dst, amount, perm[base + i], m0, fraudAmount(rnd));
                    addEvent(src, dst, amount, perm[base + i], m1, fraudAmount(rnd));
                }
                addEvent(src, dst, amount, m0, perm[base], fraudAmount(rnd));
                addEvent(src, dst, amount, m1, perm[base], fraudAmount(rnd));
            }
        }

        // Fondo legítimo.
        int total = txPerAccount * accounts;
        while (src.size() < total) {
            int s = perm[fraud + rnd.nextInt(accounts - fraud)];
            int d;
            if (adversarial && rnd.nextInt(100) < 70) {
                d = perm[fraud + rnd.nextInt(merchants)];
            } else {
                d = rnd.nextInt(accounts);
            }
            if (d == s) continue;
            addEvent(src, dst, amount, s, d, 100 + rnd.nextInt(499900));
        }

        // Orden de llegada aleatorio, ids consecutivos y ticks no decrecientes.
        int events = src.size();
        int[] order = shuffledIndices(events, rnd);
        int extraResends = 0;
        int extraInvalid = 0;
        Transfer[] base = new Transfer[events];
        for (int i = 0; i < events; i++) {
            int e = order[i];
            int tick = (int) ((long) i * window / events);
            base[i] = new Transfer(i + 1, tick, ds.accountIds[src.get(e)], ds.accountIds[dst.get(e)],
                    amount.get(e), i + 1);
        }
        Transfer[] extras = new Transfer[events];
        int nExtras = 0;
        if (adversarial) {
            for (int i = 0; i < events; i++) {
                if (rnd.nextInt(100) < 10) {
                    extras[nExtras++] = base[i];   // reenvío exacto (mismo id y contenido)
                    extraResends++;
                }
            }
            int invalid = Math.max(1, events / 100);
            for (int j = 0; j < invalid && nExtras < extras.length; j++) {
                int id = events + 1 + j;
                int tick = rnd.nextInt(window);
                int s = ds.accountIds[rnd.nextInt(accounts)];
                if (j % 2 == 0) {
                    extras[nExtras++] = new Transfer(id, tick, s, ds.accountIds[(rnd.nextInt(accounts))], -500, 0);
                } else {
                    extras[nExtras++] = new Transfer(id, tick, s, UNKNOWN_ACCOUNT, 1000, 0);
                }
                extraInvalid++;
            }
        }
        ds.resends = extraResends;
        ds.invalidRows = extraInvalid;
        ds.rows = new Transfer[events + nExtras];
        for (int i = 0; i < events; i++) ds.rows[i] = base[i];
        for (int j = 0; j < nExtras; j++) {
            Transfer t = extras[j];
            ds.rows[events + j] = new Transfer(t.id, t.tick, t.source, t.destination, t.amountCents, events + j + 1);
        }
        return ds;
    }

    private static void addEvent(IntList src, IntList dst, IntList amount, int s, int d, int cents) {
        src.add(s);
        dst.add(d);
        amount.add(cents);
    }

    private static int fraudAmount(Random rnd) {
        return 900000 + rnd.nextInt(99999);   // 9000.00 a 9999.98: justo bajo un umbral típico
    }

    // Permutación de 0..n-1 con Fisher-Yates.
    static int[] shuffledIndices(int n, Random rnd) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = p[i];
            p[i] = p[j];
            p[j] = tmp;
        }
        return p;
    }

    static String txCsv(Transfer[] rows) {
        StringBuilder out = new StringBuilder("id,tick,origen,destino,monto_centimos\n");
        for (Transfer t : rows) out.append(t.toCsv()).append('\n');
        return out.toString();
    }

    static void write(Dataset ds, String dir) throws java.io.IOException {
        java.io.PrintWriter acc = CsvIO.writer(dir + "/accounts.csv");
        acc.println("cuenta");
        for (int id : ds.accountIds) acc.println(id);
        acc.close();
        java.io.PrintWriter tx = CsvIO.writer(dir + "/tx.csv");
        tx.print(txCsv(ds.rows));
        tx.close();
        java.io.PrintWriter lab = CsvIO.writer(dir + "/labels.csv");
        lab.println("cuenta,etiqueta");
        for (int i = 0; i < ds.accountIds.length; i++) lab.println(ds.accountIds[i] + "," + ds.labels[i]);
        lab.close();
    }
}
