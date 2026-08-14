package com.yuno.recovery.infrastructure.persistence

import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.TransactionStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "transactions")
class TransactionEntity(
    @Id
    var id: UUID = UUID.randomUUID(),
    @Column(name = "merchant_id", nullable = false)
    var merchantId: String = "",
    @Column(nullable = false, precision = 12, scale = 2)
    var amount: BigDecimal = BigDecimal.ZERO,
    @Column(nullable = false, length = 3)
    var currency: String = "USD",
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    var country: Country = Country.BR,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    var acquirer: Acquirer = Acquirer.ACQUIRER_A,
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 16)
    var paymentMethod: PaymentMethod = PaymentMethod.CREDIT,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    var status: TransactionStatus = TransactionStatus.APPROVED,
    @Enumerated(EnumType.STRING)
    @Column(name = "decline_code", length = 64)
    var declineCode: DeclineCode? = null,
    @Column(name = "retry_attempt", nullable = false)
    var retryAttempt: Int = 0,
    @Column(name = "original_transaction_id")
    var originalTransactionId: UUID? = null,
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    var idempotencyKey: String = "",
    @Column(name = "occurred_at", nullable = false)
    var occurredAt: Instant = Instant.now(),
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    fun toDomain() = PaymentTransaction(
        id = id,
        merchantId = merchantId,
        amount = amount,
        currency = currency,
        country = country,
        acquirer = acquirer,
        paymentMethod = paymentMethod,
        status = status,
        declineCode = declineCode,
        retryAttempt = retryAttempt,
        originalTransactionId = originalTransactionId,
        idempotencyKey = idempotencyKey,
        occurredAt = occurredAt,
    )

    companion object {
        fun from(tx: PaymentTransaction) = TransactionEntity(
            id = tx.id,
            merchantId = tx.merchantId,
            amount = tx.amount,
            currency = tx.currency,
            country = tx.country,
            acquirer = tx.acquirer,
            paymentMethod = tx.paymentMethod,
            status = tx.status,
            declineCode = tx.declineCode,
            retryAttempt = tx.retryAttempt,
            originalTransactionId = tx.originalTransactionId,
            idempotencyKey = tx.idempotencyKey,
            occurredAt = tx.occurredAt,
            createdAt = Instant.now(),
        )
    }
}
