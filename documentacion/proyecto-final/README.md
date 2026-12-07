# Proyecto Final — Sistema de Gestión de Farmacia (SGF)

Entregables técnicos del proyecto final del curso **Herramientas de Desarrollo**, organizados según la consigna y la rúbrica:

| Etapa de la consigna | Avance | Documento | Evidencia en el código |
|---|:---:|---|---|
| Pruebas de software (Taller de Testing) | 60 % | [02-informe-pruebas-software.md](02-informe-pruebas-software.md) | `backend/src/test/**` (98 pruebas, JaCoCo) |
| Pruebas de seguridad (Taller de Seguridad) | 70 % | [03-informe-pruebas-seguridad.md](03-informe-pruebas-seguridad.md) | `SecurityConfig`, `LoginAttemptService`, `SeguridadApiIntegrationTest`, perfil Maven `security` |
| Despliegue (Maven + servidores) | 80 % | [04-plan-despliegue.md](04-plan-despliegue.md) | `pom.xml`, `application-{dev,prod}.properties`, `Dockerfile`s, `docker-compose.yml`, `scripts/deploy.sh` |
| Monitoreo (logs, rendimiento, salud) | 90 % | [05-plan-monitoreo.md](05-plan-monitoreo.md) | Actuator, `logback-spring.xml`, `RequestTracingFilter`, `InventarioHealthIndicator`, `scripts/healthcheck.*` |
| Mantenimiento (cron jobs, backups, scripts) | 100 % | [06-plan-mantenimiento.md](06-plan-mantenimiento.md) | `MantenimientoScheduler`, `scripts/backup-db.*`, `scripts/restore-db.*`, `scripts/crontab.example` |
| Anexo: diagramas de arquitectura | — | [01-arquitectura.md](01-arquitectura.md) | — |
| Anexo: referencias bibliográficas | — | [07-referencias.md](07-referencias.md) | — |

## Resumen de lo incorporado en esta entrega

- **Validaciones** en todas las capas: Bean Validation en los 23 DTO de entrada (formatos, rangos, reglas cruzadas como precio de venta ≥ costo y dígito verificador del RUC), reglas de negocio en servicios (no vender lotes vencidos, el lote debe pertenecer al producto, anulación solo de ventas del turno) y validación en todos los formularios del frontend (`frontend/src/lib/validaciones.ts`), que además muestra en cada campo los errores que devuelve el backend.
- **Anulación de ventas (RF-10 / Proceso 05)**: `PATCH /api/v1/ventas/{id}/anular`, solo ADMIN, reincorpora el stock a cada lote, revierte puntos de Cliente Amigo y registra el egreso en la caja abierta; botón «Anular» en el historial de ventas.
- **Seguridad**: secretos fuera del repositorio, bloqueo por fuerza bruta en el login (429), respuestas 401/403 en JSON, encabezados de seguridad, CORS configurable, errores 500 sin filtrar detalles internos, contraseñas de 8+ caracteres con letra y número.
- **Despliegue**: perfiles `dev`/`prod`/`test`, JAR `farmacia-api.jar` con build-info, imágenes Docker multi-etapa, `docker-compose.yml` con MySQL + backend + frontend y health checks.
- **Monitoreo**: Spring Boot Actuator (`health`, `info`, `metrics`, `prometheus`), métricas de negocio, ID de correlación por petición, detección de peticiones lentas y logs rotativos.
- **Mantenimiento**: 3 cron jobs `@Scheduled` (lotes vencidos, alertas de inventario, cajas abiertas), endpoint de administración de jobs, scripts de backup/restauración con rotación y checksum para Linux y Windows.
