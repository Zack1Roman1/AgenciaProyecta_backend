package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.CategoriaRequest;
import cl.agenciaproyecta.api.entity.Categoria;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.CategoriaRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

    @Mock
    private CategoriaRepository categoriaRepository;
    @Mock
    private PerfumeRepository perfumeRepository;

    private CategoriaService service;

    @BeforeEach
    void setUp() {
        service = new CategoriaService(categoriaRepository, perfumeRepository);
    }

    @Test
    void crearUsaDescripcionYActivaPorDefecto() {
        when(categoriaRepository.existsByNombreIgnoreCase("Formales")).thenReturn(false);
        when(categoriaRepository.existsBySlug("formales")).thenReturn(false);
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(inv -> {
            Categoria c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        var res = service.crear(new CategoriaRequest("Formales", null, "Fragancias clásicas", null, null));

        assertEquals("Formales", res.nombre());
        assertEquals("formales", res.slug());
        assertEquals("Fragancias clásicas", res.descripcion());
        assertTrue(res.activa());
    }

    @Test
    void eliminarFallaCuandoTienePerfumes() {
        Categoria c = new Categoria();
        c.setId(1L);
        c.setNombre("Formales");
        when(categoriaRepository.findById(1L)).thenReturn(Optional.of(c));
        when(perfumeRepository.existsByCategoriaId(1L)).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.eliminar(1L));
        verify(categoriaRepository, never()).delete(any());
    }
}
