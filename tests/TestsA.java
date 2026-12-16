/*
 * CC-232 G02 - Pruebas del módulo A: S01, S02, S04, S08, S09 y CS166-A.
 */
public class TestsA {
    // ------------------------------------------------------------------ S01
    static void s01() {
        Check.begin("S01 TransferLedger.appendTransfer (arreglo dinámico)",
                "registros perdidos o desordenados al crecer, tamaño > capacidad, crecimiento no geométrico");
        TransferLedger ledger = new TransferLedger();
        Check.equal(0, ledger.size(), "vacío: tamaño 0");
        Check.equal(1, ledger.capacity(), "vacío: capacidad 1");
        boolean thrown = false;
        try {
            ledger.get(0);
        } catch (IndexOutOfBoundsException e) {
            thrown = true;
        }
        Check.isTrue(thrown, "vacío: get(0) lanza IndexOutOfBoundsException");

        ledger.appendTransfer(new Transfer(1, 1, 1001, 1002, 100));
        Check.isTrue(ledger.size() == 1 && ledger.capacity() == 1, "singleton: tamaño 1 y capacidad 1 (lleno, sin exceso)");
        for (int i = 2; i <= 4; i++) ledger.appendTransfer(new Transfer(i, i, 1001, 1002, 100L * i));
        Check.equal(4, ledger.capacity(), "tras 4 altas la capacidad es 4 (1 -> 2 -> 4)");

        Transfer marked = new Transfer(5, 5, 9009, 1001, 777);   // único registro del patrón etiquetado
        ledger.appendTransfer(marked);
        Check.equal(8, ledger.capacity(), "la 5.ª alta duplica la capacidad a 8");
        Check.isTrue(ledger.get(4) == marked, "el primer registro tras crecer queda en la posición 4");
        int withPattern = 0;
        for (int i = 0; i < ledger.size(); i++) {
            if (ledger.get(i).involves(9009)) withPattern++;
        }
        Check.equal(1, withPattern, "solo un registro pertenece al patrón etiquetado (cuenta 9009)");
        boolean preserved = true;
        for (int i = 0; i < 4; i++) {
            Transfer t = ledger.get(i);
            preserved &= t.id == i + 1 && t.tick == i + 1 && t.amountCents == 100L * (i + 1)
                    && t.source == 1001 && t.destination == 1002;
        }
        Check.isTrue(preserved, "los 4 registros previos conservan id, tick, par y monto en orden");
        Check.equal(7, ledger.copies(), "copias al crecer 1->2->4->8 = 1 + 2 + 4");
        Check.isTrue(ledger.invariantHolds(), "invariante 0 <= n <= capacidad y a[n..] = null");

        // En el motor: la alerta de la cuenta etiquetada cita ese registro.
        FraudEngine engine = new FraudEngine(new int[] {1001, 1002, 9009}, 0, 100, "dll");
        engine.appendBatch(new Transfer[] {
            new Transfer(1, 1, 1001, 1002, 100), new Transfer(2, 2, 1002, 1001, 200),
            new Transfer(3, 3, 1001, 1002, 300), new Transfer(4, 4, 1002, 1001, 400),
            new Transfer(5, 5, 9009, 1001, 777)});
        Check.equal(8, engine.ledger.capacity(), "en el motor el ledger también creció en la 5.ª alta");
        FraudEngine.Query q = new FraudEngine.Query();
        q.rule = "act";
        q.k = 3;
        q.theta = 1;
        FraudEngine.Publication p = engine.publishAlerts(q);
        String reasons = "";
        for (AlertRanking.Alert a : p.alerts) if (a.account == 9009) reasons = a.reasons;
        Check.isTrue(reasons.endsWith("evidencia=5"), "la alerta de 9009 cita la transferencia 5: " + reasons);

        TransferLedger big = new TransferLedger();
        for (int i = 1; i <= 1000; i++) big.appendTransfer(new Transfer(i, i, 1, 2, 1));
        Check.isTrue(big.copies() < 2000, "1000 altas copian " + big.copies() + " < 2000 elementos (O(1) amortizado)");
    }

    // ------------------------------------------------------------------ S02
    static boolean bothOk(TransferWindow.WindowList sl, TransferWindow.WindowList dl) {
        return sl.invariantHolds() && dl.invariantHolds()
                && Check.ids(sl.toArray()).equals(Check.ids(dl.toArray()))
                && sl.size() == dl.size() && sl.totalCents() == dl.totalCents();
    }

