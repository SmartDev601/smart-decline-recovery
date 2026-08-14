package com.yuno.recovery.application

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.DeclineCodeCatalog
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationRepository
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

data class ClassificationBreakdown(
    val classification: DeclineClassification,
    val count: Long,
    val percentage: BigDecimal,
)

data class DeclineCodeStat(
    val declineCode: DeclineCode,
    val count: Long,
    val percentageOfDeclines: BigDecimal,
    val classification: DeclineClassification,
    val retryable: Boolean,
)

data class RecoveryOpportunityRow(
    val country: Country,
    val acquirer: Acquirer,
    val transactionCount: Long,
    val volumeUsd: BigDecimal,
)

data class ClassificationAnalysis(
    val totalDeclines: Long,
    val breakdown: List<ClassificationBreakdown>,
)

@Service
class AnalysisService(
    private val transactionRepository: TransactionRepository,
    private val retryRecommendationRepository: RetryRecommendationRepository,
) {
    @Transactional(readOnly = true)
    fun classifications(): ClassificationAnalysis {
        val rows = retryRecommendationRepository.countByClassification()
        val total = rows.sumOf { it.totalCount }
        val byClass = rows.associate { it.classification to it.totalCount }
        val breakdown = DeclineClassification.entries.map { classification ->
            val count = byClass[classification] ?: 0L
            ClassificationBreakdown(
                classification = classification,
                count = count,
                percentage = percent(count, total),
            )
        }
        return ClassificationAnalysis(totalDeclines = total, breakdown = breakdown)
    }

    @Transactional(readOnly = true)
    fun declineCodes(): List<DeclineCodeStat> {
        val rows = transactionRepository.countDeclinesByCode()
        val total = rows.sumOf { it.totalCount }
        return rows.map { row ->
            val policy = DeclineCodeCatalog.policyFor(row.declineCode)
            DeclineCodeStat(
                declineCode = row.declineCode,
                count = row.totalCount,
                percentageOfDeclines = percent(row.totalCount, total),
                classification = policy.classification,
                retryable = policy.isSoft,
            )
        }
    }

    @Transactional(readOnly = true)
    fun recoveryOpportunity(): List<RecoveryOpportunityRow> =
        retryRecommendationRepository.recoveryOpportunityByCountryAndAcquirer().map {
            RecoveryOpportunityRow(
                country = it.country,
                acquirer = it.acquirer,
                transactionCount = it.transactionCount,
                volumeUsd = it.volume.setScale(2, RoundingMode.HALF_UP),
            )
        }.sortedWith(compareBy<RecoveryOpportunityRow> { it.country }.thenBy { it.acquirer })

    companion object {
        fun percent(part: Long, whole: Long): BigDecimal {
            if (whole == 0L) return BigDecimal.ZERO.setScale(2)
            return BigDecimal.valueOf(part)
                .multiply(BigDecimal(100))
                .divide(BigDecimal.valueOf(whole), 2, RoundingMode.HALF_UP)
        }
    }
}
