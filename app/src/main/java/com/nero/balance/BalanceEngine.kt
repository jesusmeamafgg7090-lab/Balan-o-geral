ñpackage com.nero.balance

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import kotlin.math.log10

class BalanceEngine {

    companion object {
        // prioridade alta para tomar o controle se outro app já estiver na sessão global
        private const val PRIORITY = 10000
    }

    private var dp: DynamicsProcessing? = null
    private var mode = 1 // 1 = ganho de entrada, 2 = bandas do EQ
    private var balance = 50

    @Volatile
    var lastError: String? = null

    fun start(initialBalance: Int): Boolean {
        release()
        balance = initialBalance.coerceIn(0, 100)
        val log = StringBuilder()
        log.append("DP existe no sistema: ").append(hasDynamicsProcessing()).append("\n")

        val creators: List<Pair<String, () -> DynamicsProcessing>> = listOf(
            "padrão" to { DynamicsProcessing(PRIORITY, 0, null) },
            "2 canais" to { DynamicsProcessing(PRIORITY, 0, customConfig()) }
        )

        for ((name, create) in creators) {
            var created: DynamicsProcessing? = null
            try {
                created = create()
            } catch (t: Throwable) {
                log.append(name).append(" criar: ").append(describe(t)).append("\n")
            }
            val effect = created ?: continue

            for (m in 1..2) {
                try {
                    if (!effect.hasControl()) {
                        throw IllegalStateException("sem controle do efeito")
                    }
                    dp = effect
                    mode = m
                    effect.setEnabled(true)
                    setGains(effect, -1f, -1f) // teste com ganho diferente de zero
                    push()
                    lastError = null
                    return true
                } catch (t: Throwable) {
                    log.append(name).append(" método ").append(m).append(": ")
                        .append(describe(t)).append("\n")
                }
            }
            dp = null
            try {
                effect.release()
            } catch (t: Throwable) {
            }
        }

        lastError = log.toString().trim()
        return false
    }

    fun setBalance(value: Int) {
        balance = value.coerceIn(0, 100)
        try {
            push()
        } catch (t: Throwable) {
            lastError = describe(t)
            release()
        }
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

    private fun push() {
        val e = dp ?: return
        val left = if (balance <= 50) 1.0 else (100 - balance) / 50.0
        val right = if (balance >= 50) 1.0 else balance / 50.0
        setGains(e, toDb(left), toDb(right))
        // no 50/50 o efeito desliga e o áudio passa limpo
        e.setEnabled(balance != 50)
    }

    private fun setGains(e: DynamicsProcessing, gl: Float, gr: Float) {
        if (mode == 1) {
            e.setInputGainbyChannel(0, gl)
            e.setInputGainbyChannel(1, gr)
        } else {
            setBands(e, 0, gl)
            setBands(e, 1, gr)
        }
    }

    private fun setBands(e: DynamicsProcessing, ch: Int, gain: Float) {
        val n = e.getPreEqByChannelIndex(ch).bandCount
        for (b in 0 until n) {
            val band = e.getPreEqBandByChannelIndex(ch, b)
            band.setEnabled(true)
            band.setGain(gain)
            e.setPreEqBandByChannelIndex(ch, b, band)
        }
    }

    private fun customConfig(): DynamicsProcessing.Config =
        DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true, 1,
            false, 0,
            false, 0,
            false
        ).build()

    private fun hasDynamicsProcessing(): String =
        try {
            val list = AudioEffect.queryEffects()
            if (list == null) "?"
            else if (list.any { it.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING }) "sim"
            else "NÃO"
        } catch (t: Throwable) {
            "?"
        }

    private fun toDb(g: Double): Float =
        if (g < 0.001) -80f else (20.0 * log10(g)).toFloat()

    private fun describe(t: Throwable): String =
        t.javaClass.simpleName + ": " + (t.message ?: "")
}
