# Despliegue — local y producción

Guía completa para levantar el backend en un equipo de desarrollo y para
publicarlo en un servidor con Docker. Incluye el login con Google, el checkout y
el envío de la boleta por correo.

- Para Railway hay una guía específica: [`despliegue-railway.md`](despliegue-railway.md).
- El modelo de datos está en [`modelo/mer.md`](modelo/mer.md).

---

## 1. Arquitectura

```text
Navegador / frontend React
        │
        │ 1. Google Identity Services entrega un ID token (JWT de Google)
        ├──────────────► POST /api/v1/auth/google
        │                        │
        │                        └─ el backend valida la firma con las claves públicas de Google
        │
        ├──────────────► POST /api/v1/pedidos
        │                        │
        │                        ├─ guarda pedido + pedido_item
        │                        └─ publica PedidoCreadoEvent
        │                                  │
        │                                  └─ después del commit envía la boleta por SMTP
        │
        └──────────────► correo del cliente (boleta en HTML y texto)
```

Piezas externas:

| Pieza | Local | Producción |
| --- | --- | --- |
| Base de datos | MySQL 8.4 en Docker, puerto `3307` | MySQL 8.4 en Docker o un servicio administrado |
| Correo | Mailpit (captura, no envía) | SMTP real (Gmail, Brevo, Mailgun, SES, etc.) |
| Google | Cliente OAuth de prueba | Cliente OAuth con el dominio real |
| TLS | No hace falta (`http://localhost`) | Proxy inverso con HTTPS (Caddy o Nginx) |

La boleta es un **comprobante de compra por correo**, no una boleta o factura
tributaria electrónica. La facturación electrónica queda fuera del alcance del
proyecto.

---

## 2. Requisitos

Local:

- JDK 21.
- Docker con Docker Compose.
- Una cuenta de Google Cloud (para el Client ID).
- Opcional: Node.js si vas a probar el frontend.

Producción:

- Servidor Linux con Docker y Docker Compose.
- Dominio con registro DNS apuntando al servidor.
- Puerto 80 y 443 abiertos.
- Un proveedor SMTP con credenciales.
- Un cliente OAuth de Google para el dominio público.

---

## 3. Variables de entorno

El backend **no lee `.env` por sí solo**: los scripts de desarrollo lo cargan y
Docker Compose lo usa para sustituir `${...}`. En producción conviene dejar el
`.env` junto al `docker-compose.prod.yml`, fuera de Git.

| Variable | Obligatoria | Uso |
| --- | --- | --- |
| `DB_PASSWORD` | Sí | Clave de root de MySQL del contenedor. |
| `MIGRATOR_PASSWORD` | Sí | Clave del usuario que aplica Flyway. |
| `APP_DB_PASSWORD` | Sí | Clave del usuario con el que corre la app. |
| `DB_URL` | Sí | `jdbc:mysql://localhost:3307/agenciaproyecta` en local. |
| `DB_USER` | Sí | `root` en local; `agenciaproyecta_app` en el contenedor. |
| `JWT_SECRET` | Sí | Firma de los JWT propios; mínimo 32 bytes. |
| `GOOGLE_CLIENT_ID` | Sí | Client ID público de Google Cloud, termina en `.apps.googleusercontent.com`. |
| `ADMIN_EMAIL` | Recomendada | Correo del primer administrador. |
| `ADMIN_PASSWORD` | Recomendada | Clave del primer administrador (8 a 72 caracteres). |
| `ADMIN_RUN`, `ADMIN_RUN_DV` | Recomendadas | RUN del administrador, separado en cuerpo y DV. |
| `ADMIN_NOMBRE`, `ADMIN_APELLIDOS` | Recomendadas | Nombre del administrador. |
| `ADMIN_FECHA_NACIMIENTO` | Recomendada | `AAAA-MM-DD`. |
| `ADMIN_DIRECCION`, `ADMIN_TELEFONO`, `ADMIN_COMUNA` | Recomendadas | Datos de contacto del administrador. |
| `MAIL_HOST` | Sí para la boleta | `localhost` con Mailpit; host real en producción. |
| `MAIL_PORT` | Sí para la boleta | `1025` con Mailpit; `587` (STARTTLS) en producción. |
| `MAIL_USER` | Según proveedor | Usuario SMTP. Vacío con Mailpit. |
| `MAIL_PASSWORD` | Según proveedor | Clave o app password del SMTP. |
| `MAIL_SMTP_AUTH` | Según proveedor | `false` con Mailpit; `true` con un SMTP real. |
| `MAIL_STARTTLS` | Según proveedor | `false` con Mailpit; `true` con un SMTP real en el puerto 587. |
| `MAIL_FROM` | Sí para la boleta | Remitente visible de la boleta. |
| `MAIL_FROM_NAME` | No | Nombre visible del remitente. |
| `CORS_ORIGINS` | Sí | Origen exacto del frontend, con esquema. |
| `UPLOADS_DIR` | No | Carpeta de imágenes; por defecto `./uploads`. |
| `UPLOADS_HOST_DIR` | No | Carpeta del host montada en el contenedor. |

