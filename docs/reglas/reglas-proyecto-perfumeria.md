# Reglas y especificación del proyecto — Perfumería Agencia Proyecta

> **Estado:** reglas acordadas con el usuario, alineadas al encargo académico
> `DSY1104 EFT - Anexo 1 Instrucciones.pdf` (Desarrollo Fullstack II).
> **Ubicación temporal:** `/home/roman/.opencode/plan/` (modo Plan).
> Al pasar a modo Build, este documento se mueve al repositorio
> (`AgenciaProyecta_web/docs/REGLAS.md`).

Convenciones:

- **DEBE**: requisito obligatorio.
- **PUEDE**: opcional.
- **NO DEBE**: prohibido.
- **DECISIÓN ABIERTA**: falta confirmar; no implementar sin acordarlo.

---

## 0. Contexto académico (leer primero)

El proyecto es, a la vez:

1. La **Evaluación Final Transversal (EFT)** de *Desarrollo Fullstack II*
   (DSY1104), con entregas parciales 1 (30 %), 2 (30 %) y 3 (40 %).
2. Un proyecto de **portafolio** y una base para una tienda real de perfumería.

El encargo exige:

| Entrega | Foco | Exigencias principales |
|---|---|---|
| **1 (30 %)** | HTML, CSS, JavaScript | Vistas tienda + admin, formularios validados en JS, carrito en `localStorage`, repo GitHub público del frontend, documento ERS v1. |
| **2 (30 %)** | React + pruebas | Migración a React, datos simulados con CRUD, Bootstrap responsivo, vistas nuevas (categorías, checkout, ofertas), Jasmine + Karma, ERS v2 y cobertura de testing. |
| **3 (40 %)** | Backend + integración | Spring Boot + MySQL, API REST versionada, Swagger, Spring Security + JWT, roles, integración con React, repo GitHub público del backend, ERS final, manual de usuario, documentación de APIs e integración. |

Reglas académicas que condicionan el diseño:

- El backend **DEBE** ser **Spring Boot** (Java) con base de datos relacional
  **MySQL**. No se acepta Node/Next.js/Laravel como backend.
- El frontend **DEBE** ser **React** (se usará Vite) y **Bootstrap** para el
  diseño responsivo.
- **DEBE** existir autenticación y autorización con **JWT** y **Spring
  Security**, con roles `ADMINISTRADOR`, `VENDEDOR` y `CLIENTE`.
- La API **DEBE** estar versionada (`/api/v1/...`) y documentada con
  **Swagger/OpenAPI**.
- **DEBE** haber **pruebas unitarias** y un documento de cobertura. El encargo
  pide Jasmine + Karma en frontend y JUnit en backend. **Decisión del usuario:**
  se usará **Vitest + React Testing Library** en el frontend (desviación
  documentada) y **JUnit** en el backend.
- El proyecto se desarrolla en equipo (máximo 3), con repositorios públicos y
  commits claros.
- La propuesta personalizada (perfumería) **DEBE** ser aprobada por el docente
  antes de continuar.

> **Riesgo identificado:** el repo actual
> `https://github.com/Zack1Roman1/AgenciaProyecta_web.git` rechaza el `push`
> (`403` para el usuario `ropadron-byte`). Hay que recuperar permisos y crear
> además un repo público para el backend.

---

## 1. Visión

Construir una **tienda online de perfumes** con panel de administración, capaz
de:

1. **Vender** perfumes con carrito, checkout, pedidos y pago con MercadoPago.
2. **Organizar** el catálogo (perfumes, marcas, categorías, etiquetas, notas,
   presentaciones, precios, stock e imágenes).
3. **Filtrar** por género, marca, línea, categoría, familia, descriptor, nota,
   temporada, precio, stock, oferta y colección.
4. Crear **tops/colecciones propias** (listas ordenadas) independientes de los
   Tops del catálogo original.
5. **Generar automáticamente un catálogo PDF/PNG** desde la base de datos, con
   filtros, títulos, imágenes, colores, logo y diseño, parecido al catálogo de
   Canva.
6. Mostrar la **ficha de compra** de cada perfume con la estética de las fichas
   del catálogo original.

La **base de datos es la fuente de verdad**. El PDF de Canva, el JSON y el CSV
son material de origen o exportaciones; el sistema **NO DEBE** depender de
ellos para funcionar.

---

## 2. Alcance

### 2.1 Incluye

**Tienda pública**

- Home con hero, productos destacados y navegación.
- Catálogo de productos con búsqueda y filtros.
- Categorías (secciones del catálogo) y ofertas.
- Detalle de producto con ficha estilo catálogo y selector de presentación.
- Carrito persistido en `localStorage` y checkout.
- Resultado de compra exitosa / fallida.
- Registro e inicio de sesión de clientes.
- Nosotros, Blogs (listado + 2 detalles) y Contacto.

**Panel administrativo**

- Dashboard con reporte (ventas, pedidos, stock crítico, usuarios).
- Mantenedores de productos, usuarios, perfumes, marcas, categorías, líneas,
  etiquetas, notas, temporadas, imágenes, colecciones, catálogos, blogs,
  mensajes y pedidos.
- Alertas de stock crítico.
- Roles y permisos.
- Generador de catálogos con preview y descarga.

**Backend**

- API REST versionada, Swagger, JWT, validaciones.
- MySQL con migraciones, seeds y MER.
- Carga de imágenes.
- Integración MercadoPago (sandbox y producción).
- Documentación de APIs e integración.

**Catálogo automático**

- Plantilla parametrizable y preview.
- Exportación PDF/PNG/ZIP.
- Plantillas guardadas y archivos generados versionados.

