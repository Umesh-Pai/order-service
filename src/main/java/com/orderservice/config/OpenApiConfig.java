package com.orderservice.config;

import com.orderservice.exception.ErrorResponse;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI orderServiceOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("Order Service API")
                        .description("REST API for managing customer orders with full lifecycle support")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Order Service Team")
                                .email("team@orderservice.com")))
                .components(new Components()
                        .addResponses("400", new ApiResponse()
                                .description("Bad request")
                                .content(new Content()
                                        .addMediaType("application/json", new MediaType()
                                                .schema(new Schema<ErrorResponse>()
                                                        .$ref("#/components/schemas/ErrorResponse")))))
                        .addResponses("404", new ApiResponse()
                                .description("Not found")
                                .content(new Content()
                                        .addMediaType("application/json", new MediaType()
                                                .schema(new Schema<ErrorResponse>()
                                                        .$ref("#/components/schemas/ErrorResponse")))))
                        .addResponses("500", new ApiResponse()
                                .description("Internal server error")
                                .content(new Content()
                                        .addMediaType("application/json", new MediaType()
                                                .schema(new Schema<ErrorResponse>()
                                                        .$ref("#/components/schemas/ErrorResponse"))))));
    }
}