package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

/**
 * Guarda los archivos en un bucket compatible con S3 (Railway Bucket, MinIO, AWS).
 *
 * <p>Qué se guarda en {@code imagen.ruta} depende de si el bucket es público:
 * <ul>
 *   <li>Con {@code urlPublica} (bucket público o CDN): la URL https completa
 *       {@code {urlPublica}/{subcarpeta}/{uuid}.ext}. El navegador la pide directo al bucket.</li>
 *   <li>Sin {@code urlPublica} (bucket privado, el modo seguro por defecto de Railway): la misma ruta
 *       {@code /uploads/{subcarpeta}/{uuid}.ext} que usa el almacenamiento local, y la API la sirve
 *       leyendo el objeto del bucket (ver UploadsBucketController). El frontend no cambia.</li>
 * </ul>
 * No se usan URLs prefirmadas como valor persistido porque caducan y dejarían rutas rotas en la base.
 */
@Slf4j
public class AlmacenamientoS3 implements AlmacenamientoService {

    private static final String PREFIJO = "/uploads/";
    private static final String CACHE = "public, max-age=31536000, immutable";

    private final S3Client cliente;
    private final String bucket;
    /** Sin barra final; vacío si el bucket es privado. */
    private final String urlPublica;

    public AlmacenamientoS3(S3Client cliente, String bucket, String urlPublica) {
        this.cliente = cliente;
        this.bucket = bucket;
        this.urlPublica = quitarBarraFinal(urlPublica);
    }

    @Override
    public String guardar(MultipartFile archivo, String subcarpeta) {
        ValidadorImagen.exigirSubcarpeta(subcarpeta);
        ValidadorImagen.Validada valida = ValidadorImagen.validar(archivo);
        String clave = subcarpeta + "/" + UUID.randomUUID() + valida.extension();
        try {
            cliente.putObject(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(clave)
                            .contentType(valida.tipo())
                            .cacheControl(CACHE)
                            .build(),
                    RequestBody.fromBytes(archivo.getBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la imagen", e);
        }
        return urlPublica.isEmpty() ? PREFIJO + clave : urlPublica + "/" + clave;
    }

    @Override
    public boolean esPropia(String ruta) {
        return claveDe(ruta) != null;
    }

    @Override
    public void eliminar(String ruta) {
        String clave = claveDe(ruta);
        if (clave == null) {
            return; // ruta externa o desconocida: no es nuestra
        }
        cliente.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(clave).build());
    }

    /** Abre un objeto del bucket para servirlo (modo privado). */
    public ResponseInputStream<GetObjectResponse> abrir(String clave) {
        try {
            return cliente.getObject(GetObjectRequest.builder().bucket(bucket).key(clave).build());
        } catch (NoSuchKeyException e) {
            throw new RecursoNoEncontradoException("Archivo", clave);
        }
    }

    /** /uploads/<clave> o {urlPublica}/<clave> -> <clave>; cualquier otra cosa -> null. */
    String claveDe(String ruta) {
        if (ruta == null) {
            return null;
        }
        String clave = null;
        if (ruta.startsWith(PREFIJO)) {
            clave = ruta.substring(PREFIJO.length());
        } else if (!urlPublica.isEmpty() && ruta.startsWith(urlPublica + "/")) {
            clave = ruta.substring(urlPublica.length() + 1);
        }
        if (clave == null || clave.isBlank() || clave.contains("..") || clave.startsWith("/")) {
            return null;
        }
        return clave;
    }

    private static String quitarBarraFinal(String url) {
        if (url == null) {
            return "";
        }
        String limpia = url.trim();
        return limpia.endsWith("/") ? limpia.substring(0, limpia.length() - 1) : limpia;
    }
}
