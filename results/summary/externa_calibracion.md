# Carga externa IBM AML: partición de calibración (2022/09/02 12:00)

Generado desde `results/raw/externa_calibracion.csv`. Benchmark simulado por terceros; solo dos cuentas positivas por partición: la precisión y el recall comprueban el flujo y no generalizan.

| Variante | Theta | k | Cuentas | Filas | Aceptadas | Rechazadas | Positivos | Alertas | VP | FP | Precisión | Recall | Pares candidatos | Verificación |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| ACT | 1 | 21 | 347 | 186 | 186 | 0 | 2 | 21 | 2 | 19 | 0.0952 | 1.0000 | 0 | OK |
| SIM | 1 | 21 | 347 | 186 | 186 | 0 | 2 | 21 | 0 | 21 | 0.0000 | 0.0000 | 123 | OK |
| ACT | 2 | 21 | 347 | 186 | 186 | 0 | 2 | 9 | 0 | 9 | 0.0000 | 0.0000 | 0 | OK |
| SIM | 2 | 21 | 347 | 186 | 186 | 0 | 2 | 9 | 0 | 9 | 0.0000 | 0.0000 | 123 | OK |
| ACT | 3 | 21 | 347 | 186 | 186 | 0 | 2 | 2 | 0 | 2 | 0.0000 | 0.0000 | 0 | OK |
| SIM | 3 | 21 | 347 | 186 | 186 | 0 | 2 | 2 | 0 | 2 | 0.0000 | 0.0000 | 123 | OK |

Criterio declarado (el mismo de la campaña): el theta con mayor precisión de ACT; en empate, 2.
Theta recomendado para la evaluación externa: **1**.
