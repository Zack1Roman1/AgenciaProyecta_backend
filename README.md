# Agencia Proyecta — Backend

API REST de Agencia Proyecta construida con Spring Boot: autenticación con
contraseña y con Google, usuarios, regiones y comunas, blogs, contacto, imágenes,
checkout y envío de la boleta por correo.

El catálogo está publicado: los 104 perfumes del seed quedan como una sola
presentación de 100 ml, activos y con precio (migraciones V10 y V14). Hay endpoints
públicos (listado con filtros, ficha por id o slug, vistas) y de gestión
(solo ADMINISTRADOR escribe; VENDEDOR es solo lectura). El contrato completo
está en [docs/CONTRATO_API.md](docs/CONTRATO_API.md).

## Stack

- Java 21 · Spring Boot 4.1.1 (Web MVC, Data JPA, Security, Validation)
- MySQL 8.4 · Flyway
- JWT (jjwt) · BCrypt
- Swagger / OpenAPI (solo en local)
- Docker y Docker Compose
- Tests con JUnit 5, MockMvc y H2 en memoria

## Alcance actual

| Módulo | Estado |
| --- | --- |
| Login con JWT y roles `ADMINISTRADOR`, `VENDEDOR`, `CLIENTE` | Activo |
| Login con Google mediante ID token y vinculación de cuentas | Activo |
| Registro, perfil, listado y gestión de usuarios | Activo |
| RUN chileno normalizado en un solo campo (cuerpo + DV) | Activo |
| Regiones y comunas de Chile (16 y 346) | Activo |
| Blogs con portada y galería de imágenes | Activo |
| Formulario de contacto (`mensaje_contacto`) | Activo |
| Subida y gestión de imágenes en volumen persistente | Activo |
| Esquema del catálogo: marcas, categorías, etiquetas, notas y perfumes | Activo |
| Seed de 104 perfumes como borradores (`ml = 0`, `activo = false`) | Activo |
| Checkout (`POST /api/v1/pedidos`) con boleta al correo de contacto | Activo |
| API pública y CRUD del catálogo | Fase posterior |
| Pago, descuento de stock y generador de catálogos | Solo esquema |

Fuera de alcance por ahora: Redis, carrito persistente, MercadoPago,
facturación electrónica tributaria y productos de tecnología. El correo de la
boleta es un comprobante de compra, no una boleta electrónica del SII.

El detalle del modelo está en [`docs/modelo/mer.md`](docs/modelo/mer.md) y
[`docs/modelo/mer.dbml`](docs/modelo/mer.dbml). El plan de implementación de la
API vive en [`docs/planes/plan-api-catalogo-ventas.md`](docs/planes/plan-api-catalogo-ventas.md).

## Requisitos

- JDK 21
- Docker (para MySQL y Mailpit local)
- Un archivo `.env` creado desde `.env.example`
- Un Client ID de Google Cloud (obligatorio para que arranque la app)

## Arranque local

```bash
cp .env.example .env      # completar DB_PASSWORD, MIGRATOR_PASSWORD, APP_DB_PASSWORD,
                          # JWT_SECRET, ADMIN_PASSWORD y GOOGLE_CLIENT_ID
./scripts/dev.sh          # Linux / macOS
.\scripts\dev.ps1         # Windows
```

El script levanta MySQL en el puerto **3307** (deja libre el 3306 para otra
instalación) y Mailpit en el **1025** (bandeja web en el **8025**), espera a que
la base esté `healthy` y arranca el backend con el perfil `local`.

- API: `http://localhost:8080/api/v1`
- Swagger: `http://localhost:8080/swagger-ui.html`
- Salud: `http://localhost:8080/actuator/health`
- Mailpit: `http://localhost:8025`

Los 104 perfumes del seed son borradores. Para probar el checkout hay que
publicar al menos uno con `ml`, `precio`, `stock` y `activo = true`.

## Endpoints principales

