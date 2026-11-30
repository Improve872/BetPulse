# Registro de decisiones

Formato: contexto → decisión → consecuencias. Actualizar cuando cambie una decisión.

## Índice

- **Infra:** 001 local-first · 014 colector separado · 015 Docker solo PostgreSQL · 016 sin LAN
- **Stack:** 002 Java + Spring Boot · 003 Next.js · 004 PostgreSQL + céntimos · 005 SSE · 013 monolito modular
- **Producto:** 007 fuente híbrida · 008 motor de cuotas · 009 PEN ficticio · 010 ES/EN · 011 streaming · 012 sin parlays · 019 lobby
- **Seguridad y datos:** 006 sesión + CSRF · 017 fixtures reales sin simulación
- **Entorno:** 018 backend en 8081
- **Hitos:** 020 M1 identidad/wallet · 021 M2a catálogo/SSE · 022 M3a mercado ganador · 023 M2b diferido · 024 M3b mercados · 025 M4 apuestas
- **Proceso:** 026 estado en `STATUS.md` y una sesión por hito

## ADR-001 — Local-first en una sola PC

**Estado:** aceptada (2026-10-25)

**Contexto:** el proyecto se desarrolla en una PC con 16 GB y se presentará en una laptop.

**Decisión:** desarrollar y ejecutar todo en `localhost`; sin LAN ni nube en la primera etapa.

**Consecuencias:** Docker solo para PostgreSQL; backend, frontend y colector nativos. La portabilidad se resuelve al final.

## ADR-002 — Java 21 + Spring Boot 3 + Maven

**Estado:** aceptada

**Contexto:** el desarrollador tiene mayor fortaleza en Java.

**Decisión:** backend en Java 21 con Spring Boot y Maven.

**Consecuencias:** monolito modular; JPA para CRUD y JdbcTemplate para consultas críticas de ledger.

## ADR-003 — Next.js + React + TypeScript

**Estado:** aceptada

**Contexto:** se requiere una UI tipo casa de apuestas, con i18n y actualizaciones en vivo.

**Decisión:** frontend en Next.js con TypeScript, Tailwind y shadcn/ui.

**Consecuencias:** Next.js hace proxy de `/api` al backend en desarrollo para evitar CORS y compartir cookies.

## ADR-004 — PostgreSQL + Flyway y dinero en céntimos

**Estado:** aceptada

**Contexto:** el dominio financiero exige exactitud y constraints.

**Decisión:** PostgreSQL; montos en `BIGINT` de céntimos; odds `NUMERIC(8,3)`; probabilidad `NUMERIC(9,8)`.

**Consecuencias:** nunca usar `float`/`double` para dinero. Migraciones solo con Flyway.

## ADR-005 — SSE para tiempo real

**Estado:** aceptada

**Contexto:** el feed de marcador, cuotas y apuestas es unidireccional.

**Decisión:** SSE con `SseEmitter`.

**Consecuencias:** reconexión simple y compatible con proxies. WebSocket solo si se añade chat/presencia.

## ADR-006 — Autenticación por sesión + CSRF

**Estado:** aceptada

**Contexto:** SPA con backend propio y panel admin.

**Decisión:** cookies HttpOnly + CSRF; roles USER, TRADER, ADMIN, AUDITOR.

**Consecuencias:** no guardar JWT en localStorage. Same-origin vía proxy.

## ADR-007 — Fuente híbrida GSI + OpenDota

**Estado:** aceptada

**Contexto:** GSI solo entrega datos del partido espectado; OpenDota no da eventos por segundo.

**Decisión:** GSI para el partido espectado; OpenDota para catálogo, partidos secundarios, pre-partida y verificación.

**Consecuencias:** cada mercado conoce fuente, delay y confianza; suspender si el feed se atrasa. El partido GSI es el principal de la demo.

## ADR-008 — Motor de cuotas propio

**Estado:** aceptada

**Contexto:** consumir cuotas de terceros no demuestra el nivel de ingeniería buscado.

**Decisión:** calcular probabilidades, margen y cuotas en el backend.

**Consecuencias:** modelo pre-partida (Elo) + en vivo (logística) + versionado + historial auditable. No se busca precisión comercial, sino consistencia y calibración.

## ADR-009 — PEN ficticio

**Estado:** aceptada

**Contexto:** el proyecto es académico y no debe operar con dinero real.

**Decisión:** saldo ficticio en soles peruanos, formato `S/`, badge “Modo demo”.

**Consecuencias:** ledger en céntimos; depósitos/retiros simulados; sin datos de tarjetas reales.

**Actualización (2026-11-04):** ADR-037 retira de la UI el badge “Modo demo” y el término “saldo ficticio”. El ledger y la moneda de práctica se mantienen.

## ADR-010 — Español por defecto + ES/EN

**Estado:** aceptada

**Contexto:** presentación en Perú y deseo de un producto profesional.

**Decisión:** UI en español con selector de inglés.

**Consecuencias:** i18n desde el inicio; el admin puede quedar solo en español al principio.

## ADR-011 — Streaming oficial embebido

**Estado:** aceptada

**Contexto:** el streaming suma valor de producto.

**Decisión:** iframes de Twitch/YouTube administrados desde el admin.

**Consecuencias:** CSP `frame-src`, allowlist de dominios, fallback offline y sin re-transmisión.

## ADR-012 — Sin parlays/cashout en el MVP

**Estado:** aceptada

**Contexto:** combinadas y cashout multiplican la complejidad de liquidación y riesgo.

**Decisión:** dejarlos fuera del MVP y documentarlos como trabajo futuro.

**Consecuencias:** solo apuestas simples al inicio.

## ADR-013 — Monolito modular

**Estado:** aceptada

**Contexto:** un solo desarrollador y necesidad de consistencia transaccional.

**Decisión:** un backend con módulos por dominio.

**Consecuencias:** límites de paquetes y tests de arquitectura; extracción futura solo si hace falta.

## ADR-014 — Colector GSI separado

**Estado:** aceptada

**Contexto:** GSI envía datos a `localhost` en la máquina de Dota 2.

**Decisión:** JAR Java independiente que corre junto a Dota 2.

**Consecuencias:** contrato HTTP/JSON con el backend; spool local si el backend cae.

## ADR-015 — Docker para PostgreSQL, nativo para el resto

**Estado:** aceptada

**Contexto:** 16 GB de RAM y necesidad de iterar rápido.

**Decisión:** Docker solo para PostgreSQL en desarrollo; backend/frontend/colector nativos.

**Consecuencias:** menor consumo y arranque más rápido. Empaquetado completo para la laptop al final.

## ADR-016 — Sin LAN inicial ni dependencia de otra PC

**Estado:** aceptada

**Contexto:** el proyecto se desarrolla en la PC del desarrollador y se presentará en una laptop.

**Decisión:** no depender de una red de aula ni de otra máquina.

**Consecuencias:** toda la demo corre en una sola máquina. Si se requiere otra, se empaqueta y se prueba antes.

## ADR-017 — Fixtures reales, sin simulación en el producto

**Estado:** aceptada

**Contexto:** se necesita testear sin fingir que el producto está simulado.

**Decisión:** usar payloads reales capturados de GSI como fixtures de test; la demo usa datos reales.

**Consecuencias:** los tests son deterministas y el producto no contiene un modo simulado.

## ADR-018 — Backend de desarrollo en el puerto 8081

**Estado:** aceptada (2026-10-25)

**Contexto:** Jenkins ya ocupa el puerto `8080` en la PC de desarrollo.

**Decisión:** usar `8081` como puerto por defecto del backend en desarrollo, configurable con `SERVER_PORT`.

**Consecuencias:** el proxy de Next.js apunta a `http://127.0.0.1:8081`; en otra máquina se puede volver a `8080` sin cambiar código. El colector GSI sigue en `3001`.

## ADR-019 — Lobby visual light-first con datos reales

**Estado:** aceptada (2026-10-25)

**Contexto:** la primera home era editorial y no se leía como casa de apuestas; el usuario pidió una UI limpia, login arriba a la derecha y enfoque multi-juego.

**Decisión:** rediseñar el lobby con tema claro, header navy, acento naranja, ticker de partidas en vivo, filtros, cards, bet slip y modales. Dota 2 activo y CS2/LoL/Valorant como “Pronto”. Consumir OpenDota real; sin cuotas falsas. Sin franja “DEMO”: el aviso visible de saldo ficticio queda como línea legal discreta en el footer. Login/registro es UI, sin autenticación simulada.

**Consecuencias:** el frontend no inventa partidas ni cuotas; los mercados muestran “Mercados no publicados” hasta que exista motor. El login se conectará a identidad en M2. Esta decisión sustituye el badge “Modo demo” de ADR-009 por el aviso legal del footer, manteniendo el requisito de aviso visible.

**Actualización (2026-10-27):** ADR-022 implementó el M3a; las partidas en vivo ya publican el mercado `MATCH_WINNER` con cuotas propias. Se mantiene la regla de no inventar partidas ni cuotas.

