import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Конфигурация OpenAPI (Swagger) для сервиса файлов/PDF.
 * Описывает базовую метаинформацию, отображаемую в Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Основное описание OpenAPI-документа для PDF File Service.
     *
     * @return настроенный {@link OpenAPI} с заголовком, версией и описанием
     */
    @Bean
    public OpenAPI pdfServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("File&PDF Service API")
                        .version("v1")
                        .description("REST API для работы с файлами в MinIO и обработкой PDF-документов"));
    }
}
