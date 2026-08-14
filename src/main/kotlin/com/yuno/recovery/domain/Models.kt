package com.yuno.recovery.domain

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PaymentTransaction(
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
)

data class RetryRecommendation(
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
)

data class RetryPolicy(
    val classification: DeclineClassification,
    val timing: RetryTiming,
    val routing: RetryRouting,
    val maxAttempts: Int,
    val description: String,
) {
    val priority: RetryPriority
        get() = when (classification) {
            DeclineClassification.SOFT_HIGH -> RetryPriority.HIGH
            DeclineClassification.SOFT_MEDIUM -> RetryPriority.MEDIUM
            DeclineClassification.SOFT_LOW -> RetryPriority.LOW
            DeclineClassification.HARD -> RetryPriority.NONE
        }

    val isSoft: Boolean
        get() = classification != DeclineClassification.HARD
}

fun interface AlternateAcquirerSelector {
    fun select(current: Acquirer, country: Country): Acquirer
}

object RoundRobinAlternateSelector : AlternateAcquirerSelector {
    private val order = Acquirer.entries

    override fun select(current: Acquirer, country: Country): Acquirer {
        val index = order.indexOf(current)
        return order[(index + 1) % order.size]
    }
}
