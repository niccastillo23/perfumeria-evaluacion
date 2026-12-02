// Generador de presentación editable EFT — PerfumerIA (DSY1107)
// Uso: NODE_PATH=.../node_modules node docs/eft/generate-eft-presentation.cjs
const fs = require('fs');
const path = require('path');
const PptxGenJS = require('pptxgenjs');

const pptx = new PptxGenJS();
pptx.layout = 'LAYOUT_WIDE';
pptx.author = 'PerfumerIA — Nicolás Castillo, Benjamín Quiroz, Jackson Wong, Benjamín Catalán';
pptx.subject = 'Evaluación Final Transversal (EFT) — Solución Empresarial Distribuida Cloud Native';
pptx.title = 'PerfumerIA — Evaluación Final Transversal (DSY1107)';
pptx.company = 'DSY1107 Desarrollo Cloud Native I · Duoc UC';
pptx.lang = 'es-CL';
pptx.theme = { headFontFace: 'Aptos Display', bodyFontFace: 'Aptos', lang: 'es-CL' };
pptx.defineSlideMaster({ title: 'MASTER', background: { color: 'F8F5EF' }, objects: [] });

const C = {
  ink: '191815',
  dark: '1B1D24',
  dark2: '252934',
  cream: 'F8F5EF',
  white: 'FFFFFF',
  gold: 'B6935B',
  goldLight: 'EFE6D5',
  line: 'E2DCD0',
  muted: '6F6A61',
  green: '3E6B4C',
  greenLight: 'E4F0E7',
  red: '9D4A42',
  redLight: 'F5E6E4',
  blue: '1E5A8A',
  blueLight: 'E5EFF7',
  amber: '9A5B13',
  amberLight: 'FBF0DF',
};

const root = path.resolve(__dirname, '../..');
const evEft = (f) => path.join(root, 'docs/evidence/eft', f);
const evRab = (f) => path.join(root, 'docs/evidence/rabbitmq', f);
const evKaf = (f) => path.join(root, 'docs/evidence/kafka', f);
const out = path.join(__dirname, 'PRESENTACION_EFT.pptx');

const slidesMeta = [
  { speaker: 'Nicolás Castillo', time: '0:00 – 0:20' },
  { speaker: 'Nicolás Castillo', time: '0:20 – 0:55' },
  { speaker: 'Nicolás Castillo', time: '0:55 – 1:35' },
  { speaker: 'Nicolás Castillo', time: '1:35 – 2:15' },
  { speaker: 'Benjamín Quiroz', time: '2:15 – 3:00' },
  { speaker: 'Benjamín Quiroz', time: '3:00 – 3:45' },
  { speaker: 'Benjamín Quiroz', time: '3:45 – 4:30' },
  { speaker: 'Jackson Wong', time: '4:30 – 5:15' },
  { speaker: 'Jackson Wong', time: '5:15 – 6:00' },
  { speaker: 'Jackson Wong', time: '6:00 – 6:45' },
  { speaker: 'Benjamín Catalán', time: '6:45 – 7:20' },
  { speaker: 'Benjamín Catalán', time: '7:20 – 7:55' },
  { speaker: 'Benjamín Catalán', time: '7:55 – 8:30' },
  { speaker: 'Benjamín Catalán', time: '8:30 – 9:00' },
];

function rect(slide, x, y, w, h, fill, options = {}) {
  slide.addShape(options.round ? pptx.ShapeType.roundRect : pptx.ShapeType.rect, {
    x, y, w, h,
    rectRadius: options.radius || 0.08,
    fill: { color: fill, transparency: options.transparency || 0 },
    line: options.line ? { color: options.line, width: options.lineWidth || 0.9 } : { color: fill, transparency: 100 },
  });
}

function line(slide, x1, y1, x2, y2, color = C.line, width = 1.0) {
  slide.addShape(pptx.ShapeType.line, { x: x1, y: y1, w: x2 - x1, h: y2 - y1, line: { color, width } });
}

