#!/usr/bin/env bash
# Hosted instance: put a backup back. It REPLACES the current database, so it asks first.
# Usage: ./scripts/restore.sh backups/festpro-YYYYMMDD-HHMMSS.sql.gz
set -euo pipefail
cd "$(dirname "$0")/.."
COMPOSE=(docker compose -f compose.hosted.yaml)
file="${1:?Indica il file di backup, ad esempio backups/festpro-20261215-120000.sql.gz}"
[[ -f "$file" ]] || { echo "File non trovato: $file" >&2; exit 1; }
gzip -t "$file"

read -r -p "Questo SOSTITUISCE il database attuale con $file. Scrivi si per continuare: " answer
[[ "$answer" == "si" ]] || { echo "Annullato."; exit 1; }

"${COMPOSE[@]}" stop app
"${COMPOSE[@]}" exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u festpro -e "DROP DATABASE festpro; CREATE DATABASE festpro;"'
gzip -dc "$file" | "${COMPOSE[@]}" exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u festpro festpro'
"${COMPOSE[@]}" start app
echo "Ripristino completato."
