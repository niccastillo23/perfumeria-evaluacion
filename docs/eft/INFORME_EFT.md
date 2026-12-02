---
title: "Informe Técnico — Evaluación Final Transversal (EFT)"
subtitle: "PerfumerIA · Plataforma Empresarial Distribuida Cloud Native · DSY1107"
author: "Integrantes: Nicolás Castillo, Benjamín Quiroz, Jackson Wong, Benjamín Catalán"
date: "Diciembre 2026"
lang: es-CL
---

# 1. Resumen ejecutivo

El presente informe documenta la implementación técnica integral de **PerfumerIA**, solución empresarial distribuida basada en arquitectura de microservicios desarrollada a lo largo del semestre para la **Evaluación Final Transversal (EFT)** de **DSY1107 — Desarrollo Cloud Native I**.

La plataforma integra en un ecosistema único y operativo en **AWS Cloud (`EC2 t3.large`, `184.192.192.105`)** todas las capacidades cloud-native exigidas:

- **Identidad y Seguridad Cloud (IDaaS):** tenant en **Microsoft Entra ID** con usuarios registrados, registro de aplicaciones separadas (*PerfumerIA API* y *PerfumerIA Frontend*), flujo **OAuth 2.0 / OpenID Connect con PKCE** mediante MSAL React, alta de usuarios vía **Microsoft Graph**, y validación estricta de **JWT y scopes** (`Catalog.Read`, `Orders.Create`, `Admin.Read`) tanto en **AWS API Gateway** como en el **BFF Spring Boot (`:8080`)**.
- **API Manager en la nube:** instancia HTTP **AWS API Gateway (`perfumeria-api`)** exponiendo todos los endpoints del backend al frontend HTTPS (`https://184.192.192.105.sslip.io`), con autorizador JWT `azure-ad` y CORS completo (`GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`).
- **Backend de Microservicios y Persistencia:** 8 microservicios activos en **Java 17 + Spring Boot 3.2.5** (`bff`, `catalog`, `orders`, `profile`, `admin`, `shipping`, `rabbit-admin`, `kafka-admin`), configurados con entidades JPA, repositorios y esquemas separados para **PostgreSQL Cloud** (`catalog_schema`, `orders_schema`, `profile_schema`, `shipping_schema`) y perfil `h2` para demostración ágil y pruebas automatizadas.
- **Mensajería Asíncrona con RabbitMQ:** clúster de **2 nodos** en Docker Compose (`rabbitmq1`, `rabbitmq2`), exchanges **`topic`** y **`direct`**, **3 colas durables con sus 3 DLQ** operativas, ACK manual, reintentos, registro en logs de mensajes no entregados y microservicio administrador (`rabbit-admin-service`, `:8087`).
- **Streaming y Analítica con Apache Kafka:** arquitectura en Docker Compose con **3 nodos Zookeeper en quórum**, **3 brokers Kafka** (`replication-factor=3`, `min.insync.replicas=2`) y **Kafka UI (`:8090`)**, **2 tópicos con 3 particiones y 3 réplicas** (`perfumeria.orders.events` y `perfumeria.shipping.events`), **4 consumer groups** en estado `STABLE` con `lag = 0`, panel de analítica en tiempo real en React y microservicio administrador (`kafka-admin-service`, `:8088`).

# 2. Arquitectura general de la solución

![Arquitectura empresarial distribuida de PerfumerIA: Entra ID, AWS API Gateway, BFF, Microservicios, RabbitMQ y Apache Kafka](../evidence/kafka/cloud-00-architecture-diagram.png)

## 2.1 Componentes del sistema

