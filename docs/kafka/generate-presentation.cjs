// Generador de presentación editable EP6 — PerfumerIA (Apache Kafka)
// Uso: NODE_PATH=.../node_modules node docs/kafka/generate-presentation.cjs
const fs = require('fs');
const path = require('path');
const PptxGenJS = require('pptxgenjs');

const pptx = new PptxGenJS();
pptx.layout = 'LAYOUT_WIDE';
pptx.author = 'PerfumerIA — Nicolás Castillo, Benjamín Quiroz, Jackson Wong, Benjamín Catalán';
pptx.subject = 'Evaluación Parcial N°6 — Streaming y Analítica con Apache Kafka';
pptx.title = 'PerfumerIA — Streaming y Analítica con Apache Kafka';
pptx.company = 'DSY1107 Desarrollo Cloud Native I · Duoc UC';
pptx.lang = 'es-CL';
pptx.theme = {
  headFontFace: 'Aptos Display',
  bodyFontFace: 'Aptos',
  lang: 'es-CL',
};
pptx.defineSlideMaster({
  title: 'MASTER',
  background: { color: 'F8F5EF' },
  objects: [],
});

const W = 13.333;
const H = 7.5;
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
  soft: 'EFECE4',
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
const evidence = path.join(root, 'docs/evidence/kafka');
const out = path.join(__dirname, 'PRESENTACION.pptx');
const img = (name) => path.join(evidence, name);

const meta = [
  { speaker: 'Nicolás Castillo', time: '0:00 – 0:20' },
  { speaker: 'Nicolás Castillo', time: '0:20 – 1:15' },
  { speaker: 'Nicolás Castillo', time: '1:15 – 2:10' },
  { speaker: 'Benjamín Quiroz', time: '2:10 – 2:55' },
  { speaker: 'Benjamín Quiroz', time: '2:55 – 3:40' },
  { speaker: 'Benjamín Quiroz', time: '3:40 – 4:20' },
  { speaker: 'Jackson Wong', time: '4:20 – 5:00' },
  { speaker: 'Jackson Wong', time: '5:00 – 5:45' },
  { speaker: 'Jackson Wong', time: '5:45 – 6:30' },
  { speaker: 'Benjamín Catalán', time: '6:30 – 7:15' },
  { speaker: 'Benjamín Catalán', time: '7:15 – 8:00' },
  { speaker: 'Benjamín Catalán', time: '8:00 – 8:40' },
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
  slide.addShape(pptx.ShapeType.line, {
    x: x1, y: y1, w: x2 - x1, h: y2 - y1,
    line: { color, width },
  });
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
    paraSpaceAfterPt: options.paraSpaceAfterPt || 0,
    isTextBox: true,
  });
}

function pngDimensions(file) {
  const buf = fs.readFileSync(file);
  if (buf.toString('ascii', 1, 4) === 'PNG') {
    return { w: buf.readUInt32BE(16), h: buf.readUInt32BE(20) };
  }
  // Fallback JPEG SOF parser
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
  rect(slide, x, y, w, h, options.fill || C.white, {
    round: true,
    line: options.line || C.line,
    lineWidth: 0.9,
  });
  const pad = options.pad || 0.08;
  const { w: iw, h: ih } = pngDimensions(file);
  const maxW = w - pad * 2;
  const maxH = h - pad * 2;
  const scale = Math.min(maxW / iw, maxH / ih);
  const dw = iw * scale;
  const dh = ih * scale;
  slide.addImage({ path: file, x: x + (w - dw) / 2, y: y + (h - dh) / 2, w: dw, h: dh });
}

function pill(slide, label, x, y, w, options = {}) {
  const h = options.h || 0.3;
  rect(slide, x, y, w, h, options.fill || C.goldLight, { round: true, line: options.line });
  text(slide, label, x + 0.08, y, w - 0.16, h, {
    fontSize: options.fontSize || 9,
    bold: true,
    color: options.color || C.ink,
    charSpacing: 0.4,
    align: 'center',
  });
}

