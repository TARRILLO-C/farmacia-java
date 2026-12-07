# Anexo A — Diagramas de arquitectura

Los diagramas están en Mermaid (GitHub los dibuja directamente). Complementan los PNG existentes en `documentacion/diagramas/` (05-arquitectura, 08-erd, 09-clases).

## A.1 Arquitectura lógica (capas)

```mermaid
flowchart LR
    subgraph Cliente["Navegador"]
        UI["Next.js 16 / React 19<br/>Formularios con validación<br/>(lib/validaciones.ts)"]
    end
    subgraph Backend["API REST Spring Boot 4 (Java 21)"]
        F1["RequestTracingFilter<br/>X-Request-Id, tiempos"] --> F2["Spring Security<br/>JWT + RBAC + headers"]
        F2 --> C["Controllers<br/>@Valid DTOs"]
        C --> S["Services<br/>reglas de negocio, @Transactional"]
        S --> R["Repositories<br/>Spring Data JPA"]
        EH["GlobalExceptionHandler<br/>ApiResponse homogéneo"]
        J["MantenimientoScheduler<br/>@Scheduled cron jobs"] --> R
        ACT["Actuator<br/>health / metrics / prometheus"]
    end
    DB[("MySQL 8<br/>farmacia_db")]
    EXT["apiperu.dev<br/>RENIEC / SUNAT"]
    UI -- "HTTPS JSON + Bearer JWT" --> F1
    R --> DB
    S -- "consulta DNI/RUC" --> EXT
```

**Patrones aplicados:** arquitectura en capas (Controller-Service-Repository), DTO, inyección de dependencias, Repository (Spring Data), Builder (Lombok), filtro en cadena (Chain of Responsibility en los filtros servlet), estrategia FEFO para el descuento de lotes, manejador global de excepciones (`@RestControllerAdvice`).

## A.2 Arquitectura de despliegue

```mermaid
flowchart TB
    U["Usuarios<br/>(navegador)"] -->|":3000"| FE
    U -->|":8080 /api/v1"| BE
    subgraph Host["Servidor con Docker (docker-compose.yml)"]
        FE["sgf-frontend<br/>node:22-alpine<br/>Next standalone"]
        BE["sgf-backend<br/>eclipse-temurin:21-jre<br/>farmacia-api.jar (perfil prod)"]
        DB[("sgf-mysql<br/>mysql:8.4")]
        V1[["volumen mysql_data"]]
        V2[["volumen backend_logs"]]
        FE -->|"BACKEND_INTERNAL_URL<br/>http://backend:8080"| BE
        BE -->|"jdbc:mysql://mysql:3306"| DB
        DB --- V1
        BE --- V2
    end
    CRON["cron / Programador de tareas<br/>backup-db, healthcheck"] -->|"mysqldump"| DB
    CRON -->|"/actuator/health"| BE
    PROM["Prometheus / Grafana (opcional)"] -->|"/actuator/prometheus"| BE
```

## A.3 Pipeline CI/CD

```mermaid
flowchart LR
    P["git push / PR"] --> B["Job backend<br/>mvnw clean verify<br/>98 pruebas + JaCoCo"]
    P --> F["Job frontend<br/>npm ci, tsc, build"]
    B --> D["Job docker<br/>build de imágenes"]
    F --> D
    S["Lunes 06:00 o manual"] --> SEC["Job seguridad<br/>OWASP Dependency-Check<br/>npm audit"]
    D --> DEP["Despliegue<br/>scripts/deploy.sh"]
```

## A.4 Secuencia: anulación de una venta (Proceso 05)

```mermaid
sequenceDiagram
    actor A as Administrador
    participant UI as Historial de ventas
    participant API as VentaController
    participant S as VentaServiceImpl
    participant BD as MySQL
    A->>UI: Clic en «Anular» + motivo
    UI->>UI: Valida motivo (5-200 caracteres)
    UI->>API: PATCH /ventas/{id}/anular {motivo}
    API->>API: Security: rol ADMIN · @Valid
    API->>S: anularVenta(id, motivo)
    S->>BD: busca venta y caja abierta
    alt ya anulada, no COMPLETADA o fuera del turno/día
        S-->>UI: 400 con el motivo del rechazo
    else válida
        S->>BD: stockActual += cantidad (por lote)
        S->>BD: estado = ANULADA, observaciones += motivo
        S->>BD: revierte puntos Cliente Amigo
        S->>BD: MovimientoCaja ANULACION, totales de caja
        S-->>UI: 200 venta ANULADA
    end
```

## A.5 Flujo de autenticación y protección del login

```mermaid
sequenceDiagram
    participant C as Cliente
    participant L as AuthController
    participant B as LoginAttemptService
    participant AM as AuthenticationManager
    C->>L: POST /auth/login
    L->>B: verificarNoBloqueado(usuario, IP)
    alt bloqueado
        B-->>C: 429 + Retry-After
    end
    L->>AM: authenticate (BCrypt)
    alt credenciales inválidas
        L->>B: registrarFallo → bloqueo al 5.º intento (usuario) o 20.º (IP)
        L-->>C: 401
    else correctas
        L->>B: registrarExito
        L-->>C: 200 + JWT (HS256, 8 h)
    end
```
