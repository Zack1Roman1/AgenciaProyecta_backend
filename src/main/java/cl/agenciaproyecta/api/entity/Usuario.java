package cl.agenciaproyecta.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** RUN normalizado: sin puntos ni guion, con dígito verificador. */
    @Column(name = "run", nullable = false, unique = true, length = 9)
    private String run;

    @Column(name = "apellidos", nullable = false)
    private String apellidos;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "correo", nullable = false, unique = true)
    private String correo;

    @Column(name = "direccion", nullable = false)
    private String direccion;

    @Column(name = "fecha_nacimiento", nullable = false)
    private LocalDate fechaNacimiento;

    @Column(name = "telefono", nullable = false, length = 15)
    private String telefono;

    /** NULL cuando la cuenta se creó solo con Google. */
    @Column(name = "password_hash")
    private String passwordHash;

    /** Identificador estable de Google ("sub"). NULL si la cuenta no está vinculada. */
    @Column(name = "google_id", unique = true)
    private String googleId;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rol_id", nullable = false)
    private Rol rol;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "comuna_id", nullable = false)
    private Comuna comuna;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /** Fecha de alta de la cuenta. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void antesDeCrear() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
