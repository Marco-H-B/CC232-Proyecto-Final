/*
 * CC-232 G02 - Módulo B, semana 6 (S06, variante V): AVL de ids de cuenta.
 * Usos:
 *  - Indexar el mismo corte de auditoría que el BST de A (S04) para comparar búsquedas
 *    (--index avl en el CLI vuelve a cargar el corte en un AVL).
 *  - Set ordenado de contrapartes, comparado con el Set hash en S10 (--set avl).
 *
 * Origen: Semana06_AVL1 (add recursivo, rotateLeft/Right y rebalance LL/RR/LR/RL).
 * Cambios: add devuelve si insertó (duplicados rechazados), contadores de comparaciones
 * y rotaciones, loadAccountCut, contains, inorder y un verificador independiente
 * que RECALCULA las alturas sin confiar en u.height.
 *
 * Invariante: orden BST global; para todo nodo u.height = 1 + max(alturas hijos)
 * y |height(left) - height(right)| <= 1.
 * Costos: contains/add O(log n) (altura <= 1.44 log2(n+2)); rotación O(1).
 * Borrado AVL: fuera del requisito; el corte se reconstruye cuando cambia.
 */
public class BalancedAccounts implements NeighborhoodSimilarity.NeighborSet {
    static class Node {
        int x;
        int height = 1;
        Node left;
        Node right;

        Node(int x) {
            this.x = x;
        }
    }

    Node root;
    private int n;
    long comparisons;
    int rotations;
    private boolean inserted;

    public int size() {
        return n;
    }

    private int height(Node u) {
        return u == null ? 0 : u.height;
    }

    private int balanceFactor(Node u) {
        return u == null ? 0 : height(u.left) - height(u.right);
    }

    private void updateHeight(Node u) {
        u.height = 1 + Math.max(height(u.left), height(u.right));
    }

    private Node rotateRight(Node y) {
        Node x = y.left;
        Node middle = x.right;
        x.right = y;
        y.left = middle;
        updateHeight(y);
        updateHeight(x);
        rotations++;
        return x;
    }

    private Node rotateLeft(Node x) {
        Node y = x.right;
        Node middle = y.left;
        y.left = x;
        x.right = middle;
        updateHeight(x);
        updateHeight(y);
        rotations++;
        return y;
    }

    // Casos: LL (bf > 1 y bf(izq) >= 0), LR (bf > 1 y bf(izq) < 0), RR y RL simétricos.
    private Node rebalance(Node u) {
        int bf = balanceFactor(u);
        if (bf > 1) {
            if (balanceFactor(u.left) < 0) {
                u.left = rotateLeft(u.left);
            }
            return rotateRight(u);
        }
        if (bf < -1) {
            if (balanceFactor(u.right) > 0) {
                u.right = rotateRight(u.right);
            }
            return rotateLeft(u);
        }
        return u;
    }

    // Inserta x si no está. Devuelve true si lo insertó.
    boolean add(int x) {
        inserted = false;
        root = add(root, x);
        if (inserted) n++;
        return inserted;
    }

    private Node add(Node u, int x) {
        if (u == null) {
            inserted = true;
            return new Node(x);
        }
        comparisons++;
        if (x < u.x) {
            u.left = add(u.left, x);
        } else if (x > u.x) {
            u.right = add(u.right, x);
        } else {
            return u;   // duplicado: no cambia la forma
        }
        updateHeight(u);
        return rebalance(u);
    }

    // S06 (B): carga un corte de cuentas en el orden dado. Devuelve cuántas insertó.
    int loadAccountCut(IntList ids) {
        int count = 0;
        for (int i = 0; i < ids.size(); i++) {
            if (add(ids.get(i))) count++;
        }
        return count;
    }

    public boolean contains(int x) {
        Node u = root;
        while (u != null) {
            comparisons++;
            if (x < u.x) {
                u = u.left;
            } else if (x > u.x) {
                u = u.right;
            } else {
                return true;
            }
        }
        return false;
    }

    public long comparisons() {
        return comparisons;
    }

    int height() {
        return height(root);
    }

    IntList inorder() {
        IntList out = new IntList();
        inorder(root, out);
        return out;
    }

    private void inorder(Node u, IntList out) {
        if (u == null) return;
        inorder(u.left, out);
        out.add(u.x);
        inorder(u.right, out);
    }

    // Verificador independiente: recalcula alturas desde las hojas.
    boolean invariantHolds() {
        int[] count = new int[1];
        return verify(root, Long.MIN_VALUE, Long.MAX_VALUE, count) >= 0 && count[0] == n;
    }

    // Devuelve la altura recalculada del subárbol, o -1 si encuentra una violación.
    private int verify(Node u, long low, long high, int[] count) {
        if (u == null) return 0;
        count[0]++;
        if (u.x <= low || u.x >= high) return -1;
        int hl = verify(u.left, low, u.x, count);
        int hr = verify(u.right, u.x, high, count);
        if (hl < 0 || hr < 0) return -1;
        if (Math.abs(hl - hr) > 1) return -1;
        int h = 1 + Math.max(hl, hr);
        if (u.height != h) return -1;
        return h;
    }
}
