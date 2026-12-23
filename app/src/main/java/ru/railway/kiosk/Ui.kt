package ru.railway.kiosk

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.LinearGradient
import android.graphics.Shader
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

enum class FeedbackType { NEUTRAL, ERROR, SUCCESS, WARNING }

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

fun TextView.setFeedback(text: String, type: FeedbackType = FeedbackType.NEUTRAL) {
    this.text = text
    val (bg, colorRes) = when (type) {
        FeedbackType.NEUTRAL -> R.drawable.bg_feedback to R.color.feedback_text
        FeedbackType.ERROR -> R.drawable.bg_feedback_error to R.color.red
        FeedbackType.SUCCESS -> R.drawable.bg_feedback_success to R.color.green_text
        FeedbackType.WARNING -> R.drawable.bg_feedback_warning to R.color.warning_text
    }
    setBackgroundResource(bg)
    setTextColor(ContextCompat.getColor(context, colorRes))
}

/**
 * Обновляет текстовое поле-«селектор»: значение, подсказку и доступность.
 */
fun TextView.setSelectState(value: String?, placeholder: String, enabled: Boolean = true) {
    isEnabled = enabled
    isClickable = enabled
    text = value ?: placeholder
    val color = when {
        !enabled -> ContextCompat.getColor(context, R.color.muted2)
        value == null -> ContextCompat.getColor(context, R.color.hint)
        else -> ContextCompat.getColor(context, R.color.ink)
    }
    setTextColor(color)
}

/**
 * Заливает текст градиентом (как заголовок на сайте).
 */
@Suppress("ClickableViewAccessibility")
fun TextView.applyGradientText(textValue: CharSequence, vararg colors: Int) {
    val spannable = SpannableString(textValue)
    val gradient = object : CharacterStyle() {
        override fun updateDrawState(tp: TextPaint) {
            tp.shader = LinearGradient(
                0f, 0f, paint.measureText(textValue.toString()), 0f,
                colors, null, Shader.TileMode.CLAMP
            )
        }
    }
    spannable.setSpan(gradient, 0, spannable.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    text = spannable
    setTextColor(ContextCompat.getColor(context, R.color.white))
}

fun <T> Fragment.showChoiceDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    selected: T?,
    onPick: (T) -> Unit,
) {
    if (items.isEmpty()) return
    val labels = items.map(label).toTypedArray()
    val checked = items.indexOf(selected)
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setSingleChoiceItems(labels, checked) { dialog, which ->
            dialog.dismiss()
            onPick(items[which])
        }
        .setNegativeButton("Отмена", null)
        .show()
}

fun tintTextColor(context: Context, colorRes: Int): ColorStateList =
    ColorStateList.valueOf(ContextCompat.getColor(context, colorRes))