function card(slide, x, y, w, h, title, body, accent = C.blue, fill = C.white) {
  rect(slide, x, y, w, h, fill, { round: true, line: C.line, lineWidth: 0.9 });
  rect(slide, x, y, 0.08, h, accent);
  text(slide, title, x + 0.2, y + 0.12, w - 0.3, 0.3, {
    fontFace: 'Aptos Display',
    fontSize: 13,
    bold: true,
    color: accent,
    valign: 'top',
  });
  text(slide, body, x + 0.2, y + 0.44, w - 0.3, h - 0.54, {
    fontSize: 11,
    color: C.ink,
    valign: 'top',
  });
}

function addChrome(slide, num, section, dark = false) {
  const info = meta[num - 1];
  const fg = dark ? 'D7D2C8' : C.muted;
  const rule = dark ? '3E4455' : C.line;
  text(slide, 'PERFUMERIA  ·  DESARROLLO CLOUD NATIVE I', 0.65, 0.24, 5.0, 0.2, {
    fontSize: 8.5, bold: true, color: fg, charSpacing: 1.2,
  });
  pill(slide, `${info.speaker.toUpperCase()}  ·  ${info.time}`, 9.35, 0.19, 3.33, {
    h: 0.28,
    fill: dark ? '2D3342' : C.goldLight,
    color: dark ? 'F3E5C8' : C.ink,
    fontSize: 8.5,
  });
  line(slide, 0.65, 7.02, 12.68, 7.02, rule, 0.7);
  text(slide, `DSY1107 · EVALUACIÓN PARCIAL N°6 (APACHE KAFKA)  |  ${section.toUpperCase()}`, 0.65, 7.11, 8.8, 0.2, {
    fontSize: 8, color: fg, charSpacing: 0.6,
  });
  text(slide, `${String(num).padStart(2, '0')} / 12`, 11.7, 7.11, 0.98, 0.2, {
    fontSize: 8.5, bold: true, color: fg, align: 'right',
  });
}

function addTitle(slide, heading, subtitle, dark = false) {
  text(slide, heading, 0.65, 0.58, 12.0, 0.5, {
    fontFace: 'Aptos Display',
    fontSize: 24,
    bold: true,
    color: dark ? C.white : C.ink,
  });
  if (subtitle) {
    text(slide, subtitle, 0.65, 1.07, 12.0, 0.3, {
      fontSize: 12,
      color: dark ? 'C9D1DF' : C.muted,
    });
  }
}

// ============================================================================
// SLIDE 1: PORTADA (Nicolás · 0:00 – 0:20)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  s.background = { color: C.dark };
  addChrome(s, 1, 'Portada', true);

  rect(s, 0.65, 1.15, 1.1, 0.07, C.gold);
  text(s, 'EVALUACIÓN PARCIAL N°6 · DSY1107', 0.65, 1.38, 8.0, 0.28, {
    fontSize: 11, bold: true, color: C.gold, charSpacing: 2.0,
  });
  text(s, 'PerfumerIA\nStreaming y Analítica en Tiempo Real\ncon Apache Kafka', 0.65, 1.75, 8.5, 2.2, {
    fontFace: 'Aptos Display', fontSize: 36, bold: true, color: C.white, valign: 'top',
  });
  text(s, 'Integración de Apache Kafka sobre arquitectura Cloud Native en AWS EC2,\ncomplementando RabbitMQ, AWS API Gateway y Microsoft Entra ID sin alterar flujos previos.', 0.65, 4.05, 8.4, 0.85, {
    fontSize: 14, color: 'D1D5DB', valign: 'top',
  });

  // KPI badges on right
  const stats = [
    ['3 ZK + 3 Brokers', 'Clúster Kafka en Docker Compose\ncon quórum y alta disponibilidad'],
    ['2 Tópicos 3×3', 'perfumeria.orders.events y\nperfumeria.shipping.events (ISR ≥ 2)'],
    ['4 Consumer Groups', 'Analítica, Auditoría, Logística\ny Tracking automático (lag = 0)'],
    ['AWS EC2 t3.large', '8 microservicios + RabbitMQ +\nReact HTTPS + JWT Entra ID'],
  ];
  stats.forEach(([t, d], idx) => {
    const y = 1.2 + idx * 1.32;
    rect(s, 9.25, y, 3.43, 1.12, C.dark2, { round: true, line: '3A4152', lineWidth: 1 });
    rect(s, 9.25, y, 0.08, 1.12, C.gold);
    text(s, t, 9.48, y + 0.14, 3.05, 0.32, { fontFace: 'Aptos Display', fontSize: 15, bold: true, color: 'F4E4C1' });
    text(s, d, 9.48, y + 0.48, 3.05, 0.56, { fontSize: 10.5, color: 'CBD5E1', valign: 'top' });
  });

  // Team strip
  rect(s, 0.65, 5.25, 8.2, 1.35, C.dark2, { round: true, line: '3A4152' });
  text(s, 'INTEGRANTES DEL EQUIPO (EXPOSICIÓN 8:40 MIN)', 0.9, 5.4, 7.6, 0.25, {
    fontSize: 9.5, bold: true, color: C.gold, charSpacing: 1.2,
  });
  text(s, '1. Nicolás Castillo (0:00–2:10)   ·   2. Benjamín Quiroz (2:10–4:20)\n3. Jackson Wong (4:20–6:30)       ·   4. Benjamín Catalán (6:30–8:40)', 0.9, 5.72, 7.7, 0.72, {
    fontSize: 12.5, color: C.white, valign: 'top',
  });

  s.addNotes('Nicolás (0:00-0:20): Presentar PerfumerIA, los 4 integrantes y el objetivo: integrar Apache Kafka para streaming y analítica en tiempo real en AWS sin afectar RabbitMQ, Entra ID ni API Gateway.');
}

