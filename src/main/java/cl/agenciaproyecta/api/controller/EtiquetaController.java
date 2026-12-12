package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.entity.Etiqueta;
import cl.agenciaproyecta.api.repository.EtiquetaRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/etiquetas")
@RequiredArgsConstructor
@Tag(name = "Etiquetas", description = "Etiquetas de perfumes (género, familia, descriptor)")
public class EtiquetaController {

    private final EtiquetaRepository etiquetaRepository;

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Listar etiquetas (público). Filtrar por tipo=GENERO|FAMILIA|DESCRIPTOR")
    public List<Map<String, Object>> listar(@RequestParam(required = false) String tipo) {
        List<Etiqueta> etiquetas = (tipo == null || tipo.isBlank())
                ? etiquetaRepository.findAll()
                : etiquetaRepository.findByTipoAndActivoTrueOrderByOrdenAscNombreAsc(tipo.trim().toUpperCase());
        return etiquetas.stream()
                .map(e -> Map.<String, Object>of("id", e.getId(), "nombre", e.getNombre(), "tipo", e.getTipo()))
                .toList();
    }
}
