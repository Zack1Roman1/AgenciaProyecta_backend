# PROMPT 1 — Paridad en el BACKEND (Spring Boot / MySQL / Flyway)

> Pega este prompt en una sesión con el repo `AgenciaProyecta_backend` abierto.
> El frontend (`AgenciaProyecta_web`) se trabaja en otra sesión con el PROMPT 2. **Ambos prompts comparten el mismo "Contrato de paridad" (sección 3). Si cambias algo del contrato, avísame antes.**

---

## 1. Objetivo y límites

Hoy el backend y el frontend tienen modelos distintos. Voy a conectarlos más adelante, pero **primero quiero paridad de modelo**: que el backend exponga exactamente los datos, reglas y endpoints que el frontend ya usa en sus pantallas públicas y de administración.

**Regla general:** en catálogo, categorías, ofertas, pedidos, envío y pagos **manda el frontend** (el backend se adapta). En usuarios y autenticación manda el backend (el frontend se adapta, ver PROMPT 2).

**Tu trabajo aquí es solo backend.** No toques el frontend. No implementes recuperar clave. No agregues métodos de pago distintos de MercadoPago.

Antes de escribir código:
1. Lee el repo completo: `SecurityConfig`, controllers, services, entities, DTOs, `V1`–`V5` y los tests existentes.
2. Corre la suite actual (`./mvnw test` o `mvn test`) y anota el estado base. No ejecuté tests al hacer el análisis previo, así que no asumas que pasan.
3. Dime en 10 líneas tu plan por migración (V6, V7…) antes de empezar.

**Reglas de trabajo**
- Cambios de esquema solo con **migraciones Flyway nuevas** (`V6__...`, `V7__...`). No edites `V1`–`V5`.
- No corrijas la grafía de marcas, perfumes ni notas (ej. `DOLCE&GABANNA`, `GIORGIO ARMANI`, `MOSCHINO`). Si detectas diferencias entre el seed y los datos que te doy, repórtalas, no las "arregles".
- Cada tarea debe terminar con tests (unitarios y/o `@WebMvcTest`/`@SpringBootTest` según el patrón existente) y con `mvn test` en verde.
- Actualiza Swagger/OpenAPI (anotaciones existentes) y el `README` (hoy dice que el catálogo "no expone endpoints", y es falso).

---

## 2. Decisiones ya tomadas

| Tema | Decisión |
|---|---|
| Unidad de venta | **1 perfume = 1 ml.** Una fila de `perfume` es una sola presentación. Para vender otro tamaño se crea manualmente otro perfume (mismo nombre y marca, otro `ml`, otro `codigo`, otro `slug`). No hay "variantes". |
| Género, línea, familia, descriptores, notas | Se corrige el backend: deben existir en entidades JPA, respuestas, requests y filtros. |
| Categorías | **Manda el frontend:** la categoría es la "línea" (Formales, Formales Amaderados, Juveniles, Premium, Tops), con `descripcion` y `activa`. Las 9 categorías actuales (que mezclan género y temporada) se reemplazan. Género y familia quedan como etiquetas. |
| Marca | Se queda como entidad con id. El frontend se adapta (PROMPT 2). |
| Ofertas | Se agregan al backend como en el frontend (porcentaje + precio de oferta). |
| `destacado`, `novedad`, `vistas` | Se agregan al backend (ver 4.3). `color`, `acento` y `premium` **no** se agregan: el frontend los deriva. |
| Stock crítico | Se corrige el backend (ver 4.4). |
| `temporada` | Ya existe en backend; el frontend la agrega. No tocar su esquema. |
| Imágenes | Almacenamiento en bucket S3-compatible (Railway Bucket) **o** carpeta local, configurable; además se aceptan URLs externas (ver 4.6). |
| Pedidos y pagos | **Manda el frontend:** estados, número de orden, envío, forma de la respuesta, solo MercadoPago. |
| Vendedor | Solo lectura en el panel, como en el frontend (ver 4.8). |
| Recuperar clave | No se implementa. |

---

## 3. CONTRATO DE PARIDAD (idéntico en el PROMPT 2)

Todos los JSON son camelCase. Los montos son enteros CLP en la respuesta (sin decimales visibles; internamente puedes seguir con `DECIMAL(12,2)`).

