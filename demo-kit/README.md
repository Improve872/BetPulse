# BetPulse — kit de demo

Demo local con **frontend + backend + PostgreSQL** en Docker. No incluye Dota 2,
GSI ni colector.

## Requisitos

- Windows 10/11 x64.
- Docker Desktop instalado y **abierto** (WSL2 funcionando).
- Internet para que OpenDota alimente el lobby y ESPN el calendario de fútbol
  y NBA. SportStatsAPI Free alimenta Dota prepartida si configuras su clave.
- Puerto `3000` libre (o usa `-Port 3100`).

## Primera vez

1. Copia esta carpeta a `C:\BetPulseDemo` (no la ejecutes desde el USB).
2. Abre PowerShell en esa carpeta.
3. Ejecuta:

```powershell
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

El script:

- Comprueba `images.json` e instala el tar si las imágenes faltan o pertenecen a una versión anterior.
- Levanta PostgreSQL, backend y frontend.
- Espera a que los tres estén saludables.
- Abre `http://localhost:3000`.

Primer arranque: 30–60 segundos. Los siguientes: 10–15 segundos.

## Credenciales

- Admin: `admin@betpulse.local` / `Admin123!`
- Usuario: regístralo desde la interfaz. No hay usuario demo fijo.

Puedes cambiar el admin en `.env` **antes del primer arranque**. Si la base ya
se creó, el cambio no se aplica hasta hacer `reset.ps1`.

## Flujo sugerido

1. Portada: tres destacados fotográficos, filas por competición, buscador y
   boleto de 300 px.
2. Registro e inicio de sesión.
3. Mi cuenta y cambio de contraseña.
4. Saldo en el header (ojo para ocultarlo).
5. Billetera: tarjeta, Yape/Plin o transferencia; comprobante con nuevo saldo.
6. Fútbol: `/sports` con rail de competiciones, banner del próximo partido,
   cuotas y apuesta.
7. NBA: `/nba` con ganador y total de puntos.
8. Mis apuestas: pestañas Abiertas/Resueltas, filtros y panel de detalle.
9. Dota prepartida: `/dota-2`, BO y ganador de serie; requiere clave gratuita.
10. Admin: dashboard, apuestas, mercados de todos los deportes, ficha de usuario, auditoría, incidencias y transmisiones.
11. Anular una apuesta para ver el reembolso y la auditoría.

## Dota 2 en esta demo

El kit incluye Dota prepartida en `/dota-2` y el catálogo en vivo de OpenDota.
No incluye colector ni GSI. Para los próximos encuentros, añade tu clave gratuita
solo al archivo local `.env`:

```dotenv
SPORTSTATS_API_KEY=tu_clave
```

Después ejecuta `start.ps1` de nuevo. El primer refresco se inicia unos 15 s
tras arrancar backend. La caché y el presupuesto persisten en PostgreSQL:
máximo local 80 consultas/24 h, 5/min; datos con hasta 15 min de demora.
Sin clave, fútbol, NBA y Dota en vivo siguen disponibles. No se inventan partidos.
Las series sin historial suficiente se muestran sin cuotas.

Para GSI usa el stack de desarrollo con colector, como indica `docs/demo.md`.
La clave no se incluye en las imágenes ni en el tar; no subas tu `.env` a GitHub.

## Actualizar un kit anterior

Copia los archivos nuevos, incluido `images.json` y el tar. `start.ps1` compara
los IDs esperados con los instalados, carga la versión correcta y recrea los
servicios sin borrar la base. Flyway aplica V1–V16 según corresponda. No hace
falta `reset.ps1` para actualizar; ese comando borra los datos.

## Comandos

```powershell
# Levantar y abrir el navegador
.\start.ps1

# Usar otro puerto
.\start.ps1 -Port 3100

# Detener conservando datos
.\stop.ps1

# Detener y borrar la base (demo limpia)
.\reset.ps1

# Ver estado y logs
docker compose ps
docker compose logs -f backend
```

## Problemas comunes

- **Docker no está corriendo:** abre Docker Desktop y espera a que diga “Engine running”.
- **Puerto ocupado:** `.\start.ps1 -Port 3100`.
- **No cargan imágenes:** verifica que `betpulse-demo-images.tar` esté junto al `docker-compose.yml`.
- **Lobby vacío:** revisa internet; OpenDota es la fuente de partidas.
- **Sin Dota:** comprueba `/dota-2` y la clave local para prepartida; el catálogo en vivo depende de OpenDota.
- **`/sports` o `/nba` sin cuotas:** espera ~30 s tras arrancar; el backend consulta ESPN
  y publica los mercados en el primer ciclo. Si ESPN está caído, el calendario
  queda vacío o sin cuotas y Dota no se afecta.
- **Sin partidos en `/sports` o `/nba`:** ESPN solo publica partidos programados en los
  próximos 10 días; en fechas sin calendario la página queda vacía.
- **Pantalla de advertencia de Windows:** ejecuta el `.ps1` con `-ExecutionPolicy Bypass` como se indica arriba.

## Alcance de los deportes

Fútbol y NBA son **solo pre-partida**: hay calendario, cuotas y apuestas, pero
no hay cobertura ni apuestas en vivo. Los mercados se cierran en el kickoff.

## Nota

Este kit es para una demo local. No expongas el puerto a internet ni uses
contraseñas reales. Para producción se cambian secretos, HTTPS y el proveedor
de pagos.
