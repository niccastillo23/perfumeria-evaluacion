---
title: "Informe Evaluación Parcial N°3 — Apache Kafka (Streaming y Analítica)"
subtitle: "PerfumerIA · Desarrollo Cloud Native I (DSY1107)"
author: "Integrantes: Nicolás Castillo, Benjamín Quiroz, Jackson Wong, Benjamín Catalán"
date: "Noviembre 2026"
lang: es-CL
---

# 1. Resumen ejecutivo

Se integró **Apache Kafka** para streaming de eventos, trazabilidad y analítica en tiempo real dentro de la plataforma **PerfumerIA**, complementando la arquitectura construida en las evaluaciones previas sin afectar las integraciones existentes con **RabbitMQ**, **Microsoft Entra ID** ni **AWS API Gateway**.

La solución incorpora un **clúster Kafka en Docker Compose** compuesto por **3 nodos Zookeeper en quórum**, **3 brokers Kafka** (`replication-factor=3`, `min.insync.replicas=2`) y **Kafka UI** (`:8090`), además de scripts replicables de aprovisionamiento y monitoreo CLI. Sobre este clúster se definieron **dos tópicos con 3 particiones y 3 réplicas cada uno** (`perfumeria.orders.events` y `perfumeria.shipping.events`), **productores y consumidores tipados** con DTOs, manejo robusto de errores y reintentos (`ErrorHandlingDeserializer` + `DefaultErrorHandler`), **4 consumer groups** con paralelismo (`concurrency=3`) y un nuevo **microservicio administrador de Kafka (`kafka-admin-service`, `:8088`)** basado en `AdminClient`, protegido detrás del BFF y AWS API Gateway mediante JWT y el scope `Admin.Read`.

