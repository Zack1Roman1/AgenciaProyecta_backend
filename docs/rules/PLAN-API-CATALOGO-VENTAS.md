# PLAN — API de catálogo, ventas, pagos, catálogos y dashboard

**Proyecto:** Agencia Proyecta — Backend
**Repositorio:** `/home/roman/Descargas/AgenciaProyecta/AgenciaProyecta_backend`
**Repositorio hermano (frontend/documentación):** `/home/roman/Descargas/AgenciaProyecta/AgenciaProyecta_web`
**Fecha:** 2026-12-03
**Estado:** plan de implementación para handoff. No se ha modificado código en modo plan.
**Rama actual:** `main`

> Este documento es autocontenido. Otra IA debe poder ejecutarlo sin leer la conversación
> original. Si algo no coincide con el código actual, **primero inspeccionar el código** y
> después ajustar este plan; no improvisar rutas ni nombres.

---

## 0. Cómo retomar este trabajo

1. Leer este plan completo.
2. Verificar el estado del repositorio:

   ```bash
   cd /home/roman/Descargas/AgenciaProyecta/AgenciaProyecta_backend
   git status --short
   ./mvnw test
   ```

   La suite base debe estar en verde antes de empezar. Al cierre del contexto eran
   **233 tests, 0 fallos**.

3. Revisar los archivos de referencia:
   - `docs/mer.md` y `docs/mer.dbml`: modelo canónico.
   - `src/main/resources/db/migration/V1__esquema_inicial.sql`: esquema actual.
   - `src/main/resources/db/migration/V2__datos_iniciales.sql`: seed de catálogo.
   - `src/main/java/cl/agenciaproyecta/api/security/SecurityConfig.java`: reglas fail-closed.
   - `README.md`: alcance actual.
   - `../AgenciaProyecta_web/documentacion/API.md`: contrato planificado del frontend.
   - `../AgenciaProyecta_web/reglas/02-REGLAS-NEGOCIO.md`: reglas de tienda y pagos.

4. Implementar por fases, compilando y ejecutando tests al final de cada una.
5. No cambiar las decisiones cerradas de la sección 2 sin autorización del usuario.

### Advertencia sobre la base de datos

`V1` y `V2` fueron reescritos. Si existe una base MySQL creada con versiones anteriores,
Flyway fallará por checksum. Para desarrollo local hay que **recrear la base** y volver a
aplicar `V1`, `V2` y la nueva `V3`. En tests Flyway está deshabilitado y H2 usa
`ddl-auto: create-drop`; no dependen de las migraciones.

Los cambios de modelo actuales están **sin commitear**. El commit sugerido para el estado
base es:

```text
Simplifica el modelo de datos y normaliza el RUN
```

No mezclar ese commit con la implementación de la API si se puede evitar.

---

## 1. Objetivo y alcance

Construir la API REST completa de:

1. **Catálogo olfativo:** perfumes, marcas, categorías, etiquetas, notas, temporadas e imágenes.
2. **Mantenedores:** CRUD de catálogo y configuración; regiones/comunas de solo lectura.
3. **Ventas:** checkout para invitados y clientes, pedidos, reserva/descuento de stock y token público.
4. **Pagos:** solo **MercadoPago Checkout Pro**, con webhook firmado y modo sandbox.
5. **Catálogos configurables:** CRUD de `catalogo`, `catalogo_bloque` y `catalogo_bloque_item`.
   Sin generación de archivos y sin endpoints de `catalogo_archivo`.
6. **Dashboard básico:** ventas del mes, pedidos por estado, stock crítico, usuarios y más vendidos.
7. **Documentación y pruebas** al mismo nivel que el código existente.

### Fuera de alcance de esta fase

- Generación server-side de PDF/HTML/CSV y descarga de `catalogo_archivo`.
- Carrito persistente en backend: el carrito sigue en `localStorage` del frontend.
- Pagos manuales, transferencia, efectivo, Webpay o reembolsos automáticos.
- Login con Google, Redis, correo SMTP, boletas y rate limiting.
- CRUD administrativo de regiones/comunas (son datos seed de solo lectura).
- Recuperación de contraseña.

---

## 2. Decisiones cerradas

| Tema | Decisión |
|---|---|
| Alcance | API completa: catálogo, mantenedores, imágenes, pedidos, pagos, catálogos/configuración y dashboard. |
| Checkout | Invitados y clientes autenticados. `pedido.usuario_id` puede ser `NULL`. |
| Pagos | Solo MercadoPago Checkout Pro. Sin flujo manual de respaldo. |
| Consulta de invitado | Token público aleatorio en `pedido.token_publico` (migración `V3`). |
| Bloques de catálogo | Selección manual de perfumes con orden. Sin filtros guardados. |
| Permisos | `ADMINISTRADOR` edita todo; `VENDEDOR` solo lectura de catálogo y pedidos; `CLIENTE` compra y gestiona su perfil/pedidos. |
| Rutas de perfumes | Público por slug (`/perfumes`, `/perfumes/{slug}`) y gestión por id (`/gestion/perfumes/{id}`). |
| Bajas de mantenedores | Borrado físico validado; si la marca/categoría/etiqueta/nota está asociada a algún perfume, se bloquea con `409`. |
| Pedidos | Sin campo `codigo`; se usa id numérico y fecha visible. |
| Dashboard | Métricas básicas incluidas. |
| Categorías/etiquetas | Las etiquetas cubren género, línea, familia y descriptores. No se recrean `genero` ni `linea`. |
| Catálogos | Solo configuración; `catalogo_archivo` queda sin endpoints. |
| Imágenes | Se extiende el módulo actual a `PERFUME`; se mantiene el patrón de `ImagenService`. |
| Respuesta paginada | Se mantiene `PageResponse` en español (`contenido`, `pagina`, `tamanio`, `totalElementos`, `totalPaginas`). |
| Errores | Se mantiene `ErrorResponse` (`timestamp`, `status`, `error`, `mensaje`, `ruta`, `detalles`). |

### Decisión técnica adicional: reserva de stock

La regla de negocio dice que el stock se descuenta al aprobarse el pago. Para no vender
dos veces la misma unidad mientras el cliente está en MercadoPago, se implementa una
**reserva temporal**:

- Al crear el pedido se incrementa `perfume.stock_reservado` y se marca
  `pedido.reserva_activa = true`.
- El stock físico (`perfume.stock`) recién baja cuando el pago es aprobado.
- Si el pago se rechaza, el pedido se cancela o vence, se libera la reserva.
- Un job libera reservas vencidas (`pedido.expira_at`).

Esto agrega columnas en `V3` y debe reflejarse en `docs/mer.md` y `docs/mer.dbml`.

---

## 3. Estado actual verificado

### Lo que ya existe

- Spring Boot 4.1.1, Java 21, MySQL 8.4, Flyway, H2 para tests.
- Login JWT, roles `ADMINISTRADOR`, `VENDEDOR`, `CLIENTE`.
- Usuarios, regiones/comunas (entidades y repositorios, sin endpoints), blogs, contacto e imágenes.
- `V1` con 24 tablas y `V2` con roles, 16 regiones, 346 comunas, 9 categorías, 34 marcas,
  57 etiquetas, 133 notas y 104 perfumes borradores (`ml = 0`, `activo = false`).
- Suite de 233 tests en verde.
- `PageResponse`, `ErrorResponse`, `GlobalExceptionHandler`, `SlugUtil`, `Roles`,
  `ImagenService`, `AlmacenamientoService` y `SecurityConfig` funcionando.

### Lo que falta

- Entidades JPA, repositorios, DTOs, mappers, servicios y controladores de catálogo.
- Endpoints de regiones/comunas para el checkout.
- Entidades y endpoints de pedidos, items y pagos.
- Integración MercadoPago.
- Entidades y endpoints de catálogos configurables y `configuracion`.
- Dashboard.
- Extensión de imágenes a perfumes.
- Pruebas y documentación de todo lo anterior.

### Archivos clave que se deben respetar

| Archivo | Rol |
|---|---|
| `security/SecurityConfig.java` | Reglas fail-closed; toda ruta nueva necesita regla explícita. |
| `service/ImagenService.java` | Patrón de subida, asociación, reemplazo y borrado de imágenes. |
| `service/BlogService.java` | Patrón de slug, autorización, CRUD y relaciones. |
| `controller/BlogController.java` | Patrón de rutas públicas y `/gestion/**`. |
| `exception/GlobalExceptionHandler.java` | Formato y códigos de error. |
| `dto/PageResponse.java` | Paginación en español. |
| `util/SlugUtil.java` | Generación de slugs. |
| `util/Roles.java` | Consulta de roles; se puede ampliar. |
| `docs/mer.md` / `docs/mer.dbml` | Modelo canónico a actualizar con `V3`. |

---

## 4. Convenciones obligatorias

### Paquetes y nombres

- Paquete base: `cl.agenciaproyecta.api`.
- Mantener la estructura actual: `config`, `controller`, `dto`, `entity`, `exception`,
  `mapper`, `repository`, `security`, `service`, `util`, `validation`.
- Nuevos paquetes permitidos:
  - `integration.mercadopago` para el cliente HTTP y sus DTOs.
  - `job` para tareas programadas.
- Entidades en singular: `Perfume`, `Marca`, `Pedido`, `Pago`, `Catalogo`.
- DTOs con sufijo `Request`, `Response` o `Resumen`.
- Rutas en plural y minúsculas: `/perfumes`, `/marcas`, `/pedidos`, `/catalogos`.
- JSON en `camelCase`; columnas en `snake_case`.

### Dinero, fechas y enums

- Dinero con `BigDecimal` y `DECIMAL(12,2)`. Moneda por defecto `CLP`.
- Fechas con `LocalDateTime`; zona horaria `America/Santiago` ya configurada.
- Enums persistidos como `String` con `@Enumerated(EnumType.STRING)`.
  - Para valores que la base guarda en minúscula (`estado`, `temporada`, `tipo` de bloque,
    método de pago) usar constantes de enum en minúscula, por ejemplo:
    `enum EstadoPedido { pendiente, pagado, preparando, enviado, entregado, cancelado }`.
  - Para `TipoEtiqueta` usar mayúsculas (`GENERO`, `LINEA`, `FAMILIA`, `DESCRIPTOR`),
    porque el `CHECK` de la tabla ya usa mayúsculas.
- No usar `double` para precios.

### Validación

- Jakarta Validation en los `Request`.
- Mensajes en español.
- Validar reglas de negocio en el servicio, no solo en el DTO.
- Un `?sort=campoInexistente` debe seguir devolviendo `400`, no `500`.
- Un recurso inexistente devuelve `404`; una regla de negocio, `409`; permisos, `403`.

### Transacciones

- Servicios con `@Transactional` para escritura y `@Transactional(readOnly = true)` para lectura.
- `open-in-view: false`: las colecciones lazy se deben inicializar dentro de la transacción.
- Usar `@BatchSize(size = 50)` en colecciones para evitar N+1.
- En operaciones de stock usar bloqueo pesimista (`@Lock(PESSIMISTIC_WRITE)`) y ordenar
  los ids de perfume antes de bloquear para evitar deadlocks.

### Documentación Swagger

- `@Tag` por controlador y `@Operation(summary = "...")` en cada endpoint.
- `@SecurityRequirements` en métodos públicos para quitar el candado de Swagger.
- `@ParameterObject Pageable` en listados.
- No documentar endpoints que no existan.

---

## 5. Migración `V3`

Crear `src/main/resources/db/migration/V3__reservas_token_mercadopago.sql`.

```sql
-- V3: token público de pedidos, reserva de stock y datos de MercadoPago.

ALTER TABLE pedido
    ADD COLUMN token_publico VARCHAR(64) NULL AFTER usuario_id,
    ADD COLUMN reserva_activa BOOLEAN NOT NULL DEFAULT FALSE AFTER estado,
    ADD COLUMN stock_descontado BOOLEAN NOT NULL DEFAULT FALSE AFTER reserva_activa,
    ADD COLUMN expira_at DATETIME(6) NULL AFTER updated_at,
    ADD CONSTRAINT uk_pedido_token_publico UNIQUE (token_publico);

ALTER TABLE perfume
    ADD COLUMN stock_reservado INT NOT NULL DEFAULT 0 AFTER stock,
    ADD CONSTRAINT ck_perfume_stock_reservado
        CHECK (stock_reservado >= 0 AND stock_reservado <= stock);

ALTER TABLE pago
    ADD COLUMN preferencia_id VARCHAR(255) NULL AFTER pedido_id,
    DROP CHECK ck_pago_metodo,
    ADD CONSTRAINT ck_pago_metodo
        CHECK (metodo IN ('tarjeta', 'transferencia', 'efectivo', 'webpay', 'mercadopago')),
    ADD CONSTRAINT uk_pago_referencia UNIQUE (referencia);

CREATE INDEX idx_pedido_created_at ON pedido (created_at);
CREATE INDEX idx_pedido_expira_at ON pedido (expira_at);
CREATE INDEX idx_pago_preferencia ON pago (preferencia_id);
CREATE INDEX idx_perfume_stock_activo ON perfume (activo, stock);
```

### Notas de la migración

- `pedido.token_publico` es `NULL` para pedidos antiguos; los nuevos siempre lo generan.
- `pedido.expira_at` se usa para liberar reservas abandonadas.
- `perfume.stock_reservado` nunca puede superar `perfume.stock`.
- `pago.referencia` guarda el id de pago de MercadoPago y es único.
- `pago.preferencia_id` guarda el id de la preferencia creada.
- `pago.metodo` ahora admite `mercadopago`.
- Si una base existente tiene referencias duplicadas en `pago`, la migración fallará;
  revisar antes de aplicarla. El seed actual no crea pagos.
- Actualizar `docs/mer.md` y `docs/mer.dbml` con estas columnas y con el ciclo de reserva.

### Configuración nueva en `application.yaml`

```yaml
mercadopago:
  access-token: ${MP_ACCESS_TOKEN:}
  public-key: ${MP_PUBLIC_KEY:}
  webhook-secret: ${MP_WEBHOOK_SECRET:}
  notification-url: ${MP_NOTIFICATION_URL:}
  back-url-success: ${MP_BACK_URL_SUCCESS:http://localhost:5173/compra/exito}
  back-url-failure: ${MP_BACK_URL_FAILURE:http://localhost:5173/compra/error}
  back-url-pending: ${MP_BACK_URL_PENDING:http://localhost:5173/compra/pendiente}
  sandbox: ${MP_SANDBOX:true}

app:
  pedidos:
    expira-minutos: 30
    liberar-reservas:
      enabled: true
      intervalo-ms: 300000
```

En `src/test/resources/application.yaml` agregar:

```yaml
app:
  pedidos:
    liberar-reservas:
      enabled: false
```

No agregar variables de MercadoPago a `ConfiguracionValidator`: la aplicación debe arrancar
sin credenciales y fallar solo al intentar crear una preferencia o procesar un webhook.

