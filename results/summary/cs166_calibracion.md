# Extensión CS166: Jaccard exacto frente a Odd Sketch con respaldo (cs166_calibracion)

Generado desde `results/raw/cs166_calibracion.csv`. Media sobre semillas emparejadas (misma entrada; la semilla del sketch varía). Memoria: bits de la representación de vecindarios.

| Cuentas | Régimen | k sketch | bits | Precisión exacto | Precisión sketch | Δ | Coincidencia top-k | Cambios de orden | Cobertura | MAE | Error máx | Memoria exacto | Memoria sketch | sketch/exacto |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 64 | normal | 32 | 64 | 0.200 | 0.150 | -0.050 | 0.700 [0.500, 0.750] | 2.2 | 0.055 | 0.413 | 0.660 | 14938 | 4083 | 0.27 |
| 64 | normal | 64 | 128 | 0.200 | 0.100 | -0.100 | 0.600 [0.250, 0.750] | 3.4 | 0.012 | 0.362 | 0.496 | 14938 | 8166 | 0.55 |
| 64 | normal | 128 | 256 | 0.200 | 0.200 | 0.000 | 1.000 [1.000, 1.000] | 0.0 | 0.001 | 0.197 | 0.367 | 14938 | 16333 | 1.09 |
| 256 | estructurado | 32 | 64 | 0.463 | 0.225 | -0.238 | 0.725 [0.625, 0.813] | 13.8 | 0.050 | 0.451 | 0.703 | 63130 | 16371 | 0.26 |
| 256 | estructurado | 64 | 128 | 0.463 | 0.288 | -0.175 | 0.613 [0.500, 0.688] | 15.2 | 0.007 | 0.417 | 0.603 | 63130 | 32742 | 0.52 |
| 256 | estructurado | 128 | 256 | 0.463 | 0.438 | -0.025 | 0.950 [0.938, 1.000] | 5.8 | 0.001 | 0.226 | 0.474 | 63130 | 65485 | 1.04 |
| 768 | adversarial | 32 | 64 | 0.263 | 0.083 | -0.179 | 0.813 [0.792, 0.854] | 40.4 | 0.067 | 0.401 | 0.744 | 184064 | 48973 | 0.27 |
| 768 | adversarial | 64 | 128 | 0.263 | 0.117 | -0.146 | 0.825 [0.813, 0.854] | 43.6 | 0.015 | 0.339 | 0.610 | 184064 | 97946 | 0.53 |
| 768 | adversarial | 128 | 256 | 0.263 | 0.250 | -0.012 | 0.921 [0.917, 0.938] | 25.4 | 0.002 | 0.148 | 0.504 | 184064 | 195891 | 1.06 |

## Costo (medias)

| Cuentas | Régimen | k sketch | bits | Pares candidatos | Estimados | Respaldo exacto | Comparaciones Set exacto | Comparaciones Set con sketch | Evaluaciones de hash del sketch |
|---|---|---|---|---|---|---|---|---|---|
| 64 | normal | 32 | 64 | 1140 | 63.0 | 1077.2 | 5619 | 5317 | 14938 |
| 64 | normal | 64 | 128 | 1140 | 14.2 | 1126.0 | 5619 | 5544 | 29875 |
| 64 | normal | 128 | 256 | 1140 | 0.8 | 1139.4 | 5619 | 5615 | 59750 |
| 256 | estructurado | 32 | 64 | 6717 | 338.2 | 6378.6 | 37713 | 35828 | 63130 |
| 256 | estructurado | 64 | 128 | 6717 | 44.4 | 6672.4 | 37713 | 37460 | 126259 |
| 256 | estructurado | 128 | 256 | 6717 | 4.4 | 6712.4 | 37713 | 37687 | 252518 |
| 768 | adversarial | 32 | 64 | 74519 | 4991.2 | 69528.2 | 331186 | 309544 | 184064 |
| 768 | adversarial | 64 | 128 | 74519 | 1115.2 | 73404.2 | 331186 | 326538 | 368128 |
| 768 | adversarial | 128 | 256 | 74519 | 178.0 | 74341.4 | 331186 | 330473 | 736256 |

## Elección de (k, bits)

Criterio declarado: la configuración con menos bits cuyo MAE medio sea <= 0.10; si ninguna lo cumple, la de menor MAE.

| k sketch | bits | MAE medio | Cobertura media | Δ precisión media |
|---|---|---|---|---|
| 32 | 64 | 0.421 | 0.057 | -0.156 |
| 64 | 128 | 0.373 | 0.011 | -0.140 |
| 128 | 256 | 0.189 | 0.001 | -0.012 |

Configuración elegida por el criterio: **k = 128, bits = 256**.
