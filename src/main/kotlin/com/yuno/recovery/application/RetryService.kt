package com.yuno.recovery.application

import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.DeclineCodeCatalog
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryOrchestrator
import com.yuno.recovery.domain.RetryRecommendation
import com.yuno.recovery.domain.RetryTiming
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationRepository
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class RetryService(
    private val retryOrchestrator: RetryOrchestrator,
    private val transactionRepository: TransactionRepository,
    private val retryRecommendationRepository: RetryRecommendationRepository,
) {
    fun recommend(transaction: PaymentTransaction): RetryRecommendation =
        retryOrchestrator.recommend(transaction)

    @Transactional(readOnly = true)
    fun getStored(transactionId: UUID): StoredRecommendation {
        val tx = transactionRepository.findById(transactionId)
            .orElseThrow { TransactionNotFoundException(transactionId.toString()) }
            .toDomain()
        val entity = retryRecommendationRepository.findByTransactionId(transactionId)
            ?: throw RecommendationNotFoundException(transactionId.toString())
        return StoredRecommendation(
            transaction = tx,
            recommendation = entity.toDomain(reasonFor(tx.declineCode, entity.retryLimitExceeded, entity.maxAttempts)),
        )
    }

    @Transactional(readOnly = true)
    fun schedule(timing: RetryTiming, pageable: Pageable): Page<ScheduledRetry> {
        val page = retryRecommendationRepository.findByShouldRetryTrueAndTiming(timing, pageable)
        val txIds = page.content.map { it.transactionId }
        val txs = transactionRepository.findAllById(txIds).associateBy { it.id }
        return page.map { rec ->
            val tx = txs[rec.transactionId]?.toDomain()
                ?: throw TransactionNotFoundException(rec.transactionId.toString())
            ScheduledRetry(
                transaction = tx,
                recommendation = rec.toDomain(reasonFor(tx.declineCode, rec.retryLimitExceeded, rec.maxAttempts)),
            )
        }
    }

    private fun reasonFor(code: DeclineCode?, limitExceeded: Boolean, maxAttempts: Int): String {
        if (limitExceeded) {
            return "Retry limit of $maxAttempts exceeded for $code."
        }
        return DeclineCodeCatalog.policyFor(code).description
    }
}

data class StoredRecommendation(
    val transaction: PaymentTransaction,
    val recommendation: RetryRecommendation,
)

data class ScheduledRetry(
    val transaction: PaymentTransaction,
    val recommendation: RetryRecommendation,
)