function text(slide, value, x, y, w, h, options = {}) {
  slide.addText(value, {
    x, y, w, h,
    fontFace: options.fontFace || 'Aptos',
    fontSize: options.fontSize || 13,
    color: options.color || C.ink,
    bold: options.bold || false,
    italic: options.italic || false,
    charSpacing: options.charSpacing || 0,
    margin: options.margin === undefined ? 0 : options.margin,
    fit: 'shrink',
    valign: options.valign || 'mid',
    align: options.align || 'left',
    isTextBox: true,
  });
}

function imgSize(file) {
  const buf = fs.readFileSync(file);
  if (buf.toString('ascii', 1, 4) === 'PNG') {
    return { w: buf.readUInt32BE(16), h: buf.readUInt32BE(20) };
  }
  let i = 2;
  while (i < buf.length) {
    const marker = buf.readUInt16BE(i);
    const len = buf.readUInt16BE(i + 2);
    if (marker >= 0xFFC0 && marker <= 0xFFC3) {
      return { h: buf.readUInt16BE(i + 5), w: buf.readUInt16BE(i + 7) };
    }
    i += 2 + len;
  }
  return { w: 16, h: 9 };
}

function frameImage(slide, file, x, y, w, h, options = {}) {
  rect(slide, x, y, w, h, options.fill || C.white, { round: true, line: options.line || C.line, lineWidth: 0.9 });
  const pad = options.pad || 0.07;
  const { w: iw, h: ih } = imgSize(file);
  const scale = Math.min((w - pad * 2) / iw, (h - pad * 2) / ih);
  const dw = iw * scale;
  const dh = ih * scale;
  slide.addImage({ path: file, x: x + (w - dw) / 2, y: y + (h - dh) / 2, w: dw, h: dh });
}

function pill(slide, label, x, y, w, options = {}) {
  const h = options.h || 0.28;
  rect(slide, x, y, w, h, options.fill || C.goldLight, { round: true });
  text(slide, label, x + 0.08, y, w - 0.16, h, {
    fontSize: options.fontSize || 8.5,
    bold: true,
    color: options.color || C.ink,
    charSpacing: 0.4,
    align: 'center',
  });
}

function card(slide, x, y, w, h, title, body, accent = C.blue, fill = C.white) {
  rect(slide, x, y, w, h, fill, { round: true, line: C.line, lineWidth: 0.9 });
  rect(slide, x, y, 0.08, h, accent);
  text(slide, title, x + 0.2, y + 0.1, w - 0.3, 0.28, {
    fontFace: 'Aptos Display', fontSize: 12.5, bold: true, color: accent, valign: 'top',
  });
  text(slide, body, x + 0.2, y + 0.4, w - 0.3, h - 0.48, {
    fontSize: 10.6, color: C.ink, valign: 'top',
  });
}

function addChrome(slide, num, section, dark = false) {
  const info = slidesMeta[num - 1];
  const fg = dark ? 'D7D2C8' : C.muted;
  const rule = dark ? '3E4455' : C.line;
  text(slide, 'PERFUMERIA  ·  EVALUACIÓN FINAL TRANSVERSAL (EFT)', 0.65, 0.24, 5.8, 0.2, {
    fontSize: 8.5, bold: true, color: fg, charSpacing: 1.1,
  });
  pill(slide, `${info.speaker.toUpperCase()}  ·  ${info.time}`, 9.35, 0.19, 3.33, {
    h: 0.28, fill: dark ? '2D3342' : C.goldLight, color: dark ? 'F3E5C8' : C.ink,
  });
  line(slide, 0.65, 7.02, 12.68, 7.02, rule, 0.7);
  text(slide, `DSY1107 DESARROLLO CLOUD NATIVE I  |  ${section.toUpperCase()}`, 0.65, 7.11, 8.8, 0.2, {
    fontSize: 8, color: fg, charSpacing: 0.6,
  });
  text(slide, `${String(num).padStart(2, '0')} / 14`, 11.7, 7.11, 0.98, 0.2, {
    fontSize: 8.5, bold: true, color: fg, align: 'right',
  });
}