### 2.2 No incluye (por ahora)

- Facturación electrónica (boleta/factura tributaria).
- App móvil nativa.
- Multi-idioma.
- Recomendador con IA.
- Editor libre tipo Canva desde cero (el MVP usa plantilla parametrizable; el
  editor por bloques queda para una fase posterior).
- Dependencia del PDF/Canva para funcionar.
- Reposición automática de stock o compras a proveedores.

---

## 3. Stack definitivo

| Capa | Tecnología | Versión objetivo |
|---|---|---|
| Frontend | React + Vite + JavaScript/TypeScript + Bootstrap 5 | React 19, Vite 7, Bootstrap 5.3 |
| Ruteo | React Router | 7 |
| HTTP | Axios | 1.x |
| Backend | Spring Boot (Java) + Maven | Spring Boot 3.4+, Java 21 |
| Persistencia | Spring Data JPA + Hibernate + Flyway | MySQL 8 |
| Seguridad | Spring Security + JWT (jjwt) + BCrypt | — |
| Documentación API | springdoc-openapi (Swagger UI) | 2.x |
| Pagos | MercadoPago Checkout Pro (preferencias + webhook) | API v1 |
| Base de datos | MySQL 8 (InnoDB, `utf8mb4`) | 8.x |
| Imágenes | Local en desarrollo / volumen persistente de Railway en producción | — |
| Pruebas frontend | Vitest + React Testing Library + jsdom | — |
| Pruebas backend | JUnit 5 + Mockito + MockMvc + Testcontainers | — |
| Despliegue backend | Railway (Docker + MySQL plugin) | — |
| Despliegue frontend | Vercel | — |
| CI | GitHub Actions | — |

**Repositorios:**

- `AgenciaProyecta_web` → frontend React, documentación y dataset de origen.
- `AgenciaProyecta_api` (nuevo) → backend Spring Boot, migraciones, MER y seed.

Ambos **DEBEN** ser públicos para la entrega.

---

## 4. Reglas de datos

- **R1. La base de datos manda.** El catálogo PDF, el JSON y el CSV son
  exportaciones. La base **NO DEBE** tener campos `fuente`, `pagina` ni
  `ranking_pdf`.
- **R2. Conservar la grafía del catálogo.** Nombres, marcas, notas y
  descripciones se guardan tal como aparecen, incluidas sus variantes:
  `GIORGO ARMANI`, `DOLCE&GABANNA`, `VICTORNOX`, `MOSCHINNO`, `LANCOME`,
  `CITRICO`, `CALIDO`, `AVAINILLADO`, `FARENHEIT`. No corregir por criterio
  externo sin una decisión explícita.
- **R3. No inventar datos.** Si un dato no existe, se guarda `NULL` o vacío.
  No se rellena con suposiciones ni con textos como “TODO”.
- **R4. `temporada` es opcional.** Es un campo nullable y filtrable. Valores
  permitidos: `primavera`, `verano`, `otoño`, `invierno`, `todo_el_año`.
  Un perfume puede no tener temporada. Al filtrar por una estación se incluyen
  también los perfumes con `todo_el_año`.
- **R5. Imágenes.** Cada perfume PUEDE tener una imagen principal y una galería.
  Si no tiene imagen, se usa un placeholder de la marca o del catálogo.
- **R6. Precio y stock van en la presentación vendible.** Un perfume PUEDE tener
  una o varias tallas (30/50/100 ml), cada una con SKU, precio y stock propios.
  El catálogo muestra el perfume; la tienda vende `producto`.
- **R7. Los Tops son colecciones.** Un top es una lista ordenada con nombre
  propio. **NO DEBE** ser una fila de perfume ni un campo fijo del catálogo. Los
  Tops del PDF se cargan solo como colecciones iniciales de ejemplo.
- **R8. Deduplicar al migrar.** Fichas idénticas se fusionan. Si dos fichas
  comparten nombre y marca pero son variantes reales, se distinguen por género,
  línea o presentación, y se documenta la decisión.
- **R9. Integridad.** Claves foráneas, transacciones, `utf8mb4`, timestamps en
  UTC y borrado lógico (`deleted_at`) cuando aplique.
- **R10. Sin duplicación innecesaria.** La familia olfativa principal sale de la
  primera etiqueta; las demás son descriptores. No se guarda dos veces la misma
  información salvo decisión de rendimiento documentada.
- **R11. Datos de usuario.** Se validan en frontend **y** backend con las reglas
  de la sección 6.2 (RUN, correo, largo de campos, dominio permitido). El RUN se
  guarda normalizado: sin puntos ni guion, con K mayúscula.
- **R12. Precio histórico.** `pedido_item` guarda copia de nombre, SKU,
  presentación y precio al momento de la compra. Cambios posteriores de precio
  no alteran pedidos antiguos.
- **R13. Ofertas.** El precio de oferta vive en `producto` (`precio_oferta`,
  `oferta_desde`, `oferta_hasta`). Una oferta solo aplica si está vigente y el
  producto está activo. `precio_oferta` DEBE ser menor o igual a `precio`.
- **R14. Stock.** El stock se descuenta cuando el pago es aprobado, no al crear
  el pedido. Si el pago se rechaza o el pedido se cancela, no se descuenta o se
  repone. Nunca se vende stock negativo.
- **R15. Roles.** Un usuario tiene un solo rol: `ADMINISTRADOR`, `VENDEDOR` o
  `CLIENTE`. Los permisos se validan en el backend; el frontend solo oculta
  opciones.
