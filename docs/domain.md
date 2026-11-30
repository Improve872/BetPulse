# Dominio — BetPulse

## Glosario

- **Match:** partida de Dota 2.
- **Fixture:** partido pre-partida (fútbol o NBA); se identifica como `FB:<eventId>` o `BB:<eventId>` de ESPN.
- **Market:** mercado de apuesta (ej. ganador del mapa).
- **Selection:** resultado apostable dentro de un mercado (ej. Radiant).
- **Odds:** cuota decimal.
- **Fair probability:** probabilidad estimada por el modelo, sin margen.
- **Margin:** margen de la casa.
- **Hold:** retención temporal de saldo al apostar.
- **Settlement:** liquidación de una apuesta.
- **Void:** anulación con devolución del stake.
- **Parlay:** apuesta combinada (fuera del MVP).
- **Cashout:** retiro anticipado (fuera del MVP).

## Dinero

- Moneda: PEN de práctica.
- Almacenamiento: `BIGINT` en céntimos.
- Formato de UI: `S/ 1,250.00` con `es-PE`.
- Nunca usar `float`/`double` para dinero.
- Payout: `round_half_up(stake_cents × odds)`.
- Ledger: doble entrada; cada transacción suma cero.
- `wallets.available_cents >= 0`, `wallets.held_cents >= 0`.

## Cuotas y probabilidad

- Cuota decimal con 3 decimales.
- Probabilidad con 8 decimales.
- Margen configurable (inicial: 6%).
- Fórmula: `odds = 1 / (p × (1 + margin))`.
- La suma de probabilidades implícitas puede superar 1; ese exceso es el margen.
- El cliente envía `marketVersion` y `expectedOdds`; el servidor valida.
- Si la cuota cambió o el mercado está suspendido, se rechaza la apuesta.

### Modelo pre-partida

- Elo/Glicko desde OpenDota.
- Ajuste por draft, lado y forma reciente.
- `P(Radiant) = 1 / (1 + 10^((R_Dire - R_Radiant)/400))`.

### Modelo pre-partida de fútbol (M8b)

- Poisson por equipo con goles esperados `λ` calculados desde la tabla real de
  ESPN: media de liga × fortaleza ofensiva × fortaleza defensiva del rival.
- Fortalezas suavizadas hacia la media de la liga (`shrinkage-games`, 6 por
  defecto) y ventaja de local configurable (10%).
- `1X2` se calcula sobre la matriz de marcadores; `TOTAL_GOALS` compara la línea
  con `P(goles local + goles visitante > línea)`.
- Mismo margen (6%) y misma fórmula de cuota. Si no hay tabla, se usan equipos
  neutros y la media de la liga; no se inventan fortalezas.

### Modelo pre-partida de NBA (M8c)

- Marcador alto y continuo: no se usa Poisson. Los puntos esperados salen de la
  media de la liga y de las fortalezas ofensiva/defensiva de la tabla de ESPN.
- `P(local gana) = Φ((puntos_local − puntos_visitante) / 12)`; el total sigue
  una normal con desviación 18 y se compara con la línea.
- Ventaja de local configurable (2%). Sin empate: `HOME`/`AWAY`.
- Mismo margen (6%) y redondeo de cuota a 3 decimales. Sin tabla, media de liga
  y equipos neutros.

### Modelo en vivo

- Regresión logística con:
  - diferencia de oro;
  - diferencia de XP;
  - diferencia de kills;
  - torres;
  - racks;
  - Roshan;
  - tiempo de juego;
  - draft.
- Se recalcula con cada evento relevante y con un tick periódico.
- Un kill no cambia la cuota por sí solo: cambia el estado (oro, XP, kills, objetivos).
- La cuota se versiona y se publica por SSE.

## Mercados del MVP

| Mercado | Regla de liquidación |
|---|---|
| Ganador del mapa | Gana el equipo con `win_team` / ancient destruido |
| Total de kills O/U | Suma final de kills de ambos equipos |
| Hándicap de kills | Diferencia final de kills |
| Primera sangre | Primer kill del mapa |
| Primera torre | Primera torre destruida |
| Siguiente Roshan | Próximo Roshan muerto tras abrir el mercado |
| Duración O/U | Tiempo de juego al destruirse el ancient |

Recomendación: usar líneas `.5` para evitar empates/push en el MVP. Si se usa línea entera y el resultado coincide exactamente, el mercado se anula (void).

### Mercados pre-partida de fútbol (M8b)

| Mercado | Selecciones | Regla de liquidación |
|---|---|---|
| `MATCH_RESULT_1X2` | `HOME`, `DRAW`, `AWAY` | Marcador final; el empate gana `DRAW` |
| `TOTAL_GOALS` | `OVER`, `UNDER` | Suma final de goles contra la línea `.5` |

- Los fixtures se identifican como `FB:<eventId>` y `markets.sport = 'SOCCER'`.
- Los mercados se abren al publicarse el fixture y se cierran en el kickoff.
- No hay apuestas en vivo de fútbol: una apuesta después del kickoff se
  rechaza con `MATCH_STARTED` aunque el mercado siga `OPEN`.