function addTitle(slide, heading, subtitle, dark = false) {
  text(slide, heading, 0.65, 0.56, 12.0, 0.48, {
    fontFace: 'Aptos Display', fontSize: 23, bold: true, color: dark ? C.white : C.ink,
  });
  if (subtitle) {
    text(slide, subtitle, 0.65, 1.04, 12.0, 0.28, {
      fontSize: 11.8, color: dark ? 'C9D1DF' : C.muted,
    });
  }
}

// ============================================================================
// SLIDE 1: PORTADA EFT (Nicolás · 0:00 – 0:20)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  s.background = { color: C.dark };
  addChrome(s, 1, 'Portada', true);

  rect(s, 0.65, 1.12, 1.1, 0.07, C.gold);
  text(s, 'EXAMEN FINAL TRANSVERSAL · DSY1107', 0.65, 1.34, 8.0, 0.28, {
    fontSize: 11, bold: true, color: C.gold, charSpacing: 2.0,
  });
  text(s, 'PerfumerIA\nPlataforma Empresarial Distribuida\nCloud Native en AWS', 0.65, 1.72, 8.4, 2.2, {
    fontFace: 'Aptos Display', fontSize: 35, bold: true, color: C.white, valign: 'top',
  });
  text(s, 'Arquitectura de microservicios integrando Microsoft Entra ID (IDaaS), AWS API Gateway (JWT),\nclúster RabbitMQ (2 nodos + 3 DLQ) y Apache Kafka (3 ZK + 3 brokers + Kafka UI).', 0.65, 4.05, 8.4, 0.85, {
    fontSize: 13.5, color: 'D1D5DB', valign: 'top',
  });

  const pillars = [
    ['IDaaS + API Manager', 'Microsoft Entra ID (OIDC/PKCE) +\nAWS API Gateway con autorizador JWT'],
    ['Despliegue AWS EC2', 't3.large · 8 microservicios systemd +\nFrontend React HTTPS (Let’s Encrypt)'],
    ['Clúster RabbitMQ', '2 nodos Docker Compose · Exchanges\ndirect/topic · 3 colas + 3 DLQ + Admin'],
    ['Arquitectura Kafka', '3 Zookeeper + 3 Brokers + Kafka UI ·\n2 tópicos 3×3 · 4 Consumer Groups'],
  ];
  pillars.forEach(([t, d], idx) => {
    const y = 1.18 + idx * 1.32;
    rect(s, 9.25, y, 3.43, 1.12, C.dark2, { round: true, line: '3A4152', lineWidth: 1 });
    rect(s, 9.25, y, 0.08, 1.12, C.gold);
    text(s, t, 9.48, y + 0.14, 3.05, 0.3, { fontFace: 'Aptos Display', fontSize: 14.5, bold: true, color: 'F4E4C1' });
    text(s, d, 9.48, y + 0.46, 3.05, 0.56, { fontSize: 10.2, color: 'CBD5E1', valign: 'top' });
  });

  rect(s, 0.65, 5.28, 8.25, 1.32, C.dark2, { round: true, line: '3A4152' });
  text(s, 'EQUIPO DE TRABAJO (DEFENSA 9:00 MIN)', 0.9, 5.42, 7.6, 0.24, {
    fontSize: 9.5, bold: true, color: C.gold, charSpacing: 1.2,
  });
  text(s, '1. Nicolás Castillo (0:00–2:15)   ·   2. Benjamín Quiroz (2:15–4:30)\n3. Jackson Wong (4:30–6:45)       ·   4. Benjamín Catalán (6:45–9:00)', 0.9, 5.74, 7.75, 0.7, {
    fontSize: 12.2, color: C.white, valign: 'top',
  });
}

