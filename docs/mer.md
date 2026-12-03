# MER — Agencia Proyecta

**Estado:** aplicado en `V1__esquema_inicial.sql` y poblado parcialmente por
`V2__datos_iniciales.sql`.

**Fuente canónica:** [`mer.dbml`](mer.dbml) (DBML).

**Referencias de negocio:** `AgenciaProyecta_web/reglas/01-MODELO-DATOS.md`,
`00-REGLAS-GENERALES.md` y `02-REGLAS-NEGOCIO.md`.

> Las referencias apuntan al repositorio hermano `AgenciaProyecta_web`; no se
> enlazan con rutas relativas porque cada repositorio se publica por separado.

---

## 1. Resumen

| Elemento | Cantidad |
|---|---:|
| Tablas | 24 |
| Enumeraciones | 8 |
| Relaciones (`Ref`) | 23 |
| Grupos funcionales | 3 |

Grupos:

1. **Usuarios y ubicación:** `rol`, `region`, `comuna`, `usuario`.
2. **Catálogo olfativo:** `marca`, `categoria`, `etiqueta`, `nota`, `imagen`,
   `perfume` y sus tablas puente.
3. **Ventas, contenido y generador:** pedidos, pagos, blogs, contacto,
   catálogos y configuración.

El **carrito no se persiste**: vive en `localStorage` y se revalida contra
`perfume` en cada carga. No hay tabla `carrito`.

Tampoco existen `coleccion`, `coleccion_item`, `producto`, `genero` ni `linea`.
Una colección comercial se representa con `catalogo`, `catalogo_bloque` y
`catalogo_bloque_item`.

---

## 2. Decisiones del modelo

### 2.1 Un perfume es una unidad vendible

Cada fila de `perfume` representa una presentación concreta: nombre comercial,
marca, categoría, mililitros, SKU, stock y precio. El mismo perfume puede
aparecer más de una vez con distinto `ml`; se acepta la redundancia de nombre y
marca a cambio de un catálogo simple de vender.

- `ml = 0` identifica un **borrador**: todavía no se ofrece al público.
- `activo = false` también lo oculta, aunque ya tenga presentación definida.
- `slug` y `codigo` son únicos y estables. No se usa
  `UNIQUE (nombre, marca_id, ml)` porque los borradores comparten `ml = 0`.
- `version` permite control de concurrencia optimista desde JPA.
- `deleted_at` es la baja lógica del catálogo; no se borran físicamente los
  perfumes que tengan ventas asociadas.

### 2.2 Precio efectivo

La categoría define un color visual y un precio base:

```text
precio efectivo = perfume.precio_individual
                  ?? categoria.precio_base
```

`precio_individual` es opcional. Si está en `NULL`, manda el precio base de la
categoría. La moneda por defecto es `CLP`. El color de la categoría no altera
el precio: solo se usa para pintar el catálogo.

### 2.3 Etiquetas en lugar de tablas de clasificación

`etiqueta.tipo` solo admite:

| Tipo | Ejemplos |
| --- | --- |
| `GENERO` | Hombre, Mujer, Mixto |
| `LINEA` | Formales, Juveniles, Premium, Tops |
| `FAMILIA` | Dulce, Cítrico, Amaderado, Floral |
| `DESCRIPTOR` | Ahumado, Vainilla, Picante, Amaderado |

La relación `perfume_etiqueta` es N:M y agrega `orden` y `es_principal`. En el
seed, la familia olfativa se marca con `es_principal = true`; el campo
`olor_principal` del JSON de origen no se guarda porque es redundante con
familia + descriptores.

### 2.4 Timestamps solo donde aportan

Se eliminaron casi todos los `created_at`, `updated_at` y `deleted_at`. Se
conservan únicamente:

| Tabla | Campo | Motivo |
| --- | --- | --- |
| `usuario` | `deleted_at` | Baja lógica de la cuenta |
| `perfume` | `deleted_at` | Baja lógica del catálogo |
| `pedido` | `created_at`, `updated_at` | Auditoría de la venta y sus estados |
| `pago` | `created_at` | Cada intento de pago es un registro nuevo |
| `mensaje_contacto` | `created_at` | Fecha de recepción |
| `catalogo_archivo` | `created_at` | Cada generación es inmutable |
| `blog` | `publicado_at`, `deleted_at` | Publicación y baja lógica |