---

## 6. Fase 1 — Regiones, comunas y configuración

### 6.1 Regiones y comunas (público, solo lectura)

Las entidades y repositorios ya existen. Faltan endpoints para que el checkout pueda elegir
comuna.

Crear:

- `dto/RegionResponse.java` → `(Integer id, String nombre)`
- `dto/ComunaResponse.java` → `(Integer id, String nombre, Integer regionId)`
- `controller/UbicacionController.java` → `@RequestMapping("/api/v1")`
- `service/UbicacionService.java` (opcional; se puede resolver directo en el controlador).

Repositorios:

```java
// RegionRepository
List<Region> findAllByOrderByNombreAsc();

// ComunaRepository
List<Comuna> findByRegionIdOrderByNombreAsc(Integer regionId);
```

Endpoints:

| Método | Ruta | Respuesta | Acceso |
|---|---|---|---|
| GET | `/api/v1/regiones` | `List<RegionResponse>` | Público |
| GET | `/api/v1/regiones/{id}/comunas` | `List<ComunaResponse>` | Público |

Reglas:

- Si la región no existe, `404`.
- No hay CRUD de regiones/comunas en esta fase.
- El checkout valida `comunaId` contra la base al crear el pedido.

### 6.2 Configuración clave/valor

Entidad `Configuracion` (tabla `configuracion`):

```java
@Entity
@Table(name = "configuracion")
public class Configuracion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String clave;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String valor;
    @Column(length = 255)
    private String descripcion;
}
```

DTOs:

- `ConfiguracionRequest(String valor, String descripcion)`
- `ConfiguracionResponse(Long id, String clave, String valor, String descripcion)`

Servicio `ConfiguracionService`:

- `PageResponse<ConfiguracionResponse> listar(Pageable pageable)`
- `ConfiguracionResponse buscar(String clave)`
- `ConfiguracionResponse guardar(String clave, ConfiguracionRequest request)` — upsert.
- `void eliminar(String clave)`

Reglas:

- `clave` con `@Pattern(regexp = "^[a-z0-9][a-z0-9_.-]{1,99}$")`.
- `valor` obligatorio, máximo 16.000 caracteres.
- `PUT /api/v1/configuracion/{clave}` crea si no existe y actualiza si existe.
- Solo `ADMINISTRADOR`.
- No hay endpoint público de configuración en esta fase.

Endpoints:

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/configuracion` | ADMINISTRADOR |
| GET | `/api/v1/configuracion/{clave}` | ADMINISTRADOR |
| PUT | `/api/v1/configuracion/{clave}` | ADMINISTRADOR |
| DELETE | `/api/v1/configuracion/{clave}` | ADMINISTRADOR |

---

## 7. Fase 2 — Catálogo: entidades y repositorios

### 7.1 Entidades

Crear en `entity/`:

| Entidad | Tabla | Campos principales |
|---|---|---|
| `Marca` | `marca` | `id`, `nombre`, `slug`, `activo` |
| `Categoria` | `categoria` | `id`, `nombre`, `slug`, `color`, `precioBase`, `orden`, `activo` |
| `Etiqueta` | `etiqueta` | `id`, `nombre`, `tipo` (`TipoEtiqueta`), `orden`, `activo` |
| `Nota` | `nota` | `id`, `nombre`, `slug` |
| `Perfume` | `perfume` | ver abajo |
| `PerfumeEtiqueta` + `PerfumeEtiquetaId` | `perfume_etiqueta` | PK compuesta, `orden`, `esPrincipal` |
| `PerfumeNota` + `PerfumeNotaId` | `perfume_nota` | PK compuesta, `orden` |
| `PerfumeImagen` + `PerfumeImagenId` | `perfume_imagen` | PK compuesta, `tipo`, `orden` |

Enums en `entity/` o `dto/`:

```java
public enum TipoEtiqueta { GENERO, LINEA, FAMILIA, DESCRIPTOR }
public enum Temporada { primavera, verano, otono, invierno, todo_el_ano }
```

`Perfume`:

```java
@Entity
@Table(name = "perfume")
public class Perfume {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nombre;
    @Column(nullable = false, unique = true, length = 300)
    private String slug;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "marca_id", nullable = false)
    private Marca marca;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(columnDefinition = "TEXT")
    private String descripcion;
    @Column(nullable = false)
    private Integer ml = 0;
    @Column(nullable = false, unique = true, length = 60)
    private String codigo;
    @Column(name = "precio_individual", precision = 12, scale = 2)
    private BigDecimal precioIndividual;
    @Column(nullable = false, length = 3)
    private String moneda = "CLP";
    @Column(nullable = false)
    private Integer stock = 0;
    @Column(name = "stock_reservado", nullable = false)
    private Integer stockReservado = 0;
    @Column(name = "stock_critico", nullable = false)
    private Integer stockCritico = 0;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Temporada temporada;
    @Column(nullable = false)
    private Boolean activo = true;
    @Version
    @Column(nullable = false)
    private Long version;
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToMany(mappedBy = "perfume", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<PerfumeEtiqueta> etiquetas = new ArrayList<>();

    @OneToMany(mappedBy = "perfume", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<PerfumeNota> notas = new ArrayList<>();

    @OneToMany(mappedBy = "perfume", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<PerfumeImagen> imagenes = new ArrayList<>();
}
```

> `version` existe en la tabla con `DEFAULT 0`. Si Hibernate intenta insertar `NULL`, usar
> `@Column(nullable = false)` y `private Long version = 0L;` o dejar que `@Version` lo inicialice.
> Verificar con el test de contexto.

#### Claves compuestas

`perfume_etiqueta`, `perfume_nota` y `perfume_imagen` tienen PK compuesta. Mapear así:

```java
@Embeddable
public class PerfumeEtiquetaId implements Serializable {
    @Column(name = "perfume_id") private Long perfumeId;
    @Column(name = "etiqueta_id") private Long etiquetaId;
    // equals/hashCode obligatorios
}

@Entity
@Table(name = "perfume_etiqueta")
public class PerfumeEtiqueta {
    @EmbeddedId
    private PerfumeEtiquetaId id = new PerfumeEtiquetaId();

    @MapsId("perfumeId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfume_id")
    private Perfume perfume;

    @MapsId("etiquetaId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "etiqueta_id")
    private Etiqueta etiqueta;

    @Column(nullable = false) private Integer orden = 0;
    @Column(name = "es_principal", nullable = false) private Boolean esPrincipal = false;
}
```

Hacer lo mismo para `PerfumeNota` y `PerfumeImagen`. En `PerfumeImagen` agregar
`tipo` (`principal`/`galeria`) y `orden`. No agregar `id` surrogate: la tabla no lo tiene.

### 7.2 Repositorios

Crear en `repository/`:

```java
public interface MarcaRepository extends JpaRepository<Marca, Long> {
    Page<Marca> findByActivoTrue(Pageable pageable);
    Page<Marca> findByActivoTrueAndNombreContainingIgnoreCase(String q, Pageable pageable);
    Page<Marca> findByNombreContainingIgnoreCase(String q, Pageable pageable);
    List<Marca> findByActivoTrueOrderByNombreAsc();
    Optional<Marca> findBySlug(String slug);
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, Long id);
}

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    Page<Categoria> findByActivoTrue(Pageable pageable);
    Page<Categoria> findByActivoTrueAndNombreContainingIgnoreCase(String q, Pageable pageable);
    Page<Categoria> findByNombreContainingIgnoreCase(String q, Pageable pageable);
    List<Categoria> findByActivoTrueOrderByOrdenAscNombreAsc();
    Optional<Categoria> findBySlug(String slug);
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, Long id);
}

public interface EtiquetaRepository extends JpaRepository<Etiqueta, Long> {
    Page<Etiqueta> findByActivoTrue(Pageable pageable);
    Page<Etiqueta> findByTipoAndActivoTrue(TipoEtiqueta tipo, Pageable pageable);
    Page<Etiqueta> findByTipo(TipoEtiqueta tipo, Pageable pageable);
    Page<Etiqueta> findByActivoTrueAndNombreContainingIgnoreCase(String q, Pageable pageable);
    Page<Etiqueta> findByTipoAndNombreContainingIgnoreCase(TipoEtiqueta tipo, String q, Pageable pageable);
    List<Etiqueta> findByActivoTrueOrderByOrdenAscNombreAsc();
    boolean existsByNombreIgnoreCaseAndTipo(String nombre, TipoEtiqueta tipo);
    boolean existsByNombreIgnoreCaseAndTipoAndIdNot(String nombre, TipoEtiqueta tipo, Long id);
}

public interface NotaRepository extends JpaRepository<Nota, Long> {
    Page<Nota> findAll(Pageable pageable);
    Page<Nota> findByNombreContainingIgnoreCase(String q, Pageable pageable);
    Optional<Nota> findBySlug(String slug);
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, Long id);
}
```

`PerfumeRepository`:

```java
public interface PerfumeRepository extends JpaRepository<Perfume, Long>,
        JpaSpecificationExecutor<Perfume> {

    Optional<Perfume> findBySlugAndActivoTrueAndDeletedAtIsNull(String slug);
    Optional<Perfume> findBySlug(String slug);
    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, Long id);
    boolean existsByCodigo(String codigo);
    boolean existsByCodigoAndIdNot(String codigo, Long id);
    boolean existsByMarcaId(Long marcaId);
    boolean existsByCategoriaId(Long categoriaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Perfume p where p.id = :id")
    Optional<Perfume> findByIdForUpdate(@Param("id") Long id);

    long countByActivoTrueAndDeletedAtIsNull();

    @Query("""
        select p from Perfume p
        where p.activo = true and p.deletedAt is null and p.ml > 0
          and (p.stock - p.stockReservado) <= p.stockCritico
        order by (p.stock - p.stockReservado) asc, p.nombre asc
        """)
    List<Perfume> stockCritico(Pageable pageable);
}
```

Repositorios de relaciones:

```java
public interface PerfumeEtiquetaRepository extends JpaRepository<PerfumeEtiqueta, PerfumeEtiquetaId> {
    boolean existsByEtiquetaId(Long etiquetaId);
}

public interface PerfumeNotaRepository extends JpaRepository<PerfumeNota, PerfumeNotaId> {
    boolean existsByNotaId(Long notaId);
}

public interface PerfumeImagenRepository extends JpaRepository<PerfumeImagen, PerfumeImagenId> {
    List<PerfumeImagen> findByPerfumeIdOrderByOrdenAscIdImagenIdAsc(Long perfumeId);
    Optional<PerfumeImagen> findByPerfumeIdAndImagenId(Long perfumeId, Long imagenId);
    Optional<PerfumeImagen> findFirstByPerfumeIdAndTipoOrderByOrdenAscIdImagenIdAsc(
            Long perfumeId, String tipo);
    List<PerfumeImagen> findByImagenId(Long imagenId);
    boolean existsByImagenId(Long imagenId);
}
```

> Si los derived queries con `@EmbeddedId` no resuelven, usar `@Query` explícito. Es más
> seguro y no cambia el contrato.

---

## 8. Fase 3 — Catálogo: DTOs, mappers y servicios

### 8.1 DTOs de mantenedores

```java
public record MarcaRequest(
        @NotBlank @Size(max = 150) String nombre,
        @Size(max = 180) String slug,
        Boolean activo) {}

public record MarcaResponse(Long id, String nombre, String slug, Boolean activo) {}

public record CategoriaRequest(
        @NotBlank @Size(max = 150) String nombre,
        @Size(max = 180) String slug,
        @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color,
        @NotNull @DecimalMin("0.00") BigDecimal precioBase,
        Integer orden,
        Boolean activo) {}

public record CategoriaResponse(
        Long id, String nombre, String slug, String color,
        BigDecimal precioBase, Integer orden, Boolean activo) {}

public record EtiquetaRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotNull TipoEtiqueta tipo,
        Integer orden,
        Boolean activo) {}

public record EtiquetaResponse(
        Long id, String nombre, TipoEtiqueta tipo, Integer orden, Boolean activo) {}

public record NotaRequest(
        @NotBlank @Size(max = 150) String nombre,
        @Size(max = 180) String slug) {}

public record NotaResponse(Long id, String nombre, String slug) {}
```

Reglas de mantenedores:

- El `slug` es opcional; si no viene se genera con `SlugUtil.slugify(nombre)`.
- Si el slug queda vacío, error `400`.
- En actualización, si el slug no viene, se conserva el actual; si viene, se normaliza y se
  valida unicidad.
- `nombre` único sin distinguir mayúsculas/minúsculas (la base tiene `UNIQUE`, pero se
  valida antes para devolver un mensaje claro).
- `etiqueta` única por `(nombre, tipo)`.
- Baja:
  - `Marca`: si `perfumeRepository.existsByMarcaId(id)` → `409`.
  - `Categoria`: si `perfumeRepository.existsByCategoriaId(id)` → `409`.
  - `Etiqueta`: si `perfumeEtiquetaRepository.existsByEtiquetaId(id)` → `409`.
  - `Nota`: si `perfumeNotaRepository.existsByNotaId(id)` → `409`.
  - Si no hay relaciones, borrado físico.
- No se permite borrar una categoría/marca aunque todos sus perfumes estén inactivos:
  la relación sigue existiendo. El mensaje debe indicar cuántos perfumes la usan.

### 8.2 DTOs de perfume

```java
public record PerfumeEtiquetaRequest(
        @NotNull Long etiquetaId,
        Integer orden,
        Boolean esPrincipal) {}

public record PerfumeNotaRequest(
        @NotNull Long notaId,
        Integer orden) {}

public record PerfumeRequest(
        @NotBlank @Size(max = 255) String nombre,
        @Size(max = 300) String slug,
        @NotNull Long marcaId,
        @NotNull Long categoriaId,
        @Size(max = 5000) String descripcion,
        @NotNull @Min(0) Integer ml,
        @NotBlank @Size(min = 3, max = 60)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$") String codigo,
        @DecimalMin("0.00") BigDecimal precioIndividual,
        @Size(min = 3, max = 3) String moneda,
        @NotNull @Min(0) Integer stock,
        @Min(0) Integer stockCritico,
        Temporada temporada,
        Boolean activo,
        List<PerfumeEtiquetaRequest> etiquetas,
        List<PerfumeNotaRequest> notas,
        Long imagenPrincipalId) {}
```

Respuestas:

```java
public record MarcaResumenResponse(Long id, String nombre, String slug) {}
public record CategoriaResumenResponse(Long id, String nombre, String slug, String color) {}

public record PerfumeResumenResponse(
        Long id, String nombre, String slug,
        String marca, String categoria,
        Integer ml, Integer stockDisponible,
        BigDecimal precio, String moneda,
        Temporada temporada, ImagenResumen imagenPrincipal) {}

