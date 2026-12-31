package com.kshitij.aicodereview.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI codeReviewOpenAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .info(new Info()
                        .title("AI Code Review API")
                        .description("REST API for the AI Code Review application")
                        .version("v1"));
    }

    @Bean
    OpenApiCustomizer responseContractCustomizer() {
        return openApi -> {
            ObjectSchema errorSchema = new ObjectSchema();
            errorSchema.addProperty("timestamp", new StringSchema().format("date-time"));
            errorSchema.addProperty("status", new IntegerSchema());
            errorSchema.addProperty("error", new StringSchema());
            errorSchema.addProperty("message", new StringSchema());
            errorSchema.addProperty("path", new StringSchema());
            errorSchema.setRequired(List.of("timestamp", "status", "error", "message", "path"));
            openApi.getComponents().addSchemas("ApiError", errorSchema);

            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                documentErrorResponses(operation);
                if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
                    operation.getResponses().addApiResponse("401", apiErrorResponse("Authentication is required"));
                }
            }));

            PathItem exportPath = openApi.getPaths().get("/api/reviews/{reviewId}/export");
            if (exportPath != null && exportPath.getGet() != null) {
                ApiResponse success = exportPath.getGet().getResponses().get("200");
                if (success != null) {
                    Content exports = new Content();
                    for (String mediaType : List.of("application/pdf", "text/html", "text/markdown")) {
                        exports.addMediaType(mediaType, new MediaType().schema(new StringSchema().format("binary")));
                    }
                    success.setContent(exports);
                }
            }
        };
    }

    private void documentErrorResponses(Operation operation) {
        operation.getResponses().forEach((code, response) -> {
            if (code.startsWith("4") || code.startsWith("5")) {
                if (response.getContent() == null || response.getContent().isEmpty()) {
                    response.setContent(errorContent());
                } else {
                    response.getContent().forEach((mediaType, value) -> {
                        if (value.getSchema() == null) {
                            value.setSchema(errorSchemaReference());
                        }
                    });
                }
            }
        });
    }

    private ApiResponse apiErrorResponse(String description) {
        return new ApiResponse().description(description).content(errorContent());
    }

    private Content errorContent() {
        return new Content().addMediaType("application/json",
                new MediaType().schema(errorSchemaReference()));
    }

    private Schema<?> errorSchemaReference() {
        return new Schema<>().$ref("#/components/schemas/ApiError");
    }
}