**Actualización (2026-11-03):** ADR-035 sustituye el lobby light-first y la ausencia de chip DEMO para las rutas de arena. Wallet, apuestas y admin conservan superficies claras.

**Actualización (2026-11-04):** ADR-037 elimina el aviso legal de saldo ficticio del footer y de la billetera; el footer queda solo con el copyright.

## ADR-020 — Identidad y wallet base de M1

**Estado:** aceptada (2026-10-26)

**Contexto:** M1 necesita autenticación por sesión con CSRF y un ledger de doble entrada verificable antes de construir apuestas.

**Decisión:**

- Sesión con cookie `HttpOnly` y CSRF ligado a sesión; el SPA obtiene el token y el nombre del header en `GET /api/auth/csrf` y lo envía en `X-CSRF-TOKEN` (default de `HttpSessionCsrfTokenRepository`). Login, registro y logout también exigen CSRF.
- Contraseñas con BCrypt costo 12. Admin sembrado por configuración (`ADMIN_EMAIL`/`ADMIN_PASSWORD`), sin registro público de admin.
- Wallet y ledger con SQL explícito (`JdbcTemplate`), `SELECT ... FOR UPDATE` sobre el wallet e idempotencia en `idempotency_keys`.
- PostgreSQL garantiza invariantes con triggers: cada transacción suma cero, `ledger_entries` es append-only y `ledger_accounts.balance_cents` se actualiza desde los asientos.
- Cada usuario recibe wallet y cuentas `USER_AVAILABLE`/`USER_HELD` al registrarse.

**Consecuencias:** el saldo materializado del wallet se puede conciliar contra el ledger; depósitos y retiros repetidos con la misma `Idempotency-Key` devuelven la misma respuesta. El costo BCrypt 12 hace más lentos los tests de auth, aceptable para el volumen del proyecto. La sesión vive en memoria (`HttpSession`); al reiniciar el backend se cierran las sesiones, aceptable en local-first.

## ADR-021 — Catálogo OpenDota en backend + SSE de lobby (M2a)

**Estado:** aceptada (2026-10-26)

**Contexto:** el lobby consulta OpenDota directamente desde Next.js. M2 requiere una única fuente de catálogo, estado en vivo y un canal SSE, pero la captura GSI sigue pendiente.

**Decisión:**

- El backend es la única fuente del catálogo: poller de OpenDota (`/live`, `/proMatches`) con caché en memoria, timeout de 7 s, intervalo base de 30 s y backoff exponencial de 30 s a 5 min.
- La API pública es `GET /api/catalog/lobby`; devuelve el mismo contrato que consume el frontend (`live`, `recent`, `updatedAt`, `feed`).
- SSE público en `GET /api/live/stream`: evento `lobby` con el snapshot y `heartbeat` cada 15 s. Al conectar se envía el snapshot actual.
- La salud del feed (`STARTING`, `LIVE`, `DEGRADED`, `STALE`, `DOWN`) viaja en la respuesta y se muestra en la UI.
- Persistencia de snapshots/eventos, `/internal/ingest` con HMAC y proyector de estado quedan para M2b, cuando existan payloads GSI reales. El catálogo OpenDota no se persiste todavía.

**Consecuencias:** el frontend deja de llamar OpenDota; puede renderizar el lobby desde el backend y actualizarlo por SSE. Si OpenDota falla, se conserva el último snapshot y la UI marca el feed degradado o atrasado. La caché se pierde al reiniciar el backend y se reconstruye con el primer poll. El poller vive en `CatalogScheduler` y se puede desactivar con `betpulse.opendota.scheduler-enabled=false`; los tests de integración lo desactivan para no depender de la red.

## ADR-022 - Mercado ganador en vivo y motor de cuotas M3a

**Estado:** aceptada (2026-10-26)

**Contexto:** OpenDota `/proMatches` devuelve partidos terminados y `/live` no ofrece un calendario futuro; por eso el modelo pre-partida con Elo no tiene una fuente de partidos programados en M3. Para avanzar sin GSI y sin inventar datos, M3a empieza por cuotas en vivo calculadas con el marcador y el tiempo reales de OpenDota.

**Decisión:**

- Crear un mercado `MATCH_WINNER` (Ganador del mapa) por cada partida en vivo, con selecciones `RADIANT` y `DIRE`; se persiste en `markets`, `selections` y `odds_history` (V3).
- Probabilidad base: `z = 0.20 * (killsRadiant - killsDire) * (0.6 + 0.4 * progreso)`, con `progreso = clamp(gameTime / 2400, 0.15, 1)`; `P(Radiant) = 1 / (1 + e^-z)`. Se limita a `[0.08, 0.92]` para que ambas cuotas decimales sean mayores que 1.
- Cuota: `odds = 1 / (p * (1 + margen))`, margen inicial 6%, redondeada a 3 decimales; probabilidad a 8 decimales.
- La versión del mercado sube solo cuando cambia alguna cuota redondeada; cada cambio inserta filas en `odds_history` (append-only).
- El mercado se suspende con motivo `FEED_STALE` o `FEED_DOWN` cuando la salud del catálogo no es confiable; se reabre al recuperarse el feed. Si la partida deja de estar en vivo, el mercado pasa a `CLOSED`; todavía no hay liquidación (M5).
- API pública: `GET /api/markets/live`; SSE: evento `markets` en `GET /api/live/stream`. El frontend muestra cuotas y estado, pero el botón de apostar sigue deshabilitado hasta M4.

**Consecuencias:** M3a entrega cuotas propias, versionadas y auditables sobre datos reales sin depender de GSI. Quedan para M3b/M3c: modelo pre-partida con Elo cuando exista calendario, mercados de kills/duración/hándicap, features de oro/XP y regresión logística en vivo, y persistencia del catálogo. La fórmula es una línea base transparente, no una promesa de precisión.

## ADR-023 — M2b diferido hasta contar con payloads GSI reales

**Estado:** aceptada (2026-10-27)

**Contexto:** M2b necesita fixtures de GSI reales para implementar y probar la ingesta sin simular datos. La captura sigue pendiente y no debe bloquear el resto del desarrollo.

**Decisión:** dejar M0 abierto solo por la captura y M2b diferido hasta disponer de payloads reales. El desarrollo continúa con los hitos que puedan usar OpenDota: M3a quedó cerrado funcionalmente y el siguiente alcance se decide entre M3b y M4.

**Consecuencias:** no habrá ingesta GSI, snapshots ni SSE por partido hasta cerrar la captura. El catálogo y las cuotas en vivo dependen de OpenDota y el mercado GSI seguirá fuera de la demo hasta M2b. M2b no se considera cerrado y debe retomarse antes de la demo final.

## ADR-024 — Mercados M3b calculables con OpenDota

**Estado:** aceptada (2026-10-27)

**Contexto:** M2b sigue diferido. OpenDota `/live` entrega kills por equipo y tiempo de juego, pero no eventos como primera sangre, primera torre o siguiente Roshan. M3b debe aportar más mercados sin inventar datos.

**Decisión:**

- Publicar por partida en vivo cuatro mercados: `MATCH_WINNER`, `TOTAL_KILLS`, `KILL_HANDICAP` y `DURATION`.
- Las líneas se fijan al crear el mercado y se guardan en `markets.line`; no cambian durante la vida del mercado.
- `TOTAL_KILLS`: línea basada en kills actuales más kills esperados al ritmo de 1.2 kills/min, redondeada a `.5`. Probabilidad de `OVER` por supervivencia de Poisson del kills restantes.
- `KILL_HANDICAP`: línea móvil solo en su creación, `diferencia actual + 0.5`; se publica como `RADIANT`/`DIRE`. Probabilidad normal sobre la diferencia final con desviación proporcional a la raíz del tiempo restante.
- `DURATION`: línea `max(40.5 min, minuto actual + 5.5)`, redondeada a `.5`. Probabilidad de `OVER` con supervivencia exponencial y media restante `max(5, 45 - minuto actual)`.
- Todos los mercados aplican el mismo margen del 6% y los límites de probabilidad `[0.08, 0.92]`.
- Un mercado `CLOSED`, `SETTLED` o `VOID` no se reabre. `TOTAL_KILLS` y `DURATION` se cierran cuando el resultado ya es determinista y todavía no hay apuestas que deban liquidarse.
- Primera sangre, primera torre y siguiente Roshan quedan para M2b/M5 porque requieren eventos GSI.

**Consecuencias:** M3b ofrece cuatro mercados en vivo con datos reales y fórmulas transparentes. Las cuotas no pretenden precisión comercial. Los mercados que dependen de eventos quedan fuera hasta que exista GSI.

## ADR-025 — Apuestas simples y holds en M4

**Estado:** aceptada (2026-10-27)

**Contexto:** M3a/M3b ya publican mercados versionados. M4 debe permitir apostar sin permitir doble gasto, cuotas obsoletas ni duplicados.

**Decisión:**

