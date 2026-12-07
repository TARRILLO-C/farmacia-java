#!/usr/bin/env bash
# =============================================================================
# Restauración de farmacia_db desde un respaldo .sql.gz
# Uso: ./scripts/restore-db.sh backups/farmacia_db_20261206_020000.sql.gz
# ¡Reemplaza los datos actuales! Antes hace un respaldo de seguridad del estado actual.
# =============================================================================
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
[ -f "$RAIZ/.env" ] && set -a && . "$RAIZ/.env" && set +a

ARCHIVO="${1:?Indique el archivo .sql.gz a restaurar}"
DB_NAME="${DB_NAME:-farmacia_db}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${MYSQL_PORT:-3307}"
DB_USER="${BACKUP_DB_USER:-root}"
DB_PASS="${MYSQL_ROOT_PASSWORD:-}"
CONTENEDOR="${MYSQL_CONTAINER:-sgf-mysql}"

[ -f "$ARCHIVO" ] || { echo "No existe $ARCHIVO"; exit 1; }
if [ -f "$ARCHIVO.sha256" ]; then
    sha256sum -c "$ARCHIVO.sha256" || { echo "Checksum inválido: respaldo alterado o corrupto"; exit 1; }
fi

read -r -p "Se reemplazará la base $DB_NAME con $ARCHIVO. Escriba RESTAURAR para continuar: " CONFIRMA
[ "$CONFIRMA" = "RESTAURAR" ] || { echo "Cancelado"; exit 1; }

echo "Respaldo de seguridad previo..."
"$RAIZ/scripts/backup-db.sh"

echo "Restaurando..."
if command -v docker >/dev/null 2>&1 && docker ps --format '{{.Names}}' | grep -qx "$CONTENEDOR"; then
    gunzip -c "$ARCHIVO" | docker exec -i -e MYSQL_PWD="$DB_PASS" "$CONTENEDOR" mysql -u"$DB_USER" "$DB_NAME"
else
    gunzip -c "$ARCHIVO" | MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME"
fi
echo "Restauración completada. Reinicie el backend: docker compose restart backend"