// ============================================================================
// SLIDE 2: ARQUITECTURA INTEGRAL + PRUEBAS (Nicolás · 0:20 – 0:55)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 2, 'Arquitectura empresarial');
  addTitle(s, 'Arquitectura Integral de Microservicios y Validación de Código', 'Solución completa sin errores: 9/9 módulos Spring Boot y 14/14 pruebas React aprobadas.');

  frameImage(s, evKaf('cloud-00-architecture-diagram.png'), 0.65, 1.46, 7.35, 5.3);
  frameImage(s, evEft('eft-01-full-test-suite.png'), 8.18, 1.46, 4.5, 2.75);

  card(s, 8.18, 4.38, 4.5, 1.12, 'Persistencia JPA + PostgreSQL Cloud',
    'Entidades y repositorios configurados para PostgreSQL Cloud (4 esquemas aislados) con perfil H2 para pruebas y demo.', C.blue);
  card(s, 8.18, 5.64, 4.5, 1.12, 'Coexistencia RabbitMQ + Kafka',
    'RabbitMQ resuelve tareas 1-a-1 con DLQ; Kafka aporta streaming inmutable, auditoría y analítica en vivo.', C.green);
}

// ============================================================================
// SLIDE 3: TENANT IDAAS Y USUARIOS (Nicolás · 0:55 – 1:35)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 3, 'IDaaS — Microsoft Entra ID');
  addTitle(s, 'Tenant en Microsoft Entra ID: Usuarios y Aplicaciones Registradas', 'Gestión centralizada de identidades en la nube, permisos Microsoft Graph y SPA PKCE.');

  frameImage(s, evEft('eft-02-entra-users.jpg'), 0.65, 1.46, 6.25, 4.08);
  frameImage(s, evEft('ep1-01-entra-apps.png'), 7.08, 1.46, 5.6, 2.0);
  frameImage(s, evKaf('azure-01-entra-redirect-uri.jpg'), 7.08, 3.58, 5.6, 1.96);

  card(s, 0.65, 5.7, 3.88, 1.1, 'Usuarios almacenados en el Tenant',
    '3 usuarios activos en Entra ID (incluyendo alta desde la web contra Microsoft Graph).', C.blue);
  card(s, 4.72, 5.7, 3.88, 1.1, 'Separación API vs Frontend',
    'PerfumerIA API (scopes + App Roles) y PerfumerIA Frontend (SPA pública sin secretos).', C.green);
  card(s, 8.79, 5.7, 3.89, 1.1, 'Redirect URI SPA en Producción',
    'https://184.192.192.105.sslip.io habilitado para OAuth 2.0 / OpenID Connect + PKCE.', C.gold);
}

// ============================================================================
// SLIDE 4: FLUJO OAUTH 2.0 / OIDC EN FRONTEND (Nicolás · 1:35 – 2:15)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 4, 'OAuth 2.0 / OpenID Connect');
  addTitle(s, 'Flujo OAuth 2.0 / OIDC en React y Control de Acceso por Roles', 'MSAL obtiene Access Tokens JWT por operación y el frontend adapta vistas según rol.');

  frameImage(s, evKaf('react-01-login-https.png'), 0.65, 1.46, 3.9, 4.08);
  frameImage(s, evKaf('react-02-catalog-admin.png'), 4.72, 1.46, 3.9, 4.08);
  frameImage(s, evEft('ep1-06-client-role-session.png'), 8.79, 1.46, 3.89, 4.08);

  card(s, 0.65, 5.7, 3.9, 1.1, '1. Login OIDC + PKCE',
    'Inicio de sesión delegado a Entra ID y registro de cuentas desde React vía BFF → Graph.', C.blue);
  card(s, 4.72, 5.7, 3.9, 1.1, '2. Sesión ADMIN (JWT válido)',
    'Consume /api/v1/shop/catalog con Bearer JWT (Catalog.Read) y habilita Panel Admin.', C.green);
  card(s, 8.79, 5.7, 3.89, 1.1, '3. Sesión CLIENT (RBAC)',
    'Usuario registrado accede al catálogo sin privilegios administrativos (rol en claim roles).', C.amber);
}