---

## 3. Mapa general

```mermaid
erDiagram
  region ||--o{ comuna : contiene
  rol ||--o{ usuario : asigna
  comuna ||--o{ usuario : ubica

  marca ||--o{ perfume : fabrica
  categoria ||--o{ perfume : clasifica
  perfume ||--o{ perfume_etiqueta : tiene
  etiqueta ||--o{ perfume_etiqueta : aplica
  perfume ||--o{ perfume_nota : tiene
  nota ||--o{ perfume_nota : compone
  perfume ||--o{ perfume_imagen : muestra
  imagen ||--o{ perfume_imagen : asset

  usuario ||--o{ pedido : realiza
  comuna ||--o{ pedido : entrega
  pedido ||--o{ pedido_item : contiene
  perfume ||--o{ pedido_item : vendido
  pedido ||--o{ pago : registra

  usuario ||--o{ blog : escribe
  blog ||--o{ blog_imagen : muestra
  imagen ||--o{ blog_imagen : asset

  catalogo ||--o{ catalogo_bloque : compone
  catalogo ||--o{ catalogo_archivo : genera
  catalogo_bloque ||--o{ catalogo_bloque_item : selecciona
  perfume ||--o{ catalogo_bloque_item : incluye
```

`mensaje_contacto` y `configuracion` no tienen relaciones: son tablas aisladas
del módulo de contenido.

---

## 4. Usuarios y ubicación

```mermaid
erDiagram
  rol {
    bigint id PK
    varchar nombre UK
  }
  region {
    int id PK
    varchar nombre UK
  }
  comuna {
    int id PK
    int region_id FK
    varchar nombre UK
  }
  usuario {
    bigint id PK
    varchar run UK
    varchar nombre
    varchar apellidos
    varchar correo UK
    date fecha_nacimiento
    varchar direccion
    varchar telefono
    varchar password_hash
    boolean activo
    bigint rol_id FK
    int comuna_id FK
    datetime deleted_at
  }

  region ||--o{ comuna : contiene
  rol ||--o{ usuario : asigna
  comuna ||--o{ usuario : ubica
```

- `run` se guarda normalizado en un solo campo `VARCHAR(9)`: cuerpo + dígito
  verificador, sin puntos ni guion (`123456785`, `6000000K`).
- `password_hash` reemplaza a `contrasenia`; nunca se guarda la clave en claro.
- `rol` reemplaza a `tipo_usuario`. Valores: `ADMINISTRADOR`, `VENDEDOR`,
  `CLIENTE`.
- `telefono` acepta `+` opcional y entre 8 y 14 dígitos.
- La baja de un cliente es lógica (`activo = false` y `deleted_at`); un
  vendedor sin blogs puede borrarse físicamente.

---

## 5. Catálogo olfativo

```mermaid
erDiagram
  marca {
    bigint id PK
    varchar nombre UK
    varchar slug UK
    boolean activo
  }
  categoria {
    bigint id PK
    varchar nombre UK
    varchar slug UK
    char color
    decimal precio_base
    int orden
    boolean activo
  }
  etiqueta {
    bigint id PK
    varchar nombre
    varchar tipo
    int orden
    boolean activo
  }
  nota {
    bigint id PK
    varchar nombre UK
    varchar slug UK
  }
  imagen {
    bigint id PK
    varchar ruta
    varchar alt
  }
  perfume {
    bigint id PK
    varchar nombre
    varchar slug UK
    bigint marca_id FK
    bigint categoria_id FK
    text descripcion
    int ml
    varchar codigo UK
    decimal precio_individual
    char moneda
    int stock
    int stock_critico
    varchar temporada
    boolean activo
    bigint version
    datetime deleted_at
  }
  perfume_etiqueta {
    bigint perfume_id PK,FK
    bigint etiqueta_id PK,FK
    int orden
    boolean es_principal
  }
  perfume_nota {
    bigint perfume_id PK,FK
    bigint nota_id PK,FK
    int orden
  }
  perfume_imagen {
    bigint perfume_id PK,FK
    bigint imagen_id PK,FK
    varchar tipo
    int orden
  }

  marca ||--o{ perfume : fabrica
  categoria ||--o{ perfume : clasifica
  perfume ||--o{ perfume_etiqueta : tiene
  etiqueta ||--o{ perfume_etiqueta : aplica
  perfume ||--o{ perfume_nota : tiene
  nota ||--o{ perfume_nota : compone
  perfume ||--o{ perfume_imagen : muestra
  imagen ||--o{ perfume_imagen : asset
```