Genera los secretos con:

```bash
openssl rand -hex 32
```

No dejes valores `CAMBIAR` ni el placeholder de `JWT_SECRET`: el arranque falla
a propósito. `GOOGLE_CLIENT_ID` también es obligatoria: sin ella la app no
arranca.

---

## 4. Google Cloud

El flujo replica el de TecnoFactory: el frontend obtiene un **ID token** con
Google Identity Services y el backend lo valida contra las claves públicas de
Google (JWKS). No hay redirección OAuth2 ni se guarda un Client Secret.

1. Entra a <https://console.cloud.google.com/> y crea un proyecto (o elige uno).
2. Ve a **APIs y servicios → Pantalla de consentimiento de OAuth**.
   - Tipo de usuario: **Externo**.
   - Nombre de la app, correo de soporte y correo del desarrollador.
   - Ámbitos: `openid`, `email` y `profile`.
   - Mientras la app esté en modo **Prueba**, agrega como usuarios de prueba las
     cuentas de Google que usarás para validar.
3. Ve a **APIs y servicios → Credenciales → Crear credenciales → ID de cliente
   de OAuth**.
   - Tipo de aplicación: **Aplicación web**.
   - Orígenes JavaScript autorizados:
     - Local: `http://localhost:5173` (o el puerto real del frontend).
     - Producción: `https://TU-DOMINIO.cl`.
   - No necesitas URI de redirección para este flujo.
4. Copia el **Client ID**. No copies el Client Secret: este flujo no lo usa.
5. Pega el Client ID en:
   - Backend: `GOOGLE_CLIENT_ID`.
   - Frontend: la variable con la que inicializas Google Identity Services
     (por ejemplo `VITE_GOOGLE_CLIENT_ID`).

Flujo de la API:

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/v1/auth/google` | `200` con JWT si la cuenta ya existe; `202` con un token temporal si es nueva; `409` si el correo ya tiene contraseña. |
| `POST` | `/api/v1/auth/google/completar` | `201` con JWT; crea la cuenta con el token temporal y los datos que Google no entrega (RUN, dirección, etc.). |
| `POST` | `/api/v1/auth/google/vincular` | `204`; vincula Google a la cuenta autenticada. Exige que el correo coincida. |

Reglas del flujo:

- `google_id` es único y se guarda en `usuario`.
- Una cuenta creada solo con Google queda con `password_hash = NULL`; no puede
  iniciar sesión con contraseña.
- Si el correo ya tiene una cuenta con contraseña, no se vincula automáticamente:
  el usuario debe iniciar sesión y llamar a `/google/vincular`.
- Una cuenta desactivada recibe el mismo `401` que un login fallido.

---

## 5. Despliegue local paso a paso

### 5.1 Preparar el proyecto

```bash
git clone <URL-DEL-REPOSITORIO>
cd AgenciaProyecta_backend
cp .env.example .env
```

Edita `.env` y completa como mínimo:

```dotenv
DB_PASSWORD=una-clave-de-desarrollo
MIGRATOR_PASSWORD=otra-clave
APP_DB_PASSWORD=otra-clave-mas
JWT_SECRET=<openssl rand -hex 32>
GOOGLE_CLIENT_ID=1234567890-abc.apps.googleusercontent.com
ADMIN_EMAIL=admin@agenciaproyecta.cl
ADMIN_PASSWORD=UnaClaveSegura123
```

Para el correo local deja los valores de Mailpit:

```dotenv
MAIL_HOST=localhost
MAIL_PORT=1025
MAIL_USER=
MAIL_PASSWORD=
MAIL_SMTP_AUTH=false
MAIL_STARTTLS=false
MAIL_FROM=no-responder@agenciaproyecta.cl
MAIL_FROM_NAME=Agencia Proyecta
```

### 5.2 Levantar MySQL, Mailpit y el backend

```bash
./scripts/dev.sh          # Linux / macOS
.\scripts\dev.ps1         # Windows
```

El script:

1. Carga `.env`.
2. Verifica que no queden valores de ejemplo y que `GOOGLE_CLIENT_ID` sea válido.
3. Levanta MySQL (puerto `3307`) y Mailpit (SMTP `1025`, web `8025`).
4. Arranca Spring Boot con el perfil `local`.

Servicios:

| Servicio | URL |
| --- | --- |
| API | `http://localhost:8080/api/v1` |
| Swagger | `http://localhost:8080/swagger-ui.html` |
| Salud | `http://localhost:8080/actuator/health` |
| Mailpit | `http://localhost:8025` |
| MySQL | `localhost:3307` |

