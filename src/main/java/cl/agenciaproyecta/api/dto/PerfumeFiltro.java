package cl.agenciaproyecta.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Filtros de {@code GET /perfumes} y {@code GET /perfumes/gestion}. Todos son opcionales y
 * combinables; los de lista aceptan repetición ({@code ?genero=Hombre&genero=Mixto}).
 * Se enlaza desde la query string: por eso usa tipos envoltorio (ausente = null).
 * {@code stock} y {@code soloCriticos} solo se aplican en gestión.
 */
public record PerfumeFiltro(
        String q,
        List<Long> categoriaId,
        Long marcaId,
        List<String> genero,
        List<String> familia,
        List<String> descriptor,
        List<String> nota,
        List<String> temporada,
        List<Integer> ml,
        BigDecimal minPrecio,
        BigDecimal maxPrecio,
        Boolean soloOfertas,
        Boolean soloDestacados,
        Boolean soloNovedades,
        Boolean disponibles,
        @Schema(description = "Solo gestión: con | bajo | agotado") String stock,
        @Schema(description = "Solo gestión: stock <= stockCritico") Boolean soloCriticos,
        @Schema(description = "vistos (defecto) | precio-asc | precio-desc | novedades | nombre; "
                + "en gestión también stock-asc") String orden
) {

    public PerfumeFiltro {
        categoriaId = lista(categoriaId);
        genero = lista(genero);
        familia = lista(familia);
        descriptor = lista(descriptor);
        nota = lista(nota);
        temporada = lista(temporada);
        ml = lista(ml);
    }

    public static PerfumeFiltro vacio() {
        return new PerfumeFiltro(null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
    }

    private static <T> List<T> lista(List<T> valores) {
        return valores == null ? List.of() : valores.stream().filter(v -> v != null).toList();
    }
}
