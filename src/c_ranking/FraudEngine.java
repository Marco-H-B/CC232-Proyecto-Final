/*
 * CC-232 G02 - Módulo C, semana 13 (S13, P): motor integrado.
 * Flujo: eventos validados (A) -> agregados por cuenta (C) -> grafo y atributos (B)
 *        -> ranking explicable (C).
 *
 * Fuente de verdad: TransferLedger (transferencias aceptadas, en orden) + TransferIds.
 * Vistas derivadas incrementales: ventana (DLList o SLList), AccountStats y corte de
 * auditoría (BST con las cuentas que tienen actividad > 0).
 * Vistas derivadas en cada consulta: grafo, componentes, ciclo, similitud y ranking.
 *
 * Selección por operación dominante (S13):
 *  - anexar y acceder por posición: arreglo dinámico (O(1) amortizado);
 *  - "¿ya vi este id?" (la operación más frecuente al ingerir): tabla hash, O(1) esperado;
 *  - expirar y revertir el último: DLList (retiro O(1) dado el nodo);
 *  - deshacer un lote: pila LIFO; procesar la llegada: cola FIFO circular;
 *  - frecuencias y contrapartes: Map hash; auditoría por id en orden: BST (o AVL);
 *  - alcance y ciclos: grafo con listas (E mucho menor que V^2);
 *  - top-k: heap, O(n + k log n), en vez de ordenar todo, O(n log n).
 *
 * Invariantes (verifyAgainstRecompute):
 *  I1. Ventana = transferencias del ledger con start <= tick < end, en el mismo orden.
 *  I2. AccountStats = recálculo desde I1; vecindarios = ExactNeighborhoods (oráculo sin Map).
 *  I3. Corte de auditoría = cuentas con actividad > 0.
 *  I4. ids registrados = ids del ledger; invariantes estructurales de cada pieza.
 *  I5. Una operación rechazada no cambia revision ni ningún índice (snapshot()).
 * Al publicar, cada alerta refiere a una cuenta del catálogo y sus evidencias son
 * transferencias vigentes de la ventana.
 */
public class FraudEngine implements TransferBatch.BatchTarget {
    final int[] accountIds;
    final ChainedHashMap accountIndex = new ChainedHashMap();
    final TransferLedger ledger = new TransferLedger();
    final TransferIds ids = new TransferIds();
    final TransferWindow.WindowList window;
    final AccountStats stats;
    final AccountOrder auditCut = new AccountOrder();
    final String windowKind;
    int start;
    int end;
    int revision;
    private String lastReason = "";

    FraudEngine(int[] accounts, int start, int end, String windowKind) {
        if (start > end) {
            throw new IllegalArgumentException("ventana inválida: [" + start + ", " + end + ")");
        }
        accountIds = new int[accounts.length];
        for (int i = 0; i < accounts.length; i++) {
            if (accounts[i] < 0) throw new IllegalArgumentException("id de cuenta negativo: " + accounts[i]);
            if (!accountIndex.put(accounts[i], i)) {
                throw new IllegalArgumentException("cuenta duplicada en el catálogo: " + accounts[i]);
            }
            accountIds[i] = accounts[i];
        }
        this.window = TransferWindow.create(windowKind);
        this.windowKind = windowKind;
        this.stats = new AccountStats(accounts.length);
        this.start = start;
        this.end = end;
    }

    int indexOf(int accountId) {
        Integer i = accountIndex.get(accountId);
        return i == null ? -1 : i;
    }

    public String lastReason() {
        return lastReason;
    }

    private int reject(String reason) {
        lastReason = reason;
        return TransferBatch.REJECTED;
    }

    // Validación por fila, en este orden: id, tick, monto, ventana, cuentas, autotransferencia
    // y por último el id (S08). Una fila rechazada no muta nada.
    public int apply(Transfer t) {
        if (t.id <= 0) return reject("id no positivo");
        if (t.tick < 0) return reject("tick negativo");
        if (t.amountCents < 0) return reject("monto negativo");
        if (t.tick < start || t.tick >= end) return reject("fuera de la ventana [" + start + "," + end + ")");
        int iu = indexOf(t.source);
        int iv = indexOf(t.destination);
        if (iu < 0) return reject("cuenta de origen desconocida");
        if (iv < 0) return reject("cuenta de destino desconocida");
        if (iu == iv) return reject("autotransferencia");
        int kind = ids.registerId(t, ledger);   // si es nuevo, ya quedó en el ledger
        if (kind == TransferIds.RESEND) {
            lastReason = "reenvío de un id ya aceptado (se cuenta una vez)";
            return TransferBatch.RESEND;
        }
        if (kind == TransferIds.CONFLICT) {
            lastReason = "el id " + t.id + " ya existe con otro contenido";
            return TransferBatch.CONFLICT;
        }
        window.append(t);
        changeViews(t, +1);
        revision++;
        lastReason = "";
        return TransferBatch.APPLIED;
    }

