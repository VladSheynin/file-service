package ru.otp.fileservice.service.storage;

import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.dto.UploadResponse;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;

/**
 * Реализация {@link FileStorageService}, основанная на MinIO.
 *
 * <p>Является фасадом над набором инфраструктурных сервисов:</p>
 * <ul>
 *   <li>{@link FileUploadService} — отвечает за загрузку объектов в MinIO;</li>
 *   <li>{@link FileRetrievalService} — отвечает за чтение объектов из MinIO;</li>
 *   <li>{@link FileSearchService} — отвечает за листинг и поиск объектов в бакете.</li>
 * </ul>
 *
 * <p>Данный класс не содержит бизнес‑логики и не формирует ключи самостоятельно,
 * а лишь адаптирует контракт {@link FileStorageService} к конкретным MinIO‑сервисам.</p>
 *
 * <p><b>Про subfolder:</b> параметр {@code subfolder} может быть как явно передан вызывающим кодом,
 * так и установлен по умолчанию в нижележащих сервисах/конфигурации (например, через properties.yml).
 * Данная реализация не навязывает конкретное значение и прозрачно прокидывает параметр дальше.</p>
 */
@Service
@RequiredArgsConstructor
public class MinioFileStorageService implements FileStorageService {

    /**
     * Сервис загрузки файлов в MinIO.
     */
    private final FileUploadService uploadService;

    /**
     * Сервис получения файлов из MinIO.
     */
    private final FileRetrievalService retrievalService;

    /**
     * Сервис поиска и листинга файлов в MinIO.
     */
    private final FileSearchService searchService;

    /**
     * Сохраняет файл в хранилище и возвращает DTO с информацией о размещённом объекте.
     *
     * <p>Является «новым» API поверх MinIO: генерирует безопасный идентификатор (safeId),
     * строит ключ в соответствии со стратегией и возвращает {@link UploadResponse}, содержащий:</p>
     * <ul>
     *   <li>safeId — логический идентификатор файла;</li>
     *   <li>исходное имя файла (если предоставлено клиентом);</li>
     *   <li>размер файла в байтах;</li>
     *   <li>дату загрузки в формате ISO (yyyy‑MM‑dd).</li>
     * </ul>
     *
     * <p>Параметр {@code subfolder} может быть как явно задан, так и вычислен/нормализован
     * на уровне {@link FileUploadService} или конфигурации (дефолтное значение из properties).</p>
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder логическая подпапка бакета (может быть пустой или дефолтной)
     * @return объект {@link UploadResponse} с метаинформацией о сохранённом файле
     */
    @Override
    public @NotNull UploadResponse storeFile(@NotNull MultipartFile file,
                                             @NotNull String subfolder) {
        return uploadService.storeFile(file, subfolder);
    }

    /**
     * Сохраняет файл в хранилище, используя заранее известный безопасный идентификатор.
     *
     * <p>Предназначен для сценариев, где {@code safeId} сформирован на более высоком уровне
     * (например, как часть бизнес‑идентификатора) и должен быть использован в качестве
     * последнего сегмента ключа в MinIO.</p>
     *
     * <p>{@code subfolder} может быть как явно задан, так и иметь дефолтное значение
     * в конфигурации/параметрах сервисов нижнего уровня.</p>
     *
     * @param file      файл из HTTP‑запроса
     * @param subfolder логическая подпапка бакета
     * @param safeId    безопасный идентификатор файла (используется в objectName)
     * @return тот же {@code safeId}, который был передан на вход
     */
    @Override
    public @NotNull String saveOriginalFile(@NotNull MultipartFile file,
                                            @NotNull String subfolder,
                                            @NotNull String safeId) {
        return uploadService.saveOriginalFile(file, subfolder, safeId);
    }

    /**
     * Возвращает поток для чтения файла по логическому идентификатору и подпапке.
     *
     * <p>Реализация может поддерживать fallback между разными схемами ключей
     * (например, датированная и legacy) на уровне {@link FileRetrievalService}.</p>
     *
     * <p>Параметр {@code subfolder} может быть опциональным с точки зрения вызывающего кода:
     * дефолтное значение, если требуется, применяется в нижнем слое.</p>
     *
     * @param fileId    логический идентификатор файла (safeId/UUID)
     * @param subfolder логическая подпапка в бакете
     * @return {@link InputStream} для чтения содержимого файла (обязан быть закрыт клиентом)
     */
    @Override
    public @NotNull InputStream getFileAsStream(@NotNull String fileId,
                                                @NotNull String subfolder) {
        return retrievalService.getFileAsStream(fileId, subfolder);
    }