// ============================================================================
// SLIDE 5: AWS API GATEWAY INSTANCIA Y RUTAS (Benjamín Quiroz · 2:15 – 3:00)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 5, 'API Manager — AWS API Gateway');
  addTitle(s, 'Instancia AWS API Gateway y Exposición de Endpoints del Backend', 'perfumeria-api (zu1dfduu53) expone todas las rutas del BFF al frontend con CORS completo.');

  frameImage(s, evEft('ep1-03-apigw-stage-url.png'), 0.65, 1.46, 3.7, 4.15);
  frameImage(s, evKaf('aws-02-apigw-routes-created.png'), 4.52, 1.46, 4.0, 4.15);
  frameImage(s, evKaf('aws-03-apigw-kafka-integration.png'), 8.68, 1.46, 4.0, 4.15);

  rect(s, 0.65, 5.76, 12.03, 1.04, C.white, { round: true, line: C.line });
  text(s, 'Endpoints integrados hacia BFF (http://184.192.192.105:8080):', 0.85, 5.86, 6.2, 0.26, { fontSize: 11, bold: true, color: C.blue });
  text(s, 'Públicas: GET /api/v1/health · POST /api/v1/auth/register   |   Protegidas (JWT azure-ad): GET /shop/catalog · POST /shop/checkout · GET /profile/{username} · GET /admin/stats · GET /admin/users · GET /admin/analytics · ANY /admin/rabbitmq/{proxy+} · ANY /admin/kafka/{proxy+}', 0.85, 6.16, 11.6, 0.56, {
    fontSize: 10.2, color: C.ink, valign: 'top',
  });
}

// ============================================================================
// SLIDE 6: VALIDACIÓN JWT Y CORS (Benjamín Quiroz · 3:00 – 3:45)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 6, 'Validación JWT y CORS');
  addTitle(s, 'Validación de JWT en API Gateway y BFF (200 · 401 · 403 · CORS)', 'Doble barrera de seguridad: autorizador azure-ad en el borde y OAuth2 Resource Server en BFF.');

  frameImage(s, evKaf('aws-04-apigw-jwt-authorizer.png'), 0.65, 1.46, 4.85, 4.08);
  frameImage(s, evEft('ep1-04-jwt-403-200-network.png'), 5.68, 1.46, 7.0, 4.08);

  card(s, 0.65, 5.7, 3.88, 1.1, 'Rechazo 401 (Sin token / Inválido)',
    'API Gateway valida issuer de Entra ID y audiencia 295bc944... antes de llegar al backend.', C.red, C.redLight);
  card(s, 4.72, 5.7, 3.88, 1.1, 'Autorización 403 (Sin scope)',
    'Token válido sin Admin.Read recibe 403 en /admin/users y /admin/stats; /catalog da 200.', C.amber, C.amberLight);
  card(s, 8.79, 5.7, 3.89, 1.1, 'CORS Habilitado (200 / 204)',
    'Origen https://184.192.192.105.sslip.io con GET, POST, PUT, DELETE y OPTIONS operativos.', C.green, C.greenLight);
}

// ============================================================================
// SLIDE 7: DESPLIEGUE EN AWS EC2 (Benjamín Quiroz · 3:45 – 4:30)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 7, 'Despliegue en la nube');
  addTitle(s, 'Despliegue Integral en AWS EC2 (t3.large) con HTTPS', 'Frontend React (nginx + Let’s Encrypt), 8 servicios systemd y clústeres Docker activos.');

  frameImage(s, evKaf('aws-01-ec2-t3large.jpg'), 0.65, 1.46, 5.75, 4.08);
  frameImage(s, evKaf('cloud-07-terminal-compose-systemd.png'), 6.58, 1.46, 6.1, 4.08);

  card(s, 0.65, 5.7, 3.88, 1.1, 'Instancia AWS EC2 t3.large',
    'IP pública 184.192.192.105 · 7.6 GiB RAM (4.3 GiB libres) soportando todo el stack sin OOM.', C.blue);
  card(s, 4.72, 5.7, 3.88, 1.1, '8 Microservicios systemd',
    'bff, catalog, orders, profile, admin, shipping, rabbit-admin y kafka-admin activos.', C.green);
  card(s, 8.79, 5.7, 3.89, 1.1, 'Docker Compose + nginx TLS',
    'RabbitMQ (2 nodos) + Kafka (3 ZK, 3 brokers, UI) en loopback + React HTTPS (HTTP 200).', C.gold);
}

