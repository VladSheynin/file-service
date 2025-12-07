package ru.otp.fileservice.service;

import io.minio.*;
import io.minio.messages.Item;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.web.multipart.MultipartFile;
import ru.otp.fileservice.dto.StoredFileInfo;
import ru.otp.fileservice.exception.PdfNotFoundException;
import ru.otp.fileservice.exception.PdfProcessingException;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MinioFileStorageServiceTest {

    @Mock
    private MinioClient minioClient;

    @Mock
    private ObjectKeyStrategy keyStrategy;

    @Mock
    private MultipartFile multipartFile;

    private MinioFileStorageService service;

    private static final String BUCKET = "pdf-files";

    @BeforeEach
    void setUp() {
        service = new MinioFileStorageService(minioClient, BUCKET, keyStrategy);
    }

    @Test
    void saveOriginalFile_success_callsPutObjectAndReturnsId() throws Exception {
        String id = "file-123";
        String subfolder = "pdfs";
        String objectName = "pdfs/2025-12-07/file-123";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any()))
                .thenReturn(objectName);
        when(multipartFile.getInputStream())
                .thenReturn(new ByteArrayInputStream("pdf".getBytes()));
        when(multipartFile.getSize()).thenReturn(3L);

        String result = service.saveOriginalFile(multipartFile, subfolder, id);

        assertEquals(id, result);
        verify(minioClient, times(1)).putObject(any());
    }

    @Test
    void saveOriginalFile_minioError_throwsPdfProcessingException() throws Exception {
        String id = "file-123";
        String subfolder = "pdfs";
        String objectName = "pdfs/2025-12-07/file-123";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any()))
                .thenReturn(objectName);
        when(multipartFile.getInputStream())
                .thenReturn(new ByteArrayInputStream("pdf".getBytes()));
        when(multipartFile.getSize()).thenReturn(3L);
        doThrow(new RuntimeException("minio fail"))
                .when(minioClient).putObject(any());

        assertThrows(PdfProcessingException.class,
                () -> service.saveOriginalFile(multipartFile, subfolder, id));
    }

    @Test
    void getFileAsStream_newPathExists_returnsStream() throws Exception {
        String id = "file-1";
        String subfolder = "pdfs";
        String newPath = "pdfs/2025-12-07/file-1";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any()))
                .thenReturn(newPath);
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(null);

        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        var result = service.getFileAsStream(id, subfolder);

        assertNotNull(result);
        verify(minioClient, times(1)).statObject(any(StatObjectArgs.class));
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void getFileAsStream_notFound_triesOldPathAndThrowsPdfNotFound() throws Exception {
        String id = "missing";
        String subfolder = "pdfs";
        String newPath = "pdfs/2025-12-07/missing";
        String oldPath = "pdfs/missing";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any())).thenReturn(newPath);
        when(keyStrategy.buildLegacy(subfolder, id)).thenReturn(oldPath);

        // Создаём ВАЛИДНЫЙ MinioException без NPE
        io.minio.errors.MinioException minioEx = new io.minio.errors.InsufficientDataException(
                "NoSuchKey"
        );

        // statObject кидает MinioException -> заходим в catch (MinioException e)
        doThrow(minioEx).when(minioClient).statObject(any(StatObjectArgs.class));

        // getObject тоже кидает MinioException -> catch (MinioException ex) -> PdfNotFoundException
        doThrow(minioEx).when(minioClient).getObject(any(GetObjectArgs.class));

        assertThrows(PdfNotFoundException.class,
                () -> service.getFileAsStream(id, subfolder));
    }



    @Test
    void getFile_success_readsAllBytes() throws Exception {
        String id = "file-1";
        String subfolder = "pdfs";
        String newPath = "pdfs/2025-12-07/file-1";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any()))
                .thenReturn(newPath);
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(null);

        GetObjectResponse response = mock(GetObjectResponse.class);
        when(response.transferTo(any(OutputStream.class))).thenAnswer(invocation -> {
            OutputStream out = invocation.getArgument(0);
            out.write("abc".getBytes());
            return null;
        });
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        byte[] bytes = service.getFile(id, subfolder);

        assertArrayEquals("abc".getBytes(), bytes);
    }

    @Test
    void downloadFile_wrapsInputStreamResource() throws Exception {
        String id = "file-1";
        String subfolder = "pdfs";
        String newPath = "pdfs/2025-12-07/file-1";

        when(keyStrategy.buildDated(eq(subfolder), eq(id), any()))
                .thenReturn(newPath);
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(null);
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        InputStreamResource resource = service.downloadFile(id, subfolder);

        assertNotNull(resource);
    }

    @Test
    void findFilesByNamePart_filtersByFilename() throws Exception {
        String namePart = "report";

        Item item1 = mock(Item.class);
        when(item1.objectName()).thenReturn("pdfs/2025-12-05/report-1.pdf");
        when(item1.size()).thenReturn(10L);

        Item item2 = mock(Item.class);
        when(item2.objectName()).thenReturn("pdfs/2025-12-05/other.pdf");


        Iterable<Result<Item>> items = List.of(
                new Result<>(item1),
                new Result<>(item2)
        );

        when(minioClient.listObjects(any(ListObjectsArgs.class)))
                .thenReturn(items);

        List<StoredFileInfo> result = service.findFilesByNamePart(namePart);

        assertEquals(1, result.size());
        StoredFileInfo info = result.getFirst();
        assertEquals("report-1.pdf", info.id());
        assertEquals("pdfs/2025-12-05/report-1.pdf", info.objectName());
    }


    @Test
    void listAllFiles_buildsStoredFileInfoList() throws Exception {
        String subfolder = "pdfs";

        Item item = mock(Item.class);
        when(item.objectName()).thenReturn("pdfs/2025-12-05/file-1.pdf");
        when(item.size()).thenReturn(123L);

        Iterable<Result<Item>> items = List.of(new Result<>(item));

        when(minioClient.listObjects(any(ListObjectsArgs.class)))
                .thenReturn(items);

        List<StoredFileInfo> result = service.listAllFiles(subfolder);

        assertEquals(1, result.size());
        StoredFileInfo info = result.getFirst();
        assertEquals("file-1.pdf", info.id());
        assertEquals("pdfs/2025-12-05/file-1.pdf", info.objectName());
        assertEquals(123L, info.size());
        assertNull(info.uploadDate());
    }

    @Test
    void findFilesByDay_buildsStoredFileInfoList() throws Exception {
        String subfolder = "pdfs";
        String date = "2025-12-05";
        String prefix = subfolder + "/" + date + "/";

        Item item = mock(Item.class);
        when(item.objectName()).thenReturn(prefix + "file-1.pdf");
        when(item.size()).thenReturn(123L);

        Iterable<Result<Item>> items = List.of(new Result<>(item));

        when(minioClient.listObjects(any(ListObjectsArgs.class)))
                .thenReturn(items);

        List<StoredFileInfo> result = service.findFilesByDay(subfolder, date);

        assertEquals(1, result.size());
        StoredFileInfo info = result.getFirst();
        assertEquals("file-1.pdf", info.id());
        assertEquals(prefix + "file-1.pdf", info.objectName());
        assertEquals(123L, info.size());
        assertEquals(date, info.uploadDate());
    }
}