- Partido postponido, cancelado o abandonado: `VOID` y reembolso.
- Sin resultado de ESPN tras `result-void-after` (12 h): `VOID` y reembolso.

### Mercados pre-partida de NBA (M8c)

| Mercado | Selecciones | Regla de liquidación |
|---|---|---|
| `MATCH_RESULT_2WAY` | `HOME`, `AWAY` | Marcador final; la prórroga cuenta |
| `TOTAL_POINTS` | `OVER`, `UNDER` | Suma final de puntos contra la línea `.5` |

- `match_id = 'BB:<eventId>'` y `markets.sport = 'BASKETBALL'`.
- Sin empate: un marcador igualado anula el mercado por precaución.
- Mismas reglas de cierre en el kickoff, guarda `MATCH_STARTED` y void.

## Ciclo de vida de un mercado

Estados:

- `SCHEDULED`: creado, aún no abierto.
- `OPEN`: acepta apuestas.
- `SUSPENDED`: no acepta apuestas temporalmente.
- `CLOSED`: no acepta apuestas; esperando liquidación.
- `SETTLED`: liquidado.
- `VOID`: anulado.

Reglas:

- Se abre al publicar cuotas.
- Se suspende ante kill, torre, Roshan, pausa, lag o fin de partida.
- Se reabre tras recalcular y aplicar un debounce (2–3 s).
- Se cierra al terminar el partido o cuando el resultado ya es determinista.
- `CLOSED` no se reabre; espera liquidación o anulación.
- Se liquida una sola vez.

> M3b: las líneas de `TOTAL_KILLS`, `KILL_HANDICAP` y `DURATION` se fijan al crear el mercado y se guardan en `markets.line`. Las fórmulas y límites están en ADR-024.

> M2b: `FIRST_BLOOD`, `FIRST_TOWER` y `NEXT_ROSHAN` solo existen en partidas GSI. Usan cuotas fijas 50/50 con margen del 6% y se cierran cuando llega el evento. Roshan solo está disponible en modo espectador (ADR-031).

> Admin: suspender/reanudar exige motivo y se audita. Un override de cuota sube `markets.version`, inserta `odds_history` con `source=ADMIN_OVERRIDE` y audita `MARKET_OVERRIDE` (ADR-033).

## Ciclo de vida de una apuesta

Estados:

- `PLACED`: aceptada y con hold.
- `WON`: liquidada a favor.
- `LOST`: liquidada en contra.
- `VOID`: anulada y reembolsada.
- `NEEDS_REVIEW`: discrepancia o caso dudoso.
- `CASHED_OUT`: futuro, fuera del MVP.

Reglas:

- Se crea con `idempotency_key`.
- Se guarda `market_version` y `odds_accepted`.
- Se retiene el stake al aceptar.
- Se liquida exactly-once.
- El payout se acredita al wallet.

## Wallet y ledger

Cuentas:

- `USER_AVAILABLE`: saldo disponible del usuario.
- `USER_HELD`: saldo retenido por apuestas.
- `HOUSE`: contraparte de la casa.
- `HOUSE_REVENUE`: margen/ganancia.
- `PENDING_PAYOUT`: payouts pendientes.
- `EXTERNAL`: depósitos/retiros simulados.

Operaciones:

- Depósito demo: `EXTERNAL` → `USER_AVAILABLE`.
- Apuesta: `USER_AVAILABLE` → `USER_HELD`.
- Apuesta ganada: `USER_HELD` → `USER_AVAILABLE` (stake + payout) y `HOUSE` por la parte correspondiente.
- Apuesta perdida: `USER_HELD` → `HOUSE`.
- Void: `USER_HELD` → `USER_AVAILABLE`.
- Retiro demo: `USER_AVAILABLE` → `EXTERNAL`.

Reglas:

- Cada transacción suma cero.
- Idempotencia en depósitos, retiros y apuestas.
- No se permite saldo disponible negativo.
- No se permite retirar saldo retenido.
- Conciliación periódica ledger vs saldos.

## Suspensión

Suspender mercados ante:

- kill;
- torre destruida;
- Roshan;
- pausa;
- lag del feed;
- draft;
- fin de partida;
- discrepancia de datos;
- exposición excedida.

La suspensión debe ser visible en la UI con motivo y hora.

## Partida propia (GSI)

- El colector envía snapshots a 1 Hz y eventos deduplicados por `matchId:tipo:clock:playerIds`.
- `clock_time` es el reloj canónico de la partida; `game_time` solo es referencia.
- Espectador: `playersScope=FULL`, 10 jugadores y Roshan disponible.
- Bots: `playersScope=LOCAL`, solo el jugador local, sin edificios rivales ni Roshan.
- La partida GSI se fusiona en el lobby con `source=GSI` y gana sobre OpenDota si coincide `match_id`.
- `POST_GAME` deja de ser `live` y genera `match_results` con `source=GSI`.
- Mercados `practice=true` (bots) tienen stake máximo reducido.
- `GET /api/matches/{id}/stream` emite `match` en cada snapshot y `heartbeat` cada 15 s.
- Los eventos críticos suspenden mercados 3 s con `EVENT_SUSPENSION`; la pausa usa `MATCH_PAUSED`.
- Si una partida desaparece del feed, sus mercados se cierran tras `close-grace` (120 s).

