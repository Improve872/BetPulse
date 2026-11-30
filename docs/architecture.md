# Arquitectura — BetPulse

## Principios

- **Monolito modular** en Java: consistencia transaccional y despliegue simple para un solo desarrollador.
- **Ingestión event-driven**: GSI/OpenDota → eventos → estado → cuotas.
- **Ledger como fuente de verdad**: doble entrada, append-only.
- **Cuotas solo en el servidor**: el cliente nunca calcula ni impone cuotas.
- **Fuente híbrida con calidad de dato**: cada mercado conoce su fuente, delay y confianza.
- **Local-first**: la demo no depende de la nube ni de una LAN.
- **Seguridad por diseño**: RBAC, auditoría, idempotencia y límites.

## Diagrama de contexto

```text
Usuario / Admin
      │ HTTPS
      ▼
BetPulse Web (Next.js) ──iframe──► Twitch / YouTube
      │ HTTPS + SSE
      ▼
Spring Boot API ─────► OpenDota API
      │
      ├────► PostgreSQL
      │
      └────► Redis (opcional)

Dota 2 (modo espectador)
      │ GSI HTTP POST
      ▼
Colector GSI (Java) ──localhost──► Spring Boot /internal/ingest
```

En desarrollo, Next.js hace proxy de `/api` al backend para evitar CORS y compartir cookies. No se usa Caddy en la primera etapa.

## Contenedores

| Contenedor | Tecnología | Responsabilidad |
|---|---|---|
| Frontend | Next.js + React + TypeScript | UI pública, admin, i18n, SSE, bet slip |
| Backend | Spring Boot 3 + Java 21 | API REST, SSE, dominio, cuotas, liquidación |
| Colector GSI | Java 21 + Javalin | Recibir GSI, validar, batchear, reenviar |
| Base de datos | PostgreSQL | Ledger, apuestas, mercados, eventos, auditoría |
| Caché | Redis (opcional) | Pub/sub, rate limiting, locks |
| Fuente externa | OpenDota | Catálogo, partidos secundarios, verificación |
| Streaming | Twitch/YouTube | iframe oficial del partido |

## Módulos del backend

| Módulo | Responsabilidad |
|---|---|
| `identity` | Registro, login, sesiones, roles |
| `catalog` | Catálogo OpenDota, poller, caché y contrato del lobby |
| `live` | Ingesta GSI, snapshots/eventos, SSE de lobby y por partido, salud del feed y resultados finales (`match_results`) |
| `markets` | Mercados, selecciones, versiones, suspensiones y resultados por mercado (`market_results`) |
| `odds` | Modelos, probabilidad, margen, historial |
| `betting` | Bet slip, validación, holds, límites |
| `wallet` | Ledger, saldos, depósitos/retiros simulados |
| `settlement` | Liquidación exactly-once, payout, void y anulación administrativa |
| `payments` | Abstracción de proveedor simulado |
| `admin` | Suspender/reanudar mercados, override de cuota, anulación de apuestas y auditoría |
| `sports` | Catálogo pre-partida de fútbol desde ESPN: fixtures, caché y feed |
| `audit` | Bitácora inmutable de acciones |
| `shared` | Errores, dinero, eventos, utilidades |

## Frontend actual

