package ru.otp.fileservice.service.storage;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.FileStorageException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Сервис поиска и листинга файлов в MinIO бакете.
 *
 * <p><b>Формат ключей (objectName)</b></p>
 * <p>Ожидается, что объекты хранятся по схеме:</p>
 * <ul>
 *   <li>{@code subfolder/filename} — legacy-формат без дат;</li>
 *   <li>{@code subfolder/yyyy-MM-dd/filename} — новый датированный формат,
 *   где {@code yyyy-MM-dd} — дата загрузки или бизнес-дата в формате ISO.</li>
 * </ul>
 *
 * <p>Методы, использующие дату, корректно работают только для объектов,
 * чьи ключи соответствуют датированному формату.</p>
 *
 * <p><b>Поиск по части имени</b></p>
 * <p>Метод {@link #findFilesByNamePart(String)} просматривает весь бакет
 * (recursive listing) и фильтрует объекты по части имени файла в памяти.
 * Это решение не масштабируется для очень больших бакетов и
 * при росте данных рекомендуется использовать внешний индекс
 * (БД/поисковый движок) для построения поисковых запросов.</p>
 *
 * <p>Кроме того, {@code findFilesByNamePart} ограничивает результат первыми 100 совпадениями,
 * чтобы защититься от чрезмерного объёма ответа.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileSearchService {

    private final MinioClient minioClient;
    private final String bucket;

    /**
     * Список всех файлов в подпапке (префикс {@code subfolder/}).
     *
     * <p>Префикс формируется как {@code subfolder + "/"} (если завершающий слэш отсутствует),
     * после чего выполняется рекурсивный листинг объектов с этим префиксом.</p>
     *
     * @param subfolder логическая подпапка (префикс) внутри бакета
     * @return список файлов с информацией о размере и дате (если она зашита в ключе)
     * @throws FileStorageException при ошибках MinIO/listObjects
     */
    @NonNull
    public List<StoredFileInfo> listAllFiles(@NonNull String subfolder) {
        String prefix = subfolder.endsWith("/") ? subfolder : subfolder + "/";
        return listByPrefix(prefix);
    }

    /**
     * Файлы за конкретный день: {@code subfolder/yyyy-MM-dd/}.
     *
     * <p>Использует датированный формат ключей: {@code subfolder/yyyy-MM-dd/filename}.
     * Дата форматируется в ISO-формате {@link DateTimeFormatter#ISO_DATE} ({@code yyyy-MM-dd}).</p>
     *
     * @param subfolder логическая подпапка внутри бакета
     * @param date      дата, по которой отфильтровываются файлы (часть префикса)
     * @return список файлов для указанной даты
     * @throws FileStorageException при ошибках MinIO/listObjects
     */
    @NonNull
    public List<StoredFileInfo> findFilesByDay(@NonNull String subfolder,
                                               @NonNull LocalDate date) {
        String dateStr = date.format(DateTimeFormatter.ISO_DATE);
        String prefix = (subfolder.endsWith("/") ? subfolder : subfolder + "/") + dateStr + "/";
        return listByPrefix(prefix);
    }

    /**
     * Поиск по части имени файла (хвост {@code objectName}) внутри всего бакета.
     *
     * <p>Реализован через полный рекурсивный обход бакета с последующей фильтрацией
     * имени файла в памяти, поэтому плохо масштабируется для очень больших объёмов данных.</p>
     *
     * <p>Метод возвращает не более 100 найденных элементов (soft limit),
     * чтобы ограничить размер результата и время обработки.</p>
     *
     * @param namePart фрагмент имени файла (без учёта регистра)
     * @return список файлов, у которых имя содержит указанный фрагмент (максимум 100 элементов)
     * @throws FileStorageException при ошибках MinIO/listObjects
     */
    @NonNull
    public List<StoredFileInfo> findFilesByNamePart(@NonNull String namePart) {
        String lowered = namePart.toLowerCase();
        List<StoredFileInfo> result = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .recursive(true)
                            .build()
            );
            for (Result<Item> res : items) {
                Item item = res.get();
                String objectName = item.objectName();
                String filename = extractFilename(objectName);
                if (filename.toLowerCase().contains(lowered)) {
                    result.add(new StoredFileInfo(
                            filename,
                            objectName,
                            item.size(),
                            extractUploadDate(objectName)
                    ));
                    // Ограничение на размер результата: не более 100 элементов
                    if (result.size() >= 100) {
                        break;
                    }
                }
            }
            return result;
        } catch (Exception e) {
            log.error("Error while searching files by namePart={}", namePart, e);
            throw new FileStorageException("Failed to search files", e);
        }
    }

    /**
     * Внутренний метод листинга по префиксу {@code prefix}.
     *
     * <p>Использует рекурсивный листинг объектов MinIO по заданному префиксу и
     * строит {@link StoredFileInfo}, извлекая имя файла и дату (если она встроена в ключ).</p>
     *
     * @param prefix префикс (например, {@code subfolder/} или {@code subfolder/yyyy-MM-dd/})
     * @return список файлов под указанным префиксом
     * @throws FileStorageException при ошибках MinIO/listObjects
     */
    @NonNull
    private List<StoredFileInfo> listByPrefix(@NonNull String prefix) {
        List<StoredFileInfo> result = new ArrayList<>();
        try {
            Iterable<Result<Item>> items = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucket)
                            .prefix(prefix)
                            .recursive(true)
                            .build()
            );
            for (Result<Item> res : items) {
                Item item = res.get();
                String objectName = item.objectName();
                result.add(new StoredFileInfo(
                        extractFilename(objectName),
                        objectName,
                        item.size(),
                        extractUploadDate(objectName)
                ));
            }
            return result;
        } catch (Exception e) {
            log.error("Error while listing files for prefix={}", prefix, e);
            throw new FileStorageException("Failed to list files", e);
        }
    }

    /**
     * Извлекает имя файла из {@code objectName}.
     *
     * <p>Имя файла определяется как часть после последнего символа {@code '/'}.
     * Если слеша нет, возвращается весь {@code objectName}.</p>
     */
    @NonNull
    private String extractFilename(@NonNull String objectName) {
        int idx = objectName.lastIndexOf('/');
        return idx >= 0 ? objectName.substring(idx + 1) : objectName;
    }

    /**
     * Извлекает строковое представление даты загрузки из {@code objectName}.
     *
     * <p>Ожидаемый формат ключа: {@code subfolder/yyyy-MM-dd/filename}.</p>
     * <p>В этом случае метод возвращает элемент {@code parts[1]} (то есть {@code yyyy-MM-dd}).</p>
     *
     * <p>Если ключ не соответствует ожидаемой структуре (меньше трёх сегментов),
     * возвращается пустая строка. Валидация формата даты не выполняется и
     * ответственность за корректность структуры ключей лежит на стратегии их формирования.</p>
     *
     * @param objectName полный ключ объекта
     * @return дата в виде строки {@code yyyy-MM-dd} или пустая строка, если определить дату невозможно
     */
    @NonNull
    private String extractUploadDate(@NonNull String objectName) {
        // Ожидаем формат subfolder/yyyy-MM-dd/...
        String[] parts = objectName.split("/");
        if (parts.length >= 3) {
            return parts[1];
        }
        return "";
    }
}