    static void s02() {
        Check.begin("S02 TransferWindow.expireTransfer (SLList frente a DLList)",
                "enlace head/tail/prev roto al retirar en medio o al vaciar; totales que no coinciden");
        TransferWindow.WindowList sl = TransferWindow.create("sll");
        TransferWindow.WindowList dl = TransferWindow.create("dll");
        Check.isTrue(bothOk(sl, dl) && sl.removeLast() == null, "vacías: invariantes y removeLast devuelve null");
        Transfer[] tx = {
            new Transfer(1, 1, 1, 2, 100), new Transfer(2, 5, 2, 3, 200), new Transfer(3, 5, 3, 1, 300),
            new Transfer(4, 5, 1, 3, 400), new Transfer(5, 9, 2, 1, 500)};
        for (Transfer t : tx) {
            sl.append(t);
            dl.append(t);
        }
        Check.isTrue(bothOk(sl, dl), "misma secuencia [1..5] y total 1500 tras las altas");
        Check.isTrue(sl.expireTransfer(3).id == 3 && dl.expireTransfer(3).id == 3,
                "retira tx3 (tick 5) en medio de tx2 y tx4 con el mismo tick");
        Check.equal("[1, 2, 4, 5]", Check.ids(sl.toArray()), "SLList conserva el orden temporal");
        Check.isTrue(bothOk(sl, dl), "DLList coincide: orden, tamaño, total e invariantes");
        Check.equal(1200, dl.totalCents(), "total de la ventana = 1200");
        Check.isTrue(sl.expireTransfer(42) == null && dl.expireTransfer(42) == null && bothOk(sl, dl),
                "id ausente: no cambia nada");
        sl.expireTransfer(2);
        dl.expireTransfer(2);
        Check.equal("[1, 4, 5]", Check.ids(dl.toArray()), "retira tx2 (otro registro con tick 5)");
        Check.isTrue(bothOk(sl, dl), "invariantes tras la segunda baja en medio");
        long before = sl.steps();
        Check.isTrue(sl.removeLast().id == 5 && dl.removeLast().id == 5, "removeLast (reversión) retira tx5 en ambas");
        Check.isTrue(sl.steps() > before, "SLList necesitó recorrer para hallar el predecesor de tail (O(n))");
        TransferLedger outS = new TransferLedger();
        TransferLedger outD = new TransferLedger();
        sl.expireBefore(100, outS);
        dl.expireBefore(100, outD);
        Check.isTrue(sl.size() == 0 && dl.size() == 0 && outS.size() == 2 && outD.size() == 2,
                "expirar todo vacía la ventana (2 retiradas en cada lista)");
        Check.isTrue(bothOk(sl, dl) && sl.totalCents() == 0,
                "vacías: head = tail = null y dummy enlazado consigo; total 0");
        sl.append(tx[0]);
        dl.append(tx[0]);
        Check.isTrue(bothOk(sl, dl) && sl.removeLast() == tx[0] && dl.removeLast() == tx[0] && bothOk(sl, dl),
                "singleton: alta y reversión dejan ambas listas vacías y válidas");
    }

    // ------------------------------------------------------------------ S04
    static void s04() {
        Check.begin("S04 AccountOrder.findAccount (BST del corte de auditoría)",
                "orden global roto, parent inconsistente, duplicado que cambia n, búsqueda que confunde ausentes");
        AccountOrder sorted = new AccountOrder();
        for (int id = 1; id <= 7; id++) sorted.addAccount(id);
        AccountOrder shuffled = new AccountOrder();
        for (int id : new int[] {4, 2, 6, 1, 3, 5, 7}) shuffled.addAccount(id);
        Check.equal(7, sorted.height(), "alta creciente 1..7: altura 7 (degenerado, h = n)");
        Check.equal(3, shuffled.height(), "alta barajada: altura 3");
        Check.equal("[1, 2, 3, 4, 5, 6, 7]", shuffled.inorder().toString(), "inorder = auditoría por id creciente");
        Check.equal(sorted.inorder().toString(), shuffled.inorder().toString(), "mismo inorder con ambos órdenes de alta");
        Check.isTrue(shuffled.findAccount(5), "encuentra una cuenta presente");
        AccountOrder gap = new AccountOrder();
        gap.addAccount(10);
        gap.addAccount(30);
        Check.isTrue(!gap.findAccount(20), "cuenta ausente entre dos presentes (10 y 30): false");
        Check.isTrue(!new AccountOrder().findAccount(1), "árbol vacío: false");
        Check.isTrue(!shuffled.addAccount(4) && shuffled.size() == 7, "id duplicado: se rechaza y n no cambia");
        Check.isTrue(shuffled.invariantHolds() && sorted.invariantHolds(), "oráculo: orden global, parent y n");

        AccountOrder bad = new AccountOrder();
        bad.addAccount(40);
        bad.addAccount(20);
        AccountOrder.Node intruder = new AccountOrder.Node(50);   // 50 > 20 (válido localmente) pero 50 > 40
        intruder.parent = bad.root.left;
        bad.root.left.right = intruder;
        bad.n++;
        Check.isTrue(!bad.invariantHolds(), "oráculo detecta 50 en el subárbol izquierdo de 40 aunque 50 > 20");
        AccountOrder broken = new AccountOrder();
        for (int id : new int[] {4, 2, 6}) broken.addAccount(id);
        broken.root.left.parent = null;
        Check.isTrue(!broken.invariantHolds(), "oráculo detecta un enlace parent roto");

        long c0 = sorted.comparisons;
        sorted.findAccount(7);
        long costSorted = sorted.comparisons - c0;
        long c1 = shuffled.comparisons;
        shuffled.findAccount(7);
        long costShuffled = shuffled.comparisons - c1;
        Check.isTrue(costSorted == 7 && costShuffled == 3,
                "buscar 7 cuesta " + costSorted + " comparaciones (degenerado) frente a " + costShuffled + " (barajado)");
    }

