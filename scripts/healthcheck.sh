#!/usr/bin/env bash
# =============================================================================
# Verificación de salud del SGF (para cron cada 5 minutos o para el pipeline de despliegue)
#   - Consulta /actuator/health del backend y la página del frontend.
#   - Registra el resultado en logs/healthcheck.log; código de salida 1 si algo está caído.
#   - Si se define ALERT_WEBHOOK_URL (Slack/Discord/Teams), envía una alerta al fallar.
# Uso: ./scripts/healthcheck.sh [url_backend] [url_frontend]
# =============================================================================
set -uo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
BACKEND="${1:-${BACKEND_URL:-http://localhost:8080}}"
FRONTEND="${2:-${FRONTEND_URL:-http://localhost:3000}}"
LOG_DIR="$RAIZ/logs"; mkdir -p "$LOG_DIR"
LOG="$LOG_DIR/healthcheck.log"

ahora() { date '+%Y-%m-%d %H:%M:%S'; }
ESTADO=0

RESP=$(curl -s -m 10 -w ' %{http_code} %{time_total}' "$BACKEND/actuator/health" || echo "SIN_RESPUESTA 000 0")
CODIGO=$(echo "$RESP" | awk '{print $(NF-1)}')
TIEMPO=$(echo "$RESP" | awk '{print $NF}')
if [ "$CODIGO" = "200" ] && echo "$RESP" | grep -q '"status":"UP"'; then
    echo "$(ahora) OK   backend  $BACKEND (${TIEMPO}s)" >> "$LOG"
else
    echo "$(ahora) FAIL backend  $BACKEND http=$CODIGO" >> "$LOG"; ESTADO=1
fi

CODIGO_F=$(curl -s -o /dev/null -m 10 -w '%{http_code}' "$FRONTEND/" || echo 000)
if [ "$CODIGO_F" = "200" ] || [ "$CODIGO_F" = "307" ] || [ "$CODIGO_F" = "308" ]; then
    echo "$(ahora) OK   frontend $FRONTEND" >> "$LOG"
else
    echo "$(ahora) FAIL frontend $FRONTEND http=$CODIGO_F" >> "$LOG"; ESTADO=1
fi

if [ "$ESTADO" -ne 0 ] && [ -n "${ALERT_WEBHOOK_URL:-}" ]; then
    curl -s -m 10 -H 'Content-Type: application/json' \
        -d "{\"text\":\"[SGF] Health check FALLIDO en $(hostname) a las $(ahora). Revisar $LOG\"}" \
        "$ALERT_WEBHOOK_URL" >/dev/null || true
fi
tail -n 2 "$LOG"
exit "$ESTADO"
