package com.yuno.recovery.infrastructure.persistence

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.domain.TransactionStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.util.UUID

interface TransactionRepository :
    JpaRepository<TransactionEntity, UUID>,
    JpaSpecificationExecutor<TransactionEntity> {

    fun findByIdempotencyKey(idempotencyKey: String): TransactionEntity?

    fun countByStatus(status: TransactionStatus): Long

    @Query(
        """
        SELECT t.country AS country,
               t.acquirer AS acquirer,
               t.paymentMethod AS paymentMethod,
               COUNT(t) AS totalCount,
               SUM(CASE WHEN t.status = 'APPROVED' THEN 1 ELSE 0 END) AS approvedCount
        FROM TransactionEntity t
        GROUP BY t.country, t.acquirer, t.paymentMethod
        """,
    )
    fun aggregateAuthRates(): List<AcquirerAuthProjection>

    @Query(
        """
        SELECT t.declineCode AS declineCode, COUNT(t) AS totalCount
        FROM TransactionEntity t
        WHERE t.status = 'DECLINED'
          AND t.declineCode IS NOT NULL
        GROUP BY t.declineCode
        ORDER BY COUNT(t) DESC
        """,
    )
    fun countDeclinesByCode(): List<DeclineCodeCountProjection>
}

interface AcquirerAuthProjection {
    val country: Country
    val acquirer: Acquirer
    val paymentMethod: PaymentMethod
    val totalCount: Long
    val approvedCount: java.lang.Number
}

interface DeclineCodeCountProjection {
    val declineCode: DeclineCode
    val totalCount: Long
}

interface RecoveryOpportunityProjection {
    val country: Country
    val acquirer: Acquirer
    val transactionCount: Long
    val volume: BigDecimal
}