- Una apuesta simple referencia un mercado, una selección, stake, `marketVersion` y `expectedOdds`.
- El cliente envía `Idempotency-Key`; `bets` tiene `UNIQUE (user_id, idempotency_key)` y guarda un hash del request.
- El servidor valida mercado `OPEN`, versión, cuota esperada, selección, stake y payout máximo.
- El stake se retiene con el ledger existente (`USER_AVAILABLE` → `USER_HELD`) en la misma transacción que crea la apuesta.
- Límites iniciales: stake entre S/ 1.00 y S/ 1,000.00; payout potencial máximo S/ 10,000.00.
- La apuesta nace `PLACED` y guarda una fila inicial en `bet_status_history`. La liquidación queda para M5; M4 no acredita ganancias.
- API autenticada: `POST /api/bets`, `GET /api/bets` y `GET /api/bets/{id}`. El historial siempre filtra por el usuario de la sesión.

**Consecuencias:** el flujo monetario de apuesta queda cerrado hasta el hold. El replay idempotente devuelve la misma apuesta y no vuelve a retener saldo. Las apuestas quedan abiertas hasta M5.

## ADR-026 — Estado en `STATUS.md` y una sesión por hito

**Estado:** aceptada (2026-10-28)

**Contexto:** el proyecto se desarrolla con agentes que reciben `AGENTS.md` en cada turno y reenvían todo el historial de la conversación. Tener el estado repetido en `AGENTS.md`, `README.md`, `plan.md` y `STATUS.md` produjo ya descripciones divergentes del mismo hito. Un hilo largo degrada el contexto: el agente arrastra afirmaciones obsoletas que compiten con las vigentes.

**Decisión:**

- `docs/STATUS.md` es la única fuente de verdad del estado, escrita en presente: hito actual, estado del sistema, bloqueos, próxima acción.
- `AGENTS.md` solo contiene guardarraíles que deben sobrevivir a cada turno (proyecto, no negociables, invariantes, comandos, flujo) y punteros. No repite alcance, stack, arquitectura ni estado.
- El histórico de hitos cerrados vive en `docs/milestones/` y no se lee al inicio de una sesión.
- `docs/decisions.md` se consulta por ADR concreto, no completo.
- Una sesión de agente por hito. Al cerrar: tests verdes → commit → actualizar `STATUS.md` → cerrar la sesión.
- Un hito bloqueado por el entorno se documenta en una línea con su causa y lo que lo desbloquearía, sin entrar en "Próxima acción" salvo que sea accionable de inmediato.

**Consecuencias:** el arranque de una sesión cuesta un documento en lugar de seis. El estado no puede divergir porque solo existe en un sitio. Se pierde la comodidad del historial de chat, que se sustituye por `STATUS.md` y `docs/milestones/`. La disciplina de commit antes de cerrar pasa a ser parte de la Definition of Done.


## ADR-027 - Feed competitivo sin GSI y resolucion de resultados

**Estado:** aceptada (2026-11-01)

**Contexto:** la demo necesita partidas de torneo con cuotas que fluctuen sin abrir Dota 2 ni espectar. GSI solo emite mientras se especta. OpenDota `/live` entrega hasta 100 partidas con `league_id`, marcador, tiempo, ventaja de oro y `building_state`, pero no trae el nombre de la liga ni eventos. OpenDota `/matches/{id}` entrega el resultado final, `first_blood_time`, `picks_bans` y `objectives` con tiempos exactos.

**Decision:**

- Las partidas con `league_id > 0` de `/live` se priorizan sobre las ranked en el lobby y muestran el nombre de liga resuelto con `/leagues/{id}` (cache de 6 h, negativo de 10 min).
- Las cuotas se siguen calculando con marcador y tiempo reales; no se simula movimiento ni se inventan eventos.
- Cuando los mercados de un partido se cierran, se encola una fila `PENDING` en `match_results` y se consulta `/matches/{id}` con backoff (60 s base, tope 30 min, 20 intentos). Al obtener resultado se guarda `READY` con ganador, scores, duracion, `first_blood_time`, `league_id` y `objectives` como JSON.
- `match_results` es la entrada del settlement de M5: la liquidacion consume un resultado ya resuelto y no consulta la fuente.
- Steam `GetLiveLeagueGames` queda como enriquecimiento opcional (torres, Roshan, draft, net worth) cuando exista `STEAM_API_KEY`. Sin key, el sistema funciona con OpenDota.
- GSI/M2b queda diferido con los fixtures reales ya capturados.

**Consecuencias:** la demo no depende de que haya una partida en vivo ni de espectar; si no hay torneo, el lobby cae a ranked. Sin key de Steam no hay draft, torres ni Roshan en vivo. Las partidas locales o con bots no existen en OpenDota: si en el futuro se crean mercados para ellas, su resultado tendra que venir de GSI y no de `match_results`.

## ADR-028 - Resultados por mercado y reglas de settlement (V6)

**Estado:** aceptada (2026-11-01)

**Contexto:** M5 necesita un resultado ya resuelto por mercado. Hasta V5 los mercados pasaban a `CLOSED` sin dejar ganador, y la liquidacion no tenia de donde partir.

**Decision:**

- `market_results` guarda un resultado por mercado (`market_id` unico): `outcome` (`SETTLED`/`VOID`), `winning_selection_key`, `resolver` (`MARKET_RESULT_V1`), `details` JSON y `resolved_at`.
- La resolucion solo consume `match_results` en estado `READY` o `VOID`; no consulta OpenDota ni GSI.
- Reglas: `MATCH_WINNER` usa `radiant_win`; `TOTAL_KILLS` compara kills totales con la linea; `KILL_HANDICAP` compara la diferencia final con la linea (RADIANT si `radiantKills - direKills > line`); `DURATION` compara minutos finales con la linea.
- Sin resultado valido, linea ausente o `match_results` en `VOID`, el mercado queda `VOID` sin ganador.
- El mercado resuelto pasa a `SETTLED` o `VOID` y no se reabre. La resolucion es idempotente: `ON CONFLICT (market_id) DO NOTHING`.
- Un scheduler cada 30 s resuelve mercados pendientes; se puede desactivar con `betpulse.markets.resolution-scheduler-enabled=false`.

**Consecuencias:** M5 ya tiene una entrada estable: apuestas sobre mercados `SETTLED`/`VOID` con ganador y detalles auditables. Queda para M5 el pago, el void de apuestas, la cola `NEEDS_REVIEW` y la administracion. Las apuestas existentes no se tocan todavia.

## ADR-029 - Mi partida: ingesta GSI, modos de fuente y practica (M2b)

**Estado:** aceptada (2026-11-01)

**Contexto:** apostar en la partida propia (espectando o con bots) es una funcionalidad del producto, no solo una fuente de demo. GSI solo emite mientras se juega o se especta, y en partidas con bots OpenDota no existe. El catálogo ya mezcla torneos y ranked de OpenDota.

**Decision:**

- El colector normaliza GSI a un contrato JSON versionado, deduplica eventos por `matchId:tipo:clock:playerIds`, envia snapshots a 1 Hz y reenvia eventos criticos de inmediato.
- El colector firma cada batch con HMAC-SHA256 (`X-BetPulse-Timestamp` + `X-BetPulse-Signature`) y guarda en spool los batches que el backend no acepta. El backend valida firma, ventana de 5 minutos e idempotencia (`snapshot_id`, `UNIQUE (match_id, event_id)`).
- V7 agrega `collector_sessions`, `game_snapshots`, `game_events` e `ingestion_health`. V8 agrega `markets.source` y `markets.practice`.
- El backend fusiona la partida GSI en el lobby con `source=GSI` y `playersScope=FULL|LOCAL`; si coincide un `match_id`, GSI gana y se elimina el duplicado de OpenDota. `POST_GAME` deja de ser `live`.
- Los mercados de una partida GSI se crean aunque el feed de OpenDota este caido o iniciando; una pausa suspende con `MATCH_PAUSED` y se reabre al despausar.
- `LOCAL` (bots) se marca `practice=true` y tiene stake maximo de S/ 100 via `betpulse.betting.practice-max-stake-cents`.
- Al recibir `POST_GAME` con `win_team`, se guarda `match_results` con `source=GSI` y los eventos como `objectives`. M5 liquida desde ahi; en partidas locales no hay verificacion OpenDota.
- La UI muestra una seccion "Mi partida" separada de torneos y ranked, con estado GSI, etiqueta de practica y pausa.

**Consecuencias:** la demo puede apostar en una partida propia sin depender de OpenDota ni de espectar un torneo. Los bots son controlables pero el resultado no es verificable externamente, por eso se etiquetan y limitan. Quedan para M2b completo: SSE por partido con timeline, mercados de primera sangre/primera torre/Roshan, suspension por eventos en el backend y extraccion de fixtures al repo (ya hecha).

## ADR-030 - Liquidacion exactly-once y anulacion administrativa (M5)

**Estado:** aceptada (2026-11-01)

**Contexto:** `market_results` ya deja un ganador o void por mercado. Faltaba convertir ese resultado en pagos sin duplicar movimientos ni permitir saldos negativos.

**Decision:**

