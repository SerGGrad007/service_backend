package cinema

import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

@RestController
@RequestMapping("/tickets")
class TicketController(private val service: TicketService) {
    @PostMapping
    fun buy(@Valid @RequestBody request: BuyTicket): ResponseEntity<Ticket> {
        val ticket = service.buy(request)
        return ResponseEntity.created(URI.create("/tickets/${ticket.id}")).body(ticket)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable("id") id: String) = service.get(positiveId(id))

    @GetMapping
    fun list(
        @RequestParam("status", required = false) status: String?,
        @RequestParam("limit", required = false) limit: String?,
        @RequestParam("after", required = false) after: String?,
    ): TicketPage {
        val filter = status?.let { raw ->
            TicketStatus.entries.find { it.name == raw }
                ?: throw TicketError.Invalid("status должен быть ACTIVE или REFUNDED.")
        }
        val count = limit?.let { it.toIntOrNull() ?: throw TicketError.Invalid("Некорректный limit.") }
        return service.list(filter, after?.let(::positiveId), PageSize(count ?: 10))
    }

    @PostMapping("/{id}/refunds")
    fun refund(@PathVariable("id") id: String) = service.refund(positiveId(id))

    private fun positiveId(raw: String): Long = raw.toLongOrNull()?.takeIf { it > 0 }
        ?: throw TicketError.Invalid("Номер должен быть положительным целым числом.")
}
