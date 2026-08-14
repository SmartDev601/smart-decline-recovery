package com.yuno.recovery.domain

import java.time.Duration
import java.time.Instant

class RetryOrchestrator(
    private val catalog: DeclineCodeCatalog = DeclineCodeCatalog,
    private val alternateSelector: AlternateAcquirerSelector = RoundRobinAlternateSelector,
) {
    fun recommend(transaction: PaymentTransaction): RetryRecommendation {
        if (transaction.status == TransactionStatus.APPROVED) {
            return noRetry(
                transaction = transaction,
                classification = DeclineClassification.HARD,
                reason = "Transaction was approved; no retry is required.",
            )
        }

        val policy = catalog.policyFor(transaction.declineCode)
        val limitExceeded = transaction.retryAttempt >= policy.maxAttempts

        if (!policy.isSoft || policy.timing == RetryTiming.DO_NOT_RETRY) {
            return noRetry(
                transaction = transaction,
                classification = policy.classification,
                reason = policy.description,
            )
        }

        if (limitExceeded) {
            return noRetry(
                transaction = transaction,
                classification = policy.classification,
                priority = policy.priority,
                maxAttempts = policy.maxAttempts,
                retryLimitExceeded = true,
                reason = "Retry limit of ${policy.maxAttempts} exceeded for ${transaction.declineCode}.",
            )
        }

        val recommendedAcquirer = when (policy.routing) {
            RetryRouting.ALTERNATE_ACQUIRER -> alternateSelector.select(transaction.acquirer, transaction.country)
            RetryRouting.SAME_ACQUIRER -> transaction.acquirer
            RetryRouting.NONE -> null
        }

        return RetryRecommendation(
            transactionId = transaction.id,
            classification = policy.classification,
            priority = policy.priority,
            shouldRetry = true,
            timing = policy.timing,
            routing = policy.routing,
            recommendedAcquirer = recommendedAcquirer,
            maxAttempts = policy.maxAttempts,
            retryLimitExceeded = false,
            scheduledAt = scheduledAt(transaction.occurredAt, policy.timing),
            reason = policy.description,
        )
    }

    private fun noRetry(
        transaction: PaymentTransaction,
        classification: DeclineClassification,
        priority: RetryPriority = RetryPriority.NONE,
        maxAttempts: Int = 0,
        retryLimitExceeded: Boolean = false,
        reason: String,
    ) = RetryRecommendation(
        transactionId = transaction.id,
        classification = classification,
        priority = priority,
        shouldRetry = false,
        timing = RetryTiming.DO_NOT_RETRY,
        routing = RetryRouting.NONE,
        recommendedAcquirer = null,
        maxAttempts = maxAttempts,
        retryLimitExceeded = retryLimitExceeded,
        scheduledAt = null,
        reason = reason,
    )

    companion object {
        fun delayFor(timing: RetryTiming): Duration = when (timing) {
            RetryTiming.IMMEDIATE -> Duration.ZERO
            RetryTiming.ONE_HOUR -> Duration.ofHours(1)
            RetryTiming.SIX_HOURS -> Duration.ofHours(6)
            RetryTiming.TWENTY_FOUR_HOURS -> Duration.ofHours(24)
            RetryTiming.DO_NOT_RETRY -> Duration.ZERO
        }

        fun scheduledAt(occurredAt: Instant, timing: RetryTiming): Instant? =
            if (timing == RetryTiming.DO_NOT_RETRY) null else occurredAt.plus(delayFor(timing))
    }
}
