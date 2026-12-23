package ru.railway.kiosk

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.fragment.app.Fragment

class AdminLoginFragment : Fragment(R.layout.fragment_admin_login) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val db = KioskDb.getInstance(requireContext())
        val input = view.findViewById<EditText>(R.id.inputPassword)
        val feedback = view.findViewById<TextView>(R.id.loginFeedback)
        val btnLogin = view.findViewById<AppCompatButton>(R.id.btnLogin)
        val btnBack = view.findViewById<View>(R.id.btnBack)

        fun attemptLogin() {
            val password = input.text.toString()
            val activity = activity as? MainActivity ?: return
            if (db.checkAdminPassword(password)) {
                feedback.visibility = View.GONE
                activity.onAdminLoggedIn()
            } else {
                feedback.visibility = View.VISIBLE
                feedback.setFeedback("Неверный пароль.", FeedbackType.ERROR)
            }
        }

        btnLogin.setOnClickListener { attemptLogin() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }
        btnBack.setOnClickListener {
            (activity as? MainActivity)?.showPassenger()
        }
    }
}
