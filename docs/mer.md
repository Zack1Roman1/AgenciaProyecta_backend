# MER objetivo — Agencia Proyecta

**Estado:** diseño objetivo, aún no aplicado a la base.
**Fuente canónica:** [`mer.dbml`](mer.dbml) (DBML).
**Referencias:** `AgenciaProyecta_web/reglas/01-MODELO-DATOS.md`,
`AgenciaProyecta_web/reglas/00-REGLAS-GENERALES.md` y
`AgenciaProyecta_web/reglas/02-REGLAS-NEGOCIO.md`.

> Las referencias apuntan al repositorio hermano `AgenciaProyecta_web`; no se
> enlazan con rutas relativas porque cada repositorio se publica por separado.

> Este documento describe el **modelo al que queremos llegar**. Las migraciones
> `V1` y `V2` y el código actual todavía usan la nomenclatura legacy
> (`id_usuario`, `tipo_usuario`, `contrasenia`, `imagen_url`, `contacto`).
> La alineación real se hará en una migración nueva, con su seed y sus pruebas.

---

## 1. Resumen

| Elemento | Cantidad |
|---|---:|
| Tablas | 28 |
| Enumeraciones | 9 |
| Relaciones (`Ref`) | 33 |
| Grupos visuales | 3 |

Grupos:

1. **Catálogo olfativo:** marcas, géneros, líneas, etiquetas, notas, perfumes,
   imágenes, presentaciones y colecciones.
2. **Usuarios y comercio:** roles, ubicación, usuarios, pedidos, detalle y pagos.
3. **Contenido y generador:** blogs, contacto, catálogos, bloques, archivos y
   configuración.

El **carrito no se persiste**: vive en `localStorage` y se revalida contra
`producto` en cada carga. No hay tabla `carrito`.

---

## 2. Mapa general

```mermaid
erDiagram
  region ||--o{ comuna : contiene
  rol ||--o{ usuario : asigna
  comuna ||--o{ usuario : ubica

  marca ||--o{ perfume : fabrica
  genero ||--o{ perfume : clasifica
  linea ||--o{ perfume : agrupa
  perfume ||--o{ perfume_etiqueta : tiene
  etiqueta ||--o{ perfume_etiqueta : aplica
  perfume ||--o{ perfume_nota : tiene
  nota ||--o{ perfume_nota : compone
  perfume ||--o{ perfume_imagen : muestra
  imagen ||--o{ perfume_imagen : asset
  perfume ||--o{ producto : presenta

  usuario ||--o{ coleccion : crea
  imagen ||--o{ coleccion : portada
  coleccion ||--o{ coleccion_item : ordena
  perfume ||--o{ coleccion_item : integra

  usuario ||--o{ pedido : realiza
  pedido ||--o{ pedido_item : contiene
  producto ||--o{ pedido_item : vendido
  pedido ||--o{ pago : registra

  usuario ||--o{ blog : escribe
  blog ||--o{ blog_imagen : muestra
  imagen ||--o{ blog_imagen : asset

  usuario ||--o{ catalogo : crea
  catalogo ||--o{ catalogo_bloque : compone
  catalogo ||--o{ catalogo_archivo : genera
  catalogo_bloque ||--o{ catalogo_bloque_item : selecciona
  coleccion ||--o{ catalogo_bloque : referencia
  perfume ||--o{ catalogo_bloque_item : incluye
  producto ||--o{ catalogo_bloque_item : incluye
```

`mensaje_contacto` y `configuracion` no tienen relaciones: son tablas aisladas
que se muestran en el módulo de contenido. Los diagramas por módulo muestran los
campos principales. El detalle completo —tipos, nulos, defaults, índices y
`on delete`— está en `mer.dbml`.

---

## 3. Usuarios y comercio

