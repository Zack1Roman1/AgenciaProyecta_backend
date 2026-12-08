# Mercado Pago Checkout Pro y pago simulado

Módulo de pago de Agencia Proyecta. Dos pasarelas detrás de una misma interfaz
(`PaymentGateway`), elegidas con `MERCADOPAGO_MODO`.

## 1. Arquitectura

```text
PagoController ──► PagoService ──► PaymentGateway ──┬─ SimulatedPaymentGateway   (modo simulado)
                       │                            └─ MercadoPagoCheckoutProGateway (sandbox | produccion)
                       ├─► StockService   (UPDATE condicional, idempotente por pago)
                       └─► PagoAprobadoEvent ──(AFTER_COMMIT)──► boleta por correo
```

- El controlador nunca habla con Mercado Pago: siempre pasa por la interfaz.
- `PagoService` es el único lugar donde se aprueba un pago. El webhook y el
  simulador ejecutan **la misma** `aprobarEnTransaccion(...)`.
- Cada operación sobre un pedido bloquea su fila (`PESSIMISTIC_WRITE`), así dos
  webhooks simultáneos se serializan.

## 2. Modos y configuración

| Modo | Credenciales | Qué hace |
| --- | --- | --- |
| `simulado` (por defecto) | ninguna | Pantalla local para aprobar / rechazar / dejar pendiente |
| `sandbox` | `TEST-...` | Checkout Pro real con usuarios de prueba |
| `produccion` | `APP_USR-...` | Checkout Pro real con dinero real |

Variables (`.env.example`): `MERCADOPAGO_MODO`, `MERCADOPAGO_ACCESS_TOKEN`,
`MERCADOPAGO_PUBLIC_KEY`, `MERCADOPAGO_WEBHOOK_SECRET`,
`MERCADOPAGO_NOTIFICATION_URL`, `MERCADOPAGO_BACK_URL_EXITO|FALLA|PENDIENTE`.

La aplicación **no arranca** si: el modo no es válido; falta el access token en
`sandbox`/`produccion`; en `produccion` la `notification-url` no es HTTPS o falta
el secreto del webhook. En `simulado` no se exige nada.

## 3. Endpoints

| Método y ruta | Acceso | Descripción |
| --- | --- | --- |
| `POST /api/v1/pagos/mercadopago/preferencia` | público | `{ "pedidoId": 123 }` → crea el pago pendiente (201) |
| `POST /api/v1/pagos/simulado/{pedidoId}` | público, solo simulado | Equivale a la preferencia en modo simulado |
| `GET /api/v1/pagos/simulado/{token}` | público, solo simulado | Monto, pedido y estado para la pantalla del simulador |
| `POST /api/v1/pagos/simulado/{token}/resolver` | público, solo simulado | `{ "resultado": "aprobado\|rechazado\|pendiente" }` |
| `POST /api/v1/pagos/webhook` | público con firma | Notificación de Mercado Pago |
| `GET /api/v1/pagos/pedido/{id}` | sesión | Estado del pedido y sus pagos (dueño o personal) |
| `GET /api/v1/pagos/mios` | CLIENTE | Pagos de sus pedidos |
| `POST /api/v1/pagos/{id}/reembolso` | ADMINISTRADOR | Reembolsa, repone stock y cancela el pedido |

Códigos de la preferencia: `404` pedido inexistente · `409` pedido no pendiente o
ya pagado · `422` total ≤ 0 · `502` Mercado Pago no respondió. Nunca se acepta
monto, ítems ni total desde el request.

### Ejemplos

```bash
# 1. Pedido (ya existente)
curl -s -X POST localhost:8080/api/v1/pedidos -H 'Content-Type: application/json' -d '{
  "items":[{"perfumeId":1,"cantidad":1}],"nombreContacto":"Ana","correoContacto":"ana@correo.cl",
  "telefonoContacto":"+56912345678","direccionEntrega":"Calle 1","idComuna":13101}'

# 2. Pago (modo simulado)
curl -s -X POST localhost:8080/api/v1/pagos/mercadopago/preferencia \
  -H 'Content-Type: application/json' -d '{"pedidoId":1}'
# → {"pedidoId":1,"pagoId":1,"modo":"simulado","url":"/pago/simulado/SIM-...","monto":...}

# 3. Aprobar en el simulador
curl -s -X POST localhost:8080/api/v1/pagos/simulado/SIM-.../resolver \
  -H 'Content-Type: application/json' -d '{"resultado":"aprobado"}'
```

## 4. Flujo del webhook

1. Valida `x-signature` (`ts` + `v1`): HMAC-SHA256 de
   `id:<data.id>;request-id:<x-request-id>;ts:<ts>;` con el secreto, comparado en
   tiempo constante. Sin secreto configurado, rechaza (falla cerrado) → `401`.
2. Solo procesa `type=payment`; otros eventos responden `200` sin efecto.
3. Consulta el pago real (`GET /v1/payments/{id}`) y exige moneda `CLP`.
4. Busca el pedido por `external_reference` y exige `transaction_amount` ==
   `pedido.total` (tolerancia 0).