- **R16. Reglas académicas configurables.** Los dominios de correo permitidos y
  el largo de contraseña del encargo se implementan como configuración
  (`app.validacion.*`) para poder relajarlos en producción sin reescribir el
  código. Ver decisión abierta 3 y 4.

---

## 5. Modelo de datos (MySQL)

### 5.1 Entidades

**Catálogo olfativo**

| Tabla | Propósito |
|---|---|
| `marca` | Casa comercial (`CAROLINA HERRERA`, `DOLCE&GABANNA`, etc.). |
| `genero` | `Hombre`, `Mujer`, `Mixto`. |
| `linea` | `Formales`, `Formales Amaderados`, `Juveniles`, `Premium`, `Tops`. |
| `categoria` | Sección comercial del catálogo (7 secciones sin Tops); alimenta la vista “Categorías”. |
| `etiqueta` | Etiquetas olfativas: familia principal y descriptores. |
| `perfume` | Ficha central del perfume. |
| `perfume_etiqueta` | Etiquetas de un perfume, con `orden` y `es_principal`. |
| `nota` | Nota olfativa. |
| `perfume_nota` | Notas de un perfume, con `orden`. |
| `imagen` | Imagen principal y galería de un perfume. |
| `producto` | Presentación vendible: SKU, ml, precio, oferta, stock, stock crítico. |

**Comercio y usuarios**

| Tabla | Propósito |
|---|---|
| `rol` | `ADMINISTRADOR`, `VENDEDOR`, `CLIENTE`. |
| `usuario` | Datos de acceso y perfil (RUN, nombre, correo, rol, dirección). |
| `region` / `comuna` | Ubicación de Chile, para el formulario de usuario y envío. |
| `coleccion` | Top o lista propia (pública o privada). |
| `coleccion_item` | Perfumes de una colección, con posición. |
| `pedido` | Cabecera de compra con dirección y totales congelados. |
| `pedido_item` | Detalle con nombre, SKU y precio históricos. |
| `pago` | Transacción MercadoPago (preferencia, pago externo, estado, payload). |

**Contenido y catálogos**

| Tabla | Propósito |
|---|---|
| `blog` | Noticias/datos curiosos: título, slug, descripción corta, contenido, imagen. |
| `mensaje_contacto` | Mensajes del formulario de contacto. |
| `catalogo` | Configuración de un catálogo a generar. |
| `catalogo_bloque` | Bloques del catálogo (portada, texto, grilla, ficha, top). |
| `catalogo_bloque_item` | Perfumes o productos de un bloque. |
| `catalogo_archivo` | PDF/PNG generado, con fecha y hash. |
| `configuracion` | Ajustes de tienda no secretos (logo, moneda, envío, textos). |

### 5.2 Campos mínimos

**`perfume`**

```text
id
nombre
slug                  -- único, para URL
marca_id
genero_id
linea_id
categoria_id
descripcion           -- texto del catálogo, sin comillas
temporada             -- NULL | primavera | verano | otoño | invierno | todo_el_año
activo
created_at
updated_at
deleted_at
```

**`producto`** (presentación vendible)

```text
id
perfume_id
codigo                -- SKU único, mínimo 3 caracteres (código del encargo)
presentacion          -- "30 ml", "50 ml", "100 ml"
ml
precio                -- DECIMAL(12,2) >= 0
precio_oferta         -- NULL | DECIMAL(12,2) <= precio
oferta_desde / oferta_hasta
moneda                -- CLP por defecto
stock                 -- INT >= 0
stock_critico         -- INT >= 0, NULL si no aplica
activo
created_at / updated_at / deleted_at
```

> El “nombre del producto” que pide el encargo se obtiene del perfume
> (`perfume.nombre + " " + producto.presentacion`). No se duplica en la tabla;
> se expone con una vista/consulta `vista_producto`.

**`usuario`**

```text
id
run                   -- único, sin puntos ni guion, 7-9 caracteres, RUT válido
nombre                -- máx. 50
apellidos             -- máx. 100
correo                -- único, máx. 100, dominio permitido
password_hash         -- BCrypt
fecha_nacimiento      -- NULL
rol_id                -- ADMINISTRADOR | VENDEDOR | CLIENTE
region_id / comuna_id
direccion             -- máx. 300
telefono              -- NULL
activo
created_at / updated_at / deleted_at
```

**`pedido`**

```text
id
codigo                -- código legible único (ej. AP-2026-000123)
usuario_id            -- NULL si compra como invitado
cliente_nombre / cliente_correo / cliente_telefono
region_id / comuna_id
direccion_envio       -- copia congelada
tipo_entrega          -- retiro | domicilio
costo_envio
subtotal / total
estado                -- pendiente | pagado | rechazado | preparando | enviado | entregado | cancelado
metodo_pago           -- mercadopago | manual
created_at / updated_at
```

**`pago`**

```text
id
pedido_id
proveedor             -- mercadopago
preferencia_id
pago_externo_id
estado                -- pendiente | aprobado | rechazado | reembolsado
monto
payload_json          -- respuesta cruda para auditoría
created_at / updated_at
```

### 5.3 Reglas del modelo

- `perfume.slug` y `producto.codigo` son únicos.
- `perfume` NO DEBE guardar `pagina`, `fuente`, `ranking` ni `columna`.
- `perfume_etiqueta` guarda todas las etiquetas en orden; la principal es la
  familia olfativa.
- `perfume_nota` conserva el orden de la línea de notas.
- `temporada` es un `ENUM` nullable en `perfume`. Si más adelante se necesita
  más de una estación, se migra a N:M sin romper la API.