// ============================================================================
// SLIDE 2: ARQUITECTURA INTEGRADA (Nicolás · 0:20 – 1:15)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 2, 'Arquitectura integrada');
  addTitle(s, 'Arquitectura Cloud Native: RabbitMQ + Apache Kafka', 'Coexistencia desacoplada donde cada plataforma resuelve el problema para el que fue diseñada.');

  frameImage(s, img('cloud-00-architecture-diagram.png'), 0.65, 1.48, 8.25, 5.28);

  card(s, 9.12, 1.48, 3.56, 1.62, 'RabbitMQ intacto (EP2)',
    '• Clúster de 2 nodos en Docker Compose.\n• Exchanges topic y direct, 3 colas + 3 DLQ.\n• Tareas operacionales 1-a-1: notificación, documento y solicitud de envío.', C.amber, C.amberLight);

  card(s, 9.12, 3.3, 3.56, 1.68, 'Apache Kafka nuevo (EP3)',
    '• 3 Zookeeper + 3 Brokers + Kafka UI.\n• Log distribuido inmutable con offsets y retención.\n• Múltiples consumer groups leen en paralelo sin borrar eventos.', C.blue, C.blueLight);

  card(s, 9.12, 5.18, 3.56, 1.58, 'Seguridad extremo a extremo',
    '• React SPA autentica con Entra ID (OAuth2/OIDC + PKCE).\n• AWS API Gateway y BFF validan JWT y scopes antes de tocar cualquier servicio.', C.green, C.greenLight);

  s.addNotes('Nicolás (0:20-1:15): Explicar el diagrama completo: React -> Entra ID -> AWS API Gateway -> BFF -> Microservicios -> RabbitMQ (intacto: 2 nodos, 3 colas+DLQ, exchanges direct/topic) + Kafka (nuevo: streaming, auditoría y analítica en tiempo real).');
}

// ============================================================================
// SLIDE 3: SEGURIDAD CLOUD Y DESPLIEGUE AWS EC2 (Nicolás · 1:15 – 2:10)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 3, 'Despliegue y seguridad cloud');
  addTitle(s, 'AWS API Gateway (JWT), Entra ID y Despliegue en EC2 t3.large', 'Backend, frontend HTTPS, RabbitMQ y Kafka activos e integrados en 184.192.192.105.');

  frameImage(s, img('aws-04-apigw-jwt-authorizer.png'), 0.65, 1.48, 5.85, 3.78);
  frameImage(s, img('cloud-07-terminal-compose-systemd.png'), 6.68, 1.48, 6.0, 3.78);

  card(s, 0.65, 5.44, 3.85, 1.38, 'API Manager + JWT (Entra ID)',
    'Autorizador azure-ad en /api/v1/admin/kafka/{proxy+} y /admin/analytics (Admin.Read). Sin token o token inválido → 401; válido → 200.', C.blue);
  card(s, 4.72, 5.44, 3.85, 1.38, 'IDaaS + Frontend HTTPS',
    'Tenant Entra ID con SPA 16ab7161... y Redirect URI https://184.192.192.105.sslip.io (nginx + Let’s Encrypt TLS, HTTP 200).', C.green);
  card(s, 8.79, 5.44, 3.89, 1.38, 'EC2 t3.large (7.6 GiB RAM)',
    '8 servicios systemd activos + Docker Compose RabbitMQ (2 nodos) + Kafka (3 ZK, 3 brokers, Kafka UI) con 4.3 GiB libres.', C.gold);

  s.addNotes('Nicolás (1:15-2:10): Destacar que EC2 se escaló a t3.large, mostrar API Gateway validando JWT contra Entra ID, CORS con PUT/DELETE, 8 servicios systemd y docker-compose corriendo RabbitMQ + Kafka en la nube. Dar pase a Benjamín Quiroz.');
}

