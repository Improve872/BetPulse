# Pulido administrativo — ADR-048

Solicitado por el autor como mejora de la app; no añade pagos ni nuevos deportes. El autor autorizó publicar M3c y el pulido administrativo en GitHub el 2026-11-29.

## Entrega

- Shell administrativo con siete secciones, navegación común, estado activo y acceso de solo ADMIN.
- Resumen con métricas y exposición reales, salud de caches y presupuesto local SportStats.
- Mercados de todos los deportes, búsqueda por equipo/mercado/ID y filtros de estado/deporte.
- Apuestas con filtros, investigación, acceso a usuario y anulación con devolución existente.
- Usuarios paginados, ficha con apuestas, ledger y auditoría; crédito/débito confirmado y motivo obligatorio.
- Auditoría con fechas de Lima, búsqueda y detalles expandibles. Incidencias >6 h y apuestas en revisión.
- Paginación SQL de 25 filas, estados de carga/error/vacío, limpieza de filtros y actualización explícita.
- Diálogos en app, sin prompt/confirm nativos; revisión, motivo, confirmación, bloqueo durante envío y reintento estable para saldo.
- Bloqueo manual persistente y reanudación segura; migración V16.

## Límites

No incluye edición de roles/bloqueo de cuentas, asignación manual de ganador, aprobación doble, exportaciones ni MFA. Transmisiones conserva su formulario de configuración y listado existente dentro de la navegación común. La nueva consola está redactada en español; no amplía las traducciones del resto del producto. Kit binario de demo pendiente de regeneración.


## Evidencia local

Backend: 156 pruebas verdes; se añadieron permisos de consola, consultas reales, filtros multideporte, paginación estable, fechas, ausencia de secretos y persistencia del bloqueo manual. Frontend: 18 tests, lint y build de producción verdes. Playwright administrativo: navegación desktop/móvil, ficha/ledger/auditoría, denegación anónima, suspensión/reanudación y reintento de ajuste con respuesta perdida sin duplicar saldo. El ajuste temporal se revierte al terminar.
