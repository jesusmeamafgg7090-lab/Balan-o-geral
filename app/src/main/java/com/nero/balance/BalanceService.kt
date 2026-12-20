package com.nero.balance

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class BalanceService : Service() {

    companion object {
        const val PREFS = "nero_balance"
        const val KEY = "balance"
        private const val CHANNEL = "nero_balance_channel"
        private const val NOTIF_ID = 1

        @Volatile
        var status: String = "Iniciando…"
    }

    private val engine = BalanceEngine()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var audio: AudioManager
    private var started = false

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY) {
            engine.setBalance(prefs.getInt(KEY, 50))
            refreshStatus()
        }
    }

    // fone entrou/saiu (cabo, bluetooth): recria o efeito para ele não se perder
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            scheduleRestart()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            scheduleRestart()
        }
    }

    private val restartTask = Runnable { restartEngine() }

    private val watchdog = object : Runnable {
        override fun run() {
            if (!engine.isAlive()) restartEngine()
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val ch = NotificationChannel(CHANNEL, "Balanço de som", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        if (!started) {
            started = true
            prefs.registerOnSharedPreferenceChangeListener(prefListener)
            audio.registerAudioDeviceCallback(deviceCallback, handler)
            restartEngine()
            handler.postDelayed(watchdog, 15_000)
        }
        return START_STICKY
    }

    private fun goForeground() {
        try {
            val open = PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val n = Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Balanço de som ativo")
                .setContentText("Toque para ajustar esquerdo/direito")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (t: Throwable) {
            status = "Aviso: " + t.javaClass.simpleName
        }
    }

    private fun restartEngine() {
        engine.start(prefs.getInt(KEY, 50))
        refreshStatus()
    }

    private fun scheduleRestart() {
        handler.removeCallbacks(restartTask)
        handler.postDelayed(restartTask, 800)
    }

    private fun refreshStatus() {
        val b = prefs.getInt(KEY, 50)
        status = if (engine.isAlive()) {
            if (b == 50) "Ativo • centralizado (áudio sem alteração)"
            else "Ativo • balanço aplicado"
        } else {
            "Efeito indisponível: " + (engine.lastError ?: "sem controle do efeito")
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (started) {
            try {
                prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
                audio.unregisterAudioDeviceCallback(deviceCallback)
            } catch (t: Throwable) {
            }
        }
        engine.release()
        status = "Parado"
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            context.startForegroundService(Intent(context, BalanceService::class.java))
        } catch (t: Throwable) {
        }
    }
}