```mermaid
erDiagram
  rol {
    bigint id PK
    varchar nombre UK
    datetime created_at
    datetime updated_at
  }
  region {
    int id PK
    varchar nombre UK
  }
  comuna {
    int id PK
    int region_id FK
    varchar nombre
  }
  usuario {
    bigint id PK
    varchar run UK
    varchar nombre
    varchar apellidos
    varchar correo UK
    varchar password_hash
    date fecha_nacimiento
    bigint rol_id FK
    int comuna_id FK
    varchar direccion
    varchar telefono
    boolean activo
    datetime deleted_at
  }
  pedido {
    bigint id PK
    varchar codigo UK
    bigint usuario_id FK
    varchar cliente_nombre
    varchar cliente_correo
    varchar cliente_telefono
    int comuna_id FK
    varchar direccion_envio
    enum tipo_entrega
    decimal costo_envio
    decimal subtotal
    decimal total
    enum estado
    enum metodo_pago
  }
  pedido_item {
    bigint id PK
    bigint pedido_id FK
    bigint producto_id FK
    varchar nombre
    varchar sku
    varchar presentacion
    decimal precio_unitario
    int cantidad
    decimal subtotal
  }
  pago {
    bigint id PK
    bigint pedido_id FK
    varchar proveedor
    varchar preferencia_id
    varchar pago_externo_id
    enum estado
    decimal monto
    json payload_json
  }

  region ||--o{ comuna : contiene
  rol ||--o{ usuario : asigna
  comuna ||--o{ usuario : ubica
  usuario ||--o{ pedido : realiza
  pedido ||--o{ pedido_item : contiene
  pedido ||--o{ pago : registra
```

Reglas:

- Un usuario tiene **un solo rol**: `ADMINISTRADOR`, `VENDEDOR` o `CLIENTE`.
- `run` se guarda normalizado (sin puntos ni guion, K mayúscula) y es único.
- `correo` es único; los dominios permitidos se validan en la aplicación.
- `usuario` y `pedido` guardan solo `comuna_id`; la región se obtiene con
  `comuna.region`. No se duplica `region_id` ni se permite un par
  región/comuna incoherente.
- `pedido` congela los datos del cliente, la dirección y los totales. La región
  y la comuna se leen desde `comuna`; si más adelante se necesita el valor
  histórico, se agrega un snapshot en una migración nueva.
- `pedido_item` conserva nombre, SKU, presentación y precio históricos aunque el
  producto se elimine (`producto_id` pasa a `NULL`).
- El stock se descuenta al aprobar el pago, no al crear el pedido.
- Si no hay credenciales de MercadoPago, `metodo_pago = manual` y
  `pago.proveedor = manual` permiten operar sin romper el flujo.

---

## 4. Catálogo olfativo

```mermaid
erDiagram
  marca {
    bigint id PK
    varchar nombre UK
    boolean activo
  }
  genero {
    bigint id PK
    varchar nombre UK
    int orden
    boolean activo
  }
  linea {
    bigint id PK
    varchar nombre UK
    int orden
    boolean activo
  }
  etiqueta {
    bigint id PK
    varchar nombre UK
    boolean activo
  }
  nota {
    bigint id PK
    varchar nombre UK
    boolean activo
  }
  perfume {
    bigint id PK
    varchar nombre
    varchar slug UK
    bigint marca_id FK
    bigint genero_id FK
    bigint linea_id FK
    text descripcion
    enum temporada
    boolean activo
    datetime deleted_at
  }
  perfume_etiqueta {
    bigint id PK
    bigint perfume_id FK
    bigint etiqueta_id FK
    int orden
    boolean es_principal
  }
  perfume_nota {
    bigint id PK
    bigint perfume_id FK
    bigint nota_id FK
    int orden
  }
  imagen {
    bigint id PK
    varchar ruta UK
    varchar alt
    int ancho
    int alto
  }
  perfume_imagen {
    bigint id PK
    bigint perfume_id FK
    bigint imagen_id FK
    enum tipo
    int orden
  }
  producto {
    bigint id PK
    bigint perfume_id FK
    varchar codigo UK
    varchar presentacion
    int ml
    decimal precio
    decimal precio_oferta
    datetime oferta_desde
    datetime oferta_hasta
    char moneda
    int stock
    int stock_critico
    boolean activo
    int version
  }
  coleccion {
    bigint id PK
    varchar nombre
    varchar slug UK
    text descripcion
    bigint imagen_id FK
    boolean publica
    int orden
    bigint usuario_id FK
  }
  coleccion_item {
    bigint id PK
    bigint coleccion_id FK
    bigint perfume_id FK
    int posicion
  }

  marca ||--o{ perfume : fabrica
  genero ||--o{ perfume : clasifica
  linea ||--o{ perfume : agrupa
  perfume ||--o{ perfume_etiqueta : tiene
  etiqueta ||--o{ perfume_etiqueta : aplica
  perfume ||--o{ perfume_nota : tiene
  nota ||--o{ perfume_nota : compone
  perfume ||--o{ perfume_imagen : muestra
  imagen ||--o{ perfume_imagen : asset
  perfume ||--o{ producto : presenta
  imagen ||--o{ coleccion : portada
  coleccion ||--o{ coleccion_item : ordena
  perfume ||--o{ coleccion_item : integra
```

