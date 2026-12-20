package com.nero.balance

import android.media.audiofx.DynamicsProcessing
import kotlin.math.log10

class BalanceEngine {

    private var dp: DynamicsProcessing? = null
    private var balance = 50

    @Volatile
    var lastError: String? = null

    fun start(initialBalance: Int): Boolean {
        release()
        balance = initialBalance.coerceIn(0, 100)
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                false, 0,
                false, 0,
                false, 0,
                false
            ).build()
            dp = DynamicsProcessing(0, 0, config)
            lastError = null
            applyGains()
            true
        } catch (t: Throwable) {
            lastError = t.javaClass.simpleName + ": " + (t.message ?: "")
            release()
            false
        }
    }

    fun setBalance(value: Int) {
        balance = value.coerceIn(0, 100)
        applyGains()
    }

    fun isAlive(): Boolean {
        val e = dp ?: return false
        return try {
            e.hasControl()
        } catch (t: Throwable) {
            false
        }
    }

    fun release() {
        try {
            dp?.release()
        } catch (t: Throwable) {
        }
        dp = null
    }

    private fun applyGains() {
        val e = dp ?: return
        val left = if (balance <= 50) 1.0 else (100 - balance) / 50.0
        val right = if (balance >= 50) 1.0 else balance / 50.0
        try {
            e.setInputGainbyChannel(0, toDb(left))
            e.setInputGainbyChannel(1, toDb(right))
            // no 50/50 o efeito desliga e o áudio passa limpo
            e.setEnabled(balance != 50)
        } catch (t: Throwable) {
            lastError = t.javaClass.simpleName + ": " + (t.message ?: "")
        }
    }

    private fun toDb(g: Double): Float =
        if (g < 0.001) -80f else (20.0 * log10(g)).toFloat()
}