Flyway aplica `V1`, `V2` y `V3` al primer arranque. Si definiste `ADMIN_*`, se
crea el administrador inicial.

### 5.3 Publicar un perfume para probar el checkout

Los 104 perfumes del seed son borradores (`ml = 0`, `precio = NULL`,
`activo = false`). El checkout rechaza un perfume que no esté a la venta. Para
probar el flujo publica uno:

```bash
docker compose exec db mysql -uroot -p agenciaproyecta
```

Dentro de MySQL:

```sql
UPDATE perfume
SET ml = 100, precio = 19990.00, stock = 10, activo = 1, moneda = 'CLP'
WHERE codigo = 'PERF-001';

SELECT id, codigo, nombre, ml, precio, stock, activo
FROM perfume
WHERE codigo = 'PERF-001';
```

Anota el `id`; lo usarás en el checkout. No inventes precios para los demás
borradores: cada perfume debe completarse con sus datos reales.

### 5.4 Probar el login con Google

Con el frontend, el botón de Google Identity Services entrega un
`credential` (ID token). Para una prueba manual mínima puedes usar una página
HTML con el mismo Client ID:

```html
<script src="https://accounts.google.com/gsi/client" async></script>

<div id="g_id_onload"
     data-client_id="TU-CLIENT-ID.apps.googleusercontent.com"
     data-callback="onGoogle"></div>
<div class="g_id_signin" data-type="standard"></div>

<script>
  function onGoogle(respuesta) {
    fetch("http://localhost:8080/api/v1/auth/google", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ credential: respuesta.credential })
    })
      .then((r) => r.json().then((datos) => ({ estado: r.status, datos })))
      .then(console.log);
  }
</script>
```

Casos esperados:

- Cuenta nueva: `202` con `requiereCompletarPerfil: true` y `registroToken`.
- Cuenta ya vinculada: `200` con `token`, `tipo`, `correo` y `rol`.
- Cuenta con contraseña y sin Google: `409`; inicia sesión con contraseña y
  llama a `/api/v1/auth/google/vincular`.

Completar el perfil de una cuenta nueva:

```bash
curl -sS -X POST http://localhost:8080/api/v1/auth/google/completar \
  -H 'Content-Type: application/json' \
  -d '{
    "registroToken": "TOKEN-TEMPORAL-DEL-202",
    "run": "123456785",
    "nombre": "Ana",
    "apellidos": "Pérez",
    "fechaNacimiento": "1990-05-20",
    "direccion": "Calle 1",
    "telefono": "+56912345678",
    "idComuna": 13101
  }'
```

### 5.5 Probar el checkout y la boleta

```bash
curl -sS -X POST http://localhost:8080/api/v1/pedidos \
  -H 'Content-Type: application/json' \
  -d '{
    "items": [{ "perfumeId": 1, "cantidad": 2 }],
    "nombreContacto": "Ana Pérez",
    "correoContacto": "ana@correo.cl",
    "telefonoContacto": "+56912345678",
    "direccionEntrega": "Calle 1",
    "idComuna": 13101
  }'
```