- `imagen` DEBE tener `perfume_id`, `ruta`, `tipo` (`principal`/`galeria`),
  `orden`, `alt`, `ancho`, `alto`. Solo una principal por perfume.
- `producto` DEBE tener al menos una presentación activa para poder venderse.
- `coleccion` DEBE tener `nombre`, `slug` único, `descripcion`, `publica`,
  `orden`, `created_by`.
- `coleccion_item` DEBE tener `coleccion_id`, `perfume_id`, `posicion`; sin
  perfumes repetidos en la misma colección.
- `pedido_item` DEBE guardar copia de nombre, SKU y precio.
- Todas las tablas usan `id BIGINT UNSIGNED AUTO_INCREMENT`.
- Fechas en UTC; la interfaz muestra hora de Chile.
- `producto` usa bloqueo optimista (`@Version`) para evitar sobreventa.

### 5.4 Índices y restricciones

- Índices en todas las claves foráneas.
- `perfume`: `nombre`, `activo`, `temporada`, `categoria_id`, `marca_id`,
  `genero_id`, `linea_id`.
- `producto`: `codigo` (único), `activo`, `precio`, `stock`, `perfume_id`.
- `usuario`: `run` (único), `correo` (único), `rol_id`.
- `pedido`: `codigo` (único), `estado`, `usuario_id`, `created_at`.
- `coleccion`: `publica`, `slug` (único).
- `UNIQUE (nombre, marca_id, genero_id, linea_id)` en `perfume`, salvo variante
  documentada.
- `FULLTEXT` opcional en `perfume.nombre` y `perfume.descripcion`; para 104
  fichas basta `LIKE`.

### 5.5 MER

- Se mantiene como **DBML** en `AgenciaProyecta_backend/docs/modelo/mer.dbml` y
  se exporta a Mermaid/PNG.
- **DEBE** regenerarse cuando cambie una migración.
- Herramientas: DBeaver, MySQL Workbench o `dbml-renderer`.
- El MER no se escribe a mano en el PDF: se genera desde el esquema.

---

## 6. Reglas funcionales

### 6.1 Tienda pública

| Vista | Contenido mínimo |
|---|---|
| Home | Logo, menú, carrito, hero, productos destacados, footer. |
| Productos | Grilla con imagen, nombre, precio, botón añadir; filtros. |
| Categorías | Productos separados por categoría. |
| Ofertas | Productos con oferta vigente. |
| Detalle | Ficha estilo catálogo, presentaciones, precio, stock, añadir al carrito. |
| Blogs | Listado (imagen, título, descripción corta) + 2 detalles. |
| Nosotros | Historia de la empresa y del equipo. |
| Contacto | Formulario validado; guarda mensaje. |
| Registro / Login | Formularios validados; JWT. |
| Carrito | Ítems, cantidades, subtotales, total; persistido en `localStorage`. |
| Checkout | Datos de envío, tipo de entrega, resumen, pago. |
| Resultado | Compra exitosa y compra fallida. |

Reglas:

- Búsqueda por texto y filtros por género, marca, línea, categoría, familia,
  descriptor, nota, temporada, precio, stock, oferta y colección.
- Orden por nombre, marca, precio, novedad o posición manual.
- La ficha DEBE mostrar imagen, nombre, marca, etiquetas, notas, descripción,
  temporada (si existe), precio, stock y botón de compra.
- URL con `slug` legible.
- SEO básico: título, meta descripción, imagen social y sitemap.
- Responsive con Bootstrap; accesible (foco, labels, contraste, `alt`).

### 6.2 Validaciones (frontend y backend)

**Login**

| Campo | Regla |
|---|---|
| Correo | Requerido, máx. 100, solo `@duoc.cl`, `@profesor.duoc.cl`, `@gmail.com`. |
| Contraseña | Requerida, entre 4 y 10 caracteres. |

**Registro / Usuario (admin)**

| Campo | Regla |
|---|---|
| RUN | Requerido, RUT chileno válido, sin puntos ni guion, 7-9 caracteres (`19011022K`). |
| Nombre | Requerido, máx. 50. |
| Apellidos | Requerido, máx. 100. |
| Correo | Requerido, máx. 100, dominios permitidos. |
| Fecha de nacimiento | Opcional. |
| Tipo de usuario | Select: Administrador, Vendedor, Cliente (solo vista admin). |
| Región / Comuna | Select dependiente; región carga sus comunas. |
| Dirección | Requerida, máx. 300. |

**Contacto**

| Campo | Regla |
|---|---|
| Nombre | Requerido, máx. 100. |
| Correo | Requerido, máx. 100, dominios permitidos. |
| Comentario | Requerido, máx. 500. |

**Producto (admin)**

| Campo | Regla |
|---|---|
| Código | Requerido, texto, mín. 3, sin máximo. |
| Nombre | Requerido, máx. 100 (viene del perfume). |
| Descripción | Opcional, máx. 500. |
| Precio | Requerido, decimal, mín. 0 (0 = gratis), sin máximo. |
| Stock | Requerido, entero, mín. 0, sin máximo. |
| Stock crítico | Opcional, entero, mín. 0. Alerta si `stock <= stock_critico`. |
| Categoría | Requerido, select. |
| Imagen | Opcional. |

**Carrito** (reglas de negocio)

- Un ítem por `producto`; al repetir se suma la cantidad.
- Cantidad mínima 1 y máxima igual al stock disponible.
- No se puede agregar un producto inactivo o sin stock.
- El carrito se guarda en `localStorage` y se revalida contra la API al cargar.
- Al confirmar pago aprobado se vacía; si el pago falla, se conserva.

