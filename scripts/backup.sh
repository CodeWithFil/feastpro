#!/usr/bin/env bash
# Hosted instance: compressed dump of the database, kept under BACKUP_DIR (default ./backups).
# The file gets a temporary name and is renamed only when the dump is complete.
# Keeps the newest 96 files and the newest file of each of the last 30 days.
# Run it from the instance folder, e.g. from cron every 15 minutes:  */15 * * * * cd /srv/festpro && ./scripts/backup.sh
set -euo pipefail
cd "$(dirname "$0")/.."
COMPOSE=(docker compose -f compose.hosted.yaml)
DIR="${BACKUP_DIR:-backups}"
KEEP_RECENT="${KEEP_RECENT:-96}"
KEEP_DAYS="${KEEP_DAYS:-30}"
mkdir -p "$DIR"

stamp="$(date +%Y%m%d-%H%M%S)"
tmp="$DIR/.festpro-$stamp.sql.gz.part"
final="$DIR/festpro-$stamp.sql.gz"
trap 'rm -f "$tmp"' EXIT

"${COMPOSE[@]}" exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u festpro --single-transaction --no-tablespaces festpro' \
  | gzip > "$tmp"
# A dump that stops halfway still ends the pipe: check that the end marker is there.
gzip -dc "$tmp" | tail -n 3 | grep -q "Dump completed" || { echo "Dump incompleto, non lo tengo." >&2; exit 1; }
mv "$tmp" "$final"
trap - EXIT

# Retention: newest KEEP_RECENT files, plus the newest of each day within KEEP_DAYS.
mapfile -t files < <(ls -1 "$DIR"/festpro-*.sql.gz 2>/dev/null | sort -r)
declare -A keep days
for i in "${!files[@]}"; do
  if (( i < KEEP_RECENT )); then keep["${files[$i]}"]=1; fi
done
limit="$(date -d "-$KEEP_DAYS days" +%Y%m%d)"
for f in "${files[@]}"; do
  day="$(basename "$f" | sed -E 's/^festpro-([0-9]{8})-.*/\1/')"
  if [[ "$day" -ge "$limit" && -z "${days[$day]:-}" ]]; then days["$day"]=1; keep["$f"]=1; fi
done
for f in "${files[@]}"; do
  [[ -n "${keep[$f]:-}" ]] || rm -f "$f"
done
echo "Backup: $final"
