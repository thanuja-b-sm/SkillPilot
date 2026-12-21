package com.skillpilot.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "SkillPilot API",
                version = "v3",
                description = "SkillPilot Career Intelligence Platform API"
        )
)
public class OpenApiConfig {
}