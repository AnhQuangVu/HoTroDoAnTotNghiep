package vn.edu.hou.fit.doan.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Tài liệu API (Swagger UI) tại /swagger-ui.html. Đăng nhập ở /api/auth/login rồi bấm Authorize, dán token. */
@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("Hệ thống hỗ trợ thực hiện và bảo vệ ĐA/KLTN")
                        .description("Phản hồi chung: {ok, message, data}. Dùng token từ /api/auth/login (trường data.token) ở nút Authorize.")
                        .version("0.1.0"))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
