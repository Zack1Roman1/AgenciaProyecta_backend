# Despliegue en Railway

Guía para publicar el backend y una base MySQL administrada en
[Railway](https://railway.com). El despliegue usa el `Dockerfile` del
repositorio y las migraciones de Flyway se aplican solas al arrancar.

Para el detalle general de variables y del flujo local/producción, consulta
[`despliegue.md`](despliegue.md). Para la integración de pagos, revisa
[`mercadopago.md`](mercadopago.md).

## Arquitectura

```text
Railway project
├── backend        Servicio con Dockerfile (Spring Boot, perfil prod)
│   └── volumen    /app/uploads  ← imágenes subidas
├── MySQL          Plugin de base de datos (red privada)
└── SMTP externo   Proveedor de correo (Gmail, Brevo, Mailgun, SES, …)
```

- El contenedor escucha en `$PORT`; Railway lo inyecta y el healthcheck usa
  `/actuator/health`.
- `SPRING_PROFILES_ACTIVE=prod` ya viene definido en el `Dockerfile`.
- La base no se expone a Internet: el backend la alcanza por la red privada.
- Railway no incluye un SMTP de desarrollo: la boleta necesita un proveedor real
  o un servidor SMTP accesible desde Internet.
- `railway.json` fija el builder Dockerfile, el healthcheck y la política de
  reinicio.
- El healthcheck no depende del correo (`management.health.mail.enabled: false`).
- Flyway aplica automáticamente `V1` a `V5` (esquema, datos, auth Google, Mercado Pago, imágenes de producto).

## 1. Subir el repositorio

```bash
git push origin main
```

Railway despliega desde GitHub. Si el repositorio es privado, autoriza la
GitHub App de Railway durante la creación del proyecto.

## 2. Crear el proyecto y la base

1. En Railway: **New Project → Deploy from GitHub repo** y elige este
   repositorio. Railway detecta `railway.json` y construye con el `Dockerfile`.
2. En el mismo proyecto: **New → Database → MySQL**.
3. Espera a que el servicio MySQL quede disponible.

No conectes la base por el puerto público salvo que necesites inspeccionarla
desde tu equipo; para el backend basta la red privada.

## 3. Variables del servicio backend

En **backend → Variables**, agrega las siguientes. Las referencias
`${{MySQL.MYSQL*}}` se resuelven solas y evitan copiar credenciales a mano
(ajusta `MySQL` si renombraste el servicio de base de datos).

| Variable | Valor |
| --- | --- |
| `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?sslMode=DISABLED&allowPublicKeyRetrieval=true` |
| `DB_USER` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `JWT_SECRET` | `openssl rand -hex 32` (mínimo 32 bytes) |
| `GOOGLE_CLIENT_ID` | Client ID público de Google Cloud (termina en `.apps.googleusercontent.com`) |
| `CORS_ORIGINS` | Dominio del frontend, por ejemplo `https://agenciaproyecta.cl` |
| `UPLOADS_DIR` | `/app/uploads` |
| `MAIL_PROVIDER` | `mailgun` (API HTTPS). Railway Free/Trial/Hobby bloquea el SMTP saliente; usa `smtp` solo en Pro |
| `MAILGUN_API_KEY` | Sending key del dominio (Mailgun → Domain settings → Sending keys) |
| `MAILGUN_DOMAIN` | Dominio de Mailgun (el sandbox `sandboxXXXX.mailgun.org` o uno propio verificado) |
| `MAILGUN_BASE_URL` | `https://api.mailgun.net` (región EU: `https://api.eu.mailgun.net`) |
| `MAIL_FROM` | Remitente del dominio de Mailgun (en el sandbox: `postmaster@sandboxXXXX.mailgun.org`) |
| `MAIL_FROM_NAME` | `Agencia Proyecta` |
| `ADMIN_EMAIL` | Correo del administrador inicial |
| `ADMIN_PASSWORD` | Clave real de 8 a 72 caracteres |
| `ADMIN_RUN` | Cuerpo del RUN, sin DV (por ejemplo `11111111`) |
| `ADMIN_RUN_DV` | Dígito verificador |
| `ADMIN_NOMBRE` | Nombre |
| `ADMIN_APELLIDOS` | Apellidos |
| `ADMIN_FECHA_NACIMIENTO` | `AAAA-MM-DD` |
| `ADMIN_DIRECCION` | Dirección real |
| `ADMIN_TELEFONO` | Teléfono con formato `+569...` |
| `ADMIN_COMUNA` | Código de comuna (por ejemplo `13101`) |

Variables de Mercado Pago (opcionales para demo; necesarias para cobro real):

| Variable | Valor |
| --- | --- |
| `MERCADOPAGO_MODO` | `simulado` (default, sin credenciales), `sandbox` (TEST) o `produccion` (APP_USR) |
| `MERCADOPAGO_ACCESS_TOKEN` | Token privado de Mercado Pago (solo backend; requerido en sandbox/produccion) |
| `MERCADOPAGO_PUBLIC_KEY` | Public key (referencia) |
| `MERCADOPAGO_WEBHOOK_SECRET` | Secreto de firma del webhook (requerido en sandbox/produccion) |
| `MERCADOPAGO_NOTIFICATION_URL` | URL pública HTTPS del webhook, ej. `https://TU-DOMINIO.up.railway.app/api/v1/pagos/webhook` |
| `MERCADOPAGO_BACK_URL_EXITO` | URL frontend de retorno éxito |
| `MERCADOPAGO_BACK_URL_FALLA` | URL frontend de retorno falla |
| `MERCADOPAGO_BACK_URL_PENDIENTE` | URL frontend de retorno pendiente |

Notas:

- **No definas `PORT`**: lo inyecta Railway. La app usa `${PORT:8080}`.
- `FLYWAY_USER` y `FLYWAY_PASSWORD` son opcionales: si faltan, Flyway reutiliza
  `DB_USER` y `DB_PASSWORD`, que es lo habitual con el plugin de Railway.
- Si prefieres mínimo privilegio, crea un usuario aparte en MySQL para la app y
  otro para Flyway, y define `DB_USER`/`DB_PASSWORD` y
  `FLYWAY_USER`/`FLYWAY_PASSWORD` en consecuencia.
- `ADMIN_*` solo se usa al crear el primer administrador. Si no defines
  `ADMIN_EMAIL` y `ADMIN_PASSWORD`, el arranque continúa sin crearlo (se
  registra una advertencia). Si los defines, deben ser datos reales: el arranque
  falla con los valores de ejemplo de `.env.example`.
- Si el frontend aún no tiene dominio, usa el que Railway genere para el
  servicio web y actualiza `CORS_ORIGINS` después.
- `GOOGLE_CLIENT_ID` es obligatoria: sin ella la app no arranca.
- En producción no uses Mailpit. Configura `MAIL_PROVIDER=mailgun`; si el envío falla, el
  pedido se crea igual y la boleta puede reenviarse.
- Mercado Pago: en `simulado` funciona sin credenciales (flujo local/demo). En
  `sandbox`/`produccion` debes definir access token, webhook secret y
  `MERCADOPAGO_NOTIFICATION_URL` HTTPS pública; además registra esa URL en el
  panel de Mercado Pago. El webhook valida firma `x-signature`.

## 4. Configurar Google Cloud

1. En Google Cloud, agrega el dominio del frontend a **Orígenes JavaScript
   autorizados** del cliente OAuth. Por ejemplo
   `https://agenciaproyecta.cl` y el dominio de Railway si ahí vive el frontend.
2. Define el mismo Client ID en el frontend y en `GOOGLE_CLIENT_ID`.
3. El flujo usa el **ID token** que entrega Google Identity Services; no hay
   redirección OAuth2 ni Client Secret en el backend.
4. Si la app está en modo Prueba, agrega las cuentas que probarán el login. Para
   el público general, publica la pantalla de consentimiento.

Rutas del flujo:

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/v1/auth/google` | `200` con JWT, `202` con token temporal o `409` si el correo ya tiene contraseña |
| `POST` | `/api/v1/auth/google/completar` | `201` con JWT |
| `POST` | `/api/v1/auth/google/vincular` | `204`; exige sesión y el mismo correo |

## 5. Volumen para las imágenes

1. En **backend → Settings → Volumes → Add Volume**.
2. Monta el volumen en `/app/uploads`.

Sin volumen, los archivos subidos viven dentro del contenedor y se pierden en
cada redeploy. El `Dockerfile` ya crea `/app/uploads` con permisos para el
usuario `app` (uid 1000) y `UPLOADS_DIR` apunta ahí.

## 6. Dominio y primer despliegue

1. En **backend → Settings → Networking → Generate Domain**.
2. Railway ejecuta el deploy, espera el healthcheck y publica el dominio.
3. Verifica:

```bash
curl -fsS https://TU-DOMINIO.up.railway.app/actuator/health
# {"status":"UP"}
```

En los logs del primer arranque deberías ver las migraciones de Flyway
(`V1` a `V5`) y, si configuraste `ADMIN_*`, la creación del administrador.

## 7. Verificación rápida

```bash
# Salud
curl -fsS https://TU-DOMINIO.up.railway.app/actuator/health

# Login del administrador (ajusta correo y clave)
curl -sS -X POST https://TU-DOMINIO.up.railway.app/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"correo":"admin@agenciaproyecta.cl","clave":"TU_CLAVE"}'

# Cotizar/validar carrito (público, no crea pedido)
curl -sS -X POST https://TU-DOMINIO.up.railway.app/api/v1/pedidos/cotizar \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"perfumeId":1,"cantidad":1}]}'

# Checkout (el perfume debe estar publicado)
curl -sS -X POST https://TU-DOMINIO.up.railway.app/api/v1/pedidos \
  -H 'Content-Type: application/json' \
  -d '{
    "items": [{ "perfumeId": 1, "cantidad": 1 }],
    "nombreContacto": "Prueba Railway",
    "correoContacto": "tu-correo@dominio.cl",
    "telefonoContacto": "+56912345678",
    "direccionEntrega": "Calle 1",
    "idComuna": 13101
  }'