- `settlements` tiene `bet_id` como clave primaria: una apuesta se liquida una sola vez. Si el insert no ocurre, no se mueve el wallet.
- `SettlementService` consume solo `market_results`; no consulta OpenDota ni GSI. Gana si `bet.selection_key = winning_selection_key`; pierde si no; `VOID` reembolsa el stake.
- Payout = `potential_payout_cents` calculado al apostar con la cuota aceptada.
- Asientos: gana `USER_HELD -stake`, `USER_AVAILABLE +payout`, `HOUSE -(payout-stake)`; pierde `USER_HELD -stake`, `HOUSE +stake`; void `USER_HELD -stake`, `USER_AVAILABLE +stake`. Suma cero por transaccion.
- `bets.status` pasa a `WON`/`LOST`/`VOID` y se agrega `bet_status_history`.
- `audit_logs` es append-only y registra `BET_SETTLED` y `BET_VOIDED` con actor cuando aplica.
- Admin puede anular apuestas `PLACED` o `NEEDS_REVIEW` con motivo obligatorio: reembolso, settlement `VOID` y auditoria. Endpoint `POST /api/admin/bets/{id}/void` con rol `ADMIN`.
- Un scheduler cada 5 s liquida pendientes; se desactiva con `betpulse.settlement.scheduler-enabled=false`.

**Consecuencias:** el ciclo del dinero queda cerrado: apuesta, hold, resultado, liquidacion, wallet y auditoria. La UI de apuestas muestra estado, pago y fecha de liquidacion; `/admin` permite revisar y anular. Quedan fuera de M5 los ajustes manuales de cuota y la conciliacion automatica de discrepancias GSI/OpenDota.

## ADR-031 - Mercados de eventos GSI (primera sangre, primera torre, siguiente Roshan)

**Estado:** aceptada (2026-11-01)

**Contexto:** con la partida propia ya ingerida, faltaban los mercados que dependen de eventos y no de marcador/tiempo. OpenDota no entrega esos eventos en vivo; GSI si.

**Decision:**

- Solo se crean para partidas GSI (`markets.source=GSI`).
- `FIRST_BLOOD`: se crea si el marcador sigue 0-0 y no existe evento `FIRST_BLOOD`.
- `FIRST_TOWER`: se crea si no existe evento `TOWER_KILL`.
- `NEXT_ROSHAN`: se crea solo si el snapshot trae Roshan (`playersScope=FULL`); en bots no existe.
- Cuotas fijas 50/50 con el margen del 6% (`1.887`), como linea base transparente. No se simula movimiento.
- El mercado se cierra cuando llega el evento correspondiente. `NEXT_ROSHAN` solo considera eventos posteriores a `markets.opened_at`.
- Al recibir `POST_GAME`, `match_results.objectives` se construye desde **todos** los `game_events` de la partida, no desde el payload final (que solo trae eventos recientes).
- El resolver entiende el formato GSI (`FIRST_BLOOD`, `TOWER_KILL`, `ROSHAN_KILL`) y el de OpenDota (`CHAT_MESSAGE_FIRSTBLOOD`, `building_kill`, `CHAT_MESSAGE_ROSHAN_KILL`), por si se habilitan en el feed pro.
- Si no hay evento, el mercado queda `VOID` al liquidar.

**Consecuencias:** se puede apostar a primera sangre, primera torre y siguiente Roshan en la partida propia. Las cuotas no pretenden precision; son un baseline. Quedan pendientes la suspension inmediata por kill/torre/Roshan (hoy solo pausa) y el SSE por partido con timeline.

## ADR-032 - SSE por partido, suspension por eventos y cierre con gracia

**Estado:** aceptada (2026-11-01)

**Contexto:** la partida propia necesitaba una vista con timeline en vivo, suspender mercados ante kills/torres/Roshan y no cerrar mercados por una desaparicion transitoria del feed.

**Decision:**

- `GET /api/matches/{id}` devuelve `match`, `events`, `players`, `buildings` y `roshan`. `GET /api/matches/{id}/stream` emite SSE `match` en cada snapshot y `heartbeat` cada 15 s.
- La vista `/match/[id]` consume el SSE, muestra marcador, net worth por equipo, tabla de jugadores, timeline y estado de Roshan. Las apuestas siguen en el lobby.
- Los eventos criticos (`FIRST_BLOOD`, `HERO_KILL`, `TOWER_KILL`, `ROSHAN_KILL`) suspenden los mercados 3 s con `EVENT_SUSPENSION`; una pausa usa `MATCH_PAUSED` y tiene prioridad.
- Al desaparecer una partida del feed, sus mercados se cierran tras `betpulse.markets.close-grace` (120 s por defecto) en vez de inmediatamente. Si reaparece antes, no se cierra.

**Consecuencias:** la partida propia tiene seguimiento en vivo sin recargar, los mercados se protegen ante eventos y un corte breve del feed no cierra mercados validos. Queda pendiente el panel admin de mercados y M3c.

## ADR-033 - Panel admin de mercados

**Estado:** aceptada (2026-11-01)

**Contexto:** faltaba control administrativo sobre mercados y cuotas: suspender, reanudar y corregir una cuota con motivo y auditoria.

**Decision:**

- `GET /api/admin/markets` lista mercados `OPEN`/`SUSPENDED`.
- `POST /api/admin/markets/{id}/suspend` exige motivo, deja el mercado `SUSPENDED` y audita `MARKET_SUSPENDED`.
- `POST /api/admin/markets/{id}/resume` vuelve a `OPEN`, limpia la suspension y audita `MARKET_RESUMED`.
- `POST /api/admin/markets/{id}/override` cambia la cuota de una seleccion (minimo 1.001), sube `markets.version` e inserta `odds_history` con `source=ADMIN_OVERRIDE`; audita `MARKET_OVERRIDE` con cuota, version previa y motivo.
- Solo se admiten cambios en mercados `OPEN`/`SUSPENDED`; un mercado `CLOSED`/`SETTLED`/`VOID` no se toca.
- Todos los endpoints requieren `ROLE_ADMIN` y escriben en `audit_logs`.
- UI: `/admin/markets` lista mercados, muestra selecciones y permite suspender, reanudar o cambiar cuota con prompts simples.

**Consecuencias:** la operacion puede corregir una cuota o detener un mercado sin tocar la base; cada accion queda auditada y versionada. La UI es funcional, no pulida; el bet slip sigue validando `marketVersion` y `expectedOdds` en el servidor.

## ADR-034 - Streaming oficial y deportes pre-partida (M6/M8)

**Estado:** aceptada (2026-11-01)

**Contexto:** la UI funciona pero se siente vacia: falta video, jerarquia y contenido alrededor del partido. Ademas se quiere ampliar a futbol y NBA sin depender de ver un partido en vivo durante la demo.

**Decision:**

- Streaming solo con embeds oficiales de Twitch y YouTube. Nada de streams no oficiales ni scraping.
- Twitch requiere `parent` con el dominio que embebe (`localhost` en desarrollo); YouTube usa iframe oficial. Ambos se configuran por partido o torneo desde admin.
- Se planea `match_streams` con `provider`, `channel_or_video`, `enabled` y `fallback_url`. CSP `frame-src` limitado a `player.twitch.tv` y YouTube. Si el embed falla, se muestra fallback.
- M6 agrega streaming, hero de partido destacado, “en vivo ahora”, badges/escudos, movimiento de cuota y estados de carga/vacio/error. “Proximos” queda preparado. La capa visual se concreta en ADR-035 (M6a); streaming y contenido quedan en M6b.
- Los deportes nuevos se implementan **despues de M6 y M7**, como M8, y solo **pre-partida**:
  - Futbol primero (Premier League, La Liga, Bundesliga, Serie A, Ligue 1).
  - Fuente: ESPN (no oficial, sin key) y OpenLigaDB para Bundesliga; cache, backoff y fallback.
  - Mercados: `1X2` y `over/under` de goles; liquidacion con marcador final, empate posible, void si se postpona.
  - NBA despues: ganador y `over/under` de puntos, liquidacion con overtime.
  - Sin feed de eventos al segundo ni apuestas en vivo para futbol/NBA.
- ESPN no ofrece SLA ni contrato: se documenta el riesgo y se usa solo como fuente de demo con cache.

**Consecuencias:** la web gana video y contenido sin comprometer derechos de transmision; los deportes nuevos llenan “Proximos” y la pagina de liga sin exigir GSI. A cambio, M8 amplia el alcance y exige actualizar AGENTS.md, plan.md y el modelo de datos. El calendario futuro de Dota (M3c) sigue sin resolverse. La ubicación concreta del player se define en ADR-036.

## ADR-035 — Arena visual y sistema de diseño del lobby (M6a)

**Estado:** aceptada (2026-11-03)
**Sustituye parcialmente:** ADR-019 (lobby light-first y sin chip DEMO).

**Contexto:** el lobby era funcional pero se percibía como un panel administrativo: tres columnas, cards uniformes, etiquetas de 9–10 px y ningún protagonista visual. La prioridad de M6a fue consolidar una capa visual propia sin inventar partidas, cuotas ni mercados.

**Decisión:**

