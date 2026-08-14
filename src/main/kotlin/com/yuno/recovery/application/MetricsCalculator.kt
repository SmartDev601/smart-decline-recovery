package com.yuno.recovery.application

import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryRecommendation
import com.yuno.recovery.domain.TransactionStatus
import java.math.BigDecimal
import java.math.RoundingMode

data class OverallMetrics(
    val totalAttempts: Long,
    val approved: Long,
    val declined: Long,
    val authorizationRate: BigDecimal,
    val softDeclines: Long,
    val hardDeclines: Long,
    val softDeclineRate: BigDecimal,
    val potentialRecoveryVolumeUsd: BigDecimal,
    val potentialRecoveryCount: Long,
)

object MetricsCalculator {
    fun calculate(
        transactions: List<PaymentTransaction>,
        recommendations: List<RetryRecommendation>,
    ): OverallMetrics {
        val total = transactions.size.toLong()
        val approved = transactions.count { it.status == TransactionStatus.APPROVED }.toLong()
        val declined = total - approved
        val recByTx = recommendations.associateBy { it.transactionId }
        val declinedTx = transactions.filter { it.status == TransactionStatus.DECLINED }
        val soft = declinedTx.count { recByTx[it.id]?.classification?.isSoft() == true }.toLong()
        val hard = declined - soft
        val eligible = declinedTx.filter { recByTx[it.id]?.shouldRetry == true }
        val volume = eligible.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }

        return OverallMetrics(
            totalAttempts = total,
            approved = approved,
            declined = declined,
            authorizationRate = AcquirerRankingService.rate(approved, total),
            softDeclines = soft,
            hardDeclines = hard,
            softDeclineRate = AnalysisService.percent(soft, declined).divide(BigDecimal(100), 4, RoundingMode.HALF_UP),
            potentialRecoveryVolumeUsd = volume.setScale(2, RoundingMode.HALF_UP),
            potentialRecoveryCount = eligible.size.toLong(),
        )
    }
}

private fun DeclineClassification.isSoft() = this != DeclineClassification.HARD
