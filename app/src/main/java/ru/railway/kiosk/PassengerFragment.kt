package ru.railway.kiosk

import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

class PassengerFragment : Fragment(R.layout.fragment_passenger) {

    private lateinit var db: KioskDb
    private lateinit var scroll: NestedScrollView

    private lateinit var selectDirection: TextView
    private lateinit var selectDeparture: TextView
    private lateinit var selectArrival: TextView
    private lateinit var selectDate: TextView
    private lateinit var selectTime: TextView
    private lateinit var displayMessage: TextView
    private lateinit var displaySub: TextView
    private lateinit var fareText: TextView
    private lateinit var routeFeedback: TextView
    private lateinit var insertedText: TextView
    private lateinit var remainingText: TextView
    private lateinit var paymentProgress: ProgressBar
    private lateinit var btnPay: AppCompatButton
    private lateinit var btnCancel: AppCompatButton
    private lateinit var paymentFeedback: TextView
    private lateinit var ticketResult: LinearLayout
    private lateinit var selectScheduleDirection: TextView
    private lateinit var inputStationSearch: EditText
    private lateinit var scheduleTable: LinearLayout
    private lateinit var scheduleEmpty: TextView
    private lateinit var routeCardsContainer: LinearLayout
    private lateinit var faqContainer: LinearLayout

    private lateinit var sectionBooking: View
    private lateinit var sectionSchedule: View
    private lateinit var sectionRoutes: View
    private lateinit var sectionFares: View
    private lateinit var sectionHelp: View
    private val tabViews = LinkedHashMap<String, TextView>()

    private var direction: String? = null
    private var departure: String? = null
    private var arrival: String? = null
    private var travelDate: LocalDate = LocalDate.now()
    private var travelTime: String? = null
    private var fare = 0
    private val inserted = ArrayList<Int>()
    private var routeConfirmed = false
    private var scheduleDirectionFilter = "all"

    private val displayDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = KioskDb.getInstance(requireContext())

        scroll = view.findViewById(R.id.passengerScroll)
        selectDirection = view.findViewById(R.id.selectDirection)
        selectDeparture = view.findViewById(R.id.selectDeparture)
        selectArrival = view.findViewById(R.id.selectArrival)
        selectDate = view.findViewById(R.id.selectDate)
        selectTime = view.findViewById(R.id.selectTime)
        displayMessage = view.findViewById(R.id.displayMessage)
        displaySub = view.findViewById(R.id.displaySub)
        fareText = view.findViewById(R.id.fareText)
        routeFeedback = view.findViewById(R.id.routeFeedback)
        insertedText = view.findViewById(R.id.insertedText)
        remainingText = view.findViewById(R.id.remainingText)
        paymentProgress = view.findViewById(R.id.paymentProgress)
        btnPay = view.findViewById(R.id.btnPay)
        btnCancel = view.findViewById(R.id.btnCancel)
        paymentFeedback = view.findViewById(R.id.paymentFeedback)
        ticketResult = view.findViewById(R.id.ticketResult)
        selectScheduleDirection = view.findViewById(R.id.selectScheduleDirection)
        inputStationSearch = view.findViewById(R.id.inputStationSearch)
        scheduleTable = view.findViewById(R.id.scheduleTable)
        scheduleEmpty = view.findViewById(R.id.scheduleEmpty)
        routeCardsContainer = view.findViewById(R.id.routeCardsContainer)
        faqContainer = view.findViewById(R.id.faqContainer)

        sectionBooking = view.findViewById(R.id.sectionBooking)
        sectionSchedule = view.findViewById(R.id.sectionSchedule)
        sectionRoutes = view.findViewById(R.id.sectionRoutes)
        sectionFares = view.findViewById(R.id.sectionFares)
        sectionHelp = view.findViewById(R.id.sectionHelp)
        tabViews["booking"] = view.findViewById(R.id.tabBooking)
        tabViews["schedule"] = view.findViewById(R.id.tabSchedule)
        tabViews["routes"] = view.findViewById(R.id.tabRoutes)
        tabViews["fares"] = view.findViewById(R.id.tabFares)
        tabViews["help"] = view.findViewById(R.id.tabHelp)

        decorateHero(view)
        setupBooking()
        setupSchedule()
        setupRoutes()
        setupFaq()
        setupTabs()
        updatePayment()