// ============================================================================
// SLIDE 4: ARQUITECTURA KAFKA 3 ZK + 3 BROKERS (Benjamín Quiroz · 2:10 – 2:55)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 4, 'Arquitectura Kafka');
  addTitle(s, 'Clúster Kafka en Docker Compose: 3 Zookeeper y 3 Brokers', 'Alta disponibilidad, quórum distribuido y tolerancia a fallos sin exponer puertos a Internet.');

  frameImage(s, img('cloud-01-kafka-ui-brokers.png'), 0.65, 1.48, 7.8, 5.28);

  card(s, 8.65, 1.48, 4.03, 1.62, 'Rol de los 3 nodos Zookeeper',
    '• Forman un quórum de consenso (N = 2f + 1 = 3).\n• Coordinan metadatos, estado de brokers y elección del controlador activo.\n• Toleran la caída de 1 nodo sin perder disponibilidad.', C.blue, C.blueLight);

  card(s, 8.65, 3.3, 4.03, 1.68, 'Rol de los 3 Brokers Kafka',
    '• Almacenan particiones y replican datos entre kafka-1, kafka-2 y kafka-3.\n• 56/56 particiones online, 168/168 réplicas en sincronía (ISR) y 0 URP.\n• Si cae 1 broker, otra réplica ISR asume como líder.', C.green, C.greenLight);

  card(s, 8.65, 5.18, 4.03, 1.58, 'Seguridad y estabilidad en EC2',
    '• Puertos 9092–9094 y Kafka UI (8090) enlazados solo a 127.0.0.1.\n• Healthchecks activos y límites de heap JVM calibrados para coexistir con RabbitMQ.', C.gold);

  s.addNotes('Benjamín Quiroz (2:10-2:55): Cubre Indicador 1 (10%). Explicar claramente el rol de los 3 Zookeeper (quórum 2 de 3) y los 3 brokers Kafka (almacenamiento + replicación ISR) conectándolo directo con alta disponibilidad y tolerancia a fallos.');
}

// ============================================================================
// SLIDE 5: 2 TÓPICOS 3x3 (Benjamín Quiroz · 2:55 – 3:40)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 5, 'Diseño de tópicos 3×3');
  addTitle(s, 'Justificación de los 2 Tópicos: 3 Particiones y 3 Réplicas', 'Paralelismo horizontal, orden por clave orderId y durabilidad garantizada ante fallos.');

  frameImage(s, img('cloud-02-kafka-ui-topics.png'), 0.65, 1.48, 6.2, 2.75);
  frameImage(s, img('04-kafka-ui-orders-settings.png'), 0.65, 4.38, 6.2, 2.38);

  card(s, 7.08, 1.48, 5.6, 1.58, '¿Por qué 3 particiones por tópico?',
    '• Permite procesamiento paralelo real: cada consumer group levanta 3 consumidores concurrentes (concurrency = 3), asignando 1 partición por hilo.\n• Clave de particionamiento = orderId → garantiza orden estricto de todos los eventos del mismo pedido.', C.blue);

  card(s, 7.08, 3.24, 5.6, 1.62, '¿Por qué 3 réplicas + min.insync.replicas = 2?',
    '• Cada partición tiene 1 líder y 2 seguidores distribuidos en los 3 brokers.\n• Con acks = all e idempotencia en productores, un evento se confirma solo cuando al menos 2 brokers ISR lo persisten: cero pérdida ante caída de 1 broker.', C.green);

  card(s, 7.08, 5.04, 5.6, 1.72, 'Creación controlada (sin autocreación)',
    '• KAFKA_AUTO_CREATE_TOPICS_ENABLE=false evita tópicos mal configurados.\n• perfumeria.orders.events → 7 días (604800000 ms), cleanup.policy=delete.\n• perfumeria.shipping.events → 30 días (2592000000 ms), compact,delete.', C.amber);

  s.addNotes('Benjamín Quiroz (2:55-3:40): Cubre Indicador 2 (10%). Justificar 3 particiones (rendimiento + paralelismo con 3 consumidores + orden por orderId) y 3 réplicas + min.insync.replicas=2 + acks=all (resiliencia frente a fallos y alto volumen).');
}

