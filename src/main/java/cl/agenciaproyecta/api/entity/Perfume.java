package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Unidad vendible del catálogo: cada fila es una presentación con su propio
 * ml, SKU, precio y stock.
 */
@Entity
@Table(name = "perfume")
@Getter
@Setter
@NoArgsConstructor
public class Perfume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "slug", nullable = false, unique = true)
    private String slug;

    @Column(name = "marca_id", nullable = false)
    private Long marcaId;

    @Column(name = "categoria_id", nullable = false)
    private Long categoriaId;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "ml", nullable = false)
    private Integer ml = 0;

    @Column(name = "codigo", nullable = false, unique = true, length = 60)
    private String codigo;

    /** NULL mientras el perfume siga siendo un borrador sin precio. */
    @Column(name = "precio", precision = 12, scale = 2)
    private BigDecimal precio;

    /** 0..90. La columna es TINYINT (V7): se declara el tipo JDBC para que ddl-auto=validate coincida. */
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "descuento", nullable = false)
    private Integer descuento = 0;

    @Column(name = "precio_oferta", precision = 12, scale = 2)
    private BigDecimal precioOferta;

    @Column(name = "moneda", nullable = false, length = 3)
    private String moneda = "CLP";

    @Column(name = "stock", nullable = false)
    private Integer stock = 0;

    @Column(name = "stock_critico", nullable = false)
    private Integer stockCritico = 3;

    @Column(name = "temporada", length = 20)
    private String temporada;

    @Column(name = "destacado", nullable = false)
    private Boolean destacado = false;

    @Column(name = "novedad", nullable = false)
    private Boolean novedad = false;

    @Column(name = "vistas", nullable = false)
    private Integer vistas = 0;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // Las colecciones se cargan en lotes (@BatchSize) para no hacer una consulta por perfume al listar.
    @BatchSize(size = 50)
    @OneToMany(mappedBy = "perfume", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC, id ASC")
    private List<PerfumeImagen> imagenes = new ArrayList<>();

    @BatchSize(size = 50)
    @ManyToMany
    @JoinTable(name = "perfume_etiqueta",
            joinColumns = @JoinColumn(name = "perfume_id"),
            inverseJoinColumns = @JoinColumn(name = "etiqueta_id"))
    private Set<Etiqueta> etiquetas = new HashSet<>();

    /** Las notas conservan su orden (columna perfume_nota.orden): salida, corazón y fondo. */
    @BatchSize(size = 50)
    @ManyToMany
    @JoinTable(name = "perfume_nota",
            joinColumns = @JoinColumn(name = "perfume_id"),
            inverseJoinColumns = @JoinColumn(name = "nota_id"))
    @OrderColumn(name = "orden")
    private List<Nota> notas = new ArrayList<>();
}