- El lobby y `/match/[id]` usan el tema **arena nocturna**; wallet, apuestas y admin conservan el tema claro.
- Paleta: `arena #070d18`, `arena-soft #0b1220`, `arena-surface #0f1a2c`, `arena-raised #142136`, `arena-line #223149`, texto `#f8fafc` y muted `#94a3b8`. El naranja `#f97316` se reserva para lo vivo y la acción principal; `#c2410c` queda para texto sobre fondos claros.
- Header con chip **DEMO** visible, navegación “Arena” y “Mis apuestas”.
- El primer bloque del lobby es una **partida destacada** con torneo, equipos, escudos, marcador, tiempo y mercado principal. Solo se muestra si hay una partida en vivo; no se inventa mapa ni contenido.
- Tabs **En vivo / Resultados**; se retiran de la UI “Todos” y “Próximos”. El rail queda solo para torneos.
- Cards con escudos, marcador grande, cuotas tipo price tile y estado “en tu boleto”. El boleto vacío es discreto; con selección pasa a ser el bloque principal.
- Escudos reales: OpenDota `/live` y `/proMatches` entregan `team_id`; el backend expone `GET /api/catalog/teams/{teamId}/logo`, resuelve `/teams/{id}` con caché en memoria y redirige al CDN. Si falla o no hay equipo, la UI cae a monograma.
- Movimiento de cuota sutil cuando el precio cambia de verdad; respeta `prefers-reduced-motion`. Sin hero con imágenes de héroes, neón ni dark mode completo del admin.
- Sin cambios en el modelo de datos, cuotas, settlement, wallet ni reglas de apuesta.

**Consecuencias:**

- ADR-019 queda sustituida en lo relativo al lobby claro y a la ausencia de chip DEMO.
- El catálogo añade `teamId` a `LobbyTeam`; el endpoint de escudos depende de `cdn.steamusercontent.com` y debe fallar de forma silenciosa.
- La UI gana jerarquía y legibilidad; el coste es un tema oscuro específico de arena y un endpoint adicional de solo lectura.
- La página de partido y el modal oscuro comparten la misma identidad visual. Wallet/apuestas/admin no cambian de tema.

**Actualización (2026-11-04):** ADR-037 retira el chip DEMO del header. La arena mantiene el resto del sistema visual.

## ADR-036 — Streaming oficial en el detalle, no en el lobby (M6b)

**Estado:** aceptada (2026-11-03)

**Contexto:** M6b incorpora streams oficiales de Twitch/YouTube. El lobby ya tiene un partido destacado y un boleto; incrustar video allí cargaría iframes de terceros en la primera visita y competiría con la cuota.

**Decisión:**

- El reproductor vive en `/match/[id]`, debajo del scoreboard y en la columna principal. La página es el “match center”: stream, mercados, timeline, Roshan y jugadores.
- El lobby solo muestra un CTA **“Ver stream”** en la partida destacada, un badge **Stream** en las cards y un enlace en el modal de partido. No hay iframe en el lobby.
- El player es **click-to-load**: no se carga ningún iframe hasta que el usuario pulsa “Reproducir stream oficial”. Sin autoplay.
- `match_streams` permite asignar un stream a una **partida** o a una **liga** (exactamente uno), con `provider`, `channel_or_video`, `label`, `fallback_url` y `enabled`. La resolución prioriza partida > liga.
- El admin asigna streams desde `/admin/streams`; cada cambio se audita en `audit_logs` con acciones `STREAM_SAVED`, `STREAM_TOGGLED` y `STREAM_DELETED`.
- Twitch se construye con `player.twitch.tv` y `parent` del hostname actual; YouTube con `youtube.com/embed/{videoId}`. No se aceptan URLs arbitrarias de embed.
- CSP `frame-src` se limita a `'self'`, `player.twitch.tv`, `youtube.com` y `youtube-nocookie.com`.
- Si no hay stream, la partida GSI muestra “sin stream oficial” y el resto de la página sigue activo. Si el embed falla, se muestra `fallback_url`.
- Solo canales oficiales asignados por admin; nada de scraping ni retransmisiones no oficiales.

**Consecuencias:**

- El lobby sigue rápido y enfocado en descubrir/apostar; la página de partido es el lugar de “ver y apostar”.
- La configuración de streams requiere un admin y tarda hasta el siguiente refresco del catálogo (≤30 s) en reflejarse en el lobby.
- Si Twitch/YouTube bloquea el embed o el canal está offline, el fallback evita una caja negra sin salida.
- No se modifican cuotas, settlement, wallet ni reglas de apuesta.

## ADR-037 — Superficie de producto sin aviso demo y ajuste de saldo admin (M6c)

**Estado:** aceptada (2026-11-04)
**Sustituye parcialmente:** ADR-009 (badge “Modo demo”), ADR-019 (aviso legal en footer) y ADR-035 (chip DEMO en el header).

**Contexto:** el producto corre siempre en local y se usa como demostración de ingeniería y producto. Los avisos “saldo ficticio”, “proyecto académico” y el chip “DEMO” en la interfaz rompen la percepción de producto. Además, el admin no tenía forma de cargar saldo a un usuario, un flujo básico para la demo.

**Decisión:**

- La UI no muestra “saldo ficticio”, “partidas reales”, “proyecto académico” ni chip DEMO.
- El footer muestra solo `© 2026 BetPulse.`; no incluye Dota 2 ni avisos legales.
- El contexto de entorno local queda documentado en README/runbook, no en la interfaz.
- El registro es público; no se siembra un usuario demo con credenciales fijas.
- El admin puede ajustar el saldo de un usuario desde `/admin/users`: búsqueda por correo/nombre, saldo disponible/retenido, acreditar o debitar con motivo.
- El ajuste usa el ledger de doble entrada (`USER_AVAILABLE` contra `HOUSE`), tipo `ADMIN_ADJUSTMENT`, idempotencia por usuario y auditoría `WALLET_ADMIN_ADJUSTMENT`.
- El header muestra un enlace **Admin** solo cuando el usuario tiene rol `ADMIN`.

**Consecuencias:**

- AGENTS.md deja de exigir un aviso visible de demo; exige documentar el entorno local en README/runbook.
- Se agrega la migración V11 para permitir `ADMIN_ADJUSTMENT` en `ledger_transactions`.
- El admin puede preparar la demo sin tocar SQL manual; cada ajuste queda auditado y balanceado.
- No se crea un usuario demo fijo: el usuario se registra y puede recargar desde `/wallet` o recibir saldo del admin.

## ADR-038 — Cuenta de usuario, rail en vivo y checkout simulado (M6d)

**Estado:** aceptada (2026-11-04)
**Relacionada:** ADR-037 (sin avisos de demo), ADR-035 (arena visual).

**Contexto:** la demo necesitaba comportarse como un sitio de apuestas real: el usuario debe poder ver y editar sus datos, cambiar su contraseña, recorrer varias partidas en vivo de un vistazo y vivir un checkout de recarga/retiro con estados. Hasta M6c, `/account` no existía, el login no permitía cambiar contraseña, el lobby solo mostraba un ticker delgado y el wallet era un input de monto.

**Decisión:**

- `/account` (tema claro) muestra nombre, correo, fecha de alta, roles, resumen de wallet y formulario de cambio de contraseña.
- `POST /api/auth/password` exige sesión, valida contraseña actual, política (8–72, letra y número) y que la nueva sea distinta. La sesión actual se mantiene; las credenciales viejas dejan de servir.
- El header autenticado agrupa **Mi cuenta**, **Mi billetera**, **Mis apuestas**, **Admin** (solo rol `ADMIN`) y **Salir** en un menú desplegable; en móvil son enlaces del menú lateral.
- El header muestra el saldo disponible junto al usuario con un botón de ojo para ocultarlo; la preferencia persiste en `localStorage` y el saldo se refresca al operar la billetera, al apostar, al recuperar foco y cada 30 s.
- El lobby incorpora `LiveRail`: carrusel horizontal de partidas en vivo (excluye la destacada) con torneo, escudos, marcador, tiempo y cuotas del mercado principal. Los partidos siguen abriendo el detalle.
- `/wallet` se presenta como checkout simulado: monto, montos rápidos, método (Yape, Plin, transferencia, tarjeta), resumen con total y comisión, estado de procesamiento y pantalla de éxito con nuevo saldo.
- Los métodos son etiquetas de UI: el checkout captura datos de tarjeta, celular/OTP o cuenta solo en memoria del navegador; el backend sigue recibiendo únicamente `amountCents` e `Idempotency-Key`.
- No se integra pasarela real para la demo; el saldo se mueve por el ledger existente.

**Consecuencias:**

- La cuenta queda completa sin agregar tablas: `users.created_at` ya existía y se expone en `UserResponse`.
- El cambio de contraseña no invalida otras sesiones activas; el modelo de sesión en memoria no lo permite sin Spring Session. Se acepta en local-first y queda como deuda de M7.
- El carrusel reutiliza cuotas y selección del boleto; no duplica lógica de apuestas.
- El checkout no cambia contratos de wallet ni ledger; solo agrega estados de UI y copy.
- La UI sigue sin avisos de demo (ADR-037).

