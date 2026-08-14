package com.yuno.recovery.api

import com.yuno.recovery.application.AcquirerPerformance
import com.yuno.recovery.application.BulkIngestResult
import com.yuno.recovery.application.ClassificationAnalysis
import com.yuno.recovery.application.DeclineCodeStat
import com.yuno.recovery.application.IngestResult
import com.yuno.recovery.application.OverallMetrics
import com.yuno.recovery.application.RecoveryOpportunityRow
import com.yuno.recovery.application.RetrySimulationReport
import com.yuno.recovery.application.ScheduledRetry
import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryPriority
import com.yuno.recovery.domain.RetryRecommendation
import com.yuno.recovery.domain.RetryRouting
import com.yuno.recovery.domain.RetryTiming
import com.yuno.recovery.domain.TransactionStatus
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import org.springframework.data.domain.Page
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.UUID

data class IngestTransactionRequest(
    @field:NotNull
    @field:DecimalMin("0.01")
    val amount: BigDecimal,
    @field:NotNull
    val country: Country,
    @field:NotNull
    val acquirer: Acquirer,
    @field:NotNull
    val paymentMethod: PaymentMethod,
    @field:NotNull
    val status: TransactionStatus,
    @field:NotBlank
    val idempotencyKey: String,
    val id: UUID? = null,
    @field:NotBlank
    val merchantId: String = "volta-electronics",
    @field:NotBlank
    val currency: String = "USD",
    val declineCode: DeclineCode? = null,
    @field:Min(0)
    val retryAttempt: Int = 0,
    val originalTransactionId: UUID? = null,
    val occurredAt: Instant? = null,
) {
    fun toDomain(): PaymentTransaction {
        require(status != TransactionStatus.DECLINED || declineCode != null) {
            "declineCode is required when status is DECLINED"
        }
        require(status != TransactionStatus.APPROVED || declineCode == null) {
            "declineCode must be null when status is APPROVED"
        }
        return PaymentTransaction(
            id = id ?: UUID.randomUUID(),
            merchantId = merchantId,
            amount = amount,
            currency = currency.uppercase(),
            country = country,
            acquirer = acquirer,
            paymentMethod = paymentMethod,
            status = status,
            declineCode = declineCode,
            retryAttempt = retryAttempt,
            originalTransactionId = originalTransactionId,
            idempotencyKey = idempotencyKey,
            occurredAt = occurredAt ?: Instant.now(),
        )
    }
}

data class BulkIngestRequest(
    @field:NotEmpty
    @field:Valid
    val transactions: List<IngestTransactionRequest>,
)

data class TransactionResponse(
    val id: UUID,
    val merchantId: String,
    val amount: BigDecimal,
    val currency: String,
    val country: Country,
    val acquirer: Acquirer,
    val paymentMethod: PaymentMethod,
    val status: TransactionStatus,
    val declineCode: DeclineCode?,
    val retryAttempt: Int,
    val originalTransactionId: UUID?,
    val idempotencyKey: String,
    val occurredAt: Instant,
) {
    companion object {
        fun from(tx: PaymentTransaction) = TransactionResponse(
            id = tx.id,
            merchantId = tx.merchantId,
            amount = tx.amount,
            currency = tx.currency,
            country = tx.country,
            acquirer = tx.acquirer,
            paymentMethod = tx.paymentMethod,
            status = tx.status,
            declineCode = tx.declineCode,
            retryAttempt = tx.retryAttempt,
            originalTransactionId = tx.originalTransactionId,
            idempotencyKey = tx.idempotencyKey,
            occurredAt = tx.occurredAt,
        )
    }
}

data class RetryRecommendationResponse(
    val transactionId: UUID,
    val classification: DeclineClassification,
    val priority: RetryPriority,
    val shouldRetry: Boolean,
    val timing: RetryTiming,
    val routing: RetryRouting,
    val recommendedAcquirer: Acquirer?,
    val maxAttempts: Int,
    val retryLimitExceeded: Boolean,
    val scheduledAt: Instant?,
    val reason: String,
) {
    companion object {
        fun from(rec: RetryRecommendation) = RetryRecommendationResponse(
            transactionId = rec.transactionId,
            classification = rec.classification,
            priority = rec.priority,
            shouldRetry = rec.shouldRetry,
            timing = rec.timing,
            routing = rec.routing,
            recommendedAcquirer = rec.recommendedAcquirer,
            maxAttempts = rec.maxAttempts,
            retryLimitExceeded = rec.retryLimitExceeded,
            scheduledAt = rec.scheduledAt,
            reason = rec.reason,
        )
    }
}

data class IngestTransactionResponse(
    val transaction: TransactionResponse,
    val recommendation: RetryRecommendationResponse?,
) {
    companion object {
        fun from(result: IngestResult) = IngestTransactionResponse(
            transaction = TransactionResponse.from(result.transaction),
            recommendation = result.recommendation?.let { RetryRecommendationResponse.from(it) },
        )
    }
}

