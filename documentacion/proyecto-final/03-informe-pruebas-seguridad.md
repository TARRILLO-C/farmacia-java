# Informe de Pruebas de Seguridad (Taller de Seguridad — avance 70 %)

## 1. Conceptos y herramientas

| Concepto | Descripción | Aplicación en el SGF |
|---|---|---|
| **SAST** (análisis estático) | Revisión del código fuente sin ejecutarlo | Revisión manual guiada por OWASP Top 10 + ESLint/TypeScript en CI |
| **SCA** (análisis de composición) | Busca dependencias con vulnerabilidades conocidas (CVE) | **OWASP Dependency-Check** (`./mvnw -Psecurity verify`) y `npm audit`; job semanal en GitHub Actions |
| **DAST** (análisis dinámico) | Ataca la aplicación en ejecución | Pruebas automatizadas con MockMvc (`SeguridadApiIntegrationTest`); recomendado complementar con **OWASP ZAP** (baseline scan) contra el entorno desplegado |
| **Pruebas de autenticación** | Credenciales inválidas, tokens manipulados, fuerza bruta | SEC-01 … SEC-05 |
| **Pruebas de autorización** | Acceso a recursos de otro rol (RBAC) | SEC-06, SEC-07 |
| **Validación de entrada** | Inyección SQL, XSS, datos fuera de rango | SEC-08, VAL-01 … VAL-04 |
| **Configuración segura** | Encabezados, CORS, secretos, mensajes de error | SEC-09, revisión de `application*.properties` |

Referencia principal: **OWASP Top 10 (2021)** y **OWASP ASVS 4.0** (niveles 1-2).

### Cómo ejecutar

```bash
cd backend
./mvnw test -Dtest=SeguridadApiIntegrationTest      # pruebas de seguridad automatizadas
./mvnw -Psecurity verify -DskipTests                # SCA: target/dependency-check-report.html
cd ../frontend && npm audit --omit=dev              # SCA del frontend
# DAST opcional con la app desplegada:
docker run --rm -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py -t http://host.docker.internal:8080
```

## 2. Resultados de las pruebas automatizadas

| ID | Prueba | OWASP | Resultado esperado | Estado |
|---|---|---|---|:---:|
| SEC-01 | API sin token | A01 | 401 JSON | ✅ |
| SEC-02 | Token JWT manipulado | A07 | 401 | ✅ |
| SEC-03 | Contraseña incorrecta | A07 | 401 genérico (no revela si el usuario existe) | ✅ |
| SEC-04 | Login correcto | A07 | 200 + JWT; acceso permitido | ✅ |
| SEC-05 | Fuerza bruta (3 fallos en test / 5 en prod) | A07 | 429 + `Retry-After` | ✅ |
| SEC-06 | CAJERO → `/usuarios` | A01 | 403 | ✅ |
| SEC-07 | CAJERO anula venta / ejecuta job | A01 | 403 | ✅ |
| SEC-08 | `' OR '1'='1' --` en búsqueda de clientes | A03 | 200 con 0 resultados (consultas parametrizadas JPA) | ✅ |
| SEC-09 | Encabezados de seguridad | A05 | `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `X-Request-Id` | ✅ |
| MON-02 | `/actuator/metrics` sin token / con ADMIN | A01/A05 | 401 / 200 | ✅ |
| VAL-01 | Código con `<script>` | A03 | 400 (patrón de caracteres permitido) | ✅ |
| VAL-02 | JSON malformado | A05 | 400 sin traza ni nombre de excepción | ✅ |

## 3. Observaciones encontradas y levantadas

| # | Severidad | Hallazgo (estado inicial) | OWASP | Corrección aplicada |
|---|:---:|---|---|---|
| S-01 | **Alta** | Token de apiperu.dev **escrito en `application.properties`** y subido al repositorio | A02 / A05 | El token anterior se rotó. Por decisión del equipo, el token nuevo va como valor por defecto en `application.properties` y `docker-compose.yml` para que el sistema funcione al clonar; se puede reemplazar con la variable `APIPERU_TOKEN`. **Riesgo aceptado** (ver abajo). |
| S-02 | **Alta** | Secreto JWT con valor por defecto en el código; en producción se usaba si no se configuraba | A02 | Perfil `prod` exige `JWT_SECRET` (sin valor por defecto: la app no arranca sin él) |
| S-03 | **Alta** | Sin protección contra fuerza bruta en `/auth/login` | A07 | `LoginAttemptService`: bloqueo de 15 min tras 5 fallos por usuario o 20 por IP; respuesta 429 |
| S-04 | Media | Los errores 500 devolvían `ex.getMessage()` (podía exponer SQL, rutas, clases) | A05 | Mensaje genérico + código de petición; el detalle solo va al log |
| S-05 | Media | Petición sin token o con token vencido respondía **403** en vez de 401, y en texto plano; el frontend no redirigía al login | A07 | `AuthenticationEntryPoint` (401) y `AccessDeniedHandler` (403) en JSON |
| S-06 | Media | Contraseñas de solo 4 caracteres aceptadas | A07 | Mínimo 8, máximo 64, al menos una letra y un número (backend y frontend) |
| S-07 | Media | CORS fijo a `localhost`: imposible desplegar sin tocar código, tentación de abrir a `*` | A05 | `APP_CORS_ALLOWED_ORIGINS` por entorno |
| S-08 | Media | Endpoints sin validación de formato (email, teléfono, tipos de comprobante, rangos) | A03 | Bean Validation en los 23 DTO + validación en frontend |
| S-09 | Baja | Sin encabezados anti-clickjacking / referrer / permissions | A05 | Configurados en `SecurityConfig`; HSTS bajo HTTPS |
| S-10 | Baja | `spring.jpa.show-sql=true` en todos los entornos (datos en logs) | A09 | Desactivado; solo en `dev` vía nivel de log |
| S-11 | Baja | Errores de BD (únicos/FK) devolvían 500 con detalle SQL | A05 | 409 con mensaje neutro (`DataIntegrityViolationException`) |
| S-12 | Baja | Sin trazabilidad de intentos de acceso | A09 | Logs `SEGURIDAD:` de login fallido/bloqueo + métricas `farmacia.auth.login.*` |
| S-13 | Info | Cualquier rol con acceso a ventas podía (en teoría) anular | A01 | Anulación restringida a ADMIN (BPMN Proceso 05) |

### Riesgos aceptados / recomendaciones futuras

- **Token de apiperu.dev en el repositorio (público).** Decisión del equipo para no tener que repartir el token. Cualquiera que vea el repositorio puede usarlo y consumir la cuota. Mitigación: el token solo da acceso a consultas de DNI/RUC (no a datos de la farmacia); si se agota o se abusa de él, se rota en apiperu.dev y se cambia en `application.properties`. Recomendado: volver el repositorio privado.

- El JWT se guarda en `localStorage` (riesgo ante XSS). Mitigado con validación de entrada y React (escapa por defecto); a futuro: cookie `HttpOnly` + `SameSite`.
- El bloqueo de login es en memoria (una instancia). Con varias réplicas se movería a Redis.
- La documentación estática del backend (`index.html`) carga Tailwind y fuentes desde CDN; por eso no se aplicó una CSP estricta global.
- Ejecutar OWASP ZAP contra el entorno desplegado antes de cada release y adjuntar el reporte.
