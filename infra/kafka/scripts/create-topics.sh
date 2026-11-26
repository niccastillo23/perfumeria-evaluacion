#!/usr/bin/env bash
set -euo pipefail

COMPOSE_FILE="${COMPOSE_FILE:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/docker-compose.yml}"
BOOTSTRAP="kafka-1:29092,kafka-2:29092,kafka-3:29092"

echo "Creando topicos de PerfumerIA (3 particiones, 3 replicas, min.insync.replicas=2)..."

docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
  --bootstrap-server "$BOOTSTRAP" \
  --create --if-not-exists \
  --topic perfumeria.orders.events \
  --partitions 3 \
  --replication-factor 3 \
  --config min.insync.replicas=2 \
  --config retention.ms=604800000 \
  --config cleanup.policy=delete

docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
  --bootstrap-server "$BOOTSTRAP" \
  --create --if-not-exists \
  --topic perfumeria.shipping.events \
  --partitions 3 \
  --replication-factor 3 \
  --config min.insync.replicas=2 \
  --config retention.ms=2592000000 \
  --config cleanup.policy=compact,delete

echo "Topicos creados/verificados:"
docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
  --bootstrap-server "$BOOTSTRAP" \
  --describe --topic perfumeria.orders.events

docker compose -f "$COMPOSE_FILE" exec -T kafka-1 kafka-topics \
  --bootstrap-server "$BOOTSTRAP" \
  --describe --topic perfumeria.shipping.events
