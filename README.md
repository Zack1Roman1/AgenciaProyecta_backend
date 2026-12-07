# Agencia Proyecta — Backend

API REST de Agencia Proyecta construida con Spring Boot: autenticación, usuarios,
regiones y comunas, blogs, contacto, imágenes y el esquema del catálogo de
perfumes vendible por unidad.

El catálogo ya tiene modelo de datos y seed, pero todavía **no expone endpoints
públicos ni de gestión**. Los 104 perfumes del catálogo web se cargan como
borradores para completarlos antes de venderlos.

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
| Registro, perfil, listado y gestión de usuarios | Activo |
| RUN chileno normalizado en un solo campo (cuerpo + DV) | Activo |
| Regiones y comunas de Chile (16 y 346) | Activo |
| Blogs con portada y galería de imágenes | Activo |
| Formulario de contacto (`mensaje_contacto`) | Activo |
| Subida y gestión de imágenes en volumen persistente | Activo |
| Esquema del catálogo: marcas, categorías, etiquetas, notas y perfumes | Activo |
| Seed de 104 perfumes como borradores (`ml = 0`, `activo = false`) | Activo |
| API pública y CRUD del catálogo | Fase posterior |
| Ventas, pagos y generador de catálogos | Solo esquema |

No forman parte de esta fase: login con Google, Redis, correo SMTP, carrito
persistente, boletas ni productos de tecnología. Esas piezas se eliminaron del
proyecto.

El detalle del modelo está en [`docs/modelo/mer.md`](docs/modelo/mer.md) y
[`docs/modelo/mer.dbml`](docs/modelo/mer.dbml). El plan de implementación de la
API vive en [`docs/planes/plan-api-catalogo-ventas.md`](docs/planes/plan-api-catalogo-ventas.md).

## Requisitos

- JDK 21
- Docker (para MySQL local)
- Un archivo `.env` creado desde `.env.example`

## Arranque local

```bash
cp .env.example .env      # completar DB_PASSWORD, MIGRATOR_PASSWORD, APP_DB_PASSWORD,
                          # JWT_SECRET y ADMIN_PASSWORD
./scripts/dev.sh          # Linux / macOS
.\scripts\dev.ps1         # Windows
```

El script levanta MySQL en el puerto **3307** (deja libre el 3306 para otra
instalación), espera a que esté `healthy` y arranca el backend con el perfil
`local`.

- API: `http://localhost:8080/api/v1`
- Swagger: `http://localhost:8080/swagger-ui.html`
- Salud: `http://localhost:8080/actuator/health`

## Endpoints principales

| Método | Ruta | Acceso |
| --- | --- | --- |
| `POST` | `/api/v1/auth/login` | Público |
| `POST` | `/api/v1/usuarios` | Público (registro de cliente) |
| `GET/PUT` | `/api/v1/usuarios/me` | Autenticado |
| `PATCH` | `/api/v1/usuarios/me/desactivar` | Cliente |
| `GET` | `/api/v1/usuarios` | Administrador y vendedor |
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

## Estructura

```text
src/main/java/cl/agenciaproyecta/api/
├── config/       CORS, OpenAPI, validación de variables, admin inicial, uploads
├── controller/   Auth, Usuario, Blog, MensajeContacto, Imagen
├── dto/          Request/Response y paginación
├── entity/       Usuario, Rol, Region, Comuna, Blog, BlogImagen, Imagen, MensajeContacto
├── exception/    Errores de negocio y manejador global
├── mapper/       Usuario, Blog, MensajeContacto
├── repository/   Spring Data JPA
├── security/     JWT, filtro, reglas de acceso
├── service/      Lógica de negocio y almacenamiento de archivos
├── util/         Roles y validación de claves
└── validation/   Validación y normalización del RUN chileno
```

## Documentación

```text
docs/
├── modelo/       MER canónico (DBML + Markdown) y diagrama
├── planes/       Plan de implementación de la API de catálogo y ventas
├── reglas/       Reglas de negocio del proyecto
└── despliegue-railway.md
```

El índice completo está en [`docs/README.md`](docs/README.md).

Las imágenes se guardan en `UPLOADS_DIR` (por defecto `./uploads`) y se sirven
por `/uploads/**`. En Docker se monta un volumen del host para que sobrevivan a
los despliegues.

## Base de datos y migraciones

Flyway vive en `src/main/resources/db/migration/`:

| Versión | Contenido |
| --- | --- |
| `V1__esquema_inicial.sql` | 24 tablas: usuarios, catálogo, ventas, blogs, contacto, catálogos y configuración |
| `V2__datos_iniciales.sql` | Roles, geografía, 9 categorías, 34 marcas, 57 etiquetas, 133 notas y 104 perfumes borradores |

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
así que no necesitan MySQL. La suite actual tiene 233 pruebas en verde.

## Docker

```bash
docker compose -f docker-compose.prod.yml up -d --build --wait
```

La API queda en el puerto `8081` del host y MySQL no se expone fuera de la red
de Compose.

## Despliegue en Railway

El repositorio incluye `railway.json` y un `Dockerfile` listo para Railway. El
contenedor escucha en `$PORT`, expone el healthcheck `/actuator/health` y monta
un volumen en `/app/uploads` para conservar las imágenes.

La guía paso a paso (base MySQL, variables, dominio y verificación) está en
[`docs/despliegue-railway.md`](docs/despliegue-railway.md).

## Siguiente fase

1. Completar los borradores del catálogo: `ml`, precio, stock y `activo = true`.
2. Exponer la API pública de catálogo y la gestión para administrador/vendedor.
3. Implementar el generador de catálogos y la descarga de archivos.
4. Integrar el flujo de pedidos y pagos, incluyendo MercadoPago Checkout Pro.
