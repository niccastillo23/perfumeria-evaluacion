# PerfumerIA - Desarrollo Cloud Native I

Proyecto full stack que evoluciona a lo largo de las evaluaciones de Desarrollo
Cloud Native I. La aplicacion mantiene React como frontend y microservicios
Spring Boot con un BFF protegido mediante Microsoft Entra ID y JWT, desplegados
en la nube detras de AWS API Gateway.

El repositorio acumula tres encargos:

1. **Primer encargo (Evaluacion Parcial 1):** seguridad cloud con OAuth 2.0 /
   OpenID Connect, validacion de JWT, roles/scopes y despliegue en AWS.
2. **Segundo encargo (Evaluacion Parcial N°4):** mensajeria asincrona
   desacoplada con RabbitMQ (colas, exchanges `topic`/`direct`, DLQ y
   administracion por API REST).
3. **Tercer encargo (Evaluacion Parcial N°5 y N°6):** streaming de eventos y
   analitica en tiempo real con **Apache Kafka** (clúster de 3 nodos Zookeeper +
   3 brokers + Kafka UI, 2 tópicos 3×3, 4 *consumer groups*, panel de analítica
   streaming en React y `kafka-admin-service` protegido detrás del BFF y AWS API
   Gateway).

Documentación de la Evaluación Final Transversal (EFT — proyecto integrado completo):
- Informe Técnico EFT: [`docs/eft/INFORME_EFT.md`](docs/eft/INFORME_EFT.md) (`INFORME_EFT.pdf` e `INFORME_EFT.docx`)
- Presentación EFT: [`docs/eft/PRESENTACION_EFT.pptx`](docs/eft/PRESENTACION_EFT.pptx)

Documentación del tercer encargo (Apache Kafka):
- Informe completo: [`docs/kafka/INFORME.md`](docs/kafka/INFORME.md) (`INFORME.docx` e `INFORME.pdf`)
- Presentación: [`docs/kafka/PRESENTACION.pptx`](docs/kafka/PRESENTACION.pptx)
- Catálogo de evidencias: [`docs/kafka/EVIDENCIAS.md`](docs/kafka/EVIDENCIAS.md)
- Infraestructura y scripts Kafka: [`infra/kafka/docker-compose.yml`](infra/kafka/docker-compose.yml) y `infra/kafka/scripts/`

## Objetivo de la evaluacion

La implementacion demuestra:

- Login y logout con Microsoft Entra ID mediante MSAL React.
- Flujo OAuth 2.0/OpenID Connect Authorization Code con PKCE.
- Obtencion de un Access Token para la API protegida.
- Envio del token como `Authorization: Bearer <token>`.
- Validacion del JWT en Spring Security.
- Validacion de firma, issuer, audience, expiracion y scopes.
- Autorizacion de operaciones mediante scopes.
- Respuestas verificables `200`, `401` y `403`.
- Registro de usuarios en el tenant de Entra ID desde el BFF (Microsoft Graph).
- Despliegue cloud: AWS API Gateway + EC2 con frontend servido por nginx sobre
  HTTPS y backend Spring Boot.

## Comparacion entre los tres encargos

| Aspecto | Primer encargo (EP1) | Segundo encargo (EP2 — RabbitMQ) | Tercer encargo (EP3 — Apache Kafka) |
|---|---|---|---|
| Foco | Autenticacion y autorizacion cloud | Mensajeria asincrona desacoplada | Streaming de eventos y analitica en tiempo real |
| Frontend | React + MSAL: login/logout con Entra ID | Suma checkout que publica eventos en segundo plano | Suma **Analitica en Tiempo Real (Kafka Streaming)** en Panel Admin |
| Seguridad | OAuth 2.0/OIDC con PKCE y validacion JWT en BFF | API Gateway valida JWT para `/api/v1/admin/rabbitmq/**` | API Gateway y BFF protegen `/api/v1/admin/kafka/**` y `/api/v1/admin/analytics` (`Admin.Read`) |
| Backend | BFF + microservicios (catalogo, pedidos, perfil, admin, envios) | Suma productores/consumidores RabbitMQ y `rabbit-admin-service` (`:8087`) | Suma productores/consumidores Kafka, analitica reactiva en `admin-service` y `kafka-admin-service` (`:8088`) |
| Mensajeria / Streaming | No existia | RabbitMQ: exchanges `topic`/`direct`, 3 colas + 3 DLQ, ACK manual | **Se conserva RabbitMQ intacto** + Kafka: 2 topicos 3x3 (`orders.events` y `shipping.events`) y 4 *consumer groups* |
| Administracion | No existia | API REST de colas, exchanges y bindings (`Admin.Read`) | API REST sobre `AdminClient` (CRUD topicos, configs dinamicas, offsets y lag) + Kafka UI + scripts CLI |
| Infraestructura | AWS API Gateway + EC2 + nginx + TLS | Clúster RabbitMQ de 2 nodos en Docker Compose | EC2 `t3.large` + Clúster Kafka (3 Zookeeper + 3 brokers + Kafka UI) + RabbitMQ en Docker Compose |
| Resultado verificable | Respuestas `200`, `401` y `403` | Checkout E2E con orden `PAID` y tareas asincronas | Checkout E2E disparando RabbitMQ + Kafka, tracking automatico y analitica en vivo con `lag = 0` |

