package com.mealfit.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MoneyFormatTest {

    @Test
    fun `formats USD with US grouping`() {
        assertEquals("$1.50", formatMoney(1.5, "USD", Locale.US))
    }

    @Test
    fun `currency is independent of the locale`() {
        val formatted = formatMoney(1.5, "EUR", Locale.GERMANY)

        assertTrue(formatted.contains("€"))
        assertTrue(formatted.contains("1,50"))
    }
}
