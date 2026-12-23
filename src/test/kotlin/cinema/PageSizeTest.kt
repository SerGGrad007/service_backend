package cinema

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PageSizeTest {
    private fun ticket(id: Long) = Ticket(id, 1, "A$id", "a@example.com", TicketStatus.ACTIVE)

    @Test
    fun `extra row yields cursor of last delivered ticket`() {
        val page = PageSize(2).page(listOf(ticket(4), ticket(8), ticket(15)))
        assertEquals(listOf(4L, 8L), page.items.map { it.id })
        assertEquals(8L, page.nextAfter)
    }

    @Test
    fun `full last page has no next cursor`() {
        val rows = listOf(ticket(4), ticket(8))
        assertEquals(TicketPage(rows, null), PageSize(2).page(rows))
    }

    @Test
    fun `page size outside accepted range is rejected`() {
        for (invalid in listOf(0, 101)) {
            assertThrows(TicketError.Invalid::class.java) { PageSize(invalid) }
        }
    }
}