### 6.3 Panel administrativo

- Dashboard con: ventas del mes, pedidos por estado, productos activos,
  productos con stock crítico, usuarios registrados y más vendidos.
- Mantenedores: productos, usuarios, perfumes, marcas, categorías, líneas,
  etiquetas, notas, temporadas, imágenes, colecciones, catálogos, blogs,
  mensajes y pedidos.
- El menú del vendedor **solo** muestra productos (lista y detalle) y pedidos
  (lista y detalle). El backend rechaza el resto con `403`.
- El administrador tiene acceso total.
- El cliente **solo** accede a la tienda; no entra al panel.
- Alertas de stock crítico visibles en dashboard y listado de productos.

### 6.4 Tops y colecciones

- El usuario PUEDE crear, editar, duplicar y eliminar colecciones.
- Cada colección tiene nombre, descripción, portada opcional, visibilidad y
  orden de perfumes.
- Se PUEDE arrastrar y soltar para ordenar.
- Un perfume PUEDE estar en varias colecciones.
- Los Tops del PDF se cargan como colecciones iniciales:
  `Tops Dulces Otoño 2025` y `Tops Cítricos Otoño 2025`.
- Las colecciones NO DEBEN modificar los datos del perfume.

### 6.5 Carrito, checkout, pedidos y pagos

- Checkout con datos del cliente, dirección, región/comuna y tipo de entrega
  (`retiro` o `domicilio`).
- Si el usuario está autenticado, el formulario se autocompleta.
- El pedido se crea en estado `pendiente`; se descuenta stock al aprobarse el
  pago.
- MercadoPago Checkout Pro:
  1. Backend crea preferencia con ítems, `external_reference = pedido.id`,
     `back_urls` y `notification_url`.
  2. Cliente es redirigido a MercadoPago.
  3. Webhook valida firma, consulta el pago y actualiza `pago` y `pedido`.
  4. Se redirige a compra exitosa o fallida.
- Estados: `pendiente`, `pagado`, `rechazado`, `preparando`, `enviado`,
  `entregado`, `cancelado`.
- No se puede vender un producto sin stock.
- El pedido guarda precio histórico.
- Si no hay credenciales de MercadoPago, el MVP PUEDE operar en modo manual
  (transferencia/coordinación) sin romper el flujo.

### 6.6 Generador de catálogos

Configuración mínima:

```text
nombre
titulo
subtitulo
formato           -- A4 vertical, A4 horizontal, cuadrado, story
portada           -- imagen o color
logo
paleta            -- primario, secundario, fondo, texto
tipografias
bloques[]         -- portada, texto, sección, grilla, ficha, top, imagen
opciones          -- mostrar notas, descripción, temporada, precio, stock
```

Cada bloque PUEDE obtener perfumes de:

- un filtro guardado (género, marca, familia, temporada, precio, stock, etc.);
- una selección manual;
- una colección/top existente.

Reglas:

- Preview en vivo antes de generar.
- Guardar plantilla y duplicarla.
- Exportar PDF, PNG por página o ZIP.
- Cada generación crea un `catalogo_archivo` nuevo; no se sobrescribe.
- Un catálogo de 104 fichas DEBE generarse en menos de 60 segundos.
- El diseño del MVP es una **plantilla parametrizable** (colores, títulos,
  logo, campos visibles, orden y filtros). El editor libre por bloques queda
  para una fase posterior.
- Las imágenes salen de `imagen`; si falta, se usa placeholder.
- La generación NO DEBE depender de Canva ni de editar archivos a mano.
- **MVP de exportación:** preview en React y descarga con impresión del
  navegador (PDF vectorial) + `html-to-image`/`jszip` para PNG/ZIP. La
  generación server-side con Playwright queda como mejora (decisión abierta 2).

### 6.7 Ficha de compra “estilo catálogo”

- Componente compartido `FichaPerfume` para web y catálogo.
- La página de producto reutiliza la estética: etiquetas verticales, notas,
  descripción, imagen y datos de marca.
- Se añaden precio, stock, selector de presentación y botón de compra.
- La versión web DEBE ser responsive y accesible; no es una copia literal del
  PDF.

---

## 7. Reglas técnicas

### 7.1 API REST

- Base: `/api/v1`.
- Recursos:
  `auth`, `usuarios`, `perfumes`, `productos`, `marcas`, `categorias`,
  `lineas`, `generos`, `etiquetas`, `notas`, `temporadas`, `imagenes`,
  `colecciones`, `catalogos`, `pedidos`, `pagos`, `blogs`, `contacto`,
  `regiones`, `comunas`, `admin/dashboard`.
- Validación de entrada con Jakarta Validation; errores consistentes
  (`ProblemDetail`).
- Paginación y orden en listados.
- Swagger UI en `/swagger-ui/index.html` y OpenAPI en `/v3/api-docs`.
- Versionado en la ruta y documentado en Swagger.

### 7.2 Seguridad

- Spring Security + JWT (`Authorization: Bearer`).
- Contraseñas con BCrypt.
- Roles con `@PreAuthorize` / reglas por ruta.
- CORS restringido a Vercel y `localhost`.
- Rate limit en login, registro y contacto.
- Validación de subidas (tipo real, tamaño, nombre UUID).
- Secretos solo en variables de entorno (Railway/Vercel).
- HTTPS obligatorio en producción.
- Backups de MySQL y de imágenes.
- El panel NO DEBE ser público.
- La contraseña de 4-10 caracteres es una regla académica; se documenta el
  riesgo y se deja configurable (ver decisión abierta sobre contraseña).

