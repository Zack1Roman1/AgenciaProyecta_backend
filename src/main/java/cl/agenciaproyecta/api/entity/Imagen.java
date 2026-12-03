package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Catálogo de imágenes. Una fila por ruta; la misma imagen puede estar
 * asociada a varios blogs o perfumes.
 */
@Entity
@Table(name = "imagen")
@Getter
@Setter
@NoArgsConstructor
public class Imagen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ruta", nullable = false, length = 1000, unique = true)
    private String ruta;

    @Column(name = "alt", length = 255)
    private String alt;
}
