# =============================================================================
# Imagen del backend SGF (Spring Boot 4 / Java 21) — build multi-etapa con Maven
#   docker build -t sgf-backend ./backend
# =============================================================================

# ---- Etapa 1: compilación con Maven (las dependencias se cachean en una capa aparte)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Las pruebas se ejecutan en el pipeline de CI; aquí solo se empaqueta el JAR ejecutable
RUN mvn -B -q package -DskipTests

# ---- Etapa 2: imagen de ejecución mínima (solo JRE), usuario sin privilegios
FROM eclipse-temurin:21-jre
LABEL org.opencontainers.image.title="sgf-backend" \
      org.opencontainers.image.description="API REST del Sistema de Gestión de Farmacia"
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system sgf && useradd --system --gid sgf --home /app sgf
WORKDIR /app
COPY --from=build /app/target/farmacia-api.jar app.jar
RUN mkdir -p /app/logs && chown -R sgf:sgf /app
USER sgf

ENV SPRING_PROFILES_ACTIVE=prod \
    LOG_PATH=/app/logs \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=America/Lima"

EXPOSE 8080
VOLUME ["/app/logs"]

# Health check del contenedor contra Spring Boot Actuator
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD curl -fs http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
