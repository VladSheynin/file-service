package ru.otp.fileservice.port.out;

import org.springframework.core.io.InputStreamResource;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FileStoragePort {
    String saveOriginalFile(org.springframework.web.multipart.MultipartFile file,
                            String subfolder, String id);

    InputStreamResource downloadFile(String id, String subfolder);

    List<StoredFileInfo> listAllFiles(String subfolder);

    List<StoredFileInfo> findFilesByNamePart(String namePart);

    List<StoredFileInfo> findFilesByDay(String subfolder, LocalDate date);

    Optional<String> findIdByOriginalFilename(String filenamePart);
}