// ============================================================================
// SLIDE 8: CLÚSTER RABBITMQ 2 NODOS (Jackson Wong · 4:30 – 5:15)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 8, 'RabbitMQ — Clúster de 2 nodos');
  addTitle(s, 'Clúster RabbitMQ de 2 Nodos Levantado con Docker Compose', 'Alta disponibilidad en la nube con rabbitmq1 y rabbitmq2 integrados y saludables.');

  frameImage(s, evRab('02-cluster-status.png'), 0.65, 1.46, 5.6, 4.08);
  frameImage(s, evRab('04-management-overview-cloud.png'), 6.43, 1.46, 6.25, 4.08);

  card(s, 0.65, 5.7, 3.88, 1.1, 'Docker Compose Replicable',
    'infra/rabbitmq/docker-compose.yml despliega rabbitmq1 (:5672) y rabbitmq2 (:5673) en red aislada.', C.amber);
  card(s, 4.72, 5.7, 3.88, 1.1, 'Clúster Sincronizado',
    'Cookie Erlang compartida y rabbitmq-diagnostics cluster_status confirmando ambos nodos Running.', C.green);
  card(s, 8.79, 5.7, 3.89, 1.1, 'Seguridad en Loopback',
    'Puertos AMQP y Management expuestos solo en 127.0.0.1; consumo exclusivo desde microservicios.', C.blue);
}

// ============================================================================
// SLIDE 9: EXCHANGES DIRECT/TOPIC Y 3 COLAS + 3 DLQ (Jackson Wong · 5:15 – 6:00)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 9, 'RabbitMQ — Exchanges, Colas y DLQ');
  addTitle(s, 'Exchanges direct y topic, 3 Colas Funcionales y 3 DLQ', 'Topología centralizada en application.yml y declarada con beans por caso de uso.');

  frameImage(s, evRab('05-exchanges-bindings.png'), 0.65, 1.46, 5.95, 4.05);
  frameImage(s, evRab('06-queues-dlq.png'), 6.73, 1.46, 5.95, 4.05);

  card(s, 0.65, 5.68, 3.88, 1.12, 'Exchange topic (orders.topic)',
    'Enruta orders.* a perfumeria.orders.notifications y orders.paid a perfumeria.orders.documents.', C.blue);
  card(s, 4.72, 5.68, 3.88, 1.12, 'Exchange direct (shipping.direct)',
    'Enruta shipping.requested a perfumeria.shipping.requests consumida por shipping-service.', C.amber);
  card(s, 8.79, 5.68, 3.89, 1.12, '3 Dead Letter Queues (DLQ)',
    'Cada cola durable apunta al exchange perfumeria.dead-letter.direct hacia su propia cola .dlq.', C.red);
}

// ============================================================================
// SLIDE 10: ACK MANUAL, DLQ Y RABBIT-ADMIN (Jackson Wong · 6:00 – 6:45)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 10, 'RabbitMQ — Resiliencia y Administración');
  addTitle(s, 'Consumo con ACK Manual, Redirección a DLQ y rabbit-admin-service', 'Los mensajes defectuosos se registran en logs y se derivan a DLQ sin afectar el flujo.');

  frameImage(s, evRab('10-async-consumers.png'), 0.65, 1.46, 4.35, 4.1);
  frameImage(s, evRab('11-dlq-error.png'), 5.15, 1.46, 3.65, 4.1);
  frameImage(s, evRab('12-rabbit-admin-api.png'), 8.95, 1.46, 3.73, 4.1);

  card(s, 0.65, 5.72, 5.9, 1.08, 'ACK Manual, Reintentos y Registro DLQ',
    'RabbitConsumerSupport confirma con ACK solo al completar el proceso; ante JSON inválido o reintentos agotados hace NACK sin requeue, loguea la causa y envía a DLQ.', C.red, C.redLight);
  card(s, 6.73, 5.72, 5.95, 1.08, 'Microservicio Administrador RabbitMQ (:8087)',
    'API REST (POST/DELETE queues, exchanges y bindings) sobre AmqpAdmin, protegida en el BFF con Admin.Read y validación HTTP 400 para nombres reservados amq.*.', C.blue, C.blueLight);
}

