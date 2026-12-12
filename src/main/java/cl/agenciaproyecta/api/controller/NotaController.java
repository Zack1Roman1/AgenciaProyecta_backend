package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.entity.Nota;
import cl.agenciaproyecta.api.repository.NotaRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notas")
@RequiredArgsConstructor
@Tag(name = "Notas", description = "Notas olfativas")
public class NotaController {

    private final NotaRepository notaRepository;

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar notas (público)")
    public List<Map<String, Object>> listar() {
        return notaRepository.findAllByOrderByNombreAsc().stream()
                .map(n -> Map.<String, Object>of("id", n.getId(), "nombre", n.getNombre(), "slug", n.getSlug()))
                .toList();
    }
}
