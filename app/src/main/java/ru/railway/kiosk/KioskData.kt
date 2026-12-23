package ru.railway.kiosk

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Справочные данные и расчётные алгоритмы билетного автомата.
 * Полностью повторяют серверную логику веб-версии (app.py).
 */
object KioskData {
    val DENOMINATIONS = listOf(1, 2, 5, 10, 20)

    val ROUTES: LinkedHashMap<String, List<String>> = linkedMapOf(
        "Северное" to listOf("Центральная", "Лесная", "Озёрная", "Сосновка"),
        "Южное" to listOf("Центральная", "Южная", "Садовая", "Речная"),
        "Западное" to listOf("Центральная", "Западная", "Новая", "Промышленная"),
        "Восточное" to listOf("Центральная", "Восточная", "Аэропорт", "Дачная"),
    )

    val TIMES = listOf("06:40", "08:15", "10:30", "13:05", "16:20", "18:45", "21:10")

    const val MAX_DAYS_AHEAD = 10

    fun calculatePrice(departure: String, arrival: String, direction: String): Int {
        val stations = ROUTES[direction] ?: return 0
        val distance = abs(stations.indexOf(arrival) - stations.indexOf(departure))
        return maxOf(5, 20 + distance * 15)
    }

    /**
     * Подбирает точную сдачу с учётом ограниченного количества каждого номинала.
     * Тот же динамический алгоритм, что и в find_change() на сайте.
     */
    fun findChange(amount: Int, stock: Map<Int, Int>): Map<Int, Int>? {
        if (amount < 0) return null
        val dp = arrayOfNulls<Map<Int, Int>>(amount + 1)
        dp[0] = emptyMap()
        for (value in 1..amount) {
            for (denomination in DENOMINATIONS.sortedDescending()) {
                val previous = value - denomination
                if (previous < 0) continue
                val prev = dp[previous] ?: continue
                val used = prev[denomination] ?: 0
                if (used >= (stock[denomination] ?: 0)) continue
                val candidate = HashMap(prev)
                candidate[denomination] = used + 1
                val current = dp[value]
                if (current == null || candidate.values.sum() < current.values.sum()) {
                    dp[value] = candidate
                }
            }
        }
        return dp[amount]
    }

    fun money(value: Int): String =
        "${NumberFormat.getIntegerInstance(Locale("ru", "RU")).format(value)} ₽"

    fun formatMoneyWithSign(value: Int): String = money(value)
}
