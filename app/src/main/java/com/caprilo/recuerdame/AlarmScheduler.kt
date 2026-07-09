package com.caprilo.recuerdame

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import java.util.Calendar

object AlarmScheduler {
    fun programarAlarmasDesdeTexto(context: Context, jsonArray: JSONArray) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        for (i in 0 until jsonArray.length()) {
            val alarmaObj = jsonArray.getJSONObject(i)
            val id = alarmaObj.getLong("id")
            val hora = alarmaObj.getInt("hora")
            val minuto = alarmaObj.getInt("minuto")

            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra("ALARM_ID", id)
                `package` = context.packageName
            }

            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            }

            val pi = PendingIntent.getBroadcast(context, id.toInt(), intent, flags)
            val ahoraClon = Calendar.getInstance()

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hora)
                set(Calendar.MINUTE, minuto)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)

                if (timeInMillis <= ahoraClon.timeInMillis) {
                    add(Calendar.DATE, 1)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val alarmInfo = AlarmManager.AlarmClockInfo(calendar.timeInMillis, pi)
                am.setAlarmClock(alarmInfo, pi)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pi)
                }
            }
        }
    }
}
