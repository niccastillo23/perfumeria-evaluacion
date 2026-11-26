#!/usr/bin/env bash
set -euo pipefail

COMPOSE_FILE="${COMPOSE_FILE:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/docker-compose.yml}"
BOOTSTRAP="kafka-1:29092,kafka-2:29092,kafka-3:29092"

echo "=== Consumer Groups activos ==="
CONSUMER_GROUPS=$(docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-consumer-groups \
  --bootstrap-server "$BOOTSTRAP" --list | tr -d '\r')

if [ -z "$CONSUMER_GROUPS" ]; then
  echo "No hay consumer groups registrados todavia."
  exit 0
fi

echo "$CONSUMER_GROUPS"
echo ""
echo "=== Offsets, Lag y distribucion de particiones ==="
for group in $CONSUMER_GROUPS; do
  echo "--- Group: $group ---"
  docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-consumer-groups \
    --bootstrap-server "$BOOTSTRAP" --describe --group "$group"
done
