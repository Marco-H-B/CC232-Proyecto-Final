# CC232 - Proyecto de Examen Final

## Sistema de Deteccion de Fraudes Financieros con Inteligencia Artificial y Estructuras de Datos en Grafos

- **Institucion:** Universidad Nacional de Ingenieria (UNI)
- **Facultad:** Facultad de Ciencias
- **Escuela Profesional:** Ciencia de la Computacion
- **Periodo Academico:** 2026-2
- **Curso:** CC232 - Algoritmos y Estructuras de Datos
- **Docente:** Prof. Cesar Lara Avila
- **Grupo:** Grupo 2

### Integrantes

1. Enrique Alejandro Paul Flores (Codigo: `20222166G`)
2. Steven Alexander Villanueva Navarro (Codigo: `20244660D`)
3. Marco Antonio Huamani Bonifacio (Codigo: `20232741D`)

---

## 1. Descripcion General del Proyecto

El proyecto consiste en el diseno e implementacion de un sistema integral para la deteccion de transacciones financieras sospechosas mediante el modelado y analisis topologico de relaciones en redes financieras. 

En lugar de evaluar transacciones aisladas, el sistema modela el ecosistema bancario como un grafo dirigido ponderado y atribuido, permitiendo capturar patrones complejos de lavado de dinero, cuentas intermediarias (*mulas financieras*) y redes coordinadas de fraude (*smurfing*).

### Patrones Topologicos de Fraude Detectados

* **Dispersion masiva (Abanico de salida):** Un usuario o cuenta emite transferencias fragmentadas hacia multiples cuentas destino en ventanas de tiempo reducidas.
* **Concentracion masiva (Abanico de entrada):** Multiples cuentas transfieren fondos de forma convergente hacia una cuenta concentradora comun.
* **Cadenas de intermediacion:** Fondos que fluyen a traves de una secuencia lineal de cuentas con escasa retencion de saldo.
* **Ciclos de lavado:** Flujos de dinero estructurados en circuitos cerrados con el objetivo de enmascarar el origen de los activos.

---

## 2. Modelado Formal del Grafo Financiero

El sistema modela el entorno bancario como un grafo dirigido y atribuido:

$$\mathcal{G} = (\mathcal{V}, \mathcal{E}, \mathcal{W})$$

Donde:
* **Vertices ($\mathcal{V}$):** Representan entidades financieras (Usuarios y Cuentas Bancarias). Cada nodo contiene atributos como identificador unico, saldo actual, antiguedad de la cuenta y nivel de riesgo base.
* **Aristas Dirigidas ($\mathcal{E}$):** Representan transferencias financieras orientadas $(u, v)$ desde la cuenta origen $u$ hacia la cuenta destino $v$.
* **Atributos de Arista ($\mathcal{W}$):** Monto transferido, marca de tiempo (*timestamp*), frecuencia de interaccion y tipo o canal de operacion.

---

## 3. Mapeo de Estructuras de Datos y Algoritmos (CC232)

El nucleo del sistema se fundamenta en implementaciones eficientes de algoritmos clasicos y estructuras de datos fundamentales para optimizar tiempo y memoria:

| Elemento / Estructura | Aplicacion Concreta en el Sistema | Complejidad Temporal | Complejidad Espacial |
| :--- | :--- | :--- | :--- |
| **Lista de Adyacencia** | Representacion eficiente del grafo disperso de cuentas y transferencias. | Insercion $O(1)$, Iteracion $O(\text{deg}(v))$ | $O(V + E)$ |
| **Tabla Hash (HashMap)** | Indexacion y acceso inmediato a usuarios, cuentas bancarias y aristas por ID. | Busqueda promedio $O(1)$, Peor caso $O(n)$ | $O(V)$ |
| **BFS (Busqueda en Anchura)** | Exploracion por capas de vecindad para medir propagacion y contagio desde nodos comprometidos. | $O(V + E)$ | $O(V)$ |
| **DFS (Busqueda en Profundidad)** | Deteccion de ciclos de lavado de activos y trazado de rutas de evasion complejas. | $O(V + E)$ | $O(V)$ (pila de llamadas) |
| **Algoritmo de Dijkstra** | Calculo de rutas de transferencia critica minimizando o ponderando una funcion de costo de evasion. | $O((V + E) \log V)$ con min-heap | $O(V)$ |
| **Union-Find (Disjoint Set Union)** | Agrupacion y seguimiento en tiempo real de componentes conexos sospechosos (*clusters* de fraude). | $O(\alpha(V))$ casi lineal por operacion | $O(V)$ |

---

## 4. Modulo de Inteligencia Artificial (GNN)

Complementando los algoritmos discretos, se integra una red neuronal de grafos (GNN):
* **Arquitectura:** Graph Convolutional Network (GCN) o Graph Attention Network (GAT).
* **Objetivo:** Generar representaciones vectoriales densas (*embeddings*) de cada nodo a partir de su topologia local y atributos transaccionales, clasificando automaticamente cuentas normales frente a cuentas fraudulentas.

---

## 5. Arquitectura del Software en Java

El proyecto se estructura bajo separacion de responsabilidades y programacion orientada a objetos en Java:

```text
CC232-Proyecto-Final/
├── docs/
│   ├── arquitectura.md
│   ├── diagramas-memoria.md
│   └── analisis-complejidad.md
├── src/
│   ├── main/
│   │   └── java/
│   │       └── uni/
│   │           └── cc232/
│   │               ├── Main.java
│   │               ├── model/
│   │               │   ├── Account.java
│   │               │   ├── Transaction.java
│   │               │   └── User.java
│   │               ├── ds/
│   │               │   ├── AdjacencyGraph.java
│   │               │   └── DisjointSetUnion.java
│   │               ├── algorithm/
│   │               │   ├── CycleDetector.java
│   │               │   ├── FraudBFS.java
│   │               │   └── ShortestPathDijkstra.java
│   │               └── ai/
│   │                   └── GraphClassifier.java
│   └── test/
│       └── java/
│           └── uni/
│               └── cc232/
│                   └── GraphAlgorithmsTest.java
├── data/
│   └── transactions_sample.csv
├── .gitignore
└── README.md
```

---

## 6. Requisitos de Ejecucion

* **Lenguaje:** Java 21 (LTS) o superior.
* **Compilador:** `javac` / OpenJDK 21.
* **Control de versiones:** Git con ramas tematicas y convencion Conventional Commits.
