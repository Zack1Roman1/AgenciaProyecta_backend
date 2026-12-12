package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.dto.PerfumeFiltro;
import cl.agenciaproyecta.api.entity.Etiqueta;
import cl.agenciaproyecta.api.entity.Marca;
import cl.agenciaproyecta.api.entity.Nota;
import cl.agenciaproyecta.api.entity.Perfume;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Filtros y orden del catálogo (contrato 4.2). Las colecciones se filtran con subconsultas
 * EXISTS para no duplicar filas ni romper la paginación. El orden se aplica aquí (también
 * por precio efectivo) y la consulta se pagina con un Pageable SIN sort.
 */
public final class PerfumeSpecs {

    public static final String ORDEN_VISTOS = "vistos";
    public static final String ORDEN_PRECIO_ASC = "precio-asc";
    public static final String ORDEN_PRECIO_DESC = "precio-desc";
    public static final String ORDEN_NOVEDADES = "novedades";
    public static final String ORDEN_NOMBRE = "nombre";
    public static final String ORDEN_STOCK_ASC = "stock-asc";

    private PerfumeSpecs() {
    }

    /**
     * @param gestion true en el panel: incluye inactivos y habilita {@code stock} y {@code soloCriticos}.
     *                En el catálogo público solo hay perfumes activos y esos dos filtros se ignoran.
     */
    public static Specification<Perfume> de(PerfumeFiltro f, boolean gestion) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();

            p.add(cb.isNull(root.get("deletedAt")));
            if (!gestion) {
                p.add(cb.isTrue(root.get("activo")));
            }

            if (tieneTexto(f.q())) {
                p.add(coincideTexto(root, query, cb, f.q().trim(), gestion));
            }
            if (!f.categoriaId().isEmpty()) {
                p.add(root.get("categoriaId").in(f.categoriaId()));
            }
            if (f.marcaId() != null) {
                p.add(cb.equal(root.get("marcaId"), f.marcaId()));
            }
            if (!f.genero().isEmpty()) {
                p.add(existeEtiqueta(root, query, cb, "GENERO", minusculas(f.genero())));
            }
            if (!f.familia().isEmpty()) {
                p.add(existeEtiqueta(root, query, cb, "FAMILIA", minusculas(f.familia())));
            }
            if (!f.descriptor().isEmpty()) {
                p.add(existeEtiqueta(root, query, cb, "DESCRIPTOR", minusculas(f.descriptor())));
            }
            if (!f.nota().isEmpty()) {
                p.add(existeNota(root, query, cb, minusculas(f.nota())));
            }
            if (!f.temporada().isEmpty()) {
                p.add(root.get("temporada").in(f.temporada()));
            }
            if (!f.ml().isEmpty()) {
                p.add(root.get("ml").in(f.ml()));
            }

            Expression<BigDecimal> efectivo = precioEfectivo(root, cb);
            if (f.minPrecio() != null) {
                p.add(cb.greaterThanOrEqualTo(efectivo, f.minPrecio()));
            }
            if (f.maxPrecio() != null) {
                p.add(cb.lessThanOrEqualTo(efectivo, f.maxPrecio()));
            }

            if (Boolean.TRUE.equals(f.soloOfertas())) {
                p.add(cb.greaterThan(root.<Integer>get("descuento"), 0));
            }
            if (Boolean.TRUE.equals(f.soloDestacados())) {
                p.add(cb.isTrue(root.get("destacado")));
            }
            if (Boolean.TRUE.equals(f.soloNovedades())) {
                p.add(cb.isTrue(root.get("novedad")));
            }
            if (Boolean.TRUE.equals(f.disponibles())) {
                p.add(cb.greaterThan(root.<Integer>get("stock"), 0));
            }

            if (gestion) {
                if (Boolean.TRUE.equals(f.soloCriticos())) {
                    p.add(cb.le(root.<Integer>get("stock"), root.<Integer>get("stockCritico")));
                }
                aplicarStock(p, root, cb, f.stock());
            }

