package com.kunzisoft.keepass.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * QuackGuard: anel de progresso da nota de saude (0 a 100), como no design.
 */
class QuackRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val oval = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFF232833.toInt()
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFFF5B83D.toInt()
    }

    var strokeWidthDp: Float = 6f
        set(value) {
            field = value
            invalidate()
        }

    /** Valor de 0 a 100. */
    var progress: Int = 0
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var progressColor: Int
        get() = progressPaint.color
        set(value) {
            progressPaint.color = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = strokeWidthDp * density
        trackPaint.strokeWidth = stroke
        progressPaint.strokeWidth = stroke
        val half = stroke / 2f
        oval.set(
            paddingLeft + half,
            paddingTop + half,
            width - paddingRight - half,
            height - paddingBottom - half
        )
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)
        if (progress > 0) {
            canvas.drawArc(oval, -90f, 360f * progress / 100f, false, progressPaint)
        }
    }
}
