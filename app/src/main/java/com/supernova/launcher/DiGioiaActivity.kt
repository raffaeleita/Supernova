package com.supernova.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// Launcher Di Gioia: "Angolo Di Gioia", la schermata personale di Raffaele
// sopra la base Supernova. Allarme batteria, note veloci e scorciatoie a
// Remindio, lavoro, radio e calendario. Grafica tutta da codice.
class DiGioiaActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("launcher_digioia", MODE_PRIVATE) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun label(text: String, size: Float, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0x33FFFFFF, 22)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(16), dp(8), dp(16), dp(8))
        layoutParams = lp
    }

    private fun bigButton(text: String, color: Int, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(Color.WHITE)
            background = rounded(color, 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(dp(16), dp(6), dp(16), dp(6))
            layoutParams = lp
            setOnClickListener { action() }
        }

    private fun openApp(vararg needles: String) {
        val pm = packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = pm.queryIntentActivities(main, 0).firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            needles.any { label.contains(it) || pkg.contains(it) }
        }
        if (found == null) {
            Toast.makeText(this, "App non trovata sul telefono", Toast.LENGTH_SHORT).show()
            return
        }
        val launch = pm.getLaunchIntentForPackage(found.activityInfo.packageName)
        if (launch == null) {
            Toast.makeText(this, "App non trovata sul telefono", Toast.LENGTH_SHORT).show()
        } else {
            startActivity(launch)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF141E46.toInt(), 0xFF3B1D6E.toInt(), 0xFF0B5E6B.toInt())
            )
            setPadding(0, dp(28), 0, dp(28))
        }

        root.addView(label("🪐 Angolo Di Gioia", 32f, true).apply { gravity = Gravity.CENTER })
        root.addView(label("Le tue cose, Raffaele, in un posto solo", 15f).apply {
            gravity = Gravity.CENTER
        })

        // Allarme batteria
        val batteryCard = card()
        batteryCard.addView(label("⏰ Allarme batteria", 20f, true))
        batteryCard.addView(
            label("Quando la carica arriva a questa percentuale suona come una sveglia, così stacchi il caricatore.", 14f)
        )
        val pctField = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("batteryAlarm", 80).toString())
            setTextColor(Color.BLACK)
            background = rounded(0xF2FFFFFF.toInt(), 14)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            gravity = Gravity.CENTER
            textSize = 20f
        }
        batteryCard.addView(pctField)
        root.addView(batteryCard)
        root.addView(bigButton("⏰ Attiva allarme batteria", 0xFFB7791F.toInt()) {
            val value = pctField.text.toString().toIntOrNull()?.coerceIn(10, 100) ?: 80
            prefs.edit().putInt("batteryAlarm", value).apply()
            startForegroundService(Intent(this, BatteryAlarmService::class.java))
            Toast.makeText(this, "Allarme attivo al $value%", Toast.LENGTH_LONG).show()
        })
        root.addView(bigButton("🔕 Spegni allarme batteria", 0xFF475569.toInt()) {
            stopService(Intent(this, BatteryAlarmService::class.java))
            Toast.makeText(this, "Allarme batteria spento", Toast.LENGTH_SHORT).show()
        })

        // Note e impegni veloci
        val notesCard = card()
        notesCard.addView(label("📝 Note e impegni veloci", 20f, true))
        val notesField = EditText(this).apply {
            hint = "Esempio: fare la spesa, chiamare…"
            setText(prefs.getString("quickNotes", ""))
            minLines = 4
            gravity = Gravity.TOP
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            background = rounded(0xF2FFFFFF.toInt(), 14)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        notesCard.addView(notesField)
        root.addView(notesCard)
        root.addView(bigButton("💾 Salva nota", 0xFF0E7490.toInt()) {
            prefs.edit().putString("quickNotes", notesField.text.toString().trim()).apply()
            Toast.makeText(this, "Nota salvata", Toast.LENGTH_SHORT).show()
        })

        // Scorciatoie
        root.addView(bigButton("🧹 Angolo Lavoro — DI GIOIA SERVICE LAVORI", 0xFF1D4ED8.toInt()) {
            openApp("gioia", "lavori")
        })
        root.addView(bigButton("📻 Angolo Radio", 0xFFBE185D.toInt()) {
            openApp("radio", "tunein", "spotify", "music", "musica")
        })
        root.addView(bigButton("🔔 Remindio", 0xFF7C3AED.toInt()) {
            openApp("remindio")
        })
        root.addView(bigButton("📅 Impegni di oggi — Calendario", 0xFF047857.toInt()) {
            openApp("calendario", "calendar")
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
