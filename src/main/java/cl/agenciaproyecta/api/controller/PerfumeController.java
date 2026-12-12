package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.DuplicarPerfumeRequest;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfumeFiltro;
import cl.agenciaproyecta.api.dto.PerfumeRequest;
import cl.agenciaproyecta.api.dto.PerfumeResponse;
import cl.agenciaproyecta.api.dto.ImagenResponse;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.service.ImagenService;
import cl.agenciaproyecta.api.service.PerfumeService;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/perfumes")
@RequiredArgsConstructor
@Tag(name = "Perfumes", description = "Catálogo de perfumes (productos vendibles)")
public class PerfumeController {

    private final PerfumeService perfumeService;
    private final ImagenService imagenService;

    @GetMapping
    @Operation(summary = "Listar perfumes activos (público)",
            description = "Filtros opcionales y combinables; los de lista aceptan repetición "
                    + "(?genero=Hombre&genero=Mixto). Orden: vistos (defecto), precio-asc, precio-desc, "
                    + "novedades, nombre. Paginado con page y size.")
    public PageResponse<PerfumeResponse> listar(@ParameterObject PerfumeFiltro filtro,
                                                @ParameterObject Pageable pageable) {
        return perfumeService.listarPublico(filtro, pageable);
    }

    @GetMapping("/slug/{slug}")
    @Operation(summary = "Ver un perfume activo por slug (público)")
    public PerfumeResponse buscarPorSlug(@PathVariable String slug) {
        return perfumeService.buscarPublicoPorSlug(slug);
    }

    @PostMapping("/slug/{slug}/vista")
    @Operation(summary = "Registrar vista de un perfume (público)")
    public ResponseEntity<Void> registrarVista(@PathVariable String slug) {
        perfumeService.registrarVista(slug);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver un perfume activo (público)")
    public PerfumeResponse buscar(@PathVariable Long id) {
        return perfumeService.buscarPublico(id);
    }

    @GetMapping("/gestion")
    @Operation(summary = "Listar perfumes para gestión, incluye inactivos (ADMINISTRADOR o VENDEDOR)",
            description = "Mismos filtros que el listado público más stock=con|bajo|agotado y soloCriticos. "
                    + "Con soloCriticos y sin orden, se ordena por stock ascendente.")
    public PageResponse<PerfumeResponse> listarGestion(@ParameterObject PerfumeFiltro filtro,
                                                       @ParameterObject Pageable pageable) {
        return perfumeService.listarGestion(filtro, pageable);
    }

    @GetMapping("/gestion/slug/{slug}")
    @Operation(summary = "Ver un perfume por slug para gestión (ADMINISTRADOR o VENDEDOR)")
    public PerfumeResponse buscarGestionPorSlug(@PathVariable String slug) {
        return perfumeService.buscarGestionPorSlug(slug);
    }

    @GetMapping("/gestion/{id}")
    @Operation(summary = "Ver un perfume para gestión (ADMINISTRADOR o VENDEDOR)")
    public PerfumeResponse buscarGestion(@PathVariable Long id) {
        return perfumeService.buscarGestion(id);
    }

    @PostMapping
    @Operation(summary = "Crear un perfume (ADMINISTRADOR)")
    public ResponseEntity<PerfumeResponse> crear(@Valid @RequestBody PerfumeRequest request) {
        PerfumeResponse creado = perfumeService.crear(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar un perfume (ADMINISTRADOR)")
    public PerfumeResponse actualizar(@PathVariable Long id, @Valid @RequestBody PerfumeRequest request) {
        return perfumeService.actualizar(id, request);
    }

    @PostMapping("/{id}/duplicar")
    @Operation(summary = "Crear otra presentación (otro ml) de un perfume (ADMINISTRADOR)",
            description = "Copia marca, categoría, etiquetas, notas, descripción e imagen principal. "
                    + "Slug {slug-base}-{ml}ml y código {código-base}-{ml}.")
    public ResponseEntity<PerfumeResponse> duplicar(@PathVariable Long id,
                                                    @Valid @RequestBody DuplicarPerfumeRequest request) {
        PerfumeResponse creado = perfumeService.duplicar(id, request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/perfumes/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @PatchMapping("/{id}/activar")
    @Operation(summary = "Activar un perfume (ADMINISTRADOR)")
    public PerfumeResponse activar(@PathVariable Long id) {
        return perfumeService.cambiarEstado(id, true);
    }

    @PatchMapping("/{id}/desactivar")
    @Operation(summary = "Desactivar un perfume (ADMINISTRADOR)")
    public PerfumeResponse desactivar(@PathVariable Long id) {
        return perfumeService.cambiarEstado(id, false);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un perfume (borrado lógico) (ADMINISTRADOR)")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        perfumeService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/imagenes")
    @Operation(summary = "Listar imágenes de un perfume activo (público)")
    public List<ImagenResumen> imagenes(@PathVariable Long id) {
        return imagenService.listarPorPerfume(id);
    }

    @GetMapping("/{id}/imagen")
    @Operation(summary = "Obtener portada de un perfume (público, 204 si no tiene)")
    public ResponseEntity<ImagenResumen> portada(@PathVariable Long id) {
        ImagenResumen imagen = imagenService.obtenerPortadaPerfume(id);
        return imagen == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(imagen);
    }

    @GetMapping("/gestion/{id}/imagenes")
    @Operation(summary = "Listar imágenes de un perfume para gestión (ADMINISTRADOR o VENDEDOR)")
    public List<ImagenResumen> imagenesGestion(@PathVariable Long id) {
        return imagenService.listarPorPerfumeGestion(id);
    }

    @PostMapping(value = "/{id}/imagenes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir imagen y agregarla al perfume (ADMINISTRADOR)")
    public ResponseEntity<ImagenResponse> subirImagen(@PathVariable Long id,
                                                      @RequestParam("archivo") MultipartFile archivo,
                                                      Authentication autenticacion) {
        ImagenResponse imagen = imagenService.subirYAgregarAPerfume(id, archivo, autenticacion);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest().path("/{idImagen}")
                .buildAndExpand(imagen.id()).toUri();
        return ResponseEntity.created(ubicacion).body(imagen);
    }

    @PostMapping("/{id}/imagenes/{idImagen}")
    @Operation(summary = "Agregar imagen existente al perfume (ADMINISTRADOR)")
    public ImagenResponse agregarImagenExistente(@PathVariable Long id, @PathVariable Long idImagen,
                                                 Authentication autenticacion) {
        return imagenService.agregarExistenteAPerfume(id, idImagen, autenticacion);
    }

    @PutMapping("/{id}/imagen-principal/{idImagen}")
    @Operation(summary = "Cambiar portada del perfume (ADMINISTRADOR)")
    public ImagenResponse cambiarPortada(@PathVariable Long id, @PathVariable Long idImagen,
                                         Authentication autenticacion) {
        return imagenService.asignarPortadaPerfume(id, idImagen, autenticacion);
    }

    @DeleteMapping("/{id}/imagenes/{idImagen}")
    @Operation(summary = "Quitar imagen de un perfume (ADMINISTRADOR)")
    public ImagenResponse quitarImagen(@PathVariable Long id, @PathVariable Long idImagen,
                                       Authentication autenticacion) {
        return imagenService.desacoplarDePerfume(id, idImagen, autenticacion);
    }
}
