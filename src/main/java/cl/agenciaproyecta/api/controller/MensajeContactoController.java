package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.MarcarLeidoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.service.MensajeContactoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/contactos")
@RequiredArgsConstructor
@Tag(name = "Contacto", description = "Formulario de contacto")
public class MensajeContactoController {

    private final MensajeContactoService mensajeContactoService;

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Enviar un contacto (público, sin sesión)")
    public ResponseEntity<MensajeContactoResponse> crear(@Valid @RequestBody MensajeContactoRequest request) {
        MensajeContactoResponse creado = mensajeContactoService.crear(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @GetMapping
    @Operation(summary = "Listar contactos recibidos (ADMINISTRADOR)",
            description = "leido=true|false filtra por estado de lectura; sin el parámetro devuelve todos.")
    public PageResponse<MensajeContactoResponse> listar(@RequestParam(required = false) Boolean leido,
                                                        @ParameterObject Pageable pageable) {
        return mensajeContactoService.listar(leido, pageable);
    }

    @PatchMapping("/{id}/leido")
    @Operation(summary = "Marcar un contacto como leído o no leído (ADMINISTRADOR)")
    public MensajeContactoResponse marcarLeido(@PathVariable Long id, @Valid @RequestBody MarcarLeidoRequest request) {
        return mensajeContactoService.marcarLeido(id, request.leido());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un contacto (ADMINISTRADOR)")
    public void eliminar(@PathVariable Long id) {
        mensajeContactoService.eliminar(id);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver un contacto (ADMINISTRADOR)")
    public MensajeContactoResponse buscarPorId(@PathVariable Long id) {
        return mensajeContactoService.buscarPorId(id);
    }
}