### Avances del tercer encargo (Apache Kafka)

- Se incorporó **Apache Kafka** en `infra/kafka/docker-compose.yml` con **3 nodos Zookeeper** en quórum, **3 brokers Kafka** (`replication-factor=3`, `min.insync.replicas=2`), inicialización automática de tópicos y **Kafka UI** (`:8090`), sin alterar las integraciones previas de RabbitMQ.
- Se crearon **2 tópicos con 3 particiones y 3 réplicas**:
  - `perfumeria.orders.events` (`retention.ms=604800000` / 7 días, `cleanup.policy=delete`): producido por `microservice-2` en el checkout y consumido en paralelo por `perfumeria-orders-analytics-group` y `perfumeria-orders-audit-group`.
  - `perfumeria.shipping.events` (`retention.ms=2592000000` / 30 días, `cleanup.policy=compact,delete`): producido por `shipping-service` (envíos normales y *fallback* del Circuit Breaker) y consumido por `perfumeria-shipping-analytics-group` y `perfumeria-order-tracking-group` (que actualiza el estado logístico y tracking de la orden en tiempo real).
- Se agregó `kafka-admin-service` (`:8088`), expuesto tras el BFF en `/api/v1/admin/kafka/**` (`Admin.Read`), con CRUD de tópicos, actualización de configuraciones dinámicas e inspección de `offsets` y `lag` por partición.
- Se incorporó el panel **Analítica en Tiempo Real (Apache Kafka Streaming)** en el Panel Admin de React (`https://184.192.192.105.sslip.io`).

### Avances del segundo encargo (RabbitMQ)

- Se incorporo RabbitMQ como broker de mensajeria asincrona para notificaciones,
  documentos de compra y solicitudes de envio.
- Los nombres de colas, exchanges, routing keys y reintentos quedaron
  centralizados en `application.yml`, y los beans `Queue`, `Exchange` y
  `Binding` se declaran por caso de uso en clases `@Configuration`.
- Los consumidores usan `@RabbitListener` agrupados por dominio, con ACK manual,
  reintentos para errores recuperables y derivacion a DLQ.
- Se agrego `rabbit-admin-service`, que encapsula la administracion de RabbitMQ
  en un servicio dedicado y expone endpoints REST validados.
- La topologia se desplego en un cluster de dos nodos levantado con Docker
  Compose en EC2, sin exponer RabbitMQ a Internet.

La logica del primer encargo (login, seguridad y catalogo) no se modifico: la
mensajeria se agrego de forma desacoplada detras del checkout.

## Arquitectura

```text
Navegador / React + MSAL  (https://184.192.192.105.sslip.io)
    |
    | HTTPS  (nginx + TLS Let's Encrypt en EC2)
    | Authorization: Bearer JWT
    v
AWS API Gateway  (authorizer JWT azure-ad + CORS)
    |                              \
    | rutas protegidas              \  POST /api/v1/auth/register (publica)
    v                                v
BFF Spring Boot :8080  <-- Microsoft Graph (alta de usuarios)
    |
    | Spring Security / OAuth2 Resource Server
    v
Catalogo :8081 | Pedidos :8082 | Perfil :8084 | Admin :8085 | Envios :8086
                 |  ^                           ^               |
     AMQP (EP2)  |  | Kafka tracking            | Kafka 3 grupos| Kafka (EP3)
                 v  |                           |               v
  RabbitMQ (2 nodos, Docker)        Apache Kafka (3 ZK + 3 Brokers + Kafka UI :8090)
  (Notif · Doc · Envío + DLQ)       (perfumeria.orders.events · perfumeria.shipping.events)
                                     ^
  rabbit-admin :8087 (loopback)      |  kafka-admin :8088 (loopback)
```

