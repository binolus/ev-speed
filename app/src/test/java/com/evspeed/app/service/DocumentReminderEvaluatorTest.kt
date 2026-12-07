package com.evspeed.app.service

import com.evspeed.app.data.BikeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentReminderEvaluatorTest {

    private val dayMs = 86_400_000L
    private val now = 1_700_000_000_000L

    @Test
    fun evaluateExpiry_nullReturnsNull() {
        assertNull(DocumentReminderEvaluator.evaluateExpiry(DocumentType.STNK_ANNUAL, null, now))
    }

    @Test
    fun evaluateExpiry_classifiesOkDueSoonAndExpired() {
        val ok = DocumentReminderEvaluator.evaluateExpiry(
            DocumentType.STNK_ANNUAL,
            now + 45 * dayMs,
            now
        )!!
        assertEquals(DocUrgency.OK, ok.urgency)
        assertEquals(45L, ok.remainingDays)

        val dueSoon = DocumentReminderEvaluator.evaluateExpiry(
            DocumentType.PLATE_5YEAR,
            now + 10 * dayMs,
            now
        )!!
        assertEquals(DocUrgency.DUE_SOON, dueSoon.urgency)
        assertEquals(10L, dueSoon.remainingDays)

        val boundaryZero = DocumentReminderEvaluator.evaluateExpiry(
            DocumentType.SIM_LICENSE,
            now,
            now
        )!!
        assertEquals(DocUrgency.DUE_SOON, boundaryZero.urgency)
        assertEquals(0L, boundaryZero.remainingDays)

        val expired = DocumentReminderEvaluator.evaluateExpiry(
            DocumentType.STNK_ANNUAL,
            now - 3 * dayMs,
            now
        )!!
        assertEquals(DocUrgency.EXPIRED, expired.urgency)
        assertEquals(-4L, expired.remainingDays)
    }

    @Test
    fun evaluateBikeDocuments_returnsOnlyConfiguredDocuments() {
        val bike = BikeEntity(
            id = 1L,
            name = "Alva Cervo",
            stnkExpiryMillis = now + 20 * dayMs,
            plateExpiryMillis = null,
            simExpiryMillis = now - 1 * dayMs
        )
        val statuses = DocumentReminderEvaluator.evaluateBikeDocuments(bike, now)
        assertEquals(2, statuses.size)
        assertEquals(DocumentType.STNK_ANNUAL, statuses[0].type)
        assertEquals(DocUrgency.DUE_SOON, statuses[0].urgency)
        assertEquals(DocumentType.SIM_LICENSE, statuses[1].type)
        assertEquals(DocUrgency.EXPIRED, statuses[1].urgency)
    }
}
