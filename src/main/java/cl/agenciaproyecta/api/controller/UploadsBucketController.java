package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.service.AlmacenamientoS3;
import cl.agenciaproyecta.api.service.AlmacenamientoService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Sirve /uploads/** cuando el almacenamiento es un bucket PRIVADO: lee el objeto del bucket y lo
 * entrega con las mismas URLs que el modo local. Solo existe con uploads.proveedor=s3: con almacenamiento
 * local, /uploads/** lo sirve el manejador de recursos estáticos de WebConfig.
 */
@RestController
@ConditionalOnProperty(name = "uploads.proveedor", havingValue = "s3")
@RequiredArgsConstructor
@Hidden
public class UploadsBucketController {

    private static final Set<String> SUBCARPETAS = Set.of("blog", "general", "perfume");
    private static final Pattern ARCHIVO = Pattern.compile("[A-Za-z0-9-]+\\.(jpg|png|webp)");

    private final AlmacenamientoService almacenamiento;

    @GetMapping("/uploads/{subcarpeta}/{archivo}")
    @SecurityRequirements
    public ResponseEntity<InputStreamResource> servir(@PathVariable String subcarpeta, @PathVariable String archivo) {
        if (!(almacenamiento instanceof AlmacenamientoS3 bucket)
                || !SUBCARPETAS.contains(subcarpeta)
                || !ARCHIVO.matcher(archivo).matches()) {
            throw new RecursoNoEncontradoException("Archivo", subcarpeta + "/" + archivo);
        }
        ResponseInputStream<GetObjectResponse> objeto = bucket.abrir(subcarpeta + "/" + archivo);
        GetObjectResponse meta = objeto.response();
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .contentType(MediaType.parseMediaType(
                        meta.contentType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : meta.contentType()));
        if (meta.contentLength() != null) {
            respuesta.header(HttpHeaders.CONTENT_LENGTH, String.valueOf(meta.contentLength()));
        }
        return respuesta.body(new InputStreamResource(objeto));
    }
}
