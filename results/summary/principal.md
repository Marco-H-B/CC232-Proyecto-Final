# Comparación principal: ACT frente a ACT + Jaccard exacto (SIM)

Generado con `bash benchmark.sh --profile principal` y `java -cp out Main summarize` desde `results/raw/principal.csv`. Media sobre las semillas de evaluación, con [mínimo, máximo].
Δ = precisión SIM − precisión ACT emparejada por semilla.

| Cuentas | Régimen | k | Precisión ACT | Precisión SIM | Δ media | SIM>ACT / = / < | Recall ACT | Recall SIM | FP ACT | FP SIM |
|---|---|---|---|---|---|---|---|---|---|---|
| 64 | normal | 4 | 0.100 [0.000, 0.250] | 0.150 [0.000, 0.500] | 0.050 | 1 / 4 / 0 | 0.067 | 0.100 | 3.6 | 3.4 |
| 64 | estructurado | 4 | 0.250 [0.000, 0.500] | 0.300 [0.000, 0.750] | 0.050 | 1 / 4 / 0 | 0.167 | 0.200 | 3.0 | 2.8 |
| 64 | adversarial | 4 | 0.050 [0.000, 0.250] | 0.050 [0.000, 0.250] | 0.000 | 1 / 3 / 1 | 0.033 | 0.033 | 3.8 | 3.8 |
| 256 | normal | 16 | 0.063 [0.000, 0.125] | 0.063 [0.000, 0.125] | 0.000 | 0 / 5 / 0 | 0.042 | 0.042 | 15.0 | 15.0 |
| 256 | estructurado | 16 | 0.150 [0.063, 0.250] | 0.313 [0.250, 0.438] | 0.163 | 5 / 0 / 0 | 0.100 | 0.208 | 13.6 | 11.0 |
| 256 | adversarial | 16 | 0.063 [0.000, 0.188] | 0.213 [0.125, 0.313] | 0.150 | 5 / 0 / 0 | 0.042 | 0.142 | 15.0 | 12.6 |
| 768 | normal | 48 | 0.046 [0.000, 0.104] | 0.063 [0.000, 0.125] | 0.017 | 3 / 2 / 0 | 0.031 | 0.042 | 45.8 | 45.0 |
| 768 | estructurado | 48 | 0.158 [0.125, 0.250] | 0.421 [0.375, 0.458] | 0.263 | 5 / 0 / 0 | 0.106 | 0.281 | 40.4 | 27.8 |
| 768 | adversarial | 48 | 0.071 [0.021, 0.104] | 0.263 [0.208, 0.313] | 0.192 | 5 / 0 / 0 | 0.047 | 0.175 | 44.6 | 35.4 |

## Costo en conteos de operaciones (medias)

| Cuentas | Régimen | Sondeos hash (ingesta) | Copias ledger | Comparaciones heap | Pares candidatos | Pasos candidatos | Comparaciones Set hash | Comparaciones Set AVL | AVL / hash | Alertas iguales hash/AVL |
|---|---|---|---|---|---|---|---|---|---|---|
| 64 | normal | 2909 | 255 | 149 | 1125 | 3840 | 5639 | 23980 | 4.25 | 5/5 |
| 64 | estructurado | 2907 | 255 | 150 | 1127 | 3824 | 5696 | 23844 | 4.19 | 5/5 |
| 64 | adversarial | 2881 | 255 | 145 | 1478 | 4988 | 4918 | 12662 | 2.57 | 5/5 |
| 256 | normal | 11338 | 1023 | 682 | 6716 | 17025 | 38035 | 164112 | 4.31 | 5/5 |
| 256 | estructurado | 11398 | 1023 | 681 | 6627 | 16906 | 37384 | 161214 | 4.31 | 5/5 |
| 256 | adversarial | 11399 | 1023 | 670 | 15934 | 49014 | 62974 | 225315 | 3.58 | 5/5 |
| 768 | normal | 32453 | 4095 | 2238 | 22348 | 52544 | 132240 | 563865 | 4.26 | 5/5 |
| 768 | estructurado | 32483 | 4095 | 2242 | 21931 | 52052 | 128519 | 547477 | 4.26 | 5/5 |
| 768 | adversarial | 32814 | 4095 | 2198 | 73710 | 187842 | 322696 | 1343580 | 4.16 | 5/5 |

Filas: 90. Filas con estado distinto de OK: 0.
