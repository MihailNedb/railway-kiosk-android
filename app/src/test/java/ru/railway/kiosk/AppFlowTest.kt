package ru.railway.kiosk

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppFlowTest {

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun findListView(view: View): ListView? {
        if (view is ListView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findListView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun pickDialogItem(position: Int) {
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("Ожидался открытый диалог выбора", dialog)
        val listView = findListView(dialog.window!!.decorView)
        assertNotNull("В диалоге не найден список", listView)
        listView!!.performItemClick(null, position, listView.getItemIdAtPosition(position))
        idle()
    }

    @Test
    fun fullPassengerAndAdminFlow() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        idle()
        val container = activity.findViewById<ViewGroup>(R.id.fragmentContainer)

        // ---------- Пассажирский портал ----------
        val selectDirection = container.findViewById<TextView>(R.id.selectDirection)
        assertNotNull(selectDirection)

        selectDirection.performClick()
        pickDialogItem(0)
        assertEquals("Северное", selectDirection.text.toString())

        val selectDeparture = container.findViewById<TextView>(R.id.selectDeparture)
        assertTrue(selectDeparture.isEnabled)
        selectDeparture.performClick()
        pickDialogItem(0)
        assertEquals("Центральная", selectDeparture.text.toString())

        val selectArrival = container.findViewById<TextView>(R.id.selectArrival)
        assertTrue(selectArrival.isEnabled)
        selectArrival.performClick()
        pickDialogItem(2) // Лесная, Озёрная, Сосновка -> Сосновка (3 перегона)
        assertEquals("Сосновка", selectArrival.text.toString())

        val selectTime = container.findViewById<TextView>(R.id.selectTime)
        selectTime.performClick()
        pickDialogItem(1) // 08:15
        assertEquals("08:15", selectTime.text.toString())

        container.findViewById<View>(R.id.btnConfirmRoute).performClick()
        assertEquals("65 ₽", container.findViewById<TextView>(R.id.fareText).text.toString())
        assertEquals(
            "Маршрут подтверждён. Внесите необходимую сумму.",
            container.findViewById<TextView>(R.id.routeFeedback).text.toString()
        )

        val btnPay = container.findViewById<AppCompatButton>(R.id.btnPay)
        assertFalse(btnPay.isEnabled)

        // 20 + 20 + 20 + 10 = 70, сдача 5
        container.findViewById<View>(R.id.denom20).performClick()
        container.findViewById<View>(R.id.denom20).performClick()
        container.findViewById<View>(R.id.denom20).performClick()
        container.findViewById<View>(R.id.denom10).performClick()
        assertEquals("70 ₽", container.findViewById<TextView>(R.id.insertedText).text.toString())
        assertEquals("0 ₽", container.findViewById<TextView>(R.id.remainingText).text.toString())
        assertTrue(btnPay.isEnabled)

        btnPay.performClick()
        idle()
        assertEquals(View.VISIBLE, container.findViewById<View>(R.id.ticketResult).visibility)
        val paymentFeedback = container.findViewById<TextView>(R.id.paymentFeedback).text.toString()
        assertTrue(paymentFeedback.contains("Билет успешно напечатан"))
        assertTrue(paymentFeedback.contains("Заберите сдачу: 5 ₽"))
        assertEquals("0 ₽", container.findViewById<TextView>(R.id.insertedText).text.toString())
        assertFalse(btnPay.isEnabled)

        val db = KioskDb.getInstance(activity)
        assertEquals(26, db.paperCount())
        val stock = db.inventory()
        assertEquals(6, stock[5])
        assertEquals(15, stock[10])
        assertEquals(10, stock[20])
        assertEquals(1, db.todayTickets().size)
        assertEquals(65, db.todayTickets().first().price)

        // ---------- Расписание ----------
        val search = container.findViewById<EditText>(R.id.inputStationSearch)
        val scheduleTable = container.findViewById<LinearLayout>(R.id.scheduleTable)
        search.setText("Лесная")
        idle()
        assertEquals(5, scheduleTable.childCount) // заголовок + 4 рейса (индексы 0, 1, 4, 5)
        search.setText("несуществующая станция")
        idle()
        assertEquals(View.VISIBLE, container.findViewById<View>(R.id.scheduleEmpty).visibility)
        search.setText("")
        idle()
        assertEquals(1 + 4 * 7, scheduleTable.childCount)

        // ---------- Вход администратора ----------
        activity.findViewById<View>(R.id.topbarAdminButton).performClick()
        idle()
        val inputPassword = container.findViewById<EditText>(R.id.inputPassword)
        assertNotNull(inputPassword)
        inputPassword.setText("wrong")
        container.findViewById<View>(R.id.btnLogin).performClick()
        idle()
        assertEquals(View.VISIBLE, container.findViewById<View>(R.id.loginFeedback).visibility)
        assertEquals("Неверный пароль.", container.findViewById<TextView>(R.id.loginFeedback).text.toString())

        inputPassword.setText("admin20")
        container.findViewById<View>(R.id.btnLogin).performClick()
        idle()

        // ---------- Панель администратора ----------
        val overviewTickets = container.findViewById<TextView>(R.id.overviewTickets)
        assertNotNull(overviewTickets)
        assertEquals("1", overviewTickets.text.toString())
        assertEquals("65 ₽", container.findViewById<TextView>(R.id.overviewRevenue).text.toString())
        assertEquals("26", container.findViewById<TextView>(R.id.equipmentPaper).text.toString())
        assertEquals("Норма", container.findViewById<TextView>(R.id.equipmentState).text.toString())

        // Пополнение ящика: 5 ₽ x 3
        container.findViewById<TextView>(R.id.selectCashDenomination).performClick()
        pickDialogItem(2)
        assertEquals("5 ₽", container.findViewById<TextView>(R.id.selectCashDenomination).text.toString())
        container.findViewById<EditText>(R.id.inputCashQuantity).setText("3")
        container.findViewById<View>(R.id.btnCashAdd).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.cashFeedback).text
                .contains("Операция выполнена: 3 шт. номиналом 5 ₽.")
        )
        assertEquals(9, db.inventory()[5])

        // Изъятие больше остатка
        container.findViewById<EditText>(R.id.inputCashQuantity).setText("500")
        container.findViewById<View>(R.id.btnCashRemove).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.cashFeedback).text
                .contains("недостаточно денежных знаков")
        )
        assertEquals(9, db.inventory()[5])

        // Некорректное количество
        container.findViewById<EditText>(R.id.inputCashQuantity).setText("0")
        container.findViewById<View>(R.id.btnCashAdd).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.cashFeedback).text
                .contains("от 1 до 500")
        )

        // Бумага: 0 -> продажа блокируется
        container.findViewById<EditText>(R.id.inputPaperCount).setText("0")
        container.findViewById<View>(R.id.btnUpdatePaper).performClick()
        idle()
        assertEquals("Стоп", container.findViewById<TextView>(R.id.equipmentState).text.toString())
        assertEquals("Недоступна", container.findViewById<TextView>(R.id.equipmentPrint).text.toString())
        assertTrue(
            container.findViewById<TextView>(R.id.equipmentFeedback).text
                .contains("бумага закончилась")
        )
        val blocked = db.purchase(
            "Северное", "Центральная", "Лесная",
            LocalDate.now().toString(), "08:15", listOf(20, 20)
        )
        assertFalse(blocked.ok)
        assertTrue(blocked.message.contains("Закончилась бумага"))

        // Некорректное значение бумаги
        container.findViewById<EditText>(R.id.inputPaperCount).setText("5000")
        container.findViewById<View>(R.id.btnUpdatePaper).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.equipmentFeedback).text
                .contains("от 0 до 1000")
        )
        assertEquals(0, db.paperCount())

        container.findViewById<EditText>(R.id.inputPaperCount).setText("30")
        container.findViewById<View>(R.id.btnUpdatePaper).performClick()
        idle()
        assertEquals("Норма", container.findViewById<TextView>(R.id.equipmentState).text.toString())
        assertTrue(
            container.findViewById<TextView>(R.id.equipmentFeedback).text
                .contains("Запас бумаги в норме")
        )

        // Смена пароля
        container.findViewById<EditText>(R.id.inputNewPassword).setText("123")
        container.findViewById<View>(R.id.btnUpdatePassword).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.passwordFeedback).text
                .contains("минимум 6 символов")
        )
        container.findViewById<EditText>(R.id.inputNewPassword).setText("newpass1")
        container.findViewById<View>(R.id.btnUpdatePassword).performClick()
        idle()
        assertTrue(
            container.findViewById<TextView>(R.id.passwordFeedback).text
                .contains("Пароль администратора изменён")
        )
        assertTrue(db.checkAdminPassword("newpass1"))
        assertFalse(db.checkAdminPassword("admin20"))

        // CSV-отчёт
        val csv = db.buildCsv()
        assertTrue(csv.startsWith("\uFEFFID;Направление;Отправление;Прибытие;Дата поездки;Время;Стоимость;Время покупки"))
        assertTrue(csv.contains("Центральная;Сосновка"))
        assertTrue(csv.contains(";65;"))

        // Выход из панели
        activity.findViewById<View>(R.id.topbarAdminButton).performClick()
        idle()
        assertNotNull(container.findViewById<View>(R.id.selectDirection))
        assertFalse(activity.isAdminLoggedIn)
    }
}