- `app/page.tsx` es un server component dinámico; obtiene el lobby con `getLobbyData()`.
- `lib/catalog.ts` consulta el backend en `BACKEND_URL` (por defecto `http://127.0.0.1:8081`) vía `GET /api/catalog/lobby`, con timeout de 7 s y `cache: "no-store"`. Si el backend no responde, devuelve lobby vacío con `feed.status=DOWN`.
- `lib/live.ts` abre `EventSource("/api/live/stream")`, escucha `lobby`, `markets` y `heartbeat`, y expone `data`, `markets`, `connection` (`connecting|connected|disconnected`) y `retry` a `HomeLobby`.
- `components/home-lobby.tsx` usa el snapshot inicial del servidor y lo reemplaza con cada evento SSE; orquesta los tres destacados, las filas por competición, el buscador, los rangos de fecha, el boleto y los modales.
- Componentes públicos: `featured-events` (destacados), `competition-rows` (tablas por competición), `sport-hero` (banner de deporte), `range-tabs`, `quick-bet-slip`, `mobile-bet-bar`, `prematch-markets-modal`, `crest` y `price-pill`. El detalle de partido usa `match-detail-modal`, `odds-button`, `team-crest` y `stream-player`.
- Tokens en `app/globals.css`: `masthead #101D34`, `paper #EEF2F6`, `surface #FFFFFF`, `ink #0F172A`, `accent #F97316`, `live #E11D48`; la arena del detalle conserva `#070D18`/`#0F1A2C`. Tipografía local con números tabulares.
- Headers de seguridad en `next.config.ts`: CSP (default-src self, frame-src Twitch/YouTube, frame-ancestors none), `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` y `Permissions-Policy` (ADR-042).
- Superficies: portada, deportes, cuenta, wallet, apuestas y admin son claros con header azul tinta; `/match/[id]` conserva la arena oscura.
- Portada: tres destacados fotográficos con cuotas dentro de la card, filas de 78 px por competición, buscador en cliente, rangos `Hoy/Mañana/Esta semana` y filtro `En vivo`. Los eventos destacados se excluyen de las filas.
- `/sports` y `/nba`: rail de competiciones (solo si hay más de una liga), banner partido con migaja y próximo encuentro, buscador y las mismas filas de la portada. `/bets`: pestañas Abiertas/Resueltas, filtro por deporte, buscador y panel de detalle con línea de tiempo.
- Header autenticado: saldo disponible junto al usuario con toggle de visibilidad persistido en `localStorage`; menú con Mi cuenta, Mi billetera, Mis apuestas, Admin (solo `ADMIN`) y Salir. En móvil se replica en el menú lateral y el saldo sigue visible. El saldo se refresca al abrir/operar la billetera, al apostar, al recuperar foco y cada 30 s.
- Escudos: `LobbyTeam.teamId` viaja desde el catálogo; `TeamCrest` consume `GET /api/catalog/teams/{id}/logo`, que redirige al CDN cacheado por `TeamLogoCache`. Fallback a monograma.
- `OddsButton` muestra etiqueta + cuota, estado suspendido, estado “en tu boleto” y flash breve cuando la cuota cambia; respeta `prefers-reduced-motion`.
- Streaming M6b: `LobbyMatch.stream` expone `provider`, `channelOrVideo`, `label` y `fallbackUrl`. El lobby muestra CTA/badge; `/match/[id]` monta `StreamPlayer` click-to-load debajo del scoreboard y consulta `/api/markets/live` para el panel de mercados. El embed no se carga hasta pulsar play.
- Admin de streams: `AdminStreamsPage` en `/admin/streams`; API `GET/POST /api/admin/streams`, `POST /{id}/enabled` y `DELETE /{id}`.
- Admin de usuarios: `AdminUsersPage` en `/admin/users`; búsqueda por email/nombre y ajuste de saldo con `ADMIN_ADJUSTMENT` (ledger `USER_AVAILABLE` contra `HOUSE`) y auditoría `WALLET_ADMIN_ADJUSTMENT`.
- Checkout de `/wallet`: `wallet-page` orquesta pasos y estados; `checkout-card` (vista previa, marca y validaciones), `checkout-wallet` (celular + OTP de Yape/Plin), `checkout-transfer` (banco, CCI y operación) y `brand-logo` (logos de métodos, locales). `lib/checkout.ts` concentra formateadores y validaciones; ningún dato sensible sale del navegador.
- Auth y wallet implementados: modal de login/registro contra la API, sesión con cookie HttpOnly + CSRF, header autenticado y página `/wallet` con depósitos/retiros e historial. `/account` muestra los datos del usuario, su wallet y el cambio de contraseña (`POST /api/auth/password`). El checkout de `/wallet` sigue el estándar de pasarela en tres pasos (monto → pago → confirmar) con tarjeta, Yape/Plin y transferencia; los datos sensibles viven solo en el navegador y el backend recibe únicamente `amountCents` e `Idempotency-Key`.
- M3a/M3b implementados: `lib/markets.ts` obtiene `GET /api/markets/live`; cards y modal muestran cuatro mercados por partida, línea, versión y estado de suspensión.
- M4 implementado: bet slip y modal móvil permiten elegir cuota y stake; `lib/bets.ts` llama a `/api/bets` con idempotencia. `/bets` muestra el historial privado.
- M5 implementado: `/bets` muestra estado, pago y fecha de liquidación; `/admin` lista apuestas en revisión/pendientes y permite anular con motivo (rol `ADMIN`).
- M2b implementado: `/match/[id]` muestra la partida propia en vivo por SSE (marcador, jugadores, net worth, timeline y Roshan). El enlace aparece en la card de "Mi partida".
- Admin de mercados implementado: `/admin/markets` lista mercados y permite suspender, reanudar o cambiar cuota; cada acción se audita y, en override, sube versión e inserta `odds_history`.
- `/sports` (M8a/M8b/M8c): calendario real desde `lib/sports.ts`; rail de ligas, banner del próximo partido, buscador, filtros de fecha y filas con `1/X/2` y total de goles. Cada fixture publica sus mercados pre-partida con cuotas del servidor y boleto reutilizando `QuickBetSlip`. Sin cobertura en vivo.
- Rediseño público (2026-11-25): header azul tinta de 64 px, navegación deportiva blanca de 56 px, portada de tres destacados y filas por competición; `/sports` y `/nba` como calendarios con rail y banner; `/bets` con pestañas, filtros y detalle. El detalle de partido conserva la arena.