Reglas:

- `perfume` **no** guarda `pagina`, `fuente`, `ranking` ni `columna`.
- La familia olfativa principal es la etiqueta con `es_principal = true`; el
  resto son descriptores. Debe existir como máximo una principal por perfume
  (se valida en la aplicación, porque MySQL no tiene índices parciales).
- `perfume_nota.orden` conserva el orden de la línea de notas.
- `temporada` es un `ENUM` nullable:
  `primavera`, `verano`, `otoño`, `invierno`, `todo_el_año`.
- `producto` es la presentación vendible. El nombre visible es
  `perfume.nombre + " " + presentacion` y la descripción es
  `perfume.descripcion`; no se duplican en la tabla.
- `producto.version` implementa bloqueo optimista para evitar sobreventa.
- `precio_oferta` es nullable y debe ser `<= precio`; la vigencia se controla con
  `oferta_desde` y `oferta_hasta`.
- `coleccion` y `coleccion_item` representan los Tops. Un perfume puede estar en
  varias colecciones y no se repite dentro de la misma.
- La categoría **no se persiste**: se deriva de `genero + linea`. El endpoint
  `GET /categorias` la calcula y el orden de las secciones sale de
  `genero.orden` y `linea.orden`.
- Las fichas que existen únicamente en Tops no tienen sección comercial. Se
  conservan su género y línea del dataset, pero su presencia se representa con
  `coleccion_item`; el endpoint de categorías no inventa una sección para ellas.

---

## 5. Contenido y generador de catálogos

```mermaid
erDiagram
  usuario {
    bigint id PK
    varchar nombre
  }
  imagen {
    bigint id PK
    varchar ruta UK
    varchar alt
  }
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
    enum tipo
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
    varchar titulo
    varchar subtitulo
    enum formato
    varchar portada
    varchar logo
    json paleta_json
    json tipografias_json
    json opciones_json
    bigint usuario_id FK
  }
  catalogo_bloque {
    bigint id PK
    bigint catalogo_id FK
    enum tipo
    varchar titulo
    varchar subtitulo
    text contenido
    int orden
    json filtro_json
    json configuracion_json
    bigint imagen_id FK
    bigint coleccion_id FK
  }
  catalogo_bloque_item {
    bigint id PK
    bigint bloque_id FK
    bigint perfume_id FK
    bigint producto_id FK
    int posicion
  }
  catalogo_archivo {
    bigint id PK
    bigint catalogo_id FK
    varchar ruta
    enum formato
    varchar hash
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
  usuario ||--o{ catalogo : crea
  catalogo ||--o{ catalogo_bloque : compone
  catalogo ||--o{ catalogo_archivo : genera
  catalogo_bloque ||--o{ catalogo_bloque_item : selecciona
  imagen ||--o{ catalogo_bloque : ilustra
  coleccion ||--o{ catalogo_bloque : referencia
  perfume ||--o{ catalogo_bloque_item : incluye
  producto ||--o{ catalogo_bloque_item : incluye
```

