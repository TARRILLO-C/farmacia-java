#!/usr/bin/env bash
# =============================================================================
# Despliegue del SGF en un servidor con Docker
#   1. Respaldo previo de la BD (si ya existe)
#   2. Pruebas + empaquetado con Maven (mvnw verify)
#   3. Construcción de imágenes y arranque con docker compose
#   4. Verificación de salud; si falla, muestra logs y termina con error
# Uso: ./scripts/deploy.sh [--skip-tests]
# =============================================================================
set -euo pipefail
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
cd "$RAIZ"

[ -f .env ] || { echo "Falta .env (copie .env.example y complete los secretos)"; exit 1; }

if docker ps --format '{{.Names}}' | grep -qx sgf-mysql; then
    echo "==> Respaldo previo al despliegue"
    ./scripts/backup-db.sh
fi

if [ "${1:-}" != "--skip-tests" ]; then
    echo "==> Pruebas y empaquetado (Maven)"
    (cd backend && ./mvnw -B clean verify)
fi

echo "==> Construyendo imágenes y levantando servicios"
docker compose build
docker compose up -d

echo "==> Esperando a que el backend esté saludable"
for i in $(seq 1 30); do
    if ./scripts/healthcheck.sh >/dev/null 2>&1; then
        echo "Despliegue OK: frontend http://localhost:3000 | API http://localhost:8080"
        docker compose ps
        exit 0
    fi
    sleep 5
done
echo "ERROR: el sistema no respondió saludable tras 150 s"
docker compose logs --tail=80 backend
exit 1
