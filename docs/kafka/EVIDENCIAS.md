# Evidencias — Evaluación Parcial N°3 (Apache Kafka)

Listado de capturas almacenadas en `docs/evidence/kafka/`:

## Evidencias en AWS EC2 (Producción)
- `cloud-00-architecture-diagram.png`: Diagrama de arquitectura integrada (Entra ID + API Gateway + BFF + RabbitMQ + Apache Kafka).
- `cloud-01-kafka-ui-brokers.png`: Kafka UI en EC2 mostrando los 3 brokers activos (`56/56` online, `168/168` ISR, `0` URP).
- `cloud-02-kafka-ui-topics.png`: Kafka UI en EC2 mostrando `perfumeria.orders.events` y `perfumeria.shipping.events` (3 particiones, 3 réplicas).
- `cloud-03-kafka-ui-orders-message.png`: Evento JSON de pedido real (`La Belle`, `$210.00`, orden `9d49f887-46ea-4a48-8d46-6c3712168ac1`).
- `cloud-04-kafka-ui-shipping-message.png`: Evento JSON de envío real (`DHL`, `DHL-9D49F887-...-C187A1`, `PENDING`).
- `cloud-05-kafka-ui-consumer-groups.png`: Los 4 consumer groups activos en estado `STABLE` con 3 miembros cada uno.
- `cloud-06-kafka-ui-consumer-group-detail.png`: Detalle de `perfumeria-orders-analytics-group` (`Current Offset: 1`, `End Offset: 1`, `Lag: 0`).
- `cloud-07-terminal-compose-systemd.png`: Salida real de `docker compose ps` (Kafka + RabbitMQ) y `systemctl list-units 'perfumeria-*'` (8 servicios activos).
- `cloud-08-terminal-topics-logs.png`: `kafka-topics --describe` (3×3, ISR, retención) y logs reactivos `journalctl` de RabbitMQ + Kafka.
- `cloud-09-terminal-admin-jwt.png`: CRUD en `kafka-admin-service` (`201`, `200`, `204`, `400`) y validación JWT/CORS en AWS API Gateway.

## Evidencias Consola AWS, Azure y Frontend HTTPS
- `aws-01-ec2-t3large.jpg`: Instancia EC2 `perfumeria-app` escalada a `t3.large` (`184.192.192.105`).
- `aws-02-apigw-routes-created.png`: Creación de rutas de Kafka y Analytics y actualización de integraciones en AWS API Gateway.
- `aws-03-apigw-kafka-integration.png`: Integración HTTP `ANY /api/v1/admin/kafka/{proxy+}` hacia el BFF en EC2.
- `aws-04-apigw-jwt-authorizer.png`: Autorizador JWT `azure-ad` asociado a la ruta de Kafka.
- `aws-05-apigw-cors.png`: Configuración CORS con `https://184.192.192.105.sslip.io` y métodos `GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`.
- `azure-01-entra-redirect-uri.jpg`: Redirect URI `https://184.192.192.105.sslip.io` configurado como SPA en Microsoft Entra ID.
- `react-01-login-https.png`: Pantalla de login Entra ID sobre HTTPS.
- `react-02-catalog-admin.png`: Catálogo con sesión `ADMIN` activa.
- `react-03-admin-kafka-analytics.png`: Panel Admin mostrando **Analítica en Tiempo Real (Apache Kafka Streaming)** con ambos tópicos actualizados en vivo.

## Evidencias adicionales de prueba multi-partición y configuración (local)
- `01-kafka-ui-brokers.png` a `07-kafka-ui-consumer-group-detail.png`: Validación local con 3 checkouts en paralelo distribuidos en `P0`, `P1`, `P2`, configuración de retención (`04`) y alerta de fallback (`05`).
