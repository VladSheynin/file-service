package ru.otp.fileservice.service.storage;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.exception.FileNotFoundException;
import ru.otp.fileservice.service.storage.strategy.ObjectKeyStrategy;

import java.io.InputStream;
import java.time.LocalDate;

/**
 * Сервис для получения файлов из MinIO.
 *
 * <p>Реализует два сценария доступа к объектам:</p>
 * <ul>
 *   <li>по логическому идентификатору файла ({@code fileId}) и подпапке ({@code subfolder})
 *       с попыткой найти файл по новой датированной схеме ключей и, при неудаче, по legacy-схеме;</li>
 *   <li>по полному {@code objectName} (без какой-либо fallback-логики).</li>
 * </ul>
 *
 * <p>Сервис инкапсулирует работу с MinIO и преобразует ошибки чтения
 * в доменное исключение {@link FileNotFoundException} для случаев, когда файл не найден
 * ни по новому, ни по старому пути.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileRetrievalService {

    /**
     * Клиент MinIO для выполнения операций чтения объектов.
     */
    private final MinioClient minioClient;

    /**
     * Имя бакета, в котором хранятся объекты.
     */
    private final String bucket;

    /**
     * Стратегия формирования ключей (датированные и legacy-пути).
     */
    private final ObjectKeyStrategy keyStrategy;

    /**
     * Получить файл как поток по логическому идентификатору и подпапке.
     *
     * <p>Алгоритм:</p>
     * <ol>
     *   <li>Строится новый ключ с датным префиксом через
     *       {@link ObjectKeyStrategy#buildDated(String, String, LocalDate)} с датой {@link LocalDate#now()}.</li>
     *   <li>Выполняется {@code statObject} для проверки существования объекта по новому пути.</li>
     *   <li>Если объект найден — возвращается {@code InputStream} по новому пути.</li>
     *   <li>Если чтение/проверка по новому пути завершилась ошибкой — строится legacy-ключ
     *       через {@link ObjectKeyStrategy#buildLegacy(String, String)} и выполняется попытка чтения по нему.</li>
     *   <li>Если объект не найден ни по новому, ни по старому пути — выбрасывается {@link FileNotFoundException}.</li>
     * </ol>
     *
     * @param fileId    логический идентификатор файла (например, UUID или внутренний ID)
     * @param subfolder логическая подпапка (префикс) внутри бакета
     * @return поток для чтения содержимого файла
     * @throws FileNotFoundException если файл отсутствует по обоим путям
     */
    @NonNull
    public InputStream getFileAsStream(@NonNull String fileId,
                                       @NonNull String subfolder) {
        // Новый (датированный) путь: subfolder/yyyy-MM-dd/fileId
        String newPath = keyStrategy.buildDated(subfolder, fileId, LocalDate.now());
        try {
            // Явная проверка существования по новому пути для логирования и диагностики миграции
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucket)
                            .object(newPath)
                            .build()
            );
            log.debug("File found at new path: {}", newPath);
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(newPath)
                            .build()
            );
        } catch (Exception e) {
            // Любая ошибка при работе с новым путём ведёт к попытке legacy-пути
            String oldPath = keyStrategy.buildLegacy(subfolder, fileId);
            log.debug("New path not found or inaccessible, trying old path: {}", oldPath);
            try {
                return minioClient.getObject(
                        GetObjectArgs.builder()
                                .bucket(bucket)
                                .object(oldPath)
                                .build()
                );
            } catch (Exception ex) {
                log.error("File not found: newPath={}, oldPath={}", newPath, oldPath, ex);
                throw new FileNotFoundException(fileId);
            }
        }
    }

    /**
     * Получить файл как поток по полному {@code objectName} (без fallback).
     *
     * <p>В отличие от {@link #getFileAsStream(String, String)} никакой логики датированных/legacy-путей
     * не применяется: вызывающий код обязан предоставить корректный полный путь.</p>
     *
     * @param fullObjectPath полный ключ объекта в бакете (например, {@code subfolder/2025-12-11/id})
     * @return поток для чтения содержимого файла
     * @throws FileNotFoundException если объект не найден или недоступен
     */
    @NonNull
    public InputStream getFileAsStreamByFullPath(@NonNull String fullObjectPath) {
        log.debug("Getting file by full path: {}", fullObjectPath);
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(fullObjectPath)
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to read full path '{}'", fullObjectPath, e);
            throw new FileNotFoundException(fullObjectPath);
        }
    }

    /**
     * Скачать файл как {@link InputStreamResource} по полному {@code objectName}.
     *
     * <p>Удобен для Web-слоя, где требуется {@code Resource}-объект для формирования HTTP-ответа.</p>
     *
     * @param fullObjectPath полный ключ объекта в бакете
     * @return {@link InputStreamResource} для передачи в контроллер
     * @throws FileNotFoundException если объект не найден или недоступен
     */
    @NonNull
    public InputStreamResource downloadFileByFullPath(@NonNull String fullObjectPath) {
        return new InputStreamResource(getFileAsStreamByFullPath(fullObjectPath));
    }
}