// ============================================================================
// SLIDE 11: ARQUITECTURA KAFKA 3x3 + KAFKA UI (Benjamín Catalán · 6:45 – 7:20)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 11, 'Apache Kafka — Clúster y Kafka UI');
  addTitle(s, 'Clúster Apache Kafka (3 ZK + 3 Brokers) y 2 Tópicos 3×3 en Kafka UI', 'Alta disponibilidad, quórum distribuido y administración visual con Docker Compose en EC2.');

  frameImage(s, evKaf('cloud-01-kafka-ui-brokers.png'), 0.65, 1.46, 5.95, 4.05);
  frameImage(s, evKaf('cloud-02-kafka-ui-topics.png'), 6.73, 1.46, 5.95, 4.05);

  card(s, 0.65, 5.68, 3.88, 1.12, '3 Zookeeper + 3 Brokers',
    'Quórum tolerante a 1 fallo, 56/56 particiones online, 168/168 ISR y 0 réplicas desincronizadas.', C.blue);
  card(s, 4.72, 5.68, 3.88, 1.12, '2 Tópicos (3 Part. / 3 Rép.)',
    'perfumeria.orders.events (7d delete) y perfumeria.shipping.events (30d compact,delete), ISR ≥ 2.', C.green);
  card(s, 8.79, 5.68, 3.89, 1.12, 'Kafka UI en Docker Compose',
    'Administra y supervisa brokers, tópicos, configuraciones, mensajes y lag desde :8090.', C.gold);
}

// ============================================================================
// SLIDE 12: FLUJO STREAMING REAL EN EC2 (Benjamín Catalán · 7:20 – 7:55)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 12, 'Apache Kafka — Producción y Consumo');
  addTitle(s, 'Flujo Completo en Vivo: Checkout → RabbitMQ + Ambos Tópicos Kafka', 'Orden real en AWS EC2 (La Belle, $210.00) propagada y consumida en menos de 2.5 segundos.');

  frameImage(s, evKaf('cloud-03-kafka-ui-orders-message.png'), 0.65, 1.46, 4.05, 4.1);
  frameImage(s, evKaf('cloud-04-kafka-ui-shipping-message.png'), 4.85, 1.46, 4.05, 4.1);
  frameImage(s, evKaf('cloud-08-terminal-topics-logs.png'), 9.05, 1.46, 3.63, 4.1);

  card(s, 0.65, 5.72, 5.9, 1.08, 'Productores tipados (acks=all + idempotencia)',
    'orders-service publica OrderStreamEvent y shipping-service publica ShipmentStreamEvent usando orderId como clave de partición para garantizar orden.', C.blue);
  card(s, 6.73, 5.72, 5.95, 1.08, 'Consumidores desacoplados + Manejo de errores',
    '4 @KafkaListener (concurrency=3) delegan en servicios de dominio con ErrorHandlingDeserializer y DefaultErrorHandler (FixedBackOff 3 intentos).', C.green);
}