// ============================================================================
// SLIDE 6: KAFKA UI EN OPERACIÓN (Benjamín Quiroz · 3:40 – 4:20)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 6, 'Operación con Kafka UI');
  addTitle(s, 'Administración y Monitoreo Diario con Kafka UI', 'Visibilidad directa sobre brokers, tópicos, mensajes JSON reales y salud del clúster en AWS EC2.');

  frameImage(s, img('cloud-03-kafka-ui-orders-message.png'), 0.65, 1.48, 5.95, 4.15);
  frameImage(s, img('cloud-04-kafka-ui-shipping-message.png'), 6.73, 1.48, 5.95, 4.15);

  rect(s, 0.65, 5.8, 12.03, 1.0, C.white, { round: true, line: C.line });
  text(s, 'Qué gestionamos desde Kafka UI (:8090):', 0.88, 5.9, 3.6, 0.28, { fontSize: 11.5, bold: true, color: C.blue });
  text(s, '1) Salud de los 3 brokers y URP = 0   ·   2) Creación y edición de parámetros de tópicos (retention, cleanup)   ·   3) Inspección de mensajes JSON por partición/offset   ·   4) Monitoreo de consumer groups y detección temprana de lag.', 0.88, 6.22, 11.55, 0.48, {
    fontSize: 11, color: C.ink, valign: 'top',
  });

  s.addNotes('Benjamín Quiroz (3:40-4:20): Cubre Indicador 3 (5%). Mostrar en Kafka UI cómo se administran brokers, tópicos, particiones y mensajes reales del checkout en EC2 (La Belle $210.00 y envío DHL PENDING). Pasar a Jackson.');
}