    // ------------------------------------------------------------------ S08
    static void s08() {
        Check.begin("S08 TransferIds.registerId y ChainedHashMap (encadenamiento)",
                "colisión que pierde un id, igualdad relajada en el bucket, remove que borra al vecino");
        ChainedHashMap m = new ChainedHashMap(1);   // 2 buckets: colisión segura
        long a = 1;
        long b = -1;
        for (long x = 2; x < 64 && b < 0; x++) {
            if (m.bucketOf(x) == m.bucketOf(a)) b = x;
        }
        Check.isTrue(b > 0, "colisión forzada: ids " + a + " y " + b + " van al bucket " + m.bucketOf(a));
        m.put(a, 10);
        m.put(b, 20);
        Check.equal(2, m.bucketLength(m.bucketOf(a)), "ambos ids comparten bucket");
        Check.isTrue(m.get(a) == 10 && m.get(b) == 20, "igual bucket no relaja la igualdad: cada id conserva su valor");
        Check.isTrue(!m.containsKey(999) && m.get(999) == null, "consulta de un ausente: false / null");
        Check.isTrue(m.remove(a) == 10, "remove del id " + a + " en el bucket compartido");
        Check.isTrue(!m.containsKey(a) && m.containsKey(b) && m.get(b) == 20, "el otro id del bucket sigue presente");
        Check.isTrue(m.remove(a) == null, "remove de un ausente devuelve null");
        Check.equal(1, m.size(), "n = 1");
        Check.isTrue(m.invariantHolds(), "invariante: ubicación hash(clave), unicidad y n");

        TransferIds ids = new TransferIds();
        TransferLedger ledger = new TransferLedger();
        Check.equal(TransferIds.NEW, ids.registerId(new Transfer(7, 1, 1001, 1002, 500), ledger),
                "id nuevo -> NEW y entra al ledger");
        Check.equal(TransferIds.RESEND, ids.registerId(new Transfer(7, 1, 1001, 1002, 500), ledger),
                "mismo id y mismo contenido -> RESEND");
        Check.equal(TransferIds.CONFLICT, ids.registerId(new Transfer(7, 1, 1001, 1002, 501), ledger),
                "mismo id con otro monto -> CONFLICT");
        Check.isTrue(ledger.size() == 1 && ids.size() == 1, "reenvío y conflicto no mutan ledger ni ids");
        Check.isTrue(ids.removeId(7) && !ids.contains(7), "réplica de validación: remove del id");
    }