| Componente | Puerto | Tecnología | Responsabilidad principal |
|---|---:|---|---|
| Frontend SPA | 443 (`nginx`) | React 18 + Vite + MSAL | Login OIDC/PKCE, registro, catálogo, checkout y Panel Admin con analítica Kafka en tiempo real |
| AWS API Gateway | HTTPS | AWS HTTP API (`zu1dfduu53`) | Punto único de entrada cloud, autorizador JWT `azure-ad`, CORS y enrutamiento hacia el BFF |
| BFF (`perfumeria-bff`) | 8080 | Spring Boot + OAuth2 Resource Server | Validación JWT/scopes, registro contra Microsoft Graph y proxy protegido hacia microservicios |
| Catálogo (`microservice-1`) | 8081 | Spring Boot + Spring Data JPA | Gestión CRUD y consultas de fragancias (`catalog_schema`) |
| Pedidos (`microservice-2`) | 8082 | Spring Boot + JPA + AMQP + Kafka | Checkout, Factory de pagos, productor RabbitMQ + Kafka (`orders.events`), consumidor de notificaciones, documentos y tracking |
| Perfil (`profile-service`) | 8084 | Spring Boot + Spring Data JPA | Consulta y gestión de perfiles de usuario (`profile_schema`) |
| Admin (`admin-service`) | 8085 | Spring Boot + Spring Kafka | Estadísticas consolidadas y 3 *consumer groups* de analítica/auditoría/alertas en tiempo real |
| Envíos (`shipping-service`) | 8086 | Spring Boot + Resilience4j + AMQP + Kafka | Despachos con Circuit Breaker, consumidor RabbitMQ (`shipping.requests`) y productor Kafka (`shipping.events`) |
| Rabbit Admin (`rabbit-admin-service`) | 8087 (`127.0.0.1`) | Spring Boot + `AmqpAdmin` | API REST validada para crear y eliminar colas, exchanges y bindings |
| Kafka Admin (`kafka-admin-service`) | 8088 (`127.0.0.1`) | Spring Boot + Kafka `AdminClient` | API REST validada para CRUD de tópicos, configuraciones dinámicas y consulta de *consumer groups* / `lag` |
| Clúster RabbitMQ | 5672/5673 (`127.0.0.1`) | Docker Compose (`rabbitmq:4.2-management`) | 2 nodos en clúster, exchanges `topic`/`direct`, 3 colas durables + 3 DLQ |
| Clúster Apache Kafka + Kafka UI | 9092–9094 / 8090 (`127.0.0.1`) | Docker Compose (`cp-zookeeper`/`cp-kafka 7.6.1`) | 3 Zookeeper + 3 Brokers + Kafka UI, 2 tópicos 3×3 y scripts CLI |

## 2.2 Complementariedad entre RabbitMQ y Apache Kafka

| Dimensión | RabbitMQ | Apache Kafka |
|---|---|---|
| **Casos de uso en PerfumerIA** | Tareas operacionales 1-a-1: aviso de pedido, generación de documento y solicitud de despacho | Streaming inmutable: analítica de ventas en vivo, auditoría independiente, sincronización de tracking y alertas de fallback |
| **Topología** | Clúster 2 nodos, exchanges `topic` y `direct`, 3 colas + 3 DLQ | 3 Zookeeper + 3 Brokers + Kafka UI, 2 tópicos (3 particiones / 3 réplicas cada uno) |
| **Garantía y resiliencia** | ACK manual, reintentos controlados y derivación a DLQ con logs | `acks=all`, idempotencia, `min.insync.replicas=2`, retención configurable y *offsets* por *consumer group* |

# 3. Identidad y Seguridad Cloud (Microsoft Entra ID + OAuth 2.0 / OIDC)

## 3.1 Tenant IDaaS, usuarios registrados y aplicaciones

En el tenant de **Microsoft Entra ID** se almacenan los usuarios de la plataforma (incluyendo cuentas administrativas y usuarios dados de alta desde el formulario web contra **Microsoft Graph** mediante `POST /api/v1/auth/register`) y se registraron dos aplicaciones separadas para seguir buenas prácticas OAuth 2.0:

1. **`PerfumerIA API` (`295bc944-c4fa-4528-a5ed-27be44b61c6f`):** expone los scopes `Catalog.Read`, `Orders.Create` y `Admin.Read`, define los App Roles (`ADMIN`, `CLIENT`, `EXECUTIVE`) y cuenta con el permiso `User.ReadWrite.All` de Microsoft Graph (usado exclusivamente desde el BFF en servidor).
2. **`PerfumerIA Frontend` (`16ab7161-5d51-4b03-a5df-3a0c914821a4`):** aplicación de tipo **SPA** con flujo Authorization Code + PKCE, sin secretos en el navegador y Redirect URI configurado en `https://184.192.192.105.sslip.io`.

