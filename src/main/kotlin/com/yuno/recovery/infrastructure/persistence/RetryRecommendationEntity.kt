package com.yuno.recovery.infrastructure.persistence

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.RetryPriority
import com.yuno.recovery.domain.RetryRecommendation
import com.yuno.recovery.domain.RetryRouting
import com.yuno.recovery.domain.RetryTiming
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "retry_recommendations")
class RetryRecommendationEntity(
    @Id
    var id: UUID = UUID.randomUUID(),
    @Column(name = "transaction_id", nullable = false, unique = true)
    var transactionId: UUID = UUID.randomUUID(),
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var classification: DeclineClassification = DeclineClassification.HARD,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    var priority: RetryPriority = RetryPriority.NONE,
    @Column(name = "should_retry", nullable = false)
    var shouldRetry: Boolean = false,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var timing: RetryTiming = RetryTiming.DO_NOT_RETRY,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var routing: RetryRouting = RetryRouting.NONE,
    @Enumerated(EnumType.STRING)
    @Column(name = "recommended_acquirer", length = 32)
    var recommendedAcquirer: Acquirer? = null,
    @Column(name = "max_attempts", nullable = false)
    var maxAttempts: Int = 0,
    @Column(name = "retry_limit_exceeded", nullable = false)
    var retryLimitExceeded: Boolean = false,
    @Column(name = "scheduled_at")
    var scheduledAt: Instant? = null,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    fun toDomain(reason: String = "") = RetryRecommendation(
        transactionId = transactionId,
        classification = classification,
        priority = priority,
        shouldRetry = shouldRetry,
        timing = timing,
        routing = routing,
        recommendedAcquirer = recommendedAcquirer,
        maxAttempts = maxAttempts,
        retryLimitExceeded = retryLimitExceeded,
        scheduledAt = scheduledAt,
        reason = reason,
    )

    companion object {
        fun from(recommendation: RetryRecommendation) = RetryRecommendationEntity(
            id = UUID.randomUUID(),
            transactionId = recommendation.transactionId,
            classification = recommendation.classification,
            priority = recommendation.priority,
            shouldRetry = recommendation.shouldRetry,
            timing = recommendation.timing,
            routing = recommendation.routing,
            recommendedAcquirer = recommendation.recommendedAcquirer,
            maxAttempts = recommendation.maxAttempts,
            retryLimitExceeded = recommendation.retryLimitExceeded,
            scheduledAt = recommendation.scheduledAt,
            createdAt = Instant.now(),
        )
    }
}