La respuesta `201` incluye `id`, `estado`, `subtotal`, `descuento`, `total`,
`correoContacto` y `createdAt`. La boleta se envía **después del commit** al
`correoContacto`, no al correo de la cuenta.

Abre <http://localhost:8025> y revisa el mensaje. Si el SMTP falla:

- El pedido **no se revierte**.
- El error queda en los logs.
- Un administrador o vendedor puede reenviar la boleta.

```bash
# 1. Token de administrador
TOKEN=$(curl -sS -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"correo":"admin@agenciaproyecta.cl","clave":"UnaClaveSegura123"}' \
  | jq -r '.token')

# 2. Reenviar la boleta del pedido 1
curl -sS -X POST http://localhost:8080/api/v1/pedidos/1/boleta \
  -H "Authorization: Bearer $TOKEN"
```

El reenvío responde `200`; si el SMTP falla responde `502`. El checkout público
no descuenta stock: la regla del proyecto indica descontarlo al aprobar el pago.

### 5.6 Detener el entorno

```bash
docker compose stop db mailpit
# o elimina también los contenedores (los datos de MySQL se conservan en el volumen)
docker compose down
```

Para borrar también la base local:

```bash
docker compose down -v
```

---

## 6. Despliegue en producción paso a paso

### 6.1 Preparar el servidor

1. Crea un servidor Linux (VPS) con Docker y Docker Compose.
2. Configura el DNS: un registro `A` (y `AAAA` si usas IPv6) del dominio o
   subdominio apunta a la IP del servidor.
3. Abre solo `22`, `80` y `443`. No expongas MySQL (`3306`) ni el puerto de la
   app (`8081`).
4. Instala Caddy o Nginx para terminar TLS. Caddy es la opción más corta porque
   obtiene y renueva el certificado automáticamente.

### 6.2 Obtener el proyecto y el `.env`

```bash
git clone <URL-DEL-REPOSITORIO>
cd AgenciaProyecta_backend
cp .env.example .env
```

Completa `.env` con secretos reales. Ejemplo de producción:

```dotenv
SPRING_PROFILES_ACTIVE=prod

DB_PASSWORD=<clave-root-larga>
MIGRATOR_PASSWORD=<clave-migrator-larga>
APP_DB_PASSWORD=<clave-app-larga>
JWT_SECRET=<openssl rand -hex 32>
GOOGLE_CLIENT_ID=1234567890-abc.apps.googleusercontent.com
CORS_ORIGINS=https://agenciaproyecta.cl
UPLOADS_DIR=/app/uploads
UPLOADS_HOST_DIR=/srv/agenciaproyecta/uploads

ADMIN_EMAIL=admin@agenciaproyecta.cl
ADMIN_PASSWORD=<clave-real-de-8-a-72-caracteres>
ADMIN_RUN=11111111
ADMIN_RUN_DV=1
ADMIN_NOMBRE=Administrador
ADMIN_APELLIDOS=AgenciaProyecta
ADMIN_FECHA_NACIMIENTO=2000-01-01
ADMIN_DIRECCION=<direccion-real>
ADMIN_TELEFONO=+56900000000
ADMIN_COMUNA=13101

MAIL_HOST=smtp.brevo.com
MAIL_PORT=587
MAIL_USER=<usuario-smtp>
MAIL_PASSWORD=<clave-smtp>
MAIL_SMTP_AUTH=true
MAIL_STARTTLS=true
MAIL_FROM=no-responder@agenciaproyecta.cl
MAIL_FROM_NAME=Agencia Proyecta
```

Notas:

- `UPLOADS_HOST_DIR` debe existir y pertenecer al uid `1000`, que es el usuario
  `app` dentro del contenedor:
  ```bash
  sudo mkdir -p /srv/agenciaproyecta/uploads
  sudo chown -R 1000:1000 /srv/agenciaproyecta/uploads
  ```
- `ADMIN_*` solo se usa al crear el primer administrador. Si no defines
  `ADMIN_EMAIL` y `ADMIN_PASSWORD`, el arranque continúa sin crearlo.
- Usa un Client ID de producción (o agrega el dominio a los orígenes
  autorizados del cliente existente).

### 6.3 Configurar el correo real

El SMTP de Mailpit solo sirve en local. En producción elige un proveedor y
define `MAIL_*`:

