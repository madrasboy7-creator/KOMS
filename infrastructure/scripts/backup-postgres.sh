#!/usr/bin/env bash
set -euo pipefail

# Encrypted PostgreSQL backup helper for KOMS (run outside repository).
# Usage: DIRECT_URL="postgresql://..." ./backup-postgres.sh /path/to/secure/backups
: "${DIRECT_URL:?Set DIRECT_URL to the direct PostgreSQL connection string}"
OUTPUT_DIR="${1:-$HOME/koms-backups}"
mkdir -p "$OUTPUT_DIR"

TIMESTAMP="$(date -u +%Y%m%d-%H%M%S)"
PLAIN_DUMP="$OUTPUT_DIR/koms-db-$TIMESTAMP.dump"
ENC_DUMP="$PLAIN_DUMP.enc"

pg_dump --format=custom --no-owner --no-acl --dbname="$DIRECT_URL" --file="$PLAIN_DUMP"
openssl enc -aes-256-cbc -pbkdf2 -salt -in "$PLAIN_DUMP" -out "$ENC_DUMP"
rm -f "$PLAIN_DUMP"

echo "Encrypted backup saved to: $ENC_DUMP"