## Flujo de datos

1. Dota 2 (espectando o jugando) envía GSI al colector local.
2. El colector valida token, normaliza, deduplica eventos, envía snapshots a 1 Hz y firma con HMAC; si el backend cae, guarda en spool.
3. El backend valida firma, guarda `game_snapshots`/`game_events`, actualiza `GsiLiveRegistry` y fusiona la partida en el lobby con `source=GSI`. Al terminar, guarda `match_results` con `source=GSI`.
4. El poller OpenDota refresca el catálogo cada 30 s; `CatalogService` publica un evento interno y `LiveFeedService` lo difunde por SSE (`lobby`). Al mapear cada partida, `StreamService` resuelve un stream habilitado por partida o, si no existe, por liga.
5. El motor de cuotas recalcula los mercados `MATCH_WINNER`, `TOTAL_KILLS`, `KILL_HANDICAP` y `DURATION` en cada refresco del catálogo, aplica margen, versiona si cambian las cuotas y publica por SSE (M3a/M3b).
6. OpenDota se consulta periódicamente para catálogo, partidos secundarios, pre-partida y verificación.
7. El usuario apuesta: el backend valida mercado, versión, cuota, límites y saldo; retiene fondos, registra la apuesta y su estado inicial `PLACED` (M4).
8. Cuando los mercados de una partida se cierran, `MatchResultService` encola `match_results` y consulta OpenDota `/matches/{id}` con backoff hasta guardar el resultado final y los objetivos (primera sangre, torres, Roshan).
9. `MarketResultService` convierte ese resultado en un resultado por mercado (`market_results`): `SETTLED` con selección ganadora o `VOID`, y cierra el mercado como `SETTLED`/`VOID`. Es idempotente.
10. `SettlementService` liquida cada apuesta una sola vez desde `market_results`: paga al ganador, mueve el stake a la casa o reembolsa el void, actualiza `bets` y escribe `audit_logs`. El admin puede anular con motivo.
11. Depósitos/retiros simulados pasan por la abstracción de pagos y el ledger.
12. En paralelo, `sports` consulta el scoreboard de ESPN para las cinco grandes ligas de fútbol, normaliza los partidos programados y los publica en `/api/sports/fixtures`; `/sports` los muestra con escudos, cuenta atrás y cuotas.
13. `FootballMarketService` crea/actualiza los mercados `MATCH_RESULT_1X2` y `TOTAL_GOALS` con el modelo Poisson sobre la tabla real de ESPN, los cierra en el kickoff y registra una fila `PENDING` en `sport_results`.
14. `PrematchResultService` consulta el scoreboard de ESPN por fecha de kickoff y completa `sport_results` (`READY`/`VOID`); desde ahí `MarketResultService` y `SettlementService` liquidan sin conocer ESPN.
15. NBA repite la tubería con `BasketballFixturesService`, `BasketballMarketService` y el mismo publicador/resultado. `markets.sport = 'BASKETBALL'` y `TOTAL_POINTS` con modelo normal; el resultado incluye prórroga.

## Fuente híbrida

| Fuente | Uso | Frecuencia | Calidad |
|---|---|---|---|
| GSI | Partido propio (espectando o bots) | 1 Hz al backend | Alta; en bots solo datos locales |
| OpenDota `/live` | Partidos secundarios | 30–60 s | Media, con delay |
| OpenDota histórico | Ratings, calibración, verificación | Bajo demanda | Alta para histórico |
| GSI League | Series, streams, torneo | Con el feed | Alta |
| ESPN scoreboard | Fixtures, resultados y tablas de fútbol y NBA | 2–5 min | Media; API no oficial, sin SLA |

