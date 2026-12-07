# Plan de Mantenimiento (entrega 100 %)

## 1. Cron jobs

### 1.1 Jobs de la aplicación (Spring `@Scheduled`)

Implementados en `backend/src/main/java/com/sg/farmacia/maintenance/MantenimientoScheduler.java`, con expresiones cron configurables en `application.properties` (zona `America/Lima`). Se pueden apagar con `app.mantenimiento.habilitado=false`.

| Job | Cron | Qué hace |
|---|---|---|
| `retirar-lotes-vencidos` | `0 0 1 * * *` (01:00 diario) | Desactiva los lotes vencidos para que el FEFO no los use; registra las unidades a dar de baja (merma) |
| `alertas-inventario` | `0 0 7 * * *` (07:00 diario) | Lista lotes con stock ≤ mínimo y por vencer en 30 días; actualiza las métricas de inventario |
| `verificar-cajas-abiertas` | `0 0 * * * *` (cada hora) | Avisa de cajas abiertas por más de 16 h (cierre/arqueo olvidado) |

Cada ejecución deja en el log su duración y resultado, y queda registrada para consulta:

```bash
GET  /api/v1/mantenimiento/estado                       # jobs y última ejecución (ADMIN)
POST /api/v1/mantenimiento/jobs/retirar-lotes-vencidos  # ejecución manual (ADMIN)
GET  /actuator/scheduledtasks                           # cron registrados
```

### 1.2 Jobs del sistema operativo

`scripts/crontab.example` (Linux) y `scripts/registrar-tareas-windows.ps1` (Programador de tareas de Windows):

| Tarea | Frecuencia |
|---|---|
| Respaldo de la BD (`backup-db`) | Diario 02:00 |
| Health check (`healthcheck`) | Cada 5 minutos |
| Limpieza de imágenes Docker y logs antiguos | Domingo 03:30 |

Los respaldos van en el sistema operativo y no dentro de la app para que funcionen aunque el backend esté caído.

## 2. Respaldos (backups)

| Aspecto | Política |
|---|---|
| Herramienta | `mysqldump --single-transaction --routines --triggers --events` (consistente sin bloquear tablas InnoDB) |
| Scripts | `scripts/backup-db.sh` (Linux, `.sql.gz`) y `scripts/backup-db.ps1` (Windows/XAMPP, `.sql.zip`); detectan solos si MySQL corre en Docker (`sgf-mysql`) o local |
| Frecuencia | Diario 02:00 y antes de cada despliegue (`deploy.sh`) |
| Retención | 14 días (`BACKUP_RETENTION_DAYS`); los más antiguos se borran solos |
| Integridad | Se comprueba que el volcado terminó (`Dump completed`), que el archivo no está vacío, y se guarda su checksum SHA-256 |
| Ubicación | `backups/` (fuera de Git) + copia externa recomendada (regla 3-2-1: 3 copias, 2 medios, 1 fuera del servidor), p. ej. `rclone` a la nube |
| RPO / RTO | Pérdida máxima de datos: 24 h · tiempo de recuperación objetivo: < 30 min |

### Restauración

```bash
./scripts/restore-db.sh backups/farmacia_db_20261206_020000.sql.gz          # Linux
.\scripts\restore-db.ps1 -Archivo backups\farmacia_db_20261206_020000.sql.zip  # Windows
```

Ambos verifican el checksum, piden escribir `RESTAURAR`, hacen un respaldo del estado actual antes de reemplazarlo y luego restauran. **Prueba de restauración mensual** en un entorno aparte para comprobar que los respaldos sirven.

## 3. Scripts de mantenimiento

| Script | Propósito |
|---|---|
| `scripts/deploy.sh` | Respaldo previo → `mvnw verify` → build de imágenes → `docker compose up -d` → health check |
| `scripts/backup-db.sh` / `.ps1` | Respaldo con verificación, checksum y rotación |
| `scripts/restore-db.sh` / `.ps1` | Restauración segura con confirmación |
| `scripts/healthcheck.sh` / `.ps1` | Verificación de backend y frontend con alerta por webhook |
| `scripts/registrar-tareas-windows.ps1` | Registra las tareas programadas en Windows |
| `scripts/crontab.example` | Plantilla de cron para Linux |

## 4. Tipos de mantenimiento

| Tipo | Actividades en el SGF | Frecuencia |
|---|---|---|
| **Correctivo** | Corregir incidencias (flujo de *issues* → rama `fix/*` → PR con pruebas) | Según incidencia |
| **Preventivo** | Revisar logs de error, espacio en disco, prueba de restauración, rotación de secretos (`JWT_SECRET`, `APIPERU_TOKEN`) | Semanal / mensual / semestral |
| **Adaptativo** | Actualizar dependencias (Spring Boot, Next.js, MySQL) revisando el reporte de OWASP Dependency-Check | Mensual |
| **Perfectivo** | Mejoras de rendimiento a partir de las métricas (p95 por endpoint, índices) | Trimestral |

## 5. Calendario

| Frecuencia | Tarea |
|---|---|
| Cada 5 min | Health check automático |
| Cada hora | Job de cajas abiertas |
| Diario | 01:00 lotes vencidos · 02:00 backup · 07:00 alertas de inventario · revisión de `farmacia-error.log` |
| Semanal | Escaneo de dependencias (CI lunes 06:00), limpieza Docker, revisión de métricas y eventos de seguridad |
| Mensual | Prueba de restauración, actualización de dependencias, revisión de usuarios activos |
| Semestral | Rotación de secretos y contraseñas de BD |

## 6. Gestión de cambios

Todo cambio sigue el flujo del repositorio (rama `feature/*` o `fix/*` → Pull Request → CI verde → revisión de un compañero → `main`), con mensajes *Conventional Commits*. Las versiones desplegadas se etiquetan (`APP_VERSION`) para poder volver atrás.
