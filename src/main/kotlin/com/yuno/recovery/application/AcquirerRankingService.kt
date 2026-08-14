package com.yuno.recovery.application

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.domain.RoundRobinAlternateSelector
import com.yuno.recovery.infrastructure.persistence.AcquirerAuthProjection
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

data class AcquirerPerformance(
    val country: Country,
    val acquirer: Acquirer,
    val paymentMethod: PaymentMethod,
    val totalAttempts: Long,
    val approved: Long,
    val authorizationRate: BigDecimal,
)

@Service
class AcquirerRankingService(
    private val transactionRepository: TransactionRepository,
) {
    @Transactional(readOnly = true)
    fun rankings(): List<AcquirerPerformance> =
        transactionRepository.aggregateAuthRates()
            .map { it.toPerformance() }
            .sortedWith(
                compareBy<AcquirerPerformance> { it.country }
                    .thenByDescending { it.authorizationRate }
                    .thenBy { it.acquirer },
            )

    fun bestAlternate(current: Acquirer, country: Country): Acquirer {
        val byAcquirer = transactionRepository.aggregateAuthRates()
            .filter { it.country == country && it.acquirer != current }
            .groupBy { it.acquirer }
            .mapValues { (_, rows) ->
                val total = rows.sumOf { it.totalCount }
                val approved = rows.sumOf { it.approvedCount.longValue() }
                rate(approved, total)
            }

        if (byAcquirer.isEmpty()) {
            return RoundRobinAlternateSelector.select(current, country)
        }

        return byAcquirer.entries
            .sortedWith(compareByDescending<Map.Entry<Acquirer, BigDecimal>> { it.value }.thenBy { it.key })
            .first()
            .key
    }

    private fun AcquirerAuthProjection.toPerformance() = AcquirerPerformance(
        country = country,
        acquirer = acquirer,
        paymentMethod = paymentMethod,
        totalAttempts = totalCount,
        approved = approvedCount.longValue(),
        authorizationRate = rate(approvedCount.longValue(), totalCount),
    )

    companion object {
        fun rate(approved: Long, total: Long): BigDecimal {
            if (total == 0L) return BigDecimal.ZERO.setScale(4)
            return BigDecimal.valueOf(approved)
                .divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP)
        }
    }
}
