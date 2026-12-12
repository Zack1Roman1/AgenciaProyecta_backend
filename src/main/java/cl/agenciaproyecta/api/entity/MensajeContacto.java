package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Mensaje enviado por cualquier visitante desde el formulario de contacto. */
@Entity
@Table(name = "mensaje_contacto")
@Getter
@Setter
@NoArgsConstructor
public class MensajeContacto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "correo", nullable = false, length = 250)
    private String correo;

    @Column(name = "asunto", length = 150)
    private String asunto;

    @Column(name = "comentario", nullable = false, length = 500)
    private String comentario;

    /** El administrador lo marca al leerlo en el panel. */
    @Column(name = "leido", nullable = false)
    private Boolean leido = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
