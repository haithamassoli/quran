package com.haithamassoli.aywabayan.data.network

import io.ktor.http.HttpHeaders
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.headersOf
import io.ktor.util.date.GMTDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** The phone's clock says ten. */
class RetryAfterTest {
    private val phone: GMTDate = "Mon, 01 Jun 2026 10:00:00 GMT".fromHttpToGmtDate()

    private fun wait(
        retryAfter: String,
        server: String? = null,
    ): Duration {
        val said = listOf(HttpHeaders.RetryAfter to listOf(retryAfter))
        val date = listOfNotNull(server?.let { HttpHeaders.Date to listOf(it) })
        return headersOf(*(said + date).toTypedArray()).retryAfter { phone }
    }

    @Test
    fun aServerSaysHowLongToWaitInSecondsOrWithADate() {
        assertEquals(30.seconds, wait("30"))
        assertEquals(90.seconds, wait("Mon, 01 Jun 2026 10:01:30 GMT"))
        assertEquals(1.hours, wait("Mon, 01 Jun 2026 11:00:00 GMT"))
        assertEquals(Duration.ZERO, wait("Mon, 01 Jun 2026 09:00:00 GMT"))
        assertEquals(Duration.ZERO, wait("soon"))
    }

    @Test
    fun aDateIsMeasuredByTheClockOfTheServer() {
        val server = "Mon, 01 Jun 2026 13:00:00 GMT"
        assertEquals(20.seconds, wait("Mon, 01 Jun 2026 13:00:20 GMT", server))
        assertEquals(Duration.ZERO, wait("Mon, 01 Jun 2026 12:59:00 GMT", server))
        assertEquals(20.seconds, wait("Mon, 01 Jun 2026 10:00:20 GMT", server = "today"))
    }
}
