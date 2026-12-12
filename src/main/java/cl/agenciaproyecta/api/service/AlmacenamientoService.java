package cl.agenciaproyecta.api.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Dónde viven los archivos subidos. Hay dos implementaciones, elegidas con
 * {@code uploads.proveedor}: {@link AlmacenamientoLocal} (carpeta) y {@link AlmacenamientoS3}
 * (bucket compatible con S3, p. ej. Railway Bucket).
 */
public interface AlmacenamientoService {

    /**
     * Valida y guarda la imagen. Devuelve lo que se persiste en {@code imagen.ruta}:
     * {@code /uploads/<subcarpeta>/<uuid>.<ext>} o, con un bucket público, su URL https completa.
     */
    String guardar(MultipartFile archivo, String subcarpeta);

    /**
     * Borra el archivo si la ruta es propia. Una ruta externa (https de otro sitio) se ignora:
     * nunca se intenta borrar lo que no es nuestro.
     */
    void eliminar(String ruta);

    /** true si la ruta apunta a un archivo que guarda este almacenamiento. */
    boolean esPropia(String ruta);
}
