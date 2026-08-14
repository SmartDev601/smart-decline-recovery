package com.yuno.recovery.application

import com.yuno.recovery.domain.TransactionStatus
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationRepository
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class MetricsService(
    private val transactionRepository: TransactionRepository,
    private val retryRecommendationRepository: RetryRecommendationRepository,
) {
    @Transactional(readOnly = true)
    fun overall(): OverallMetrics {
        val total = transactionRepository.count()
        val approved = transactionRepository.countByStatus(TransactionStatus.APPROVED)
        val declined = total - approved
        val soft = retryRecommendationRepository.countSoftDeclines()
        val hard = declined - soft
        val eligible = retryRecommendationRepository.findAllRetryEligible()
        val volume = retryRecommendationRepository.retryEligibleVolume() ?: BigDecimal.ZERO

        return OverallMetrics(
            totalAttempts = total,
            approved = approved,
            declined = declined,
            authorizationRate = AcquirerRankingService.rate(approved, total),
            softDeclines = soft,
            hardDeclines = hard,
            softDeclineRate = if (declined == 0L) {
                BigDecimal.ZERO.setScale(4)
            } else {
                BigDecimal.valueOf(soft)
                    .divide(BigDecimal.valueOf(declined), 4, RoundingMode.HALF_UP)
            },
            potentialRecoveryVolumeUsd = volume.setScale(2, RoundingMode.HALF_UP),
            potentialRecoveryCount = eligible.size.toLong(),
        )
    }
}