| Método | Ruta | Acceso |
| --- | --- | --- |
| `POST` | `/api/v1/auth/login` | Público |
| `POST` | `/api/v1/auth/google` | Público |
| `POST` | `/api/v1/auth/google/completar` | Público (token temporal) |
| `POST` | `/api/v1/auth/google/vincular` | Autenticado |
| `POST` | `/api/v1/usuarios` | Público (registro de cliente) |
| `GET/PUT` | `/api/v1/usuarios/me` | Autenticado |
| `PATCH` | `/api/v1/usuarios/me/desactivar` | Cliente |
| `GET` | `/api/v1/usuarios` | Administrador y vendedor |
| `POST` | `/api/v1/pedidos` | Público (checkout de invitados y clientes) |
| `POST` | `/api/v1/pedidos/{id}/boleta` | Administrador y vendedor |
| `GET` | `/api/v1/blogs`, `/api/v1/blogs/{id}` | Público |
| `GET` | `/api/v1/blogs/{id}/imagen(es)` | Público |
| `GET` | `/api/v1/blogs/gestion/**` | Administrador y vendedor |
| `POST/PUT/PATCH/DELETE` | `/api/v1/blogs/**` | Administrador y vendedor |
| `GET` | `/api/v1/imagenes/**` | Administrador y vendedor |
| `POST/PUT/DELETE` | `/api/v1/imagenes/**` | Administrador y vendedor |
| `POST` | `/api/v1/contactos` | Público |
| `GET` | `/api/v1/contactos/**` | Administrador |
| `GET` | `/uploads/**` | Público |

Cualquier ruta sin regla explícita queda denegada.

El login con Google recibe el **ID token** que entrega Google Identity Services
en el campo `credential`; el backend valida la firma con las claves públicas de
Google (JWKS) y no usa Client Secret. El checkout envía la boleta al
`correoContacto` del pedido, que puede ser distinto al correo de la cuenta.

## Pago con Mercado Pago

Checkout Pro con modo simulado para demos: `POST /api/v1/pagos/mercadopago/preferencia`
crea el pago de un pedido, el webhook firmado (`POST /api/v1/pagos/webhook`) o el
simulador (`POST /api/v1/pagos/simulado/{token}/resolver`) lo aprueban, y al aprobar
se descuenta el stock y se envía la boleta, una sola vez. Modos: `simulado`
(por defecto), `sandbox`, `produccion`. Detalle en [`docs/mercadopago.md`](docs/mercadopago.md).

## Estructura

```text
src/main/java/cl/agenciaproyecta/api/
├── config/       CORS, OpenAPI, validación de variables, admin inicial, uploads
├── controller/   Auth, Usuario, Blog, MensajeContacto, Imagen, Pedido
├── dto/          Request/Response, Google, pedidos y paginación
├── entity/       Usuario, Rol, Region, Comuna, Blog, BlogImagen, Imagen,
│                 MensajeContacto, Perfume, Pedido, PedidoItem
├── event/        Evento de pedido creado y listener de la boleta
├── exception/    Errores de negocio y manejador global
├── mapper/       Usuario, Blog, MensajeContacto
├── repository/   Spring Data JPA
├── security/     JWT, filtro, reglas de acceso, verificación de Google
├── service/      Lógica de negocio, archivos, Google, pedidos y boleta
├── util/         Roles y validación de claves
└── validation/   Validación y normalización del RUN chileno
```

## Documentación

```text
docs/
├── modelo/       MER canónico (DBML + Markdown) y diagrama
├── planes/       Plan de implementación de la API de catálogo y ventas
├── reglas/       Reglas de negocio del proyecto
├── despliegue.md          Guía local y producción
└── despliegue-railway.md  Detalle específico de Railway
```

El índice completo está en [`docs/README.md`](docs/README.md). La guía de
despliegue paso a paso (Google Cloud, Mailpit, SMTP real, HTTPS y verificación)
está en [`docs/despliegue.md`](docs/despliegue.md).

Las imágenes se guardan en `UPLOADS_DIR` (por defecto `./uploads`) y se sirven
por `/uploads/**`. En Docker se monta un volumen del host para que sobrevivan a
los despliegues.

## Base de datos y migraciones

Flyway vive en `src/main/resources/db/migration/`:

| Versión | Contenido |
| --- | --- |
| `V1__esquema_inicial.sql` | 24 tablas: usuarios, catálogo, ventas, blogs, contacto, catálogos y configuración |
| `V2__datos_iniciales.sql` | Roles, geografía, 9 categorías, 34 marcas, 57 etiquetas, 133 notas y 104 perfumes borradores |
| `V3__google_auth.sql` | `usuario.google_id` único y `password_hash` opcional para cuentas solo-Google |

