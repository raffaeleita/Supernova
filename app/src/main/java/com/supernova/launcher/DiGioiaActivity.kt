package com.supernova.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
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

    private fun openPackage(pkg: String): Boolean {
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        startActivity(launch)
        return true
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
        val batteriaViews = mutableListOf<View>(batteryCard)
        batteriaViews.add(bigButton("⏰ Attiva allarme batteria", 0xFFB7791F.toInt()) {
            val value = pctField.text.toString().toIntOrNull()?.coerceIn(10, 100) ?: 80
            prefs.edit().putInt("batteryAlarm", value).apply()
            startForegroundService(Intent(this, BatteryAlarmService::class.java))
            Toast.makeText(this, "Allarme attivo al $value%", Toast.LENGTH_LONG).show()
        })
        batteriaViews.add(bigButton("🔕 Spegni allarme batteria", 0xFF475569.toInt()) {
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
        val noteViews = mutableListOf<View>(notesCard)
        noteViews.add(bigButton("💾 Salva nota", 0xFF0E7490.toInt()) {
            prefs.edit().putString("quickNotes", notesField.text.toString().trim()).apply()
            Toast.makeText(this, "Nota salvata", Toast.LENGTH_SHORT).show()
        })
        noteViews.add(bigButton("🎤 Nota vocale — detta e la scrivo", 0xFFBE185D.toInt()) {
            val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Detta la tua nota")
            }
            runCatching { startActivityForResult(intent, 42) }
                .onFailure { Toast.makeText(this, "Riconoscimento vocale non disponibile", Toast.LENGTH_LONG).show() }
        })

        // Scorciatoie
        val lavoroViews = listOf<View>(bigButton("🧹 Angolo Lavoro — DI GIOIA SERVICE LAVORI", 0xFF1D4ED8.toInt()) {
            if (!openPackage("it.gioiaservice.lavori")) openApp("di gioia service", "gioia service lavori")
        })
        val radioViews = listOf<View>(bigButton("📻 Angolo Radio — Amaradio", 0xFFBE185D.toInt()) {
            openApp("amaradio")
        })
        val remindioViews = listOf<View>(bigButton("🔔 Remindio", 0xFF7C3AED.toInt()) {
            openApp("remindio")
        })
        val calendarioViews = listOf<View>(bigButton("📅 Impegni di oggi — Calendario", 0xFF047857.toInt()) {
            openApp("calendario", "calendar")
        })

        // Applica l'ordine sezioni salvato in Personalizza
        val sections = linkedMapOf(
            "batteria" to batteriaViews, "note" to noteViews,
            "lavoro" to lavoroViews, "radio" to radioViews,
            "remindio" to remindioViews, "calendario" to calendarioViews
        )
        val defaultOrder = listOf("batteria", "note", "lavoro", "radio", "remindio", "calendario")
        val savedOrder = prefs.getString("sectionOrder", null)
            ?.split(",")?.map { it.trim() }?.filter { it in sections }
            ?.distinct().orEmpty()
        val order = savedOrder + defaultOrder.filter { it !in savedOrder }
        for (key in order) sections[key]?.forEach { root.addView(it) }

        // Personalizza ordine sezioni
        val orderCard = card()
        orderCard.addView(label("🎨 Personalizza Angolo Di Gioia", 20f, true))
        orderCard.addView(label("Sposta le sezioni in alto o in basso a tuo piacimento: tocca una sezione per mandarla in cima.", 14f))
        root.addView(orderCard)
        val names = linkedMapOf(
            "batteria" to "⏰ Allarme batteria", "note" to "📝 Note e impegni veloci",
            "lavoro" to "🧹 Angolo Lavoro", "radio" to "📻 Angolo Radio",
            "remindio" to "🔔 Remindio", "calendario" to "📅 Impegni di oggi"
        )
        for ((key, name) in names) {
            root.addView(bigButton("⬆ Metti in cima: $name", 0xFF334155.toInt()) {
                val current = prefs.getString("sectionOrder", "batteria,note,lavoro,radio,remindio,calendario")!!
                    .split(",").toMutableList()
                current.remove(key); current.add(0, key)
                prefs.edit().putString("sectionOrder", current.joinToString(",")).apply()
                Toast.makeText(this, "$name in cima alla prossima apertura", Toast.LENGTH_LONG).show()
                recreate()
            })
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 42 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(
                android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                val old = prefs.getString("quickNotes", "").orEmpty()
                val merged = if (old.isBlank()) spoken else old + "\n" + spoken
                prefs.edit().putString("quickNotes", merged).apply()
                Toast.makeText(this, "Nota vocale salvata", Toast.LENGTH_SHORT).show()
                recreate()
            }
        }
    }
}
