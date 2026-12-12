package cl.agenciaproyecta.api.config;

import cl.agenciaproyecta.api.service.AlmacenamientoLocal;
import cl.agenciaproyecta.api.service.AlmacenamientoS3;
import cl.agenciaproyecta.api.service.AlmacenamientoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;

/** Elige el almacenamiento según uploads.proveedor y valida su configuración al arrancar. */
@Configuration
@EnableConfigurationProperties(AlmacenamientoProperties.class)
@Slf4j
public class AlmacenamientoConfig {

    @Bean
    public AlmacenamientoService almacenamientoService(AlmacenamientoProperties props,
                                                       @Value("${app.uploads.directorio}") String directorio) {
        props.validar();
        if (!props.esS3()) {
            log.info("Imágenes en carpeta local: {}", directorio);
            return new AlmacenamientoLocal(directorio);
        }
        AlmacenamientoProperties.S3Config s3 = props.getS3();
        S3Client cliente = S3Client.builder()
                .endpointOverride(URI.create(s3.getEndpoint().trim()))
                .region(Region.of(s3.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(s3.getAccessKey(), s3.getSecretKey())))
                .forcePathStyle(s3.isPathStyle())
                // Los proveedores compatibles con S3 no siempre aceptan los checksums por defecto del SDK.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        log.info("Imágenes en bucket S3 '{}' ({})", s3.getBucket(),
                s3.getUrlPublica().isBlank() ? "privado, servido por la API" : "público");
        return new AlmacenamientoS3(cliente, s3.getBucket(), s3.getUrlPublica());
    }
}