El frontend no llama directamente a los microservicios. Las solicitudes pasan
por el API Gateway y luego por el BFF, que valida el token y delega la operacion
al servicio interno correspondiente.

## Componentes

| Componente | Puerto | Responsabilidad |
|---|---:|---|
| Frontend React/Vite | 5173 | Interfaz, MSAL, checkout y panel de analítica en tiempo real |
| BFF Spring Boot | 8080 | Seguridad JWT, CORS y orquestación (proxies RabbitMQ/Kafka/Analytics) |
| Catalogo | 8081 | Productos y perfumes |
| Pedidos | 8082 | Ordenes, pagos, productor RabbitMQ + Kafka y consumidor de tracking |
| Auth legacy | 8083 | Servicio anterior, no usado para el login evaluado |
| Perfil | 8084 | Perfiles de usuario |
| Administracion | 8085 | Estadísticas, usuarios y 3 *consumer groups* de analítica/auditoría Kafka |
| Envios | 8086 | Envíos, Circuit Breaker (Resilience4j), consumidor RabbitMQ y productor Kafka |
| Administrador RabbitMQ | 8087 | Gestión interna de colas, exchanges y bindings (`127.0.0.1`) |
| Administrador Kafka | 8088 | Gestión interna de tópicos, configs dinámicas y lag (`127.0.0.1`) |
| Kafka UI | 8090 | Monitoreo visual de brokers, tópicos, mensajes y *consumer groups* (`127.0.0.1`) |

Microsoft Entra ID administra la identidad de los usuarios del flujo evaluado.
El `auth-service` existente se conserva como componente legacy, pero no debe
utilizarse como segundo sistema de autenticacion.

## Tecnologias

### Frontend

- React 18.
- Vite 5.
- `@azure/msal-browser`.
- `@azure/msal-react`.
- Vitest y Testing Library.

### Backend

- Java 17.
- Spring Boot 3.2.5.
- Spring Security.
- OAuth2 Resource Server.
- Spring Data JPA.
- Maven.
- PostgreSQL cloud.
- Resilience4j en `shipping-service`.

## Configuracion de Microsoft Entra ID

Se requieren dos registros de aplicacion:

1. **PerfumerIA API**
   - Application ID URI.
   - Scope `Catalog.Read`.
   - Scope `Orders.Create`.
   - Scope `Admin.Read`.
   - Permiso de aplicacion `User.ReadWrite.All` de Microsoft Graph (para el
     registro de usuarios desde el BFF).
2. **PerfumerIA Frontend**
   - Plataforma SPA.
   - Redirect URI: `http://localhost:5173/` y el origen del frontend desplegado.
   - Permisos delegados para los scopes de la API.

### Roles de aplicacion

En **PerfumerIA API** se definen App Roles asignables a usuarios y grupos:

- `ADMIN`: acceso al panel de administracion.
- `CLIENT`: usuario final con acceso al catalogo y sus pedidos.
- `EXECUTIVE`: rol ejecutivo.

El rol viaja en el claim `roles` del token y el frontend lo usa para el control
de acceso basado en roles (RBAC).

### Registro de usuarios

En un tenant workforce los usuarios no se auto-registran. El alta se realiza
desde el BFF contra Microsoft Graph con un client secret que **solo existe en
el servidor** (nunca en React):

```text
Frontend "Crear cuenta"
    -> API Gateway (ruta publica POST /api/v1/auth/register)
    -> BFF -> Microsoft Graph -> usuario creado en el tenant
    -> el usuario inicia sesion con MSAL (rol CLIENT por defecto)
```

No se debe crear ni usar un client secret en React. Los siguientes valores son
identificadores publicos, no secretos:

