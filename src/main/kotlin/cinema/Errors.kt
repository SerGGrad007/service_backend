package cinema

import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

sealed class TicketError(val status: Int, val code: String, val title: String, message: String) :
    RuntimeException(message) {
    class Invalid(detail: String) : TicketError(400, "invalid-request", "Некорректный запрос", detail)
    class SeatMissing : TicketError(404, "seat-not-found", "Место не найдено", "Такого места на сеансе нет.")
    class Missing(id: Long) : TicketError(404, "ticket-not-found", "Билет не найден", "Билет $id не найден.")
    class SeatSold : TicketError(409, "seat-already-sold", "Место занято", "На это место уже куплен билет.")
    class Refunded(id: Long) : TicketError(409, "ticket-already-refunded", "Билет возвращён", "Билет $id уже возвращён.")
}

data class Problem(val type: String, val title: String, val status: Int, val detail: String, val instance: String)

@RestControllerAdvice
class Errors {
    private val logger = LoggerFactory.getLogger(Errors::class.java)

    @ExceptionHandler(TicketError::class)
    fun domain(ex: TicketError, request: HttpServletRequest) =
        problem(ex.status, ex.code, ex.title, ex.message.orEmpty(), request)

    @ExceptionHandler(MethodArgumentNotValidException::class, HttpMessageNotReadableException::class)
    fun invalid(request: HttpServletRequest) =
        domain(TicketError.Invalid("Проверьте JSON, типы и обязательные поля билета."), request)

    @ExceptionHandler(Exception::class)
    fun unexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<Problem> {
        if (ex is ErrorResponse && ex.statusCode.is4xxClientError) {
            return problem(ex.statusCode.value(), "http-error", "Ошибка HTTP", ex.body.detail.orEmpty(), request)
        }
        logger.error("Ошибка обработки {}", request.requestURI, ex)
        return problem(500, "internal-error", "Внутренняя ошибка сервера", "Не удалось обработать запрос.", request)
    }

    private fun problem(status: Int, code: String, title: String, detail: String, request: HttpServletRequest) =
        ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(Problem("/problems/$code", title, status, detail, request.requestURI))
}