data class BulkIngestResponse(
    val acceptedCount: Int,
    val rejectedCount: Int,
    val accepted: List<IngestTransactionResponse>,
    val rejected: List<BulkRejectResponse>,
) {
    companion object {
        fun from(result: BulkIngestResult) = BulkIngestResponse(
            acceptedCount = result.accepted.size,
            rejectedCount = result.rejected.size,
            accepted = result.accepted.map { IngestTransactionResponse.from(it) },
            rejected = result.rejected.map { BulkRejectResponse(it.idempotencyKey, it.message) },
        )
    }
}

data class BulkRejectResponse(
    val idempotencyKey: String,
    val message: String,
)

data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    companion object {
        fun <S, T> from(page: Page<S>, mapper: (S) -> T) = PageResponse(
            content = page.content.map(mapper),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }
}

data class RecommendRetryRequest(
    @field:NotNull
    @field:DecimalMin("0.01")
    val amount: BigDecimal,
    @field:NotNull
    val country: Country,
    @field:NotNull
    val acquirer: Acquirer,
    @field:NotNull
    val declineCode: DeclineCode,
    val id: UUID? = null,
    val currency: String = "USD",
    val paymentMethod: PaymentMethod = PaymentMethod.CREDIT,
    val status: TransactionStatus = TransactionStatus.DECLINED,
    @field:Min(0)
    val retryAttempt: Int = 0,
    val occurredAt: Instant? = null,
)

data class ScheduledRetryResponse(
    val transaction: TransactionResponse,
    val recommendation: RetryRecommendationResponse,
) {
    companion object {
        fun from(item: ScheduledRetry) = ScheduledRetryResponse(
            transaction = TransactionResponse.from(item.transaction),
            recommendation = RetryRecommendationResponse.from(item.recommendation),
        )
    }
}

data class ClassificationAnalysisResponse(
    val totalDeclines: Long,
    val breakdown: List<ClassificationBreakdownResponse>,
) {
    companion object {
        fun from(analysis: ClassificationAnalysis) = ClassificationAnalysisResponse(
            totalDeclines = analysis.totalDeclines,
            breakdown = analysis.breakdown.map {
                ClassificationBreakdownResponse(it.classification, it.count, it.percentage)
            },
        )
    }
}

data class ClassificationBreakdownResponse(
    val classification: DeclineClassification,
    val count: Long,
    val percentage: BigDecimal,
)

data class DeclineCodeStatResponse(
    val declineCode: DeclineCode,
    val count: Long,
    val percentageOfDeclines: BigDecimal,
    val classification: DeclineClassification,
    val retryable: Boolean,
) {
    companion object {
        fun from(stat: DeclineCodeStat) = DeclineCodeStatResponse(
            declineCode = stat.declineCode,
            count = stat.count,
            percentageOfDeclines = stat.percentageOfDeclines,
            classification = stat.classification,
            retryable = stat.retryable,
        )
    }
}

data class RecoveryOpportunityResponse(
    val byCountryAndAcquirer: List<RecoveryOpportunityRow>,
    val totalVolumeUsd: BigDecimal,
    val totalTransactions: Long,
)

data class MetricsResponse(
    val totalAttempts: Long,
    val approved: Long,
    val declined: Long,
    val authorizationRate: BigDecimal,
    val authorizationRatePercent: BigDecimal,
    val softDeclines: Long,
    val hardDeclines: Long,
    val softDeclineRate: BigDecimal,
    val softDeclineRatePercent: BigDecimal,
    val potentialRecoveryVolumeUsd: BigDecimal,
    val potentialRecoveryCount: Long,
) {
    companion object {
        fun from(metrics: OverallMetrics) = MetricsResponse(
            totalAttempts = metrics.totalAttempts,
            approved = metrics.approved,
            declined = metrics.declined,
            authorizationRate = metrics.authorizationRate,
            authorizationRatePercent = metrics.authorizationRate.multiply(BigDecimal(100)).setScale(2, RoundingMode.HALF_UP),
            softDeclines = metrics.softDeclines,
            hardDeclines = metrics.hardDeclines,
            softDeclineRate = metrics.softDeclineRate,
            softDeclineRatePercent = metrics.softDeclineRate.multiply(BigDecimal(100)).setScale(2, RoundingMode.HALF_UP),
            potentialRecoveryVolumeUsd = metrics.potentialRecoveryVolumeUsd,
            potentialRecoveryCount = metrics.potentialRecoveryCount,
        )
    }
}

data class AcquirerRankingResponse(
    val rankings: List<AcquirerPerformance>,
)

typealias SimulationResponse = RetrySimulationReport