// ============================================================================
// SLIDE 7: DISEÑO DE EVENTOS DTO (Jackson Wong · 4:20 – 5:00)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 7, 'Diseño de eventos');
  addTitle(s, 'Diseño de Eventos Tipados (DTOs) Alineados a Casos de Uso', 'Contratos JSON inmutables (Java records) sin acoplamiento de clases entre microservicios.');

  // Left box: OrderStreamEvent
  rect(s, 0.65, 1.5, 5.85, 5.25, C.white, { round: true, line: C.blue, lineWidth: 1.2 });
  rect(s, 0.65, 1.5, 5.85, 0.52, C.blue);
  text(s, 'OrderStreamEvent  →  perfumeria.orders.events', 0.85, 1.55, 5.45, 0.42, {
    fontFace: 'Aptos Display', fontSize: 13.5, bold: true, color: C.white,
  });
  const orderFields = [
    ['eventId / occurredAt', 'Trazabilidad temporal e idempotencia en auditoría.'],
    ['orderId (Key)', 'Clave de partición: mantiene orden de eventos del pedido.'],
    ['items[] (DTO)', 'productId, name, brand, price, quantity → calcula Top Producto real.'],
    ['total / status', 'Alimenta ventas acumuladas y ticket promedio en vivo.'],
    ['paymentMethod / carrier', 'Segmenta métricas por medio de pago y transportista.'],
  ];
  orderFields.forEach(([k, v], i) => {
    const y = 2.2 + i * 0.85;
    pill(s, k, 0.88, y, 2.05, { h: 0.34, fill: C.blueLight, color: C.blue, fontSize: 9.5 });
    text(s, v, 3.05, y - 0.03, 3.28, 0.62, { fontSize: 10.8, color: C.ink, valign: 'top' });
  });

  // Right box: ShipmentStreamEvent
  rect(s, 6.83, 1.5, 5.85, 5.25, C.white, { round: true, line: C.green, lineWidth: 1.2 });
  rect(s, 6.83, 1.5, 5.85, 0.52, C.green);
  text(s, 'ShipmentStreamEvent  →  perfumeria.shipping.events', 7.03, 1.55, 5.45, 0.42, {
    fontFace: 'Aptos Display', fontSize: 13.5, bold: true, color: C.white,
  });
  const shipFields = [
    ['eventId / shipmentId', 'Identificador único del evento y del registro logístico.'],
    ['orderId (Key)', 'Correlaciona el envío con la orden y habilita compactación.'],
    ['trackingNumber', 'Sincronizado automáticamente en orders-service.'],
    ['status / carrier', 'Seguimiento en vivo (PENDING, PENDING_FALLBACK, etc.).'],
    ['fallbackTriggered', 'Booleano clave: dispara alerta instantánea si actúa Circuit Breaker.'],
  ];
  shipFields.forEach(([k, v], i) => {
    const y = 2.2 + i * 0.85;
    pill(s, k, 7.06, y, 2.05, { h: 0.34, fill: C.greenLight, color: C.green, fontSize: 9.5 });
    text(s, v, 9.23, y - 0.03, 3.28, 0.62, { fontSize: 10.8, color: C.ink, valign: 'top' });
  });

  s.addNotes('Jackson (4:20-5:00): Cubre Indicador 5 (6%). Explicar cada campo de OrderStreamEvent y ShipmentStreamEvent y por qué es indispensable (ej. items[] para Top Producto real; orderId como partition key; fallbackTriggered para alertas del Circuit Breaker).');
}

// ============================================================================
// SLIDE 8: FLUJO PRODUCTORES/CONSUMIDORES Y ERRORES (Jackson Wong · 5:00 – 5:45)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 8, 'Flujo y resiliencia');
  addTitle(s, 'Flujo Completo entre Microservicios y Manejo de Errores', 'Separación limpia entre @KafkaListener y lógica de dominio, con reintentos controlados.');

  frameImage(s, img('cloud-08-terminal-topics-logs.png'), 0.65, 1.48, 8.2, 5.28);

  card(s, 9.05, 1.48, 3.63, 1.62, '1. Publicación no bloqueante',
    'orders-service publica a RabbitMQ y a Kafka (OrderKafkaEventPublisher); shipping-service publica a Kafka (ShipmentKafkaEventPublisher) al crear/actualizar envíos.', C.blue);

  card(s, 9.05, 3.3, 3.63, 1.62, '2. Dominio desacoplado',
    'Los 4 @KafkaListener solo reciben/loguean metadata (tópico, partición, offset) y delegan en RealTimeAnalyticsService y OrderTrackingService.', C.green);

  card(s, 9.05, 5.12, 3.63, 1.64, '3. Manejo robusto de errores',
    'ErrorHandlingDeserializer + validación de DTO + DefaultErrorHandler con FixedBackOff (3 intentos). Mensajes inválidos no bloquean la partición.', C.red, C.redLight);

  s.addNotes('Jackson (5:00-5:45): Cubre Indicador 4 (12%). Recorrer el log real de EC2 paso a paso (17:52:12 a 17:52:14): 1 checkout dispara RabbitMQ (notificación, documento, envío) + Kafka Tópico 1 -> Analytics & Audit + Kafka Tópico 2 -> Tracking automático. Destacar manejo de errores.');
}