Reglas:

- El partido GSI es el principal de la demo.
- Los partidos OpenDota se muestran con etiqueta de delay y mercados más conservadores.
- Si el feed se atrasa, se suspenden mercados.
- La liquidación del partido GSI se verifica con OpenDota cuando exista `match_id`.
- OpenDota `/live` puede informar `is_watch_eligible` y `delay`; usarlos para decidir qué partido espectar.

> Implementación M2a: el backend es la única fuente del catálogo. El poller (`CatalogScheduler` + `CatalogService`) mantiene un snapshot en memoria; `GET /api/catalog/lobby` lo expone y `GET /api/live/stream` lo difunde por SSE. El frontend ya no llama OpenDota. La caché se pierde al reiniciar el backend y se reconstruye con el primer poll. No se usan cuotas ni datos simulados.

> Implementación del feed competitivo (2026-11-01): las partidas con `league_id > 0` de OpenDota `/live` se priorizan sobre las ranked y muestran el nombre de liga resuelto con `/leagues/{id}` (caché de 6 h). No hace falta espectar ni abrir Dota 2: las cuotas se mueven con marcador y tiempo. Steam `GetLiveLeagueGames` queda como enriquecimiento opcional cuando exista API key. Al cerrarse los mercados de un partido, `MatchResultService` persiste el resultado final en `match_results` para M5.

> Implementación "Mi partida" (2026-11-01): el colector definitivo normaliza GSI, deduplica eventos, envía a 1 Hz, firma con HMAC y usa spool ante caídas. El backend expone `POST /internal/ingest`, guarda snapshots/eventos e incorpora la partida al lobby con `source=GSI`. La UI la muestra en una sección separada; en modo bots se etiqueta "Práctica" y el stake se limita a S/ 100. Al recibir `POST_GAME`, el resultado se guarda con `source=GSI` para M5.

> Mercados de eventos (2026-11-01): en partidas GSI se publican además `FIRST_BLOOD`, `FIRST_TOWER` y `NEXT_ROSHAN` con cuotas 50/50 (margen 6%). Se cierran al llegar el evento; Roshan solo en espectador. Al terminar, `match_results.objectives` se arma desde todos los `game_events`, y el resolver acepta formatos GSI y OpenDota.

> SSE por partido y cierre con gracia (2026-11-01): `GET /api/matches/{id}` y `/api/matches/{id}/stream` exponen la partida propia completa; `IngestService` publica cada snapshot. Los eventos críticos suspenden mercados 3 s (`EVENT_SUSPENSION`) y la pausa usa `MATCH_PAUSED`. `close-grace` (120 s) evita cerrar mercados por una desaparición transitoria del feed.

## Modelo de datos (alto nivel)

- `users`, `roles`
- `wallets`, `ledger_accounts`, `ledger_transactions`, `ledger_entries`
- `idempotency_keys`
- `matches`, `tournaments`, `teams`, `players`, `match_participants`
- `collector_sessions`, `game_snapshots`, `game_events`, `ingestion_health`
- `match_results` (resultado final verificado y objetivos de la partida)
- `sport_results` (resultado final pre-partida de fútbol/NBA: marcador, ganador, void)
- `market_results` (resultado por mercado: ganador o void)
- `settlements` (liquidación única por apuesta, con transacción de ledger)
- `audit_logs` (append-only: liquidaciones y anulaciones)
- `markets.source` (`OPENDOTA`/`GSI`/`ESPN`), `markets.practice` (partida local) y `markets.sport` (`DOTA`/`SOCCER`/`BASKETBALL`)
- `game_snapshots`, `game_events`, `match_state`
- `match_streams` (stream oficial por partida o liga; provider, canal/video, enabled y fallback)
- `markets`, `selections`, `odds_history`, `market_suspensions`
- `bets`, `bet_selections`, `bet_status_history`
- `settlements`, `payouts`
- `deposits`, `withdrawals`, `payment_intents`
- `idempotency_keys`, `audit_logs`, `outbox_events`

> Sesión de M1: `HttpSession` en memoria con cookie `BETPULSE_SESSION`; no hay tabla `sessions`. Al reiniciar el backend se pierden las sesiones, aceptable en local-first. Si la demo lo requiere, se migrará a Spring Session JDBC.

> Implementación actual: V3 crea `markets`, `selections` y `odds_history`; V4 crea `bets` y `bet_status_history`. Las apuestas simples guardan snapshots de mercado, selección, versión y cuota aceptada, y referencian la transacción de hold del ledger.
- `stream_sources`, `model_versions`, `feature_snapshots`
- `collector_sessions`, `ingestion_health`

