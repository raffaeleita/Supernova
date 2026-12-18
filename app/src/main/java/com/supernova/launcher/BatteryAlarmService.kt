package com.supernova.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast

// Launcher Di Gioia: suona come una sveglia quando la carica raggiunge la
// percentuale scelta da Raffaele (default 80), cosi puo staccare il
// caricatore. Si ferma da solo quando stacca o dopo 60 secondi.
class BatteryAlarmService : Service() {
    private var player: MediaPlayer? = null
    private var fired = false
    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val pct = if (scale > 0) level * 100 / scale else -1
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val target = getSharedPreferences("launcher_digioia", MODE_PRIVATE)
                .getInt("batteryAlarm", 80)
            if (charging && pct >= target && !fired) {
                fired = true
                ring(pct)
            }
            if (!charging || pct < target - 2) {
                fired = false
                stopRing()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            "battery_alarm", "Allarme batteria", NotificationManager.IMPORTANCE_LOW
        )
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
        val notification = buildNotification("Allarme batteria attivo",
            "Ti avviso quando la carica arriva alla percentuale scelta")
        startForeground(7, notification)
        registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    private fun buildNotification(title: String, text: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 8,
            Intent(this, BatteryAlarmService::class.java).setAction("STOP_RING"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = PendingIntent.getActivity(
            this, 9, Intent(this, DiGioiaActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, "battery_alarm")
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "STOP", stopIntent)
            .build()
    }

    private fun ring(pct: Int) {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            player = MediaPlayer().apply {
                setDataSource(this@BatteryAlarmService, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                prepare()
                start()
            }
            (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600), 0)
            )
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(
                7, buildNotification("Batteria al $pct%!",
                    "Puoi staccare il caricatore. Premi STOP per fermare l'allarme"))
            Toast.makeText(
                this, "Batteria al $pct%! Puoi staccare il caricatore", Toast.LENGTH_LONG
            ).show()
            handler.postDelayed({ stopRing() }, 60_000)
        }
    }

    private fun stopRing() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.cancel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_RING") {
            stopRing()
            Toast.makeText(this, "Allarme fermato", Toast.LENGTH_SHORT).show()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopRing()
        runCatching { unregisterReceiver(receiver) }
        super.onDestroy()
    }
}