## ADR-039 — Checkout estándar: tarjeta, Yape/Plin y transferencia (M6d)

**Estado:** aceptada (2026-11-04)
**Relacionada:** ADR-038 (checkout simulado), ADR-037 (sin avisos de demo).

**Contexto:** el checkout de M6d era funcional pero demasiado simple. Para la demo debía sentirse como una pasarela real: elegir método, ingresar datos con el orden y las validaciones que usan las apps de pago, revisar y confirmar. La investigación de Mercado Pago, Stripe y Baymard marca el estándar: número de tarjeta con detección de marca y formato, vencimiento, titular y CVV; Yape con celular + OTP; transferencia con banco, cuenta/CCI y número de operación.

**Decisión:**

- Flujo de tres pasos: **Monto → Pago → Confirmar**, con resumen fijo (monto, método, comisión y total) y estados de procesamiento y éxito.
- Tarjeta: vista previa en vivo, detección Visa/Mastercard/Amex, formato 4-4-4-4 (Amex 4-6-5), vencimiento MM/AA con validación de fecha futura, CVV de 3 o 4 dígitos y titular.
- Se valida longitud/formato/marca, **sin Luhn**, para aceptar cualquier número de prueba con longitud correcta.
- Yape y Plin: celular peruano de 9 dígitos, envío de código, OTP de 6 casillas con autoavance, pegado y reenvío con cuenta regresiva.
- Transferencia: banco, cuenta destino/CCI, referencia y número de operación en recargas; CCI y titular en retiros. Los datos de destino son de demostración.
- Los logos de Visa, Mastercard, Amex, Yape y Plin se usan solo como indicadores de método, locales y sin modificaciones; no se usan sellos de certificación.
- Los datos sensibles viven solo en el estado del componente, se enmascaran en la revisión y el comprobante, y se descartan al terminar. Nunca se envían al backend, no se registran y no se guardan.
- La idempotencia incluye una huella no sensible (últimos 4 dígitos, celular, operación) para que editar datos genere una operación distinta.
- El backend, el ledger y los contratos de wallet no cambian.

**Consecuencias:**

- El checkout se siente como una pasarela real sin integrar una.
- Para volverlo real se sustituyen los formularios por el widget de la pasarela y se agrega el adaptador/webhook en `payments`; wallet, betting y settlement quedan intactos.
- Sin Luhn se aceptan números falsos; la validación de longitud/marca sigue evitando errores evidentes.
- Los logos son marcas de terceros usadas como indicadores; su origen queda documentado en `frontend/public/brands/README.md`.

## ADR-040 — Empaquetado Docker para la demo (M7)

**Estado:** aceptada (2026-11-04)
**Relacionada:** ADR-006 (monorepo y stack), ADR-038 (experiencia de demo).

**Contexto:** la presentación final se hará en otra PC con Docker e internet, sin Dota 2 ni GSI. Clonar el repositorio en esa máquina obliga a instalar Java, Node y PostgreSQL, y expone la demo a diferencias de versiones y tiempos de descarga. El proyecto final también debe presentarse como un stack reproducible.

**Decisión:**

- Backend y frontend se empaquetan con Dockerfiles multietapa:
  - Backend: Maven + JDK 21 para compilar, `eclipse-temurin:21-jre-alpine` para ejecutar.
  - Frontend: `node:24-alpine`, `npm ci`, build con `output: "standalone"` y runtime Node mínimo.
- `infra/docker-compose.demo.yml` levanta PostgreSQL 17, backend y frontend.
- Solo se publica el frontend (`3000`); backend y base de datos quedan en la red interna.
- El frontend proxya `/api` a `http://backend:8081`; la URL se fija en el build de la imagen. Las cookies y CSRF siguen siendo del mismo origen.
- PostgreSQL usa un volumen nombrado; `down` conserva datos y `down -v` los borra.
- El demo kit (`demo-kit/`) contiene compose, `.env`, scripts de arranque/parada/reset y un `.tar` con las imágenes para cargarlas sin registro.
- No se incluye colector ni GSI en este empaquetado; el catálogo sigue viniendo de OpenDota.
- Los scripts de empaquetado construyen las imágenes y generan `dist/betpulse-demo-kit/`; el `.tar` no se versiona.

**Consecuencias:**

- La PC de la demo solo necesita Docker Desktop; no instala Java, Node ni PostgreSQL.
- Las versiones quedan fijadas en las imágenes y el arranque es reproducible.
- El kit funciona con internet para OpenDota y para el `docker pull` si no se usa el `.tar`; con el `.tar` no depende de un registro.
- El stack puede evolucionar al despliegue final agregando secretos reales, HTTPS, un registro de imágenes y el colector cuando corresponda.
- El healthcheck y `--wait` hacen que el arranque espere a que los tres servicios estén listos.
- La base arranca limpia; para mostrar historial se restaura un dump o se generan las operaciones en vivo.

## ADR-041 — Validación del checkout: formato sobre cronología (M7)

**Estado:** aceptada (2026-11-16)
**Relacionada:** ADR-039 (checkout estándar), ADR-037 (superficie de producto).

