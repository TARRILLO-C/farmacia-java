# Plan de Monitoreo (avance 90 %)

El monitoreo del SGF se apoya en tres pilares: **logs**, **herramientas de rendimiento (métricas)** y **herramientas de salud (health checks)**.

## 1. Logs

| Aspecto | Implementación |
|---|---|
| Librería | SLF4J + Logback (`backend/src/main/resources/logback-spring.xml`) |
| Destinos | Consola (para `docker logs`), `logs/farmacia.log` (INFO+), `logs/farmacia-error.log` (solo ERROR) |
| Rotación | Diaria y por 20 MB, comprimida en `logs/archivo/*.gz`; 30 días (90 para errores), tope de 1 GB |
| Correlación | `RequestTracingFilter` asigna un **X-Request-Id** a cada petición, lo pone en el MDC (`[req:xxxx]` en cada línea) y lo devuelve en la respuesta. Un error 500 muestra ese código al usuario para buscarlo en el log |
| Log de acceso | `GET /api/v1/productos -> 200 en 35 ms` por cada llamada a la API |
| Eventos de negocio | Venta procesada/anulada, lotes retirados, alertas de stock, cajas abiertas |
| Eventos de seguridad | Prefijo `SEGURIDAD:` (login fallido, bloqueo por fuerza bruta) |
| Niveles por entorno | `dev`: DEBUG para `com.sg.farmacia`; `prod`: INFO y SQL en WARN; cambio en caliente con `/actuator/loggers` |

Consultas útiles:

```bash
docker logs -f sgf-backend | grep -E "ERROR|WARN|LENTA"
grep "req:3f9a1c2b" logs/farmacia.log            # toda la traza de una petición
grep "SEGURIDAD" logs/farmacia.log | tail
```

## 2. Rendimiento (métricas)

Spring Boot Actuator + Micrometer, exportable a **Prometheus/Grafana** en `/actuator/prometheus` (solo ADMIN).

| Métrica | Qué mide | Umbral de alerta |
|---|---|---|
| `http.server.requests` (p50, p95, p99 por endpoint) | Tiempo de respuesta de la API | p95 > 1 s durante 5 min |
| Log `PETICION LENTA` | Peticiones que superan `app.monitoring.slow-request-ms` (1000 ms) | > 10 por hora |
| `jvm.memory.used`, `jvm.gc.pause`, `jvm.threads.live` | Salud de la JVM | heap > 85 % |
| `hikaricp.connections.active` / `pending` | Pool de conexiones a MySQL | pending > 0 sostenido |
| `process.cpu.usage`, `system.cpu.usage` | CPU | > 80 % por 10 min |
| `farmacia.ventas.procesadas{comprobante}` | Ventas por tipo de comprobante | caída a 0 en horario de atención |
| `farmacia.ventas.monto` | Importe de ventas (resumen) | — |
| `farmacia.ventas.anuladas` | Anulaciones | > 5 por día |
| `farmacia.auth.login.fallidos` / `.bloqueos` | Intentos de acceso fallidos | > 20 por hora |
| `farmacia.inventario.lotes.stock_bajo` / `.por_vencer` | Alertas de inventario (las actualiza el job de las 07:00) | > 0 |
| `farmacia.caja.abiertas_prolongadas` | Cajas sin cierre por más de 16 h | > 0 |

Consulta rápida sin Prometheus:

```bash
TOKEN=...   # JWT de un ADMIN
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/actuator/metrics/http.server.requests?tag=uri:/api/v1/ventas"
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/actuator/metrics/farmacia.ventas.procesadas
```

Ejemplo de configuración de Prometheus:

```yaml
scrape_configs:
  - job_name: sgf-backend
    metrics_path: /actuator/prometheus
    authorization: { type: Bearer, credentials_file: /etc/prometheus/sgf.token }
    static_configs: [{ targets: ['backend:8080'] }]
```

## 3. Salud del sistema (health checks)

| Endpoint | Acceso | Uso |
|---|---|---|
| `/actuator/health` | Público (estado) / ADMIN (detalle) | Monitoreo externo, balanceador |
| `/actuator/health/liveness` | Público | `HEALTHCHECK` del contenedor: ¿el proceso está vivo? |
| `/actuator/health/readiness` | Público | ¿Puede recibir tráfico? |
| `/actuator/info` | Público | Versión, fecha de build, Java, SO |
| `/actuator/scheduledtasks` | ADMIN | Cron jobs registrados |

Componentes del health: `db` (MySQL), `diskSpace` (umbral 500 MB), `ping`, `livenessState`, `readinessState` y el indicador propio **`inventario`** (`InventarioHealthIndicator`), que reporta lotes vencidos aún activos, lotes con stock bajo y por vencer en 30 días.

Verificación externa: `scripts/healthcheck.sh` (cron cada 5 min) o `scripts/healthcheck.ps1` (Programador de tareas), que registran en `logs/healthcheck.log` y envían una alerta a un webhook (Slack/Discord/Teams) si se define `ALERT_WEBHOOK_URL`. Docker reinicia automáticamente un contenedor *unhealthy* gracias a `restart: unless-stopped`.

## 4. Procedimiento de respuesta

| Alerta | Primera acción |
|---|---|
| Health DOWN (`db`) | `docker compose ps`, `docker logs sgf-mysql`; reiniciar MySQL; verificar disco |
| Error 500 reportado por usuario | Buscar el código `req:` en `farmacia-error.log` |
| p95 alto | Revisar `http.server.requests` por URI y `hikaricp.connections.pending`; revisar índices |
| Bloqueos de login en aumento | Revisar IPs en logs `SEGURIDAD:`; bloquear en firewall si es un ataque |
| `inventario.requiereAtencion = true` | Avisar al farmacéutico: retirar vencidos y generar pedido de compra |

## 5. Responsables y frecuencia

| Actividad | Frecuencia | Responsable |
|---|---|---|
| Revisión de health/alertas automáticas | Continua (cada 5 min) | Script + responsable de TI |
| Revisión de `farmacia-error.log` | Diaria | Desarrollador de turno |
| Revisión de métricas de rendimiento | Semanal | Líder técnico |
| Revisión de eventos de seguridad | Semanal | Responsable de seguridad |
