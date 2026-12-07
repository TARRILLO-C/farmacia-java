# Plan de Despliegue (Taller de Despliegue — avance 80 %)

## 1. Conceptos

- **Maven** gestiona el ciclo de vida del backend: `validate → compile → test → package → verify → install`. El *wrapper* (`mvnw`) fija la versión de Maven (3.9) para que todos compilen igual sin instalarlo.
- **Artefacto**: `spring-boot-maven-plugin` empaqueta un **JAR ejecutable** (`target/farmacia-api.jar`) con Tomcat embebido, por lo que el servidor de aplicaciones viaja dentro del JAR; solo se necesita una JRE 21.
- **Perfiles** de configuración separan entornos sin recompilar: `dev` (local), `test` (pruebas, H2) y `prod` (despliegue). Los secretos se inyectan por **variables de entorno** (12-Factor App).
- **Contenedores**: Docker empaqueta la app con su runtime; **Docker Compose** orquesta MySQL + backend + frontend con dependencias por estado de salud.

## 2. Comandos Maven

| Objetivo | Comando (Windows: `.\mvnw.cmd`) |
|---|---|
| Ejecutar en desarrollo | `./mvnw spring-boot:run` (perfil `dev` por defecto) |
| Pruebas + cobertura | `./mvnw clean verify` |
| Empaquetar JAR | `./mvnw clean package` → `target/farmacia-api.jar` |
| Empaquetar sin pruebas | `./mvnw clean package -DskipTests` |
| Escaneo de vulnerabilidades | `./mvnw -Psecurity verify -DskipTests` |
| Ejecutar el JAR en producción | `java -jar target/farmacia-api.jar --spring.profiles.active=prod` |

`pom.xml` incluye además `build-info` (versión y fecha de compilación visibles en `/actuator/info`) y JaCoCo.

## 3. Configuración por entorno