**Contexto:** en la demo del 2026-11-09 el checkout de tarjeta rechazó el
vencimiento y bloqueó la recarga. El campo truncaba el año a cuatro dígitos
(`12/2026` → `12/20`), concatenaba mal un mes de un dígito escrito con barra
(`1/26` → `12/6`) y comparaba contra el reloj real: con el sistema en 2026,
`12/25` ya figuraba vencida y el mensaje genérico ("Ingresa un vencimiento
válido") no explicaba el motivo. La lógica de `lib/checkout.ts` no tenía tests.

**Decisión:**

- El vencimiento se formatea en cliente y acepta `MM/AA` y `MM/AAAA`, con o sin
  barra escrita por el usuario. No se trunca el año.
- La validación exige estructura correcta y mes entre 01 y 12. **No se compara
  contra la fecha actual**: el checkout es simulado y no procesa pagos reales
  (ADR-039); rechazar tarjetas de ejemplo vencidas solo añade fricción sin
  valor de producto.
- El CVV exige tres dígitos, o cuatro para Amex, con pista visible.
- Se agrega Vitest al frontend: `npm test` cubre formateadores, validaciones y
  el flujo de tarjeta en `src/lib/checkout.test.ts`.
- `docs/demo.md` fija los datos de demo válidos para no improvisar tarjetas.

**Consecuencias:**

- La recarga funciona con cualquier fecha bien escrita, incluidas `12/24` o
  `12/25`.
- El formulario deja de ser un punto de fallo en la presentación.
- La lógica de checkout gana cobertura real; antes no había ningún test de
  frontend.
- Si se integra una pasarela real, la validación de vencimiento se delega al
  proveedor y este ADR se revisa.

## ADR-042 — Rate limiting en memoria y CSP estática (M7)

**Estado:** aceptada (2026-11-16)
**Relacionada:** ADR-002 (monolito modular), ADR-036 (streaming y CSP de
frames), ADR-037 (superficie de producto).

**Contexto:** el plan de seguridad pedía rate limiting, headers completos y
CSP. La demo corre en una sola instancia local y sin Redis, y la rúbrica no
exige MFA. Un limitador distribuido o una CSP con nonce añaden infraestructura
y riesgo de romper la demo por un beneficio marginal en este contexto.

**Decisión:**

- Rate limiting con **ventana fija en memoria** (`RateLimiter`), clave por
  usuario autenticado y, si no hay sesión, por IP.
- Reglas por ruta y método, configurables en `betpulse.rate-limit`:
  login 10/min, registro 5/min, cambio de contraseña 5/min, apuestas 30/min,
  depósitos/retiros 20/min, admin 60/min e ingesta GSI 1200/min (tolera el
  drenaje del spool tras una caída).
- El filtro se registra **después de CSRF**: una petición sin token no consume
  cuota y el ataque de fuerza bruta real queda limitado.
- Respuesta `429` con `Retry-After` y cuerpo `RATE_LIMITED`.
- CSP completa pero **sin nonce**: `script-src 'self' 'unsafe-inline'` porque
  Next inyecta el bootstrap de React inline y el nonce obligaría a renderizado
  dinámico en todas las rutas. Se restringen `object-src`, `base-uri`,
  `form-action`, `frame-ancestors` y `frame-src` (Twitch/YouTube).
- Se añaden `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` y
  `Permissions-Policy`.
- MFA para admin queda **fuera de alcance**: entorno local-first, un solo
  usuario en la presentación y sin acceso remoto.

**Consecuencias:**

- El limitador no se comparte entre instancias y se reinicia con el backend.
  Es aceptable para una sola instancia; si se despliega en clúster se migra a
  Redis y este ADR se revisa.
- El límite por IP agrupa a los navegadores que pasan por el proxy de Next en
  local; los límites son holgados para la demo y las rutas sensibles usan la
  identidad del usuario.
- `'unsafe-inline'` deja la puerta abierta a XSS inline. React escapa por
  defecto y no hay HTML generado por usuarios; aun así, una CSP con nonce queda
  como mejora futura.
- Los tests de integración desactivan el limitador; `RateLimitFlowTest` lo
  activa en un contexto propio para no contaminar el resto de la suite.

## ADR-043 — Fútbol pre-partida con ESPN (M8a)

**Estado:** aceptada (2026-11-16)
**Relacionada:** ADR-002 (monolito modular), ADR-042 (CSP y headers), M8 del
plan.

**Contexto:** M8 amplía el catálogo a deportes pre-partida. OpenDota solo cubre
Dota 2 y no hay presupuesto para una API deportiva de pago. ESPN publica un
scoreboard JSON sin clave para las cinco grandes ligas, con equipos, escudos,
fechas y resultados, pero es una API no oficial y sin SLA.

**Decisión:**

- Fuente: `site.api.espn.com/.../sports/soccer/{liga}/scoreboard` para
  `eng.1`, `esp.1`, `ger.1`, `ita.1` y `fra.1`.
- El backend consulta cada liga, normaliza y cachea en memoria
  (`FixturesService`): poll cada 5 min, datos stale a los 20 min, horizonte de
  10 días. Si una liga falla se conserva su última copia buena.
- Se publican **solo partidos `SCHEDULED`**. BetPulse no ofrece cobertura en
  vivo ni apuestas en vivo de fútbol; mostrar un partido en curso implicaría
  una promesa que el producto no cumple.
- Se envía un `User-Agent` explícito (`BetPulse/0.1`) porque ESPN responde
  `403` al User-Agent por defecto de Java.
- `GET /api/sports/fixtures` es público y devuelve las ligas agrupadas. La UI
  vive en `/sports` (tema arena) y enlaza desde el header.
- Los escudos se cargan directamente desde `a.espncdn.com`; la CSP permite ese
  origen en `img-src` y la UI cae a un monograma si la imagen falla.
- Sin mercados ni apuestas de fútbol todavía: M8b añadirá `1X2` y
  over/under de goles con un modelo Poisson, y la liquidación con empates.
  *(Superado por ADR-044.)*

**Consecuencias:**

- El calendario funciona sin API key, pero depende de internet y de una API no
  oficial; no hay SLA ni compromiso de disponibilidad.
- Si ESPN cambia el esquema, el subconjunto de DTOs ignora campos
  desconocidos y el feed pasa a `STALE`/`DOWN` sin romper la app.
- La misma tubería sirve para NBA y otros deportes con otro path de ESPN.
- Los fixtures no son apostables hasta M8b; la UI no muestra cuotas ni CTA de
  apuesta en esta pantalla.

## ADR-044 — Mercados pre-partida de fútbol y liquidación con empates (M8b)

**Estado:** aceptada (2026-11-23)
**Relacionada:** ADR-005 (motor de cuotas), ADR-024 (líneas), ADR-028
(liquidación por mercado), ADR-043 (fútbol con ESPN), M8 del plan.

**Contexto:** M8a publica el calendario de fútbol pero no permite apostar. M8b
necesita dos mercados (`1X2` y total de goles), cuotas calculadas en servidor y
liquidación con empate posible. ESPN no publica cuotas ni xG; sí publica la
tabla real (goles a favor y en contra por equipo) en
`/apis/v2/sports/soccer/{liga}/standings`.

**Decisión:**

- Los mercados de fútbol reutilizan `markets`/`selections`/`odds_history` con
  `markets.sport = 'SOCCER'` y `match_id = 'FB:<eventId de ESPN>'`. El lobby de
  Dota filtra `sport = 'DOTA'`; no ve mercados de fútbol. El cierre por
  desaparición del feed de Dota también filtra `sport = 'DOTA'` para no tocar
  los mercados pre-partida.
- Mercados: `MATCH_RESULT_1X2` (`HOME`/`DRAW`/`AWAY`) y `TOTAL_GOALS`
  (`OVER`/`UNDER`) con línea en medio punto cercana a los goles esperados.
- Cuotas: Poisson bivariado por equipo. Los goles esperados salen de la media
  de la liga y de la fortaleza ofensiva/defensiva de cada equipo según la
  tabla, suavizada con `shrinkage-games` y con ventaja de local configurable
  (`10%` por defecto). Sin tabla disponible, se usa la media de liga y equipos
  neutros: no se inventan fuerzas.
- Se aplica el mismo margen del 6% y la misma fórmula de cuota del motor
  existente. Las probabilidades se normalizan y se recortan a `[0.02, 0.96]`.
- Los fixtures se consultan por mes (`dates=YYYYMM`) para cubrir el horizonte
  de 10 días con una sola petición por liga y mes; si el horizonte cruza de
  mes, se consultan los dos. La normalización deduplica eventos por id.
- Publicación: al sincronizar fixtures (cada 5 min) se crean/actualizan mercados
  y se versiona solo si la cuota cambia; `odds_history.source` es
  `POISSON_PREMATCH`.
- Los mercados se abren al publicarse el fixture y se cierran en el kickoff; no
  hay apuestas en vivo de fútbol.
- El backend rechaza apuestas de fútbol después del kickoff (`MATCH_STARTED`)
  aunque el cierre programado aún no haya corrido.
- Resultado: una fila por partido en `sport_results`, creada al publicar los
  mercados. `FootballResultService` consulta el scoreboard de ESPN por fecha,
  guarda marcador y ganador (`HOME`/`DRAW`/`AWAY`) y marca `READY`. Un partido
  postponed/cancelado/abandonado se marca `VOID`; si pasan
  `result-void-after` (12 h) sin resultado, también se anula.
- `MarketResultService` resuelve fútbol desde `sport_results` y
  `MarketOutcomeResolver` aplica las reglas: 1X2 con empate, total comparado con
  la línea, void sin marcador. El settlement no cambia: sigue consumiendo
  `market_results`.
- UI: `/sports` muestra los dos mercados por fixture y el boleto reutiliza
  `BetSlip` con un sujeto genérico (equipos + escudos), sin acoplarlo a Dota.

**Consecuencias:**

- La cuota depende de la tabla de ESPN y de su disponibilidad; si la tabla cae,
  las cuotas quedan planas pero siguen siendo calculadas en servidor.
- Los mercados 1X2 se liquidan con el marcador final del partido de liga. Las
  cinco ligas no juegan prórroga; si en el futuro se añade una copa, la regla
  debe fijar 90 minutos con `linescores` de ESPN y revisarse aquí.
- El resultado se consulta por fecha de kickoff; un partido aplazado más de
  12 h se anula y reembolsa, lo que es conservador y evita apuestas colgadas.
- El fixture desaparece de `/sports` al empezar el partido, pero la apuesta
  sigue visible en `/bets` con la etiqueta guardada.
- M8c (NBA) puede reutilizar `sport_results`, el modelo Poisson y el mismo
  flujo de resolución cambiando el deporte, el parseo de ESPN y las líneas.

## ADR-045 — NBA pre-partida: ganador y total de puntos (M8c)

**Estado:** aceptada (2026-11-23)
**Relacionada:** ADR-005 (motor de cuotas), ADR-028 (liquidación), ADR-043
(ESPN), ADR-044 (mercados pre-partida de fútbol), M8 del plan.

**Contexto:** M8c amplía el catálogo a NBA con la misma tubería de ESPN. El
baloncesto no tiene empate y el marcador es alto y continuo, así que ni las
selecciones ni el modelo de fútbol sirven tal cual. ESPN publica scoreboard y
tabla de la NBA sin clave; la tabla viene separada por conferencia.

**Decisión:**

- Fuente: `site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard`
  (consultado por mes) y `/apis/v2/sports/basketball/nba/standings`.
- Mercados: `MATCH_RESULT_2WAY` (`HOME`/`AWAY`, sin empate) y `TOTAL_POINTS`
  (`OVER`/`UNDER`) con línea en medio punto.
- Identidad: `markets.sport = 'BASKETBALL'`, `match_id = 'BB:<eventId>'`; el
  lobby de Dota sigue filtrando `sport = 'DOTA'`.
- Modelo: puntos esperados por equipo desde la media de la liga y las
  fortalezas ofensiva/defensiva de la tabla (suavizado y ventaja de local
  `1.02`). El margen y el total se modelan con una normal:
  `P(local gana) = Φ(Δ/12)` y `P(over) = 1 − Φ((línea − total)/18)`.
- Se reutiliza `PrematchMarketPublisher` (creación, versionado, historial,
  cierre en el kickoff) y `PrematchResultService` (resultado final desde ESPN).
  `sport_results.sport = 'BASKETBALL'`.
- Liquidación: el ganador usa el marcador final (incluye prórroga); un empate
  imposible se anula por precaución. El total compara la suma final con la
  línea. Void si se postpone/cancela o pasan 12 h sin resultado.
- Fútbol y NBA comparten la página `/sports` con un selector de deporte; el
  boleto es el mismo.
- La migración V13 amplía `markets.sport` a `BASKETBALL`.

**Consecuencias:**

- El modelo no está calibrado contra cuotas de mercado (ESPN no las publica);
  es transparente y reproducible, no una promesa de precisión.
- La prórroga cuenta en el resultado final, como en el mercado real de
  ganador y total de puntos.
- Si aparece un tercer deporte, los servicios de fixtures y el publicador ya
  son reutilizables; la duplicación restante está en la capa de presentación
  por deporte y debería extraerse a una estrategia común.
- Sigue vigente el riesgo de ESPN (API no oficial, sin SLA).

## ADR-046 — Rediseño de la UX/UI pública (2026-11-25)

**Estado:** propuesta (2026-11-25), verificada técnicamente; pendiente de visto
bueno visual final
**Relacionada:** ADR-036 (stream), ADR-043/044/045 (deportes), M8 y M9 del
trabajo de diseño.

**Contexto:** la aplicación funcionaba, pero la portada era una arena de Dota
con el mismo evento repetido en destacado, rail y listado; todas las superficies
eran cards navy con el mismo peso. Fútbol y NBA quedaban detrás de un enlace
“Fútbol” y el boleto aparecía después del hero y los filtros. Se pidió una
experiencia deportiva con identidad, sin inventar eventos ni promociones.

**Decisión:**

- **Portada editorial.** `/` muestra tres destacados visibles (NBA, fútbol y
  esports en vivo) como cards fotográficas de 232 px, seguidas de filas
  compactas agrupadas por competición. Los eventos destacados se excluyen de las
  filas para no repetirlos.
- **Destacados con imagen.** Cada card lleva foto a sangre, degradado,
  competición/estado, equipos y cuotas en píldoras blancas dentro de la card.
  El fondo es un recurso atmosférico con licencia; datos y cuotas son HTML real.
- **Header de 64 px.** Barra azul tinta `#101D34`, wordmark claro, navegación
  `Inicio / En vivo / Mis apuestas`, `ES / EN`, `Iniciar sesión` con borde y
  `Registrarse` naranja. Debajo, una única navegación deportiva blanca de 56 px
  (`Destacados / Fútbol / NBA / Esports`) con buscador a la derecha.
- **Composición.** Margen de 28 px, columna principal flexible y boleto fijo de
  300 px con 24 px de separación. El boleto no tiene panel vacío debajo; solo el
  enlace `Ver mis apuestas`.
- **Superficies.** Cuerpo `paper` claro, cards blancas, tinta navy, naranja para
  acciones y selección, lima solo para “en vivo”. El detalle de partido conserva
  la arena oscura; cuenta, wallet, apuestas y admin siguen claros.
- **Filas comparables.** 78 px de alto, equipos a 15 px y cuotas a 16 px. La
  cabecera de cada competición alinea las etiquetas de mercado: fútbol `1/X/2` +
  total de goles; NBA ganador + total de puntos; esports ganador + kills +
  duración. Los mercados de ganador usan el nombre corto del equipo.
- **Boleto accesible.** Panel derecho compacto (`Tu boleto · 0`) con importe,
  retorno y confirmación; en móvil, barra inferior persistente y hoja con el
  mismo componente. El importe se teclea, nunca se preselecciona una cuota.
- **Buscador.** Filtra en cliente sobre el calendario ya cargado (equipo, liga,
  torneo) y no recorta por día mientras hay texto.
- **Catálogo de deportes.** `/sports` y `/nba` reutilizan las filas de la
  portada con rail de competiciones, buscador y rangos compartidos. El rail solo
  aparece cuando hay más de una liga; en NBA se listan todos los partidos. Con
  `Todas` se muestran 4 partidos por liga y el rail permite verlas completas.
- **Banner de deporte.** `/sports` y `/nba` abren con una migaja
  `Inicio / deporte / liga` y un hero partido: foto 2:1 a la izquierda y panel
  azul tinta a la derecha con competición, escudos, `VS`, día/hora y
  `Ver mercados`. Se prioriza el partido que coincide con la foto de portada
  (Forest–Chelsea, Denver). Toda la pieza abre los mercados y el partido sigue
  en la tabla. Se evita el banner a sangre porque los archivos son 2:1 y una
  banda de 7:1 recortaría el 70 % del alto; la generación de panorámicas no
  estaba disponible por crédito.
- **Mis apuestas.** Pestañas `Abiertas / Resueltas` con contadores reales,
  filtro por deporte, buscador, filas densas y panel de detalle con línea de
  tiempo (`Aceptada` → `Liquidada` o `En espera`). En móvil el detalle es una
  hoja. La pestaña inicial es `Abiertas`, o `Resueltas` si no hay abiertas.
- **Fotos.** Los destacados usan las tres fotografías entregadas por el autor
  del proyecto (`output/prototypes/banner-assets`), recortadas a 2:1 y
  recomprimidas en `public/hero`, con créditos en `CREDITS.md`. Son fondos
  atmosféricos: no representan necesariamente el evento de la tarjeta; los
  datos y cuotas son los del backend.
- **Sin dependencias nuevas.** Recortes con herramientas del sistema, texturas
  CSS y escudos existentes de ESPN/OpenDota.

**Consecuencias:**

- La portada depende de ESPN para fútbol/NBA; si cae, esas secciones quedan
  vacías o sin cuotas y Dota sigue funcionando.
- El tema público claro convive con la arena oscura del detalle; los tokens no
  se mezclan y deben revisarse por contraste.
- La extracción de la tabla NBA se ajustó porque ESPN dejó de publicar
  `gamesPlayed`: se deriva de `wins + losses` para que las cuotas no caigan
  todas a equipos neutros. Hay test de regresión.
- Si se recuperan filtros avanzados de Esports, conviene una ruta `/esports`
  propia; hoy la sección de la portada muestra todos los partidos en vivo.
- El kit de demo debe regenerarse para incluir este rediseño.
- `/bets` no puede mostrar los dos equipos de cada apuesta porque el contrato de
  apuestas solo devuelve `matchId`, mercado y selección. Se muestra el mercado y
  la selección; añadir nombres requeriría cambiar el backend.


## ADR-047 — Dota competitivo prepartida con SportStatsAPI (M3c)

**Estado:** aceptada para implementación (2026-11-29).

**Contexto:** comprobadas respuestas HTTP 200 del plan Free con series futuras y resultados reales. Presupuesto cero, 100 peticiones/día, 5/min y hasta 15 minutos de retraso. Uso académico local sin usuarios reales; se respeta atribución visible y condiciones del plan gratuito.

**Decisión:** fuente `SPORTSTATS`, deporte técnico `DOTA_SERIES` y prefijo `DS:` para distinguir series competitivas de mapas DOTA/OpenDota/GSI. Mercado `SERIES_WINNER`, selecciones HOME/AWAY en BO1/3/5. Persistir payloads, fixtures, presupuesto de peticiones y resultados. Refresco horario: calendario y hasta dos páginas de resultados de los últimos siete días; máximo local 80 requests/día y 5/min, sin pagos ni reintentos inmediatos. Caché compartida entre usuarios y reinicios. Resultados archivados permiten reconstruir Elo cronológico de series (K=32, prior 1500); requiere al menos un resultado por equipo, sin transformar probabilidad por BO. Margen global y redondeos existentes. La UI explicita datos atrasados con atribución.

Cerrar por hora conservadora (mínimo horario observado) o estado distinto de NS; no reabrir CLOSED ni reanudar apuestas si el feed está atrasado más de dos horas. Cambios de equipos, BO u horario después de publicar anulan el mercado; WO/cancelación/aplazamiento anulan. Final exige marcador válido acorde al BO y ganador consistente. Sin resultado a las 48 h: void. `sport_results` alimenta `market_results`; settlement no conoce el proveedor. Identidades son códigos del proveedor, sin asociar escudos por nombre: monogramas hasta un mapeo confirmado.

**Consecuencias:** no se depende de Steam ni de una suscripción. No hay apuestas de series en vivo, BO2, cuotas externas, parlays ni cashout. La cobertura y latencia son las del plan gratuito; encuentros sin historial suficiente se muestran sin cuotas. La clave solo vive en configuración local, nunca en Git ni en el navegador.


## ADR-048 — Consola administrativa operativa

**Estado:** aceptada (2026-11-29), pulido solicitado por el autor; publicación remota autorizada por el autor el 2026-11-29.

**Decisión:** navegación administrativa común, resumen operativo, listas con filtros y paginación SQL, ficha de usuario de solo lectura con historial de apuestas y ledger, auditoría consultable y salud de fuentes. Mercados de todos los deportes; reutilizar acciones existentes con formularios explícitos, motivo y confirmación dentro de la app. No añadir permisos nuevos de modificación de usuarios/roles ni alterar el settlement. Incidencias permiten investigar y anular apuestas elegibles con las reglas existentes, sin inventar resultados. Páginas de solo lectura no consultan APIs externas. Listas nuevas separadas en /api/admin/console, protegidas por ADMIN, límites 25/100 y filtros parametrizados. No exponer hashes, claves ni sesiones. Datos reales, sin métricas de relleno.

Suspensión manual persistente con flag propio; los pollers no pueden reabrirla ni borrar el motivo administrativo. Reanudar conserva las guardas de horario y feed al apostar; mercados terminales no se reabren. Se mantienen auditoría append-only, idempotencia de saldo y controles de acceso.
