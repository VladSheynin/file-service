package ru.otp.fileservice.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.otp.fileservice.service.DatedPrefixKeyStrategy;
import ru.otp.fileservice.service.ObjectKeyStrategy;

@Slf4j
@Configuration
public class MinioConfig {

    @Bean
    public MinioClient minioClient(
            @Value("${minio.url:http://localhost:9000}") String url,
            @Value("${minio.access-key:minioadmin}") String accessKey,
            @Value("${minio.secret-key:minioadmin}") String secretKey,
            @Value("${minio.bucket:pdf-files}") String bucket
    ) {
        MinioClient client = MinioClient.builder()
                .endpoint(url)
                .credentials(accessKey, secretKey)
                .build();

        initBucket(client, bucket);
        return client;
    }

    @Bean
    public String minioBucket(@Value("${minio.bucket:pdf-files}") String bucket) {
        return bucket;
    }

    @Bean
    public ObjectKeyStrategy objectKeyStrategy() {
        return new DatedPrefixKeyStrategy();
    }

    private void initBucket(MinioClient client, String bucket) {
        try {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("Created bucket: {}", bucket);
            }
        } catch (Exception e) {
            throw new RuntimeException("MinIO bucket init failed", e);
        }
    }
}