### 7.3 Imágenes

- Formatos: JPG, PNG, WebP; máximo 10 MB.
- Convertir a WebP y generar miniaturas (400 px y 1200 px).
- Nombre de archivo UUID.
- `alt` obligatorio.
- Validar tipo real, no solo extensión.
- En desarrollo: carpeta local servida por Spring.
- En producción: **volumen persistente de Railway** (decisión acordada).
- Guardar en la BD la ruta relativa y servir la imagen con URL del backend.
- Mantener una interfaz `StorageService` para poder migrar a R2/S3 sin cambiar
  el dominio.
- Configurar CORS para la exportación de catálogos en el navegador.

### 7.4 Migraciones y seeds

- Flyway versionado (`V1__...sql`, `V2__...sql`).
- Seed idempotente desde `catalogo/perfumes.json` (104 fichas).
- El JSON de origen NO se modifica.
- Campos desconocidos se importan como `NULL` o vacío.
- `temporada` se importa como `NULL`; se completa después desde el panel.
- Los Tops del PDF se importan como colecciones.
- Deduplicar fichas idénticas y reportar decisiones.
- Seeds adicionales: roles, regiones/comunas de Chile, categorías, líneas,
  géneros, 2 blogs de ejemplo y usuario administrador inicial.
- El usuario admin inicial se crea con contraseña por variable de entorno y
  cambio obligatorio en el primer ingreso (o seed documentado).

### 7.5 Convenciones

- Tablas y columnas `snake_case`, dominio en español.
- PK `id`; FK `<tabla>_id`.
- Booleanos `activo`, `publica`, `es_principal`.
- Fechas `created_at`, `updated_at`, `deleted_at`.
- Java: paquetes por dominio (`perfume`, `producto`, `pedido`, ...), DTOs
  separados de entidades.
- React: `camelCase` variables/funciones, `PascalCase` componentes, carpetas
  por feature.
- Commits en español, descriptivos y atómicos.
- No subir `node_modules`, `target`, `.env`, archivos generados ni imágenes
  subidas.

### 7.6 Calidad y pruebas

- **Frontend:** **Vitest** + React Testing Library + jsdom. Probar renderizado,
  props, estado, eventos, carrito y validaciones. El PDF pide Jasmine + Karma;
  se usa Vitest por decisión del usuario y se documenta la desviación.
- **Backend:** JUnit 5 + Mockito + MockMvc; Testcontainers MySQL para
  integración; JaCoCo para cobertura.
- **E2E opcional:** Playwright para compra y generación de catálogo.
- Cobertura mínima objetivo: 60 % en servicios críticos.
- Lint y formato: ESLint/Prettier y Checkstyle/Spotless.
- Definición de terminado: migración + seed + MER + pruebas + documentación.

### 7.7 CI/CD y entornos

- GitHub Actions:
  - Backend: `mvn verify` con MySQL de servicio.
  - Frontend: `npm ci`, `npm run test:ci`, `npm run build`.
- Railway:
  - Servicio MySQL 8.
  - Servicio backend desde `AgenciaProyecta_api` con `Dockerfile`
    (`eclipse-temurin:21`), Flyway al arrancar.
  - Variables: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`,
    `MP_ACCESS_TOKEN`, `MP_PUBLIC_KEY`, `MP_WEBHOOK_SECRET`,
    `STORAGE_*`, `CORS_ORIGINS`.
- Vercel:
  - Build Vite, variable `VITE_API_URL`.
  - Dominio de producción en CORS.
- Webhook MercadoPago apuntando a
  `https://<backend>/api/v1/pagos/webhook`.

---

## 8. Reglas de trabajo para agentes y colaboradores

- Leer primero `README.md`, `catalogo/VARIABLES.md`, `catalogo/PENDIENTES.md`
  y este documento.
- No cambiar datos del catálogo sin confirmación.
- Cualquier cambio de esquema requiere: migración, actualización del MER y
  ajuste del seed.
- No introducir dependencias del PDF/Canva en el código de producción.
- No inventar campos, precios, stock ni temporadas.
- No hacer `push` sin verificar permisos del remoto.
- Antes de implementar una **DECISIÓN ABIERTA**, preguntar.
- Mantener este documento actualizado cuando cambie una regla.
- Respetar la separación frontend/backend y los contratos de la API.

---

## 9. Fases de implementación

**Fase 0 — Preparación**

- Confirmar propuesta con el docente.
- Recuperar permisos del repo frontend y crear repo backend público.
- Estructura inicial: React + Vite + Bootstrap y Spring Boot + MySQL.
- Docker Compose local (MySQL + backend + frontend).

**Fase 1 — Entrega 1 (30 %)**

- Vistas HTML/CSS/JS: home, productos, detalle, carrito, registro, login,
  nosotros, blogs, contacto, admin.
- Validaciones JS y carrito en `localStorage`.
- ERS v1 y repo público.

**Fase 2 — Entrega 2 (30 %)**

- Migración a React + Vite + Bootstrap.
- Datos simulados con CRUD en JS.
- Vistas de categorías, ofertas y checkout.
- Pruebas Vitest + React Testing Library y documento de cobertura.
- ERS v2.

**Fase 3 — Entrega 3 (40 %)**

- Esquema MySQL, Flyway, seed desde `perfumes.json`, MER.
- API REST `/api/v1` + Swagger.
- Spring Security + JWT + roles.
- Integración React ↔ Spring Boot.
- Pedidos, stock y MercadoPago.
- ERS final, manual de usuario, documentación de APIs e integración.

**Fase 4 — Catálogo automático**