### 5.1 Categorías del seed

Las 9 categorías provienen de las secciones del catálogo web. Todas parten con
`precio_base = 0.00` y un color hexadecimal propio:

| Categoría | Slug | Color |
| --- | --- | --- |
| Juveniles Mujer | `juveniles-mujer` | `#F48FB1` |
| Formales Mujer | `formales-mujer` | `#AD1457` |
| Formales Hombres | `formales-hombres` | `#1565C0` |
| Juveniles Hombres | `juveniles-hombres` | `#42A5F5` |
| Línea Premium Mujer | `linea-premium-mujer` | `#6A1B9A` |
| Formales Amaderados Hombres | `formales-amaderados-hombres` | `#5D4037` |
| Tops Dulces Otoño 2025 | `tops-dulces-otono-2025` | `#EF6C00` |
| Tops Cítricos Otoño 2025 | `tops-citricos-otono-2025` | `#F9A825` |
| Línea Premium Hombre | `linea-premium-hombre` | `#283593` |

### 5.2 Borradores del catálogo

`V2` importa los 104 perfumes de `AgenciaProyecta_web/catalogo/perfumes.json`:

- `ml = 0`, `activo = false`, `stock = 0`, `precio_individual = NULL`.
- `codigo` sigue el formato `PERF-001` … `PERF-104`.
- `slug` se genera como `<marca>-<nombre>`; si se repite se agrega `-2`, `-3`,
  etc. (por ejemplo, `carolina-herrera-212-sexy`, `carolina-herrera-212-sexy-2`).
- Se cargan 34 marcas, 57 etiquetas y 133 notas.
- Las etiquetas se reparten en 3 géneros, 5 líneas, 6 familias y 43
  descriptores. La familia `CITRICO` se normaliza a `CÍTRICO`.
- Las relaciones `perfume_etiqueta` y `perfume_nota` conservan el orden de la
  ficha original.
- 12 fichas no tienen descripción, 13 no tienen notas y otras 13 no tienen
  familia; esos campos quedan en `NULL` o sin relación, respectivamente.

Para publicar un borrador hay que completar, como mínimo, `ml`, `precio_individual`
(o el `precio_base` de su categoría), `stock` y `activo = true`.

---

## 6. Ventas

```mermaid
erDiagram
  pedido {
    bigint id PK
    bigint usuario_id FK
    varchar estado
    decimal subtotal
    decimal descuento
    decimal total
    varchar nombre_contacto
    varchar correo_contacto
    varchar telefono_contacto
    varchar direccion_entrega
    int comuna_id FK
    datetime created_at
    datetime updated_at
  }
  pedido_item {
    bigint id PK
    bigint pedido_id FK
    bigint perfume_id FK
    varchar nombre
    varchar codigo
    int ml
    decimal precio_unitario
    int cantidad
    decimal subtotal
  }
  pago {
    bigint id PK
    bigint pedido_id FK
    varchar metodo
    varchar estado
    decimal monto
    varchar referencia
    datetime created_at
  }

  usuario ||--o{ pedido : realiza
  comuna ||--o{ pedido : entrega
  pedido ||--o{ pedido_item : contiene
  perfume ||--o{ pedido_item : vendido
  pedido ||--o{ pago : registra
```

- `pedido.usuario_id` es `NULL` para compras sin cuenta.
- `pedido_item` congela `nombre`, `codigo`, `ml` y `precio_unitario` al momento
  de la compra. Así el historial no cambia si el catálogo se edita después.
- `pedido_item.perfume_id` usa `ON DELETE RESTRICT`: un perfume con ventas no se
  borra físicamente.
