package com.yuno.recovery.api

import com.yuno.recovery.application.TransactionIngestService
import com.yuno.recovery.domain.Acquirer
import com.yuno.recovery.domain.Country
import com.yuno.recovery.domain.DeclineCode
import com.yuno.recovery.domain.TransactionStatus
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Ingest and query payment transaction events")
class TransactionController(
    private val transactionIngestService: TransactionIngestService,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a transaction event (approved or declined)")
    fun ingest(@Valid @RequestBody request: IngestTransactionRequest): IngestTransactionResponse =
        IngestTransactionResponse.from(transactionIngestService.ingest(request.toDomain()))

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a batch of transaction events")
    fun ingestBulk(@Valid @RequestBody request: BulkIngestRequest): BulkIngestResponse {
        val results = transactionIngestService.ingestBulk(request.transactions.map { it.toDomain() })
        return BulkIngestResponse.from(results)
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a transaction by id")
    fun get(@PathVariable id: UUID): TransactionResponse =
        TransactionResponse.from(transactionIngestService.get(id))

    @GetMapping
    @Operation(summary = "List transactions with optional filters and pagination")
    fun list(
        @RequestParam(required = false) country: Country?,
        @RequestParam(required = false) acquirer: Acquirer?,
        @RequestParam(required = false) status: TransactionStatus?,
        @RequestParam(required = false) declineCode: DeclineCode?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): PageResponse<TransactionResponse> {
        val pageable = PageRequest.of(page, size.coerceIn(1, 100), Sort.by(Sort.Direction.DESC, "occurredAt"))
        val result = transactionIngestService.list(country, acquirer, status, declineCode, pageable)
        return PageResponse.from(result, TransactionResponse::from)
    }
}