    // Deshace la última transferencia aplicada (la reversión del lote es LIFO).
    public void undo(Transfer t) {
        Transfer last = ledger.removeLast();
        if (last != t) throw new IllegalStateException("la reversión debe deshacer en orden LIFO");
        ids.removeId(t.id);
        Transfer w = window.removeLast();
        if (w != t) throw new IllegalStateException("la ventana no termina en la transferencia revertida");
        changeViews(t, -1);
    }

    private void changeViews(Transfer t, int delta) {
        int iu = indexOf(t.source);
        int iv = indexOf(t.destination);
        stats.updateCounts(t, iu, iv, delta);
        syncAudit(iu);
        syncAudit(iv);
    }

    // El corte de auditoría contiene exactamente las cuentas con actividad > 0.
    private void syncAudit(int index) {
        int id = accountIds[index];
        if (stats.activity[index] > 0) {
            auditCut.addAccount(id);          // no hace nada si ya estaba
        } else {
            auditCut.deactivateAccount(id);   // S05: no hace nada si no estaba
        }
    }

    // Alta por lote (S03): FIFO, rechazo por fila y reversión LIFO ante un conflicto.
    // Si el lote falla, revision vuelve a su valor anterior: el estado es el de antes.
    TransferBatch.BatchResult appendBatch(Transfer[] rows, int count) {
        TransferBatch.ArrayQueue queue = new TransferBatch.ArrayQueue();
        for (int i = 0; i < count; i++) queue.add(rows[i]);
        int before = revision;
        TransferBatch.BatchResult r = TransferBatch.replayBatch(queue, this);
        if (r.failed) revision = before;
        return r;
    }

    TransferBatch.BatchResult appendBatch(Transfer[] rows) {
        return appendBatch(rows, rows.length);
    }

    // Expiración: la ventana [start, end) pasa a [newStart, end).
    // Operación inválida (devuelve -1 y no muta nada) si newStart < start o newStart > end.
    int expire(int newStart) {
        if (newStart < start || newStart > end) return -1;
        start = newStart;
        TransferLedger removed = new TransferLedger();   // usado como lista temporal
        int count = window.expireBefore(newStart, removed);
        for (int i = 0; i < removed.size(); i++) changeViews(removed.get(i), -1);
        revision++;
        return count;
    }

    // ------------------------------------------------------------------ consulta
    static class Query {
        int k = 5;
        String rule = "sim";        // act | sim | sketch
        int theta = 2;              // actividad mínima para ser elegible
        String graphKind = "list";  // list | matrix
        String setKind = "hash";    // hash | avl
        String dfsKind = "iter";    // iter | rec
        String indexKind = "bst";   // bst | avl (auditoría)
        boolean useHeapify = true;
        OddSketch sketch;           // requerido si rule = sketch
        boolean measureSketchError;
    }

    static class Publication {
        AlertRanking.Alert[] alerts;
        int eligible;
        AccountGraph.Graph graph;
        AccountGraph.Islands islands;
        AccountGraph.DfsResult dfs;
        NeighborhoodSimilarity.Result similarity;   // null en la regla act
        long rankingComparisons;
        long graphSteps;
        long bfsInspected;
        long neighborhoodBits;    // memoria del exacto: 32 bits por contraparte
        IntList auditOrder;       // ids del corte en orden creciente
        int auditHeight;
        long auditComparisons;
    }