public record PerfumePublicoResponse(
        Long id, String nombre, String slug,
        MarcaResumenResponse marca, CategoriaResumenResponse categoria,
        String descripcion, Integer ml, String codigo,
        BigDecimal precio, BigDecimal precioIndividual, String moneda,
        Integer stockDisponible, Temporada temporada,
        List<EtiquetaResponse> etiquetas,
        List<NotaResponse> notas,
        ImagenResumen imagenPrincipal,
        List<ImagenResumen> imagenes) {}

public record PerfumeGestionResumenResponse(
        Long id, String nombre, String slug,
        String marca, String categoria,
        Integer ml, String codigo,
        BigDecimal precio, BigDecimal precioIndividual, String moneda,
        Integer stock, Integer stockReservado, Integer stockCritico,
        Temporada temporada, Boolean activo,
        ImagenResumen imagenPrincipal) {}

public record PerfumeGestionResponse(
        Long id, String nombre, String slug,
        MarcaResumenResponse marca, CategoriaResumenResponse categoria,
        String descripcion, Integer ml, String codigo,
        BigDecimal precio, BigDecimal precioIndividual, String moneda,
        Integer stock, Integer stockReservado, Integer stockCritico,
        Temporada temporada, Boolean activo, Long version,
        LocalDateTime deletedAt,
        List<EtiquetaResponse> etiquetas,
        List<NotaResponse> notas,
        ImagenResumen imagenPrincipal,
        List<ImagenResumen> imagenes) {}
```

### 8.3 Reglas de precio y publicación

- `precio efectivo = precioIndividual != null ? precioIndividual : categoria.precioBase`.
- `stockDisponible = stock - stockReservado`.
- Un perfume es **público** si:
  - `activo = true`
  - `deletedAt is null`
  - `ml > 0`
  - `precio efectivo > 0`
- Un perfume es **borrador** si `ml = 0` o `activo = false`. El seed completo es borrador.
- Al crear/actualizar con `activo = true`, validar:
  - `ml > 0`
  - `precio efectivo > 0`
  - `stock >= 0`
  - `stockReservado <= stock` (si se edita el stock)
  - `codigo` único.
- Si el admin intenta activar un borrador incompleto → `409` con mensaje claro.
- `activo` nulo en **creación** significa borrador (`false`). `activo` nulo en
  **actualización** conserva el valor actual. Nunca publicar por accidente.
- No permitir `stock` menor que `stockReservado`; si se intenta, `409`.
- `stockCritico` por defecto 0.
- `moneda` por defecto `CLP`; validar `^[A-Z]{3}$`.

### 8.4 Reglas de slug y código

- `codigo` es obligatorio y único. No se autogenera.
- `slug`:
  - En creación: si viene, se normaliza; si no, se genera desde `marca.nombre + " " + nombre`.
  - En actualización: si viene, se normaliza y valida; si no, se conserva el actual.
  - Agregar sufijo `-2`, `-3`, etc. si ya existe.
- No cambiar el slug automáticamente al renombrar; las URLs públicas deben ser estables.
- El slug debe cumplir `^[a-z0-9]+(?:-[a-z0-9]+)*$`.

### 8.5 Relaciones de etiquetas y notas

En creación y actualización:

- Validar que todos los `etiquetaId` y `notaId` existan.
- No permitir ids duplicados en la misma lista.
- Asignar `orden` secuencial si no viene; si viene, ordenar por ese valor y reasignar
  0..n-1 para evitar huecos.
- A lo sumo una etiqueta con `esPrincipal = true`. Si hay más, `400`.
- En actualización, reemplazar las colecciones completas:
  `perfume.getEtiquetas().clear()` y agregar las nuevas; igual para notas.
- `PerfumeEtiqueta` y `PerfumeNota` deben tener `equals/hashCode` basados en el id embebido.

### 8.5.1 Imagen principal dentro de `PerfumeRequest`

`PerfumeRequest.imagenPrincipalId` es opcional. Semántica:

- En **creación**, si viene:
  1. Verificar que la imagen exista (`404` si no).
  2. Crear la relación `PerfumeImagen` con `tipo = "principal"` y `orden = 0`.
  3. Si ya existía una relación principal (no debería en creación), degradarla a
     `"galeria"`.
- En **actualización**, `imagenPrincipalId = null` significa **no tocar** la portada actual.
  Si viene un id, se comporta como `asignarImagenPrincipalPerfume`: agrega la relación si
  falta, degrada la principal anterior y marca la nueva.
- Para quitar la portada se usa el endpoint de imágenes
  (`DELETE /api/v1/gestion/perfumes/{id}/imagenes/{idImagen}`), no `imagenPrincipalId = null`.
- Implementar esta lógica en `PerfumeService` con `ImagenRepository` y
  `PerfumeImagenRepository` para no crear dependencia circular con `ImagenService`.
  `PerfumeService` no debe inyectar `ImagenService`.
- La galería completa se gestiona solo desde los endpoints de imágenes; `PerfumeRequest`
  no reemplaza las imágenes existentes.

### 8.6 Mapper

Crear `mapper/PerfumeMapper.java` como `@Component` manual (no MapStruct) para controlar:

- Precio efectivo.
- Stock disponible.
- Orden de etiquetas/notas.
- Imagen principal con fallback a la primera galería.
- Diferencia entre respuesta pública y de gestión.

Métodos:

```java
PerfumeResumenResponse toResumen(Perfume perfume);
PerfumePublicoResponse toPublico(Perfume perfume);
PerfumeGestionResumenResponse toGestionResumen(Perfume perfume);
PerfumeGestionResponse toGestion(Perfume perfume);
MarcaResumenResponse toMarcaResumen(Marca marca);
CategoriaResumenResponse toCategoriaResumen(Categoria categoria);
EtiquetaResponse toEtiqueta(Etiqueta etiqueta);
NotaResponse toNota(Nota nota);
ImagenResumen toImagenResumen(Imagen imagen);
```

Usar MapStruct solo para mantenedores simples (`MarcaMapper`, `CategoriaMapper`,
`EtiquetaMapper`, `NotaMapper`) si se quiere; el mapper de perfume es manual.

### 8.7 Servicios de mantenedores

Crear `MarcaService`, `CategoriaService`, `EtiquetaService`, `NotaService` con:

- `PageResponse<...> listarPublico(Pageable pageable)` — solo activos.
- `PageResponse<...> listarGestion(Pageable pageable)` — todos.
- `... buscarGestion(Long id)`.
- `... crear(...)`, `... actualizar(Long id, ...)`, `... eliminar(Long id)`.

No crear endpoints públicos de detalle por id para mantenedores: el listado es suficiente.
La gestión sí tiene detalle por id.

### 8.8 Servicio de perfumes

`PerfumeService`:

```java
PageResponse<PerfumeResumenResponse> listarPublico(PerfumeFiltro filtro, Pageable pageable);
PerfumePublicoResponse buscarPublico(String slug);
PageResponse<PerfumeGestionResumenResponse> listarGestion(PerfumeFiltro filtro, Pageable pageable);
PerfumeGestionResponse buscarGestion(Long id);
PerfumeGestionResponse crear(PerfumeRequest request);
PerfumeGestionResponse actualizar(Long id, PerfumeRequest request);
PerfumeGestionResponse activar(Long id);
PerfumeGestionResponse desactivar(Long id);
void eliminar(Long id); // baja lógica
BigDecimal precioEfectivo(Perfume perfume);
```

`PerfumeFiltro`:

```java
public record PerfumeFiltro(
        String q,
        Long marcaId,
        Long categoriaId,
        List<Long> etiquetaIds,
        List<Long> notaIds,
        Temporada temporada,
        BigDecimal precioMin,
        BigDecimal precioMax,
        Boolean conStock,
        Boolean activo) {}
```

Reglas del listado público:

- Forzar `activo = true`, `deletedAt is null`, `ml > 0` y precio efectivo `> 0`.
  El precio efectivo es `coalesce(precioIndividual, categoria.precioBase)`.
- `q`: buscar en `nombre`, `marca.nombre` y `descripcion` (case-insensitive).
- `marcaId`, `categoriaId`: igualdad.
- `etiquetaIds`: el perfume debe tener **todas** las etiquetas indicadas (AND).
- `notaIds`: el perfume debe tener **todas** las notas indicadas (AND).
- `temporada`: igualdad.
- `precioMin`/`precioMax`: sobre el precio efectivo.
- `conStock = true`: `stock - stockReservado > 0`.
- Orden por defecto: `nombre,asc`.
- Si `precioMin > precioMax`, `400`.

Reglas del listado de gestión:

- Incluye borradores e inactivos, pero no eliminados lógicamente (`deletedAt is null`).
- `activo` opcional: `null` = todos, `true`/`false` filtra.
- Orden por defecto: `id,desc`.

Implementar con `JpaSpecificationExecutor` y una clase `PerfumeSpecifications`:

```java
public static Specification<Perfume> publicos() { ... } // activo, no eliminado, ml > 0, precio efectivo > 0
public static Specification<Perfume> texto(String q) { ... }
public static Specification<Perfume> marca(Long id) { ... }
public static Specification<Perfume> categoria(Long id) { ... }
public static Specification<Perfume> etiquetas(List<Long> ids) { ... } // exists + AND
public static Specification<Perfume> notas(List<Long> ids) { ... }
public static Specification<Perfume> temporada(Temporada temporada) { ... }
public static Specification<Perfume> precio(BigDecimal min, BigDecimal max) { ... }
public static Specification<Perfume> conStock(Boolean conStock) { ... }
```

Para el precio efectivo usar:

```java
Expression<BigDecimal> efectivo = cb.coalesce(
        root.get("precioIndividual"),
        root.get("categoria").get("precioBase"));
```

Hacer `left join` de marca/categoría solo cuando sea necesario para evitar duplicados.

### 8.9 Baja lógica de perfume

`DELETE /api/v1/gestion/perfumes/{id}`:

- Buscar por id; si no existe, `404`.
- Setear `deletedAt = LocalDateTime.now()` y `activo = false`.
- No borrar físicamente: `pedido_item` y `catalogo_bloque_item` pueden referenciarlo.
- Quitar sus items de los catálogos configurables para que las previews no muestren
  perfumes eliminados:
  `catalogoBloqueItemRepository.deleteByPerfumeId(id)`.
- No borrar sus relaciones de etiquetas/notas/imágenes.
- `PATCH /activar` limpia `deletedAt` y valida que sea publicable; si no, `409`.
- `PATCH /desactivar` solo pone `activo = false`.


---

## 9. Fase 4 — Catálogo: controladores y matriz de endpoints

### 9.1 Público

`PerfumeController` → `@RequestMapping("/api/v1/perfumes")`

| Método | Ruta | Respuesta | Acceso |
|---|---|---|---|
| GET | `/api/v1/perfumes` | `PageResponse<PerfumeResumenResponse>` | Público |
| GET | `/api/v1/perfumes/{slug}` | `PerfumePublicoResponse` | Público |
| GET | `/api/v1/perfumes/{slug}/imagen` | `ImagenResumen` o `204` | Público |
| GET | `/api/v1/perfumes/{slug}/imagenes` | `List<ImagenResumen>` | Público |

Parámetros de `/perfumes`:

```text
q, marcaId, categoriaId, etiquetaId (repetible), notaId (repetible),
temporada, precioMin, precioMax, conStock,
page, size, sort
```

- `etiquetaId` y `notaId` se reciben como `List<Long>` con `@RequestParam(required = false)`.
  Como `PerfumeFiltro` usa `etiquetaIds`/`notaIds`, el controlador debe recibir
  explícitamente `@RequestParam(name = "etiquetaId", required = false) List<Long> etiquetaIds`
  y `@RequestParam(name = "notaId", required = false) List<Long> notaIds`, y construir el
  record. No confiar en que Spring una `etiquetaIds` del record con `etiquetaId` del query.
  Alternativa: renombrar los campos del record a `etiquetaId`/`notaId`.
- `PerfumeFiltro` se puede recibir con `@ModelAttribute` solo si los nombres coinciden;
  si hay duda, usar parámetros explícitos y construir el record en el controlador.
- `Pageable` con `@ParameterObject`.
- Si el perfume no es público, `404` (no revelar que existe como borrador).
- La portada se obtiene de `PerfumeImagen.tipo = "principal"`. Si no hay, usar la primera
  imagen de galería; si no hay ninguna, `204` en `/imagen` y lista vacía en `/imagenes`.

`MantenedorPublicoController` (o controladores separados) → rutas:

| Método | Ruta | Respuesta | Acceso |
|---|---|---|---|
| GET | `/api/v1/marcas` | `PageResponse<MarcaResponse>` | Público (solo activas) |
| GET | `/api/v1/categorias` | `PageResponse<CategoriaResponse>` | Público (solo activas) |
| GET | `/api/v1/etiquetas?tipo=GENERO` | `PageResponse<EtiquetaResponse>` | Público (solo activas) |
| GET | `/api/v1/notas` | `PageResponse<NotaResponse>` | Público |
| GET | `/api/v1/temporadas` | `List<TemporadaResponse>` | Público |

`TemporadaResponse`:

```java
public record TemporadaResponse(String valor, String etiqueta) {}
```

Valores y etiquetas:

```text
primavera     → Primavera
verano        → Verano
otono         → Otoño
invierno      → Invierno
todo_el_ano   → Todo el año
```

### 9.2 Gestión

`PerfumeGestionController` → `@RequestMapping("/api/v1/gestion/perfumes")`

| Método | Ruta | Respuesta | Acceso |
|---|---|---|---|
| GET | `/api/v1/gestion/perfumes` | `PageResponse<PerfumeGestionResumenResponse>` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/perfumes/{id}` | `PerfumeGestionResponse` | ADMIN, VENDEDOR |
| POST | `/api/v1/gestion/perfumes` | `201` + `PerfumeGestionResponse` | ADMIN |
| PUT | `/api/v1/gestion/perfumes/{id}` | `PerfumeGestionResponse` | ADMIN |
| PATCH | `/api/v1/gestion/perfumes/{id}/activar` | `PerfumeGestionResponse` | ADMIN |
| PATCH | `/api/v1/gestion/perfumes/{id}/desactivar` | `PerfumeGestionResponse` | ADMIN |
| DELETE | `/api/v1/gestion/perfumes/{id}` | `204` | ADMIN |

`MarcaGestionController` → `/api/v1/gestion/marcas`
`CategoriaGestionController` → `/api/v1/gestion/categorias`
`EtiquetaGestionController` → `/api/v1/gestion/etiquetas`
`NotaGestionController` → `/api/v1/gestion/notas`

Cada uno:

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/gestion/{recurso}` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/{recurso}/{id}` | ADMIN, VENDEDOR |
| POST | `/api/v1/gestion/{recurso}` | ADMIN |
| PUT | `/api/v1/gestion/{recurso}/{id}` | ADMIN |
| DELETE | `/api/v1/gestion/{recurso}/{id}` | ADMIN |

Notas:

- `Location` en los `201` con `ServletUriComponentsBuilder`.
- `DELETE` devuelve `204`.
- Los listados de gestión aceptan `page`, `size`, `sort` y `q` opcional.
- `etiquetas` acepta `tipo` opcional en gestión.
- Un `VENDEDOR` que intenta escribir recibe `403` desde `SecurityConfig`; el servicio
  también debe verificar el rol como defensa en profundidad.

### 9.3 Filtros y orden

- Orden público por defecto: `nombre,asc`.
- Orden de gestión por defecto: `id,desc`.
- Orden permitido en gestión: propiedades simples de `Perfume`
  (`id`, `nombre`, `precioIndividual`, `stock`, `createdAt` no existe en `Perfume`, etc.).
  Si la propiedad no existe, `GlobalExceptionHandler` responde `400`.
- Orden público permitido:
  - `nombre,asc|desc`
  - `precioIndividual,asc|desc`
  - `stock,asc|desc`
  - `id,asc|desc`
- El frontend puede enviar `sort=precio,asc`. El backend debe mapear `precio` a
  `precioIndividual` antes de construir el `Pageable` (o documentar explícitamente
  `precioIndividual` en `API.md`). No dejar que `sort=precio` caiga en un `500`.
  Si se implementa el alias, ordenar por `precioIndividual` no equivale exactamente al
  precio efectivo cuando hay fallback a `categoria.precioBase`; documentar esa limitación.
- No permitir ordenar por `etiquetas`, `notas`, `imagenes` ni `categoria.precioBase`
  desde `sort`.

---

## 10. Fase 5 — Imágenes de perfumes

### 10.1 Cambios mínimos

- `dto/TipoDueno.java`: agregar `PERFUME`.

```java
public enum TipoDueno { BLOG, PERFUME }
```

- `service/AlmacenamientoService.java`: agregar `"perfume"` al `Set<String> SUBCARPETAS`.
- `dto/DuenoResponse` no cambia; el tipo se serializa como `"PERFUME"`.

### 10.2 Nuevos métodos en `ImagenService`

Inyectar `PerfumeRepository`, `PerfumeImagenRepository`.

```java
List<ImagenResumen> listarPorPerfume(Long idPerfume, Authentication auth);
ImagenResumen obtenerPortadaPerfume(Long idPerfume, Authentication auth); // null → 204
ImagenResponse subirYAgregarAPerfume(Long idPerfume, MultipartFile archivo, Authentication auth);
ImagenResponse agregarExistenteAPerfume(Long idPerfume, Long idImagen, Authentication auth);
ImagenResponse asignarImagenPrincipalPerfume(Long idPerfume, Long idImagen, Authentication auth);
ImagenResponse desacoplarDePerfume(Long idPerfume, Long idImagen, Authentication auth);
```

Reglas:

- `subirYAgregarAPerfume`, `agregarExistenteAPerfume`, `asignarImagenPrincipalPerfume` y
  `desacoplarDePerfume` exigen `ADMINISTRADOR`.
- `listarPorPerfume` y `obtenerPortadaPerfume`:
  - Público si el perfume es publicable (`activo`, no eliminado, `ml > 0`).
  - Personal (`ADMINISTRADOR`/`VENDEDOR`) puede ver borradores desde gestión.
- Al subir, guardar bajo `uploads/perfume/`.
- `tipo = "galeria"` por defecto; `orden` = siguiente.
- `asignarImagenPrincipalPerfume`:
  - Si la imagen no está asociada, agregarla.
  - Degradar cualquier otra `principal` a `galeria`.
  - Marcar la elegida como `principal`.
- `desacoplarDePerfume` elimina la relación; si era principal, el perfume queda sin portada.
  La imagen sigue existiendo.
- `eliminar(Long id, Authentication auth)` debe comprobar también
  `perfumeImagenRepository.existsByImagenId(id)`. Pasar la autenticación desde
  `ImagenController.eliminar`. Si la imagen tiene dueño `PERFUME` y el usuario no es
  `ADMINISTRADOR`, lanzar `AccessDeniedException` (`403`).
- `desacoplarDeTodos` debe borrar relaciones de blog y de perfume. Si alguna relación es
  de tipo `PERFUME` y el usuario no es `ADMINISTRADOR`, lanzar `403` antes de borrar nada.
- `desacoplarDe(...)` switch:

```java
return switch (tipo) {
    case BLOG -> desacoplarDeBlog(idDueno, idImagen, auth);
    case PERFUME -> desacoplarDePerfume(idDueno, idImagen, auth);
};
```

- `toResponse` debe listar dueños `BLOG` y `PERFUME`, sin duplicados y ordenados.
  Se puede construir una lista de `DuenoResponse` a partir de ambas relaciones y aplicar
  `distinct()` + `sorted()`; no cambiar el tipo `ImagenResponse`.
- Si un `VENDEDOR` intenta reemplazar, desacoplar o borrar una imagen que tiene dueño
  `PERFUME`, rechazar con `403`: el vendedor es solo lectura de catálogo. Las imágenes de
  blogs siguen siendo gestionables por vendedores como hoy.
- `obtenerPortadaPerfume` debe buscar primero `tipo = "principal"`; si no existe, devolver
  la primera imagen de galería; si no hay ninguna, `null` para que el controlador responda
  `204`.
- `listarPorPerfume` debe devolver todas las relaciones ordenadas por `orden` y luego por
  `id.imagenId`.

### 10.3 Endpoints

`PerfumeImagenController` → `/api/v1/gestion/perfumes/{idPerfume}/imagenes`

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/gestion/perfumes/{id}/imagenes` | ADMIN, VENDEDOR |
| POST | `/api/v1/gestion/perfumes/{id}/imagenes` (multipart `archivo`) | ADMIN |
| POST | `/api/v1/gestion/perfumes/{id}/imagenes/{idImagen}` | ADMIN |
| PUT | `/api/v1/gestion/perfumes/{id}/imagen-principal/{idImagen}` | ADMIN |
| DELETE | `/api/v1/gestion/perfumes/{id}/imagenes/{idImagen}` | ADMIN |

Público:

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/perfumes/{slug}/imagen` | Público |
| GET | `/api/v1/perfumes/{slug}/imagenes` | Público |

Los dos endpoints públicos de imágenes se implementan en `PerfumeController`
(`/api/v1/perfumes`), no en `PerfumeImagenController`: una clase no puede tener dos
`@RequestMapping` base y las rutas públicas usan `slug`, no `id`. `PerfumeController`
puede inyectar `ImagenService` sin crear ciclos porque `ImagenService` solo depende de
`PerfumeRepository`, no de `PerfumeService`.

- `POST` multipart responde `201` con `Location` a `/api/v1/imagenes/{idImagen}` o al
  endpoint de la relación.
- El límite de 5 MB y los tipos JPG/PNG/WEBP ya están configurados.


---

## 11. Fase 6 — Ventas: entidades, repositorios y DTOs

### 11.1 Enums

```java
public enum EstadoPedido { pendiente, pagado, preparando, enviado, entregado, cancelado }
public enum EstadoPago { pendiente, aprobado, rechazado, reembolsado }
public enum MetodoPago { tarjeta, transferencia, efectivo, webpay, mercadopago }
```

Usar `@Enumerated(EnumType.STRING)`. Las constantes en minúscula coinciden con los `CHECK`
de MySQL y con el JSON que consume el frontend.

### 11.2 Entidad `Pedido`

```java
@Entity
@Table(name = "pedido")
public class Pedido {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario; // NULL = invitado

    @Column(name = "token_publico", unique = true, length = 64)
    private String tokenPublico;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.pendiente;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal descuento = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "nombre_contacto", nullable = false)
    private String nombreContacto;
    @Column(name = "correo_contacto", nullable = false)
    private String correoContacto;
    @Column(name = "telefono_contacto", nullable = false, length = 15)
    private String telefonoContacto;
    @Column(name = "direccion_entrega", nullable = false)
    private String direccionEntrega;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comuna_id", nullable = false)
    private Comuna comuna;

    @Column(name = "reserva_activa", nullable = false)
    private Boolean reservaActiva = false;
    @Column(name = "stock_descontado", nullable = false)
    private Boolean stockDescontado = false;
    @Column(name = "expira_at")
    private LocalDateTime expiraAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @BatchSize(size = 50)
    private List<PedidoItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC, id DESC")
    @BatchSize(size = 50)
    private List<Pago> pagos = new ArrayList<>();
}
```

### 11.3 Entidad `PedidoItem`

```java
@Entity
@Table(name = "pedido_item")
public class PedidoItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfume_id", nullable = false)
    private Perfume perfume;

    // Datos congelados al comprar
    @Column(nullable = false) private String nombre;
    @Column(nullable = false, length = 60) private String codigo;
    @Column(nullable = false) private Integer ml;
    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;
    @Column(nullable = false) private Integer cantidad;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
}
```

### 11.4 Entidad `Pago`

```java
@Entity
@Table(name = "pago")
public class Pago {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(name = "preferencia_id", length = 255)
    private String preferenciaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MetodoPago metodo = MetodoPago.mercadopago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPago estado = EstadoPago.pendiente;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(length = 255)
    private String referencia;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
```

### 11.5 Repositorios

```java
public interface PedidoRepository extends JpaRepository<Pedido, Long>,
        JpaSpecificationExecutor<Pedido> {

    Optional<Pedido> findByTokenPublico(String tokenPublico);

    Page<Pedido> findByUsuarioIdOrderByCreatedAtDesc(Long usuarioId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        select p from Pedido p
        where p.estado = :estado and p.reservaActiva = true and p.expiraAt < :ahora
        """)
    List<Pedido> findReservasVencidas(
            @Param("estado") EstadoPedido estado,
            @Param("ahora") LocalDateTime ahora);
}

public interface PedidoItemRepository extends JpaRepository<PedidoItem, Long> {
    @Query("""
        select i.perfume.id as perfumeId, i.nombre as nombre, i.codigo as codigo,
               sum(i.cantidad) as cantidad, sum(i.subtotal) as total
        from PedidoItem i
        where i.pedido.estado in :estados and i.pedido.createdAt >= :desde
        group by i.perfume.id, i.nombre, i.codigo
        order by sum(i.cantidad) desc
        """)
    List<MasVendidoProjection> masVendidos(
            @Param("estados") Collection<EstadoPedido> estados,
            @Param("desde") LocalDateTime desde,
            Pageable pageable);
}

public interface PagoRepository extends JpaRepository<Pago, Long> {
    Optional<Pago> findByReferencia(String referencia);
    Optional<Pago> findByPreferenciaId(String preferenciaId);
    List<Pago> findByPedidoIdOrderByCreatedAtDesc(Long pedidoId);
}
```

Proyecciones:

```java
public interface MasVendidoProjection {
    Long getPerfumeId();
    String getNombre();
    String getCodigo();
    Long getCantidad();
    BigDecimal getTotal();
}
```

### 11.6 DTOs de ventas

```java
public record PedidoItemRequest(
        @NotNull Long perfumeId,
        @NotNull @Min(1) Integer cantidad) {}

public record PedidoRequest(
        @NotEmpty List<@Valid PedidoItemRequest> items,
        @NotBlank @Size(max = 255) String nombreContacto,
        @NotBlank @Email @Size(max = 255) String correoContacto,
        @NotBlank @Size(max = 15) String telefonoContacto,
        @NotBlank @Size(max = 255) String direccionEntrega,
        @NotNull Integer comunaId) {}

public record PedidoCreadoResponse(
        Long id,
        String tokenPublico,
        EstadoPedido estado,
        BigDecimal total,
        LocalDateTime createdAt) {}

public record PedidoItemResponse(
        Long id,
        Long perfumeId,
        String nombre,
        String codigo,
        Integer ml,
        BigDecimal precioUnitario,
        Integer cantidad,
        BigDecimal subtotal) {}

public record PagoResponse(
        Long id,
        MetodoPago metodo,
        EstadoPago estado,
        BigDecimal monto,
        String referencia,
        String preferenciaId,
        LocalDateTime createdAt) {}

public record PedidoResumenResponse(
        Long id,
        EstadoPedido estado,
        BigDecimal total,
        Integer cantidadItems,
        String nombreContacto,
        String correoContacto,
        LocalDateTime createdAt) {}

public record PedidoResponse(
        Long id,
        EstadoPedido estado,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal total,
        String nombreContacto,
        String correoContacto,
        String telefonoContacto,
        String direccionEntrega,
        ComunaResponse comuna,
        Long usuarioId,
        Boolean reservaActiva,
        Boolean stockDescontado,
        LocalDateTime expiraAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<PedidoItemResponse> items,
        List<PagoResponse> pagos) {}

public record PedidoPublicoResponse(
        Long id,
        EstadoPedido estado,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal total,
        String nombreContacto,
        String correoContacto,
        String telefonoContacto,
        String direccionEntrega,
        ComunaResponse comuna,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<PedidoItemResponse> items,
        List<PagoResumenResponse> pagos) {}

public record PagoResumenResponse(
        EstadoPago estado,
        MetodoPago metodo,
        BigDecimal monto,
        LocalDateTime createdAt) {}

public record CambioEstadoPedidoRequest(@NotNull EstadoPedido estado) {}

public record PreferenciaRequest(
        @NotNull Long pedidoId,
        @Size(max = 64) String tokenPublico) {}

public record PreferenciaResponse(
        Long pedidoId,
        String preferenciaId,
        String initPoint,
        String sandboxInitPoint) {}
```

> `PedidoPublicoResponse` incluye datos de contacto porque el token es una capacidad secreta.
> No incluir `referencia` ni `preferenciaId` en la vista pública; esos quedan en
> `PedidoResponse` para el personal y el dueño autenticado.
> No incluir `tokenPublico` en listados ni en el detalle; solo en `PedidoCreadoResponse`.

---

## 12. Fase 7 — Ventas: servicios y controladores

### 12.1 Creación del pedido

`PedidoService.crear(PedidoRequest request, Authentication auth)`:

1. Resolver usuario:
   - Si `auth` es real (no anónimo), buscar `Usuario` por `auth.getName()`.
   - Si no existe o está inactivo, `401`.
   - Si no hay autenticación real, `usuario = null`.
2. Buscar la comuna; si no existe, `404`.
3. Validar lista de items no vacía y sin `perfumeId` repetido (`400`).
4. Ordenar los ids de perfume ascendente para bloquear siempre en el mismo orden.
5. Para cada item:
   - `perfumeRepository.findByIdForUpdate(id)`.
   - Debe existir, `activo = true`, `deletedAt is null`, `ml > 0`.
   - `stock - stockReservado >= cantidad`; si no, `409` con
     `"Stock insuficiente para <nombre>"`.
   - Calcular precio efectivo y exigir `> 0`; si no, `409`
     (`"El perfume <nombre> no tiene precio de venta"`).
6. Calcular:
   - `subtotal = Σ(precioUnitario × cantidad)`.
   - `descuento = 0` (no hay promociones en esta fase).
   - `total = subtotal - descuento`.
