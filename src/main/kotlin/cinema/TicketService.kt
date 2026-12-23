package cinema

import org.postgresql.util.PSQLException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TicketService(private val db: JdbcClient) {
    private val ticketMapper = RowMapper { row, _ ->
        Ticket(
            row.getLong("id"), row.getLong("screening_id"), row.getString("seat_number"),
            row.getString("customer_email"), TicketStatus.valueOf(row.getString("status")),
        )
    }

    fun buy(input: BuyTicket): Ticket {
        try {
            return db.sql("""
                INSERT INTO tickets (screening_id, seat_number, customer_email)
                VALUES (:screening, :seat, :email) RETURNING *
            """.trimIndent())
                .param("screening", input.screeningId)
                .param("seat", input.seatNumber)
                .param("email", input.customerEmail)
                .query(ticketMapper).single()
        } catch (ex: DataIntegrityViolationException) {
            val pg = ex.mostSpecificCause as? PSQLException
            throw when (pg?.serverErrorMessage?.constraint) {
                "fk_ticket_seat" -> TicketError.SeatMissing()
                "uq_active_ticket_seat" -> TicketError.SeatSold()
                else -> ex
            }
        }
    }

    fun get(id: Long): Ticket =
        db.sql("SELECT * FROM tickets WHERE id = :id")
            .param("id", id).query(ticketMapper).optional()
            .orElseThrow { TicketError.Missing(id) }

    fun list(status: TicketStatus?, after: Long?, size: PageSize): TicketPage {
        val statusClause = if (status == null) "" else "AND status = :status"
        val query = db.sql("""
            SELECT * FROM tickets WHERE id > :after $statusClause
            ORDER BY id ASC LIMIT :count
        """.trimIndent()).param("after", after ?: 0L).param("count", size.value + 1)
        if (status != null) query.param("status", status.name)
        return size.page(query.query(ticketMapper).list())
    }

    @Transactional
    fun refund(id: Long): Ticket {
        val updated = db.sql("""
            UPDATE tickets SET status = 'REFUNDED'
            WHERE id = :id AND status = 'ACTIVE' RETURNING *
        """.trimIndent()).param("id", id).query(ticketMapper).optional()
        if (updated.isPresent) return updated.get()
        get(id)
        throw TicketError.Refunded(id)
    }
}