El modelo aplicado elimina `coleccion`, `coleccion_item`, `producto`, `genero`
y `linea`. Cada perfume es una unidad vendible con su propio `ml`, SKU, stock y
precio. Las clasificaciones (hombre, mujer, juvenil, premium, familia,
descriptores) son etiquetas N:M.

Reglas de catálogo:

- Cada perfume define su propio `precio`; `NULL` mientras siga siendo borrador.
  La categoría solo clasifica la sección comercial y no define color ni precio.
- `ml = 0` y `activo = false` identifican un borrador.
- `slug` y `codigo` son únicos. El seed usa códigos `PERF-001` a `PERF-104`.

El administrador inicial **no** se guarda en las migraciones: se crea al
arrancar solo si `ADMIN_EMAIL` y `ADMIN_PASSWORD` están definidos. El RUN del
administrador se configura con `ADMIN_RUN` y `ADMIN_RUN_DV` y se almacena
normalizado en un solo campo.

## Tests

```bash
./mvnw test
```

Los tests de contexto usan H2 en memoria (`src/test/resources/application.yaml`),
así que no necesitan MySQL. La suite actual tiene 268 pruebas en verde.

## Docker

```bash
docker compose -f docker-compose.prod.yml up -d --build --wait
```

La API queda en el puerto `8081` del host y MySQL no se expone fuera de la red
de Compose.

## Despliegue

- [`docs/despliegue.md`](docs/despliegue.md): guía completa para local y
  producción (Google Cloud, Mailpit, SMTP real, HTTPS, migraciones, checkout y
  boleta).
- [`docs/despliegue-railway.md`](docs/despliegue-railway.md): despliegue en
  Railway con MySQL administrado.

El repositorio incluye `railway.json` y un `Dockerfile` listo para Railway. El
contenedor escucha en `$PORT`, expone el healthcheck `/actuator/health` y monta
un volumen en `/app/uploads` para conservar las imágenes.

## Siguiente fase

1. Completar los borradores del catálogo: `ml`, precio, stock y `activo = true`.
2. Exponer la API pública de catálogo y la gestión para administrador/vendedor.
3. Implementar el generador de catálogos y la descarga de archivos.
4. Integrar el pago con MercadoPago Checkout Pro y descontar stock al aprobarlo.
5. Añadir la consulta y gestión de pedidos para administrador y vendedor.


## Paridad con el frontend (V6–V14)

| Migración | Contenido |
|---|---|
| V6 | Categorías = 5 líneas (con `descripcion`); retira el tipo `LINEA` de `etiqueta` |
| V7 | `descuento`, `precio_oferta`, `destacado`, `novedad`, `vistas`, `stock_critico` = 3 |
| V8 | Etiqueta de género `Mixto` |
| V9 | Contrato de pedido: `numero`, `envio`, snapshots de ítem, estados renombrados |
| V10 | Seed del catálogo en 100 ml (activa los perfumes) |
| V11 | `descuento` pasa de TINYINT a INT |
| V12 | `usuario.created_at` |
| V13 | Contacto: `asunto` y `leido` |
| V14 | Datos exactos del frontend: precio, stock, ofertas, destacado, novedad, vistas y slugs |

### Imágenes: carpeta local o bucket S3

`UPLOADS_PROVEEDOR=local` (por defecto, carpeta `UPLOADS_DIR`) o `s3`, con
`S3_ENDPOINT`, `S3_BUCKET`, `S3_REGION`, `S3_ACCESS_KEY`, `S3_SECRET_KEY` y,
opcional, `S3_URL_PUBLICA` (bucket público: se guardan URLs https completas).
Con bucket privado la API sirve los archivos en las mismas rutas `/uploads/...`
(las URLs prefirmadas expiran y romperían las imágenes guardadas).
`IMAGENES_DOMINIOS_PERMITIDOS` limita los dominios de `POST /api/v1/imagenes/url`.
El frontend debe permitir en su CSP `img-src` el dominio del bucket o de las URLs externas.

### Envío

`TIENDA_ENVIO_COSTO` (4990) y `TIENDA_ENVIO_UMBRAL_GRATIS` (50000).
