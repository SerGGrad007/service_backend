package cinema

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive

enum class TicketStatus { ACTIVE, REFUNDED }

data class BuyTicket(
    @field:Positive val screeningId: Long,
    @field:Pattern(regexp = "[A-Z][1-9][0-9]*") val seatNumber: String,
    @field:NotBlank @field:Email val customerEmail: String,
)

data class Ticket(
    val id: Long,
    val screeningId: Long,
    val seatNumber: String,
    val customerEmail: String,
    val status: TicketStatus,
)

data class TicketPage(val items: List<Ticket>, val nextAfter: Long?)

class PageSize(val value: Int) {
    init {
        if (value !in 1..100) throw TicketError.Invalid("limit должен быть от 1 до 100.")
    }

    fun page(rows: List<Ticket>): TicketPage {
        val items = rows.take(value)
        val nextAfter = if (rows.size > value) items.last().id else null
        return TicketPage(items, nextAfter)
    }
}
