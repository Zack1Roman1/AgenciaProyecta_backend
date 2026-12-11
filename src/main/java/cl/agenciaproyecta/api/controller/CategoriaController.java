package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.CategoriaRequest;
import cl.agenciaproyecta.api.dto.CategoriaResponse;
import cl.agenciaproyecta.api.service.CategoriaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/categorias")
@RequiredArgsConstructor
@Tag(name = "Categorías", description = "Categorías de perfumes")
public class CategoriaController {

    private final CategoriaService categoriaService;

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar categorías activas (público)")
    public List<CategoriaResponse> listar() {
        return categoriaService.listarPublico();
    }

    @GetMapping("/gestion")
    @Operation(summary = "Listar categorías para gestión (ADMINISTRADOR o VENDEDOR)")
    public List<CategoriaResponse> listarGestion() {
        return categoriaService.listarGestion();
    }

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Ver categoría (público)")
    public CategoriaResponse buscar(@PathVariable Long id) {
        return categoriaService.buscar(id);
    }

    @PostMapping
    @Operation(summary = "Crear categoría (ADMINISTRADOR o VENDEDOR)")
    public ResponseEntity<CategoriaResponse> crear(@Valid @RequestBody CategoriaRequest request) {
        CategoriaResponse creada = categoriaService.crear(request);
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(uri).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar categoría (ADMINISTRADOR o VENDEDOR)")
    public CategoriaResponse actualizar(@PathVariable Long id, @Valid @RequestBody CategoriaRequest request) {
        return categoriaService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar categoría (ADMINISTRADOR o VENDEDOR)")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        categoriaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