    // S13 (C): publica hasta k alertas. No muta la fuente de verdad ni las vistas incrementales.
    // Regla act:    puntaje = actividad.
    // Regla sim:    puntaje = actividad * (1 + J*), J* exacto.
    // Regla sketch: puntaje = actividad * (1 + J*), J* con Odd Sketch y respaldo exacto.
    // Elegible: actividad >= theta. Desempate: id menor. Puntaje en milésimas enteras.
    Publication publishAlerts(Query q) {
        if (q.k < 0) throw new IllegalArgumentException("k debe ser >= 0");
        if (q.theta < 1) throw new IllegalArgumentException("theta debe ser >= 1");
        boolean act = q.rule.equals("act");
        boolean useSketch = q.rule.equals("sketch");
        if (!act && !useSketch && !q.rule.equals("sim")) throw new IllegalArgumentException("regla desconocida: " + q.rule);
        if (useSketch && q.sketch == null) throw new IllegalArgumentException("la regla sketch necesita un OddSketch");
        int vertices = accountIds.length;
        Publication p = new Publication();

        // 1) Grafo dirigido de la ventana: un arco por par con conteo > 0.
        AccountGraph.Graph g = AccountGraph.create(q.graphKind, vertices);
        long[] pairs = stats.pairCount.keys();
        for (long key : pairs) {
            g.addEdge(indexOf(AccountStats.pairSource(key)), indexOf(AccountStats.pairDestination(key)));
        }
        p.graph = g;

        // 2) Atributos del grafo: componentes débiles y ciclo dirigido.
        p.islands = AccountGraph.scanIslands(g);
        p.dfs = q.dfsKind.equals("rec") ? AccountGraph.findCycleRecursive(g) : AccountGraph.findCycleIterative(g);

        // 3) Vecindarios y similitud.
        IntList[] items = new IntList[vertices];
        for (int i = 0; i < vertices; i++) {
            items[i] = stats.counterparts(i);
            p.neighborhoodBits += 32L * items[i].size();
        }
        if (!act) {
            NeighborhoodSimilarity.NeighborSet[] sets = new NeighborhoodSimilarity.NeighborSet[vertices];
            for (int i = 0; i < vertices; i++) {
                if (q.setKind.equals("avl")) {
                    sets[i] = stats.orderedCounterparts(i);
                } else {
                    sets[i] = new NeighborhoodSimilarity.HashNeighbors(stats.neighbors[i]);
                }
            }
            p.similarity = NeighborhoodSimilarity.bestMatches(items, sets, accountIds, accountIndex,
                    useSketch ? q.sketch : null, q.measureSketchError);
        }

        // 4) Candidatos elegibles con su puntaje.
        for (int i = 0; i < vertices; i++) {
            if (stats.activity[i] >= q.theta) p.eligible++;
        }
        AlertRanking.Alert[] candidates = new AlertRanking.Alert[p.eligible];
        int c = 0;
        for (int i = 0; i < vertices; i++) {
            if (stats.activity[i] < q.theta) continue;
            long bonus = act ? 0 : p.similarity.bestMilli[i];
            candidates[c++] = new AlertRanking.Alert(accountIds[i], (long) stats.activity[i] * (1000 + bonus));
        }

        // 5) Top-k con heap (S07).
        AlertRanking.TopK top = AlertRanking.extractTop(candidates, q.k, q.useHeapify);
        p.alerts = top.alerts;
        p.rankingComparisons = top.comparisons;

        // 6) Motivos y evidencias de cada alerta.
        Transfer[] current = window.toArray();
        for (AlertRanking.Alert a : p.alerts) {
            int i = indexOf(a.account);
            AccountGraph.BfsResult bfs = AccountGraph.traceReachability(g, i);
            p.bfsInspected += bfs.inspected;
            StringBuilder reasons = new StringBuilder();
            reasons.append("actividad=").append(stats.activity[i]);
            reasons.append(";contrapartes=").append(items[i].size());
            if (!act) {
                int partner = p.similarity.bestPartner[i];
                reasons.append(";jaccard=").append(CsvIO.fmt(p.similarity.bestMilli[i] / 1000.0, 3));
                reasons.append(";par=").append(partner == -1 ? "-" : Integer.toString(partner));
            }
            int comp = p.islands.component[i];
            reasons.append(";alcance2=").append(AccountGraph.countWithin(bfs.distance, 2));
            reasons.append(";componente=").append(comp).append("(").append(p.islands.sizes[comp]).append(")");
            reasons.append(";evidencia=").append(evidence(current, a.account, 3));
            a.reasons = reasons.toString();
        }
        p.graphSteps = g.steps();

        // 7) Auditoría ordenada: BST incremental (S04/S05) o el mismo corte en un AVL (S06).
        if (q.indexKind.equals("avl")) {
            IntList cut = new IntList();
            for (int i = 0; i < vertices; i++) {
                if (stats.activity[i] > 0) cut.add(accountIds[i]);
            }
            BalancedAccounts avl = new BalancedAccounts();
            avl.loadAccountCut(cut);
            p.auditOrder = avl.inorder();
            p.auditHeight = avl.height();
            p.auditComparisons = avl.comparisons;
        } else {
            p.auditOrder = auditCut.inorder();
            p.auditHeight = auditCut.height();
            p.auditComparisons = auditCut.comparisons;
        }
        return p;
    }

