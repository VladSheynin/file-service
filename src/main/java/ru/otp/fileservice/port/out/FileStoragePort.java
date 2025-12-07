package ru.otp.fileservice.port.out;

import org.springframework.core.io.InputStreamResource;
import ru.otp.fileservice.dto.StoredFileInfo;

import java.util.List;

public interface FileStoragePort {
    String saveOriginalFile(org.springframework.web.multipart.MultipartFile file,
                            String subfolder, String id);

    InputStreamResource downloadFile(String id, String subfolder);

    List<StoredFileInfo> listAllFiles(String subfolder);

    List<String> findFilesByNamePart(String namePart);

    List<StoredFileInfo> findFilesByDay(String subfolder, String date);
}