| Proveedor | `MAIL_HOST` | `MAIL_PORT` | Notas |
| --- | --- | --- | --- |
| Gmail | `smtp.gmail.com` | `587` | Requiere verificación en dos pasos y una **app password**; no uses la clave normal de la cuenta. |
| Brevo | `smtp-relay.brevo.com` | `587` | Usa el usuario SMTP y la clave SMTP del panel. |
| Mailgun | `smtp.mailgun.org` | `587` | Usuario `postmaster@TU-DOMINIO` y la clave SMTP. |
| Amazon SES | `email-smtp.<region>.amazonaws.com` | `587` | Credenciales SMTP de SES; verifica el dominio y sal del sandbox. |
| Mailpit | `localhost` | `1025` | Solo local; no entrega correos a Internet. |

Con un proveedor real usa `MAIL_SMTP_AUTH=true` y `MAIL_STARTTLS=true`.
`MAIL_FROM` debe ser una dirección autorizada por el proveedor. Configura SPF y
DKIM en el DNS del dominio para reducir la probabilidad de que la boleta caiga
en spam.

El healthcheck (`/actuator/health`) **no depende del correo**: el chequeo de
Mail está desactivado a propósito. Un SMTP caído no tumba la aplicación; solo
hace fallar el envío de la boleta, que puede reintentarse.

### 6.4 Configurar Google en producción

1. En Google Cloud, agrega `https://TU-DOMINIO.cl` a **Orígenes JavaScript
   autorizados** del cliente OAuth.
2. Si la app deja de estar en modo Prueba, publica la pantalla de consentimiento
   y completa la verificación que Google solicite.
3. Define el mismo Client ID en el frontend y en `GOOGLE_CLIENT_ID`.
4. Si usas un dominio distinto para el frontend (por ejemplo
   `https://www.TU-DOMINIO.cl`), agrégalo también como origen autorizado y en
   `CORS_ORIGINS`.

### 6.5 Levantar los contenedores

```bash
docker compose -f docker-compose.prod.yml up -d --build --wait --wait-timeout 900
```

Comandos de control:

```bash
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f backend
docker compose -f docker-compose.prod.yml logs -f db
```

La API queda publicada en `127.0.0.1:8081` del host. MySQL no se expone fuera de
la red de Compose. Flyway aplica las migraciones pendientes (`V1`, `V2`, `V3`).

### 6.6 Proxy inverso con HTTPS

Con Caddy, edita `/etc/caddy/Caddyfile`:

```caddyfile
agenciaproyecta.cl {
    encode gzip
    reverse_proxy 127.0.0.1:8081
}
```

```bash
sudo systemctl reload caddy
```

Con Nginx, un bloque mínimo sería:

```nginx
server {
    listen 443 ssl;
    server_name agenciaproyecta.cl;

    ssl_certificate     /etc/letsencrypt/live/agenciaproyecta.cl/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/agenciaproyecta.cl/privkey.pem;

    location / {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```

La app ya usa `forward-headers-strategy: framework`, así que respeta
`X-Forwarded-*` para generar enlaces y redirecciones con HTTPS.

### 6.7 Verificar el despliegue

```bash
# Salud
curl -fsS https://TU-DOMINIO.cl/actuator/health
# {"status":"UP"}

# Login del administrador
curl -sS -X POST https://TU-DOMINIO.cl/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"correo":"admin@agenciaproyecta.cl","clave":"TU_CLAVE"}'

# Checkout (usa el id de un perfume publicado)
curl -sS -X POST https://TU-DOMINIO.cl/api/v1/pedidos \
  -H 'Content-Type: application/json' \
  -d '{
    "items": [{ "perfumeId": 1, "cantidad": 1 }],
    "nombreContacto": "Prueba Producción",
    "correoContacto": "tu-correo@dominio.cl",
    "telefonoContacto": "+56912345678",
    "direccionEntrega": "Calle 1",
    "idComuna": 13101
  }'
```

Comprueba:

1. El correo de la boleta llegó a `correoContacto` (revisa spam la primera vez).
2. El login con Google devuelve `200` o `202` según la cuenta.
3. El reenvío de boleta funciona con un token de administrador o vendedor.
4. Los logs no muestran errores de SMTP ni de Flyway.

### 6.8 Actualizaciones y respaldo

```bash
git pull
docker compose -f docker-compose.prod.yml up -d --build --wait --wait-timeout 900
```