// ============================================================================
// SLIDE 13: ANALÍTICA EN TIEMPO REAL, LAG Y KAFKA-ADMIN (Benjamín Catalán · 7:55 – 8:30)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 13, 'Analítica, Métricas y Kafka Admin');
  addTitle(s, 'Analítica en Tiempo Real en React, Lag = 0 y kafka-admin-service', 'Panel en vivo alimentado por streaming, supervisión de offsets y API REST sobre AdminClient.');

  frameImage(s, evKaf('react-03-admin-kafka-analytics.png'), 0.65, 1.46, 4.4, 4.1);
  frameImage(s, evKaf('cloud-06-kafka-ui-consumer-group-detail.png'), 5.2, 1.46, 3.65, 4.1);
  frameImage(s, evKaf('cloud-09-terminal-admin-jwt.png'), 9.0, 1.46, 3.68, 4.1);

  card(s, 0.65, 5.72, 3.88, 1.08, 'Panel Streaming en React',
    'Muestra ventas ($210.00), top producto real (La Belle), alertas fallback y tablas con P2/offset 0.', C.blue);
  card(s, 4.72, 5.72, 3.88, 1.08, '4 Consumer Groups (Lag = 0)',
    'Todos en estado STABLE con 3 miembros asignados 1-a-1 a P0, P1 y P2 (Current = End Offset).', C.green);
  card(s, 8.79, 5.72, 3.89, 1.08, 'kafka-admin-service (:8088)',
    'CRUD de tópicos (201/200/204), configs dinámicas, lag y rechazo 400 de __consumer_offsets.', C.amber);
}

// ============================================================================
// SLIDE 14: CIERRE EFT (Benjamín Catalán · 8:30 – 9:00)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  s.background = { color: C.dark };
  addChrome(s, 14, 'Cierre EFT', true);
  addTitle(s, 'PerfumerIA — Solución Cloud Native Completa en Producción', '100% de los indicadores del Encargo (20%) y la Defensa EFT (80%) integrados y verificados.', true);

  const summary = [
    ['Seguridad & API Manager (61%)', '• Tenant Entra ID con usuarios y OIDC/PKCE.\n• AWS API Gateway con JWT azure-ad (200/401/403) y CORS.\n• Frontend HTTPS y 8 servicios activos en EC2 t3.large.', C.blue],
    ['Mensajería RabbitMQ (24%)', '• Clúster de 2 nodos en Docker Compose.\n• Exchanges direct/topic, 3 colas + 3 DLQ verificadas.\n• ACK manual, logs de rechazo y rabbit-admin-service.', C.amber],
    ['Streaming Apache Kafka (15%)', '• 3 Zookeeper + 3 Brokers + Kafka UI en Docker Compose.\n• 2 tópicos 3×3, 4 Consumer Groups (lag = 0).\n• Analítica viva en React y kafka-admin-service.', C.green],
  ];
  summary.forEach(([title, body, col], idx) => {
    const x = 0.65 + idx * 4.1;
    rect(s, x, 1.68, 3.83, 3.35, C.dark2, { round: true, line: '3A4152', lineWidth: 1.1 });
    rect(s, x, 1.68, 3.83, 0.1, col);
    text(s, title, x + 0.22, 1.94, 3.4, 0.36, { fontFace: 'Aptos Display', fontSize: 15, bold: true, color: 'F4E4C1' });
    text(s, body, x + 0.22, 2.42, 3.4, 2.4, { fontSize: 11.8, color: 'E2E8F0', valign: 'top' });
  });

  rect(s, 0.65, 5.32, 12.03, 1.38, '24201A', { round: true, line: C.gold, lineWidth: 1.2 });
  text(s, 'Entregables EFT — PerfumerIA · DSY1107 Desarrollo Cloud Native I', 0.95, 5.48, 11.4, 0.34, {
    fontFace: 'Aptos Display', fontSize: 16, bold: true, color: 'F4E4C1',
  });
  text(s, 'GitHub: https://github.com/niccastillo23/perfumeria-evaluacion   ·   Frontend HTTPS: https://184.192.192.105.sslip.io\nAPI Gateway: https://zu1dfduu53.execute-api.us-east-1.amazonaws.com   ·   ¡Muchas gracias por su atención!', 0.95, 5.88, 11.4, 0.65, {
    fontSize: 11.5, color: 'E5E7EB', valign: 'top',
  });
}

pptx.writeFile({ fileName: out }).then(() => {
  console.log('Presentación EFT generada:', out);
});
