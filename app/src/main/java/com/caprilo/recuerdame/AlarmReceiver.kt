package com.caprilo.recuerdame

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val idAlarma = intent.getLongExtra("ALARM_ID", -1)
        val indexAlarma = intent.getIntExtra("ALARM_INDEX", -1)

        // Si es la vista previa de simulación (888), saltar filtros y abrir directo
        if (idAlarma == -1L || idAlarma == 888L) {
            lanzarPantallaAlarmaDirecta(context, idAlarma)
            return
        }

        // Consultar el JSON fresco en SharedPreferences en el segundo exacto del disparo
        val prefs = context.getSharedPreferences("RecuerdamePrefs", Context.MODE_PRIVATE)
        val jsonGuardado = prefs.getString("json_alarmas", "[]") ?: "[]"

        try {
            val jsonArray = JSONArray(jsonGuardado)
            for (i in 0 until jsonArray.length()) {
                val alarmaObj = jsonArray.getJSONObject(i)
                if (alarmaObj.getLong("id") == idAlarma) {

                    val estadoActual = alarmaObj.optInt("estado", 1)

                    // Si el estado es 0 (Apagada), el hilo aborta aquí y se destruye el disparo
                    if (estadoActual == 0) return

                    // MODO MIXTO / INHIBIDO: Si el estado es 2, se salta la alarma de hoy
                    if (estadoActual == 2) {
                        // 1. Regresar la alarma automáticamente al estado ACTIVA (1) para mañana
                        alarmaObj.put("estado", 1)
                        prefs.edit().putString("json_alarmas", jsonArray.toString()).apply()

                        // 2. Agendar silenciosamente la repetición para las próximas 24 horas usando los 5 parámetros corregidos
                        reprogramarParaManana(context, idAlarma, indexAlarma, alarmaObj.getInt("hora"), alarmaObj.getInt("minuto"))

                        // Emitir la señal de refresco local para que la MainActivity pase a negro si está abierta
                        context.sendBroadcast(Intent("ACCION_REFRESCAR_INTERFAZ"))
                        return
                    }

                    // Validación tradicional de días de la semana (Lunes a Domingo)
                    val diasArray = alarmaObj.optJSONArray("diasSemana")
                    if (diasArray != null && diasArray.length() == 7) {
                        val calendarAhora = Calendar.getInstance()
                        val diaDeLaSemanaAndroid = calendarAhora.get(Calendar.DAY_OF_WEEK)

                        val indexNativoNUESTRO = when (diaDeLaSemanaAndroid) {
                            Calendar.MONDAY -> 0
                            Calendar.TUESDAY -> 1
                            Calendar.WEDNESDAY -> 2
                            Calendar.THURSDAY -> 3
                            Calendar.FRIDAY -> 4
                            Calendar.SATURDAY -> 5
                            Calendar.SUNDAY -> 6
                            else -> 0
                        }

                        val estaActivoHoy = diasArray.getBoolean(indexNativoNUESTRO)
                        var tieneDiasActivos = false
                        for (j in 0..6) { if (diasArray.getBoolean(j)) tieneDiasActivos = true }

                        // Si el usuario configuró días y HOY no le toca sonar, postergar silenciosamente
                        if (tieneDiasActivos && !estaActivoHoy) {
                            reprogramarParaManana(context, idAlarma, indexAlarma, alarmaObj.getInt("hora"), alarmaObj.getInt("minuto"))
                            return
                        }
                    }
                    break // Alarma localizada y procesada, salimos del bucle
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Si pasó todos los filtros de validación y está activa (1), se despliega la pantalla clásica
        lanzarPantallaAlarmaDirecta(context, idAlarma)
    }

    private fun lanzarPantallaAlarmaDirecta(context: Context, idAlarma: Long) {
        val intentAlarma = Intent(context, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("ALARM_ID", idAlarma)
        }
        try {
            context.startActivity(intentAlarma)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun reprogramarParaManana(context: Context, id: Long, index: Int, hora: Int, minuto: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("ALARM_ID", id)
            putExtra("ALARM_INDEX", index)
            `package` = context.packageName
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE

        // La reprogramación se ancla de forma segura al índice numérico "index" limpio de desbordamientos
        val pi = PendingIntent.getBroadcast(context, index, intent, flags)

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hora)
            set(Calendar.MINUTE, minuto)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DATE, 1) // Avanzar exactas 24 horas en el reloj
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(calendar.timeInMillis, pi), pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pi)
        }
    }
}
