package com.magnoliabay.membermerge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** Swagger UI is at /swagger-ui.html. The page is open; calls still need an API key, entered under Authorize. */
@Configuration
public class OpenApiConfig {

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info().title("Member merge service").version("v1")
						.description("All data is synthetic. Click Authorize and enter your ACO's API key."))
				.components(new Components().addSecuritySchemes("apiKey",
						new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER)
								.name("X-API-Key")))
				.addSecurityItem(new SecurityRequirement().addList("apiKey"));
	}
}