7. Reservar stock:
   - `perfume.stockReservado += cantidad`.
   - `pedido.reservaActiva = true`.
8. Generar token público único (ver 12.2).
9. Setear `estado = pendiente`, `stockDescontado = false`,
   `expiraAt = now + app.pedidos.expira-minutos`.
10. Guardar el pedido con sus items (cascade).
11. Devolver `PedidoCreadoResponse` con `Location: /api/v1/pedidos/{id}`.

Todo ocurre en una transacción: si falla un item, se revierten las reservas anteriores.

### 12.2 Token público

`util/TokenPublicoUtil`:

```java
private static final SecureRandom RANDOM = new SecureRandom();

public static String generar() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); // 43 chars
}
```

- Generar en un bucle de hasta 5 intentos comprobando `pedidoRepository.findByTokenPublico`.
- Si no se logra, `IllegalStateException` (imposible en la práctica).
- Guardar el token en claro en `pedido.token_publico`.
- No loguear el token.

### 12.3 Consulta pública por token

`GET /api/v1/pedidos/publico/{token}`:

- Buscar `findByTokenPublico`.
- Si no existe, `404`.
- Devolver `PedidoPublicoResponse`.
- No exigir JWT.
- Aplicar rate limiting no está en alcance; documentar que el token es la única credencial.

### 12.4 Consulta del cliente autenticado

`GET /api/v1/pedidos/mios`:

- Requiere JWT.
- Buscar usuario por correo; si no existe, `401`.
- `PageResponse<PedidoResumenResponse>` con `findByUsuarioIdOrderByCreatedAtDesc`.
- Orden por defecto `createdAt,desc`.

`GET /api/v1/pedidos/{id}`:

- Requiere JWT.
- Si es `ADMINISTRADOR` o `VENDEDOR`, devolver cualquier pedido.
- Si es `CLIENTE`, devolver solo si `pedido.usuario.correo == auth.getName()`.
- Si no es dueño ni personal, `404` (no revelar existencia).
- Incluir items y pagos.

### 12.5 Listado y cambio de estado (personal)

`GET /api/v1/pedidos`:

- `ADMINISTRADOR` y `VENDEDOR`.
- Filtros: `estado`, `desde`, `hasta`, `q`, `page`, `size`, `sort`.
- `q` busca por id (si es numérico), `nombreContacto` y `correoContacto`.
- Orden por defecto `createdAt,desc`.
- Respuesta `PageResponse<PedidoResumenResponse>`.

`PATCH /api/v1/pedidos/{id}/estado`:

- Solo `ADMINISTRADOR` (el vendedor es solo lectura).
- Body `CambioEstadoPedidoRequest`.
- Transiciones permitidas:

```text
pendiente  → cancelado
pagado     → preparando, cancelado
preparando → enviado, cancelado
enviado    → entregado
entregado  → (final)
cancelado  → (final)
```

- No permitir setear `pagado` manualmente: ese estado lo pone el webhook de MercadoPago.
- No permitir retroceder estados.
- Si la transición no es válida, `409`.

### 12.6 Cancelación y stock

Al cancelar desde el panel:

- Si `pedido.reservaActiva = true` (aún no pagado):
  - Para cada item, `perfume.stockReservado -= cantidad`.
  - `pedido.reservaActiva = false`.
- Si `pedido.stockDescontado = true` (ya pagado):
  - Para cada item, `perfume.stock += cantidad`.
  - `pedido.stockDescontado = false`.
  - No marcar el pago como `reembolsado` automáticamente: el reembolso se hace en
    MercadoPago y se registra manualmente en una fase posterior. Dejar log `WARN`.
- `pedido.estado = cancelado`, `pedido.expiraAt = null`.
- No permitir cancelar `enviado` ni `entregado`.

### 12.7 Job de reservas vencidas

`job/LiberarReservasJob`:

```java
@Component
@ConditionalOnProperty(name = "app.pedidos.liberar-reservas.enabled",
        havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class LiberarReservasJob {

    private final PedidoService pedidoService;

    @Scheduled(fixedDelayString = "${app.pedidos.liberar-reservas.intervalo-ms:300000}")
    @Transactional
    public void liberar() {
        pedidoService.liberarReservasVencidas();
    }
}
```

`PedidoService.liberarReservasVencidas()`:

- Buscar pedidos `pendiente`, `reservaActiva = true`, `expiraAt < now`.
- Para cada uno, bloquear pedido y perfumes, liberar `stockReservado`, marcar
  `reservaActiva = false`, `estado = cancelado`, `expiraAt = null`.
- Loguear cuántos pedidos se cancelaron.
- No tocar pedidos pagados.

Agregar `@EnableScheduling` en una configuración (`SchedulingConfig`) o en
`AgenciaProyectaApplication`. En tests, el job está deshabilitado por property.

### 12.8 Transiciones y pago aprobado

Método interno para el webhook:

```java
@Transactional
public void confirmarPagoAprobado(Long pedidoId, String paymentId, BigDecimal monto) { ... }
```

Reglas:

1. Bloquear pedido con `findByIdForUpdate`.
2. Si `estado = pagado`, idempotente: no descontar de nuevo.
3. Si `monto.compareTo(pedido.total) != 0`, registrar pago `rechazado` y log `ERROR`;
   no marcar pagado.
4. Si `estado = cancelado`, guardar el pago como `aprobado` y log `ERROR`
   (`"Pago aprobado para pedido cancelado; requiere reembolso manual"`). No cambiar el pedido.
5. Si `reservaActiva = true`:
   - Para cada item, bloquear perfume y validar `stock >= cantidad` y
     `stockReservado >= cantidad`.
   - `stock -= cantidad`, `stockReservado -= cantidad`.
   - `pedido.reservaActiva = false`, `pedido.stockDescontado = true`.
6. Si `reservaActiva = false` y `stockDescontado = false` (reserva liberada por el job):
   - Intentar reservar de nuevo si hay stock; si no hay, guardar pago `aprobado` y log
     `ERROR` para reembolso manual.
7. `pedido.estado = pagado`, `pedido.expiraAt = null`.
8. Guardar/actualizar `Pago` con `referencia = paymentId`, `estado = aprobado`,
   `metodo = mercadopago`, `monto = pedido.total`.

### 12.9 Pago rechazado

Método interno:

```java
@Transactional
public void registrarPagoRechazado(Long pedidoId, String paymentId) { ... }
```

- Bloquear pedido.
- Si el pedido ya está `pagado`, no cambiar nada.
- Si `reservaActiva = true`, liberar reservas.
- `pedido.estado = cancelado`, `pedido.reservaActiva = false`, `pedido.expiraAt = null`.
- Guardar `Pago` con `estado = rechazado`, `referencia = paymentId`.
- El cliente debe crear un pedido nuevo para reintentar.

### 12.10 Controladores de ventas

`PedidoController` → `/api/v1/pedidos`

| Método | Ruta | Acceso |
|---|---|---|
| POST | `/api/v1/pedidos` | Público / autenticado |
| GET | `/api/v1/pedidos/publico/{token}` | Público |
| GET | `/api/v1/pedidos/mios` | Autenticado |
| GET | `/api/v1/pedidos` | ADMIN, VENDEDOR |
| GET | `/api/v1/pedidos/{id}` | Autenticado (dueño o personal) |
| PATCH | `/api/v1/pedidos/{id}/estado` | ADMIN |

- `POST` público: `@SecurityRequirements`.
- `POST` con JWT válido: asocia el pedido al usuario.
- `Location` del `201`: `/api/v1/pedidos/{id}`.
- El cuerpo de creación no acepta `usuarioId`, `estado`, `subtotal`, `descuento` ni `total`:
  todo lo calcula el backend.


---

## 13. Fase 8 — MercadoPago Checkout Pro

### 13.1 Configuración

`config/MercadoPagoProperties.java`:

```java
@ConfigurationProperties(prefix = "mercadopago")
public record MercadoPagoProperties(
        String accessToken,
        String publicKey,
        String webhookSecret,
        String notificationUrl,
        String backUrlSuccess,
        String backUrlFailure,
        String backUrlPending,
        boolean sandbox) {}
```

`config/MercadoPagoConfig.java`:

```java
@Configuration
@EnableConfigurationProperties(MercadoPagoProperties.class)
public class MercadoPagoConfig {

    @Bean
    RestClient mercadoPagoRestClient(RestClient.Builder builder, MercadoPagoProperties props) {
        RestClient.Builder b = builder.baseUrl("https://api.mercadopago.com");
        if (props.accessToken() != null && !props.accessToken().isBlank()) {
            b = b.defaultHeader("Authorization", "Bearer " + props.accessToken());
        }
        return b.build();
    }
}
```

- No usar el SDK oficial si obliga a versiones incompatibles con Spring Boot 4; `RestClient`
  es suficiente y más controlable.
- No fallar el arranque si faltan credenciales.

### 13.2 Cliente

`integration/mercadopago/MercadoPagoClient.java`:

```java
public interface MercadoPagoClient {
    PreferenciaMp crearPreferencia(PreferenciaMpRequest request);
    PagoMp consultarPago(String paymentId);
}
```

`MercadoPagoClientImpl` (anotar con `@Service` e inyectar el `RestClient` con
`@Qualifier("mercadoPagoRestClient")`):

- `POST /checkout/preferences` → `PreferenciaMp`.
- `GET /v1/payments/{id}` → `PagoMp`.
- Si `accessToken` está vacío → `ReglaNegocioException("MercadoPago no está configurado")`.
- Si la respuesta es 4xx/5xx → `ServicioExternoException` (nuevo, `502`).
- Loguear el cuerpo de error sin exponer el access token.

DTOs con anotaciones Jackson:

```java
public record PreferenciaMpRequest(
        List<ItemMp> items,
        PayerMp payer,
        @JsonProperty("external_reference") String externalReference,
        @JsonProperty("notification_url") String notificationUrl,
        @JsonProperty("back_urls") BackUrlsMp backUrls,
        @JsonProperty("auto_return") String autoReturn,
        @JsonProperty("statement_descriptor") String statementDescriptor) {}

public record ItemMp(
        String id,
        String title,
        Integer quantity,
        @JsonProperty("unit_price") BigDecimal unitPrice,
        @JsonProperty("currency_id") String currencyId) {}

public record PayerMp(String name, String email) {}

public record BackUrlsMp(
        String success,
        String failure,
        String pending) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record PreferenciaMp(
        String id,
        @JsonProperty("init_point") String initPoint,
        @JsonProperty("sandbox_init_point") String sandboxInitPoint) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record PagoMp(
        String id,
        String status,
        @JsonProperty("status_detail") String statusDetail,
        @JsonProperty("transaction_amount") BigDecimal transactionAmount,
        @JsonProperty("external_reference") String externalReference,
        @JsonProperty("payment_method_id") String paymentMethodId,
        @JsonProperty("date_approved") String dateApproved) {}
```

### 13.3 Crear preferencia

`PagoService.crearPreferencia(PreferenciaRequest request, Authentication auth)`:

1. Buscar pedido con `pedidoRepository.findByIdForUpdate(id)` (bloqueo pesimista para que
   el job de reservas no lo expire mientras se crea la preferencia); si no existe, `404`.
2. Autorizar:
   - Si el pedido tiene usuario: debe ser el dueño autenticado.
   - Si el pedido es de invitado: `tokenPublico` debe coincidir exactamente.
   - Si no cumple, `404` (no revelar).
3. Verificar `estado = pendiente`; si no, `409`.
4. Verificar `reservaActiva = true` y `expiraAt > now`; si no, `409`
   (`"La reserva expiró; crea un nuevo pedido"`).
5. Construir items de MercadoPago desde `pedido.items`:
   - `id`: `codigo`.
   - `title`: `nombre + " " + ml + " ml"`.
   - `quantity`: `cantidad`.
   - `unit_price`: `precioUnitario`.
   - `currency_id`: `moneda` (CLP).
6. `external_reference = pedido.id.toString()`.
7. `notification_url` desde configuración; si está vacía, `409`
   (`"Falta configurar MP_NOTIFICATION_URL"`).
8. `back_urls` desde configuración. Si `backUrlSuccess` está vacía, no enviar
   `auto_return`.
9. Llamar `mercadoPagoClient.crearPreferencia`.
10. Crear `Pago` con `metodo = mercadopago`, `estado = pendiente`,
    `monto = pedido.total`, `preferenciaId = preferencia.id`, `referencia = null`.
11. Devolver `PreferenciaResponse` con `initPoint` y `sandboxInitPoint`.
    Si `mercadopago.sandbox = true`, el frontend debe usar `sandboxInitPoint`.

Endpoint:

| Método | Ruta | Acceso |
|---|---|---|
| POST | `/api/v1/pagos/mercadopago/preferencia` | Público / autenticado |

`@SecurityRequirements` en el controlador.

### 13.4 Webhook

`PagoController` → `/api/v1/pagos`

| Método | Ruta | Acceso |
|---|---|---|
| POST | `/api/v1/pagos/webhook` | Público, con firma |

Firma de MercadoPago:

- Cabeceras: `x-signature` (`ts=<epoch>,v1=<hmac>`) y `x-request-id`.
- `data.id` viene en query param o en el body (`data.id`).
- Manifest:

```text
id:<data.id>;request-id:<x-request-id>;ts:<ts>;
```

- HMAC-SHA256 con `MP_WEBHOOK_SECRET`.
- Comparar en hexadecimal con `MessageDigest.isEqual`.
- Si `data.id` es alfanumérico, usar minúsculas según la documentación oficial.
- Si falta la firma o no coincide → `401`.
- Si `MP_WEBHOOK_SECRET` está vacío → `503` (`"Webhook no configurado"`).
- Si el tipo no es `payment` → `200` sin cambios.
- Si el pago no existe en MercadoPago → log y `200` (o `404`; preferir `200` para no
  generar reintentos infinitos).

Flujo:

1. Validar firma.
2. Obtener `data.id` (payment id).
3. `PagoMp pagoMp = mercadoPagoClient.consultarPago(paymentId)`.
4. Obtener `pedidoId` desde `pagoMp.externalReference()` (debe ser numérico). Si falta o
   no es numérico, log `WARN` y responder `200` (no hay nada que actualizar).
5. Si `status = approved` → `pedidoService.confirmarPagoAprobado(pedidoId, paymentId, monto)`.
6. Si `status = rejected` o `cancelled` → `pedidoService.registrarPagoRechazado(pedidoId, paymentId)`.
7. Si `status = refunded` o `charged_back` → actualizar `pago.estado = reembolsado`
   si existe; no tocar stock automáticamente (fase posterior).
8. Responder `200` si se procesó o se ignoró; `500` si falla la persistencia para que
   MercadoPago reintente.

Idempotencia y fila de pago:

- `pago.referencia` es único.
- Antes de crear un pago, buscar `findByReferencia(paymentId)`.
- Si ya existe con estado `aprobado`, no volver a descontar stock.
- Si el pedido ya está `pagado`, no volver a descontar stock.
- Al aprobar/rechazar, **reutilizar** la fila `Pago` pendiente creada al generar la
  preferencia:
  1. Buscar `pagoRepository.findByReferencia(paymentId)`; si existe, usarla.
  2. Si no existe, buscar el `Pago` pendiente más reciente del pedido
     (`findByPedidoIdOrderByCreatedAtDesc`) y usarlo.
  3. Si no hay fila pendiente, crear una nueva.
  4. Setear `estado`, `referencia = paymentId`, `monto = pedido.total` y
     `metodo = mercadopago`.
- Si dos webhooks llegan a la vez, el bloqueo pesimista del pedido y la unicidad de
  `pago.referencia` deben evitar el doble descuento. Capturar
  `DataIntegrityViolationException` de la referencia duplicada y tratarla como
  idempotente después de releer el pago.

### 13.5 Variables de entorno

Agregar a `.env.example`:

```dotenv
# --- MercadoPago (opcional en local; obligatorio para pagos reales) ---
MP_ACCESS_TOKEN=
MP_PUBLIC_KEY=
MP_WEBHOOK_SECRET=
MP_NOTIFICATION_URL=
MP_BACK_URL_SUCCESS=http://localhost:5173/compra/exito
MP_BACK_URL_FAILURE=http://localhost:5173/compra/error
MP_BACK_URL_PENDING=http://localhost:5173/compra/pendiente
MP_SANDBOX=true
```

- `MP_NOTIFICATION_URL` debe ser una URL pública (ngrok, cloudflared o el dominio de
  producción) que termine en `/api/v1/pagos/webhook`.
- En local sin credenciales, la app arranca; solo falla `POST /pagos/mercadopago/preferencia`
  con `409`.
- Para probar el webhook real: usar usuarios de prueba de MercadoPago y un túnel público.
- Para tests automatizados: mockear `MercadoPagoClient`; nunca llamar a la API real.

### 13.6 Nuevas excepciones

`exception/ServicioExternoException.java`:

```java
public class ServicioExternoException extends RuntimeException {
    public ServicioExternoException(String mensaje) { super(mensaje); }
    public ServicioExternoException(String mensaje, Throwable causa) { super(mensaje, causa); }
}
```

`exception/FirmaWebhookInvalidaException.java` (401) y
`exception/WebhookNoConfiguradoException.java` (503). No usar
`ResponseStatusException`: el `@ExceptionHandler(Exception.class)` existente podría
capturarla como `500`.

Agregar en `GlobalExceptionHandler`:

```java
@ExceptionHandler(ServicioExternoException.class)
public ResponseEntity<ErrorResponse> servicioExterno(
        ServicioExternoException ex, HttpServletRequest req) {
    return build(HttpStatus.BAD_GATEWAY, ex.getMessage(), req, null);
}

@ExceptionHandler(FirmaWebhookInvalidaException.class)
public ResponseEntity<ErrorResponse> firmaWebhook(
        FirmaWebhookInvalidaException ex, HttpServletRequest req) {
    return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), req, null);
}

@ExceptionHandler(WebhookNoConfiguradoException.class)
public ResponseEntity<ErrorResponse> webhookNoConfigurado(
        WebhookNoConfiguradoException ex, HttpServletRequest req) {
    return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req, null);
}
```


---

## 14. Fase 9 — Catálogos configurables

### 14.1 Entidades

```java
@Entity @Table(name = "catalogo")
public class Catalogo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 200) private String nombre;
    @Column(nullable = false, unique = true, length = 250) private String slug;
    @Column(length = 1000) private String descripcion;
    @Column(nullable = false) private Boolean activo = true;
    @OneToMany(mappedBy = "catalogo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC, id ASC")
    private List<CatalogoBloque> bloques = new ArrayList<>();
}

@Entity @Table(name = "catalogo_bloque")
public class CatalogoBloque {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalogo_id", nullable = false)
    private Catalogo catalogo;
    @Column(nullable = false, length = 200) private String titulo;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoBloque tipo = TipoBloque.grilla;
    @Column(nullable = false) private Integer orden = 0;
    @OneToMany(mappedBy = "bloque", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC, id ASC")
    private List<CatalogoBloqueItem> items = new ArrayList<>();
}

@Entity @Table(name = "catalogo_bloque_item")
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_catalogo_bloque_item", columnNames = {"bloque_id", "perfume_id"}))
public class CatalogoBloqueItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bloque_id", nullable = false)
    private CatalogoBloque bloque;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfume_id", nullable = false)
    private Perfume perfume;
    @Column(nullable = false) private Integer orden = 0;
}
```

Enum:

```java
public enum TipoBloque { portada, grilla, lista, texto }
```

`catalogo_archivo` **no** se mapea en esta fase: no hay endpoints. La tabla puede existir
vacía; si se borra un catálogo, la FK `ON DELETE CASCADE` limpia sus archivos, pero no se
crean desde la API.

### 14.2 DTOs

```java
public record BloqueItemRequest(
        @NotNull Long perfumeId,
        Integer orden) {}

public record BloqueRequest(
        @NotBlank @Size(max = 200) String titulo,
        @NotNull TipoBloque tipo,
        Integer orden,
        List<@Valid BloqueItemRequest> items) {}

public record CatalogoRequest(
        @NotBlank @Size(max = 200) String nombre,
        @Size(max = 250) String slug,
        @Size(max = 1000) String descripcion,
        Boolean activo,
        List<@Valid BloqueRequest> bloques) {}

public record BloqueItemResponse(
        Long id, Long perfumeId, String perfumeNombre,
        String codigo, Integer orden, Boolean perfumeActivo) {}

public record BloqueResponse(
        Long id, String titulo, TipoBloque tipo, Integer orden,
        List<BloqueItemResponse> items) {}

public record CatalogoResponse(
        Long id, String nombre, String slug, String descripcion,
        Boolean activo, List<BloqueResponse> bloques) {}

public record CatalogoResumenResponse(
        Long id, String nombre, String slug, Boolean activo,
        Integer cantidadBloques) {}
```

### 14.3 Servicio

`CatalogoService`:

```java
PageResponse<CatalogoResumenResponse> listar(Boolean activo, Pageable pageable);
CatalogoResponse buscar(Long id);
CatalogoResponse crear(CatalogoRequest request);
CatalogoResponse actualizar(Long id, CatalogoRequest request);
CatalogoResponse activar(Long id);
CatalogoResponse desactivar(Long id);
void eliminar(Long id);
BloqueResponse agregarBloque(Long idCatalogo, BloqueRequest request);
BloqueResponse actualizarBloque(Long idCatalogo, Long idBloque, BloqueRequest request);
void eliminarBloque(Long idCatalogo, Long idBloque);
```

Reglas:

- Slug único; si no viene, se genera desde `nombre`.
- `bloques == null` en `PUT` significa "no tocar los bloques existentes".
- `bloques` con lista reemplaza todos los bloques (orphanRemoval).
- Ordenar bloques por `orden` y reasignar 0..n-1.
- En cada bloque, validar que los perfumes existan y no estén eliminados.
  Se permiten perfumes inactivos (es una configuración editorial).
- No permitir el mismo `perfumeId` dos veces en un bloque (`400`).
- Reasignar orden de items 0..n-1.
- `portada` y `texto` pueden no tener items; `grilla` y `lista` también se permiten vacíos
  en esta fase (el frontend puede advertir).
- Eliminar catálogo: borrado físico; cascade de bloques e items.
- No hay endpoints de archivos ni de generación.

### 14.4 Controladores

`CatalogoController` → `/api/v1/catalogos` (solo `ADMINISTRADOR`)

| Método | Ruta |
|---|---|
| GET | `/api/v1/catalogos?activo=` |
| GET | `/api/v1/catalogos/{id}` |
| POST | `/api/v1/catalogos` |
| PUT | `/api/v1/catalogos/{id}` |
| PATCH | `/api/v1/catalogos/{id}/activar` |
| PATCH | `/api/v1/catalogos/{id}/desactivar` |
| DELETE | `/api/v1/catalogos/{id}` |
| POST | `/api/v1/catalogos/{id}/bloques` |
| PUT | `/api/v1/catalogos/{id}/bloques/{idBloque}` |
| DELETE | `/api/v1/catalogos/{id}/bloques/{idBloque}` |

---

## 15. Fase 10 — Dashboard

### 15.1 DTOs

```java
public record VentasMesResponse(BigDecimal total, long cantidadPedidos) {}

public record PedidoEstadoConteoResponse(EstadoPedido estado, long cantidad) {}

public record StockCriticoResponse(
        Long perfumeId, String nombre, String codigo,
        Integer stock, Integer stockReservado, Integer stockCritico) {}

public record UsuariosResumenResponse(
        long totalActivos, long clientes, long vendedores, long administradores) {}

public record MasVendidoResponse(
        Long perfumeId, String nombre, String codigo,
        long cantidadVendida, BigDecimal totalVendido) {}

public record DashboardResponse(
        VentasMesResponse ventasMes,
        List<PedidoEstadoConteoResponse> pedidosPorEstado,
        List<StockCriticoResponse> stockCritico,
        UsuariosResumenResponse usuarios,
        List<MasVendidoResponse> masVendidos,
        long productosActivos) {}
```

### 15.2 Repositorios y consultas

Proyecciones:

```java
public interface VentasMesProjection {
    BigDecimal getTotal();
    long getCantidadPedidos();
}

public interface PedidoEstadoConteoProjection {
    EstadoPedido getEstado();
    long getCantidad();
}
```

`PedidoRepository`:

```java
@Query("""
    select coalesce(sum(p.total), 0) as total, count(p) as cantidadPedidos
    from Pedido p
    where p.estado in :estados and p.createdAt >= :desde and p.createdAt < :hasta
    """)
VentasMesProjection resumenVentas(
        @Param("estados") Collection<EstadoPedido> estados,
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta);

@Query("""
    select p.estado as estado, count(p) as cantidad
    from Pedido p
    group by p.estado
    """)
List<PedidoEstadoConteoProjection> contarPorEstado();
```

`DashboardService` debe manejar el caso en que `resumenVentas` devuelva `null`
(no hay pedidos) y responder `total = 0`, `cantidadPedidos = 0`. No usar `Object[]`.

`UsuarioRepository`:

```java
long countByActivoTrue();
long countByRolNombreAndActivoTrue(String rol);
```

`PerfumeRepository`:

```java
long countByActivoTrueAndDeletedAtIsNull();
List<Perfume> stockCritico(Pageable pageable); // ya definido
```

`PedidoItemRepository.masVendidos(...)` ya definido.

### 15.3 Servicio

`DashboardService.metricas()`:

- Zona `America/Santiago`.
- Mes actual: desde el día 1 a las 00:00 hasta el día 1 del mes siguiente.
- `ventasMes`: pedidos en `pagado`, `preparando`, `enviado`, `entregado` del mes actual.
- `pedidosPorEstado`: todos los pedidos; devolver todos los estados, con 0 si no hay.
- `stockCritico`: top 10 por stock disponible ascendente; incluir `stock`, `stockReservado`
  y `stockCritico`. Solo perfumes activos, no eliminados y con `ml > 0` (no llenar el
  panel con los 104 borradores).
- `usuarios`: activos totales, clientes, vendedores y administradores.
- `masVendidos`: últimos 30 días, pedidos en `pagado`, `preparando`, `enviado` o
  `entregado`, top 5.
- `productosActivos`: perfumes activos no eliminados.

Endpoint:

| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/admin/dashboard` | ADMINISTRADOR, VENDEDOR |

---

## 16. Fase 11 — Seguridad

### 16.1 Reglas en `SecurityConfig`

Agregar las reglas en este orden (antes de las reglas existentes que puedan solaparse):

```java
// Geografía pública
.requestMatchers(HttpMethod.GET,
        "/api/v1/regiones",
        "/api/v1/regiones/*/comunas").permitAll()

// Catálogo público
.requestMatchers(HttpMethod.GET,
        "/api/v1/perfumes",
        "/api/v1/perfumes/*",
        "/api/v1/perfumes/*/imagen",
        "/api/v1/perfumes/*/imagenes",
        "/api/v1/marcas",
        "/api/v1/categorias",
        "/api/v1/etiquetas",
        "/api/v1/notas",
        "/api/v1/temporadas").permitAll()

// Pedidos públicos
.requestMatchers(HttpMethod.POST, "/api/v1/pedidos").permitAll()
.requestMatchers(HttpMethod.GET, "/api/v1/pedidos/publico/*").permitAll()

// MercadoPago público
.requestMatchers(HttpMethod.POST, "/api/v1/pagos/mercadopago/preferencia").permitAll()
.requestMatchers(HttpMethod.POST, "/api/v1/pagos/webhook").permitAll()

// Personal: pedidos (la ruta exacta va antes que /pedidos/*)
.requestMatchers(HttpMethod.GET, "/api/v1/pedidos")
        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

// Cliente autenticado
.requestMatchers(HttpMethod.GET, "/api/v1/pedidos/mios").authenticated()
.requestMatchers(HttpMethod.GET, "/api/v1/pedidos/*").authenticated()

.requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/estado")
        .hasRole(ROL_ADMINISTRADOR)

// Gestión de catálogo: lectura para personal, escritura solo admin
.requestMatchers(HttpMethod.GET, "/api/v1/gestion/**")
        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
.requestMatchers("/api/v1/gestion/**").hasRole(ROL_ADMINISTRADOR)

// Catálogos configurables y configuración: solo admin
.requestMatchers("/api/v1/catalogos/**").hasRole(ROL_ADMINISTRADOR)
.requestMatchers("/api/v1/configuracion/**").hasRole(ROL_ADMINISTRADOR)

// Dashboard
.requestMatchers(HttpMethod.GET, "/api/v1/admin/dashboard")
        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
