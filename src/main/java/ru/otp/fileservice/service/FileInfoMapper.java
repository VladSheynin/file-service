package ru.otp.fileservice.service;

import org.springframework.stereotype.Component;
import ru.otp.fileservice.dto.FileInfo;
import ru.otp.fileservice.dto.StoredFileInfo;

@Component
public class FileInfoMapper {

    public FileInfo toFileInfo(StoredFileInfo info) {
        return new FileInfo(
                info.id(),
                info.objectName(),
                info.size(),
                info.uploadDate()
        );
    }
}