## Liquidación

Fuente de verdad:

- GSI para el estado final de la partida propia (espectando o bots).
- OpenDota para verificación cuando exista `match_id` y la partida no sea local.
- Si hay discrepancia: `NEEDS_REVIEW` y decisión admin.
- En partidas locales no hay verificación externa: se usa `match_results.source=GSI`.

Resultado por mercado (`market_results`):

- Un resultado por mercado (`market_id` único): `SETTLED` con selección ganadora o `VOID`.
- `MATCH_WINNER` usa `radiant_win`; `TOTAL_KILLS` compara kills totales; `KILL_HANDICAP` compara `radiantKills - direKills`; `DURATION` compara minutos jugados.
- Sin resultado válido, línea ausente o partido `VOID`: mercado `VOID`.
- Un mercado resuelto pasa a `SETTLED`/`VOID` y no se reabre.
- Fútbol (M8b): `1X2` usa `sport_results.winner`; `TOTAL_GOALS` compara goles
  totales con la línea. NBA (M8c): `MATCH_RESULT_2WAY` usa el ganador y
  `TOTAL_POINTS` la suma de puntos; la prórroga cuenta. `sport_results` es la
  única entrada de resultados pre-partida; el settlement no consulta ESPN.

Reglas:

- Una sola liquidación por apuesta (`settlements.bet_id` es clave primaria).
- Payout calculado con la cuota aceptada, no con la cuota final.
- Gana: `USER_HELD -stake`, `USER_AVAILABLE +payout`, `HOUSE -(payout - stake)`.
- Pierde: `USER_HELD -stake`, `HOUSE +stake`.
- Void: `USER_HELD -stake`, `USER_AVAILABLE +stake`.
- Si el partido se abandona o no hay resultado válido: void y reembolso.
- Si no hay primera sangre, primera torre o próximo Roshan: void.
- Si el feed se corta antes del final: `NEEDS_REVIEW` o void según evidencia.
- El admin puede anular una apuesta `PLACED` o `NEEDS_REVIEW` con motivo; se reembolsa y se audita.
- Auditoría de cada liquidación y ajuste en `audit_logs` (append-only).

## Invariantes

- `wallets.available_cents >= 0`.
- `wallets.held_cents >= 0`.
- `ledger_entries` suma cero por transacción.
- `bets` unique `(user_id, idempotency_key)`.
- `settlements` unique `bet_id`.
- `market_results` unique `(market_id)`.
- `game_snapshots` unique `(snapshot_id)`.
- `game_events` unique `(match_id, event_id)`.
- `markets.source` en `OPENDOTA`/`GSI`/`ESPN`/`SPORTSTATS`; `markets.practice` solo para partidas locales.
- `markets.sport` en `DOTA`/`SOCCER`/`BASKETBALL`/`DOTA_SERIES`; el lobby solo lista `DOTA`.
- `sport_results` unique `match_id`; `READY` exige marcador y ganador.
- `odds_history` append-only.
- `audit_logs` append-only.

## Escenarios de aceptación

1. Registro → depósito demo → saldo visible.
2. Apuesta con saldo suficiente → hold y apuesta `PLACED`.
3. Apuesta con saldo insuficiente → rechazo sin cambios.
4. Doble clic en apostar → una sola apuesta.
5. Cuota cambia entre clic y aceptación → rechazo con cuota nueva.
6. Mercado suspendido → rechazo.
7. Kill en el partido → cuota se recalcula y versiona.
8. Feed atrasado → mercados suspendidos.
9. Partido termina → apuestas liquidadas una sola vez.
10. Apuesta ganadora → payout acreditado.
11. Apuesta perdedora → stake a la casa.
12. Void → stake reembolsado.
13. Admin cambia cuota → auditoría con motivo.
14. Intento de ver apuesta de otro usuario → denegado.
15. Reinicio del backend → ledger y apuestas consistentes.


## Series competitivas Dota (M3c)

`DOTA_SERIES` distingue series `DS:<code>` de mapas `DOTA`. SportStatsAPI aporta equipos, BO, horario y resultados. Mercado `SERIES_WINNER` HOME/AWAY en BO1/3/5; BO2 sin mercado. Elo de series cronológico, prior 1500 y K=32; exige un resultado válido por equipo. No usa el rating como probabilidad de mapa. Margen global, cuotas con tres decimales y probabilidad con ocho.

El primer horario observado nunca se retrasa para aceptar apuestas. Cambio de participantes, formato o reprogramación después de abrir: void. WO, cancelación, aplazamiento o abandono: void. Final exige marcador completo y ganador coincidente; sin resultado en 48 h: void. CLOSED no se reabre. `sport_results` alimenta el resolver de mercados y settlement existente. La aceptación verifica horario, estado NS y actualización del proveedor menor a dos horas.