Reglas:

- Cada generación crea un `catalogo_archivo` nuevo; no se sobrescribe.
- `catalogo_bloque_item` usa **exactamente uno** de `perfume_id` o
  `producto_id` (se valida en la aplicación).
- Un bloque puede obtener perfumes por filtro guardado (`filtro_json`), por
  selección manual (`catalogo_bloque_item`) o por colección
  (`coleccion_id`).
- `configuracion` guarda solo ajustes no secretos. Los secretos viven en
  variables de entorno.
- `mensaje_contacto` es la tabla del formulario de contacto; reemplaza a
  `contacto`.

---

## 6. Inventario de tablas

| # | Tabla | Propósito |
|---:|---|---|
| 1 | `rol` | Roles del sistema. |
| 2 | `region` | Regiones de Chile. |
| 3 | `comuna` | Comunas de Chile, dependientes de región. |
| 4 | `usuario` | Acceso y perfil. |
| 5 | `marca` | Casa comercial. |
| 6 | `genero` | Hombre, Mujer, Mixto. |
| 7 | `linea` | Formales, Formales Amaderados, Juveniles, Premium, Tops. |
| 8 | `etiqueta` | Familia olfativa o descriptor. |
| 9 | `nota` | Nota olfativa. |
| 10 | `perfume` | Ficha central. |
| 11 | `perfume_etiqueta` | Etiquetas ordenadas y familia principal. |
| 12 | `perfume_nota` | Notas ordenadas. |
| 13 | `imagen` | Activo de imagen compartido. |
| 14 | `perfume_imagen` | Imagen principal y galería por perfume. |
| 15 | `producto` | Presentación vendible con SKU, precio y stock. |
| 16 | `coleccion` | Top o lista propia. |
| 17 | `coleccion_item` | Perfumes ordenados de una colección. |
| 18 | `pedido` | Cabecera de compra. |
| 19 | `pedido_item` | Detalle histórico de la compra. |
| 20 | `pago` | Transacción y auditoría del pago. |
| 21 | `blog` | Artículo del blog. |
| 22 | `blog_imagen` | Imagen principal y galería por blog. |
| 23 | `mensaje_contacto` | Mensajes del formulario. |
| 24 | `catalogo` | Configuración de un catálogo a generar. |
| 25 | `catalogo_bloque` | Bloque del catálogo. |
| 26 | `catalogo_bloque_item` | Selección manual de perfumes o productos. |
| 27 | `catalogo_archivo` | PDF/PNG/ZIP generado. |
| 28 | `configuracion` | Ajustes de tienda no secretos. |

### Enumeraciones

| Enum | Valores |
|---|---|
| `temporada` | `primavera`, `verano`, `otoño`, `invierno`, `todo_el_año` |
| `tipo_imagen` | `principal`, `galeria` |
| `tipo_entrega` | `retiro`, `domicilio` |
| `estado_pedido` | `pendiente`, `pagado`, `rechazado`, `preparando`, `enviado`, `entregado`, `cancelado` |
| `metodo_pago` | `mercadopago`, `manual` |
| `estado_pago` | `pendiente`, `aprobado`, `rechazado`, `reembolsado` |
| `formato_catalogo` | `a4_vertical`, `a4_horizontal`, `cuadrado`, `story` |
| `tipo_bloque` | `portada`, `texto`, `seccion`, `grilla`, `ficha`, `top`, `imagen` |
| `formato_archivo` | `pdf`, `png`, `zip` |

---

## 7. Decisiones de diseño y desviaciones documentadas

1. **Nomenclatura canónica.** Se usan `rol`, `password_hash`,
   `mensaje_contacto` y `<tabla>_id`. V1/V2 y el código actual se alinearán
   después con una migración nueva; una migración ya aplicada no se edita.
