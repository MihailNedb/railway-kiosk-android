package ru.railway.kiosk

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Декоративная линия маршрута со станциями (как на карточках направлений сайта).
 */
class RouteLineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var lineColors: IntArray = intArrayOf(Color.parseColor("#3ca8d9"), Color.parseColor("#6fd9c0"))
    var dotColor: Int = Color.parseColor("#75d7ec")

    private val density = resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cy = height / 2f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f * density
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                lineColors, null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(0f, cy, width.toFloat(), cy, linePaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0e263a")
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }
        val radius = 4f * density
        val xs = floatArrayOf(
            5f * density,
            width * 0.34f,
            width * 0.64f,
            width - 5f * density
        )
        for (x in xs) {
            canvas.drawCircle(x, cy, radius, fillPaint)
            canvas.drawCircle(x, cy, radius, strokePaint)
        }
    }
}