- Plantilla parametrizable, preview y exportación PDF/PNG/ZIP.
- Plantillas guardadas y archivos versionados.

**Fase 5 — Pulido y portafolio**

- SEO, accesibilidad, backups, CI/CD, dominio y documentación final.
- Preparar demo y capturas para portafolio.

---

## 10. Criterios de aceptación

**Académicos**

- [ ] Frontend React + Vite + Bootstrap, responsive, con todas las vistas.
- [ ] Backend Spring Boot + MySQL con API `/api/v1` y Swagger.
- [ ] JWT + Spring Security con roles Administrador, Vendedor y Cliente.
- [ ] Validaciones de la sección 6.2 implementadas en frontend y backend.
- [ ] Carrito en `localStorage` y checkout funcional.
- [ ] Pruebas Vitest (frontend) y JUnit (backend) con documento de cobertura.
- [ ] Repos públicos de frontend y backend, ERS, manual y documentación de API.

**Del producto**

- [ ] Los 104 perfumes están en MySQL, sin duplicados no documentados y con la
      grafía del catálogo.
- [ ] `temporada` existe como campo opcional y se puede filtrar.
- [ ] Se pueden crear tops/colecciones propias y ordenar sus perfumes.
- [ ] Se puede asociar imagen principal y galería a cada perfume.
- [ ] El catálogo público filtra por género, marca, línea, categoría, familia,
      etiqueta, nota, temporada, precio, stock y oferta.
- [ ] Se genera un PDF/PNG descargable con filtros, título, colores, logo e
      imágenes, sin editar el archivo a mano.
- [ ] La página de compra reutiliza el diseño de ficha del catálogo.
- [ ] Un pedido descuenta stock y guarda el precio histórico.
- [ ] MercadoPago actualiza el pedido por webhook (o modo manual documentado).
- [ ] El MER refleja el esquema real y se regenera con las migraciones.
- [ ] No hay secretos ni archivos generados en el repositorio.

---

## 11. Decisiones cerradas

| Tema | Decisión |
|---|---|
| Stack | React + Vite + Bootstrap (Vercel) / Spring Boot + MySQL (Railway) |
| Pagos | MercadoPago Checkout Pro, con modo manual de respaldo |
| Presentaciones | Varias tallas por perfume (`producto`) |
| Imágenes | Volumen persistente de Railway |
| Envíos | Retiro en tienda + delivery propio |
| Pruebas frontend | Vitest + React Testing Library (desviación documentada del PDF) |
| API | REST versionada `/api/v1` + Swagger |
| Roles | Administrador, Vendedor, Cliente |

---

## 12. Estructura oficial de carpetas

El proyecto se organiza en **dos repositorios públicos** dentro del workspace:

```text
/home/roman/Descargas/AgenciaProyecta/
├── AgenciaProyecta_web/          # repo frontend (existente)
├── AgenciaProyecta_api/          # repo backend (nuevo)
└── Info/                         # material original (fuera de los repos)
```

### 12.1 Frontend — `AgenciaProyecta_web`

```text
AgenciaProyecta_web/
├── catalogo/                     # dataset fuente y documentación de extracción
│   ├── perfumes.json
│   ├── perfumes.csv
│   ├── categorias.json
│   ├── VARIABLES.md
│   ├── PENDIENTES.md
│   └── fuente_claude/
├── docs/
│   ├── REGLAS.md                 # este documento
│   ├── ERS.md
│   ├── TESTING.md
│   ├── MANUAL_USUARIO.md
│   └── assets/
├── public/
│   ├── favicon.svg
│   ├── logo.svg
│   └── placeholders/
├── src/
│   ├── api/                      # una capa por recurso
│   │   ├── axiosClient.js
│   │   ├── auth.api.js
│   │   ├── usuarios.api.js
│   │   ├── perfumes.api.js
│   │   ├── productos.api.js
│   │   ├── taxonomia.api.js
│   │   ├── colecciones.api.js
│   │   ├── pedidos.api.js
│   │   ├── pagos.api.js
│   │   ├── catalogos.api.js
│   │   ├── blogs.api.js
│   │   ├── contacto.api.js
│   │   └── dashboard.api.js
│   ├── assets/
│   │   ├── fonts/
│   │   └── styles/
│   │       ├── variables.css
│   │       ├── base.css
│   │       ├── components.css
│   │       └── catalog.css
│   ├── components/
│   │   ├── common/               # Button, Input, Modal, Spinner, Pagination
│   │   ├── layout/               # Navbar, Footer, AdminLayout, Sidebar
│   │   ├── catalog/              # FichaPerfume, PerfumeCard, PerfumeFilters, TagBadge
│   │   ├── cart/                 # CartDrawer, CartItem, CartSummary
│   │   ├── checkout/             # CheckoutForm, DeliverySelector, OrderSummary
│   │   ├── admin/                # DataTable, CrudModal, StockBadge, ImageUploader
│   │   └── generator/            # CatalogPreview, CatalogBlock, PalettePicker
│   ├── context/
│   │   ├── AuthContext.jsx
│   │   ├── CartContext.jsx
│   │   └── ToastContext.jsx
│   ├── data/                     # entrega 1/2: datos simulados
│   │   ├── productos.mock.js
│   │   └── blogs.mock.js
│   ├── hooks/
│   │   ├── useAuth.js
│   │   ├── useCart.js
│   │   ├── useDebounce.js
│   │   ├── useForm.js
│   │   └── usePagination.js
│   ├── pages/
│   │   ├── public/               # Home, Products, ProductDetail, Categories,
│   │   │                         # Offers, Collections, About, BlogList,
│   │   │                         # BlogDetail, Contact, NotFound
│   │   ├── auth/                 # LoginPage, RegisterPage
│   │   ├── checkout/             # CartPage, CheckoutPage, Success, Failure
│   │   └── admin/
│   │       ├── DashboardPage.jsx
│   │       ├── products/         # ProductListPage, ProductFormPage
│   │       ├── perfumes/         # PerfumeListPage, PerfumeFormPage
│   │       ├── users/            # UserListPage, UserFormPage
│   │       ├── orders/           # OrderListPage, OrderDetailPage
│   │       ├── collections/      # CollectionListPage, CollectionFormPage
│   │       ├── catalogs/         # CatalogListPage, CatalogBuilderPage
│   │       ├── blogs/            # BlogListPage, BlogFormPage
│   │       ├── messages/         # MessageListPage
│   │       ├── taxonomy/         # marcas, categorías, líneas, etiquetas,
│   │       │                     # notas, temporadas
│   │       └── settings/         # SettingsPage
│   ├── router/
│   │   ├── AppRouter.jsx
│   │   └── ProtectedRoute.jsx
│   ├── services/
│   │   ├── auth.service.js
│   │   ├── cart.service.js       # localStorage
│   │   ├── catalogExport.service.js  # PDF/PNG/ZIP
│   │   ├── format.service.js     # CLP, fechas, slugs
│   │   └── validators.service.js # RUN, correo, producto, contacto
│   ├── test/
│   │   ├── setup.js
│   │   ├── components/
│   │   ├── pages/
│   │   └── services/
│   ├── utils/
│   │   ├── constants.js
│   │   ├── env.js
│   │   ├── regiones.js
│   │   ├── rut.js
│   │   └── storage.js
│   ├── App.jsx
│   └── main.jsx
├── .env.example
├── .gitignore
├── eslint.config.js
├── index.html
├── package.json
├── vite.config.js
└── README.md
```

