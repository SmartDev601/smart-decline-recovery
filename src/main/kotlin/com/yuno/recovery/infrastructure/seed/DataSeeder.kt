package com.yuno.recovery.infrastructure.seed

import com.yuno.recovery.application.TransactionIngestService
import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineClassification
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.DeclineCodeCatalog
import com.yuno.recovery.domain.PaymentMethod
import com.yuno.recovery.domain.PaymentTransaction
import com.yuno.recovery.domain.RetryOrchestrator
import com.yuno.recovery.domain.RetryTiming
import com.yuno.recovery.domain.TransactionStatus
import com.yuno.recovery.infrastructure.persistence.TransactionRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.CommandLineRunner
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

@Component
@Order(1)
class DataSeeder(
    private val transactionRepository: TransactionRepository,
    private val transactionIngestService: TransactionIngestService,
    private val retryOrchestrator: RetryOrchestrator,
    @Value("\${app.seed.enabled:true}") private val enabled: Boolean,
    @Value("\${app.seed.transaction-count:800}") private val firstAttemptCount: Int,
    @Value("\${app.seed.merchant-id:volta-electronics}") private val merchantId: String,
) : CommandLineRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun run(vararg args: String?) {
        if (!enabled) {
            log.info("Data seed disabled")
            return
        }
        if (transactionRepository.count() > 0) {
            log.info("Transactions already present ({}), skipping seed", transactionRepository.count())
            return
        }

        val random = Random(SEED)
        val firstAttempts = mutableListOf<PaymentTransaction>()
        repeat(firstAttemptCount) { index ->
            firstAttempts += newFirstAttempt(index, random)
        }
        firstAttempts.forEach { transactionIngestService.ingest(it) }

        val declined = firstAttempts.filter { it.status == TransactionStatus.DECLINED }
        val retryEligible = declined.filter { DeclineCodeCatalog.policyFor(it.declineCode).isSoft }
        val withRetry = retryEligible
            .shuffled(random)
            .take((retryEligible.size * 0.15).toInt().coerceAtLeast(1))

        val secondAttempts = mutableListOf<PaymentTransaction>()
        withRetry.forEach { original ->
            val attempt1 = retryAttempt(original, attempt = 1, random = random)
            transactionIngestService.ingest(attempt1)
            secondAttempts += attempt1
        }

        val stillDeclined = secondAttempts.filter { it.status == TransactionStatus.DECLINED }
        stillDeclined
            .filter { retryOrchestrator.recommend(it).shouldRetry }
            .shuffled(random)
            .take((stillDeclined.size * 0.35).toInt())
            .forEach { firstRetry ->
                transactionIngestService.ingest(retryAttempt(firstRetry, attempt = 2, random = random))
            }

        log.info(
            "Seeded {} transactions for merchant {}",
            transactionRepository.count(),
            merchantId,
        )
    }

    private fun newFirstAttempt(index: Int, random: Random): PaymentTransaction {
        val country = pickCountry(random)
        val acquirer = pickAcquirer(country, random)
        val approved = random.nextDouble() < authProbability(country, acquirer)
        val occurredAt = WINDOW_START.plus(random.nextLong(0, 7L * 24 * 60), ChronoUnit.MINUTES)
        val status = if (approved) TransactionStatus.APPROVED else TransactionStatus.DECLINED
        val declineCode = if (approved) null else pickDeclineCode(random)
        return PaymentTransaction(
            id = UUID.nameUUIDFromBytes("seed-first-$index".toByteArray()),
            merchantId = merchantId,
            amount = randomAmount(random),
            currency = "USD",
            country = country,
            acquirer = acquirer,
            paymentMethod = if (random.nextDouble() < 0.70) PaymentMethod.CREDIT else PaymentMethod.DEBIT,
            status = status,
            declineCode = declineCode,
            retryAttempt = 0,
            originalTransactionId = null,
            idempotencyKey = "seed-first-$index",
            occurredAt = occurredAt,
        )
    }

    private fun retryAttempt(previous: PaymentTransaction, attempt: Int, random: Random): PaymentTransaction {
        val recommendation = retryOrchestrator.recommend(previous)
        val acquirer = recommendation.recommendedAcquirer ?: previous.acquirer
        val classification = DeclineCodeCatalog.classify(previous.declineCode)
        val successProbability = when (classification) {
            DeclineClassification.SOFT_HIGH -> 0.35
            DeclineClassification.SOFT_MEDIUM -> 0.22
            DeclineClassification.SOFT_LOW -> 0.10
            DeclineClassification.HARD -> 0.0
        }
        val approved = random.nextDouble() < successProbability
        val delayHours = when (recommendation.timing) {
            RetryTiming.IMMEDIATE -> 0L
            RetryTiming.ONE_HOUR -> 1L
            RetryTiming.SIX_HOURS -> 6L
            RetryTiming.TWENTY_FOUR_HOURS -> 24L
            RetryTiming.DO_NOT_RETRY -> 0L
        }
        return PaymentTransaction(
            id = UUID.nameUUIDFromBytes("seed-retry-${previous.id}-$attempt".toByteArray()),
            merchantId = merchantId,
            amount = previous.amount,
            currency = previous.currency,
            country = previous.country,
            acquirer = acquirer,
            paymentMethod = previous.paymentMethod,
            status = if (approved) TransactionStatus.APPROVED else TransactionStatus.DECLINED,
            declineCode = if (approved) null else previous.declineCode,
            retryAttempt = attempt,
            originalTransactionId = previous.originalTransactionId ?: previous.id,
            idempotencyKey = "seed-retry-${previous.id}-$attempt",
            occurredAt = previous.occurredAt.plus(delayHours, ChronoUnit.HOURS),
        )
    }

    private fun pickCountry(random: Random): Country = when (random.nextInt(100)) {
        in 0 until 50 -> Country.BR
        in 50 until 80 -> Country.MX
        else -> Country.CO
    }

    private fun pickAcquirer(country: Country, random: Random): Acquirer {
        val roll = random.nextInt(100)
        return when (country) {
            Country.BR -> when {
                roll < 40 -> Acquirer.ACQUIRER_A
                roll < 75 -> Acquirer.ACQUIRER_B
                else -> Acquirer.ACQUIRER_C
            }
            Country.MX -> when {
                roll < 50 -> Acquirer.ACQUIRER_B
                roll < 75 -> Acquirer.ACQUIRER_A
                else -> Acquirer.ACQUIRER_C
            }
            Country.CO -> when {
                roll < 45 -> Acquirer.ACQUIRER_C
                roll < 75 -> Acquirer.ACQUIRER_A
                else -> Acquirer.ACQUIRER_B
            }
        }
    }

    private fun authProbability(country: Country, acquirer: Acquirer): Double = when (country) {
        Country.BR -> when (acquirer) {
            Acquirer.ACQUIRER_A -> 0.85
            Acquirer.ACQUIRER_B -> 0.78
            Acquirer.ACQUIRER_C -> 0.72
        }
        Country.MX -> when (acquirer) {
            Acquirer.ACQUIRER_A -> 0.70
            Acquirer.ACQUIRER_B -> 0.88
            Acquirer.ACQUIRER_C -> 0.75
        }
        Country.CO -> when (acquirer) {
            Acquirer.ACQUIRER_A -> 0.76
            Acquirer.ACQUIRER_B -> 0.68
            Acquirer.ACQUIRER_C -> 0.82
        }
    }

    private fun pickDeclineCode(random: Random): DeclineCode {
        val roll = random.nextInt(DECLINE_WEIGHT_TOTAL)
        var cursor = 0
        for ((code, weight) in DECLINE_WEIGHTS) {
            cursor += weight
            if (roll < cursor) return code
        }
        return DeclineCode.DO_NOT_HONOR
    }

    private fun randomAmount(random: Random): BigDecimal {
        val cents = random.nextInt(1_500, 80_001)
        return BigDecimal.valueOf(cents.toLong(), 2).setScale(2, RoundingMode.UNNECESSARY)
    }

    companion object {
        private const val SEED = 42
        private val WINDOW_START: Instant = Instant.parse("2026-08-07T00:00:00Z")

        private val DECLINE_WEIGHTS = listOf(
            DeclineCode.DO_NOT_HONOR to 25,
            DeclineCode.INSUFFICIENT_FUNDS to 20,
            DeclineCode.ISSUER_TIMEOUT to 12,
            DeclineCode.ISSUER_UNAVAILABLE to 8,
            DeclineCode.VELOCITY_EXCEEDED to 8,
            DeclineCode.SYSTEM_MALFUNCTION to 5,
            DeclineCode.EXCEEDS_WITHDRAWAL_LIMIT to 5,
            DeclineCode.REFER_TO_ISSUER to 4,
            DeclineCode.RESTRICTED_CARD to 3,
            DeclineCode.STOLEN_CARD to 3,
            DeclineCode.SUSPECTED_FRAUD to 3,
            DeclineCode.INVALID_CARD to 2,
            DeclineCode.EXPIRED_CARD to 1,
            DeclineCode.LOST_CARD to 1,
            DeclineCode.CLOSED_ACCOUNT to 1,
        )
        private val DECLINE_WEIGHT_TOTAL = DECLINE_WEIGHTS.sumOf { it.second }
    }
}
