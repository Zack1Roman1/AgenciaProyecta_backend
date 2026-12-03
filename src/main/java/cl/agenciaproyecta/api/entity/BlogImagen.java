package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Imagen asociada a un blog. "principal" es la portada; el resto son galería.
 * La misma imagen solo puede aparecer una vez en cada blog.
 */
@Entity
@Table(name = "blog_imagen",
        uniqueConstraints = @UniqueConstraint(name = "uk_blog_imagen", columnNames = {"blog_id", "imagen_id"}))
@Getter
@Setter
@NoArgsConstructor
public class BlogImagen {

    public static final String TIPO_PRINCIPAL = "principal";
    public static final String TIPO_GALERIA = "galeria";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blog_id", nullable = false)
    private Blog blog;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imagen_id", nullable = false)
    private Imagen imagen;

    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo = TIPO_GALERIA;

    @Column(name = "orden", nullable = false)
    private Integer orden = 0;
}