    // ------------------------------------------------------------------ S09
    static void s09() {
        Check.begin("S09 ChainedHashMap.resize (growSeen: factor de carga y rehash)",
                "crecer antes de tiempo, duplicado que cambia la capacidad, claves que quedan en su bucket viejo");
        ChainedHashMap m = new ChainedHashMap(2);   // m = 4
        for (long x = 1; x <= 4; x++) m.put(x * 1000003L, (int) x);
        Check.isTrue(m.capacity() == 4 && m.size() == 4, "n = m = 4 (α = 1): no crece");
        m.put(1000003L, 99);
        Check.isTrue(m.capacity() == 4 && m.size() == 4 && m.get(1000003L) == 99,
                "un duplicado actualiza el valor sin cambiar n ni la capacidad");
        long[] keys = m.keys();
        int[] oldBucket = new int[keys.length];
        for (int i = 0; i < keys.length; i++) oldBucket[i] = m.bucketOf(keys[i]);
        m.put(5 * 1000003L, 5);
        Check.isTrue(m.capacity() == 8 && m.size() == 5, "clave nueva con n+1 > m: capacidad 8 (2^d > n) y n = 5");
        Check.isTrue(m.invariantHolds(), "todas las claves están en hash(clave) con el d nuevo y son únicas");
        int moved = 0;
        for (int i = 0; i < keys.length; i++) {
            if (m.bucketOf(keys[i]) != oldBucket[i]) moved++;
        }
        Check.isTrue(moved > 0, moved + " de 4 claves cambiaron de bucket: copiar buckets sin rehash las perdería");
        Check.equal(4, m.rehashMoves, "el rehash reinsertó cada clave una sola vez (Θ(n + m))");

        FraudEngine e = new FraudEngine(new int[] {1, 2, 3}, 0, 100, "dll");
        e.appendBatch(new Transfer[] {
            new Transfer(1, 1, 1, 2, 10), new Transfer(2, 2, 2, 3, 20),
            new Transfer(3, 3, 3, 1, 30), new Transfer(4, 4, 1, 3, 40)});
        int capacity = e.ids.table().capacity();
        Check.isTrue(e.ids.table().resizes > 0, "la tabla de ids creció al cruzar el umbral (" + e.ids.table().resizes + " rehash)");
        String snap = e.snapshot();
        FraudEngine.Query q = new FraudEngine.Query();
        q.rule = "act";
        q.theta = 1;
        AlertRanking.Alert[] before = e.publishAlerts(q).alerts;
        TransferBatch.BatchResult r = e.appendBatch(new Transfer[] {
            new Transfer(2, 2, 2, 3, 20), new Transfer(3, 3, 3, 1, 30)});
        Check.equal(2, r.resent, "dos ids existentes reemitidos -> 2 reenvíos");
        Check.equal(capacity, e.ids.table().capacity(), "los reenvíos no cambian la capacidad de la tabla");
        Check.isTrue(snap.equals(e.snapshot()), "agregados, ventana y revision sin cambios");
        Check.isTrue(Check.sameAlerts(before, e.publishAlerts(q).alerts), "conteos y alertas sin cambios");
    }

    // ------------------------------------------------------------------ CS166-A
    static void cs166() {
        Check.begin("CS166-A Materialización exacta de vecindarios (baseline del Odd Sketch)",
                "reenvío o transferencia inversa que duplica contrapartes y altera J; J indefinido en vacíos");
        int[] accounts = {1, 2, 3, 4, 5};
        FraudEngine e = new FraudEngine(accounts, 0, 100, "dll");
        e.appendBatch(new Transfer[] {
            new Transfer(1, 1, 1, 2, 10), new Transfer(2, 1, 1, 3, 10), new Transfer(3, 2, 2, 1, 10),
            new Transfer(4, 2, 4, 2, 10), new Transfer(5, 3, 4, 3, 10)});
        e.appendBatch(new Transfer[] {new Transfer(1, 1, 1, 2, 10)});   // reenvío
        IntList[] n = ExactNeighborhoods.materialize(e.window.toArray(), e.accountIndex, accounts.length);
        int i1 = e.indexOf(1);
        int i4 = e.indexOf(4);
        int i5 = e.indexOf(5);
        Check.equal("[2, 3]", n[i1].toString(), "N(1) = {2, 3}: el reenvío y la inversa 2->1 no duplican");
        Check.equal("[2, 3]", n[i4].toString(), "N(4) = {2, 3}");
        Check.isTrue(ExactNeighborhoods.jaccard(n[i1], n[i4]) == 1.0, "J(N(1), N(4)) = 2/2 = 1");
        Check.isTrue(ExactNeighborhoods.jaccard(n[i5], n[i5]) == 0.0, "J(∅, ∅) = 0 por definición");
        Check.isTrue(ExactNeighborhoods.jaccard(n[i1], n[e.indexOf(2)]) == 0.0, "N(1)={2,3} y N(2)={1,4}: J = 0");
        Check.equal(32L * 8, ExactNeighborhoods.memoryBits(n), "memoria exacta = 32 bits x 8 contrapartes");
        Check.isTrue(e.verifyAgainstRecompute().isEmpty(), "los Map incrementales coinciden con la materialización");
    }
}
