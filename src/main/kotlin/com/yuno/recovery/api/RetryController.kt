package com.yuno.recovery.api

import com.yuno.recovery.application.RetryService
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryTiming
import com.yuno.recovery.domain.TransactionStatus
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.PageRequest
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1/retries")
@Tag(name = "Retries", description = "Intelligent retry recommendations and schedule")
class RetryController(
    private val retryService: RetryService,
) {
    @PostMapping("/recommend")
    @Operation(summary = "Compute a retry recommendation for a declined transaction snapshot")
    fun recommend(@Valid @RequestBody request: RecommendRetryRequest): RetryRecommendationResponse {
        val transaction = PaymentTransaction(
            id = request.id ?: UUID.randomUUID(),
            merchantId = "volta-electronics",
            amount = request.amount,
            currency = request.currency,
            country = request.country,
            acquirer = request.acquirer,
            paymentMethod = request.paymentMethod,
            status = request.status,
            declineCode = request.declineCode,
            retryAttempt = request.retryAttempt,
            originalTransactionId = null,
            idempotencyKey = "recommend-${UUID.randomUUID()}",
            occurredAt = request.occurredAt ?: Instant.now(),
        )
        require(transaction.status == TransactionStatus.DECLINED) {
            "Retry recommendations are only produced for DECLINED transactions"
        }
        return RetryRecommendationResponse.from(retryService.recommend(transaction))
    }

    @GetMapping("/transactions/{id}")
    @Operation(summary = "Get the stored retry recommendation for an ingested transaction")
    fun getStored(@PathVariable id: UUID): ScheduledRetryResponse {
        val stored = retryService.getStored(id)
        return ScheduledRetryResponse(
            transaction = TransactionResponse.from(stored.transaction),
            recommendation = RetryRecommendationResponse.from(stored.recommendation),
        )
    }

    @GetMapping("/schedule")
    @Operation(summary = "List transactions scheduled for retry at a given timing interval")
    fun schedule(
        @RequestParam timing: RetryTiming,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): PageResponse<ScheduledRetryResponse> {
        val pageable = PageRequest.of(page, size.coerceIn(1, 100))
        val result = retryService.schedule(timing, pageable)
        return PageResponse.from(result, ScheduledRetryResponse::from)
    }
}