2. **Imágenes normalizadas.** `01-MODELO-DATOS.md` describe `imagen` con
   `perfume_id`, `tipo` y `orden`. Para no duplicar el mismo archivo entre
   perfumes y blogs, el MER separa el activo (`imagen`) de la relación
   (`perfume_imagen`, `blog_imagen`), que conserva `tipo` y `orden`. Se mantiene
   la regla de **una sola imagen principal** por perfume y por blog, validada en
   la aplicación.
3. **`region` y `comuna` usan `INT`.** Su PK es el código oficial (región 1–16 y
   CUT de la comuna), no un autoincremental. El resto de las tablas usa
   `BIGINT UNSIGNED AUTO_INCREMENT`.
4. **Región derivada de la comuna.** `usuario` y `pedido` guardan solo
   `comuna_id`; la región se obtiene con `comuna.region`. Así la base no puede
   aceptar un par región/comuna incoherente. Si un pedido histórico necesita la
   región de la época, se evaluará un snapshot en una migración nueva.
5. **Categoría derivada de género + línea.** No existe la tabla `categoria` ni
   `perfume.categoria_id`. La categoría es una vista calculada; `genero.orden` y
   `linea.orden` conservan el orden de las secciones del catálogo.
6. **`perfume` tiene clave de identidad**
   `UNIQUE (nombre, marca_id, genero_id, linea_id)`. Es la misma clave que usa la
   auditoría del catálogo para detectar duplicados. `slug` también es único: si
   dos variantes comparten nombre y marca, el generador debe añadir género o
   línea al slug (por ejemplo, `212-sexy-hombre` y `212-sexy-mujer`).
7. **`producto.version`.** `01-MODELO-DATOS.md` pide bloqueo optimista
   (`@Version`) pero no lo lista entre los campos; se agrega como `int` con
   default `0`.
8. **`pago.proveedor` es `VARCHAR`, no un enum.** Permite `mercadopago` y el
   modo manual de respaldo sin una migración de enum.
9. **`coleccion.usuario_id`.** Reemplaza al `created_by` conceptual de las
   reglas para mantener la convención de FK `<tabla>_id`.
10. **`catalogo` usa columnas `json`.** `paleta_json`, `tipografias_json`,
    `opciones_json`, `filtro_json` y `configuracion_json` representan la
    configuración variable del generador sin crear una tabla por opción.
11. **Sin tablas ni campos prohibidos.** No existen `carrito`, `fuente`,
    `pagina`, `ranking_pdf`, `columna`, `perfume_imagen_url` ni
    `blog_imagen_url`.
12. **Borrado lógico.** `usuario`, `perfume`, `producto`, `blog` y `catalogo`
    usan `deleted_at`. Las tablas de unión e históricos dependen de su padre.
13. **Vista opcional `vista_producto`.** El nombre visible del producto se
    obtiene por consulta o vista; no se materializa ni se duplica en `producto`.

---

## 8. Conflictos del seed que el MER debe respetar

El MER no modifica datos. Estos puntos se resolverán al construir el seed, no
en el diseño de tablas:

1. **104 fichas de origen:** 92 de secciones normales y 12 de Tops.
2. **Cuatro pares idénticos** comparten la clave de identidad y deben fusionarse
   (regla R8):
   - `212 SEXY` / `CAROLINA HERRERA` / Mujer / Juveniles (páginas 21 y 22).
   - `212 VIP ROSÉ` / `CAROLINA HERRERA` / Mujer / Juveniles (21 y 22).
   - `BIG PONY 4` / `RALPH LAUREN` / Mujer / Juveniles (21 y 22).
   - `LADY BOSS` / `HUGO BOSS` / Mujer / Juveniles (22 y 25).
