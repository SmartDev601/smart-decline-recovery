package com.yuno.recovery.domain

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

object TransactionFixtures {
    fun declined(
        code: DeclineCode,
        acquirer: Acquirer = Acquirer.ACQUIRER_A,
        country: Country = Country.MX,
        retryAttempt: Int = 0,
        amount: String = "120.00",
        occurredAt: Instant = Instant.parse("2026-08-14T12:00:00Z"),
        id: UUID = UUID.fromString("11111111-1111-1111-1111-111111111111"),
    ) = PaymentTransaction(
        id = id,
        merchantId = "volta-electronics",
        amount = BigDecimal(amount),
        currency = "USD",
        country = country,
        acquirer = acquirer,
        paymentMethod = PaymentMethod.CREDIT,
        status = TransactionStatus.DECLINED,
        declineCode = code,
        retryAttempt = retryAttempt,
        originalTransactionId = null,
        idempotencyKey = "fix-${id}",
        occurredAt = occurredAt,
    )

    fun approved(
        acquirer: Acquirer = Acquirer.ACQUIRER_A,
        country: Country = Country.BR,
        amount: String = "50.00",
        id: UUID = UUID.fromString("22222222-2222-2222-2222-222222222222"),
    ) = PaymentTransaction(
        id = id,
        merchantId = "volta-electronics",
        amount = BigDecimal(amount),
        currency = "USD",
        country = country,
        acquirer = acquirer,
        paymentMethod = PaymentMethod.DEBIT,
        status = TransactionStatus.APPROVED,
        declineCode = null,
        retryAttempt = 0,
        originalTransactionId = null,
        idempotencyKey = "fix-${id}",
        occurredAt = Instant.parse("2026-08-14T12:00:00Z"),
    )
}
