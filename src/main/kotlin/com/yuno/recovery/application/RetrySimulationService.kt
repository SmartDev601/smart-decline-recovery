package com.yuno.recovery.application

import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationRepository
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

data class RetrySimulationReport(
    val retryEligibleCount: Long,
    val estimatedRecoveredCount: BigDecimal,
    val estimatedRecoveryRate: BigDecimal,
    val estimatedRecoveredRevenueUsd: BigDecimal,
    val potentialRecoveryVolumeUsd: BigDecimal,
    val byClassification: List<SimulationBucket>,
    val narrative: String,
    val assumptions: Map<String, String>,
)

data class SimulationBucket(
    val classification: DeclineClassification,
    val count: Long,
    val assumedSuccessRate: BigDecimal,
    val estimatedRecoveredCount: BigDecimal,
    val volumeUsd: BigDecimal,
    val estimatedRecoveredRevenueUsd: BigDecimal,
)

@Service
class RetrySimulationService(
    private val transactionRepository: TransactionRepository,
    private val retryRecommendationRepository: RetryRecommendationRepository,
) {
    @Transactional(readOnly = true)
    fun simulate(): RetrySimulationReport {
        val eligible = retryRecommendationRepository.findAllRetryEligible()
        val txs = transactionRepository.findAllById(eligible.map { it.transactionId }).associateBy { it.id }

        val buckets = DeclineClassification.entries
            .filter { it != DeclineClassification.HARD }
            .map { classification ->
                val rows = eligible.filter { it.classification == classification }
                val volume = rows.fold(BigDecimal.ZERO) { acc, rec ->
                    acc + (txs[rec.transactionId]?.amount ?: BigDecimal.ZERO)
                }
                val rate = successRate(classification)
                val count = rows.size.toLong()
                SimulationBucket(
                    classification = classification,
                    count = count,
                    assumedSuccessRate = rate,
                    estimatedRecoveredCount = BigDecimal.valueOf(count).multiply(rate).setScale(2, RoundingMode.HALF_UP),
                    volumeUsd = volume.setScale(2, RoundingMode.HALF_UP),
                    estimatedRecoveredRevenueUsd = volume.multiply(rate).setScale(2, RoundingMode.HALF_UP),
                )
            }

        val eligibleCount = eligible.size.toLong()
        val estimatedCount = buckets.fold(BigDecimal.ZERO) { acc, b -> acc + b.estimatedRecoveredCount }
        val estimatedRevenue = buckets.fold(BigDecimal.ZERO) { acc, b -> acc + b.estimatedRecoveredRevenueUsd }
        val potentialVolume = buckets.fold(BigDecimal.ZERO) { acc, b -> acc + b.volumeUsd }
        val recoveryRate = if (eligibleCount == 0L) {
            BigDecimal.ZERO.setScale(4)
        } else {
            estimatedCount.divide(BigDecimal.valueOf(eligibleCount), 4, RoundingMode.HALF_UP)
        }

        val narrative =
            "If we had retried $eligibleCount soft declines with this logic, we estimate " +
                "${recoveryRate.multiply(BigDecimal(100)).setScale(1, RoundingMode.HALF_UP)}% would have succeeded " +
                "(~${estimatedCount.setScale(0, RoundingMode.HALF_UP)} transactions), recovering " +
                "$$estimatedRevenue in revenue."

        return RetrySimulationReport(
            retryEligibleCount = eligibleCount,
            estimatedRecoveredCount = estimatedCount,
            estimatedRecoveryRate = recoveryRate,
            estimatedRecoveredRevenueUsd = estimatedRevenue,
            potentialRecoveryVolumeUsd = potentialVolume,
            byClassification = buckets,
            narrative = narrative,
            assumptions = mapOf(
                "SOFT_HIGH" to "35% estimated retry success (issuer/network failures, acquirer switch)",
                "SOFT_MEDIUM" to "22% estimated retry success (funding, velocity, vague issuer codes)",
                "SOFT_LOW" to "10% estimated retry success (optional, low-probability codes)",
                "source" to "Industry recovery band of 15-40% for intelligently retried soft declines",
            ),
        )
    }

    companion object {
        fun successRate(classification: DeclineClassification): BigDecimal = when (classification) {
            DeclineClassification.SOFT_HIGH -> BigDecimal("0.35")
            DeclineClassification.SOFT_MEDIUM -> BigDecimal("0.22")
            DeclineClassification.SOFT_LOW -> BigDecimal("0.10")
            DeclineClassification.HARD -> BigDecimal.ZERO
        }
    }
}
