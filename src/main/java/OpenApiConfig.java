import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.OpenAPI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pdfServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PDF File Service API")
                        .version("v1")
                        .description("REST API для работы с PDF-файлами"));
    }
}