### 3.1 Perfume (`PerfumeResponse`, público y gestión)
```json
{
  "id": 1, "slug": "carolina-herrera-212-black", "codigo": "PERF-001",
  "nombre": "212 BLACK", "descripcion": "…",
  "marcaId": 7, "marcaNombre": "CAROLINA HERRERA",
  "categoriaId": 1, "categoriaNombre": "Formales",
  "genero": "Hombre",
  "familia": "DULCE",
  "descriptores": ["AHUMADO"],
  "notas": ["anís", "lavanda", "vainilla", "almizcle"],
  "ml": 100,
  "precio": 54990, "descuento": 20, "precioOferta": 43990,
  "moneda": "CLP",
  "stock": 23, "stockCritico": 3, "critico": false,
  "temporada": "todo_el_ano",
  "destacado": true, "novedad": true, "vistas": 442,
  "activo": true,
  "imagenPrincipal": { "id": 1, "ruta": "/uploads/perfumes/x.jpg", "alt": "…" }
}
```
- `genero` ∈ `Hombre | Mujer | Mixto`. `familia` es nullable (el frontend muestra "Sin familia").
- `precioOferta` es `null` cuando `descuento = 0`.
- `critico = stock <= stockCritico`.
- `categoriaNombre` es la línea. Una categoría `Premium` es lo que el frontend usa para `premium`.

### 3.2 PerfumeRequest (crear/editar)
Agrega a lo existente: `genero` (String), `familia` (String|null), `descriptores` (List\<String\>), `notas` (List\<String\>), `descuento` (0–90), `destacado`, `novedad`. Género y familia deben existir en `etiqueta`; descriptores y notas se crean si no existen (normalizados, sin duplicar).

### 3.3 Categoría
`{ id, nombre, slug, descripcion, activa }` (se renombra `activo`→`activa` solo en el JSON; en BD puedes mantener `activo`). `orden` se mantiene internamente pero no es obligatorio en el request.

### 3.4 Pedido (`PedidoResponse`)
```json
{
  "id": 1, "numero": 10001, "usuarioId": 8,
  "estado": "pagada",
  "metodoPago": "MercadoPago",
  "pagoEstado": "aprobado",
  "creadoEn": "2026-12-11T15:05:00",
  "subtotal": 199950, "descuento": 0, "envio": 0, "total": 199950,
  "cliente": {
    "nombre": "…", "correo": "…", "telefono": "+569…", "direccion": "…",
    "comunaId": 7101, "comuna": "Talca", "regionId": 7, "region": "Maule"
  },
  "items": [
    { "id": 1, "productoId": 90, "codigo": "PERF-090", "nombre": "TACO ROSADO",
      "marca": "Carolina Herrera", "familia": "DULCE", "ml": 100,
      "precioUnitario": 72990, "cantidad": 2, "subtotal": 145980 }
  ]
}
```
- `estado` ∈ `pendiente | preparando | pagada | enviada | entregada | cancelada`.
- `pagoEstado` ∈ `aprobado | pendiente | rechazado | reembolsado` (derivado del último `pago`; `reembolsado` es el único valor que el frontend agrega).
- `metodoPago` siempre `"MercadoPago"`.
- `productoId` = `perfume_id` (solo en este JSON se llama así).
- `familia` en el ítem es un **snapshot** (si no tiene, `"Sin familia"`).

### 3.5 PedidoRequest (checkout)
Se mantiene el actual (`items[{perfumeId,cantidad}]`, `nombreContacto`, `correoContacto`, `telefonoContacto`, `direccionEntrega`, `idComuna`). El cálculo de precios es siempre del servidor.

### 3.6 Reglas de dinero
- Precio efectivo de un ítem = `precioOferta` si `descuento > 0`, si no `precio`.
- `subtotal` = suma de `precioUnitario × cantidad` (precio efectivo).
- `descuento` del pedido es **informativo**: lo ahorrado vs. el precio de lista. **No se resta del total** (ya está en el precio efectivo).
- `envio` = **4.990** si `subtotal > 0` y `subtotal < 50.000`; si no, 0. Configurable por propiedades (`tienda.envio.costo`, `tienda.envio.umbral-gratis`).
- `total = subtotal + envio`.
- Regla de redondeo de `precioOferta` (la misma del frontend): `max(9990, round(precio × (1 − descuento/100) / 1000) × 1000 − 10)`.

---

## 4. Tareas (en este orden)