5. Ubica el intento de pago: por payment id, o (primera notificación) el último
   intento `mercadopago` pendiente del pedido; guarda el payment id en
   `pago.referencia_externa` (único: nunca se reutiliza en otro pedido).
6. Aplica el estado:

| Mercado Pago | Pago | Pedido | Efecto |
| --- | --- | --- | --- |
| `approved` | `aprobado` | `pagado` | descuenta stock, boleta tras el commit |
| `rejected`, `cancelled` | `rechazado` | `pendiente` | permite reintentar con un pago nuevo |
| `pending`, `in_process`... | `pendiente` | `pendiente` | nada |
| `refunded`, `charged_back` | `reembolsado` | `cancelado` | repone stock |

Responde `200` aunque no haya cambios (evita reintentos infinitos). Casos
descartados (monto distinto, `external_reference` inválido, payment id de otro
pedido, pago desconocido en Mercado Pago) también responden `200` con
`procesado:false` y quedan en el log. Si Mercado Pago no responde → `502` y
Mercado Pago reintenta.

## 5. Decisiones

- **Pago rechazado**: el pedido queda `pendiente` y el pago `rechazado`. No se
  agregó `rechazado` a `pedido.estado` (V4 no toca ese CHECK).
- **Stock insuficiente al aprobar**: la transacción de aprobación se revierte
  completa; en otra transacción el pago queda `rechazado` (con el resumen "sin
  stock al aprobar") y el pedido `cancelado`. Si el pago fue real, el log registra
  `REEMBOLSAR MANUALMENTE`: el reembolso se hace desde el panel de Mercado Pago, porque
  el pago no quedó `aprobado` en la base.
- **Stock**: `UPDATE ... SET stock = stock - :n WHERE id = :id AND stock >= :n`
  (con `versioned`, para que una edición de perfume con datos viejos no pise el
  stock). Nunca queda negativo. `pago.stock_descontado` evita descontar dos veces.
- **Boleta**: sale una vez por pago aprobado, después del commit
  (`PagoAprobadoEvent` + `AFTER_COMMIT`). Un fallo de SMTP se registra y no
  revierte nada. Además se mantiene la boleta que `POST /pedidos` ya envía al
  crear el pedido (estado `pendiente`).
- **`payload_resumen`** es `VARCHAR(500)` con un resumen corto
  (`status`, `detail`, método), no JSON: evita diferencias de mapeo MySQL/H2 y
  no guarda datos personales ni de tarjeta.
- **V4** no recrea `idx_pago_pedido`: ya existe desde V1 (el prompt original lo
  habría duplicado y la migración habría fallado).
- **Invitados**: `GET /pagos/pedido/{id}` exige sesión. Un invitado no puede
  consultarlo; la pantalla de éxito usa la respuesta del simulador o el correo.
  Pendiente de decisión si se quiere un endpoint público con token de pedido.

## 6. Cómo probar

### Local, modo simulado

1. `MERCADOPAGO_MODO=simulado` (o sin definir).
2. Crear un pedido, crear el pago, abrir `/pago/simulado/<token>` en el frontend
   (o usar los `curl` anteriores) y elegir aprobar / rechazar / pendiente.
3. Verificar en MySQL: `pago.estado`, `pedido.estado`, `perfume.stock`; la boleta
   en Mailpit (`http://localhost:8025`).

### Sandbox

1. Panel de Mercado Pago → Tus integraciones → crear aplicación → credenciales de
   **prueba** (`TEST-...`). Crear usuarios de prueba (vendedor y comprador).
2. Exponer el backend con un túnel HTTPS y configurar
   `MERCADOPAGO_NOTIFICATION_URL=https://<túnel>/api/v1/pagos/webhook`.
3. En Webhooks de la aplicación: misma URL, evento **Pagos**; copiar la clave
   secreta a `MERCADOPAGO_WEBHOOK_SECRET`.
4. `MERCADOPAGO_MODO=sandbox`, `MERCADOPAGO_ACCESS_TOKEN=TEST-...`.
5. Pagar con el usuario comprador de prueba y una tarjeta de prueba de Mercado
   Pago. Confirmar que llegó el webhook y que el pedido pasó a `pagado`.

## 7. Checklist de producción

- [ ] Credenciales `APP_USR-...` solo en variables de entorno del servidor.
- [ ] `MERCADOPAGO_MODO=produccion` (el simulador queda deshabilitado: 404).
- [ ] `MERCADOPAGO_NOTIFICATION_URL` HTTPS y webhook configurado en el panel.
- [ ] `MERCADOPAGO_WEBHOOK_SECRET` del webhook de **producción**.
- [ ] `back_urls` HTTPS del dominio real (activa `auto_return`).
- [ ] Probar un pago real de monto bajo y su reembolso.
- [ ] Ningún token ni firma en logs, repositorio, Swagger o frontend.
- [ ] Swagger desactivado (perfil `prod` ya lo hace).
