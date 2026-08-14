package com.yuno.recovery.api

import com.yuno.recovery.application.AcquirerRankingService
import com.yuno.recovery.application.MetricsService
import com.yuno.recovery.application.RetrySimulationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Metrics", description = "Authorization rates, acquirer ranking, and retry simulation")
class MetricsController(
    private val metricsService: MetricsService,
    private val acquirerRankingService: AcquirerRankingService,
    private val retrySimulationService: RetrySimulationService,
) {
    @GetMapping("/metrics")
    @Operation(summary = "Overall authorization rate, soft-decline rate, and recovery opportunity")
    fun metrics(): MetricsResponse = MetricsResponse.from(metricsService.overall())

    @GetMapping("/metrics/acquirers")
    @Operation(summary = "Acquirer authorization performance by country and payment method")
    fun acquirers(): AcquirerRankingResponse = AcquirerRankingResponse(acquirerRankingService.rankings())

    @GetMapping("/simulation/retry-impact")
    @Operation(summary = "Estimate recovered volume if intelligent retries had been applied")
    fun simulation(): SimulationResponse = retrySimulationService.simulate()
}
