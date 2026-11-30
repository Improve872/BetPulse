# M3c — Dota competitivo prepartida

Implementado 2026-11-29; ADR-047. Validación final y CI registrados en STATUS.md.

## Entrega

- SportStatsAPI Free: consultas autenticadas reales de próximos y finales; fixtures capturados en `backend/src/test/resources/sportstats/`.
- Migraciones V14–V15, series persistidas y presupuesto 80 requests/24 h, 5/min. Refresco horario; red solo backend. Sin pagos ni datos inventados.
- Series BO1/3/5, Elo cronológico con resultados reales (K32, prior1500), mínimo un resultado por equipo. Mercado SERIES_WINNER HOME/AWAY con margen y versionado; sin historial se muestra sin cuotas.
- Cierre por horario conservador o cambio de estado. Reprogramación/participantes/BO modificados después de publicar, WO y cancelación anulan. Final válido alimenta sport_results; a las 48 h sin resultado se anula. Liquidación y ledger existentes.
- IDs DS y deporte técnico DOTA_SERIES, aislados de mapas DOTA, GSI y del poller OpenDota. CLOSED no vuelve a OPEN.
- Página /dota-2, acceso en navegación, banner esports existente, filtros y torneos, boleto compartido, monogramas y atribución. Portada integra futuros y reserva del destacado. En vivo mantiene su catálogo.

## Verificación

Backend: tests de Elo, precisión, payloads, publicación, cambios de horario, walkover, historial ausente, cuota diaria/minuto, aislamiento, aceptación/cierre, payout exactly-once y devolución de hold. Frontend: lint/build/Vitest y Playwright desktop/móvil más apuesta en serie real. No se inyectan resultados ficticios en producto.

## Operación y límites

Clave backend/.env.local.properties ignorada por Git y Docker o SPORTSTATS_API_KEY por entorno. Docker compose acepta la variable. El archivo local con la clave no se copia al kit. El demo kit binario anterior debe regenerarse si se quiere distribuir este hito; la app local ejecuta el código actualizado.

Proveedor sin SLA: hasta 15 min de retraso. Resultados: hasta dos páginas de 100 de los últimos siete días por ciclo; los finales recuperados se archivan para Elo. La estabilidad longitudinal de IDs y cobertura de torneos dependen del proveedor. No incluye BO2, mercados por mapa, transición automática de IDs hacia OpenDota, escudos sin mapeo confirmado ni apuestas de series en vivo.
