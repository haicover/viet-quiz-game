#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="${1:-./backups}"
CONTAINER_NAME="${CONTAINER_NAME:-quizgame-postgres}"
DB_USER="${POSTGRES_USER:-quizgame_user}"
DB_NAME="${POSTGRES_DB:-quizgame_db}"

mkdir -p "$BACKUP_DIR"
TIMESTAMP="$(date -u +%Y%m%d_%H%M%SZ)"
OUT_FILE="$BACKUP_DIR/quizgame_${TIMESTAMP}.sql"

docker exec "$CONTAINER_NAME" pg_dump -U "$DB_USER" -d "$DB_NAME" --clean --if-exists > "$OUT_FILE"
echo "Backup created: $OUT_FILE"