    /**
     * Сохраняет файл по байтовому массиву, используя заданный {@code safeId} и подпапку.
     *
     * <p>Обычно применяется для внутренних сценариев (обработанные PDF, результаты сервисов и т.п.),
     * когда нет {@link MultipartFile}, а есть только содержимое и идентификатор.</p>
     *
     * @param fileBytes байты файла
     * @param subfolder логическая подпапка (может быть дефолтной)
     * @param safeId    безопасный идентификатор файла
     */
    @Override
    public void saveFileFromBytes(byte @NotNull [] fileBytes,
                                  @NotNull String subfolder,
                                  @NotNull String safeId) {
        uploadService.saveFileFromBytes(fileBytes, subfolder, safeId);
    }

    /**
     * Возвращает список файлов в указанной логической подпапке.
     *
     * <p>Каждый элемент содержит полное имя объекта ({@code objectName}), которое
     * может использоваться для последующих операций (скачивание, анализ, удаление и т.п.).</p>
     *
     * <p>Если {@code subfolder} не определён на уровне вызывающего кода, нижележащие сервисы
     * могут подставить дефолтное значение из конфигурации (например, properties.yml).</p>
     *
     * @param subfolder логическая подпапка (префикс) внутри бакета
     * @return список DTO {@link StoredFileInfo} с метаданными файлов
     */
    @Override
    public @NotNull List<StoredFileInfo> listFiles(@NotNull String subfolder) {
        return searchService.listAllFiles(subfolder);
    }

    /**
     * Возвращает список файлов, относящихся к указанной дате, в рамках подпапки.
     *
     * <p>Конкретная реализация (на уровне {@link FileSearchService}) ожидает,
     * что дата интегрирована в ключ по соглашению ({@code subfolder/yyyy-MM-dd/...}).</p>
     *
     * <p>Параметр {@code subfolder} может быть как явным, так и дефолтным,
     * в зависимости от конфигурации и соглашений в приложении.</p>
     *
     * @param uploadDate дата загрузки (или бизнес‑дата, используемая в ключе)
     * @param subfolder  логическая подпапка (префикс) внутри бакета
     * @return список файлов, загруженных в указанную дату
     */
    @Override
    public @NotNull List<StoredFileInfo> listFilesByDate(@NotNull LocalDate uploadDate,
                                                         @NotNull String subfolder) {
        return searchService.findFilesByDay(subfolder, uploadDate);
    }

    /**
     * Ищет файлы по части человекочитаемого имени.
     *
     * <p>Семантика параметра {@code subfolder} зависит от реализации {@link FileSearchService}:</p>
     * <ul>
     *   <li>может использоваться как корневой префикс для ограничения области поиска;</li>
     *   <li>может быть проигнорирован, если поиск реализован по всему бакету.</li>
     * </ul>
     *
     * <p>В текущей реализации делегирование идёт в {@link FileSearchService#findFilesByNamePart(String)},
     * который осуществляет поиск по всему бакету, а {@code subfolder} не используется напрямую.
     * Это поведение важно учитывать при проектировании API.</p>
     *
     * @param namePart  фрагмент имени файла (без учёта регистра)
     * @param subfolder логическая подпапка или предполагаемый корень поиска (может быть дефолтным)
     * @return список файлов, удовлетворяющих условию поиска
     */
    @Override
    public @NotNull List<StoredFileInfo> searchByName(@NotNull String namePart,
                                                      @NotNull String subfolder) {
        return searchService.findFilesByNamePart(namePart);
    }

    /**
     * Скачивает файл по полному {@code objectName} (путь + имя).
     *
     * <p>Этот метод предназначен для сценариев, когда вызывающий код уже обладает
     * полным ключом объекта в бакете и не нуждается в дополнительных преобразованиях.</p>
     *
     * @param objectName полный путь объекта внутри бакета (например, {@code subfolder/yyyy-MM-dd/safeId.ext})
     * @return {@link InputStreamResource}, пригодный для использования в HTTP‑ответе
     */
    @Override
    public @NotNull InputStreamResource downloadFile(@NotNull String objectName) {
        return retrievalService.downloadFileByFullPath(objectName);
    }

    /**
     * Вспомогательный метод: получить поток по полному {@code objectName} без обёртки в Resource.
     *
     * <p>Не является частью контракта {@link FileStorageService} и предназначен для
     * внутреннего использования сервисами, которым нужен «сыой» {@link InputStream},
     * а не HTTP‑специфичный ресурс.</p>
     *
     * @param fullObjectPath полный ключ объекта внутри бакета
     * @return поток для чтения содержимого файла
     */
    public @NotNull InputStream getFileAsStreamByFullPath(@NotNull String fullObjectPath) {
        return retrievalService.getFileAsStreamByFullPath(fullObjectPath);
    }
}
