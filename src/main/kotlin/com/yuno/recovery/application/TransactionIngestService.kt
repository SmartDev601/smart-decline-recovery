package com.yuno.recovery.application

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryOrchestrator
import com.yuno.recovery.domain.RetryRecommendation
import com.yuno.recovery.domain.TransactionStatus
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationEntity
import com.yuno.recovery.infrastructure.persistence.RetryRecommendationRepository
import com.yuno.recovery.infrastructure.persistence.TransactionEntity
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import com.yuno.recovery.infrastructure.persistence.TransactionSpecifications
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class TransactionIngestService(
    private val transactionRepository: TransactionRepository,
    private val retryRecommendationRepository: RetryRecommendationRepository,
    private val retryOrchestrator: RetryOrchestrator,
) {
    @Transactional
    fun ingest(transaction: PaymentTransaction): IngestResult {
        transactionRepository.findByIdempotencyKey(transaction.idempotencyKey)?.let {
            throw DuplicateTransactionException(transaction.idempotencyKey)
        }

        val saved = transactionRepository.save(TransactionEntity.from(transaction))
        val recommendation = if (saved.status == TransactionStatus.DECLINED) {
            val rec = retryOrchestrator.recommend(saved.toDomain())
            retryRecommendationRepository.save(RetryRecommendationEntity.from(rec))
            rec
        } else {
            null
        }
        return IngestResult(saved.toDomain(), recommendation)
    }

    @Transactional
    fun ingestBulk(transactions: List<PaymentTransaction>): BulkIngestResult {
        val accepted = mutableListOf<IngestResult>()
        val rejected = mutableListOf<BulkIngestError>()
        transactions.forEach { tx ->
            try {
                accepted += ingest(tx)
            } catch (ex: DuplicateTransactionException) {
                rejected += BulkIngestError(tx.idempotencyKey, ex.message ?: "duplicate")
            } catch (ex: IllegalArgumentException) {
                rejected += BulkIngestError(tx.idempotencyKey, ex.message ?: "invalid")
            }
        }
        return BulkIngestResult(accepted = accepted, rejected = rejected)
    }

    @Transactional(readOnly = true)
    fun get(id: UUID): PaymentTransaction =
        transactionRepository.findById(id)
            .map { it.toDomain() }
            .orElseThrow { TransactionNotFoundException(id.toString()) }

    @Transactional(readOnly = true)
    fun list(
        country: Country?,
        acquirer: Acquirer?,
        status: TransactionStatus?,
        declineCode: DeclineCode?,
        pageable: Pageable,
    ): Page<PaymentTransaction> =
        transactionRepository.findAll(
            TransactionSpecifications.withFilters(country, acquirer, status, declineCode),
            pageable,
        ).map { it.toDomain() }
}

data class IngestResult(
    val transaction: PaymentTransaction,
    val recommendation: RetryRecommendation?,
)

data class BulkIngestResult(
    val accepted: List<IngestResult>,
    val rejected: List<BulkIngestError>,
)

data class BulkIngestError(
    val idempotencyKey: String,
    val message: String,
)
