package pucrs.ages.turismorural.storage;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import java.io.InputStream;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import pucrs.ages.turismorural.config.MinioProperties;

@Service
public class StorageService {

    private final MinioClient minioClient;
    private final MinioProperties properties;
    private volatile boolean bucketReady = false;

    public StorageService(MinioClient minioClient, MinioProperties properties) {
        this.minioClient = minioClient;
        this.properties = properties;
    }

    /**
     * Envia o arquivo para o MinIO e retorna a URL pública.
     */
    public String upload(MultipartFile file) throws Exception {
        ensureBucket();

        String key = "uploads/" + Instant.now().toEpochMilli() + "-" + sanitize(file);

        try (InputStream in = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(properties.getBucket())
                            .object(key)
                            .stream(in, file.getSize(), -1)
                            .contentType(resolveContentType(file))
                            .build());
        }

        return properties.getPublicUrl() + "/" + properties.getBucket() + "/" + key;
    }

    private String sanitize(MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            return UUID.randomUUID().toString();
        }
        return original.trim()
                .replaceAll("\\s+", "_")
                .replaceAll("[^a-zA-Z0-9_\\-.]", "");
    }

    private String resolveContentType(MultipartFile file) {
        String contentType = file.getContentType();
        return contentType == null || contentType.isBlank()
                ? "application/octet-stream"
                : contentType;
    }

    /**
     * Cria o bucket (uma única vez) e libera leitura pública dos objetos.
     * Feito de forma preguiçosa para não exigir MinIO ativo no startup/testes.
     */
    private void ensureBucket() throws Exception {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }

            String bucket = properties.getBucket();
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }

            minioClient.setBucketPolicy(
                    SetBucketPolicyArgs.builder()
                            .bucket(bucket)
                            .config(publicReadPolicy(bucket))
                            .build());

            bucketReady = true;
        }
    }

    private String publicReadPolicy(String bucket) {
        return "{"
                + "\"Version\":\"2012-10-17\","
                + "\"Statement\":[{"
                + "\"Effect\":\"Allow\","
                + "\"Principal\":\"*\","
                + "\"Action\":[\"s3:GetObject\"],"
                + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]"
                + "}]}";
    }
}
