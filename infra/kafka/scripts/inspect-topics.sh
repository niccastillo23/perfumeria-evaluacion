#!/usr/bin/env bash
set -euo pipefail

COMPOSE_FILE="${COMPOSE_FILE:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/docker-compose.yml}"
BOOTSTRAP="kafka-1:29092,kafka-2:29092,kafka-3:29092"

echo "=== Topicos en el cluster PerfumerIA ==="
docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
  --bootstrap-server "$BOOTSTRAP" --list

echo ""
echo "=== Descripcion y configuraciones ==="
for topic in perfumeria.orders.events perfumeria.shipping.events; do
  echo "--- $topic ---"
  docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
    --bootstrap-server "$BOOTSTRAP" --describe --topic "$topic"
  docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-configs \
    --bootstrap-server "$BOOTSTRAP" --entity-type topics --entity-name "$topic" --describe
done
