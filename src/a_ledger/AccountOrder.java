/*
 * CC-232 G02 - Corte de auditoría ordenado por id de cuenta (BST).
 *   - Módulo A, semana 4 (S04, variante V): findAccount, addAccount e inorder.
 *   - Módulo C, semana 5 (S05, variante V): deactivateAccount (bajas con splice).
 * El motor guarda aquí las cuentas con actividad > 0 en la ventana; el inorder
 * produce audit.csv por id creciente. Cuando una cuenta queda sin actividad
 * (expiración o reversión) se da de baja del corte.
 *
 * Origen: BinarySearchTree de las semanas 4 y 5 (findLast, add, splice, remove).
 * Cambios: nombres del dominio, contador de comparaciones, inorder a IntList,
 * altura y un oráculo de orden GLOBAL con cotas (no solo padre-hijo).
 *
 * Invariante: para todo nodo u, las claves del subárbol izquierdo son < u.x y las del
 * derecho > u.x; u.left.parent == u y u.right.parent == u; root.parent == null;
 * n es el número de nodos.
 * Costos: búsqueda, alta y baja O(h); inorder O(n). Con altas en orden creciente
 * h = n (degenerado); con altas barajadas h es O(log n) esperado.
 */
public class AccountOrder {
    static class Node {
        int x;
        Node left;
        Node right;
        Node parent;

        Node(int x) {
            this.x = x;
        }
    }

    Node root;          // visibles para las pruebas del oráculo
    int n;
    long comparisons;

    int size() {
        return n;
    }

    // Último nodo del camino de búsqueda de x (null si el árbol está vacío).
    private Node findLast(int x) {
        Node p = root;
        Node prev = null;
        while (p != null) {
            prev = p;
            comparisons++;
            if (x < p.x) {
                p = p.left;
            } else if (x > p.x) {
                p = p.right;
            } else {
                return p;
            }
        }
        return prev;
    }

    // S04 (A): ¿la cuenta está en el corte? O(h).
    boolean findAccount(int id) {
        Node p = findLast(id);
        return p != null && p.x == id;
    }

    // S04 (A): alta en el corte. Rechaza duplicados (n no cambia). O(h).
    boolean addAccount(int id) {
        Node p = findLast(id);
        if (p != null && p.x == id) return false;
        Node u = new Node(id);
        if (p == null) {
            root = u;
        } else if (id < p.x) {
            p.left = u;
        } else {
            p.right = u;
        }
        u.parent = p;
        n++;
        return true;
    }

    // S05 (C): retira u, que tiene a lo más un hijo, reconectando ese hijo con u.parent.
    private void splice(Node u) {
        Node s = (u.left != null) ? u.left : u.right;
        Node p = u.parent;
        if (u == root) {
            root = s;
            if (s != null) s.parent = null;
        } else {
            if (p.left == u) {
                p.left = s;
            } else {
                p.right = s;
            }
            if (s != null) s.parent = p;
        }
    }

    // S05 (C): baja de una cuenta. Casos: ausente, hoja, un hijo, dos hijos (incluida la raíz).
    // Con dos hijos se copia el sucesor inorder y se hace splice del sucesor.
    // Poscondición: n disminuye exactamente una vez si la cuenta existía.
    boolean deactivateAccount(int id) {
        Node u = findLast(id);
        if (u == null || u.x != id) return false;
        if (u.left == null || u.right == null) {
            splice(u);
        } else {
            Node w = u.right;
            while (w.left != null) {
                w = w.left;
            }
            u.x = w.x;
            splice(w);
        }
        n--;
        return true;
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

    // Altura en nodos (árbol vacío = 0).
    int height() {
        return height(root);
    }

    private int height(Node u) {
        if (u == null) return 0;
        return 1 + Math.max(height(u.left), height(u.right));
    }

    // Oráculo: orden global con cotas (low, high), enlaces parent y conteo.
    boolean invariantHolds() {
        if (root == null) return n == 0;
        if (root.parent != null) return false;
        return check(root, Long.MIN_VALUE, Long.MAX_VALUE) && count(root) == n;
    }

    private boolean check(Node u, long low, long high) {
        if (u == null) return true;
        if (u.x <= low || u.x >= high) return false;
        if (u.left != null && u.left.parent != u) return false;
        if (u.right != null && u.right.parent != u) return false;
        return check(u.left, low, u.x) && check(u.right, u.x, high);
    }

    private int count(Node u) {
        return u == null ? 0 : 1 + count(u.left) + count(u.right);
    }
}
