package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Imagen asociada a un perfume. "principal" es la portada; el resto galería.
 */
@Entity
@Table(name = "perfume_imagen",
        uniqueConstraints = @UniqueConstraint(name = "uk_perfume_imagen", columnNames = {"perfume_id", "imagen_id"}))
@Getter
@Setter
@NoArgsConstructor
public class PerfumeImagen {

    public static final String TIPO_PRINCIPAL = "principal";
    public static final String TIPO_GALERIA = "galeria";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfume_id", nullable = false)
    private Perfume perfume;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imagen_id", nullable = false)
    private Imagen imagen;

    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo = TIPO_GALERIA;

    @Column(name = "orden", nullable = false)
    private Integer orden = 0;
}
