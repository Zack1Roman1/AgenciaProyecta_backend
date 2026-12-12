package cl.agenciaproyecta.api.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

/** Guarda los archivos en una carpeta del servidor (UPLOADS_DIR) y los sirve /uploads/**. */
public class AlmacenamientoLocal implements AlmacenamientoService {

    private static final String PREFIJO = "/uploads/";

    private final Path raiz;

    public AlmacenamientoLocal(String directorio) {
        this.raiz = Paths.get(directorio).toAbsolutePath().normalize();
    }

    @Override
    public String guardar(MultipartFile archivo, String subcarpeta) {
        ValidadorImagen.exigirSubcarpeta(subcarpeta);
        ValidadorImagen.Validada valida = ValidadorImagen.validar(archivo);
        try (InputStream in = archivo.getInputStream()) {
            Path carpeta = raiz.resolve(subcarpeta);
            Files.createDirectories(carpeta);
            String nombre = UUID.randomUUID() + valida.extension();
            Files.copy(in, carpeta.resolve(nombre));
            return PREFIJO + subcarpeta + "/" + nombre;
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la imagen", e);
        }
    }

    @Override
    public boolean esPropia(String ruta) {
        return ruta != null && ruta.startsWith(PREFIJO);
    }

    @Override
    public void eliminar(String ruta) {
        if (!esPropia(ruta)) {
            return;
        }
        Path archivo = raiz.resolve(ruta.substring(PREFIJO.length())).normalize();
        if (!archivo.startsWith(raiz)) {
            return; // evita salirse de la carpeta de uploads
        }
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo eliminar la imagen", e);
        }
    }
}