Constraints clave:

- `wallets.available_cents >= 0`, `wallets.held_cents >= 0`.
- `ledger_entries` suma cero por transacción.
- `bets` unique `(user_id, idempotency_key)`.
- `settlements` unique `bet_id`.
- `game_events` unique `(match_id, event_id)`.
- `sport_results` unique `match_id`; `READY` exige marcador y ganador.
- `odds_history` append-only.
- `audit_logs` append-only.

## API y eventos

- REST para auth, catálogo, mercados, apuestas, wallet, pagos y admin.
- Auth: `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `POST /api/auth/password` y `GET /api/auth/me` (incluye `createdAt`).
- Catálogo actual: `GET /api/catalog/lobby` (público, incluye `stream` por partida), `GET /api/catalog/teams/{teamId}/logo` (redirección cacheada al CDN de escudos), `GET /api/markets/live` (público) y `GET /api/live/health`.
- Fútbol pre-partida: `GET /api/sports/fixtures` (público) devuelve las ligas con partidos programados, escudos y estado del feed (ADR-043).
- Apuestas autenticadas: `POST /api/bets` con `Idempotency-Key`, `GET /api/bets` y `GET /api/bets/{id}`.
- Admin de streams: `GET/POST /api/admin/streams`, `POST /api/admin/streams/{id}/enabled` y `DELETE /api/admin/streams/{id}` (rol `ADMIN`, auditado).
- Admin de usuarios: `GET /api/admin/users?query=` y `POST /api/admin/users/{userId}/wallet-adjustments` con `Idempotency-Key` (rol `ADMIN`, ledger y auditoría).
- SSE actual: `GET /api/live/stream` con eventos `lobby`, `markets` y `heartbeat`. Los eventos de mercados se emiten después del commit de la sincronización.
- Endpoint interno `/internal/ingest` con HMAC para el colector (M2b).
- `Idempotency-Key` en apuestas, depósitos y retiros.
- Rate limiting en memoria por ruta y método (`RateLimitFilter`, ADR-042): login, registro, cambio de contraseña, apuestas, wallet, admin e ingesta.
- OpenAPI como contrato.
- Errores estandarizados sin filtrar detalles internos.

### Evento normalizado

```json
{
  "eventId": "9062061787:12345",
  "matchId": "9062061787",
  "source": "GSI",
  "seq": 12345,
  "gameTime": 1765,
  "receivedAt": "2026-10-25T20:00:00Z",
  "type": "KILL",
  "payload": {}
}
```

### Mensaje SSE actual (M2a)

```text
event: lobby
data: {"live":[...],"recent":[...],"updatedAt":"...","feed":{"source":"OPENDOTA","status":"LIVE",...}}

event: heartbeat
data: {"at":"2026-10-27T03:49:26Z"}
```

### Mensaje SSE futuro (cuotas)

```json
{
  "type": "ODDS_UPDATED",
  "matchId": "9062061787",
  "marketId": "uuid",
  "version": 7,
  "selections": [
    { "id": "radiant", "odds": 1.52 },
    { "id": "dire", "odds": 2.48 }
  ]
}
```

### Apuesta

```json
{
  "marketId": "uuid",
  "selectionId": "radiant",
  "stakeCents": 1000,
  "expectedOdds": 1.72,
  "marketVersion": 5,
  "idempotencyKey": "bet-..."
}
```

## Despliegue

### Desarrollo

- PostgreSQL en Docker.
- Backend, frontend y colector nativos.
- Dota 2 en modo espectador en la misma PC.
- Next.js proxy `/api` → `http://localhost:8081` (el 8080 está ocupado por Jenkins en la PC de desarrollo).

### Presentación en laptop

- Docker Compose con PostgreSQL, backend y frontend; no requiere Java, Node ni PostgreSQL en el host.
- Solo se publica el frontend en `3000`; backend y base de datos quedan en la red interna. El frontend proxya `/api` a `http://backend:8081`.
- Frontend con `output: "standalone"`; backend sobre JRE 21 Alpine; PostgreSQL 17 con volumen nombrado.
- El demo kit (`demo-kit/`) incluye compose, scripts y un `.tar` con las imágenes para cargarlas sin registro.
- No incluye colector ni GSI en la demo; OpenDota alimenta el catálogo y requiere internet.
- Probar arranque, SSE, flujos de cuenta/wallet/apuestas/admin y reset de base antes de la presentación.
- Si no hay internet, la app abre pero el lobby queda vacío; usar hotspot o video de respaldo.