- Tenant ID.
- API client ID.
- SPA client ID.
- Application ID URI.

## Configuracion del frontend

Desde `frontend/web-app`:

```bash
npm install
cp .env.example .env
```

Completa `.env` con los valores reales de Entra ID:

```text
VITE_AZURE_CLIENT_ID=<spa-client-id>
VITE_AZURE_TENANT_ID=<tenant-id>
VITE_API_BASE_URL=http://localhost:8080
VITE_API_SCOPE=api://<api-client-id>/Catalog.Read
VITE_ORDERS_API_SCOPE=api://<api-client-id>/Orders.Create
VITE_ADMIN_API_SCOPE=api://<api-client-id>/Admin.Read
```

El archivo `.env` esta excluido por `.gitignore` y nunca debe publicarse.

Inicia el frontend con:

```bash
npm run dev
```

La aplicacion queda disponible en `http://localhost:5173/`.

## Configuracion del BFF

Desde `backend/bff` se puede ejecutar el modo local de scaffolding mientras no
existan los datos reales de Entra ID:

```bash
export SECURITY_ENABLED=false
mvn spring-boot:run
```

Este modo permite levantar el BFF localmente, pero **no cumple la validacion
final de la evaluacion**. Para activar la seguridad real se deben configurar:

```bash
export SECURITY_ENABLED=true
export AZURE_ISSUER_URI=https://login.microsoftonline.com/<tenant-id>/v2.0
export AZURE_API_AUDIENCE=api://<api-client-id>
export CORS_ALLOWED_ORIGIN=http://localhost:5173
export AZURE_TENANT_ID=<tenant-id>
export AZURE_CLIENT_ID=<api-client-id>
export AZURE_CLIENT_SECRET=<client-secret-de-solo-servidor>
mvn spring-boot:run
```

`AZURE_TENANT_ID`, `AZURE_CLIENT_ID` y `AZURE_CLIENT_SECRET` habilitan el
registro de usuarios contra Microsoft Graph y nunca se versionan.

Las URLs de microservicios se pueden sobrescribir con:

```text
CATALOG_SERVICE_URL
ORDERS_SERVICE_URL
PROFILE_SERVICE_URL
ADMIN_SERVICE_URL
```

## Rutas del BFF

- `GET /api/v1/health`: publico para health checks.
- `POST /api/v1/auth/register`: publica, alta de usuarios en Entra ID via Graph.
- `GET /api/v1/shop/catalog`: requiere `Catalog.Read`.
- `POST /api/v1/shop/checkout`: requiere `Orders.Create`.
- `GET /api/v1/profile/{username}`: requiere autenticacion.
- `GET /api/v1/admin/stats`: requiere `Admin.Read`.
- `GET /api/v1/admin/users`: requiere `Admin.Read`.
- `GET /api/v1/admin/analytics`: analítica en tiempo real (Kafka streaming); requiere `Admin.Read`.
- `/api/v1/admin/rabbitmq/**`: gestión de topología RabbitMQ; requiere `Admin.Read`.
- `/api/v1/admin/kafka/**`: gestión de tópicos, configuraciones y *consumer groups* de Kafka; requiere `Admin.Read`.

## Streaming y analítica con Apache Kafka (Tercer encargo)

Apache Kafka complementa a RabbitMQ sin alterar sus colas ni DLQ: RabbitMQ atiende tareas operacionales 1-a-1 (notificaciones, documentos, envíos), mientras que Kafka provee streaming tolerante a fallos para analítica en tiempo real, auditoría independiente y sincronización de tracking.

| Tópico | Part. / Rép. | Retención y limpieza | Productor | Consumer Groups |
|---|---:|---|---|---|
| `perfumeria.orders.events` | 3 / 3 | `7d` (`604800000 ms`), `delete` | `microservice-2` | `perfumeria-orders-analytics-group`, `perfumeria-orders-audit-group` |
| `perfumeria.shipping.events` | 3 / 3 | `30d` (`2592000000 ms`), `compact,delete` | `shipping-service` | `perfumeria-shipping-analytics-group`, `perfumeria-order-tracking-group` |

### Levantar el clúster Kafka (3 Zookeeper + 3 Brokers + Kafka UI)

