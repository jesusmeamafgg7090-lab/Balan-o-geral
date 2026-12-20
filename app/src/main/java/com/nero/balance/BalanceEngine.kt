package com.nero.balance

import android.content.Context
import android.provider.Settings

class BalanceEngine(private val ctx: Context) {
    @Volatile var lastError: String? = null
    private var alive = false

    fun start(initialBalance: Int): Boolean {
        if (!Settings.System.canWrite(ctx)) {
            lastError = "Falta permissão: Modificar configurações do sistema"
            return false
        }
        alive = true
        setBalance(initialBalance)
        return alive
    }

    fun setBalance(value: Int) {
        try {
            val f = (value.coerceIn(0, 100) - 50) / 50f // 0..100 -> -1..1
            Settings.System.putFloat(ctx.contentResolver, "master_balance", f)
            lastError = null
        } catch (t: Throwable) {
            lastError = t.javaClass.simpleName + ": " + (t.message ?: "")
            alive = false
        }
    }

    fun isAlive() = alive
    fun release() { alive = false }
}
