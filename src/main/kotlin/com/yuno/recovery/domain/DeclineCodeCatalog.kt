package com.yuno.recovery.domain

/**
 * Single source of truth for decline classification and retry policy.
 *
 * Unknown / missing codes default to HARD / do-not-retry — the safe default
 * for payment retries (avoids fraud-alert loops and wasted acquirer calls).
 */
object DeclineCodeCatalog {

    private val hard = RetryPolicy(
        classification = DeclineClassification.HARD,
        timing = RetryTiming.DO_NOT_RETRY,
        routing = RetryRouting.NONE,
        maxAttempts = 0,
        description = "Permanent failure. Retrying wastes resources and can trigger fraud alerts.",
    )

    private val policies: Map<DeclineCode, RetryPolicy> = mapOf(
        DeclineCode.STOLEN_CARD to hard.copy(
            description = "Card reported stolen. Never retry.",
        ),
        DeclineCode.LOST_CARD to hard.copy(
            description = "Card reported lost. Never retry.",
        ),
        DeclineCode.CLOSED_ACCOUNT to hard.copy(
            description = "Issuer account is closed. Never retry.",
        ),
        DeclineCode.INVALID_CARD to hard.copy(
            description = "PAN failed issuer validation. Never retry with the same credentials.",
        ),
        DeclineCode.SUSPECTED_FRAUD to hard.copy(
            description = "Issuer or acquirer fraud rule blocked the payment. Never retry.",
        ),
        DeclineCode.EXPIRED_CARD to hard.copy(
            description = "Card is expired. Never retry until the customer updates credentials.",
        ),
        DeclineCode.ISSUER_TIMEOUT to RetryPolicy(
            classification = DeclineClassification.SOFT_HIGH,
            timing = RetryTiming.IMMEDIATE,
            routing = RetryRouting.ALTERNATE_ACQUIRER,
            maxAttempts = 3,
            description = "Temporary issuer/network timeout. Retry immediately on an alternate acquirer.",
        ),
        DeclineCode.ISSUER_UNAVAILABLE to RetryPolicy(
            classification = DeclineClassification.SOFT_HIGH,
            timing = RetryTiming.ONE_HOUR,
            routing = RetryRouting.ALTERNATE_ACQUIRER,
            maxAttempts = 3,
            description = "Issuer host down or in maintenance. Wait one hour, then retry on an alternate acquirer.",
        ),
        DeclineCode.SYSTEM_MALFUNCTION to RetryPolicy(
            classification = DeclineClassification.SOFT_HIGH,
            timing = RetryTiming.IMMEDIATE,
            routing = RetryRouting.ALTERNATE_ACQUIRER,
            maxAttempts = 3,
            description = "Acquirer/issuer processing error. Retry immediately on an alternate acquirer.",
        ),
        DeclineCode.INSUFFICIENT_FUNDS to RetryPolicy(
            classification = DeclineClassification.SOFT_MEDIUM,
            timing = RetryTiming.SIX_HOURS,
            routing = RetryRouting.SAME_ACQUIRER,
            maxAttempts = 2,
            description = "Customer may fund the account. Wait six hours; keep the same acquirer.",
        ),
        DeclineCode.DO_NOT_HONOR to RetryPolicy(
            classification = DeclineClassification.SOFT_MEDIUM,
            timing = RetryTiming.ONE_HOUR,
            routing = RetryRouting.ALTERNATE_ACQUIRER,
            maxAttempts = 2,
            description = "Vague issuer response (ISO 05). Often routing-sensitive; wait one hour and switch acquirer.",
        ),
        DeclineCode.VELOCITY_EXCEEDED to RetryPolicy(
            classification = DeclineClassification.SOFT_MEDIUM,
            timing = RetryTiming.TWENTY_FOUR_HOURS,
            routing = RetryRouting.SAME_ACQUIRER,
            maxAttempts = 2,
            description = "Too many attempts in a short window. Wait 24 hours on the same acquirer.",
        ),
        DeclineCode.EXCEEDS_WITHDRAWAL_LIMIT to RetryPolicy(
            classification = DeclineClassification.SOFT_MEDIUM,
            timing = RetryTiming.TWENTY_FOUR_HOURS,
            routing = RetryRouting.SAME_ACQUIRER,
            maxAttempts = 2,
            description = "Daily/period limit hit. Wait 24 hours; keep the same acquirer.",
        ),
        DeclineCode.REFER_TO_ISSUER to RetryPolicy(
            classification = DeclineClassification.SOFT_LOW,
            timing = RetryTiming.TWENTY_FOUR_HOURS,
            routing = RetryRouting.ALTERNATE_ACQUIRER,
            maxAttempts = 1,
            description = "Issuer wants a referral. Low probability; optional 24h retry on an alternate acquirer.",
        ),
        DeclineCode.RESTRICTED_CARD to RetryPolicy(
            classification = DeclineClassification.SOFT_LOW,
            timing = RetryTiming.TWENTY_FOUR_HOURS,
            routing = RetryRouting.SAME_ACQUIRER,
            maxAttempts = 1,
            description = "Card has usage restrictions. Optional 24h retry; do not switch rails aggressively.",
        ),
    )

    private val unknown = hard.copy(
        description = "Unrecognized decline code. Default to hard decline (do not retry).",
    )

    fun policyFor(code: DeclineCode?): RetryPolicy =
        if (code == null) unknown else policies[code] ?: unknown

    fun classify(code: DeclineCode?): DeclineClassification = policyFor(code).classification

    fun allPolicies(): Map<DeclineCode, RetryPolicy> = policies
}
