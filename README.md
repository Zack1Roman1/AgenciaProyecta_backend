# Agencia Proyecta — Backend

API REST de Agencia Proyecta, construida con Spring Boot para la primera fase de la marca:
autenticación, usuarios, regiones y comunas, blogs, contacto e imágenes.

Esta es la **primera fase**. El catálogo de perfumes (productos, tallas, temporadas y tops)
se incorpora en una fase posterior, cuando el modelo de datos esté aprobado.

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
| Regiones y comunas de Chile (16 y 346) | Activo |
| Blogs con portada y galería de imágenes | Activo |
| Formulario de contacto | Activo |
| Subida y gestión de imágenes en volumen persistente | Activo |
| Catálogo de perfumes | Fase posterior |

No forman parte de esta fase: login con Google, Redis, correo SMTP, carrito, boletas ni
productos de tecnología. Esas piezas se eliminaron del proyecto.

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

El script levanta MySQL en el puerto **3307** (deja libre el 3306 para otra instalación),
espera a que esté `healthy` y arranca el backend con el perfil `local`.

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

```
src/main/java/cl/agenciaproyecta/api/
├── config/       CORS, OpenAPI, validación de variables, admin inicial, uploads
├── controller/   Auth, Usuario, Blog, Contacto, Imagen
├── dto/          Request/Response y paginación
├── entity/       Usuario, TipoUsuario, Region, Comuna, Blog, ImagenUrl, Contacto
├── exception/    Errores de negocio y manejador global
├── mapper/       Usuario, Blog, Contacto
├── repository/   Spring Data JPA
├── security/     JWT, filtro, reglas de acceso
├── service/      Lógica de negocio y almacenamiento de archivos
├── util/         Roles y validación de claves
└── validation/   Validación de RUN chileno
```

Las imágenes se guardan en `UPLOADS_DIR` (por defecto `./uploads`) y se sirven por
`/uploads/**`. En Docker se monta un volumen del host para que sobrevivan a los despliegues.

## Base de datos y migraciones

Flyway vive en `src/main/resources/db/migration/`:

| Versión | Contenido |
| --- | --- |
| `V1__esquema_inicial.sql` | Regiones, comunas, usuarios, roles, blogs, imágenes y contacto |
| `V2__datos_iniciales.sql` | Roles, 16 regiones y 346 comunas |

El administrador inicial **no** se guarda en las migraciones: se crea al arrancar solo si
`ADMIN_EMAIL` y `ADMIN_PASSWORD` están definidos.

## Tests

```bash
./mvnw test
```

Los tests de contexto usan H2 en memoria (`src/test/resources/application.yaml`), así que no
necesitan MySQL. La suite actual tiene 235 pruebas en verde.

## Docker

```bash
docker compose -f docker-compose.prod.yml up -d --build --wait
```

La API queda en el puerto `8081` del host y MySQL no se expone fuera de la red de Compose.

## Siguiente fase

1. Definir el esquema de perfumes (marca, nombre, notas, género, tallas, temporada, precios).
2. Cargar el seed desde el catálogo aprobado, conservando la grafía exacta.
3. Exponer la API pública de catálogo y la gestión para administrador/vendedor.
4. Integrar MercadoPago Checkout Pro y el modo manual de respaldo.