### 4.1 Categorías = líneas (migración)
- Migración que: agrega `descripcion` a `categoria`; crea/reutiliza las 5 líneas con sus slugs y descripciones **tal como están en `web/src/data/generado/categorias.js`** (te las paso en el repo del frontend; si no las tienes, pídeme el archivo); reasigna `perfume.categoria_id` usando la etiqueta de tipo `LINEA` que cada perfume ya tiene en `perfume_etiqueta`; verifica que no quede ningún perfume sin categoría; elimina las 9 categorías antiguas; y retira el tipo `LINEA` de `etiqueta` (actualiza el `CHECK` y borra esas filas) para no duplicar información.
- Ajusta `Categoria`, `CategoriaRequest/Response`, `CategoriaService`.
- Borrar una categoría con perfumes debe devolver error de regla de negocio (el frontend ya lo bloquea).

### 4.2 Género, familia, descriptores y notas
- Crea las entidades JPA `Etiqueta` (tipos `GENERO`, `FAMILIA`, `DESCRIPTOR`) y `Nota`, y las relaciones `@ManyToMany` en `Perfume` sobre `perfume_etiqueta` y `perfume_nota`.
- Agrega la etiqueta `Mixto` (GENERO) si no existe.
- Un perfume tiene exactamente 1 género y 0..1 familia (validar en el servicio). Descriptores: 0..N. Notas: 0..N.
- Evita N+1 (`@EntityGraph` o `JOIN FETCH` en listados paginados; usa `@BatchSize` si hace falta).
- Endpoints públicos nuevos para poblar filtros y formularios: `GET /api/v1/etiquetas?tipo=GENERO|FAMILIA|DESCRIPTOR` y `GET /api/v1/notas`.
- Filtros del listado `GET /perfumes` (todos opcionales, combinables, los de lista aceptan repetición `?genero=Hombre&genero=Mixto`): `q` (nombre, marca, notas, descriptores), `categoriaId` (lista), `marcaId`, `genero`, `familia`, `descriptor`, `nota`, `temporada`, `ml`, `minPrecio`, `maxPrecio` (sobre precio efectivo), `soloOfertas`, `soloDestacados`, `soloNovedades`, `disponibles` (stock > 0).
- Orden `orden=`: `vistos` (por defecto), `precio-asc`, `precio-desc`, `novedades` (novedad desc, id desc), `nombre`. Son los mismos valores que usa `Catalogo.jsx`.
- Mismos filtros en `/perfumes/gestion` más `stock=con|bajo|agotado` (bajo = `stock > 0 AND stock <= stock_critico`, agotado = `stock = 0`) y `soloCriticos`.

### 4.3 Ofertas, destacado, novedad, vistas
Qué son (el frontend los usa así): **destacado** y **vistas** alimentan "Más vistos/Destacados" en Inicio y el orden por defecto del catálogo; **novedad** alimenta "Novedades" y el orden `novedades`; la **oferta** alimenta la página Ofertas y el sello `-20%`.
- Migración: `perfume.descuento TINYINT NOT NULL DEFAULT 0 CHECK (0..90)`, `perfume.precio_oferta DECIMAL(12,2) NULL`, `destacado BOOLEAN`, `novedad BOOLEAN`, `vistas INT DEFAULT 0`.
- `precio_oferta` se calcula y guarda al crear/editar con la regla 3.6. Si `descuento = 0` → `NULL`.
- `destacado`/`novedad`: booleanos editables por admin en `PerfumeRequest`.
- `vistas`: contador. Endpoint público `POST /api/v1/perfumes/slug/{slug}/vista` → 204, incrementa con `UPDATE ... SET vistas = vistas + 1` (atómico, sin tocar `@Version`). No lo incrementes en el `GET` de la ficha.
- **Checkout**: `PedidoService` y `/pedidos/cotizar` cobran el **precio efectivo** y guardan ese valor como `precio_unitario` del ítem; `pedido.descuento` = ahorro informativo (3.6).
- `PerfumeService` debe ignorar `descuento` si el perfume no tiene precio (borrador).

### 4.4 Stock crítico
Contexto: `stock_critico` es el umbral bajo el cual un perfume se considera "por reponer". Alimenta el dashboard, la pantalla `/admin/productos/criticos` y el filtro "Stock bajo". En el backend existe la columna pero **el seed la dejó en 0**, así que nada se marcaría nunca como crítico.
- Migración: `UPDATE perfume SET stock_critico = 3 WHERE stock_critico = 0` y `ALTER ... stock_critico DEFAULT 3`.
- `PerfumeRequest.stockCritico` nulo → 3.
- `critico` calculado en la respuesta (3.1). `soloCriticos` = `stock <= stock_critico`.