// ============================================================================
// SLIDE 9: REACCIÓN EN TIEMPO REAL (Jackson Wong · 5:45 – 6:30)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 9, 'Reacción en tiempo real');
  addTitle(s, 'Reacción del Sistema en Tiempo Real (Frontend + Alertas)', 'Checkout real en AWS EC2 actualiza tracking, métricas en vivo y alertas de fallback al instante.');

  frameImage(s, img('react-03-admin-kafka-analytics.png'), 0.65, 1.48, 6.25, 4.18);
  frameImage(s, img('05-kafka-ui-shipping-messages.png'), 7.05, 1.48, 5.63, 4.18);

  card(s, 0.65, 5.82, 3.88, 0.98, 'Analítica viva en React',
    'Panel Admin muestra ventas ($210.00), top producto real (La Belle) y tablas con partición P2 y offset 0.', C.blue);
  card(s, 4.72, 5.82, 3.88, 0.98, 'Tracking automático',
    'orders-service actualiza shippingStatus=PENDING y trackingNumber sin llamadas síncronas.', C.green);
  card(s, 8.79, 5.82, 3.89, 0.98, 'Alertas Circuit Breaker',
    'Si un carrier falla (PENDING_FALLBACK), admin-service registra la alerta automática al recibir el evento.', C.red);

  s.addNotes('Jackson (5:45-6:30): Cubre Indicador 6 (12%). Mostrar la captura real de https://184.192.192.105.sslip.io (Panel Admin) y la prueba de 3 particiones con PENDING_FALLBACK. Dar el pase a Benjamín Catalán.');
}

// ============================================================================
// SLIDE 10: ADMINISTRACIÓN DE KAFKA (Benjamín Catalán · 6:30 – 7:15)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 10, 'Administración de Kafka');
  addTitle(s, 'Administración de la Plataforma Kafka y Trade-offs', 'Microservicio kafka-admin-service (:8088) sobre AdminClient + scripts CLI + seguridad Admin.Read.');

  frameImage(s, img('cloud-09-terminal-admin-jwt.png'), 0.65, 1.48, 7.65, 5.28);

  card(s, 8.5, 1.48, 4.18, 1.62, 'Gestión controlada y replicable',
    '• CRUD completo: POST (201), PUT config dinámica (200), DELETE (204) y validación de prefijo reservado "__" (400).\n• Scripts CLI en infra/kafka/scripts/ para operación reproducible.', C.blue);

  card(s, 8.5, 3.3, 4.18, 1.62, 'Rendimiento vs Disponibilidad',
    '• 3 particiones + concurrency=3 escalan el throughput.\n• 3 réplicas en 3 brokers permiten perder 1 nodo manteniendo lectura y escritura activas.', C.green);

  card(s, 8.5, 5.12, 4.18, 1.64, 'Consistencia y Retención',
    '• acks=all + idempotencia + min.insync.replicas=2 garantizan durabilidad fuerte.\n• retention.ms y cleanup.policy ajustables dinámicamente sin reiniciar brokers.', C.amber);

  s.addNotes('Benjamín Catalán (6:30-7:15): Cubre Indicador 7 (15%). Explicar cómo se administra Kafka mediante kafka-admin-service (AdminClient detrás del BFF/API Gateway con Admin.Read) y cómo particiones, réplicas, retention y consumer groups equilibran rendimiento, disponibilidad y consistencia.');
}

// ============================================================================
// SLIDE 11: SUPERVISIÓN DE MÉTRICAS (Benjamín Catalán · 7:15 – 8:00)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  addChrome(s, 11, 'Supervisión y métricas');
  addTitle(s, 'Supervisión de Consumer Groups: Offsets, Lag y Distribución', 'Monitoreo operacional desde Kafka UI, API REST y CLI para anticipar cuellos de botella.');

  frameImage(s, img('cloud-05-kafka-ui-consumer-groups.png'), 0.65, 1.48, 5.95, 4.05);
  frameImage(s, img('cloud-06-kafka-ui-consumer-group-detail.png'), 6.73, 1.48, 5.95, 4.05);

  card(s, 0.65, 5.7, 3.88, 1.12, 'Offsets (Current vs End)',
    'Current Offset = 1 y End Offset = 1 demuestran consumo exacto y confirmación controlada (enable-auto-commit=false).', C.blue);
  card(s, 4.72, 5.7, 3.88, 1.12, 'Consumer Lag = 0',
    'Lag creciente alerta saturación o caídas de consumidores antes de impactar negocio; permite escalar hasta 3 instancias.', C.green);
  card(s, 8.79, 5.7, 3.89, 1.12, 'Distribución 1-a-1',
    '4 grupos STABLE con 3 miembros cada uno asignados a P0, P1 y P2; evita particiones calientes o consumidores ociosos.', C.gold);

  s.addNotes('Benjamín Catalán (7:15-8:00): Cubre Indicador 8 (15%). Mostrar los 4 consumer groups STABLE, explicar qué significan Current Offset, End Offset, Lag=0 y la distribución por particiones, y cómo permiten anticipar y resolver incidentes operacionales.');
}