- Flyway aplica solo las migraciones nuevas.
- La base y los uploads se conservan en el volumen de MySQL y en
  `UPLOADS_HOST_DIR`.
- Antes de una migración riesgosa, respalda la base:
  ```bash
  docker compose -f docker-compose.prod.yml exec -T db \
    mysqldump -uroot -p"$DB_PASSWORD" agenciaproyecta > respaldo.sql
  ```

---

## 7. Problemas frecuentes

| Síntoma | Causa probable | Solución |
| --- | --- | --- |
| La app no arranca: `GOOGLE_CLIENT_ID es obligatoria` | Falta la variable | Agrégala al `.env` y reinicia. |
| La app no arranca: `JWT_SECRET debe tener al menos 32 bytes` | Secreto corto | Genera uno con `openssl rand -hex 32`. |
| `403` al login con Google | El origen del frontend no está autorizado | Agrega el origen exacto en Google Cloud y revisa `CORS_ORIGINS`. |
| `401` al login con Google | Token vencido, correo no verificado o cuenta desactivada | Vuelve a iniciar sesión; revisa que la cuenta esté activa. |
| `409` al login con Google | El correo ya existe con contraseña | Inicia sesión con contraseña y usa `/auth/google/vincular`. |
| El checkout responde `409` | Perfume inactivo, sin precio, sin `ml` o sin stock | Publica el perfume con `precio`, `ml`, `stock` y `activo = 1`. |
| El pedido se crea pero no llega la boleta | SMTP mal configurado o proveedor caído | Revisa los logs y reenvía con `POST /api/v1/pedidos/{id}/boleta`. |
| `502` al reenviar la boleta | El SMTP rechazó el envío | Verifica host, puerto, usuario, clave y remitente autorizado. |
| Mailpit no muestra correos | La app apunta a otro host/puerto | Usa `MAIL_HOST=localhost` y `MAIL_PORT=1025`. |
| `Communications link failure` | MySQL no está listo o `DB_URL` es incorrecto | Espera el healthcheck de `db` y revisa la URL. |
| Las imágenes desaparecen tras un redeploy | No hay volumen montado | Define `UPLOADS_HOST_DIR` y vuelve a levantar. |

---

## 8. Lista de verificación

Local:

- [ ] `.env` completo y sin valores `CAMBIAR`.
- [ ] `GOOGLE_CLIENT_ID` real y origen local autorizado en Google Cloud.
- [ ] `./scripts/dev.sh` levanta MySQL, Mailpit y la app.
- [ ] `/actuator/health` responde `UP`.
- [ ] Al menos un perfume publicado para probar el checkout.
- [ ] La boleta aparece en Mailpit con el correo de contacto.
- [ ] El reenvío de boleta funciona con administrador o vendedor.

Producción:

- [ ] DNS apunta al servidor y HTTPS funciona.
- [ ] `.env` con secretos reales y permisos restringidos (`chmod 600`).
- [ ] `GOOGLE_CLIENT_ID` y origen de producción autorizados.
- [ ] SMTP real probado y `MAIL_FROM` autorizado.
- [ ] SPF y DKIM configurados.
- [ ] MySQL y el puerto 8081 no están expuestos a Internet.
- [ ] Flyway aplicó `V1`, `V2` y `V3`.
- [ ] Administrador inicial creado y login verificado.
- [ ] Checkout y boleta verificados con un correo real.
- [ ] Respaldo de la base y de `UPLOADS_HOST_DIR` programado.

---

## Mercado Pago (variables, túnel y webhook)

Variables en `.env`: `MERCADOPAGO_MODO` (`simulado` por defecto), `MERCADOPAGO_ACCESS_TOKEN`,
`MERCADOPAGO_WEBHOOK_SECRET`, `MERCADOPAGO_NOTIFICATION_URL` y las `MERCADOPAGO_BACK_URL_*`.
Para probar el webhook en local hace falta un túnel HTTPS hacia el puerto 8080 y registrar
`https://<túnel>/api/v1/pagos/webhook` en el panel de Mercado Pago. En `produccion` la app no
arranca sin access token, sin secreto de webhook o con una URL de notificación que no sea HTTPS.
Guía completa: [`mercadopago.md`](mercadopago.md).
