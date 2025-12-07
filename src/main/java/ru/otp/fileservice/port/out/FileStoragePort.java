package ru.otp.fileservice.port.out;

import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Порт (outbound) для работы с физическим хранилищем файлов (MinIO, S3 и т.п.).
 * Определяет контракт, который реализуют адаптеры конкретного хранилища.
 *
 * Применяется доменными сервисами для сохранения, чтения и поиска файлов
 * без привязки к конкретной технологии хранения.
 */
public interface FileStoragePort {

    /**
     * Сохраняет исходный файл в хранилище.
     *
     * @param file      загружаемый файл
     * @param subfolder логический "подкаталог" (префикс в бакете)
     * @param id        идентификатор файла, сформированный доменным сервисом
     * @return тот же id (для удобства чейнинга/логирования)
     */
    String saveOriginalFile(MultipartFile file, String subfolder, String id);

    /**
     * Загружает файл по идентификатору как поток.
     *
     * @param id        идентификатор файла
     * @param subfolder подкаталог/префикс
     * @return ресурс потока для чтения содержимого файла
     */
    InputStreamResource downloadFile(String id, String subfolder);

    /**
     * Возвращает список всех файлов в указанном подкаталоге.
     *
     * @param subfolder подкаталог/префикс
     * @return список детальной информации о файлах
     */
    List<StoredFileInfo> listAllFiles(String subfolder);

    /**
     * Ищет файлы по части исходного имени.
     *
     * @param namePart фрагмент имени файла (без учёта регистра)
     * @return список детальной информации о найденных файлах
     */
    List<StoredFileInfo> findFilesByNamePart(String namePart);

    /**
     * Ищет файлы за указанную дату (по префиксу yyyy-MM-dd).
     *
     * @param subfolder подкаталог/префикс
     * @param date      дата в доменной модели
     * @return список детальной информации о найденных файлах
     */
    List<StoredFileInfo> findFilesByDay(String subfolder, LocalDate date);

    /**
     * Ищет идентификатор файла по части оригинального имени.
     *
     * @param filenamePart фрагмент исходного имени файла
     * @return найденный идентификатор или пусто, если ничего не найдено
     */
    Optional<String> findIdByOriginalFilename(String filenamePart);
}