```bash
cd infra/kafka
cp .env.example .env
docker compose up -d
docker compose ps
./scripts/inspect-topics.sh
./scripts/inspect-consumer-groups.sh
```

Kafka UI queda disponible en `http://127.0.0.1:8090` (enlazado a loopback). El microservicio `kafka-admin-service` escucha en `127.0.0.1:8088` y se expone vía BFF y AWS API Gateway en `/api/v1/admin/kafka/**` protegido por `Admin.Read`.

Informe completo: [`docs/kafka/INFORME.md`](docs/kafka/INFORME.md) (`INFORME.docx` e `INFORME.pdf`).
Catálogo de capturas: [`docs/kafka/EVIDENCIAS.md`](docs/kafka/EVIDENCIAS.md).

## Mensajería asíncrona con RabbitMQ

El checkout guarda la orden y publica eventos. Las notificaciones, los documentos
de compra y las solicitudes de envío se procesan de forma asíncrona. React
continúa llamando al BFF con OAuth/MSAL; los microservicios se conectan al broker
por AMQP.

| Exchange | Tipo | Routing key / patrón | Cola | DLQ |
|---|---|---|---|---|
| `perfumeria.orders.topic` | topic | `orders.*` | `perfumeria.orders.notifications` | `perfumeria.orders.notifications.dlq` |
| `perfumeria.orders.topic` | topic | `orders.paid` | `perfumeria.orders.documents` | `perfumeria.orders.documents.dlq` |
| `perfumeria.shipping.direct` | direct | `shipping.requested` | `perfumeria.shipping.requests` | `perfumeria.shipping.requests.dlq` |

Los rechazos definitivos se enrutan mediante el exchange
`perfumeria.dead-letter.direct`. Los consumidores confirman con ACK manual,
reintentan errores recuperables hasta el máximo configurado y registran los
mensajes enviados a DLQ.

### Clúster local de dos nodos

Con Docker Desktop iniciado:

```bash
cd infra/rabbitmq
cp .env.example .env
docker compose up -d
docker compose ps
docker compose exec rabbitmq1 rabbitmq-diagnostics cluster_status
```

Para iniciar los servicios Java desde otro terminal con los mismos valores,
exporta el archivo de entorno desde la raíz del repositorio:

```bash
set -a
source infra/rabbitmq/.env
set +a
```

Management UI: `http://localhost:15672` (nodo 1) y
`http://localhost:15673` (nodo 2). AMQP y Management quedan enlazados a
localhost. Para AWS, reemplazar credenciales y cookie Erlang por valores
propios; no publicar `.env` ni exponer los puertos RabbitMQ a Internet.

Para ejecutar pedidos y envíos con H2 en desarrollo local:

```bash
cd backend/microservice-2
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

```bash
cd backend/shipping-service
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

El administrador RabbitMQ escucha internamente en `8087`; sus operaciones se
publican a través del BFF protegidas por `Admin.Read`. En AWS API Gateway se deben
agregar las rutas protegidas `/api/v1/admin/rabbitmq/**` y mantener el puerto
`8087` fuera del acceso público.

Guía paso a paso: [`docs/rabbitmq/IMPLEMENTACION.md`](docs/rabbitmq/IMPLEMENTACION.md).
Lista de capturas: [`docs/rabbitmq/EVIDENCIAS.md`](docs/rabbitmq/EVIDENCIAS.md).
Guion de exposición: [`docs/rabbitmq/PRESENTACION.md`](docs/rabbitmq/PRESENTACION.md).

## Despliegue cloud

La arquitectura cloud se compone de:

- **AWS API Gateway** con un authorizer JWT (valida issuer y audience) y CORS
  habilitado. Expone las rutas del BFF, incluida la ruta publica de registro.
- **Instancia EC2 (`t3.large`, `184.192.192.105`)** que ejecuta:
  - el **BFF** en `:8080`;
  - los microservicios de catálogo (`:8081`), pedidos (`:8082`), perfil (`:8084`), administración/analítica (`:8085`) y envíos (`:8086`);
  - `rabbit-admin-service` (`127.0.0.1:8087`) y `kafka-admin-service` (`127.0.0.1:8088`);
  - el clúster **RabbitMQ** (2 nodos) y el clúster **Apache Kafka** (3 Zookeeper + 3 brokers + Kafka UI en `127.0.0.1:8090`) iniciados mediante Docker Compose;