        arguments?.getString(ARG_SCROLL)?.let { key ->
            scroll.post { scrollTo(key) }
        }
    }

    private fun decorateHero(view: View) {
        val gradient = intArrayOf(
            Color.parseColor("#4dc6ec"),
            Color.parseColor("#72a7ff"),
            Color.parseColor("#a28bff")
        )
        view.findViewById<TextView>(R.id.heroTitleAccent).applyGradientText("Твои правила.", *gradient)
        view.findViewById<TextView>(R.id.ctaAccent).applyGradientText("ваши планы.", *gradient)

        view.findViewById<View>(R.id.btnHeroBuy).setOnClickListener { scrollTo("booking") }
        view.findViewById<View>(R.id.btnHeroSchedule).setOnClickListener { scrollTo("schedule") }
        view.findViewById<View>(R.id.btnCtaRoute).setOnClickListener { scrollTo("booking") }
        view.findViewById<View>(R.id.btnHelpToBooking).setOnClickListener { scrollTo("booking") }
    }

    // ==================== БРОНИРОВАНИЕ ====================

    private fun setupBooking() {
        travelDate = LocalDate.now()
        selectDirection.setSelectState(null, "Выберите направление", true)
        selectDeparture.setSelectState(null, "Сначала выберите направление", false)
        selectArrival.setSelectState(null, "Сначала выберите отправление", false)
        selectDate.setSelectState(travelDate.format(displayDateFormatter), "Выберите дату", true)
        selectTime.setSelectState(null, "Выберите время", true)

        selectDirection.setOnClickListener {
            showChoiceDialog(
                "Направление",
                KioskData.ROUTES.keys.toList(),
                { it },
                direction,
                ::onDirectionSelected
            )
        }
        selectDeparture.setOnClickListener {
            val dir = direction ?: return@setOnClickListener
            showChoiceDialog(
                "Пункт отправления",
                KioskData.ROUTES[dir].orEmpty(),
                { it },
                departure,
                ::onDepartureSelected
            )
        }
        selectArrival.setOnClickListener {
            val dir = direction ?: return@setOnClickListener
            val dep = departure ?: return@setOnClickListener
            val options = KioskData.ROUTES[dir].orEmpty().filter { it != dep }
            showChoiceDialog("Пункт прибытия", options, { it }, arrival, ::onArrivalSelected)
        }
        selectDate.setOnClickListener { openDatePicker() }
        selectTime.setOnClickListener {
            showChoiceDialog("Время отправления", KioskData.TIMES, { it }, travelTime, ::onTimeSelected)
        }

        routeFeedback.setFeedback("Выберите параметры поездки.", FeedbackType.NEUTRAL)
        paymentFeedback.setFeedback("Сначала выберите маршрут.", FeedbackType.NEUTRAL)

        view?.findViewById<View>(R.id.btnConfirmRoute)?.setOnClickListener { confirmRoute() }

        for ((id, value) in listOf(
            R.id.denom1 to 1,
            R.id.denom2 to 2,
            R.id.denom5 to 5,
            R.id.denom10 to 10,
            R.id.denom20 to 20,
        )) {
            view?.findViewById<View>(id)?.setOnClickListener { onDenominationClick(value) }
        }

        btnPay.setOnClickListener { pay() }
        btnCancel.setOnClickListener { cancelPayment() }
    }

    private fun openDatePicker() {
        val ctx = requireContext()
        val today = LocalDate.now()
        val picker = DatePickerDialog(
            ctx,
            { _, year, month, dayOfMonth ->
                travelDate = LocalDate.of(year, month + 1, dayOfMonth)
                selectDate.setSelectState(travelDate.format(displayDateFormatter), "Выберите дату", true)
                resetRoute()
            },
            travelDate.year,
            travelDate.monthValue - 1,
            travelDate.dayOfMonth
        )
        val zone = ZoneId.systemDefault()
        picker.datePicker.minDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
        picker.datePicker.maxDate = today.plusDays(KioskData.MAX_DAYS_AHEAD.toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
        picker.show()
    }

    private fun onDirectionSelected(newDirection: String) {
        direction = newDirection
        departure = null
        arrival = null
        selectDirection.setSelectState(newDirection, "Выберите направление", true)
        selectDeparture.setSelectState(null, "Выберите пункт отправления", true)
        selectArrival.setSelectState(null, "Сначала выберите отправление", false)
        resetRoute()
        display("Выберите пункт отправления", "")
    }

    private fun onDepartureSelected(newDeparture: String) {
        departure = newDeparture
        arrival = null
        selectDeparture.setSelectState(newDeparture, "Выберите пункт отправления", true)
        selectArrival.setSelectState(null, "Выберите пункт прибытия", true)
        resetRoute()
        display("Выберите пункт прибытия", "")
    }

    private fun onArrivalSelected(newArrival: String) {
        arrival = newArrival
        selectArrival.setSelectState(newArrival, "Выберите пункт прибытия", true)
        resetRoute()
    }

    private fun onTimeSelected(newTime: String) {
        travelTime = newTime
        selectTime.setSelectState(newTime, "Выберите время", true)
        resetRoute()
    }

    private fun display(message: String, sub: String) {
        displayMessage.text = message
        displaySub.text = sub
    }

    private fun resetRoute() {
        routeConfirmed = false
        fare = 0
        inserted.clear()
        fareText.text = "—"
        ticketResult.visibility = View.GONE
        btnPay.isEnabled = false
        routeFeedback.setFeedback("Выберите параметры поездки.", FeedbackType.NEUTRAL)
        paymentFeedback.setFeedback("Сначала выберите маршрут.", FeedbackType.NEUTRAL)
        updatePayment()
    }

    private fun updatePayment() {
        val sum = inserted.sum()
        insertedText.text = KioskData.money(sum)
        remainingText.text = if (routeConfirmed) KioskData.money(maxOf(0, fare - sum)) else "—"
        paymentProgress.progress = if (routeConfirmed && fare > 0) {
            minOf(100, sum * 100 / fare)
        } else {
            0
        }
        btnPay.isEnabled = routeConfirmed && sum >= fare
        btnCancel.isEnabled = inserted.isNotEmpty()
    }

    private fun confirmRoute() {
        val dir = direction
        val dep = departure
        val arr = arrival
        val time = travelTime
        if (dir == null || dep == null || arr == null || time == null) {
            routeFeedback.setFeedback("Заполните все поля маршрута.", FeedbackType.ERROR)
            return
        }
        val today = LocalDate.now()
        if (travelDate < today || travelDate > today.plusDays(KioskData.MAX_DAYS_AHEAD.toLong())) {
            routeFeedback.setFeedback("Дата должна быть в пределах ближайших 10 суток.", FeedbackType.ERROR)
            return
        }
        fare = KioskData.calculatePrice(dep, arr, dir)
        routeConfirmed = true
        inserted.clear()
        fareText.text = KioskData.money(fare)
        ticketResult.visibility = View.GONE
        routeFeedback.setFeedback("Маршрут подтверждён. Внесите необходимую сумму.", FeedbackType.SUCCESS)
        paymentFeedback.setFeedback("Внесите наличные для оплаты.", FeedbackType.NEUTRAL)
        display("Введите деньги", "$dep — $arr. Стоимость: ${KioskData.money(fare)}.")
        updatePayment()
    }

    private fun onDenominationClick(value: Int) {
        if (!routeConfirmed) {
            paymentFeedback.setFeedback("Сначала подтвердите маршрут.", FeedbackType.ERROR)
            return
        }
        inserted.add(value)
        val sum = inserted.sum()
        updatePayment()
        if (sum < fare) {
            paymentFeedback.setFeedback(
                "Введённой суммы недостаточно. Не хватает ${KioskData.money(fare - sum)}.",
                FeedbackType.ERROR
            )
            display("Введённой суммы недостаточно", "Внесено ${KioskData.money(sum)}.")
        } else {
            paymentFeedback.setFeedback("Сумма достаточна. Можно завершить оплату.", FeedbackType.SUCCESS)
            display("Сумма достаточна", "Нажмите «Оплатить и напечатать».")
        }
    }

    private fun pay() {
        if (!routeConfirmed) return
        val dir = direction ?: return
        val dep = departure ?: return
        val arr = arrival ?: return
        val time = travelTime ?: return

        btnPay.isEnabled = false
        val result = db.purchase(
            direction = dir,
            departure = dep,
            arrival = arr,
            travelDate = travelDate.toString(),
            travelTime = time,
            payment = inserted.toList()
        )

        if (!result.ok) {
            paymentFeedback.setFeedback(result.message, FeedbackType.ERROR)
            display(
                if (result.refund > 0) "Заберите деньги" else "Покупка не выполнена",
                result.message
            )
            if (result.refund > 0) {
                inserted.clear()
                routeConfirmed = false
                updatePayment()
            } else {
                updatePayment()
            }
            return
        }

        val ticket = result.ticket ?: return
        showTicket(ticket)
        val changeText = if (result.change > 0) {
            " Заберите сдачу: ${KioskData.money(result.change)}."
        } else {
            ""
        }
        paymentFeedback.setFeedback(result.message + changeText, FeedbackType.SUCCESS)
        display(
            "Заберите билет",
            if (result.change > 0) "Заберите также сдачу ${KioskData.money(result.change)}." else "Оплата прошла успешно."
        )

        inserted.clear()
        routeConfirmed = false
        fare = 0
        btnPay.isEnabled = false
        btnCancel.isEnabled = false
        remainingText.text = "—"
        insertedText.text = "0 ₽"
        fareText.text = "—"
        paymentProgress.progress = 0
    }

    private fun showTicket(ticket: Ticket) {
        val ctx = requireContext()
        ticketResult.removeAllViews()

        fun addText(
            text: CharSequence,
            sizeSp: Float,
            color: Int,
            bold: Boolean = false,
            topDp: Int = 0,
            bottomDp: Int = 0,
        ): TextView {
            val tv = TextView(ctx)
            tv.text = text
            tv.setTextSize(sizeSp)
            tv.setTextColor(color)
            if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = ctx.dp(topDp)
            lp.bottomMargin = ctx.dp(bottomDp)
            tv.layoutParams = lp
            ticketResult.addView(tv)
            return tv
        }

        fun line(label: String, value: String): CharSequence {
            val sb = SpannableStringBuilder()
            sb.append(label)
            val start = sb.length
            sb.append(value)
            sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            return sb
        }

        val formattedDate = try {
            LocalDate.parse(ticket.travelDate).format(displayDateFormatter)
        } catch (_: Exception) {
            ticket.travelDate
        }

        addText("БИЛЕТ НА ЭЛЕКТРИЧКУ", 15f, Color.parseColor("#f2f7fb"), bold = true)
        addText("АИС · Терминал № 020 · № ${ticket.id}", 9f, Color.parseColor("#8ba3b5"), bottomDp = 4)
        addText("${ticket.departure} → ${ticket.arrival}", 19f, Color.WHITE, bold = true, topDp = 4, bottomDp = 4)
        addText(line("Направление: ", ticket.direction), 11f, Color.parseColor("#c6d6e2"), topDp = 3)
        addText(line("Дата поездки: ", formattedDate), 11f, Color.parseColor("#c6d6e2"), topDp = 3)
        addText(line("Отправление: ", ticket.travelTime), 11f, Color.parseColor("#c6d6e2"), topDp = 3)
        addText(line("Стоимость: ", KioskData.money(ticket.price)), 11f, Color.parseColor("#c6d6e2"), topDp = 3)

        val divider = View(ctx)
        val divLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(1))
        divLp.topMargin = ctx.dp(10)
        divLp.bottomMargin = ctx.dp(8)
        divider.layoutParams = divLp
        divider.setBackgroundColor(Color.parseColor("#36566b"))
        ticketResult.addView(divider)

        addText("Покупка: ${ticket.purchasedAt}", 10f, Color.parseColor("#8ba3b5"))
        ticketResult.visibility = View.VISIBLE
    }

    private fun cancelPayment() {
        val sum = inserted.sum()
        inserted.clear()
        routeConfirmed = false
        fare = 0
        fareText.text = "—"
        ticketResult.visibility = View.GONE
        paymentFeedback.setFeedback(
            "Возврат выполнен. Заберите деньги: ${KioskData.money(sum)}.",
            FeedbackType.SUCCESS
        )
        display("Заберите деньги", "Покупка отменена.")
        updatePayment()
    }

    // ==================== РАСПИСАНИЕ ====================

    private data class ScheduleRow(
        val direction: String,
        val from: String,
        val to: String,
        val route: String,
        val time: String,
    )

    private fun setupSchedule() {
        scheduleDirectionFilter = "all"
        selectScheduleDirection.setSelectState("Все направления", "Все направления", true)
        selectScheduleDirection.setOnClickListener {
            val items = listOf("all") + KioskData.ROUTES.keys
            showChoiceDialog(
                "Направление",
                items,
                { if (it == "all") "Все направления" else it },
                scheduleDirectionFilter
            ) { picked ->
                scheduleDirectionFilter = picked
                selectScheduleDirection.setSelectState(
                    if (picked == "all") "Все направления" else picked,
                    "Все направления",
                    true
                )
                renderSchedule()
            }
        }
        inputStationSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                renderSchedule()
            }
        })
        renderSchedule()
    }

    private fun renderSchedule() {
        val selected = scheduleDirectionFilter
        val query = inputStationSearch.text.toString().trim().lowercase(Locale("ru"))
        val rows = ArrayList<ScheduleRow>()

        for ((dir, stations) in KioskData.ROUTES) {
            if (selected != "all" && selected != dir) continue
            KioskData.TIMES.forEachIndexed { index, time ->
                val from = stations[index % stations.size]
                val to = stations[(index + 1) % stations.size]
                val route = "$from → $to"
                if (query.isNotEmpty() &&
                    !"$dir $route".lowercase(Locale("ru")).contains(query)
                ) return@forEachIndexed
                rows.add(ScheduleRow(dir, from, to, route, time))
            }
        }

        scheduleTable.removeAllViews()
        scheduleTable.addView(buildScheduleHeader())

        for (row in rows) scheduleTable.addView(buildScheduleRow(row))
        scheduleEmpty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun scheduleCell(
        text: String,
        widthDp: Int,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        letterSpacing: Float = 0f,
    ): TextView {
        val ctx = requireContext()
        val tv = TextView(ctx)
        tv.layoutParams = LinearLayout.LayoutParams(ctx.dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT)
        tv.text = text
        tv.setTextSize(sizeSp)
        tv.setTextColor(color)
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        tv.letterSpacing = letterSpacing
        tv.setPadding(ctx.dp(8), ctx.dp(11), ctx.dp(8), ctx.dp(11))
        tv.gravity = Gravity.CENTER_VERTICAL
        return tv
    }

    private fun tableDivider(): View {
        val ctx = requireContext()
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(1))
        v.setBackgroundColor(ContextCompat.getColor(ctx, R.color.table_line))
        return v
    }

    private fun buildScheduleHeader(): View {
        val ctx = requireContext()
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val headerColor = ContextCompat.getColor(ctx, R.color.table_header)
        header.addView(scheduleCell("НАПРАВЛЕНИЕ", 104, 8f, headerColor, true, 0.06f))
        header.addView(scheduleCell("МАРШРУТ", 196, 8f, headerColor, true, 0.06f))
        header.addView(scheduleCell("ОТПРАВЛЕНИЕ", 82, 8f, headerColor, true, 0.06f))
        header.addView(scheduleCell("СТАТУС", 120, 8f, headerColor, true, 0.06f))
        header.addView(scheduleCell("", 92, 8f, headerColor, true))

        val wrapper = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        wrapper.addView(header)
        wrapper.addView(tableDivider())
        return wrapper
    }

    private fun buildScheduleRow(row: ScheduleRow): View {
        val ctx = requireContext()
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Направление в «пилюле»
        val pillWrap = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(104), ViewGroup.LayoutParams.WRAP_CONTENT)
            orientation = LinearLayout.HORIZONTAL
            setPadding(ctx.dp(8), ctx.dp(11), ctx.dp(4), ctx.dp(11))
        }
        val pill = TextView(ctx).apply {
            text = row.direction
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(Color.parseColor("#80d8f1"))
            setBackgroundResource(R.drawable.bg_pill)
            setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(4))
        }
        pillWrap.addView(pill)
        content.addView(pillWrap)

        content.addView(scheduleCell(row.route, 196, 11f, ContextCompat.getColor(ctx, R.color.table_cell)))
        content.addView(scheduleCell(row.time, 82, 11f, Color.WHITE, bold = true))
        content.addView(scheduleCell("● По расписанию", 120, 10f, Color.parseColor("#6de0af")))

        val actionWrap = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ctx.dp(92), ViewGroup.LayoutParams.WRAP_CONTENT)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(8), ctx.dp(11), ctx.dp(8), ctx.dp(11))
        }
        val action = TextView(ctx).apply {
            text = "Выбрать ↗"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10f)
            setTextColor(Color.parseColor("#69c9eb"))
            setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        }
        actionWrap.addView(action)
        content.addView(actionWrap)

        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setOnClickListener { selectFromSchedule(row) }
        }
        wrapper.addView(content)
        wrapper.addView(tableDivider())
        return wrapper
    }

    private fun selectFromSchedule(row: ScheduleRow) {
        direction = row.direction
        departure = row.from
        arrival = row.to
        travelTime = row.time
        selectDirection.setSelectState(row.direction, "Выберите направление", true)
        selectDeparture.setSelectState(row.from, "Выберите пункт отправления", true)
        selectArrival.setSelectState(row.to, "Выберите пункт прибытия", true)
        selectTime.setSelectState(row.time, "Выберите время", true)
        resetRoute()
        display("Маршрут из расписания выбран", "Нажмите «Подтвердить маршрут».")
        routeFeedback.setFeedback(
            "Параметры из расписания выбраны. Подтвердите маршрут.",
            FeedbackType.NEUTRAL
        )
        scrollTo("booking")
    }

    // ==================== НАПРАВЛЕНИЯ ====================

    private fun setupRoutes() {
        routeCardsContainer.removeAllViews()
        val entries = KioskData.ROUTES.entries.toList()
        val palette = listOf(
            intArrayOf(Color.parseColor("#3ca8d9"), Color.parseColor("#6fd9c0")) to Color.parseColor("#75d7ec"),
            intArrayOf(Color.parseColor("#a88af2"), Color.parseColor("#e09bc5")) to Color.parseColor("#c9a7ff"),
            intArrayOf(Color.parseColor("#edb75d"), Color.parseColor("#e77f79")) to Color.parseColor("#ffc777"),
            intArrayOf(Color.parseColor("#64d7a4"), Color.parseColor("#72a6fa")) to Color.parseColor("#82e3d1"),
        )

        var i = 0
        while (i < entries.size) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = requireContext().dp(if (i == 0) 0 else 8) }
            }
            for (column in 0..1) {
                val idx = i + column
                if (idx < entries.size) {
                    val (dir, stations) = entries[idx]
                    val card = buildRouteCard(idx, dir, stations, palette[idx % palette.size].first, palette[idx % palette.size].second)
                    val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    if (column == 1) lp.marginStart = requireContext().dp(8)
                    card.layoutParams = lp
                    row.addView(card)
                } else {
                    val spacer = View(requireContext())
                    val lp = LinearLayout.LayoutParams(0, 1, 1f)
                    if (column == 1) lp.marginStart = requireContext().dp(8)
                    spacer.layoutParams = lp
                    row.addView(spacer)
                }
            }
            routeCardsContainer.addView(row)
            i += 2
        }
    }

    private fun buildRouteCard(
        index: Int,
        direction: String,
        stations: List<String>,
        colors: IntArray,
        dotColor: Int,
    ): LinearLayout {
        val ctx = requireContext()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(ctx, R.drawable.bg_card)
            setPadding(ctx.dp(13), ctx.dp(13), ctx.dp(13), ctx.dp(13))
            isClickable = true
            isFocusable = true
            setOnClickListener { chooseDirectionFromCard(direction) }
        }

        val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val indexView = TextView(ctx).apply {
            text = String.format(Locale.US, "%02d", index + 1)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(Color.parseColor("#6e8ca3"))
            setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        }
        val arrow = TextView(ctx).apply {
            text = "↗"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
            setTextColor(Color.parseColor("#6e8ca3"))
            gravity = Gravity.END
        }
        top.addView(indexView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(arrow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(top)

        val lineArt = RouteLineView(ctx).apply {
            this.lineColors = colors
            this.dotColor = dotColor
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ctx.dp(28)
            ).apply {
                topMargin = ctx.dp(8)
                bottomMargin = ctx.dp(6)
            }
        }
        card.addView(lineArt)

        val title = TextView(ctx).apply {
            text = "$direction направление"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(ctx, R.color.ink))
            setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        }
        card.addView(title)

        val stationsView = TextView(ctx).apply {
            text = stations.joinToString(" → ")
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(Color.parseColor("#89a3b6"))
            setLineSpacing(0f, 1.35f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = ctx.dp(5)
                bottomMargin = ctx.dp(8)
            }
        }
        card.addView(stationsView)

        val spacer = View(ctx)
        card.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))

        val divider = View(ctx).apply {
            setBackgroundColor(ContextCompat.getColor(ctx, R.color.line))
        }
        card.addView(divider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(1)))

        val bottom = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ctx.dp(9), 0, 0)
        }
        val count = TextView(ctx).apply {
            text = "${stations.size} станции"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 8f)
            setTextColor(Color.parseColor("#8199ab"))
        }
        val choose = TextView(ctx).apply {
            text = "Выбрать →"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9f)
            setTextColor(Color.parseColor("#73d1eb"))
            setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
        }
        bottom.addView(count, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bottom.addView(choose, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(bottom)
        return card
    }

    private fun chooseDirectionFromCard(newDirection: String) {
        onDirectionSelected(newDirection)
        scrollTo("booking")
    }

    // ==================== FAQ ====================

    private fun setupFaq() {
        faqContainer.removeAllViews()
        val faq = listOf(
            "Как купить билет?" to "Выберите направление, станции, дату и время. Подтвердите маршрут, внесите нужную сумму и нажмите кнопку оплаты.",
            "Можно ли отменить оплату?" to "До завершения покупки можно нажать «Вернуть деньги». Внесённая сумма будет сброшена в рамках симуляции.",
            "Как рассчитывается сдача?" to "Автомат учитывает доступный запас номиналов и подбирает сдачу из имеющихся монет и купюр.",
            "На какую дату можно купить билет?" to "В учебной версии доступны поездки на сегодня и ближайшие 10 суток.",
        )
        val ctx = requireContext()
        faq.forEachIndexed { index, (question, answer) ->
            val item = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = ContextCompat.getDrawable(ctx, R.drawable.bg_faq_item)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = if (index == 0) 0 else ctx.dp(8) }
            }
            val header = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(ctx.dp(14), ctx.dp(12), ctx.dp(14), ctx.dp(12))
                isClickable = true
            }
            val questionView = TextView(ctx).apply {
                text = question
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(ContextCompat.getColor(ctx, R.color.ink))
                setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD))
            }
            val plus = TextView(ctx).apply {
                text = "+"
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
                setTextColor(Color.parseColor("#69c9e8"))
            }
            header.addView(questionView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            header.addView(plus, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            item.addView(header)

            val answerView = TextView(ctx).apply {
                text = answer
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(Color.parseColor("#91a8ba"))
                setLineSpacing(0f, 1.5f)
                setPadding(ctx.dp(14), 0, ctx.dp(20), ctx.dp(12))
                visibility = if (index == 0) View.VISIBLE else View.GONE
            }
            plus.text = if (index == 0) "×" else "+"
            item.addView(answerView)

            header.setOnClickListener {
                val open = answerView.visibility == View.VISIBLE
                answerView.visibility = if (open) View.GONE else View.VISIBLE
                plus.text = if (open) "+" else "×"
            }
            faqContainer.addView(item)
        }
    }

    // ==================== НАВИГАЦИЯ ====================

    private fun setupTabs() {
        val sections = linkedMapOf(
            "booking" to sectionBooking,
            "schedule" to sectionSchedule,
            "routes" to sectionRoutes,
            "fares" to sectionFares,
            "help" to sectionHelp,
        )
        for ((key, tab) in tabViews) {
            tab.setOnClickListener {
                scrollTo(key)
                setActiveTab(key)
            }
        }
        scroll.setOnScrollChangeListener { _: NestedScrollView, _: Int, _: Int, _: Int, _: Int ->
            val y = scroll.scrollY + requireContext().dp(190)
            var current = "booking"
            for ((key, sec) in sections) {
                if (sec.top <= y) current = key
            }
            setActiveTab(current)
        }
        setActiveTab("booking")
    }

    private fun setActiveTab(key: String) {
        val ctx = requireContext()
        for ((tabKey, tab) in tabViews) {
            val active = tabKey == key
            tab.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab)
            tab.setTextColor(if (active) Color.WHITE else Color.parseColor("#91a9bc"))
            tab.backgroundTintList = null
            if (active) tab.setTextColor(ContextCompat.getColor(ctx, R.color.white))
        }
    }

    fun scrollTo(key: String) {
        val target: View = when (key) {
            "schedule" -> sectionSchedule
            "routes" -> sectionRoutes
            "fares" -> sectionFares
            "help" -> sectionHelp
            else -> sectionBooking
        }
        scroll.post { scroll.smoothScrollTo(0, target.top) }
        setActiveTab(if (key in tabViews) key else "booking")
    }

    companion object {
        private const val ARG_SCROLL = "scroll_to"

        fun newInstance(scrollTo: String? = null): PassengerFragment {
            val fragment = PassengerFragment()
            if (scrollTo != null) {
                fragment.arguments = Bundle().apply { putString(ARG_SCROLL, scrollTo) }
            }
            return fragment
        }
    }
}