- Cada intento de pago es una fila nueva en `pago`; no se sobrescribe el
  intento anterior.
- Estados de pedido: `pendiente`, `pagado`, `preparando`, `enviado`,
  `entregado`, `cancelado`.
- Métodos de pago: `tarjeta`, `transferencia`, `efectivo`, `webpay`.

---

## 7. Contenido y generador

```mermaid
erDiagram
  blog {
    bigint id PK
    bigint usuario_id FK
    varchar titulo
    varchar slug UK
    varchar descripcion_corta
    text contenido
    boolean visible
    datetime publicado_at
    datetime deleted_at
  }
  blog_imagen {
    bigint id PK
    bigint blog_id FK
    bigint imagen_id FK
    varchar tipo
    int orden
  }
  mensaje_contacto {
    bigint id PK
    varchar nombre
    varchar correo
    varchar comentario
    datetime created_at
  }
  catalogo {
    bigint id PK
    varchar nombre
    varchar slug UK
    varchar descripcion
    boolean activo
  }
  catalogo_bloque {
    bigint id PK
    bigint catalogo_id FK
    varchar titulo
    varchar tipo
    int orden
  }
  catalogo_bloque_item {
    bigint id PK
    bigint bloque_id FK
    bigint perfume_id FK
    int orden
  }
  catalogo_archivo {
    bigint id PK
    bigint catalogo_id FK
    varchar ruta
    varchar formato
    datetime created_at
  }
  configuracion {
    bigint id PK
    varchar clave UK
    text valor
    varchar descripcion
  }

  usuario ||--o{ blog : escribe
  blog ||--o{ blog_imagen : muestra
  imagen ||--o{ blog_imagen : asset
  catalogo ||--o{ catalogo_bloque : compone
  catalogo ||--o{ catalogo_archivo : genera
  catalogo_bloque ||--o{ catalogo_bloque_item : selecciona
  perfume ||--o{ catalogo_bloque_item : incluye
```

- `blog_imagen` es una entidad con `tipo` (`principal` o `galeria`) y `orden`.
  La portada se obtiene buscando `tipo = 'principal'`.
- Borrar un blog elimina sus relaciones e imágenes asociadas por cascada, pero
  no borra las filas de `imagen`.
- `mensaje_contacto` reemplaza a `contacto`; la ruta pública sigue siendo
  `POST /api/v1/contactos`.
- `catalogo_archivo.formato` admite `pdf`, `html` y `csv`.
- `configuracion` guarda pares clave/valor del sistema.

---

## 8. Nomenclatura y compatibilidad

| Antes | Ahora |
| --- | --- |
| `tipo_usuario` | `rol` |
| `usuario.tipo_usuario_id` | `usuario.rol_id` |
| `usuario.contrasenia` | `usuario.password_hash` |
| `imagen_url` | `imagen` |
| `contacto` | `mensaje_contacto` |
| `id_usuario`, `id_region`, `id_comuna` | `id`, `<tabla>_id` |
| `run` + `run_dv` | `run` único `VARCHAR(9)` |

Los endpoints actuales no cambian de ruta. Los DTO también conservan sus
nombres públicos (`run`, `correo`, `rol`, `ruta`, `alt`), aunque internamente
las entidades y tablas usen la nomenclatura canónica.

---

## 9. Índices y restricciones relevantes

- `usuario (run)`, `usuario (correo)`.
- `perfume (slug)`, `perfume (codigo)`.
- `categoria (nombre)`, `categoria (slug)` y `CHECK` del color hexadecimal.
- `etiqueta (nombre, tipo)`.
- `blog (slug)` y `blog_imagen (blog_id, imagen_id)`.
- `catalogo_bloque_item (bloque_id, perfume_id)`.
- Índices de consulta por `categoria_id`, `marca_id`, `activo`, `etiqueta_id`,
  `nota_id`, `pedido.usuario_id`, `pedido.estado` y claves foráneas de detalle,
  pagos, blogs y catálogos.
- Todas las FK usan `RESTRICT` salvo las relaciones de detalle y contenido, que
  usan `CASCADE`, y `pedido.usuario_id`, que usa `SET NULL`.
