package ru.otp.fileservice.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.otp.fileservice.exception.FileStorageException;
import ru.otp.fileservice.service.storage.strategy.DatedPrefixKeyStrategy;
import ru.otp.fileservice.service.storage.strategy.ObjectKeyStrategy;

/**
 * Конфигурация интеграции с MinIO.
 *
 * <p>Отвечает за:</p>
 * <ul>
 *   <li>создание и конфигурирование {@link MinioClient};</li>
 *   <li>обеспечение наличия целевого бакета при старте приложения;</li>
 *   <li>регистрацию стратегии формирования ключей объектов в хранилище.</li>
 * </ul>
 *
 * <p>Конкретные параметры подключения (endpoint, access/secret key, имя бакета)
 * задаются через конфигурацию приложения.</p>
 */
@Slf4j
@Configuration
public class MinioConfig {

    /**
     * Создаёт и настраивает клиент MinIO.
     *
     * <p>После инициализации клиента выполняется проверка существования целевого бакета.
     * При его отсутствии производится попытка создания.</p>
     *
     * @param url       endpoint MinIO (например, {@code http://localhost:9000})
     * @param accessKey access key для подключения
     * @param secretKey secret key для подключения
     * @param bucket    имя бакета, используемого приложением
     * @return сконфигурированный {@link MinioClient}
     *
     * @throws FileStorageException если инициализация бакета завершилась неуспешно
     */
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

        initBucket(client, url, bucket);
        return client;
    }

    /**
     * Имя бакета, используемого файловым хранилищем.
     *
     * <p>Выносится в отдельный бин для удобной инъекции в сервисы,
     * не зависящие напрямую от {@link MinioClient}.</p>
     *
     * @param bucket имя бакета из конфигурации
     * @return имя бакета
     */
    @Bean
    public String minioBucket(@Value("${minio.bucket:pdf-files}") String bucket) {
        return bucket;
    }

    /**
     * Стратегия формирования ключей объектов с датированным префиксом.
     *
     * @return реализация {@link ObjectKeyStrategy}, использующая формат {@code subfolder/yyyy-MM-dd/id}
     */
    @Bean
    public ObjectKeyStrategy objectKeyStrategy() {
        return new DatedPrefixKeyStrategy();
    }

    /**
     * Проверяет наличие бакета и при необходимости создаёт его.
     *
     * <p>В случае ошибок инициализации записывает подробную информацию в лог и
     * генерирует {@link FileStorageException}, блокируя старт приложения,
     * поскольку файловое хранилище является критической зависимостью.</p>
     *
     * @param client клиент MinIO
     * @param url    endpoint MinIO (для логирования)
     * @param bucket имя целевого бакета
     *
     * @throws FileStorageException если проверка/создание бакета завершились с ошибкой
     */
    private void initBucket(MinioClient client, String url, String bucket) {
        try {
            boolean exists = client.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build()
            );

            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("MinIO bucket created: bucket='{}', url='{}'", bucket, url);
            } else {
                log.info("MinIO bucket exists: bucket='{}', url='{}'", bucket, url);
            }
        } catch (Exception e) {
            log.error("Failed to initialize MinIO bucket: bucket='{}', url='{}'", bucket, url, e);
            throw new FileStorageException(
                    "MinIO bucket initialization failed for bucket '" + bucket + "' at '" + url + "'", e
            );
        }
    }
}
