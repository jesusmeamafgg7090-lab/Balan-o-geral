package com.nero.balance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var slider: BalanceSlider
    private lateinit var leftNum: TextView
    private lateinit var rightNum: TextView
    private lateinit var statusView: TextView

    private val poll = object : Runnable {
        override fun run() {
            statusView.text = BalanceService.status
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun save(v: Int) {
        getSharedPreferences(BalanceService.PREFS, MODE_PRIVATE)
            .edit().putInt(BalanceService.KEY, v).apply()
        leftNum.text = (100 - v).toString()
        rightNum.text = v.toString()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0D0D0D")
        window.navigationBarColor = Color.parseColor("#0D0D0D")

        val saved = getSharedPreferences(BalanceService.PREFS, MODE_PRIVATE)
            .getInt(BalanceService.KEY, 50)
        val orange = Color.parseColor("#FF7A00")
        val gray = Color.parseColor("#9A9A9A")
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#0D0D0D"))
        root.setPadding(dp(24), dp(72), dp(24), dp(24))

        root.addView(label("Balanço de som esquerdo/direito", 26f, Color.WHITE, true))
        val sub = label("Ajuste o equilíbrio do som entre o lado esquerdo e o direito.", 15f, gray)
        sub.setPadding(0, dp(8), 0, dp(48))
        root.addView(sub)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(label("L", 18f, Color.WHITE, true))
        slider = BalanceSlider(this)
        row.addView(slider, LinearLayout.LayoutParams(0, dp(72), 1f))
        row.addView(label("R", 18f, Color.WHITE, true))
        root.addView(row, LinearLayout.LayoutParams(match, wrap))

        val nums = LinearLayout(this)
        nums.orientation = LinearLayout.HORIZONTAL
        nums.setPadding(dp(8), dp(24), dp(8), 0)
        leftNum = label("50", 40f, orange, true)
        rightNum = label("50", 40f, orange, true)
        rightNum.gravity = Gravity.END
        nums.addView(leftNum, LinearLayout.LayoutParams(0, wrap, 1f))
        nums.addView(rightNum, LinearLayout.LayoutParams(0, wrap, 1f))
        root.addView(nums, LinearLayout.LayoutParams(match, wrap))

        val reset = Button(this)
        reset.text = "Centralizar (50 / 50)"
        reset.setOnClickListener {
            slider.value = 50
            save(50)
        }
        val resetLp = LinearLayout.LayoutParams(match, wrap)
        resetLp.topMargin = dp(32)
        root.addView(reset, resetLp)

        statusView = label("", 14f, gray)
        statusView.setPadding(0, dp(32), 0, 0)
        root.addView(statusView)

        val tip = label(
            "Para ficar sempre ativo: Configurações > Apps > Balanço > Bateria > Sem restrições.",
            12f, Color.parseColor("#6A6A6A")
        )
        tip.setPadding(0, dp(16), 0, 0)
        root.addView(tip)

        slider.value = saved
        leftNum.text = (100 - saved).toString()
        rightNum.text = saved.toString()
        slider.onChange = { v -> save(v) }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        try {
            startForegroundService(Intent(this, BalanceService::class.java))
        } catch (t: Throwable) {
            BalanceService.status = "Não consegui iniciar o serviço: " + t.javaClass.simpleName
        }

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(poll)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(poll)
    }
}