```

Mantener las reglas existentes de usuarios, blogs, imágenes, contacto y uploads.

### 16.2 Matriz de permisos

| Recurso | Público | CLIENTE | VENDEDOR | ADMINISTRADOR |
|---|---|---|---|---|
| GET catálogo público | ✅ | ✅ | ✅ | ✅ |
| GET `/gestion/**` | ❌ | ❌ | ✅ | ✅ |
| Escritura `/gestion/**` | ❌ | ❌ | ❌ | ✅ |
| POST `/pedidos` | ✅ | ✅ | ✅ | ✅ |
| GET `/pedidos/publico/{token}` | ✅ | ✅ | ✅ | ✅ |
| GET `/pedidos/mios` | ❌ | ✅ | ✅ (vacío o sus propios) | ✅ |
| GET `/pedidos` | ❌ | ❌ | ✅ | ✅ |
| GET `/pedidos/{id}` | ❌ | Solo dueño | ✅ | ✅ |
| PATCH `/pedidos/{id}/estado` | ❌ | ❌ | ❌ | ✅ |
| POST preferencia MP | ✅ | ✅ | ✅ | ✅ |
| POST webhook MP | ✅ (firma) | ✅ | ✅ | ✅ |
| `/catalogos/**` | ❌ | ❌ | ❌ | ✅ |
| `/configuracion/**` | ❌ | ❌ | ❌ | ✅ |
| Dashboard | ❌ | ❌ | ✅ | ✅ |

### 16.3 Defensa en profundidad en servicios

Aunque `SecurityConfig` ya restrinja, los servicios deben validar:

- `PerfumeService` y mantenedores: escritura solo `ADMINISTRADOR` si se invocan desde
  otro lugar.
- `PedidoService.buscar`: dueño o personal.
- `PagoService.crearPreferencia`: dueño o token válido.
- `ImagenService`: operaciones sobre imágenes de perfume solo `ADMINISTRADOR`.

### 16.4 `Roles`

Ampliar `util/Roles`:

```java
public static boolean esAdministrador(Authentication auth) { ... }
public static boolean esPersonal(Authentication auth) { ... } // ya existe
public static boolean esAutenticadoReal(Authentication auth) {
    return auth != null && auth.isAuthenticated()
            && !(auth instanceof AnonymousAuthenticationToken);
}
public static String correo(Authentication auth) {
    return esAutenticadoReal(auth) ? auth.getName() : null;
}
```


---

## 17. Fase 12 — Pruebas

### 17.1 Reglas generales

- Mantener el patrón actual: JUnit 5, Mockito, `@WebMvcTest` con `@Import(SecurityConfig.class)`,
  `@MockitoBean` para servicios y `JwtService`/`UserDetailsService`.
- Los tests no deben llamar a MercadoPago ni a MySQL.
- H2 con `ddl-auto: create-drop`; Flyway deshabilitado.
- Agregar `app.pedidos.liberar-reservas.enabled: false` en `src/test/resources/application.yaml`.
- Usar `Authentication` de prueba con `UsernamePasswordAuthenticationToken` y roles
  `ROLE_ADMINISTRADOR`, `ROLE_VENDEDOR`, `ROLE_CLIENTE`.
- Para `@WebMvcTest` de endpoints públicos, usar `@SecurityRequirements` en el controlador
  y verificar que sin token devuelven `200`.
- Para endpoints de gestión, verificar `401` sin token, `403` con rol incorrecto y `200`
  con rol correcto.
- **Tests existentes que hay que ajustar** al cambiar firmas o enums:
  - `ImagenServiceTest` / `ImagenServiceGestionTest`: `eliminar(id)` pasa a
    `eliminar(id, auth)` y se agregan casos de dueño `PERFUME`.
  - `GestionSeguridadTest`: la verificación de `imagenService.eliminar(7L)` debe incluir
    `Authentication`.
  - `ImagenControllerTest`: actualizar dobles/mocks de `eliminar` y documentación de
    roles por tipo de dueño.
  - Cualquier test que construya `TipoDueno` debe compilar con `PERFUME`.

### 17.2 Tests mínimos por módulo

#### Catálogo

- `PerfumeServiceTest`
  - Listado público excluye borradores/inactivos/eliminados.
  - Listado público aplica `q`, marca, categoría, etiqueta, nota, temporada, precio y stock.
  - Precio efectivo usa `precioIndividual` y cae a `categoria.precioBase`.
  - `stockDisponible = stock - stockReservado`.
  - Crear perfume con etiquetas/notas/imagen principal.
  - Crear con código duplicado → `409`.
  - Crear con slug duplicado → sufijo `-2`.
  - Activar borrador sin `ml` o sin precio → `409`.
  - Actualizar reemplaza etiquetas/notas.
  - Eliminar hace baja lógica y quita items de catálogos.
  - Activar limpia `deletedAt`.
- `PerfumeControllerTest`
  - `GET /perfumes` público.
  - `GET /perfumes/{slug}` público y `404` para borrador.
  - `GET /perfumes/{slug}/imagen` `204` sin portada.
  - `POST/PUT/DELETE /gestion/perfumes` solo admin.
  - Vendedor puede `GET /gestion/perfumes` pero recibe `403` al escribir.
  - Validaciones `400` (nombre, ml, código, color, etc.).
- `MarcaServiceTest`, `CategoriaServiceTest`, `EtiquetaServiceTest`, `NotaServiceTest`
  - CRUD y unicidad.
  - Borrado bloqueado si hay perfumes asociados.
  - Borrado físico si no hay relaciones.
- `MarcaControllerTest` / `CategoriaControllerTest` / etc.
  - Lectura pública solo activos.
  - Gestión con roles.
  - `409` al borrar en uso.

#### Imágenes

- `ImagenServicePerfumeTest`
  - Subir imagen a perfume crea `Imagen` y `PerfumeImagen` con `tipo = galeria`.
  - Asignar principal degrada la anterior.
  - Listar portada y galería.
  - Desacoplar no borra la imagen.
  - Eliminar imagen con dueño perfume → `409`.
  - Vendedor no puede modificar imágenes de perfume → `403`.
- `PerfumeImagenControllerTest`
  - `GET` público de imágenes de perfume público.
  - `POST` multipart solo admin.
  - `204` cuando no hay portada.

#### Pedidos

- `PedidoServiceTest`
  - Invitado crea pedido con `usuario = null`, token y reserva.
  - Cliente autenticado asocia `usuario`.
  - Precio y subtotal se calculan en backend; se ignoran valores del request.
  - Stock insuficiente → `409` y no reserva.
  - Item duplicado → `400`.
  - Comuna inexistente → `404`.
  - Reserva incrementa `stockReservado` y no `stock`.
  - Consulta por token devuelve el pedido.
  - Token inválido → `404`.
  - Cliente solo ve sus pedidos; otro cliente recibe `404`.
  - Personal ve cualquier pedido.
  - Cambio de estado válido e inválido.
  - Cancelar pedido pendiente libera reserva.
  - Cancelar pedido pagado restaura stock.
  - No cancelar `enviado`/`entregado`.
  - Job libera reservas vencidas.
- `PedidoControllerTest`
  - `POST /pedidos` público con `201` y `Location`.
  - `POST /pedidos` con JWT asocia usuario.
  - `GET /pedidos/publico/{token}` público.
  - `GET /pedidos/mios` exige JWT.
  - `GET /pedidos` solo personal.
  - `PATCH /pedidos/{id}/estado` solo admin.
  - `GET /pedidos/{id}` dueño/personal y `404` para otro cliente.

#### MercadoPago

- `MercadoPagoFirmaTest`
  - Firma válida calculada con HMAC-SHA256.
  - Firma inválida → `401`.
  - Firma faltante → `401`.
  - Secreto vacío → `503`.
- `PagoServiceTest` con `MercadoPagoClient` mockeado
  - Crea preferencia y guarda `Pago` pendiente con `preferenciaId`.
  - Pedido pagado → `409`.
  - Reserva vencida → `409`.
  - Invitado sin token → `404`.
  - Token incorrecto → `404`.
  - Webhook aprobado descuenta stock y marca pedido pagado.
  - Webhook repetido es idempotente (no descuenta dos veces).
  - Monto distinto → no marca pagado.
  - Webhook rechazado libera reserva y cancela pedido.
  - Pago aprobado para pedido cancelado → guarda pago y loguea error.
- `PagoControllerTest`
  - `POST /pagos/mercadopago/preferencia` público.
  - `POST /pagos/webhook` público.
  - Respuestas `201`/`200` y errores de firma.

#### Catálogos

- `CatalogoServiceTest`
  - Crear con bloques e items.
  - Slug duplicado → sufijo.
  - Reemplazar bloques con `PUT`.
  - `bloques = null` conserva los existentes.
  - Item duplicado en un bloque → `400`.
  - Perfume inexistente → `404`.
  - Eliminar catálogo borra bloques e items.
  - Activar/desactivar.
- `CatalogoControllerTest`
  - Solo admin.
  - `GET`/`POST`/`PUT`/`DELETE`.
  - `403` para vendedor y cliente.

#### Dashboard

- `DashboardServiceTest`
  - Ventas del mes solo con estados pagados.
  - Pedidos por estado incluye todos los estados con 0.
  - Stock crítico usa `stock - stockReservado`.
  - Usuarios activos por rol.
  - Más vendidos top 5.
- `DashboardControllerTest`
  - Admin y vendedor `200`; cliente `403`; sin token `401`.

#### Geografía y configuración

- `UbicacionControllerTest` público.
- `ConfiguracionServiceTest` upsert, búsqueda, borrado.
- `ConfiguracionControllerTest` solo admin.

### 17.3 Comandos

```bash
./mvnw -q -DskipTests compile
./mvnw test
./mvnw -Dtest=PerfumeServiceTest,PerfumeControllerTest test
./mvnw -Dtest=PagoServiceTest,MercadoPagoFirmaTest test
```

Al cierre, la suite completa debe quedar en verde. Actualizar el número de tests en
`README.md`.

---

## 18. Fase 13 — Documentación

### 18.1 `README.md`

Actualizar:

- Tabla de alcance: catálogo público + gestión, pedidos, pagos, catálogos/configuración y
  dashboard pasan a "Activo".
- Endpoints principales con las rutas nuevas.
- Variables de entorno de MercadoPago.
- Migración `V3`.
- Flujo de borradores: `ml = 0`, `activo = false`; activar exige ml, precio y stock.
- Reserva de stock y token público.
- Tests actualizados.
- Siguiente fase: generación de archivos de catálogo, reembolsos, rate limiting y
  endurecimiento de seguridad.

### 18.2 `docs/mer.md` y `docs/mer.dbml`

Agregar:

- `pedido.token_publico`, `pedido.reserva_activa`, `pedido.stock_descontado`,
  `pedido.expira_at`.
- `perfume.stock_reservado`.
- `pago.preferencia_id`.
- `pago.metodo` con `mercadopago`.
- Explicar el ciclo:
  1. Crear pedido → reserva.
  2. Pago aprobado → descuenta stock y libera reserva.
  3. Pago rechazado / vencimiento / cancelación → libera reserva.
  4. Cancelación de pedido pagado → restaura stock.
- Aclarar que `catalogo_archivo` sigue sin endpoints.

### 18.3 `../AgenciaProyecta_web/documentacion/API.md`

Actualizar el contrato del frontend:

- Eliminar secciones obsoletas de `productos`, `generos`, `lineas`, `colecciones`,
  `carrito` persistente.
- Documentar `PageResponse` en español, porque el backend actual lo usa así.
- Documentar las rutas nuevas y la matriz de permisos.
- Documentar filtros de `/perfumes`.
- Documentar checkout, token público y MercadoPago.
- Documentar que el carrito sigue en `localStorage` y se revalida contra `/perfumes`.
- Documentar que el vendedor es solo lectura.

### 18.4 Swagger

- Revisar que todos los controladores nuevos tengan `@Tag` y `@Operation`.
- Marcar públicos con `@SecurityRequirements`.
- Verificar `http://localhost:8080/swagger-ui.html` y `/v3/api-docs`.
- No documentar `catalogo_archivo`.

### 18.5 `.env.example`

Agregar el bloque de MercadoPago de la sección 13.5 y dejarlo vacío por defecto.

---

## 19. Orden de implementación recomendado

| Fase | Trabajo | Verificación |
|---|---|---|
| 0 | Leer plan, correr suite base, crear rama | `./mvnw test` verde |
| 1 | `V3` + docs del modelo + configuración | Migración aplica en MySQL limpio |
| 2 | Entidades/repositorios de catálogo | `./mvnw -DskipTests compile` |
| 3 | DTOs/mappers/servicios de catálogo | `PerfumeServiceTest` verde |
| 4 | Controladores públicos y de gestión + seguridad | `PerfumeControllerTest` verde |
| 5 | Imágenes de perfumes | `ImagenServicePerfumeTest` verde |
| 6 | Geografía y configuración | Tests de ubicación/config verde |
| 7 | Entidades/repositorios de ventas | Compila y test de contexto |
| 8 | Servicios/controladores de pedidos | `PedidoServiceTest` verde |
| 9 | MercadoPago (cliente, preferencia, webhook) | `PagoServiceTest` verde |
| 10 | Catálogos configurables | `CatalogoServiceTest` verde |
| 11 | Dashboard | `DashboardServiceTest` verde |
| 12 | Seguridad completa y suite | `./mvnw test` verde |
| 13 | README/docs/API.md | Revisión manual |

No avanzar a ventas sin catálogo estable: los pedidos dependen de `Perfume` y del precio
efectivo.

---

## 20. Inventario de archivos

### Crear — entidades

```text
entity/Marca.java
entity/Categoria.java
entity/Etiqueta.java
entity/Nota.java
entity/Perfume.java
entity/PerfumeEtiqueta.java
entity/PerfumeEtiquetaId.java
entity/PerfumeNota.java
entity/PerfumeNotaId.java
entity/PerfumeImagen.java
entity/PerfumeImagenId.java
entity/Pedido.java
entity/PedidoItem.java
entity/Pago.java
entity/Catalogo.java
entity/CatalogoBloque.java
entity/CatalogoBloqueItem.java
entity/Configuracion.java
entity/EstadoPedido.java
entity/EstadoPago.java
entity/MetodoPago.java
entity/TipoEtiqueta.java
entity/Temporada.java
entity/TipoBloque.java
```

### Crear — repositorios

```text
repository/MarcaRepository.java
repository/CategoriaRepository.java
repository/EtiquetaRepository.java
repository/NotaRepository.java
repository/PerfumeRepository.java
repository/PerfumeEtiquetaRepository.java
repository/PerfumeNotaRepository.java
repository/PerfumeImagenRepository.java
repository/PedidoRepository.java
repository/PedidoItemRepository.java
repository/PagoRepository.java
repository/CatalogoRepository.java
repository/CatalogoBloqueRepository.java
repository/CatalogoBloqueItemRepository.java
repository/ConfiguracionRepository.java
```

### Crear — DTOs

```text
dto/MarcaRequest.java, MarcaResponse.java
dto/CategoriaRequest.java, CategoriaResponse.java
dto/EtiquetaRequest.java, EtiquetaResponse.java
dto/NotaRequest.java, NotaResponse.java
dto/TemporadaResponse.java
dto/PerfumeRequest.java, PerfumeEtiquetaRequest.java, PerfumeNotaRequest.java
dto/PerfumeResumenResponse.java, PerfumePublicoResponse.java
dto/PerfumeGestionResumenResponse.java, PerfumeGestionResponse.java
dto/MarcaResumenResponse.java, CategoriaResumenResponse.java
dto/PedidoRequest.java, PedidoItemRequest.java
dto/PedidoCreadoResponse.java, PedidoResumenResponse.java, PedidoResponse.java
dto/PedidoPublicoResponse.java, PedidoItemResponse.java, PagoResponse.java,
dto/PagoResumenResponse.java, CambioEstadoPedidoRequest.java
dto/PreferenciaRequest.java, PreferenciaResponse.java
dto/BloqueItemRequest.java, BloqueRequest.java, CatalogoRequest.java
dto/BloqueItemResponse.java, BloqueResponse.java
dto/CatalogoResponse.java, CatalogoResumenResponse.java
dto/VentasMesResponse.java, PedidoEstadoConteoResponse.java
dto/StockCriticoResponse.java, UsuariosResumenResponse.java
dto/MasVendidoResponse.java, DashboardResponse.java
dto/ConfiguracionRequest.java, ConfiguracionResponse.java
dto/RegionResponse.java, ComunaResponse.java
```

### Crear — mappers, servicios, controladores

```text
mapper/PerfumeMapper.java
mapper/MarcaMapper.java (opcional)
mapper/CategoriaMapper.java (opcional)
mapper/EtiquetaMapper.java (opcional)
mapper/NotaMapper.java (opcional)
mapper/PedidoMapper.java
mapper/CatalogoMapper.java

service/MarcaService.java
service/CategoriaService.java
service/EtiquetaService.java
service/NotaService.java
service/PerfumeService.java
service/PerfumeSpecifications.java
service/PedidoService.java
service/PagoService.java
service/CatalogoService.java
service/DashboardService.java
service/ConfiguracionService.java
service/UbicacionService.java (opcional)

controller/PerfumeController.java
controller/PerfumeGestionController.java
controller/MarcaController.java
controller/MarcaGestionController.java
controller/CategoriaController.java
controller/CategoriaGestionController.java
controller/EtiquetaController.java
controller/EtiquetaGestionController.java
controller/NotaController.java
controller/NotaGestionController.java
controller/PerfumeImagenController.java
controller/PedidoController.java
controller/PagoController.java
controller/CatalogoController.java
controller/DashboardController.java
controller/ConfiguracionController.java
controller/UbicacionController.java
```

### Crear — integración, excepciones y utilidades

```text
integration/mercadopago/MercadoPagoClient.java
integration/mercadopago/MercadoPagoClientImpl.java
integration/mercadopago/dto/*.java
config/MercadoPagoProperties.java
config/MercadoPagoConfig.java
config/SchedulingConfig.java
job/LiberarReservasJob.java
exception/ServicioExternoException.java
exception/FirmaWebhookInvalidaException.java
exception/WebhookNoConfiguradoException.java
util/TokenPublicoUtil.java
util/PrecioUtil.java (opcional)
```

### Modificar

```text
src/main/resources/db/migration/V3__reservas_token_mercadopago.sql   (nuevo)
src/main/resources/application.yaml
src/test/resources/application.yaml
src/main/java/cl/agenciaproyecta/api/security/SecurityConfig.java
src/main/java/cl/agenciaproyecta/api/service/ImagenService.java
src/main/java/cl/agenciaproyecta/api/controller/ImagenController.java
src/main/java/cl/agenciaproyecta/api/dto/TipoDueno.java
src/main/java/cl/agenciaproyecta/api/dto/DuenoResponse.java (solo comentario)
src/main/java/cl/agenciaproyecta/api/service/AlmacenamientoService.java
src/main/java/cl/agenciaproyecta/api/exception/GlobalExceptionHandler.java
src/main/java/cl/agenciaproyecta/api/util/Roles.java
src/main/java/cl/agenciaproyecta/api/repository/RegionRepository.java
src/main/java/cl/agenciaproyecta/api/repository/ComunaRepository.java
src/main/java/cl/agenciaproyecta/api/repository/UsuarioRepository.java
src/main/java/cl/agenciaproyecta/api/AgenciaProyectaApplication.java (o config de scheduling)
README.md
docs/mer.md
docs/mer.dbml
.env.example
../AgenciaProyecta_web/documentacion/API.md
src/test/java/cl/agenciaproyecta/api/service/ImagenServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/ImagenServiceGestionTest.java
src/test/java/cl/agenciaproyecta/api/controller/ImagenControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/GestionSeguridadTest.java
```

### Tests nuevos (resumen)

```text
src/test/java/cl/agenciaproyecta/api/service/PerfumeServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/MarcaServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/CategoriaServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/EtiquetaServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/NotaServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/PedidoServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/PagoServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/CatalogoServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/DashboardServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/ConfiguracionServiceTest.java
src/test/java/cl/agenciaproyecta/api/service/ImagenServicePerfumeTest.java
src/test/java/cl/agenciaproyecta/api/controller/PerfumeControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/PerfumeImagenControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/PedidoControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/PagoControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/CatalogoControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/DashboardControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/UbicacionControllerTest.java
src/test/java/cl/agenciaproyecta/api/controller/ConfiguracionControllerTest.java
src/test/java/cl/agenciaproyecta/api/service/MercadoPagoFirmaTest.java
```

---

## 21. Anexo A — Matriz completa de endpoints

### Público

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/v1/regiones` | Regiones |
| GET | `/api/v1/regiones/{id}/comunas` | Comunas de una región |
| GET | `/api/v1/perfumes` | Listado/filtros de perfumes publicados |
| GET | `/api/v1/perfumes/{slug}` | Detalle público por slug |
| GET | `/api/v1/perfumes/{slug}/imagen` | Portada pública |
| GET | `/api/v1/perfumes/{slug}/imagenes` | Galería pública |
| GET | `/api/v1/marcas` | Marcas activas |
| GET | `/api/v1/categorias` | Categorías activas |
| GET | `/api/v1/etiquetas` | Etiquetas activas, filtro `tipo` |
| GET | `/api/v1/notas` | Notas |
| GET | `/api/v1/temporadas` | Temporadas |
| POST | `/api/v1/pedidos` | Crear pedido (invitado o cliente) |
| GET | `/api/v1/pedidos/publico/{token}` | Consultar pedido por token |
| POST | `/api/v1/pagos/mercadopago/preferencia` | Crear preferencia |
| POST | `/api/v1/pagos/webhook` | Webhook MercadoPago |
| POST | `/api/v1/contactos` | Contacto (existente) |
| GET | `/api/v1/blogs` y `/api/v1/blogs/{id}` | Blogs públicos (existente) |
| GET | `/uploads/**` | Archivos estáticos |

### Cliente autenticado

| Método | Ruta | Descripción |
|---|---|---|
| GET/PUT | `/api/v1/usuarios/me` | Perfil (existente) |
| PATCH | `/api/v1/usuarios/me/desactivar` | Baja de cuenta (existente) |
| GET | `/api/v1/pedidos/mios` | Mis pedidos |
| GET | `/api/v1/pedidos/{id}` | Mi pedido |

### Personal

| Método | Ruta | Rol |
|---|---|---|
| GET | `/api/v1/gestion/perfumes` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/perfumes/{id}` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/marcas` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/categorias` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/etiquetas` | ADMIN, VENDEDOR |
| GET | `/api/v1/gestion/notas` | ADMIN, VENDEDOR |
| GET | `/api/v1/pedidos` | ADMIN, VENDEDOR |
| GET | `/api/v1/admin/dashboard` | ADMIN, VENDEDOR |

### Administrador

| Método | Ruta |
|---|---|
| POST/PUT/PATCH/DELETE | `/api/v1/gestion/perfumes/**` |
| POST/PUT/DELETE | `/api/v1/gestion/marcas/**` |
| POST/PUT/DELETE | `/api/v1/gestion/categorias/**` |
| POST/PUT/DELETE | `/api/v1/gestion/etiquetas/**` |
| POST/PUT/DELETE | `/api/v1/gestion/notas/**` |
| POST/PUT/PATCH/DELETE | `/api/v1/gestion/perfumes/{id}/imagenes/**` |
| PATCH | `/api/v1/pedidos/{id}/estado` |
| GET/POST/PUT/PATCH/DELETE | `/api/v1/catalogos/**` |
| GET/PUT/DELETE | `/api/v1/configuracion/**` |

---

## 22. Anexo B — Ejemplos de request/response

### Crear pedido (invitado)

```http
POST /api/v1/pedidos
Content-Type: application/json

{
  "items": [
    { "perfumeId": 12, "cantidad": 2 }
  ],
  "nombreContacto": "Ana Pérez",
  "correoContacto": "ana@correo.cl",
  "telefonoContacto": "+56912345678",
  "direccionEntrega": "Av. Siempre Viva 123",
  "comunaId": 13101
}
```

```json
{
  "id": 45,
  "tokenPublico": "3f9c...43chars",
  "estado": "pendiente",
  "total": 39980.00,
  "createdAt": "2026-12-03T12:00:00"
}
```

### Consultar pedido por token

```http
GET /api/v1/pedidos/publico/3f9c...43chars
```

### Crear preferencia

```http
POST /api/v1/pagos/mercadopago/preferencia
Content-Type: application/json

{
  "pedidoId": 45,
  "tokenPublico": "3f9c...43chars"
}
```

```json
{
  "pedidoId": 45,
  "preferenciaId": "123456789-abc",
  "initPoint": "https://www.mercadopago.cl/checkout/...",
  "sandboxInitPoint": "https://sandbox.mercadopago.cl/checkout/..."
}
```

### Crear perfume (admin)

```http
POST /api/v1/gestion/perfumes
Content-Type: application/json
Authorization: Bearer <token>

{
  "nombre": "212 Sexy",
  "marcaId": 1,
  "categoriaId": 2,
  "descripcion": "Perfume floral dulce.",
  "ml": 100,
  "codigo": "PERF-105",
  "precioIndividual": 39990.00,
  "moneda": "CLP",
  "stock": 10,
  "stockCritico": 2,
  "temporada": "todo_el_ano",
  "activo": true,
  "etiquetas": [
    { "etiquetaId": 3, "esPrincipal": true },
    { "etiquetaId": 10 }
  ],
  "notas": [
    { "notaId": 1 },
    { "notaId": 5 }
  ],
  "imagenPrincipalId": 7
}
```

### Crear catálogo configurable

```http
POST /api/v1/catalogos
Content-Type: application/json
Authorization: Bearer <token>

{
  "nombre": "Catálogo Otoño 2026",
  "descripcion": "Selección editorial",
  "activo": true,
  "bloques": [
    {
      "titulo": "Portada",
      "tipo": "portada",
      "orden": 0,
      "items": []
    },
    {
      "titulo": "Tops Dulces",
      "tipo": "grilla",
      "orden": 1,
      "items": [
        { "perfumeId": 12, "orden": 0 },
        { "perfumeId": 18, "orden": 1 }
      ]
    }
  ]
}
```

---

## 23. Anexo C — Checklist de aceptación

- [ ] `V3` aplica en una base MySQL 8.4 limpia después de `V1` y `V2`.
- [ ] `./mvnw test` queda en verde y el número de tests se actualiza en README.
- [ ] La app arranca sin `MP_ACCESS_TOKEN` (solo falla la creación de preferencia).
- [ ] `GET /api/v1/perfumes` no muestra los 104 borradores.
- [ ] `GET /api/v1/gestion/perfumes` sí muestra los borradores al personal.
- [ ] Un `VENDEDOR` puede leer gestión y pedidos, pero recibe `403` al escribir.
- [ ] Un `CLIENTE` no puede entrar a `/gestion/**`, `/catalogos/**` ni `/configuracion/**`.
- [ ] Crear pedido como invitado devuelve token y descuenta disponibilidad (reserva).
- [ ] Consultar por token funciona sin JWT; token inválido devuelve `404`.
- [ ] Cliente autenticado ve solo sus pedidos.
- [ ] Pago aprobado descuenta stock y marca pedido `pagado`.
- [ ] Webhook repetido no descuenta stock dos veces.
- [ ] Pago rechazado libera la reserva.
- [ ] Cancelar pedido pendiente libera reserva; cancelar pagado restaura stock.
- [ ] Job de reservas vencidas cancela pedidos abandonados.
- [ ] MercadoPago sandbox devuelve `init_point`/`sandbox_init_point`.
- [ ] Firma de webhook inválida devuelve `401`.
- [ ] Dashboard devuelve las cinco métricas.
- [ ] Swagger muestra todas las rutas y los públicos sin candado.
- [ ] `docs/mer.md`, `docs/mer.dbml`, README y API.md actualizados.
- [ ] No se agregaron endpoints de `catalogo_archivo`.

---

## 24. Anexo D — Riesgos y decisiones abiertas

| Riesgo | Mitigación |
|---|---|
| Ventana de sobreventa | Reserva temporal + job de vencimiento + revalidación al aprobar pago. |
| Webhook aprobado después de cancelar la reserva | Se registra el pago y se loguea `ERROR` para reembolso manual. No hay reembolso automático en esta fase. |
| Credenciales MercadoPago ausentes | La app arranca; el endpoint de preferencia responde `409` claro. |
| Webhook sin URL pública | Documentar ngrok/cloudflared; en tests se mockea el cliente. |
| Checksums de Flyway | Recrear la base local; no editar `V1`/`V2` después de aplicar `V3`. |
| Token público filtrado | Tratarlo como secreto; no loguearlo ni incluirlo en listados. Rate limiting queda para otra fase. |
| Borrado de mantenedores en uso | `409` claro; no se permite borrado físico. |
| Baja de perfume con ventas | Baja lógica; nunca borrar físicamente. |
| Mapeo de claves compuestas | Usar `@EmbeddedId` + `@MapsId`; si un derived query falla, usar `@Query`. |
| `PageResponse` en español vs. frontend | Actualizar `API.md`; no cambiar el contrato actual del backend. |
| Vendedor con acceso a imágenes de blog | Se mantiene; solo se bloquea la edición de imágenes con dueño `PERFUME`. |
| `catalogo_archivo` sin endpoints | Documentarlo; no crear entidad ni controlador en esta fase. |
| Precio 0 en categorías seed | El seed tiene `precio_base = 0`; activar un perfume sin precio individual debe fallar con `409`. |

### Preguntas que no se deben reabrir sin el usuario

- ¿Pagos manuales? **No.**
- ¿Generación de archivos de catálogo? **No.**
- ¿Filtros guardados en bloques? **No.**
- ¿Carrito persistente? **No.**
- ¿Vendedor edita catálogo? **No.**
- ¿Código legible de pedido? **No; id + fecha.**
- ¿Consulta de invitado por correo? **No; token público.**

---

## 25. Mensaje para el usuario al terminar la implementación

Cuando la suite esté en verde y la documentación actualizada, entregar un resumen con:

1. Rutas nuevas y ejemplos.
2. Variables de entorno necesarias.
3. Cómo aplicar `V3` y recrear la base local.
4. Cómo probar MercadoPago en sandbox.
5.Resultado de `./mvnw test` (tests, fallos, errores).
6. Pendientes reales (generación de archivos, reembolsos, rate limiting).

No afirmar que MercadoPago está probado end-to-end si solo se probó con mocks. Indicar
explícitamente qué se validó con sandbox real y qué con pruebas automatizadas.

