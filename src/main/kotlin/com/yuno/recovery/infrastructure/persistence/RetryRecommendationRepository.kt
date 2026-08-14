package com.yuno.recovery.infrastructure.persistence

import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.RetryTiming
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.util.UUID

interface RetryRecommendationRepository : JpaRepository<RetryRecommendationEntity, UUID> {

    fun findByTransactionId(transactionId: UUID): RetryRecommendationEntity?

    fun findByShouldRetryTrueAndTiming(timing: RetryTiming, pageable: Pageable): Page<RetryRecommendationEntity>

    @Query(
        """
        SELECT r.classification AS classification, COUNT(r) AS totalCount
        FROM RetryRecommendationEntity r
        GROUP BY r.classification
        """,
    )
    fun countByClassification(): List<ClassificationCountProjection>

    @Query(
        """
        SELECT t.country AS country,
               t.acquirer AS acquirer,
               COUNT(t) AS transactionCount,
               COALESCE(SUM(t.amount), 0.0) AS volume
        FROM RetryRecommendationEntity r, TransactionEntity t
        WHERE t.id = r.transactionId
          AND r.classification IN ('SOFT_HIGH', 'SOFT_MEDIUM', 'SOFT_LOW')
        GROUP BY t.country, t.acquirer
        """,
    )
    fun recoveryOpportunityByCountryAndAcquirer(): List<RecoveryOpportunityProjection>

    @Query(
        """
        SELECT COALESCE(SUM(t.amount), 0)
        FROM RetryRecommendationEntity r, TransactionEntity t
        WHERE t.id = r.transactionId AND r.shouldRetry = TRUE
        """,
    )
    fun retryEligibleVolume(): BigDecimal?

    @Query(
        """
        SELECT COUNT(r)
        FROM RetryRecommendationEntity r
        WHERE r.classification IN ('SOFT_HIGH', 'SOFT_MEDIUM', 'SOFT_LOW')
        """,
    )
    fun countSoftDeclines(): Long

    @Query(
        """
        SELECT r FROM RetryRecommendationEntity r
        WHERE r.shouldRetry = TRUE
        """,
    )
    fun findAllRetryEligible(): List<RetryRecommendationEntity>
}

interface ClassificationCountProjection {
    val classification: DeclineClassification
    val totalCount: Long
}