### 4.5 Una sola presentación por perfume + datos del seed
- Los 104 perfumes están hoy como borradores (`ml=0`, sin precio, `activo=false`) y el catálogo público devuelve vacío. Migración de datos que, **haciendo match por `slug`** con `web/src/data/generado/perfumes.js`, deja cada perfume como **una sola unidad de 100 ml** con `precio = precioBase`, `stock = stockBase`, `descuento`/`precio_oferta` de la presentación de 100 ml, `destacado`, `novedad`, `vistas`, `activo = true`.
  - **Esto es un supuesto mío:** las presentaciones de 30 y 50 ml del frontend eran derivadas e inventadas, y el 100 ml conserva los valores base. Si algún slug del seed no existe en el frontend (o al revés), **no lo inventes: listalo en tu informe.**
- Cambia `codigo` de `PERF-001-30` style a `PERF-001` (ya es el formato del backend; verifica).
- Regla de unicidad: slug y código siguen únicos. Convención para un perfume con otro tamaño creado a mano: `slug = {slug-base}-{ml}ml`, `codigo = {codigo-base}-{ml}`. El servicio puede sugerir el slug automáticamente si viene vacío.
- Endpoint de ayuda para el admin: `POST /api/v1/perfumes/{id}/duplicar` con `{ ml, precio, stock }` → crea otro perfume con los mismos datos de ficha (marca, categoría, etiquetas, notas, descripción, imagen principal) y el nuevo ml. Solo ADMINISTRADOR.
- La ficha puede devolver `otrasPresentaciones: [{id, slug, ml, precio, precioOferta, stock}]` (mismo `marcaId` + mismo `nombre`, `activo`). Opcional pero útil.

### 4.6 Búsqueda por slug
- `GET /api/v1/perfumes/slug/{slug}` (público, solo activos) y `GET /api/v1/perfumes/gestion/slug/{slug}` (admin y vendedor, incluye inactivos).
- Ajusta `SecurityConfig` (el patrón `/api/v1/perfumes/*` no cubre `/perfumes/slug/x`).
- Mismo endpoint por slug para blogs ya existe; verifícalo.

### 4.7 Imágenes: bucket o carpeta, más URL externa
- Revisa `AlmacenamientoService` y `ImagenService`. Hoy solo guarda archivos locales en `UPLOADS_DIR` y devuelve rutas `/uploads/...`.
- Introduce una interfaz `AlmacenamientoService` con dos implementaciones seleccionables por propiedad `uploads.proveedor=local|s3`:
  - `local` (actual).
  - `s3`: compatible con S3 (Railway Bucket). Variables de entorno: `S3_ENDPOINT`, `S3_BUCKET`, `S3_REGION`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, y `S3_URL_PUBLICA` (base para construir la URL pública, o URLs prefirmadas si el bucket es privado: decide, justifícalo y documéntalo). Usa el AWS SDK v2 o MinIO client; no escribas el cliente a mano.
- La columna `imagen.ruta` ya es `VARCHAR(1000)`; debe aceptar tanto `/uploads/...` como `https://...` completas.
- Endpoint nuevo `POST /api/v1/imagenes/url` con `{ url, alt }`: valida esquema `https` (rechaza `http`, `file:`, `data:`, `javascript:`), longitud, y **no descargas la imagen** (solo se guarda la referencia). Considera una lista opcional de dominios permitidos por propiedad. Atención a SSRF si en el futuro se decide descargar.
- `ImagenService.eliminar/reemplazar` solo borra del almacenamiento cuando la ruta es propia (hoy ya revisa `/uploads/`; extiéndelo a las claves del bucket y **nunca** intente borrar URLs externas).
- Asociar imagen a perfume por URL: que el flujo existente `POST /perfumes/{id}/imagenes/{idImagen}` funcione con una imagen creada por URL.
- `CabecerasUploadsFilter` / CSP: revisa si bloquea imágenes de otros orígenes y documenta qué necesita el frontend.
- Variables en `docker-compose*.yml`, `application-*.yaml` y README. Tests con un `AlmacenamientoService` falso (no pegues a S3 real en tests).

### 4.8 Permisos: el vendedor es solo lectura (como el frontend)
En `SecurityConfig` hoy el vendedor puede crear/editar/borrar perfumes, categorías, marcas, blogs e imágenes y cambiar estado de pedidos. Debe quedar así:

| Recurso | ADMINISTRADOR | VENDEDOR | CLIENTE | Público |
|---|---|---|---|---|
| Perfumes, categorías, marcas (GET gestión) | ✔ | ✔ lectura | — | GET activos |
| Perfumes, categorías, marcas, etiquetas (POST/PUT/PATCH/DELETE) | ✔ | ✘ | ✘ | ✘ |
| Blogs, imágenes (escritura) | ✔ | ✘ | ✘ | ✘ |
| Pedidos: listar y ver | ✔ | ✔ lectura | solo `mios` | ✘ |
| Pedidos: cambiar estado, boleta | ✔ | ✘ | ✘ | ✘ |
| Usuarios (todo) | ✔ | ✘ | solo `me` | ✘ |
| Contactos (todo) | ✔ | ✘ | ✘ | POST |
| Dashboard y reportes | ✔ | ✘ | ✘ | ✘ |

Actualiza (o crea) tests de seguridad que prueben 403 para VENDEDOR en cada escritura.

### 4.9 Pedidos y pagos: el backend adopta la forma del frontend
- **Estados:** migración que renombra `pagado→pagada`, `enviado→enviada`, `entregado→entregada`, actualiza `ck_pedido_estado`, el enum `EstadoPedido` (y su JSON), `PedidoService`, `StockService`, `PagoService`, listeners y tests. Verifica todos los lugares donde se comparaba por string.
- **Regla de transición:** un pedido `cancelada` no se puede modificar (ya existe). `pagada`/`preparando`/`enviada`/`entregada` ↔ `pagoEstado = aprobado`; `cancelada` ↔ `rechazado`; `pendiente` ↔ `pendiente`. El stock se sigue descontando al aprobar el pago y se repone al cancelar un pedido ya descontado.
- **`numero`:** columna `numero BIGINT UNIQUE NOT NULL`, `numero = 10000 + id`, asignada en el mismo servicio al crear (si prefieres una secuencia, justifícalo). Migración para los pedidos existentes.
- **Envío:** columna `envio DECIMAL(12,2) NOT NULL DEFAULT 0` y regla 3.6. `/pedidos/cotizar` devuelve `subtotal`, `descuento`, `envio`, `total`. **La preferencia de MercadoPago debe cobrar el total con envío** (agrega un ítem "Envío" o ajusta según el gateway) y el monto del `pago` debe coincidir con `total`. Revisa `MercadoPagoCheckoutProGateway` y `SimulatedPaymentGateway`.
- **Snapshots de ítem:** agrega `marca` y `familia` a `pedido_item` (para los reportes por familia).
- **Forma de respuesta:** reemplaza `PedidoResponse` por el contrato 3.4 (`cliente` anidado con nombre de comuna y región, `metodoPago`, `pagoEstado`, `creadoEn`, `numero`, `envio`). Cuida N+1 al listar.
- **Filtros del listado admin** `GET /pedidos`: `estado`, `q` (número, nombre o correo del cliente), `desde`, `hasta`, paginado.
- **Pedidos de un usuario:** `GET /api/v1/usuarios/{id}/pedidos` (ADMINISTRADOR) paginado. Alimenta la pantalla de historial del admin.
- **Checkout:** el frontend **exige sesión**. Cambia `POST /pedidos` y `POST /pedidos/cotizar` para que requieran autenticación con rol CLIENTE (hoy permiten invitados). Si crees que esto rompe el flujo de MercadoPago/webhooks, pregúntame antes.
- **Método de pago:** solo MercadoPago. No agregues tarjeta ni transferencia. No elimines los valores legacy del `CHECK` si hay datos que los usen.
- El modo simulado (`/pago/simulado/{token}`) se queda. Documenta el contrato de esa pantalla para el frontend (campos de `SimuladoSesionResponse`).

