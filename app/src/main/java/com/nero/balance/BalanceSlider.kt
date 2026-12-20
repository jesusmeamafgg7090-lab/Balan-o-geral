package com.nero.balance

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class BalanceSlider(context: Context) : View(context) {

    var onChange: ((Int) -> Unit)? = null

    var value: Int = 50
        set(v) {
            field = v.coerceIn(0, 100)
            invalidate()
        }

    private val dens = resources.displayMetrics.density
    private val orange = 0xFFFF7A00.toInt()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        track.color = 0xFF3A3A3A.toInt()
        track.strokeWidth = 6 * dens
        track.strokeCap = Paint.Cap.ROUND
        fill.color = orange
        fill.strokeWidth = 6 * dens
        fill.strokeCap = Paint.Cap.ROUND
        tick.strokeWidth = 2 * dens
        thumb.color = orange
    }

    private fun pad() = 22 * dens
    private fun x0() = pad()
    private fun x1() = width - pad()
    private fun xOf(v: Int) = x0() + (x1() - x0()) * v / 100f

    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        canvas.drawLine(x0(), cy, x1(), cy, track)

        val xc = xOf(50)
        val xv = xOf(value)
        canvas.drawLine(min(xc, xv), cy, max(xc, xv), cy, fill)

        for (t in 0..100 step 10) {
            val h = (if (t == 50) 14 else 7) * dens
            tick.color = if (t == 50) 0xFFFFFFFF.toInt() else 0xFF777777.toInt()
            canvas.drawLine(xOf(t), cy - 12 * dens - h, xOf(t), cy - 12 * dens, tick)
        }

        canvas.drawCircle(xv, cy, 13 * dens, thumb)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                update(event.x)
            }
            MotionEvent.ACTION_MOVE -> update(event.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    private fun update(x: Float) {
        val span = x1() - x0()
        if (span <= 0f) return
        var raw = ((x - x0()) / span * 100f).roundToInt().coerceIn(0, 100)
        if (abs(raw - 50) <= 3) raw = 50 // ímã no centro

        val old = value
        if (raw == old) return
        value = raw

        val t = crossedTick(old, raw)
        if (t != null) haptic(t == 50 || t == 0 || t == 100)
        onChange?.invoke(raw)
    }

    private fun crossedTick(old: Int, new: Int): Int? {
        val lo = min(old, new)
        val hi = max(old, new)
        var found: Int? = null
        for (t in 0..100 step 10) {
            if (t != old && t >= lo && t <= hi) found = t
        }
        return found
    }

    private fun haptic(strong: Boolean) {
        try {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val id = if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
            vib.vibrate(VibrationEffect.createPredefined(id))
        } catch (t: Throwable) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
}
