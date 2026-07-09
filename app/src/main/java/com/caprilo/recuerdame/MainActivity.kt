package com.caprilo.recuerdame

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class MainActivity : ComponentActivity() {

    private lateinit var textViewEstado: TextView
    private lateinit var btnImportarJson: Button
    private lateinit var btnExportarJson: Button
    private lateinit var btnCrearNuevaAlarma: Button
    private lateinit var layoutAlarmasActuales: LinearLayout

    private val handlerRefrescoVisual = android.os.Handler(android.os.Looper.getMainLooper())

    private val tareaConsultaInterna = object : Runnable {
        override fun run() {
            actualizarInterfazYAlarmas()
            handlerRefrescoVisual.postDelayed(this, 2000)
        }
    }

    private val selectorJsonImportarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val inputStream = contentResolver.openInputStream(uri)
                var textoJsonNuevo = inputStream?.bufferedReader()?.use { it.readText() }?.trim()
                if (!textoJsonNuevo.isNullOrEmpty()) {
                    if (textoJsonNuevo.startsWith("\ufeff")) textoJsonNuevo = textoJsonNuevo.substring(1)
                    val jsonArrayNuevo = JSONArray(textoJsonNuevo)
                    val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
                    val jsonArrayActual = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")

                    for (i in 0 until jsonArrayNuevo.length()) {
                        val alarmaObj = jsonArrayNuevo.getJSONObject(i)
                        alarmaObj.put("id", System.currentTimeMillis() + i)
                        if (!alarmaObj.has("estado")) alarmaObj.put("estado", 1)
                        jsonArrayActual.put(alarmaObj)
                    }
                    prefs.edit().putString("json_alarmas", jsonArrayActual.toString()).apply()
                    actualizarInterfazYAlarmas()
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }
    private val selectorJsonExportarLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
                val jsonArrayOriginal = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
                val jsonArrayLimpioParaExportar = JSONArray()
                for (i in 0 until jsonArrayOriginal.length()) {
                    val alarmaLimpia = JSONObject(jsonArrayOriginal.getJSONObject(i).toString())
                    alarmaLimpia.remove("id")
                    jsonArrayLimpioParaExportar.put(alarmaLimpia)
                }
                contentResolver.openOutputStream(uri)?.use { it.write(jsonArrayLimpioParaExportar.toString(2).toByteArray()) }
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        verificarPermisosAlarma()

        val scrollViewRaiz = ScrollView(this).apply { setBackgroundColor(Color.WHITE) }
        val layoutPrincipal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
        textViewEstado = TextView(this).apply { textSize = 16f; text = "Total de alarmas: 0"; gravity = Gravity.CENTER; setTextColor(Color.BLACK); setPadding(0, 0, 0, 24) }

        val layoutBotonesArchivos = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnImportarJson = Button(this).apply { text = "IMPORTAR"; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(0, 0, 12, 0) }; setOnClickListener { selectorJsonImportarLauncher.launch("*/*") } }
        btnExportarJson = Button(this).apply { text = "EXPORTAR"; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(12, 0, 0, 0) }; setOnClickListener { selectorJsonExportarLauncher.launch("mis_alarmas_recuerdame.json") } }
        layoutBotonesArchivos.addView(btnImportarJson); layoutBotonesArchivos.addView(btnExportarJson)

        btnCrearNuevaAlarma = Button(this).apply { text = "+ DISEÑAR NUEVA ALARMA"; setBackgroundColor(Color.parseColor("#34A853")); setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 130).apply { setMargins(0, 24, 0, 24) }; setOnClickListener { startActivity(Intent(this@MainActivity, ConfigActivity::class.java)) } }
        layoutAlarmasActuales = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        layoutPrincipal.addView(textViewEstado); layoutPrincipal.addView(layoutBotonesArchivos); layoutPrincipal.addView(btnCrearNuevaAlarma); layoutPrincipal.addView(layoutAlarmasActuales)
        scrollViewRaiz.addView(layoutPrincipal); setContentView(scrollViewRaiz)
    }

    override fun onResume() {
        super.onResume()
        handlerRefrescoVisual.post(tareaConsultaInterna)
    }

    override fun onPause() {
        super.onPause()
        handlerRefrescoVisual.removeCallbacks(tareaConsultaInterna)
    }
    private fun actualizarInterfazYAlarmas() {
        val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
        val jsonGuardado = prefs.getString("json_alarmas", "[]") ?: "[]"
        layoutAlarmasActuales.removeAllViews()
        try {
            val jsonArray = JSONArray(jsonGuardado)
            textViewEstado.text = "Total de alarmas guardadas: ${jsonArray.length()}"

            for (i in 0 until jsonArray.length()) {
                val alarma = jsonArray.getJSONObject(i)
                val id = alarma.getLong("id")
                val horaStr = String.format("%02d:%02d", alarma.getInt("hora"), alarma.getInt("minuto"))
                val estadoActual = alarma.optInt("estado", 1)
                val nombreOpcional = alarma.optString("nombre", "").trim()
                val textoBase = if (nombreOpcional.isNotEmpty()) "$nombreOpcional - $horaStr" else "Alarma $horaStr"

                val itemLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(16, 24, 16, 24); gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.parseColor("#FAFAFA")) }
                val checkBoxTriEstado = CheckBox(this).apply {
                    isChecked = (estadoActual == 1 || estadoActual == 2)
                    if (estadoActual == 2) setButtonDrawable(android.R.drawable.checkbox_off_background)
                    setOnClickListener {
                        val sig = when (estadoActual) { 1 -> 2; 2 -> 0; else -> 1 }
                        ciclarEstadoAlarma(id, sig)
                    }
                }

                val layoutTextoClickeable = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { startActivity(Intent(this@MainActivity, ConfigActivity::class.java).apply { putExtra("EDIT_ALARM_ID", id) }) } }
                val txtInfo = TextView(this).apply { text = when(estadoActual){ 2 -> "⏳ [Inhibida] $textoBase"; 0 -> "💤 [Apagada] $textoBase"; else -> "⏰ $textoBase" }; textSize = 15f; setTextColor(when(estadoActual){ 2 -> Color.parseColor("#E65100"); 0 -> Color.GRAY; else -> Color.BLACK }) }
                layoutTextoClickeable.addView(txtInfo)

                val btnBorrar = Button(this).apply { text = "X"; setBackgroundColor(Color.parseColor("#BA1A1A")); setTextColor(Color.WHITE); setOnClickListener { eliminarAlarmaPorId(id) } }
                itemLayout.addView(checkBoxTriEstado); itemLayout.addView(layoutTextoClickeable); itemLayout.addView(btnBorrar); layoutAlarmasActuales.addView(itemLayout)
            }
            programarAlarmasDesdeTexto(this, jsonArray)
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun ciclarEstadoAlarma(targetId: Long, nuevoEstado: Int) {
        try {
            val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
            val jsonArray = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                if (obj.getLong("id") == targetId) { obj.put("estado", nuevoEstado); break }
            }
            prefs.edit().putString("json_alarmas", jsonArray.toString()).apply()
            actualizarInterfazYAlarmas()
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun eliminarAlarmaPorId(targetId: Long) {
        try {
            val prefs = getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
            val original = JSONArray(prefs.getString("json_alarmas", "[]") ?: "[]")
            val nuevo = JSONArray()
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(this, AlarmReceiver::class.java)
            for (i in 0 until original.length()) {
                val obj = original.getJSONObject(i)
                if (obj.getLong("id") == targetId) {
                    am.cancel(PendingIntent.getBroadcast(this, i, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))
                } else { nuevo.put(obj) }
            }
            prefs.edit().putString("json_alarmas", nuevo.toString()).apply()
            actualizarInterfazYAlarmas()
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun verificarPermisosAlarma() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply { data = android.net.Uri.parse("package:$packageName") }) } catch (e: Exception) {}
            }
            if (!Settings.canDrawOverlays(this)) {
                try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName"))) } catch (e: Exception) {}
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }
    }

    private fun programarAlarmasDesdeTexto(context: Context, jsonArray: JSONArray) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE

        for (k in 0 until 100) { am.cancel(PendingIntent.getBroadcast(context, k, intent, flags)) }

        for (i in 0 until jsonArray.length()) {
            val alarmaObj = jsonArray.getJSONObject(i)
            if (alarmaObj.optInt("estado", 1) == 0) continue

            val id = alarmaObj.getLong("id")
            val hora = alarmaObj.getInt("hora")
            val minuto = alarmaObj.getInt("minuto")

            val intentFinal = Intent(context, AlarmReceiver::class.java).apply { putExtra("ALARM_ID", id); putExtra("ALARM_INDEX", i); `package` = context.packageName }
            val pi = PendingIntent.getBroadcast(context, i, intentFinal, flags)
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hora); set(Calendar.MINUTE, minuto); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= Calendar.getInstance().timeInMillis) add(Calendar.DATE, 1)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) am.setAlarmClock(AlarmManager.AlarmClockInfo(calendar.timeInMillis, pi), pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pi)
        }
    }
}