# Crear pago (Mercado Pago / simulador según MERCADOPAGO_MODO)
curl -sS -X POST https://TU-DOMINIO.up.railway.app/api/v1/pagos/mercadopago/preferencia \
  -H 'Content-Type: application/json' \
  -d '{"pedidoId":1}'

# Reenviar la boleta (requiere token de administrador o vendedor)
curl -sS -X POST https://TU-DOMINIO.up.railway.app/api/v1/pedidos/1/boleta \
  -H "Authorization: Bearer TU_TOKEN"
```

Comprueba que el correo llegue a `correoContacto` y que el login con Google
responda `200` o `202`. Swagger está desactivado en `prod`, así que la API no
publica su documentación en Railway. En modo `simulado`, la preferencia devuelve
`url` para aprobar/rechazar el pago manualmente.

## 8. Actualizaciones

Cada push a la rama conectada dispara un nuevo deploy. Flyway aplica solo las
migraciones pendientes; los datos y el volumen se conservan. Si una migración
falla, el healthcheck no pasa y Railway mantiene el deploy anterior según la
política de reinicio.

## 9. Solución de problemas

| Síntoma | Causa probable | Solución |
| --- | --- | --- |
| El deploy falla en el healthcheck | La app no arranca por una variable faltante o mal formada | Revisa los logs; `JWT_SECRET`, `DB_*`, `GOOGLE_CLIENT_ID` y `ADMIN_PASSWORD` deben ser válidos |
| `Communications link failure` | `DB_URL` mal armado o referencia de MySQL incorrecta | Comprueba `${{MySQL.MYSQLHOST}}` y el nombre real del servicio |
| `Public Key Retrieval is not allowed` | Falta `allowPublicKeyRetrieval=true` | Usa el `DB_URL` de la tabla |
| Las imágenes desaparecen tras un deploy | No hay volumen montado | Monta un volumen en `/app/uploads` |
| `CORS` bloquea al frontend | Origen distinto al declarado | Actualiza `CORS_ORIGINS` con el dominio exacto (esquema incluido) |
| `403` al login con Google | Origen del frontend no autorizado | Agrégalo en Google Cloud y revisa `CORS_ORIGINS` |
| `409` al login con Google | El correo ya existe con contraseña | Inicia sesión con contraseña y usa `/auth/google/vincular` |
| El pedido se crea pero no llega la boleta | Mailgun mal configurado o SMTP bloqueado | Revisa `MAIL_PROVIDER`, `MAILGUN_*`, los logs (el cuerpo de la respuesta de Mailgun explica el motivo) y reenvía con `POST /api/v1/pedidos/{id}/boleta` |
| `502` al reenviar la boleta | Mailgun rechazó el envío | Verifica la sending key, el dominio, que `MAIL_FROM` sea del dominio y, en el sandbox, que el destinatario esté autorizado |

## Alternativa por CLI

```bash
npm i -g @railway/cli
railway login
railway link          # selecciona el proyecto
railway up            # construye y despliega el directorio actual
```

El resto de la configuración (base, variables, volumen y dominio) se hace igual
desde el panel de Railway.
