package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.MarcaRequest;
import cl.agenciaproyecta.api.dto.MarcaResponse;
import cl.agenciaproyecta.api.service.MarcaService;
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
@RequestMapping("/api/v1/marcas")
@RequiredArgsConstructor
@Tag(name = "Marcas", description = "Marcas de perfumes")
public class MarcaController {

    private final MarcaService marcaService;

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar marcas activas (público)")
    public List<MarcaResponse> listar() {
        return marcaService.listarPublico();
    }

    @GetMapping("/gestion")
    @Operation(summary = "Listar marcas para gestión (ADMINISTRADOR o VENDEDOR)")
    public List<MarcaResponse> listarGestion() {
        return marcaService.listarGestion();
    }

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Ver marca (público)")
    public MarcaResponse buscar(@PathVariable Long id) {
        return marcaService.buscar(id);
    }

    @PostMapping
    @Operation(summary = "Crear marca (ADMINISTRADOR o VENDEDOR)")
    public ResponseEntity<MarcaResponse> crear(@Valid @RequestBody MarcaRequest request) {
        MarcaResponse creada = marcaService.crear(request);
        URI uri = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(uri).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar marca (ADMINISTRADOR o VENDEDOR)")
    public MarcaResponse actualizar(@PathVariable Long id, @Valid @RequestBody MarcaRequest request) {
        return marcaService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar marca (ADMINISTRADOR o VENDEDOR)")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        marcaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
