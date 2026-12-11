package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.ComunaResponse;
import cl.agenciaproyecta.api.dto.RegionResponse;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.RegionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Ubicación", description = "Regiones y comunas para formularios")
public class UbicacionController {

    private final RegionRepository regionRepository;
    private final ComunaRepository comunaRepository;

    @GetMapping("/regiones")
    @SecurityRequirements
    @Operation(summary = "Listar regiones (público)")
    public List<RegionResponse> regiones() {
        return regionRepository.findAllByOrderByNombreAsc().stream()
                .map(r -> new RegionResponse(r.getId(), r.getNombre()))
                .toList();
    }

    @GetMapping("/regiones/{id}/comunas")
    @SecurityRequirements
    @Operation(summary = "Listar comunas de una región (público)")
    public List<ComunaResponse> comunasPorRegion(@PathVariable Integer id) {
        return comunaRepository.findByRegionIdOrderByNombreAsc(id).stream()
                .map(c -> new ComunaResponse(c.getId(), c.getNombre(), c.getRegion().getId(), c.getRegion().getNombre()))
                .toList();
    }

    @GetMapping("/comunas")
    @SecurityRequirements
    @Operation(summary = "Listar comunas (público, opcionalmente filtradas por regionId)")
    public List<ComunaResponse> comunas(@RequestParam(required = false) Integer regionId) {
        var lista = regionId == null
                ? comunaRepository.findAllByOrderByNombreAsc()
                : comunaRepository.findByRegionIdOrderByNombreAsc(regionId);
        return lista.stream()
                .map(c -> new ComunaResponse(c.getId(), c.getNombre(), c.getRegion().getId(), c.getRegion().getNombre()))
                .toList();
    }
}
