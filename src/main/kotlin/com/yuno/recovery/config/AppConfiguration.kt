package com.yuno.recovery.config

import com.yuno.recovery.domain.AlternateAcquirerSelector
import com.yuno.recovery.domain.RetryOrchestrator
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class DomainConfiguration {
    @Bean
    fun retryOrchestrator(alternateAcquirerSelector: AlternateAcquirerSelector): RetryOrchestrator =
        RetryOrchestrator(alternateSelector = alternateAcquirerSelector)
}

@Configuration
class OpenApiConfiguration {
    @Bean
    fun openApi(): OpenAPI = OpenAPI().info(
        Info()
            .title("Yuno Smart Decline Recovery Engine")
            .version("1.0.0")
            .description(
                "Sandbox API for Volta Electronics: classify payment declines, " +
                    "orchestrate intelligent retries, and quantify recovery opportunity.",
            ),
    )
}