### 12.2 Backend — `AgenciaProyecta_backend`

```text
AgenciaProyecta_backend/
├── docs/
│   ├── modelo/                   # MER canónico y diagrama
│   │   ├── mer.dbml
│   │   ├── mer.md
│   │   ├── mer-diagrama.svg
│   │   └── mer-diagrama.png
│   ├── planes/                   # planes de implementación
│   └── reglas/                   # reglas de negocio
├── src/
│   ├── main/
│   │   ├── java/cl/agenciaproyecta/api/
│   │   │   ├── AgenciaProyectaApiApplication.java
│   │   │   ├── config/           # Security, CORS, OpenAPI, Storage, MercadoPago
│   │   │   ├── security/         # JWT, UserDetails, filtros
│   │   │   ├── common/           # errores, DTOs base, utilidades
│   │   │   ├── auth/
│   │   │   ├── usuario/
│   │   │   ├── ubicacion/        # regiones y comunas
│   │   │   ├── catalogo/
│   │   │   │   ├── marca/
│   │   │   │   ├── genero/
│   │   │   │   ├── linea/
│   │   │   │   ├── categoria/
│   │   │   │   ├── etiqueta/
│   │   │   │   ├── nota/
│   │   │   │   ├── perfume/
│   │   │   │   └── imagen/
│   │   │   ├── producto/
│   │   │   ├── coleccion/
│   │   │   ├── pedido/
│   │   │   ├── pago/
│   │   │   ├── generador/        # catálogos PDF/PNG
│   │   │   ├── blog/
│   │   │   ├── contacto/
│   │   │   ├── configuracion/
│   │   │   ├── dashboard/
│   │   │   └── storage/
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-dev.yml
│   │       ├── application-prod.yml
│   │       ├── db/migration/     # V1__...sql, V2__...sql
│   │       └── seed/
│   │           ├── perfumes.json
│   │           ├── regiones_comunas.json
│   │           ├── blogs.json
│   │           └── taxonomia.json
│   └── test/java/cl/agenciaproyecta/api/
│       ├── auth/
│       ├── perfume/
│       ├── producto/
│       ├── pedido/
│       ├── pago/
│       └── integration/          # Testcontainers MySQL
├── .env.example
├── .gitignore
├── Dockerfile
├── docker-compose.yml
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

Reglas de la estructura:

- Cada carpeta de `pages/` corresponde a una ruta del router.
- Cada recurso de la API tiene su carpeta en el backend con entidad, repositorio,
  servicio, controlador y DTOs.
- `catalogo/` es la fuente de extracción; `AgenciaProyecta_api/src/main/resources/seed/`
  es la copia que consume el backend.
- `Info/` y el PDF del encargo NO se suben a los repositorios.
- `docs/` de cada repo se entrega junto al proyecto académico.

---

## 13. Decisiones abiertas

1. **Generación de catálogos:** exportación en el navegador vs microservicio
   Playwright en Railway (ver comparación en la conversación).
2. **Contraseña:** mantener 4-10 del encargo o subir a 8-64 en producción
   (configurable).
3. **Dominios de correo:** mantener `@duoc.cl`, `@profesor.duoc.cl`,
   `@gmail.com` en producción o abrir a cualquier dominio (configurable).
4. **MercadoPago:** cuenta y credenciales de sandbox/producción, y webhook
   público.
5. **Aprobación del docente** para la propuesta personalizada de perfumería.
6. **Permisos de GitHub** y creación del repo backend.
7. **Tops del PDF:** se cargan como colecciones de ejemplo (recomendado) o se
   descartan.
8. **Temporada:** un solo valor por perfume (actual) o N:M en el futuro.