### 4.10 Administración de usuarios (endpoints que faltan)
El frontend permite: listar con filtros, ver detalle, **crear** (cualquier rol), **editar**, **cambiar rol**, **activar/desactivar**, ver historial de pedidos y ver una pedido concreto del usuario.
- `GET /usuarios` paginado con filtros `q` (nombre, apellidos, correo), `rol`, `activo`.
- `POST /usuarios/admin` (ADMINISTRADOR): crea usuario con cualquier rol (hoy solo existe `POST /vendedores`). Mantén `POST /usuarios` público para el registro de clientes.
- `PUT /usuarios/{id}`: edición por admin (nombre, apellidos, correo único, teléfono, dirección, comuna, fecha de nacimiento, RUN).
- `PATCH /usuarios/{id}/rol` `{ rol }`.
- `PATCH /usuarios/{id}/activar` (el `desactivar` ya existe).
- `GET /usuarios/{id}/pedidos` (4.9).
- **Salvaguardas** (aplícalas en el servicio, no solo en el front): un admin no puede desactivarse, cambiarse el rol ni borrarse a sí mismo; no se puede dejar al sistema sin ningún ADMINISTRADOR activo; un usuario desactivado no puede iniciar sesión ni usar un JWT vigente (verifica `JwtAuthFilter`/`UserDetailsServiceImpl`).
- `UsuarioResponse` expone, además de nombres, `comunaId` y `regionId` (el frontend edita por ids), `rol`, `activo`, `creadoEn`.
- Borrado: define si se borra o solo se desactiva cuando el usuario tiene pedidos (no pierdas pedidos históricos; `usuario_id` es nullable).

### 4.11 Contacto
- Migración: `mensaje_contacto.asunto VARCHAR(150)`, `leido BOOLEAN NOT NULL DEFAULT FALSE`, `created_at` si no existe.
- `MensajeContactoRequest`: agrega `asunto`. `comentario` se mantiene (máx. 500).
- Endpoints (ADMINISTRADOR): `PATCH /contactos/{id}/leido` `{ leido }`, `DELETE /contactos/{id}`, `GET /contactos?leido=`.
- Nota: el frontend tiene la lógica en el contexto pero **no hay pantalla de mensajes en el admin**; el PROMPT 2 la crea.

### 4.12 Dashboard y reportes (insumos para el admin)
Hoy `/dashboard/resumen` devuelve 6 contadores. El panel del frontend calcula todo localmente; el backend debe poder reemplazarlo. Todos solo ADMINISTRADOR. "Venta" = pedidos en `pagada`, `preparando`, `enviada`, `entregada`.
- `GET /dashboard/resumen` → `ventasUltimos30Dias`, `pedidosUltimos30Dias`, `clientes`, `perfumesCriticos`, `pedidosPendientes`, más los contadores actuales.
- `GET /dashboard/ventas-por-dia?desde&hasta` → serie `[{fecha, total}]` con los días sin ventas en 0 (máx. 366 días).
- `GET /dashboard/ventas-por-familia?desde&hasta` → `[{familia, total, porcentaje}]` usando el snapshot `familia`.
- `GET /dashboard/top-productos?desde&hasta&limite=5` → `[{productoId, nombre, marca, unidades, total}]`.
- `GET /dashboard/ultimos-pedidos?limite=6`.
- `GET /perfumes/gestion?soloCriticos=true` ordenado por stock ascendente (ya cubierto en 4.2).
- La exportación a CSV se queda en el frontend (con los datos de estos endpoints). No generes CSV en el backend.

### 4.13 Blog (solo verifica)
El frontend hoy es estático (`contenido.js`: categoria, autor, minutos, bloques `p/h2/quote`). **No cambies el modelo del blog aún.** Entrégame en el informe una propuesta breve de mapeo (qué campos faltan en el backend: `categoria`, `autor`, `minutosLectura`, bloques vs texto plano) para decidir en una iteración posterior.

---

## 5. Fuera de alcance
- Cualquier cambio en el frontend.
- Recuperar clave, refresh tokens, login con Google (se queda como está).
- Tarjeta/transferencia como métodos de pago.
- Conectar con el frontend (eso viene después de la paridad).

## 6. Entregables y verificación
1. Migraciones `V6+` ordenadas y comentadas; ejecuta `flyway migrate` desde cero y sobre una BD con `V5` ya aplicada y datos de prueba.
2. `mvn test` en verde. Reporta cuántos tests había, cuántos agregaste y cuáles tuviste que modificar y por qué.
3. Un `docs/CONTRATO_API.md` con los endpoints nuevos/cambiados y ejemplos JSON reales **idénticos a la sección 3**.
4. README actualizado.
5. Informe final con: lo hecho por tarea (4.1–4.13), supuestos que tomaste (marcados), discrepancias de datos encontradas entre seed y frontend, y preguntas abiertas.

Trabaja tarea por tarea y haz un commit por tarea con mensaje claro. Si algo del contrato es ambiguo o choca con lo que ves en el código, **para y pregúntame** en vez de inventar.