    // Hasta max ids de transferencias vigentes en que participa la cuenta (orden de la ventana).
    static String evidence(Transfer[] current, int account, int max) {
        StringBuilder out = new StringBuilder();
        int found = 0;
        for (int i = 0; i < current.length && found < max; i++) {
            if (current[i].involves(account)) {
                if (found > 0) out.append('|');
                out.append(current[i].id);
                found++;
            }
        }
        return found == 0 ? "-" : out.toString();
    }

    // ------------------------------------------------------------------ verificación
    // Transferencias del ledger dentro de la ventana, en orden (recálculo desde la verdad).
    Transfer[] inWindowFromLedger() {
        int count = 0;
        for (int i = 0; i < ledger.size(); i++) {
            Transfer t = ledger.get(i);
            if (t.tick >= start && t.tick < end) count++;
        }
        Transfer[] out = new Transfer[count];
        int k = 0;
        for (int i = 0; i < ledger.size(); i++) {
            Transfer t = ledger.get(i);
            if (t.tick >= start && t.tick < end) out[k++] = t;
        }
        return out;
    }

    // Comprueba I1-I4 contra un recálculo completo. Devuelve "" si todo coincide.
    String verifyAgainstRecompute() {
        if (!ledger.invariantHolds()) return "ledger: invariante roto";
        if (!ids.table().invariantHolds()) return "tabla de ids: invariante roto";
        if (ids.size() != ledger.size()) return "ids y ledger con tamaños distintos";
        for (int i = 0; i < ledger.size(); i++) {
            if (!ids.contains(ledger.get(i).id)) return "id del ledger sin registrar: " + ledger.get(i).id;
        }
        if (!window.invariantHolds()) return "ventana: invariante roto";
        if (!auditCut.invariantHolds()) return "corte de auditoría: invariante roto";

        Transfer[] expected = inWindowFromLedger();
        Transfer[] actual = window.toArray();
        if (expected.length != actual.length) {
            return "ventana con " + actual.length + " transferencias; el recálculo da " + expected.length;
        }
        for (int i = 0; i < expected.length; i++) {
            if (expected[i] != actual[i]) return "ventana distinta en la posición " + i;
        }

        AccountStats fresh = new AccountStats(accountIds.length);
        for (Transfer t : expected) fresh.updateCounts(t, indexOf(t.source), indexOf(t.destination), +1);
        String d = stats.diff(fresh, accountIds);
        if (!d.isEmpty()) return "agregados: " + d;

        IntList[] exact = ExactNeighborhoods.materialize(expected, accountIndex, accountIds.length);
        for (int i = 0; i < accountIds.length; i++) {
            if (exact[i].size() != stats.neighbors[i].size()) return "vecindario distinto en " + accountIds[i];
            for (int j = 0; j < exact[i].size(); j++) {
                if (!stats.neighbors[i].containsKey(exact[i].get(j))) return "vecindario distinto en " + accountIds[i];
            }
        }

        int active = 0;
        for (int i = 0; i < accountIds.length; i++) {
            boolean should = fresh.activity[i] > 0;
            if (should) active++;
            if (auditCut.findAccount(accountIds[i]) != should) {
                return "corte de auditoría no coincide en la cuenta " + accountIds[i];
            }
        }
        if (auditCut.size() != active) return "tamaño del corte distinto";
        return "";
    }

    // Foto del estado observable (para comprobar que una operación inválida no muta nada).
    String snapshot() {
        StringBuilder s = new StringBuilder();
        s.append("rev=").append(revision).append(" ventana=[").append(start).append(",").append(end).append(")");
        s.append(" ledger=").append(ledger.size()).append(" ids=").append(ids.size());
        s.append(" vent=");
        Transfer[] w = window.toArray();
        for (Transfer t : w) s.append(t.id).append(' ');
        s.append(" total=").append(window.totalCents());
        s.append(" pares=").append(stats.pairCount.size());
        s.append(" act=");
        for (int a : stats.activity) s.append(a).append(' ');
        s.append(" corte=").append(auditCut.inorder());
        return s.toString();
    }

    // Motor nuevo con solo las transferencias vigentes (para comparar alertas tras cada paso).
    FraudEngine rebuiltFromLedger() {
        FraudEngine fresh = new FraudEngine(accountIds, start, end, windowKind);
        Transfer[] current = inWindowFromLedger();
        for (Transfer t : current) fresh.apply(t);
        return fresh;
    }
}