3. **Dos perfumes solo-Tops** no tienen ficha base: `PHANTOM` y
   `EMPORIO ARMANI`. Deben crearse como fichas sin sección comercial y
   enlazarse a su colección; la categoría no se persiste y el endpoint de
   categorías no debe inventar una sección para ellos.
4. **Tops ambiguos:** `212 SEXY` y `LIGHT BLUE` tienen más de una ficha base
   (Hombre y Mujer). El Top no indica cuál elegir; hay que decidirlo o incluir
   ambas variantes. No se inventa la respuesta.
5. **Sin precios, mililitros ni stock.** El dataset no trae esos datos. El seed
   puede crear perfumes, marcas, etiquetas y notas; los `producto` se completan
   desde el panel. No se inventan precios.
6. **`temporada` vacía en las 104 fichas.** Se importa como `NULL` y se completa
   después desde el panel.
7. **Duplicados legítimos por nombre y marca.** La mayoría de los 20 casos son
   variantes reales por género o línea, por ejemplo `212 SEXY` Hombre (página 3)
   frente a Mujer (21/22) y `LIGHT BLUE` Hombre (12) frente a Mujer (27). No se
   fusionan.
8. **Grafía del catálogo.** Marcas, nombres, notas y descripciones se conservan
   tal como están, incluidas variantes como `CITRICO` / `CÍTRICO` y
   `DOLCE&GABBANA` / `DOLCE&GABANNA`.

### Conteo esperado y tensión con el criterio de aceptación

| Camino | Perfumes | Colecciones |
|---|---:|---:|
| Cada ficha de Top se guarda como perfume propio | 100 | 2 |
| Los Tops se enlazan a la ficha base que ya existe (recomendado) | 90 | 2 |

- **100** = 104 fichas − 4 pares idénticos fusionados.
- **90** = 88 fichas base únicas + 2 fichas solo-Tops (`PHANTOM` y
  `EMPORIO ARMANI`). Los otros 10 Tops se enlazan con `coleccion_item` a su
  ficha base, sin duplicar el perfume.

El criterio de aceptación “los 104 perfumes están en MySQL” debe leerse como
**104 fichas de origen**, no como 104 filas finales: R7 dice que los Tops son
colecciones y R8 obliga a deduplicar. Antes del seed hay que confirmar si se
adopta el camino de 90 (recomendado, sin duplicación) o el de 100 (cada ficha
Top como perfume propio). El MER soporta ambos; no se decide por su cuenta.

---

## 9. Validación

Validado con `@dbml/core` 13.1.0:

- El archivo `mer.dbml` parsea sin errores.
- 28 tablas, 33 relaciones, 9 enums y 3 grupos.
- La exportación a MySQL genera 28 tablas, 33 claves foráneas, enums, índices y
  claves únicas correctas.
- Los valores `otoño` y `todo_el_año` se escriben entre comillas en DBML para
  que el parser los acepte; el SQL generado conserva la tilde y la eñe.
- Los 4 bloques Mermaid de este documento se validaron con `mermaid.parse`
  (Mermaid 11 + jsdom): 4/4 sin errores.

Para regenerar el diagrama:

```bash
# DBML a SQL (referencia, no migración)
npx @dbml/cli dbml2sql docs/mer.dbml --mysql -o /tmp/mer.sql

# DBML a imagen (requiere conexión o CLI de dbdiagram)
# Pegar docs/mer.dbml en https://dbdiagram.io
```

Los bloques Mermaid de este documento son una vista simplificada. Si hay una
diferencia, **manda `mer.dbml`**.

---

## 10. Siguiente paso (no incluido aquí)

1. Aprobar este MER.
2. Crear una migración nueva `V3__modelo_canonico.sql` (o el número que
   corresponda) que transforme el esquema legacy al canónico.
3. Ajustar entidades, repositorios, servicios, controladores y pruebas.
4. Crear el seed idempotente desde `catalogo/perfumes.json`, sin modificar el
   JSON de origen.
5. Regenerar `mer.dbml` y este documento si cambia el esquema.