| Propiedad / variable | dev | prod |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` (por defecto) | `prod` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | localhost:3307, root | obligatorias |
| `JWT_SECRET` | valor de desarrollo | **obligatoria** (≥ 32 caracteres) |
| `APIPERU_TOKEN` | `backend/.env.properties` | variable de entorno |
| `APP_CORS_ALLOWED_ORIGINS` | `localhost:*` | dominio real del frontend |
| `LOG_PATH` | `logs/` | `/app/logs` (volumen) |
| Detalle de `/actuator/health` | siempre | solo ADMIN |

Plantillas: `backend/.env.example` (local) y `.env.example` (Docker Compose).

## 4. Despliegue con Docker Compose (recomendado)

Requisitos del servidor: 2 vCPU, 2 GB RAM, 10 GB de disco, Docker 24+ con Compose v2, puertos 3000 y 8080 (o 80/443 detrás de Nginx).

```bash
git clone https://github.com/TARRILLO-C/farmacia-java.git && cd farmacia-java
docker compose up -d --build   # entorno de desarrollo/demostración: no requiere .env
docker compose ps              # los tres servicios deben quedar "healthy"
```

Sin `.env`, Compose usa valores de desarrollo (contraseñas de MySQL y `JWT_SECRET` de ejemplo). **En producción** se copia `.env.example` a `.env`, se definen contraseñas propias y un `JWT_SECRET` aleatorio (`openssl rand -base64 48`) y se usa `./scripts/deploy.sh` (respaldo previo, `mvnw verify`, build, `up -d` y health check).

**Base de datos incluida.** El servicio `mysql` monta [`farmacia_bd.sql`](../../farmacia_bd.sql) en `/docker-entrypoint-initdb.d/`: en el primer arranque (volumen vacío) crea `farmacia_db` con el esquema exacto que usan las entidades JPA y los datos de ejemplo (usuarios, catálogos, productos con lotes, clientes, proveedores, una compra y una venta). En los arranques siguientes los datos persisten en el volumen `mysql_data`; `docker compose down -v` borra el volumen y la base vuelve a cargarse desde el script. El mismo archivo sirve para XAMPP: `mysql -u root -p < farmacia_bd.sql`.

| Servicio | Imagen | Puerto | Health check |
|---|---|---|---|
| `mysql` | `mysql:8.4` + `farmacia_bd.sql` | 3307→3306 | `mysqladmin ping` |
| `backend` | `sgf-backend` (multi-etapa: `maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre`, usuario no root) | 8080 | `/actuator/health/liveness` |
| `frontend` | `sgf-frontend` (Next.js *standalone* sobre `node:22-alpine`) | 3000 | `GET /` |

El backend espera a que MySQL esté *healthy* y el frontend al backend. Los datos persisten en el volumen `mysql_data` y los logs en `backend_logs`.

### Verificación posterior al despliegue

```bash
curl http://localhost:8080/actuator/health      # {"status":"UP"}
curl http://localhost:8080/actuator/info        # versión y fecha de build
./scripts/healthcheck.sh                        # backend + frontend
```

Usuarios iniciales (los crea `DataInitializer`): `admin / admin123`, `farmaceutico / farma123`, `cajero / cajero123`. **Cambiarlos tras el primer despliegue.**

### Evidencia de la prueba de despliegue (06/12/2026)

Despliegue completo con `docker compose up -d --build` en Docker 29.10 (Windows 11):

| Verificación | Resultado |
|---|---|
| Build de imágenes `sgf-backend` y `sgf-frontend` | ✅ |
| Contenedores `sgf-mysql`, `sgf-backend`, `sgf-frontend` | ✅ los tres `healthy` |
| `GET /actuator/health` | ✅ `UP` (con ADMIN: `db`, `diskSpace`, `inventario`, `ping`, liveness/readiness en UP) |
| `GET /actuator/info` | ✅ `farmacia-api 0.0.1-SNAPSHOT`, fecha de build, Java 21 |
| `GET /api/v1/productos` sin token / con token de admin | ✅ 401 / 200 |
| `GET /actuator/metrics` sin token | ✅ 401 |
| Encabezados `X-Frame-Options`, `X-Content-Type-Options`, `Referrer-Policy`, `X-Request-Id` | ✅ |
| Frontend `:3000` y proxy `/api/v1` → backend | ✅ 200 (*) |
| `scripts/backup-db.sh` contra el contenedor | ✅ `.sql.gz` + SHA-256 |
| Arranque sin `.env` y con la base cargada desde `farmacia_bd.sql` (20 tablas, datos de ejemplo); venta nueva registrada y datos conservados tras `down`/`up` | ✅ |
| `scripts/healthcheck.sh` | ✅ backend y frontend OK |

(*) Hallazgo de la prueba: el proxy del frontend devolvía 500 porque Next.js fija los *rewrites* al compilar y la URL del backend se pasaba solo en tiempo de ejecución. Se corrigió pasando `BACKEND_INTERNAL_URL` como *build arg* (`frontend/Dockerfile`, `docker-compose.yml`).

## 5. Despliegue sin Docker (servidor tradicional)

1. Instalar JDK/JRE 21, MySQL 8 y Node 22.
2. Backend: `./mvnw clean package` y ejecutarlo como servicio `systemd`:
   ```ini
   [Service]
   User=sgf
   EnvironmentFile=/opt/sgf/.env
   ExecStart=/usr/bin/java -XX:MaxRAMPercentage=75 -jar /opt/sgf/farmacia-api.jar --spring.profiles.active=prod
   Restart=on-failure
   ```
3. Frontend: `npm ci && npm run build && npm start` (o PM2).
4. Nginx como proxy inverso con HTTPS (Let's Encrypt): `/` → `:3000`, `/api/` → `:8080`. El perfil `prod` ya respeta `X-Forwarded-*`.

## 6. Estrategia de versiones y reversión (rollback)

- Cada despliegue etiqueta las imágenes con `APP_VERSION` (p. ej. `1.0.0`) y la rama `main` solo recibe código que pasó CI.
- `deploy.sh` hace **respaldo de la BD antes** de actualizar.
- Rollback: `APP_VERSION=<anterior> docker compose up -d` y, si hubo cambios de datos, `scripts/restore-db.sh <backup>`.

## 7. Observaciones levantadas en el taller

| Observación (PENDIENTES.md) | Estado |
|---|---|
| Falta Dockerfile del backend | ✅ `backend/Dockerfile` (y `frontend/Dockerfile`) |
| CORS solo `localhost`, impide desplegar | ✅ Configurable con `APP_CORS_ALLOWED_ORIGINS` |
| Render solo ofrece PostgreSQL | ✅ Se despliega MySQL propio en Docker Compose (o un MySQL gestionado vía `DB_URL`) |
| El rewrite de Next apuntaba fijo a `localhost:8080` | ✅ `BACKEND_INTERNAL_URL` |
