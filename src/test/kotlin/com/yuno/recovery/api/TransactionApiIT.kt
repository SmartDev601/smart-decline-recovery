package com.yuno.recovery.api

import com.fasterxml.jackson.databind.ObjectMapper
import org.hamcrest.Matchers.greaterThanOrEqualTo
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.util.UUID

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class TransactionApiIT @Autowired constructor(
    private val mockMvc: MockMvc,
    private val objectMapper: ObjectMapper,
) {

    @Test
    fun `ingest declined transaction then fetch recommendation and metrics`() {
        val idempotencyKey = "it-${UUID.randomUUID()}"
        val body = mapOf(
            "amount" to 199.90,
            "country" to "MX",
            "acquirer" to "ACQUIRER_A",
            "paymentMethod" to "CREDIT",
            "status" to "DECLINED",
            "declineCode" to "ISSUER_TIMEOUT",
            "idempotencyKey" to idempotencyKey,
            "merchantId" to "volta-electronics",
            "currency" to "USD",
        )

        val created = mockMvc.post("/api/v1/transactions") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(body)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.transaction.status") { value("DECLINED") }
            jsonPath("$.recommendation.shouldRetry") { value(true) }
            jsonPath("$.recommendation.timing") { value("IMMEDIATE") }
            jsonPath("$.recommendation.routing") { value("ALTERNATE_ACQUIRER") }
            jsonPath("$.recommendation.classification") { value("SOFT_HIGH") }
            jsonPath("$.recommendation.recommendedAcquirer") { exists() }
        }.andReturn()

        val txId = objectMapper.readTree(created.response.contentAsString)
            .path("transaction").path("id").asText()

        mockMvc.get("/api/v1/retries/transactions/$txId")
            .andExpect {
                status { isOk() }
                jsonPath("$.recommendation.shouldRetry") { value(true) }
                jsonPath("$.recommendation.timing") { value("IMMEDIATE") }
            }

        mockMvc.get("/api/v1/metrics")
            .andExpect {
                status { isOk() }
                jsonPath("$.declined") { value(greaterThanOrEqualTo(1)) }
                jsonPath("$.softDeclines") { value(greaterThanOrEqualTo(1)) }
                jsonPath("$.potentialRecoveryCount") { value(greaterThanOrEqualTo(1)) }
            }

        mockMvc.get("/api/v1/analysis/classifications")
            .andExpect {
                status { isOk() }
                jsonPath("$.totalDeclines") { value(greaterThanOrEqualTo(1)) }
            }

        mockMvc.post("/api/v1/transactions") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(body)
        }.andExpect {
            status { isConflict() }
        }
    }

    @Test
    fun `recommend endpoint differentiates hard and soft decline strategies`() {
        mockMvc.post("/api/v1/retries/recommend") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "amount" to 75.00,
                    "country" to "BR",
                    "acquirer" to "ACQUIRER_B",
                    "declineCode" to "STOLEN_CARD",
                ),
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.shouldRetry") { value(false) }
            jsonPath("$.timing") { value("DO_NOT_RETRY") }
            jsonPath("$.classification") { value("HARD") }
        }

        mockMvc.post("/api/v1/retries/recommend") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "amount" to 75.00,
                    "country" to "BR",
                    "acquirer" to "ACQUIRER_B",
                    "declineCode" to "INSUFFICIENT_FUNDS",
                ),
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.shouldRetry") { value(true) }
            jsonPath("$.timing") { value("SIX_HOURS") }
            jsonPath("$.routing") { value("SAME_ACQUIRER") }
            jsonPath("$.recommendedAcquirer") { value("ACQUIRER_B") }
        }
    }

    companion object {
        @Container
        @JvmField
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")

        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
