package ru.railway.kiosk

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class Ticket(
    val id: Int,
    val direction: String,
    val departure: String,
    val arrival: String,
    val travelDate: String,
    val travelTime: String,
    val price: Int,
    val purchasedAt: String,
)

data class PurchaseResult(
    val ok: Boolean,
    val message: String,
    val ticket: Ticket? = null,
    val change: Int = 0,
    val changeItems: Map<Int, Int> = emptyMap(),
    val inserted: Int = 0,
    val price: Int = 0,
    val refund: Int = 0,
)

data class OpResult(val ok: Boolean, val message: String)

/**
 * Локальная база SQLite. Схема и начальные данные совпадают с kiosk.db сайта.
 * При первом запуске копирует заранее подготовленную базу из assets,
 * поэтому сохраняется история продаж и остатки наличных из веб-версии.
 */
class KioskDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val appContext = context.applicationContext

    init {
        copyAssetDatabaseIfNeeded()
    }

    private fun copyAssetDatabaseIfNeeded() {
        val dbFile = appContext.getDatabasePath(DB_NAME)
        if (dbFile.exists()) return
        dbFile.parentFile?.mkdirs()
        try {
            appContext.assets.open("databases/$DB_NAME").use { input ->
                FileOutputStream(dbFile).use { output -> input.copyTo(output) }
            }
        } catch (_: IOException) {
            // Если ассета нет — SQLiteOpenHelper создаст пустую базу в onCreate().
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createSchema(db)
        seed(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Ассетная база имеет user_version = 0, поэтому здесь безопасно
        // применяем CREATE IF NOT EXISTS и INSERT OR IGNORE, не теряя данные.
        createSchema(db)
        seed(db)
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cash_inventory (
                denomination INTEGER PRIMARY KEY,
                quantity INTEGER NOT NULL CHECK(quantity >= 0)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tickets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                direction TEXT NOT NULL,
                departure TEXT NOT NULL,
                arrival TEXT NOT NULL,
                travel_date TEXT NOT NULL,
                travel_time TEXT NOT NULL,
                price INTEGER NOT NULL,
                purchased_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                ticket_id INTEGER,
                kind TEXT NOT NULL,
                amount INTEGER NOT NULL,
                created_at TEXT NOT NULL,
                FOREIGN KEY(ticket_id) REFERENCES tickets(id)
            )
            """.trimIndent()
        )
    }

    private fun seed(db: SQLiteDatabase) {
        for ((denomination, quantity) in listOf(1 to 18, 2 to 12, 5 to 8, 10 to 6, 20 to 4)) {
            db.execSQL(
                "INSERT OR IGNORE INTO cash_inventory(denomination, quantity) VALUES (?, ?)",
                arrayOf<Any>(denomination, quantity)
            )
        }
        db.execSQL("INSERT OR IGNORE INTO settings(key, value) VALUES ('paper_count', '30')")
        db.execSQL("INSERT OR IGNORE INTO settings(key, value) VALUES ('admin_password', 'admin20')")
    }

    // ---------- Настройки ----------

    fun getSetting(key: String, default: String = "0"): String =
        getSetting(readableDatabase, key, default)

    private fun getSetting(db: SQLiteDatabase, key: String, default: String): String {
        db.rawQuery("SELECT value FROM settings WHERE key=?", arrayOf(key)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else default
        }
    }

    private fun setSetting(db: SQLiteDatabase, key: String, value: String) {
        db.execSQL(
            "INSERT OR REPLACE INTO settings(key, value) VALUES (?, ?)",
            arrayOf<Any>(key, value)
        )
    }

    fun setSetting(key: String, value: String) {
        setSetting(writableDatabase, key, value)
    }

    fun paperCount(): Int = getSetting("paper_count", "0").toIntOrNull() ?: 0

    // ---------- Наличные ----------

    fun inventory(): LinkedHashMap<Int, Int> = inventory(readableDatabase)

    private fun inventory(db: SQLiteDatabase): LinkedHashMap<Int, Int> {
        val result = LinkedHashMap<Int, Int>()
        db.rawQuery(
            "SELECT denomination, quantity FROM cash_inventory ORDER BY denomination",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.getInt(0)] = cursor.getInt(1)
            }
        }
        return result
    }

    fun cashTotal(stock: Map<Int, Int> = inventory()): Int =
        stock.entries.sumOf { it.key * it.value }

    // ---------- Покупка билета ----------

    fun purchase(
        direction: String,
        departure: String,
        arrival: String,
        travelDate: String,
        travelTime: String,
        payment: List<Int>,
    ): PurchaseResult {
        val stations = KioskData.ROUTES[direction]
        if (stations == null || departure !in stations || arrival !in stations || arrival == departure) {
            return PurchaseResult(false, "Проверьте направление и пункты маршрута.")
        }
        if (travelTime !in KioskData.TIMES) {
            return PurchaseResult(false, "Выберите время отправления из списка.")
        }
        val selectedDate = try {
            LocalDate.parse(travelDate)
        } catch (_: Exception) {
            return PurchaseResult(false, "Некорректная дата поездки.")
        }
        val today = LocalDate.now()
        if (selectedDate < today || selectedDate > today.plusDays(KioskData.MAX_DAYS_AHEAD.toLong())) {
            return PurchaseResult(false, "Дата поездки должна быть в пределах ближайших 10 суток.")
        }
        if (payment.isEmpty()) {
            return PurchaseResult(false, "Внесите деньги для оплаты.")
        }
        if (payment.any { it !in KioskData.DENOMINATIONS }) {
            return PurchaseResult(false, "Автомат принимает только 1, 2, 5, 10 и 20 рублей.")
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val paper = getSetting(db, "paper_count", "0").toIntOrNull() ?: 0
            if (paper <= 0) {
                return PurchaseResult(false, "Закончилась бумага. Обратитесь к обслуживающему персоналу.")
            }

            val price = KioskData.calculatePrice(departure, arrival, direction)
            val inserted = payment.sum()
            if (inserted < price) {
                return PurchaseResult(
                    false,
                    "Введённой суммы недостаточно. Не хватает ${price - inserted} ₽.",
                    inserted = inserted,
                    price = price,
                )
            }

            val available = LinkedHashMap(inventory(db))
            for (denomination in payment) {
                available[denomination] = (available[denomination] ?: 0) + 1
            }
            val changeAmount = inserted - price
            val change = KioskData.findChange(changeAmount, available)
                ?: return PurchaseResult(
                    false,
                    "Невозможно выдать сдачу. Внесённые деньги возвращены.",
                    refund = inserted,
                    inserted = inserted,
                    price = price,
                )

            val purchasedAt = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))

            val ticketValues = ContentValues().apply {
                put("direction", direction)
                put("departure", departure)
                put("arrival", arrival)
                put("travel_date", travelDate)
                put("travel_time", travelTime)
                put("price", price)
                put("purchased_at", purchasedAt)
            }
            val ticketId = db.insertOrThrow("tickets", null, ticketValues).toInt()

            for (denomination in payment) {
                db.execSQL(
                    "UPDATE cash_inventory SET quantity=quantity+1 WHERE denomination=?",
                    arrayOf<Any>(denomination)
                )
            }
            for ((denomination, quantity) in change) {
                if (quantity > 0) {
                    db.execSQL(
                        "UPDATE cash_inventory SET quantity=quantity-? WHERE denomination=?",
                        arrayOf<Any>(quantity, denomination)
                    )
                }
            }

            setSetting(db, "paper_count", (paper - 1).toString())
            db.execSQL(
                "INSERT INTO transactions(ticket_id, kind, amount, created_at) VALUES(?, ?, ?, ?)",
                arrayOf<Any>(ticketId, "sale", price, purchasedAt)
            )

            db.setTransactionSuccessful()
            return PurchaseResult(
                ok = true,
                message = "Билет успешно напечатан. Заберите билет и сдачу.",
                ticket = Ticket(
                    id = ticketId,
                    direction = direction,
                    departure = departure,
                    arrival = arrival,
                    travelDate = travelDate,
                    travelTime = travelTime,
                    price = price,
                    purchasedAt = purchasedAt,
                ),
                change = changeAmount,
                changeItems = change,
                inserted = inserted,
                price = price,
            )
        } finally {
            db.endTransaction()
        }
    }

    // ---------- Билеты ----------

    fun todayTickets(): List<Ticket> {
        val today = LocalDate.now().toString()
        return queryTickets(
            "SELECT * FROM tickets WHERE substr(purchased_at,1,10)=? ORDER BY purchased_at DESC",
            arrayOf(today)
        )
    }

    fun allTickets(): List<Ticket> =
        queryTickets("SELECT * FROM tickets ORDER BY purchased_at DESC", null)

    private fun queryTickets(sql: String, args: Array<String>?): List<Ticket> {
        val result = ArrayList<Ticket>()
        readableDatabase.rawQuery(sql, args).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow("id")
            val directionIdx = cursor.getColumnIndexOrThrow("direction")
            val departureIdx = cursor.getColumnIndexOrThrow("departure")
            val arrivalIdx = cursor.getColumnIndexOrThrow("arrival")
            val travelDateIdx = cursor.getColumnIndexOrThrow("travel_date")
            val travelTimeIdx = cursor.getColumnIndexOrThrow("travel_time")
            val priceIdx = cursor.getColumnIndexOrThrow("price")
            val purchasedAtIdx = cursor.getColumnIndexOrThrow("purchased_at")
            while (cursor.moveToNext()) {
                result.add(
                    Ticket(
                        id = cursor.getInt(idIdx),
                        direction = cursor.getString(directionIdx),
                        departure = cursor.getString(departureIdx),
                        arrival = cursor.getString(arrivalIdx),
                        travelDate = cursor.getString(travelDateIdx),
                        travelTime = cursor.getString(travelTimeIdx),
                        price = cursor.getInt(priceIdx),
                        purchasedAt = cursor.getString(purchasedAtIdx),
                    )
                )
            }
        }
        return result
    }

    fun buildCsv(): String {
        val sb = StringBuilder("\uFEFF")
        sb.append("ID;Направление;Отправление;Прибытие;Дата поездки;Время;Стоимость;Время покупки\r\n")
        for (t in allTickets()) {
            val fields = listOf(
                t.id.toString(),
                t.direction,
                t.departure,
                t.arrival,
                t.travelDate,
                t.travelTime,
                t.price.toString(),
                t.purchasedAt,
            )
            sb.append(fields.joinToString(";") { escapeCsv(it) }).append("\r\n")
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        if (value.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }

    // ---------- Администрирование ----------

    fun checkAdminPassword(password: String): Boolean =
        password == getSetting("admin_password", "admin20")

    fun cashOperation(denomination: Int, quantity: Int?, action: String): OpResult {
        if (denomination !in KioskData.DENOMINATIONS || quantity == null || quantity < 1 || quantity > 500) {
            return OpResult(false, "Проверьте номинал и количество (от 1 до 500).")
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val current = inventory(db)[denomination] ?: 0
            if (action == "remove" && current < quantity) {
                return OpResult(false, "В ящике недостаточно денежных знаков выбранного номинала.")
            }
            val delta = if (action == "add") quantity else -quantity
            db.execSQL(
                "UPDATE cash_inventory SET quantity=quantity+? WHERE denomination=?",
                arrayOf<Any>(delta, denomination)
            )
            db.setTransactionSuccessful()
            return OpResult(true, "Операция выполнена: $quantity шт. номиналом $denomination ₽.")
        } finally {
            db.endTransaction()
        }
    }

    fun updatePaper(count: Int?): OpResult {
        if (count == null || count < 0 || count > 1000) {
            return OpResult(false, "Количество бумаги должно быть от 0 до 1000.")
        }
        setSetting("paper_count", count.toString())
        return OpResult(true, "Запас бумаги обновлён.")
    }

    fun changePassword(newPassword: String): OpResult {
        if (newPassword.length < 6) {
            return OpResult(false, "Новый пароль должен содержать минимум 6 символов.")
        }
        setSetting("admin_password", newPassword)
        return OpResult(true, "Пароль администратора изменён.")
    }

    companion object {
        const val DB_NAME = "kiosk.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: KioskDb? = null

        fun getInstance(context: Context): KioskDb =
            instance ?: synchronized(this) {
                instance ?: KioskDb(context).also { instance = it }
            }
    }
}