            if (query != null && !Long.class.equals(query.getResultType())) {
                query.orderBy(ordenar(root, cb, f, gestion));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    private static void aplicarStock(List<Predicate> p, Root<Perfume> root, CriteriaBuilder cb, String stock) {
        if (!tieneTexto(stock)) {
            return;
        }
        Expression<Integer> existencias = root.get("stock");
        switch (stock.trim().toLowerCase(Locale.ROOT)) {
            case "con" -> p.add(cb.greaterThan(existencias, 0));
            case "agotado" -> p.add(cb.equal(existencias, 0));
            case "bajo" -> {
                p.add(cb.greaterThan(existencias, 0));
                p.add(cb.le(existencias, root.<Integer>get("stockCritico")));
            }
            default -> {
                // valor desconocido: se ignora, igual que un orden desconocido
            }
        }
    }

    /** nombre, marca, notas y descriptores (y el código, solo en gestión). */
    private static Predicate coincideTexto(Root<Perfume> root, CriteriaQuery<?> query, CriteriaBuilder cb,
                                           String q, boolean gestion) {
        String patron = "%" + escaparLike(q.toLowerCase(Locale.ROOT)) + "%";
        List<Predicate> alternativas = new ArrayList<>();
        alternativas.add(cb.like(cb.lower(root.<String>get("nombre")), patron, '\\'));
        if (gestion) {
            alternativas.add(cb.like(cb.lower(root.<String>get("codigo")), patron, '\\'));
        }

        Subquery<Long> marca = query.subquery(Long.class);
        Root<Marca> m = marca.from(Marca.class);
        marca.select(m.<Long>get("id")).where(
                cb.equal(m.get("id"), root.get("marcaId")),
                cb.like(cb.lower(m.<String>get("nombre")), patron, '\\'));
        alternativas.add(cb.exists(marca));

        Subquery<Long> nota = query.subquery(Long.class);
        Root<Perfume> pn = nota.correlate(root);
        Join<Perfume, Nota> n = pn.join("notas");
        nota.select(n.<Long>get("id")).where(cb.like(cb.lower(n.<String>get("nombre")), patron, '\\'));
        alternativas.add(cb.exists(nota));

        Subquery<Long> descriptor = query.subquery(Long.class);
        Root<Perfume> pd = descriptor.correlate(root);
        Join<Perfume, Etiqueta> d = pd.join("etiquetas");
        descriptor.select(d.<Long>get("id")).where(
                cb.equal(d.get("tipo"), "DESCRIPTOR"),
                cb.like(cb.lower(d.<String>get("nombre")), patron, '\\'));
        alternativas.add(cb.exists(descriptor));

        return cb.or(alternativas.toArray(new Predicate[0]));
    }

    private static Predicate existeEtiqueta(Root<Perfume> root, CriteriaQuery<?> query, CriteriaBuilder cb,
                                            String tipo, List<String> nombresEnMinusculas) {
        Subquery<Long> sub = query.subquery(Long.class);
        Root<Perfume> pr = sub.correlate(root);
        Join<Perfume, Etiqueta> e = pr.join("etiquetas");
        sub.select(e.<Long>get("id")).where(
                cb.equal(e.get("tipo"), tipo),
                cb.lower(e.<String>get("nombre")).in(nombresEnMinusculas));
        return cb.exists(sub);
    }

    private static Predicate existeNota(Root<Perfume> root, CriteriaQuery<?> query, CriteriaBuilder cb,
                                        List<String> nombresEnMinusculas) {
        Subquery<Long> sub = query.subquery(Long.class);
        Root<Perfume> pr = sub.correlate(root);
        Join<Perfume, Nota> n = pr.join("notas");
        sub.select(n.<Long>get("id")).where(cb.lower(n.<String>get("nombre")).in(nombresEnMinusculas));
        return cb.exists(sub);
    }

    /** Precio efectivo: la oferta si existe (solo hay precio_oferta cuando descuento > 0), si no el precio de lista. */
    static Expression<BigDecimal> precioEfectivo(Root<Perfume> root, CriteriaBuilder cb) {
        return cb.coalesce(root.<BigDecimal>get("precioOferta"), root.<BigDecimal>get("precio"));
    }

    private static List<Order> ordenar(Root<Perfume> root, CriteriaBuilder cb, PerfumeFiltro f, boolean gestion) {
        String orden = tieneTexto(f.orden()) ? f.orden().trim().toLowerCase(Locale.ROOT) : null;
        if (orden == null && gestion && Boolean.TRUE.equals(f.soloCriticos())) {
            orden = ORDEN_STOCK_ASC; // pantalla "por reponer": los más urgentes primero
        }
        if (orden == null) {
            orden = ORDEN_VISTOS;
        }
        return switch (orden) {
            case ORDEN_PRECIO_ASC -> List.of(cb.asc(precioEfectivo(root, cb)), cb.asc(root.get("id")));
            case ORDEN_PRECIO_DESC -> List.of(cb.desc(precioEfectivo(root, cb)), cb.asc(root.get("id")));
            case ORDEN_NOVEDADES -> List.of(cb.desc(root.get("novedad")), cb.desc(root.get("id")));
            case ORDEN_NOMBRE -> List.of(cb.asc(cb.lower(root.<String>get("nombre"))), cb.asc(root.get("id")));
            case ORDEN_STOCK_ASC -> List.of(cb.asc(root.get("stock")), cb.asc(root.get("id")));
            default -> List.of(cb.desc(root.get("vistas")), cb.asc(root.get("id"))); // vistos
        };
    }

    private static List<String> minusculas(List<String> valores) {
        return valores.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(v -> v.trim().toLowerCase(Locale.ROOT))
                .toList();
    }

    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static boolean tieneTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