## Requisitos no funcionales

- **Latencia:** evento GSI → UI ≤ 2 s p95; recálculo ≤ 500 ms; apuesta ≤ 1 s.
- **Consistencia:** ledger invariante; sin saldos negativos; settlement exactly-once.
- **Disponibilidad:** demo estable 30 min; reconexión SSE; spool del colector.
- **Seguridad:** OWASP ASVS nivel 1/2; RBAC; auditoría; rate limiting.
- **Usabilidad:** responsive; ES/EN; legible en proyector.
- **Observabilidad:** salud del feed, lag, desbalance de ledger, auditoría.
- **Mantenibilidad:** módulos, tests, documentación, ADRs.
- **Portabilidad:** Docker en Windows; ejecución local.

## Riesgos técnicos

- GSI no entrega datos de partidas no espectadas.
- Delay de DotaTV afecta la sensación de tiempo real.
- OpenDota puede limitar requests.
- Concurrencia en wallet y settlement.
- Docker puede consumir RAM en exceso.
- Streaming puede fallar sin internet.

Mitigaciones: modo espectador, híbrido, caché/backoff, tests de concurrencia, Docker solo PostgreSQL, ocultar streaming si falla.

## Decisiones relacionadas

Ver `docs/decisions.md` (ADR-001 a ADR-025).


## M3c — Series Dota prepartida

`DotaSeriesService` consulta SportStatsAPI desde backend y persiste payloads en `dota_series`. `sportstats_requests` y `sportstats_state` conservan el presupuesto y el refresco entre reinicios. Tick local cada minuto para cierres; red una vez por hora: calendario y hasta dos páginas de 100 resultados de los últimos siete días. Tope conservador de 80 peticiones en 24 h y 5/min, compartido entre procesos por bloqueo SQL. Los reads públicos no consumen proveedor.

`GET /api/sports/dota/fixtures` normaliza al contrato de fixtures existente. `DotaSeriesModel` reconstruye Elo desde finales archivados; `PrematchMarketPublisher` publica con fuente SPORTSTATS e historial ELO_SERIES_V1. `DOTA_SERIES` y `DS:` aíslan los mapas en vivo. El poller OpenDota solo encola mercados DOTA. Resultados finales entran en `sport_results`, sin cambios en el núcleo de settlement.

Frontend `/dota-2`: cuerpo claro, banner esports local, torneos, buscador, fechas, boleto compartido, monogramas sin mapeos especulativos. Portada incluye próximos y destacado de reserva. Navegación En vivo vuelve al catálogo existente. Atribución visible del proveedor; no hay pagos ni consultas del navegador al proveedor. Migraciones V14–V15.


## Consola administrativa (ADR-048)

`/admin` es el resumen operativo. `/admin/bets`, `/admin/markets`, `/admin/users`, `/admin/users/[id]`, `/admin/incidents`, `/admin/audit` y `/admin/streams` comparten AdminShell y navegación responsive. AdminConsole consume `/api/admin/console/*`: modelos de lectura protegidos por ADMIN, filtros SQL parametrizados y páginas de 25 filas con conteo total y orden estable. Ficha: datos básicos, apuestas, entradas del ledger y actividad administrativa; no expone contraseñas ni sesiones. Auditoría filtrable por fecha de Lima, responsable/acción/elemento; detalles expandibles.

El dashboard agrega datos reales: usuarios, apuestas abiertas/en revisión, saldo retenido, retorno potencial, exposición por deporte y cachés de fuentes. La cuota SportStats se lee desde PostgreSQL; esta vista no consume el proveedor. Incidencias enlaza resultados pendientes >6 h y apuestas NEEDS_REVIEW para investigar; no establece ganadores manuales.

AdminActionDialog centraliza motivo, revisión explícita y confirmación; errores conservan el formulario y los reintentos de saldo mantienen Idempotency-Key. Transmisiones usa el mismo diálogo para eliminar o cambiar disponibilidad y guarda el motivo en auditoría. `markets.admin_suspended` persiste el bloqueo manual; el poller conserva su motivo. Al levantar el bloqueo de un mapa Dota, se espera un nuevo snapshot confiable antes de reabrir. Mercados prepartida requieren kickoff futuro y resultado PENDING. Migración V16.