- **nginx** como servidor del build de React (`dist/`) sobre HTTPS.
- **Certificado TLS** emitido por Let's Encrypt, con redireccion HTTP -> HTTPS.

El API Gateway mantiene el autorizador JWT para las rutas del BFF, incluidas las
operaciones de administración RabbitMQ con `Admin.Read`. Los puertos RabbitMQ y
`8087` se mantienen fuera del acceso público. Añade `DELETE` a los métodos CORS
permitidos en API Gateway para las operaciones administrativas.

Variables usadas por el frontend en el build de produccion:

```text
VITE_AZURE_CLIENT_ID=<spa-client-id>
VITE_AZURE_TENANT_ID=<tenant-id>
VITE_API_BASE_URL=https://<api-gateway-id>.execute-api.<region>.amazonaws.com
VITE_API_SCOPE=api://<api-client-id>/Catalog.Read
VITE_ORDERS_API_SCOPE=api://<api-client-id>/Orders.Create
VITE_ADMIN_API_SCOPE=api://<api-client-id>/Admin.Read
```

## Evidencia de seguridad

Con Entra ID y el API Gateway configurados se obtuvieron las respuestas
verificables a traves del API Gateway:

| Caso | Resultado |
|---|---:|
| Catalogo sin Bearer Token | `401` |
| Catalogo con token y `Catalog.Read` | `200` |
| Panel Admin con token sin `Admin.Read` | `403` |
| Preflight `OPTIONS` (CORS) | `204` |
| Registro de usuario (`POST /api/v1/auth/register`) | `201` |

## Pruebas

Frontend:

```bash
cd frontend/web-app
npm test -- --run
npm run build
```

BFF:

```bash
cd backend/bff
mvn test
```

Pedidos, envíos, analítica y administradores RabbitMQ/Kafka:

```bash
cd backend/microservice-2 && mvn test
cd ../shipping-service && mvn test
cd ../admin-service && mvn test
cd ../rabbit-admin-service && mvn test
cd ../kafka-admin-service && mvn test
```

Con Entra ID configurado, se deben comprobar estos casos:

| Caso | Resultado esperado |
|---|---:|
| Solicitud sin Bearer Token | 401 |
| Token valido con scope requerido | 200 |
| Token valido sin scope requerido | 403 |
| Token con audience incorrecta | 401 |
| Token expirado | 401 |

## Estructura

```text
PerfumerIA/
├── frontend/
│   └── web-app/
│       └── src/auth/          # Configuracion MSAL y cliente Bearer
├── backend/
│   ├── bff/                   # Resource Server y rutas protegidas (RabbitMQ/Kafka/Analytics)
│   ├── microservice-1/        # Catalogo
│   ├── microservice-2/        # Pedidos (productor RabbitMQ + Kafka, consumidor tracking)
│   ├── auth-service/          # Componente legacy
│   ├── profile-service/       # Perfiles
│   ├── admin-service/         # Administracion y analitica en tiempo real (Kafka)
│   ├── shipping-service/      # Envios (Circuit Breaker, consumidor RabbitMQ, productor Kafka)
│   ├── rabbit-admin-service/  # Administracion REST de RabbitMQ
│   └── kafka-admin-service/   # Administracion REST de Apache Kafka (AdminClient)
├── infra/
│   ├── rabbitmq/              # Clúster RabbitMQ (2 nodos)
│   └── kafka/                 # Clúster Kafka (3 ZK + 3 brokers + Kafka UI + scripts CLI)
└── docs/
    ├── rabbitmq/              # Informe y presentación EP2
    ├── kafka/                 # Informe y evidencias EP3
    └── evidence/              # Capturas reales (rabbitmq/ y kafka/)
```

## Seguridad

- No se almacenan contrasenas, tokens ni client secrets en el repositorio.
- No se deben publicar archivos `.env`.
- Los valores de infraestructura se configuran mediante variables de entorno.
- `SECURITY_ENABLED=false` solo sirve para trabajo local inicial.
- La demostracion evaluada debe ejecutarse con `SECURITY_ENABLED=true` y un
  issuer, audience y scopes reales de Microsoft Entra ID.
