package ru.railway.kiosk

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    enum class Screen { PASSENGER, ADMIN_LOGIN, ADMIN }

    private lateinit var prefs: SharedPreferences
    private lateinit var adminButton: TextView
    private lateinit var clockView: TextView
    private lateinit var backCallback: OnBackPressedCallback
    private var currentScreen = Screen.PASSENGER

    private val handler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            val format = SimpleDateFormat("d MMM, HH:mm", Locale("ru", "RU"))
            clockView.text = format.format(Date())
            handler.postDelayed(this, 15_000)
        }
    }

    val isAdminLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_ADMIN, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("kiosk_session", Context.MODE_PRIVATE)
        adminButton = findViewById(R.id.topbarAdminButton)
        clockView = findViewById(R.id.topbarClock)
        if (resources.configuration.screenWidthDp < 390) {
            clockView.visibility = View.GONE
        }

        findViewById<View>(R.id.brandBlock).setOnClickListener {
            if (currentScreen == Screen.PASSENGER) {
                passengerFragment?.scrollTo("booking")
            } else {
                showPassenger()
            }
        }
        adminButton.setOnClickListener { onAdminButtonClick() }
        findViewById<View>(R.id.topbarMenuButton).setOnClickListener { showMenu() }

        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                showPassenger()
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)

        val restored = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (restored == null) {
            showPassenger()
        } else {
            currentScreen = when (restored) {
                is AdminFragment -> Screen.ADMIN
                is AdminLoginFragment -> Screen.ADMIN_LOGIN
                else -> Screen.PASSENGER
            }
            backCallback.isEnabled = currentScreen != Screen.PASSENGER
            updateTopbar()
        }

        handler.post(clockRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacks(clockRunnable)
        super.onDestroy()
    }

    private val passengerFragment: PassengerFragment?
        get() = supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? PassengerFragment

    private fun replaceFragment(fragment: androidx.fragment.app.Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    fun showPassenger(scrollTo: String? = null) {
        currentScreen = Screen.PASSENGER
        if (::backCallback.isInitialized) backCallback.isEnabled = false
        replaceFragment(PassengerFragment.newInstance(scrollTo))
        updateTopbar()
    }

    fun showAdminLogin() {
        if (isAdminLoggedIn) {
            showAdmin()
            return
        }
        currentScreen = Screen.ADMIN_LOGIN
        backCallback.isEnabled = true
        replaceFragment(AdminLoginFragment())
        updateTopbar()
    }

    fun showAdmin() {
        if (!isAdminLoggedIn) {
            showAdminLogin()
            return
        }
        currentScreen = Screen.ADMIN
        backCallback.isEnabled = true
        replaceFragment(AdminFragment())
        updateTopbar()
    }

    fun onAdminLoggedIn() {
        prefs.edit().putBoolean(KEY_ADMIN, true).apply()
        showAdmin()
    }

    fun logout() {
        prefs.edit().putBoolean(KEY_ADMIN, false).apply()
        showPassenger()
    }

    private fun onAdminButtonClick() {
        when (currentScreen) {
            Screen.PASSENGER -> if (isAdminLoggedIn) showAdmin() else showAdminLogin()
            Screen.ADMIN_LOGIN -> showPassenger()
            Screen.ADMIN -> logout()
        }
    }

    private fun updateTopbar() {
        adminButton.text = when (currentScreen) {
            Screen.PASSENGER -> if (isAdminLoggedIn) "Панель" else "Для персонала"
            Screen.ADMIN_LOGIN -> "На главную"
            Screen.ADMIN -> "Выйти"
        }
    }

    private fun showMenu() {
        val popup = PopupMenu(this, findViewById(R.id.topbarMenuButton))
        val menu = popup.menu
        menu.add(0, MENU_BOOKING, 0, "Билеты")
        menu.add(0, MENU_SCHEDULE, 1, "Расписание")
        menu.add(0, MENU_ROUTES, 2, "Направления")
        menu.add(0, MENU_FARES, 3, "Тарифы")
        menu.add(0, MENU_HELP, 4, "Помощь")
        if (isAdminLoggedIn) {
            menu.add(0, MENU_ADMIN, 5, "Панель управления")
            menu.add(0, MENU_LOGOUT, 6, "Выйти")
        } else {
            menu.add(0, MENU_STAFF, 5, "Для персонала")
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_BOOKING -> openSection("booking")
                MENU_SCHEDULE -> openSection("schedule")
                MENU_ROUTES -> openSection("routes")
                MENU_FARES -> openSection("fares")
                MENU_HELP -> openSection("help")
                MENU_ADMIN -> showAdmin()
                MENU_LOGOUT -> logout()
                MENU_STAFF -> showAdminLogin()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        popup.show()
    }

    private fun openSection(key: String) {
        if (currentScreen == Screen.PASSENGER) {
            passengerFragment?.scrollTo(key)
        } else {
            showPassenger(key)
        }
    }

    companion object {
        private const val KEY_ADMIN = "admin"
        private const val MENU_BOOKING = 1
        private const val MENU_SCHEDULE = 2
        private const val MENU_ROUTES = 3
        private const val MENU_FARES = 4
        private const val MENU_HELP = 5
        private const val MENU_ADMIN = 6
        private const val MENU_LOGOUT = 7
        private const val MENU_STAFF = 8
    }
}
