package ru.railway.kiosk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KioskDataTest {

    @Test
    fun priceDependsOnNumberOfSegments() {
        assertEquals(35, KioskData.calculatePrice("Центральная", "Лесная", "Северное"))
        assertEquals(50, KioskData.calculatePrice("Центральная", "Озёрная", "Северное"))
        assertEquals(65, KioskData.calculatePrice("Центральная", "Сосновка", "Северное"))
        assertEquals(35, KioskData.calculatePrice("Сосновка", "Озёрная", "Северное"))
        assertEquals(50, KioskData.calculatePrice("Центральная", "Аэропорт", "Восточное"))
    }

    @Test
    fun changeUsesFewestCoinsAndRespectsStock() {
        val stock = mapOf(1 to 18, 2 to 12, 5 to 8, 10 to 6, 20 to 4)
        assertEquals(emptyMap<Int, Int>(), KioskData.findChange(0, stock))
        assertEquals(mapOf(2 to 1, 1 to 1), KioskData.findChange(3, stock))
        assertEquals(mapOf(2 to 2), KioskData.findChange(4, stock))
        assertEquals(mapOf(5 to 1, 1 to 1), KioskData.findChange(6, stock))
        assertEquals(mapOf(5 to 1, 2 to 1), KioskData.findChange(7, stock))
        assertEquals(mapOf(10 to 1, 5 to 1, 2 to 1, 1 to 1), KioskData.findChange(18, stock))
    }

    @Test
    fun changeReturnsNullWhenImpossible() {
        assertNull(KioskData.findChange(3, mapOf(1 to 2, 2 to 0)))
        assertNull(KioskData.findChange(6, mapOf(5 to 1, 2 to 0, 1 to 0)))
        assertNull(KioskData.findChange(6, mapOf(5 to 1, 2 to 1, 1 to 0)))
        assertEquals(mapOf(5 to 1, 2 to 1), KioskData.findChange(7, mapOf(5 to 1, 2 to 1, 1 to 0)))
        assertNull(KioskData.findChange(-1, mapOf(1 to 10)))
    }

    @Test
    fun moneyFormatting() {
        assertEquals("0 ₽", KioskData.money(0))
        assertEquals("65 ₽", KioskData.money(65))
        assertTrue(KioskData.money(1500).endsWith(" ₽"))
    }
}