Todo el ecosistema (Kafka, RabbitMQ, 8 microservicios Spring Boot y el frontend React con HTTPS vía `nginx` + Let's Encrypt) fue desplegado y validado en **AWS EC2 (`t3.large`, `184.192.192.105`)**. Un checkout real ejecutado desde `https://184.192.192.105.sslip.io` demostró la coexistencia limpia entre RabbitMQ y Kafka, actualizando en tiempo real el tracking del pedido y el nuevo panel de **Analítica en Tiempo Real (Apache Kafka Streaming)** en React con `lag = 0`.

# 2. Objetivos y alcance

- Integrar **streaming y analítica en tiempo real** con Apache Kafka sin alterar ni degradar las colas, exchanges y DLQ de **RabbitMQ**.
- Implementar un clúster tolerante a fallos (**3 Zookeeper + 3 brokers + Kafka UI**) administrable vía Docker Compose, API REST (`kafka-admin-service`) y scripts CLI.
- Diseñar **2 tópicos (3 particiones, 3 réplicas)** con políticas de retención (`retention.ms`) y limpieza (`cleanup.policy`) justificadas por cada caso de uso.
- Implementar productores y consumidores desacoplados con DTOs tipados, manejo explícito de errores y **4 consumer groups** que permitan balanceo de carga, auditoría independiente y actualización reactiva de estados.
- Desplegar la solución completa en **AWS EC2 + AWS API Gateway (JWT Entra ID + CORS) + React HTTPS** y respaldar cada indicador con capturas reales.

# 3. Arquitectura de la solución

![Arquitectura integrada PerfumerIA: Entra ID, API Gateway, BFF, RabbitMQ y Apache Kafka](../evidence/kafka/cloud-00-architecture-diagram.png)

## 3.1 Complementariedad entre RabbitMQ y Apache Kafka

| Dimensión | RabbitMQ (EP2 — intacto) | Apache Kafka (EP3 — nuevo) |
|---|---|---|
| **Rol en PerfumerIA** | Tareas operacionales puntuales 1-a-1 (notificaciones, documentos y solicitud de despacho) | Streaming de eventos, trazabilidad, auditoría y analítica en tiempo real |
| **Patrón** | Enrutamiento por exchanges (`topic`/`direct`), ACK manual y derivación a DLQ | Log distribuido inmutable con particiones, *offsets*, retención configurable y *pub/sub* multi-grupo |
| **Consumo** | Cada mensaje se consume y se elimina de la cola tras el ACK | Múltiples *consumer groups* leen el mismo flujo de forma independiente sin borrar los eventos |
| **Impacto entre sí** | Continúa procesando notificaciones, documentos y envíos sin modificaciones | Se alimenta en paralelo desde `orders-service` y `shipping-service` sin bloquear el checkout |

## 3.2 Justificación de la arquitectura de 3 Zookeeper, 3 Brokers y tópicos 3×3

- **3 nodos Zookeeper (`zookeeper-1`, `zookeeper-2`, `zookeeper-3`):** conforman un quórum tolerante a fallos de $N = 2f + 1 = 3$ nodos, permitiendo la caída de 1 nodo sin perder consenso en la elección de controlador ni metadatos del clúster.
- **3 brokers Kafka (`kafka-1`, `kafka-2`, `kafka-3`):** permiten configurar `replication-factor = 3` y `min.insync.replicas = 2`. Si un broker cae, las 2 réplicas sincronizadas restantes (ISR) garantizan **alta disponibilidad** y **cero pérdida de datos** junto a productores configurados con `acks = all` e idempotencia (`enable.idempotence = true`).
- **3 particiones por tópico:** habilitan procesamiento paralelo real entre los 3 hilos consumidores (`concurrency = 3`) de cada *consumer group*, usando `orderId` como clave de particionamiento para garantizar el orden estricto de eventos de un mismo pedido.

## 3.3 Topología de tópicos y Consumer Groups

| Tópico | Part. / Rép. | Retención y limpieza | Productor | Consumer Groups y responsabilidad |
|---|---:|---|---|---|
| **`perfumeria.orders.events`** | 3 / 3 (`min.insync.replicas=2`) | `retention.ms=604800000` (7 días), `cleanup.policy=delete` | `microservice-2` (`orders-service`) al confirmar el checkout | 1. `perfumeria-orders-analytics-group` (`admin-service`): ventas streaming, ticket promedio y **top producto real**.<br>2. `perfumeria-orders-audit-group` (`admin-service`): auditoría independiente del mismo flujo. |
| **`perfumeria.shipping.events`** | 3 / 3 (`min.insync.replicas=2`) | `retention.ms=2592000000` (30 días), `cleanup.policy=compact,delete` | `shipping-service` al crear envío, activar fallback o cambiar estado | 1. `perfumeria-shipping-analytics-group` (`admin-service`): métricas por carrier/estado y **alertas en tiempo real** ante `PENDING_FALLBACK`.<br>2. `perfumeria-order-tracking-group` (`orders-service`): actualiza automáticamente `shippingStatus` y `trackingNumber` de la orden. |

# 4. Paso a paso de implementación

## 4.1 Clúster Kafka con Docker Compose y Kafka UI

En `infra/kafka/docker-compose.yml` se definió el clúster completo con 3 nodos Zookeeper, 3 brokers Kafka (`confluentinc/cp-kafka:7.6.1`), el contenedor de aprovisionamiento `kafka-init` (`KAFKA_AUTO_CREATE_TOPICS_ENABLE=false` para exigir creación explícita 3×3) y **Kafka UI** (`provectuslabs/kafka-ui:latest`) expuesto únicamente en loopback (`127.0.0.1:8090`). Además, se ajustaron los heaps JVM (`ZOOKEEPER_HEAP_OPTS`, `KAFKA_BROKER_HEAP_OPTS`, `KAFKA_UI_JAVA_OPTS`) para operar de forma estable junto a RabbitMQ y los 8 microservicios Spring Boot.

```bash
docker compose -f infra/kafka/docker-compose.yml up -d
docker compose -f infra/kafka/docker-compose.yml ps
./infra/kafka/scripts/inspect-topics.sh
```

![Brokers activos en Kafka UI sobre AWS EC2 (3 brokers, 56/56 particiones online, 0 URP)](../evidence/kafka/cloud-01-kafka-ui-brokers.png)

![Tópicos perfumeria.orders.events y perfumeria.shipping.events con 3 particiones y factor de replicación 3 en Kafka UI (EC2)](../evidence/kafka/cloud-02-kafka-ui-topics.png)

![Configuración de retención, cleanup.policy y min.insync.replicas verificada en Kafka UI](../evidence/kafka/04-kafka-ui-orders-settings.png)

## 4.2 Configuración centralizada del cliente Kafka

Todas las propiedades de conexión, serialización, reintentos y administración de tópicos viven centralizadas en `application.yml` (bloques `spring.kafka` y `app.kafka`) y clases `@Configuration` dedicadas (`OrderKafkaConfiguration`, `ShippingKafkaConfiguration`, `AdminKafkaConfiguration`):

```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:127.0.0.1:9092,127.0.0.1:9093,127.0.0.1:9094}
    producer:
      acks: all
      retries: 3
      properties:
        enable.idempotence: true
        max.in.flight.requests.per.connection: 5
    consumer:
      auto-offset-reset: earliest
      enable-auto-commit: false
    listener:
      ack-mode: record
      concurrency: 3

app:
  kafka:
    topics:
      orders-events:
        name: perfumeria.orders.events
        partitions: 3
        replicas: 3
        min-insync-replicas: 2
        retention-ms: 604800000
        cleanup-policy: delete
```

## 4.3 Diseño de eventos (DTOs tipados) y productores

Los eventos fueron modelados como *Java records* tipados e inmutables, serializados en JSON sin acoplar encabezados de clase entre microservicios (`JsonSerializer.ADD_TYPE_INFO_HEADERS = false`):

- **`OrderStreamEvent`** (`perfumeria.orders.events`): incluye `eventId` (trazabilidad/idempotencia), `orderId` (clave de partición), `items` (`productId`, `name`, `brand`, `price`, `quantity` — necesarios para calcular el top producto real), `total`, `status`, `paymentMethod`, `transactionId`, `carrier`, `destination` y `occurredAt`.
- **`ShipmentStreamEvent`** (`perfumeria.shipping.events`): incluye `eventId`, `shipmentId`, `orderId` (clave de partición), `carrier`, `trackingNumber`, `status`, `destination`, `estimatedCost`, `fallbackTriggered` (permite detectar en tiempo real activaciones del Circuit Breaker) y `occurredAt`.

Ambos productores (`OrderKafkaEventPublisher` y `ShipmentKafkaEventPublisher`) utilizan `KafkaOperations`, validan el payload antes de publicar y manejan errores de forma no bloqueante para que una falla temporal del broker de streaming nunca interrumpa el checkout ni el envío.

![Evento JSON de pedido real (La Belle, $210.00) en perfumeria.orders.events en AWS EC2](../evidence/kafka/cloud-03-kafka-ui-orders-message.png)

![Evento JSON de envío real (DHL, PENDING) en perfumeria.shipping.events en AWS EC2](../evidence/kafka/cloud-04-kafka-ui-shipping-message.png)

![Prueba de distribución en las 3 particiones (P0, P1, P2) y detección del evento PENDING_FALLBACK del Circuit Breaker](../evidence/kafka/05-kafka-ui-shipping-messages.png)

## 4.4 Consumidores, Consumer Groups y manejo de errores

Cada consumidor utiliza `@KafkaListener` con separación estricta entre la capa de mensajería y los servicios de dominio:

- **`OrderAnalyticsConsumer`** (`perfumeria-orders-analytics-group`) y **`OrderAuditConsumer`** (`perfumeria-orders-audit-group`) leen independientemente `perfumeria.orders.events` y delegan en `RealTimeAnalyticsService`.
- **`ShippingAnalyticsConsumer`** (`perfumeria-shipping-analytics-group`) consume `perfumeria.shipping.events` para actualizar métricas logísticas y registrar alertas automáticas cuando `fallbackTriggered = true`.
- **`OrderShipmentStatusConsumer`** (`perfumeria-order-tracking-group`) consume `perfumeria.shipping.events` en `orders-service` y delega en `OrderTrackingService` para actualizar `shippingStatus` y `trackingNumber` en la base de datos.
- **Manejo de errores:** se configuró `ErrorHandlingDeserializer` (evitando bucles infinitos ante JSON corrupto), validación explícita de campos obligatorios y `DefaultErrorHandler` con `FixedBackOff` (`3` intentos con retardo de `500 ms`), marcando `IllegalArgumentException` como no reintentable y registrando tópico, partición, offset y causa en los logs.

![Los 4 Consumer Groups en estado STABLE con 3 miembros activos cada uno en Kafka UI (EC2)](../evidence/kafka/cloud-05-kafka-ui-consumer-groups.png)

![Supervisión de offsets, asignación de particiones y Consumer Lag = 0 en perfumeria-orders-analytics-group (EC2)](../evidence/kafka/cloud-06-kafka-ui-consumer-group-detail.png)

![Verificación CLI de tópicos 3x3 y logs reactivos en tiempo real (RabbitMQ + Kafka) en AWS EC2](../evidence/kafka/cloud-08-terminal-topics-logs.png)

## 4.5 Microservicio administrador de Kafka (`kafka-admin-service`)

Espejo arquitectónico de `rabbit-admin-service`, el servicio `kafka-admin-service` escucha solo en loopback (`127.0.0.1:8088`), encapsula las operaciones sobre `AdminClient` en `KafkaAdminService` (`KafkaAdminOperations`) y se publica a través del BFF en `/api/v1/admin/kafka/**` protegido con el scope `Admin.Read`.

| Operación | Método y ruta interna | Ruta protegida en BFF / API Gateway |
|---|---|---|
| Listar tópicos | `GET /api/kafka/topics` | `GET /api/v1/admin/kafka/topics` |
| Describir tópico (particiones, ISR, configs) | `GET /api/kafka/topics/{name}` | `GET /api/v1/admin/kafka/topics/{name}` |
| Crear tópico | `POST /api/kafka/topics` | `POST /api/v1/admin/kafka/topics` |
| Modificar configuración (`retention.ms`, etc.) | `PUT /api/kafka/topics/{name}/config` | `PUT /api/v1/admin/kafka/topics/{name}/config` |
| Eliminar tópico | `DELETE /api/kafka/topics/{name}` | `DELETE /api/v1/admin/kafka/topics/{name}` |
| Listar consumer groups | `GET /api/kafka/consumer-groups` | `GET /api/v1/admin/kafka/consumer-groups` |
| Inspeccionar offsets y lag por partición | `GET /api/kafka/consumer-groups/{groupId}` | `GET /api/v1/admin/kafka/consumer-groups/{groupId}` |

Además se incluyen scripts replicables en `infra/kafka/scripts/`: `create-topics.sh`, `inspect-topics.sh` e `inspect-consumer-groups.sh`.

![CRUD de kafka-admin-service (201/200/204/400) y validación JWT/CORS en AWS API Gateway](../evidence/kafka/cloud-09-terminal-admin-jwt.png)

## 4.6 Integración con el frontend React

Se mantuvo el frontend React + Vite + MSAL (`https://184.192.192.105.sslip.io`) y se incorporó en el **Panel de Administración** la vista **Analítica en Tiempo Real (Apache Kafka Streaming)** consumiendo `GET /api/v1/admin/analytics` (protegido por `Admin.Read`). Al ejecutar un checkout real, el panel muestra de inmediato el contador de eventos, ventas en streaming, auditoría, alertas de fallback y las tablas en vivo de los últimos eventos de `perfumeria.orders.events` y `perfumeria.shipping.events` con su partición y offset.

![Login con Microsoft Entra ID servido sobre HTTPS en AWS EC2](../evidence/kafka/react-01-login-https.png)

![Catálogo de fragancias con sesión ADMIN activa en https://184.192.192.105.sslip.io](../evidence/kafka/react-02-catalog-admin.png)

![Panel Admin en React mostrando la Analítica en Tiempo Real alimentada por Apache Kafka](../evidence/kafka/react-03-admin-kafka-analytics.png)

## 4.7 Despliegue en AWS EC2, API Gateway y Microsoft Entra ID

1. **AWS EC2 (`i-01de62ff841db6595`):** la instancia `perfumeria-app` se escaló de `t3.small` (2 GiB RAM) a **`t3.large` (7.6 GiB RAM)** para ejecutar con holgura (4.3 GiB libres) los 3 Zookeeper, 3 brokers Kafka, Kafka UI, 2 nodos RabbitMQ, los 8 microservicios `systemd` y `nginx` con TLS Let's Encrypt en `https://184.192.192.105.sslip.io`.
2. **AWS API Gateway (`perfumeria-api` / `zu1dfduu53`):** se actualizaron las integraciones a `184.192.192.105:8080`, se agregaron las rutas `GET/OPTIONS /api/v1/admin/analytics` y `ANY/OPTIONS /api/v1/admin/kafka/{proxy+}` con autorizador JWT **`azure-ad`** (`Admin.Read`) y CORS habilitado con `GET`, `POST`, `PUT`, `DELETE` y `OPTIONS`.
3. **Microsoft Entra ID:** se registró `https://184.192.192.105.sslip.io` como Redirect URI bajo **Aplicación de página única (SPA)** en `PerfumerIA Frontend`.

![Instancia AWS EC2 perfumeria-app escalada a t3.large en ejecución (184.192.192.105)](../evidence/kafka/aws-01-ec2-t3large.jpg)

![Clúster Kafka + RabbitMQ y los 8 servicios systemd activos en AWS EC2](../evidence/kafka/cloud-07-terminal-compose-systemd.png)

![Creación de rutas de Kafka y Analytics y actualización de integraciones en AWS API Gateway](../evidence/kafka/aws-02-apigw-routes-created.png)

![Integración HTTP ANY /api/v1/admin/kafka/{proxy+} hacia el BFF en EC2](../evidence/kafka/aws-03-apigw-kafka-integration.png)

![Autorizador JWT azure-ad (emisor Entra ID y audiencia API) asociado a la ruta de Kafka](../evidence/kafka/aws-04-apigw-jwt-authorizer.png)

![Configuración CORS en AWS API Gateway con origen HTTPS y métodos DELETE, GET, OPTIONS, POST, PUT](../evidence/kafka/aws-05-apigw-cors.png)

![Redirect URI https://184.192.192.105.sslip.io configurado como SPA en Microsoft Entra ID](../evidence/kafka/azure-01-entra-redirect-uri.jpg)

# 5. Cumplimiento de las rúbricas (EP5 y EP6)

## 5.1 Rúbrica Encargo / Código (EP5 — 12%)

| # | Indicador de Evaluación | Pond. | Evidencia implementada |
|---|---|---:|---|
| 1 | Configuración completa del cliente Kafka | 12% | `application.yml` + `OrderKafkaConfiguration`, `ShippingKafkaConfiguration`, `AdminKafkaConfiguration` (`bootstrap-servers`, `acks=all`, idempotencia, `JsonSerializer`, `ErrorHandlingDeserializer`, `concurrency=3`) |
| 2 | Productores y consumidores para ambos tópicos con DTOs tipados | 12% | `OrderStreamEvent`, `OrderStreamItemDto`, `ShipmentStreamEvent` interactuando con `perfumeria.orders.events` y `perfumeria.shipping.events` |
| 3 | Microservicio administrador con endpoints de gestión | 6% | `kafka-admin-service` (`:8088`) y `KafkaAdminProxyController` en BFF (`/api/v1/admin/kafka/**`) |
| 4 | Productores Kafka correctamente implementados | 14% | `OrderKafkaEventPublisher` (`microservice-2`) y `ShipmentKafkaEventPublisher` (`shipping-service`) con clave `orderId` |
| 5 | Consumidores `@KafkaListener` con separación dominio/mensajería | 14% | 4 listeners delegando en `RealTimeAnalyticsService` y `OrderTrackingService` |
| 6 | Manejo adecuado de errores en procesamiento de eventos | 12% | `ErrorHandlingDeserializer`, validaciones explícitas, `DefaultErrorHandler` + `FixedBackOff` y logging contextual |
| 7 | Parámetros de administración de tópicos (`retention`, `cleanup.policy`, particiones y réplicas) | 12% | 3 particiones, 3 réplicas, `min.insync.replicas=2`, `retention.ms` (7d y 30d) y `cleanup.policy` (`delete` y `compact,delete`) |
| 8 | Configuración estratégica de *consumer groups* | 12% | 4 grupos (`orders-analytics`, `orders-audit`, `shipping-analytics`, `order-tracking`) balanceando 3 particiones |
| 9 | Operaciones replicables de administración de tópicos y grupos | 6% | `KafkaAdminService` (`AdminClient` + cálculo de `lag`) y scripts en `infra/kafka/scripts/` |

## 5.2 Rúbrica Presentación / Defensa (EP6 — 18%)

| # | Indicador de Evaluación | Pond. | Respaldo en evidencias |
|---|---|---:|---|
| 1 | Arquitectura Kafka en Docker Compose (3 ZK + 3 brokers) | 10% | `cloud-01-kafka-ui-brokers.png`, `cloud-07-terminal-compose-systemd.png` |
| 2 | Justificación de 2 tópicos con 3 particiones y 3 réplicas | 10% | `cloud-02-kafka-ui-topics.png`, `cloud-08-terminal-topics-logs.png` |
| 3 | Uso de Kafka UI en operación y monitoreo | 5% | `cloud-01` a `cloud-06` (brokers, tópicos, mensajes, grupos) |
| 4 | Flujo completo de producción y consumo entre microservicios | 12% | `cloud-00-architecture-diagram.png`, `cloud-08-terminal-topics-logs.png` |
| 5 | Diseño de eventos y estructura de campos | 6% | `cloud-03-kafka-ui-orders-message.png`, `cloud-04-kafka-ui-shipping-message.png` |
| 6 | Reacción del sistema en tiempo real / cuasi real | 12% | `react-03-admin-kafka-analytics.png`, `05-kafka-ui-shipping-messages.png` |
| 7 | Administración de Kafka (particiones, réplicas, retention, grupos) | 15% | `04-kafka-ui-orders-settings.png`, `cloud-09-terminal-admin-jwt.png` |
| 8 | Supervisión de métricas (`offsets`, `lag`, distribución) | 15% | `cloud-05-kafka-ui-consumer-groups.png`, `cloud-06-kafka-ui-consumer-group-detail.png` |
| 9 | Definición de casos de uso de streaming y su configuración | 15% | Sección 3.3 (analítica/auditoría 7d `delete` vs tracking/alertas 30d `compact,delete`) |

# 6. Pruebas ejecutadas

- **Pruebas unitarias Backend (`mvn test`):** 100% exitosas en `microservice-2`, `shipping-service`, `admin-service`, `kafka-admin-service`, `bff` (incluyendo pruebas JWT `401`/`403`/`201`/`200` para `/api/v1/admin/kafka/**` y `/api/v1/admin/analytics`) y `rabbit-admin-service`.
- **Pruebas Frontend (`npm test` y `npm run build`):** 14/14 pruebas Vitest aprobadas y build de producción compilado limpio.
- **Prueba E2E local multi-partición y fallback:** 3 checkouts simultáneos distribuidos en `P0`, `P1` y `P2`, validando el cálculo del top producto real (`Wooden Sage`) y la alerta en tiempo real ante `PENDING_FALLBACK`.
- **Prueba E2E en AWS EC2 (`https://184.192.192.105.sslip.io`):** login Entra ID, checkout real (`La Belle`, `$210.00`, orden `9d49f887-46ea-4a48-8d46-6c3712168ac1`), procesamiento simultáneo en RabbitMQ y ambos tópicos de Kafka, actualización automática en el Panel Admin y verificación `lag = 0` en los 4 *consumer groups*.
- **CRUD administrativo y seguridad en AWS:** `POST` (`201`), `PUT` (`200`), `DELETE` (`204`), prefijo reservado `__consumer_offsets` (`400`), rutas protegidas sin token/token inválido (`401`) y CORS preflight (`200`/`204`).

# 7. Conclusiones

La incorporación de **Apache Kafka** en **PerfumerIA** demuestra una arquitectura cloud-native madura donde coexisten dos paradigmas complementarios: **RabbitMQ** resuelve las tareas operacionales asíncronas con ACK manual y DLQ, mientras que **Kafka** provee una columna vertebral de streaming tolerante a fallos (3 Zookeeper, 3 brokers, tópicos 3×3) para analítica en tiempo real, auditoría independiente y sincronización reactiva de tracking. Todo el sistema opera de extremo a extremo sobre AWS EC2, protegido por Microsoft Entra ID y AWS API Gateway, y verificable tanto desde Kafka UI como desde la API REST administrativa y los scripts CLI.

# 8. Anexos

- **Repositorio GitHub:** `https://github.com/niccastillo23/perfumeria-evaluacion`
- **URL Frontend HTTPS (AWS EC2):** `https://184.192.192.105.sslip.io`
- **URL AWS API Gateway:** `https://zu1dfduu53.execute-api.us-east-1.amazonaws.com`
- **Scripts de infraestructura y monitoreo:** `infra/kafka/docker-compose.yml`, `infra/kafka/scripts/create-topics.sh`, `infra/kafka/scripts/inspect-topics.sh`, `infra/kafka/scripts/inspect-consumer-groups.sh`
- **Catálogo completo de capturas:** `docs/kafka/EVIDENCIAS.md` y `docs/evidence/kafka/`
