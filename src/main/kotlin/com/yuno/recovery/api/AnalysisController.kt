package com.yuno.recovery.api

import com.yuno.recovery.application.AnalysisService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal

@RestController
@RequestMapping("/api/v1/analysis")
@Tag(name = "Analysis", description = "Decline classification breakdowns and recovery opportunity")
class AnalysisController(
    private val analysisService: AnalysisService,
) {
    @GetMapping("/classifications")
    @Operation(summary = "Decline classification counts and percentages")
    fun classifications(): ClassificationAnalysisResponse =
        ClassificationAnalysisResponse.from(analysisService.classifications())

    @GetMapping("/decline-codes")
    @Operation(summary = "Most common decline codes with their classifications")
    fun declineCodes(): List<DeclineCodeStatResponse> =
        analysisService.declineCodes().map { DeclineCodeStatResponse.from(it) }

    @GetMapping("/recovery-opportunity")
    @Operation(summary = "Soft-decline GMV by country and acquirer")
    fun recoveryOpportunity(): RecoveryOpportunityResponse {
        val rows = analysisService.recoveryOpportunity()
        return RecoveryOpportunityResponse(
            byCountryAndAcquirer = rows,
            totalVolumeUsd = rows.fold(BigDecimal.ZERO) { acc, row -> acc + row.volumeUsd },
            totalTransactions = rows.sumOf { it.transactionCount },
        )
    }
}