// ============================================================================
// SLIDE 12: CASOS DE USO Y CIERRE (Benjamín Catalán · 8:00 – 8:40)
// ============================================================================
{
  const s = pptx.addSlide({ masterName: 'MASTER' });
  s.background = { color: C.dark };
  addChrome(s, 12, 'Casos de uso y cierre', true);
  addTitle(s, 'Casos de Uso de Streaming y Cierre', 'Cada política de tópico, retención y consumer group responde a una necesidad funcional concreta.', true);

  // Two dark strategy cards
  rect(s, 0.65, 1.65, 5.85, 3.55, C.dark2, { round: true, line: '3A4152', lineWidth: 1.1 });
  rect(s, 0.65, 1.65, 5.85, 0.1, C.blue);
  text(s, 'Caso 1 · Ventas en Tiempo Real y Auditoría', 0.9, 1.9, 5.35, 0.36, {
    fontFace: 'Aptos Display', fontSize: 16, bold: true, color: '93C5FD',
  });
  text(s, 'Tópico: perfumeria.orders.events (3P / 3R)\n\n• Política: retention.ms = 7 días · cleanup.policy = delete.\n• Justificación: cada compra es un evento histórico inmutable útil para analítica y reprocesamiento en ventana semanal.\n• 2 Consumer Groups independientes:\n   - perfumeria-orders-analytics-group (KPIs y Top Producto).\n   - perfumeria-orders-audit-group (auditoría sin interferirse).', 0.9, 2.38, 5.35, 2.6, {
    fontSize: 12, color: 'E2E8F0', valign: 'top',
  });

  rect(s, 6.83, 1.65, 5.85, 3.55, C.dark2, { round: true, line: '3A4152', lineWidth: 1.1 });
  rect(s, 6.83, 1.65, 5.85, 0.1, C.green);
  text(s, 'Caso 2 · Tracking Logístico y Alertas Fallback', 7.08, 1.9, 5.35, 0.36, {
    fontFace: 'Aptos Display', fontSize: 16, bold: true, color: '86EFAC',
  });
  text(s, 'Tópico: perfumeria.shipping.events (3P / 3R)\n\n• Política: retention.ms = 30 días · cleanup.policy = compact,delete.\n• Justificación: un envío cambia de estado por orderId; la compactación conserva siempre el último estado vigente.\n• 2 Consumer Groups independientes:\n   - perfumeria-order-tracking-group (sincroniza orden en BD).\n   - perfumeria-shipping-analytics-group (alertas fallback).', 7.08, 2.38, 5.35, 2.6, {
    fontSize: 12, color: 'E2E8F0', valign: 'top',
  });

  // Closing banner
  rect(s, 0.65, 5.45, 12.03, 1.25, '24201A', { round: true, line: C.gold, lineWidth: 1.2 });
  text(s, 'PerfumerIA operando de extremo a extremo en AWS Cloud', 0.95, 5.6, 11.4, 0.34, {
    fontFace: 'Aptos Display', fontSize: 16, bold: true, color: 'F4E4C1',
  });
  text(s, 'Frontend HTTPS: https://184.192.192.105.sslip.io   ·   API Gateway: zu1dfduu53.execute-api.us-east-1.amazonaws.com\nRepositorio GitHub: https://github.com/niccastillo23/perfumeria-evaluacion   ·   ¡Muchas gracias! Quedamos atentos a sus preguntas.', 0.95, 5.98, 11.4, 0.6, {
    fontSize: 11.5, color: 'E5E7EB', valign: 'top',
  });

  s.addNotes('Benjamín Catalán (8:00-8:40): Cubre Indicador 9 (15%) y cierre final. Resumir por qué orders usa 7d/delete con 2 grupos y shipping usa 30d/compact,delete con 2 grupos. Cerrar agradeciendo y abrir espacio a preguntas (tiempo total ~8:40, bajo el límite de 10:00).');
}

pptx.writeFile({ fileName: out }).then(() => {
  console.log('Presentación generada:', out);
});
