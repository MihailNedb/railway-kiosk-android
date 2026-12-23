package ru.railway.kiosk

import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class AdminFragment : Fragment(R.layout.fragment_admin) {

    private lateinit var db: KioskDb

    private lateinit var scroll: NestedScrollView
    private lateinit var adminSubtitle: TextView
    private lateinit var overviewTickets: TextView
    private lateinit var overviewRevenue: TextView
    private lateinit var overviewCash: TextView
    private lateinit var overviewEquipment: TextView
    private lateinit var ticketsTable: LinearLayout
    private lateinit var cashTable: LinearLayout
    private lateinit var selectCashDenomination: TextView
    private lateinit var inputCashQuantity: EditText
    private lateinit var cashFeedback: TextView
    private lateinit var equipmentPaper: TextView
    private lateinit var equipmentState: TextView
    private lateinit var equipmentPrint: TextView
    private lateinit var inputPaperCount: EditText
    private lateinit var equipmentFeedback: TextView
    private lateinit var inputNewPassword: EditText
    private lateinit var passwordFeedback: TextView

    private lateinit var sectionOverview: View
    private lateinit var sectionReports: View
    private lateinit var sectionCash: View
    private lateinit var sectionEquipment: View
    private lateinit var sectionSecurity: View
    private val navViews = LinkedHashMap<String, TextView>()

    private var cashDenomination = 1

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) saveCsv(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = KioskDb.getInstance(requireContext())

        scroll = view.findViewById(R.id.adminScroll)
        adminSubtitle = view.findViewById(R.id.adminSubtitle)
        overviewTickets = view.findViewById(R.id.overviewTickets)
        overviewRevenue = view.findViewById(R.id.overviewRevenue)
        overviewCash = view.findViewById(R.id.overviewCash)
        overviewEquipment = view.findViewById(R.id.overviewEquipment)
        ticketsTable = view.findViewById(R.id.ticketsTable)
        cashTable = view.findViewById(R.id.cashTable)
        selectCashDenomination = view.findViewById(R.id.selectCashDenomination)
        inputCashQuantity = view.findViewById(R.id.inputCashQuantity)
        cashFeedback = view.findViewById(R.id.cashFeedback)
        equipmentPaper = view.findViewById(R.id.equipmentPaper)
        equipmentState = view.findViewById(R.id.equipmentState)
        equipmentPrint = view.findViewById(R.id.equipmentPrint)
        inputPaperCount = view.findViewById(R.id.inputPaperCount)
        equipmentFeedback = view.findViewById(R.id.equipmentFeedback)
        inputNewPassword = view.findViewById(R.id.inputNewPassword)
        passwordFeedback = view.findViewById(R.id.passwordFeedback)

        sectionOverview = view.findViewById(R.id.sectionOverview)
        sectionReports = view.findViewById(R.id.sectionReports)
        sectionCash = view.findViewById(R.id.sectionCash)
        sectionEquipment = view.findViewById(R.id.sectionEquipment)
        sectionSecurity = view.findViewById(R.id.sectionSecurity)
        navViews["overview"] = view.findViewById(R.id.navOverview)
        navViews["reports"] = view.findViewById(R.id.navReports)
        navViews["cash"] = view.findViewById(R.id.navCash)
        navViews["equipment"] = view.findViewById(R.id.navEquipment)
        navViews["security"] = view.findViewById(R.id.navSecurity)

        adminSubtitle.text = "Мониторинг терминала, продажи и техническое обслуживание · ${
            LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        }"

        setupCashForm(view)
        setupEquipmentForm(view)
        setupSecurityForm(view)
        setupNavigation(view)

        renderAll()
        setActiveNav("overview")
    }

    // ==================== ОТРИСОВКА ====================

    private fun renderAll() {
        val tickets = db.todayTickets()
        val total = tickets.sumOf { it.price }
        val stock = db.inventory()
        val cashTotal = db.cashTotal(stock)
        val paper = db.paperCount()

        overviewTickets.text = tickets.size.toString()
        overviewRevenue.text = "$total ₽"
        overviewCash.text = "$cashTotal ₽"
        overviewEquipment.text = buildString {
            append("Принтер: ")
            append(if (paper > 0) "готов к работе" else "требуется заправка")
            append("\nБумага: $paper листов")
            append("\nДенежный модуль: учёт активен")
            append("\nБаза данных: SQLite · подключена")
        }

        equipmentPaper.text = paper.toString()
        equipmentState.text = when {
            paper == 0 -> "Стоп"
            paper < 10 -> "Внимание"
            else -> "Норма"
        }
        equipmentPrint.text = if (paper > 0) "Активна" else "Недоступна"
        inputPaperCount.setText(paper.toString())

        when {
            paper == 0 -> equipmentFeedback.setFeedback(
                "Внимание: бумага закончилась. Продажа билетов заблокирована.",
                FeedbackType.ERROR
            )
            paper < 10 -> equipmentFeedback.setFeedback(
                "Запас бумаги заканчивается. Требуется обслуживание.",
                FeedbackType.WARNING
            )
            else -> equipmentFeedback.setFeedback(
                "Запас бумаги в норме. Принтер готов к работе.",
                FeedbackType.SUCCESS
            )
        }

        renderTicketsTable(tickets)
        renderCashTable(stock)
    }

    private fun cell(
        text: String,
        widthDp: Int,
        color: Int,
        sizeSp: Float,
        bold: Boolean = false,
        gravity: Int = Gravity.START,
        letterSpacing: Float = 0f,
    ): TextView {
        val ctx = requireContext()
        val tv = TextView(ctx)
        tv.layoutParams = LinearLayout.LayoutParams(ctx.dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT)
        tv.text = text
        tv.setTextSize(sizeSp)
        tv.setTextColor(color)
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        tv.gravity = gravity
        tv.letterSpacing = letterSpacing
        tv.setPadding(ctx.dp(7), ctx.dp(11), ctx.dp(7), ctx.dp(11))
        return tv
    }

    private fun divider(): View {
        val ctx = requireContext()
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(1))
        v.setBackgroundColor(ContextCompat.getColor(ctx, R.color.table_line))
        return v
    }

    private fun addTableRow(container: LinearLayout, row: View) {
        val ctx = requireContext()
        val wrapper = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        wrapper.addView(row)
        wrapper.addView(divider())
        container.addView(wrapper)
    }

    private fun renderTicketsTable(tickets: List<Ticket>) {
        val ctx = requireContext()
        val headerColor = ContextCompat.getColor(ctx, R.color.table_header)
        val cellColor = ContextCompat.getColor(ctx, R.color.table_cell)
        ticketsTable.removeAllViews()

        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(cell("ВРЕМЯ ПОКУПКИ", 100, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("МАРШРУТ", 196, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("ДАТА ПОЕЗДКИ", 104, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("ВРЕМЯ", 66, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("СТОИМОСТЬ", 86, headerColor, 8f, true, Gravity.END, 0.06f))
        addTableRow(ticketsTable, header)

        if (tickets.isEmpty()) {
            val empty = TextView(ctx).apply {
                text = "Сегодня билеты ещё не продавались."
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(Color.parseColor("#8da5b7"))
                gravity = Gravity.CENTER
                setPadding(ctx.dp(16), ctx.dp(22), ctx.dp(16), ctx.dp(22))
            }
            ticketsTable.addView(empty, LinearLayout.LayoutParams(ctx.dp(552), ViewGroup.LayoutParams.WRAP_CONTENT))
            return
        }

        for (ticket in tickets) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            val time = if (ticket.purchasedAt.length >= 16) ticket.purchasedAt.substring(11, 16) else ticket.purchasedAt
            row.addView(cell(time, 100, cellColor, 11f))
            row.addView(cell("${ticket.departure} → ${ticket.arrival}", 196, cellColor, 11f))
            row.addView(cell(ticket.travelDate, 104, cellColor, 11f))
            row.addView(cell(ticket.travelTime, 66, cellColor, 11f))
            row.addView(cell("${ticket.price} ₽", 86, cellColor, 11f, true, Gravity.END))
            addTableRow(ticketsTable, row)
        }
    }

    private fun renderCashTable(stock: Map<Int, Int>) {
        val ctx = requireContext()
        val headerColor = ContextCompat.getColor(ctx, R.color.table_header)
        val cellColor = ContextCompat.getColor(ctx, R.color.table_cell)
        cashTable.removeAllViews()

        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(cell("ТИП", 82, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("НОМИНАЛ", 86, headerColor, 8f, true, letterSpacing = 0.06f))
        header.addView(cell("КОЛИЧЕСТВО", 104, headerColor, 8f, true, Gravity.END, 0.06f))
        header.addView(cell("СУММА", 92, headerColor, 8f, true, Gravity.END, 0.06f))
        addTableRow(cashTable, header)

        for (n in KioskData.DENOMINATIONS) {
            val quantity = stock[n] ?: 0
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(cell(if (n <= 2) "Монета" else "Купюра", 82, cellColor, 11f))
            row.addView(cell("$n ₽", 86, cellColor, 11f))
            row.addView(cell(quantity.toString(), 104, cellColor, 11f, gravity = Gravity.END))
            row.addView(cell("${n * quantity} ₽", 92, cellColor, 11f, true, Gravity.END))
            addTableRow(cashTable, row)
        }
    }

    // ==================== ФОРМЫ ====================

    private fun setupCashForm(view: View) {
        selectCashDenomination.setSelectState("1 ₽", "1 ₽", true)
        selectCashDenomination.setOnClickListener {
            showChoiceDialog(
                "Номинал",
                KioskData.DENOMINATIONS,
                { "$it ₽" },
                cashDenomination
            ) { picked ->
                cashDenomination = picked
                selectCashDenomination.setSelectState("$picked ₽", "1 ₽", true)
            }
        }

        view.findViewById<AppCompatButton>(R.id.btnCashAdd).setOnClickListener { performCash("add") }
        view.findViewById<AppCompatButton>(R.id.btnCashRemove).setOnClickListener { performCash("remove") }
    }

    private fun performCash(action: String) {
        val quantity = inputCashQuantity.text.toString().trim().toIntOrNull()
        val result = db.cashOperation(cashDenomination, quantity, action)
        cashFeedback.visibility = View.VISIBLE
        cashFeedback.setFeedback(
            result.message,
            if (result.ok) FeedbackType.SUCCESS else FeedbackType.ERROR
        )
        if (result.ok) renderAll()
    }

    private fun setupEquipmentForm(view: View) {
        inputPaperCount.setText(db.paperCount().toString())
        view.findViewById<AppCompatButton>(R.id.btnUpdatePaper).setOnClickListener {
            val count = inputPaperCount.text.toString().trim().toIntOrNull()
            val result = db.updatePaper(count)
            if (result.ok) {
                renderAll()
                Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
            } else {
                equipmentFeedback.setFeedback(result.message, FeedbackType.ERROR)
            }
        }
    }

    private fun setupSecurityForm(view: View) {
        view.findViewById<AppCompatButton>(R.id.btnUpdatePassword).setOnClickListener {
            val newPassword = inputNewPassword.text.toString()
            val result = db.changePassword(newPassword)
            passwordFeedback.visibility = View.VISIBLE
            passwordFeedback.setFeedback(
                result.message,
                if (result.ok) FeedbackType.SUCCESS else FeedbackType.ERROR
            )
            if (result.ok) inputNewPassword.setText("")
        }
    }

    // ==================== ЭКСПОРТ CSV ====================

    private fun exportCsv() {
        try {
            exportLauncher.launch("tickets_report.csv")
        } catch (_: Exception) {
            Toast.makeText(requireContext(), "Не удалось открыть выбор файла", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveCsv(uri: Uri) {
        try {
            val csv = db.buildCsv()
            requireContext().contentResolver.openOutputStream(uri)?.use { output ->
                output.write(csv.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("stream is null")
            Toast.makeText(requireContext(), "Отчёт сохранён", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(requireContext(), "Не удалось сохранить отчёт", Toast.LENGTH_SHORT).show()
        }
    }

    // ==================== НАВИГАЦИЯ ====================

    private fun setupNavigation(view: View) {
        view.findViewById<View>(R.id.btnExportCsv).setOnClickListener { exportCsv() }
        view.findViewById<View>(R.id.linkExportAll).setOnClickListener { exportCsv() }
        view.findViewById<View>(R.id.linkCash).setOnClickListener { scrollToSection("cash") }
        view.findViewById<View>(R.id.linkEquipment).setOnClickListener { scrollToSection("equipment") }

        for ((key, nav) in navViews) {
            nav.setOnClickListener { scrollToSection(key) }
        }
        view.findViewById<View>(R.id.navPortal).setOnClickListener {
            (activity as? MainActivity)?.showPassenger()
        }

        val sections = linkedMapOf(
            "overview" to sectionOverview,
            "reports" to sectionReports,
            "cash" to sectionCash,
            "equipment" to sectionEquipment,
            "security" to sectionSecurity,
        )
        scroll.setOnScrollChangeListener { _: NestedScrollView, _: Int, _: Int, _: Int, _: Int ->
            val y = scroll.scrollY + requireContext().dp(180)
            var current = "overview"
            for ((key, sec) in sections) {
                if (sec.top <= y) current = key
            }
            setActiveNav(current)
        }
    }

    private fun scrollToSection(key: String) {
        val target: View = when (key) {
            "reports" -> sectionReports
            "cash" -> sectionCash
            "equipment" -> sectionEquipment
            "security" -> sectionSecurity
            else -> sectionOverview
        }
        scroll.post { scroll.smoothScrollTo(0, target.top) }
        setActiveNav(if (key in navViews) key else "overview")
    }

    private fun setActiveNav(key: String) {
        val ctx = requireContext()
        for ((navKey, nav) in navViews) {
            val active = navKey == key
            nav.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab)
            nav.setTextColor(if (active) ContextCompat.getColor(ctx, R.color.white) else Color.parseColor("#91a9bc"))
        }
    }
}
