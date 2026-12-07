#!/usr/bin/env bash
# =============================================================================
# Respaldo de la base de datos farmacia_db (Linux/macOS/servidor)
#   - Usa el contenedor Docker "sgf-mysql" si está corriendo; si no, mysqldump local.
#   - Genera backups/farmacia_db_AAAAMMDD_HHMMSS.sql.gz + su checksum SHA-256.
#   - Verifica que el archivo no esté vacío y sea un gzip válido.
#   - Elimina respaldos con más de BACKUP_RETENTION_DAYS días (rotación).
# Uso:      ./scripts/backup-db.sh
# Cron:     ver scripts/crontab.example (diario 02:00)
# =============================================================================
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
[ -f "$RAIZ/.env" ] && set -a && . "$RAIZ/.env" && set +a

DB_NAME="${DB_NAME:-farmacia_db}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${MYSQL_PORT:-3307}"
DB_USER="${BACKUP_DB_USER:-root}"
DB_PASS="${MYSQL_ROOT_PASSWORD:-}"
CONTENEDOR="${MYSQL_CONTAINER:-sgf-mysql}"
BACKUP_DIR="${BACKUP_DIR:-$RAIZ/backups}"
RETENCION="${BACKUP_RETENTION_DAYS:-14}"
LOG="$BACKUP_DIR/backup.log"

mkdir -p "$BACKUP_DIR"
FECHA="$(date +%Y%m%d_%H%M%S)"
ARCHIVO="$BACKUP_DIR/${DB_NAME}_${FECHA}.sql.gz"

log() { echo "$(date '+%Y-%m-%d %H:%M:%S') [backup] $*" | tee -a "$LOG"; }

OPCIONES="--single-transaction --routines --triggers --events --set-gtid-purged=OFF --default-character-set=utf8mb4"

log "Iniciando respaldo de $DB_NAME -> $ARCHIVO"
if command -v docker >/dev/null 2>&1 && docker ps --format '{{.Names}}' | grep -qx "$CONTENEDOR"; then
    docker exec -e MYSQL_PWD="$DB_PASS" "$CONTENEDOR" \
        mysqldump -u"$DB_USER" $OPCIONES "$DB_NAME" | gzip -9 > "$ARCHIVO"
else
    MYSQL_PWD="$DB_PASS" mysqldump -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" $OPCIONES "$DB_NAME" | gzip -9 > "$ARCHIVO"
fi

# Verificación de integridad
if [ ! -s "$ARCHIVO" ] || ! gzip -t "$ARCHIVO"; then
    log "ERROR: el respaldo está vacío o corrupto"; rm -f "$ARCHIVO"; exit 1
fi
if ! zcat "$ARCHIVO" | tail -n 1 | grep -q "Dump completed"; then
    log "ERROR: el volcado no terminó correctamente"; exit 1
fi
sha256sum "$ARCHIVO" > "$ARCHIVO.sha256"
log "OK: $(du -h "$ARCHIVO" | cut -f1) - checksum $(cut -c1-16 "$ARCHIVO.sha256")..."

# Rotación: eliminar respaldos antiguos
BORRADOS=$(find "$BACKUP_DIR" -name "${DB_NAME}_*.sql.gz*" -mtime +"$RETENCION" -print -delete | wc -l)
log "Rotación: $BORRADOS archivo(s) con más de $RETENCION días eliminados"