![Tenant Microsoft Entra ID con los usuarios registrados del sistema](../evidence/eft/eft-02-entra-users.jpg)

![Registros de aplicaciones PerfumerIA API y PerfumerIA Frontend en Entra ID](../evidence/eft/ep1-01-entra-apps.png)

![Permisos de Microsoft Graph otorgados con consentimiento de administrador](../evidence/eft/ep1-02-entra-graph-permissions.png)

![Redirect URI https://184.192.192.105.sslip.io configurado como SPA en Entra ID](../evidence/kafka/azure-01-entra-redirect-uri.jpg)

## 3.2 Flujo OAuth 2.0 / OIDC en Frontend y Validación JWT en Backend

El frontend React utiliza `@azure/msal-browser` y `@azure/msal-react` para autenticar al usuario y adquirir *Access Tokens* por operación (`apiClient.js`), enviándolos como `Authorization: Bearer <JWT>`. En el backend, `SecurityConfig.java` del BFF configura Spring Security como **OAuth2 Resource Server** validando firma criptográfica (JWKS), emisor (`issuer`), audiencia (`audience`) y autorización granular mediante `@PreAuthorize("hasAuthority('SCOPE_...')")`.

![Formulario de alta de cuentas en Entra ID a través del BFF y Microsoft Graph](../evidence/eft/ep1-05-register-form.png)

![Sesión iniciada con usuario registrado (rol CLIENT) validando control de acceso por roles](../evidence/eft/ep1-06-client-role-session.png)

# 4. API Manager en la Nube (AWS API Gateway)

Se creó la instancia HTTP **`perfumeria-api`** (`zu1dfduu53`, etapa `$default`, URL `https://zu1dfduu53.execute-api.us-east-1.amazonaws.com`) en **AWS API Gateway**, exponiendo todos los endpoints del backend publicados por el BFF (`184.192.192.105:8080`) al frontend React:

| Ruta en API Gateway | Integración Backend (BFF `:8080`) | Autorizador JWT y Scope |
|---|---|---|
| `GET /api/v1/health` | `GET .../api/v1/health` | Pública (`200`) |
| `POST /api/v1/auth/register` | `POST .../api/v1/auth/register` | Pública (`201`, alta en Entra ID) |
| `GET /api/v1/shop/catalog` | `GET .../api/v1/shop/catalog` | `azure-ad` (`Catalog.Read`) |
| `POST /api/v1/shop/checkout` | `POST .../api/v1/shop/checkout` | `azure-ad` (`Orders.Create`) |
| `GET /api/v1/profile/{username}` | `GET .../api/v1/profile/{username}` | `azure-ad` (JWT válido) |
| `GET /api/v1/admin/stats` y `/users` | `GET .../api/v1/admin/stats` y `/users` | `azure-ad` (`Admin.Read`) |
| `GET /api/v1/admin/analytics` | `GET .../api/v1/admin/analytics` | `azure-ad` (`Admin.Read`) |
| `ANY /api/v1/admin/rabbitmq/{proxy+}` | `ANY .../api/v1/admin/rabbitmq/{proxy}` | `azure-ad` (`Admin.Read`) |
| `ANY /api/v1/admin/kafka/{proxy+}` | `ANY .../api/v1/admin/kafka/{proxy}` | `azure-ad` (`Admin.Read`) |
| `OPTIONS /api/v1/admin/...` | Preflight CORS sin autorizador | Abierta (`200`/`204`) |

![Instancia AWS API Gateway perfumeria-api desplegada en etapa $default](../evidence/eft/ep1-03-apigw-stage-url.png)

![Rutas creadas e integraciones actualizadas hacia la EC2 184.192.192.105:8080](../evidence/kafka/aws-02-apigw-routes-created.png)

![Detalle de integración HTTP hacia el backend BFF para administración de Kafka](../evidence/kafka/aws-03-apigw-kafka-integration.png)

![Autorizador JWT azure-ad integrado con el emisor de Entra ID y audiencia de PerfumerIA API](../evidence/kafka/aws-04-apigw-jwt-authorizer.png)

![Configuración CORS en API Gateway permitiendo https://184.192.192.105.sslip.io y todos los métodos HTTP](../evidence/kafka/aws-05-apigw-cors.png)

![Validación de seguridad en red: 200 con scope válido, 403 sin scope Admin.Read y 204 en preflight CORS](../evidence/eft/ep1-04-jwt-403-200-network.png)

# 5. Microservicios, Persistencia Cloud, Frontend HTTPS y Despliegue AWS EC2

## 5.1 Persistencia de datos (PostgreSQL Cloud + perfil H2)

Cada microservicio de dominio declara sus entidades JPA (`@Entity`), repositorios Spring Data (`JpaRepository`) y propiedades externalizadas para **PostgreSQL Cloud** (`spring.datasource.url=${DB_URL}`, `DB_USERNAME`, `DB_PASSWORD`, driver `org.postgresql.Driver` y esquemas aislados `catalog_schema`, `orders_schema`, `profile_schema` y `shipping_schema`), manteniendo además perfiles `h2` (`application-h2.properties` / `.yml`) que permiten ejecutar pruebas unitarias aisladas y la demostración ágil en AWS EC2 sin depender de credenciales externas versionadas.

## 5.2 Despliegue integral en AWS EC2 (`t3.large`) y Frontend React HTTPS

La instancia EC2 **`perfumeria-app` (`i-01de62ff841db6595`, `t3.large`, 7.6 GiB RAM, IP `184.192.192.105`)** ejecuta simultáneamente:

- Los **8 microservicios Spring Boot** gestionados como servicios `systemd` (`active running`).
- Los clústeres **RabbitMQ (2 nodos)** y **Apache Kafka (3 Zookeeper + 3 brokers + Kafka UI)** mediante Docker Compose.
- El build de producción de **React (`dist/`)** servido por **`nginx` con certificado TLS de Let's Encrypt** en `https://184.192.192.105.sslip.io`.

![Instancia AWS EC2 perfumeria-app tipo t3.large en ejecución (184.192.192.105)](../evidence/kafka/aws-01-ec2-t3large.jpg)

![Clústeres Docker Compose (Kafka + RabbitMQ) y 8 servicios systemd activos en AWS EC2](../evidence/kafka/cloud-07-terminal-compose-systemd.png)

![Pantalla de login con Microsoft Entra ID servida sobre HTTPS en AWS EC2](../evidence/kafka/react-01-login-https.png)

![Catálogo de fragancias consumido desde AWS API Gateway con sesión ADMIN activa](../evidence/kafka/react-02-catalog-admin.png)

![Panel de Administración en React mostrando Analítica en Tiempo Real (Apache Kafka Streaming)](../evidence/kafka/react-03-admin-kafka-analytics.png)

# 6. Mensajería Asíncrona con RabbitMQ

## 6.1 Clúster de 2 nodos, Exchanges, 3 Colas y 3 DLQ

En `infra/rabbitmq/docker-compose.yml` se levanta un **clúster de 2 nodos (`rabbitmq1`, `rabbitmq2`)** con cookie Erlang compartida y puertos enlazados únicamente a loopback (`127.0.0.1`). Las propiedades de mensajería están centralizadas en `application.yml` (`app.messaging.*`) y los beans `Queue`, `Exchange` y `Binding` se declaran en `OrderRabbitConfiguration` y `ShippingRabbitConfiguration`:

| Propósito | Exchange y Tipo | Routing Key | Cola Durable | Dead Letter Queue (DLQ) |
|---|---|---|---|---|
| Aviso de pedido | `perfumeria.orders.topic` (`topic`) | `orders.*` | `perfumeria.orders.notifications` | `perfumeria.orders.notifications.dlq` |
| Documento de compra | `perfumeria.orders.topic` (`topic`) | `orders.paid` | `perfumeria.orders.documents` | `perfumeria.orders.documents.dlq` |
| Solicitud de envío | `perfumeria.shipping.direct` (`direct`) | `shipping.requested` | `perfumeria.shipping.requests` | `perfumeria.shipping.requests.dlq` |
| Carta muerta | `perfumeria.dead-letter.direct` (`direct`) | claves `.dead` | — | Enrutamiento a las 3 DLQ |

Los consumidores (`OrderNotificationListener`, `OrderDocumentListener` y `ShipmentRequestedListener`) utilizan `@RabbitListener`, **confirmación manual (ACK)** y `RabbitConsumerSupport` para gestionar reintentos, registrar el error en logs y enviar payloads defectuosos mediante `NACK` sin *requeue* hacia su DLQ correspondiente.

![Verificación de clúster RabbitMQ de 2 nodos en ejecución](../evidence/rabbitmq/02-cluster-status.png)

![RabbitMQ Management UI en AWS EC2 mostrando ambos nodos activos en clúster](../evidence/rabbitmq/04-management-overview-cloud.png)

![Exchanges direct y topic configurados en RabbitMQ](../evidence/rabbitmq/05-exchanges-bindings.png)

![Las 3 colas durables con sus 3 DLQ y mensaje rechazado almacenado en DLQ](../evidence/rabbitmq/06-queues-dlq.png)

![Consumidores procesando eventos con ACK manual y derivación a DLQ registrada en logs](../evidence/rabbitmq/10-async-consumers.png)

![Detalle de mensaje en carta muerta dentro de perfumeria.shipping.requests.dlq](../evidence/rabbitmq/11-dlq-error.png)

## 6.2 Microservicio Administrador de RabbitMQ (`rabbit-admin-service`)

Escucha en `127.0.0.1:8087`, encapsula la lógica sobre `AmqpAdmin` en `RabbitAdminService` y expone endpoints validados detrás del BFF (`/api/v1/admin/rabbitmq/**`, scope `Admin.Read`) para crear y eliminar **colas**, **exchanges** y **bindings**, rechazando nombres reservados (`amq.*`) con `HTTP 400`.

![Pruebas CRUD y validación 400 en rabbit-admin-service](../evidence/rabbitmq/12-rabbit-admin-api.png)

# 7. Streaming y Analítica en Tiempo Real con Apache Kafka

## 7.1 Clúster 3 Zookeeper + 3 Brokers + Kafka UI y 2 Tópicos 3×3

En `infra/kafka/docker-compose.yml` se despliega un clúster tolerante a fallos compuesto por **3 nodos Zookeeper en quórum**, **3 brokers Kafka** (`default.replication.factor=3`, `min.insync.replicas=2`, `KAFKA_AUTO_CREATE_TOPICS_ENABLE=false`), aprovisionamiento explícito `kafka-init` y **Kafka UI (`127.0.0.1:8090`)**.

| Tópico | Part. / Rép. | Políticas de retención y limpieza | Productor | Consumer Groups (`concurrency=3`) |
|---|---:|---|---|---|
| **`perfumeria.orders.events`** | 3 / 3 | `retention.ms=604800000` (7 días), `cleanup.policy=delete` | `microservice-2` (`OrderKafkaEventPublisher`) | `perfumeria-orders-analytics-group` (KPIs y Top Producto real) y `perfumeria-orders-audit-group` (auditoría independiente) |
| **`perfumeria.shipping.events`** | 3 / 3 | `retention.ms=2592000000` (30 días), `cleanup.policy=compact,delete` | `shipping-service` (`ShipmentKafkaEventPublisher`) | `perfumeria-shipping-analytics-group` (alertas fallback) y `perfumeria-order-tracking-group` (actualiza tracking en BD) |

Los productores operan con `acks=all`, idempotencia y clave `orderId`. Los consumidores separan los `@KafkaListener` de la lógica de dominio (`RealTimeAnalyticsService` y `OrderTrackingService`) y aplican `ErrorHandlingDeserializer` + `DefaultErrorHandler` con `FixedBackOff` (3 intentos) para tolerar mensajes defectuosos sin detener las particiones.

![Kafka UI en AWS EC2 mostrando los 3 brokers activos (56/56 particiones online, 0 URP)](../evidence/kafka/cloud-01-kafka-ui-brokers.png)

![Kafka UI en AWS EC2 mostrando los 2 tópicos con 3 particiones y factor de replicación 3](../evidence/kafka/cloud-02-kafka-ui-topics.png)

![Configuración de retención, cleanup.policy y min.insync.replicas en Kafka UI](../evidence/kafka/04-kafka-ui-orders-settings.png)

![Evento real de pedido (La Belle, $210.00) inspeccionado en perfumeria.orders.events en EC2](../evidence/kafka/cloud-03-kafka-ui-orders-message.png)

![Evento real de envío (DHL, PENDING) inspeccionado en perfumeria.shipping.events en EC2](../evidence/kafka/cloud-04-kafka-ui-shipping-message.png)

![Prueba multi-partición (P0, P1, P2) con detección del evento PENDING_FALLBACK del Circuit Breaker](../evidence/kafka/05-kafka-ui-shipping-messages.png)

![Los 4 Consumer Groups en estado STABLE con 3 miembros activos cada uno en EC2](../evidence/kafka/cloud-05-kafka-ui-consumer-groups.png)

![Supervisión de offsets y Consumer Lag = 0 en perfumeria-orders-analytics-group](../evidence/kafka/cloud-06-kafka-ui-consumer-group-detail.png)

![Verificación CLI de tópicos 3x3 y flujo reactivo conjunto RabbitMQ + Kafka en EC2](../evidence/kafka/cloud-08-terminal-topics-logs.png)

## 7.2 Microservicio Administrador de Kafka (`kafka-admin-service`)

Escucha en `127.0.0.1:8088` y se expone mediante el BFF y AWS API Gateway en `/api/v1/admin/kafka/**` (scope `Admin.Read`). Sobre `AdminClient` permite listar, describir, crear (`201`), actualizar configuraciones dinámicas (`200`), eliminar (`204`) tópicos e inspeccionar *consumer groups* (`currentOffset`, `endOffset`, `lag`), rechazando prefijos reservados (`__`) con `HTTP 400`. Se complementa con scripts replicables en `infra/kafka/scripts/`.

![CRUD en kafka-admin-service (201/200/204/400) y validación JWT/CORS en AWS API Gateway](../evidence/kafka/cloud-09-terminal-admin-jwt.png)

# 8. Verificación integral de pruebas y cumplimiento de rúbricas EFT

![Ejecución exitosa de pruebas unitarias en los 9 microservicios backend y 14 pruebas + build del frontend React](../evidence/eft/eft-01-full-test-suite.png)

## 8.1 Cumplimiento de la Rúbrica del Encargo EFT (20%)

| # | Indicador de Evaluación | Pond. | Evidencia verificada |
|---|---|---:|---|
| 1 | Backend completo y sin errores | 11% | 9/9 módulos Spring Boot compilan y pasan `mvn test` (`eft-01-full-test-suite.png`) |
| 2 | Frontend completo y sin errores | 9% | React/Vite pasa 14/14 tests Vitest, compila (`vite build`) y opera en HTTPS |
| 3 | Frontend integrado con IDaaS (login) | 6% | MSAL React OAuth 2.0/OIDC + PKCE (`react-01`, `ep1-05`, `ep1-06`) |
| 4 | Backend integrado con IDaaS (valida JWT) | 6% | `SecurityConfig.java` en BFF + pruebas `401`/`403`/`200` (`BffSecurityTest`) |
| 5 | Integración backend con base de datos cloud | 6% | Entidades JPA, repositorios y config PostgreSQL Cloud (`catalog_schema`, `orders_schema`, `profile_schema`, `shipping_schema`) + perfil H2 de demo |
| 6 | Clúster RabbitMQ en la nube con Docker Compose | 8% | `infra/rabbitmq/docker-compose.yml` activo en EC2 (`02-cluster-status.png`, `04-management-overview-cloud.png`) |
| 7 | Microservicios producen y consumen colas RabbitMQ | 12% | `orders-service` y `shipping-service` (`10-async-consumers.png`) |
| 8 | Integración con DLQ registrando mensajes no entregados | 6% | `RabbitConsumerSupport` + 3 DLQ operativas (`06-queues-dlq.png`, `11-dlq-error.png`) |
| 9 | Microservicio administrador RabbitMQ (colas, exchanges, bindings) | 6% | `rabbit-admin-service` (`:8087`) detrás del BFF (`12-rabbit-admin-api.png`) |
| 10 | Docker Compose Kafka con 3 Zookeeper y 3 brokers | 15% | `infra/kafka/docker-compose.yml` activo en EC2 (`cloud-01`, `cloud-07`) |
| 11 | Microservicios producen y consumen en los tópicos Kafka | 10% | `orders-service`, `shipping-service` y `admin-service` (`cloud-03`, `cloud-04`, `cloud-08`) |
| 12 | Microservicio administrador de Kafka | 5% | `kafka-admin-service` (`:8088`) detrás del BFF (`cloud-09`) |

## 8.2 Cumplimiento de la Rúbrica de Defensa / Presentación EFT (80%)

| # | Indicador de Evaluación | Pond. | Evidencia en informe y presentación |
|---|---|---:|---|
| 1 | Instancia de API Manager en la nube | 7% | AWS API Gateway `perfumeria-api` (`ep1-03-apigw-stage-url.png`) |
| 2 | Configura API Manager hacia todos los endpoints del backend | 9% | Integraciones HTTP hacia `184.192.192.105:8080` (`aws-02`, `aws-03`) |
| 3 | Expone endpoints al frontend sin errores | 9% | React HTTPS consumiendo catálogo, checkout, stats, analytics (`react-02`, `react-03`, `aws-05`) |
| 4 | Valida JWT (rechaza inválidos, acepta válidos) | 10% | Autorizador `azure-ad`, `401` sin token/inválido, `403` sin scope, `200` válido (`aws-04`, `ep1-04`, `cloud-09`) |
| 5 | Crea tenant IDaaS con usuarios registrados | 6% | Tenant Entra ID con 3 usuarios (`eft-02-entra-users.jpg`, `ep1-01`) |
| 6 | Frontend usa OAuth 2.0 / OIDC y obtiene JWT válido | 11% | MSAL PKCE + Redirect URI SPA + sesiones ADMIN y CLIENT (`azure-01`, `react-01`, `ep1-06`) |
| 7 | Backend y frontend desplegados e integrados en la nube | 9% | AWS EC2 `t3.large`, 8 servicios `systemd`, Docker Compose, nginx HTTPS (`aws-01`, `cloud-07`) |
| 8 | Configura dos nodos de RabbitMQ | 2% | `rabbitmq1` y `rabbitmq2` saludables en EC2 (`cloud-07`) |
| 9 | Configura clúster de RabbitMQ de 2 nodos | 5% | `cluster_status` y Management UI (`02-cluster-status.png`, `04-management-overview-cloud.png`) |
| 10 | Utiliza tres colas integradas | 6% | `notifications`, `documents` y `shipping.requests` (`06-queues-dlq.png`) |
| 11 | Cada cola tiene su DLQ con redirección demostrada | 6% | 3 DLQ + redirección real en `shipping.requests.dlq` (`06`, `10`, `11`) |
| 12 | Utiliza exchanges `direct` y `topic` | 5% | `orders.topic` (`topic`), `shipping.direct` y `dead-letter.direct` (`direct`) (`05`) |
| 13 | Configura dos tópicos Kafka con 3 particiones y 3 réplicas | 9% | `perfumeria.orders.events` y `perfumeria.shipping.events` 3×3 (`cloud-02`, `cloud-08`) |
| 14 | Configura Kafka-UI con Docker Compose administrando brokers y tópicos | 6% | Kafka UI operativo en EC2 (`cloud-01` a `cloud-06`) |

# 9. Conclusiones y anexos

PerfumerIA consolida en una arquitectura cloud-native cohesiva y operativa en AWS todas las capas del curso: identidad delegada con **Microsoft Entra ID**, borde seguro con **AWS API Gateway y BFF**, microservicios **Spring Boot** desacoplados con persistencia JPA, mensajería operacional confiable con **RabbitMQ (clúster de 2 nodos + DLQ)** y streaming en tiempo real con **Apache Kafka (3 Zookeeper, 3 brokers, tópicos 3×3 y Kafka UI)**. Todas las pruebas automatizadas y pruebas en vivo en la nube se completaron satisfactoriamente.

- **Repositorio GitHub:** `https://github.com/niccastillo23/perfumeria-evaluacion`
- **Frontend HTTPS (AWS EC2):** `https://184.192.192.105.sslip.io`
- **API Gateway (AWS):** `https://zu1dfduu53.execute-api.us-east-1.amazonaws.com`
- **Infraestructura Docker Compose:** `infra/rabbitmq/docker-compose.yml` e `infra/kafka/docker-compose.yml`
