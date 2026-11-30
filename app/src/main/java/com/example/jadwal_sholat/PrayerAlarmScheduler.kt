package com.example.jadwal_sholat

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object PrayerAlarmScheduler {

    const val PREFS_NAME = "AlarmPrefs"
    const val KEY_LAST_LAT = "LAST_LAT"
    const val KEY_LAST_LON = "LAST_LON"
    const val KEY_LAST_CITY = "LAST_CITY"
    const val KEY_ASKED_EXACT_ALARM = "ASKED_EXACT_ALARM"

    const val ACTION_DAILY_RESCHEDULE = "com.example.jadwal_sholat.ACTION_DAILY_RESCHEDULE"
    private const val MIDNIGHT_REQUEST_CODE = 99001
    private const val PERIODIC_WORK_NAME = "jadwal_sholat_daily_reschedule"

    fun getTimeZoneLabel(timeZone: TimeZone = TimeZone.getDefault()): String {
        val id = timeZone.id
        return when {
            id == "Asia/Jakarta" || id == "Asia/Pontianak" -> "WIB"
            id == "Asia/Makassar" || id == "Asia/Ujung_Pandang" -> "WITA"
            id == "Asia/Jayapura" -> "WIT"
            else -> {
                val rawOffsetHours = timeZone.getOffset(System.currentTimeMillis()) / (1000 * 60 * 60)
                when (rawOffsetHours) {
                    7 -> "WIB"
                    8 -> "WITA"
                    9 -> "WIT"
                    else -> timeZone.getDisplayName(false, TimeZone.SHORT, Locale.getDefault())
                }
            }
        }
    }

    fun createKemenagParameters(): CalculationParameters {
        return CalculationMethod.SINGAPORE.parameters.apply {
            fajrAngle = 20.0
            ishaAngle = 18.0
            madhab = Madhab.SHAFI
            adjustments.fajr = 2
            adjustments.dhuhr = 2
            adjustments.asr = 2
            adjustments.maghrib = 2
            adjustments.isha = 2
        }
    }

    fun scheduleAlarmsForSavedLocation(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lat = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull() ?: return false
        val lon = prefs.getString(KEY_LAST_LON, null)?.toDoubleOrNull() ?: return false
        if (lat == 0.0 && lon == 0.0) return false

        scheduleAlarms(context, lat, lon)
        return true
    }

    fun scheduleAlarms(context: Context, lat: Double, lon: Double) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val coordinates = Coordinates(lat, lon)
        val params = createKemenagParameters()

        val now = Date()
        val today = DateComponents.from(now)
        val todayPrayers = PrayerTimes(coordinates, today, params)

        val tomorrowCal = Calendar.getInstance().apply {
            time = now
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val tomorrowPrayers = PrayerTimes(coordinates, DateComponents.from(tomorrowCal.time), params)

        val dhuhaToday = Calendar.getInstance().apply {
            time = todayPrayers.sunrise
            add(Calendar.MINUTE, 20)
        }.time
        val dhuhaTomorrow = Calendar.getInstance().apply {
            time = tomorrowPrayers.sunrise
            add(Calendar.MINUTE, 20)
        }.time

        val prayerSlots = listOf(
            Triple("Subuh", todayPrayers.fajr, tomorrowPrayers.fajr),
            Triple("Terbit", todayPrayers.sunrise, tomorrowPrayers.sunrise),
            Triple("Dhuha", dhuhaToday, dhuhaTomorrow),
            Triple("Zuhur", todayPrayers.dhuhr, tomorrowPrayers.dhuhr),
            Triple("Ashar", todayPrayers.asr, tomorrowPrayers.asr),
            Triple("Maghrib", todayPrayers.maghrib, tomorrowPrayers.maghrib),
            Triple("Isya", todayPrayers.isha, tomorrowPrayers.isha)
        )

        for ((nama, todayTime, tomorrowTime) in prayerSlots) {
            if (prefs.getBoolean(nama, true)) {
                val targetTime = if (todayTime.after(now)) todayTime else tomorrowTime
                scheduleSingleAlarm(context, targetTime, nama)
            } else {
                cancelAlarm(context, nama)
            }
        }

        scheduleDailyMidnightReschedule(context)
        ensurePeriodicWork(context)
    }

    fun scheduleSingleAlarm(context: Context, waktu: Date, namaSholat: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AdzanReceiver::class.java).apply {
            putExtra("NAMA_SHOLAT", namaSholat)
            putExtra("PESAN", "Telah masuk waktu sholat $namaSholat.")
        }

        val requestCode = namaSholat.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrFallback(alarmManager, waktu.time, pendingIntent)
    }

    fun cancelAlarm(context: Context, namaSholat: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AdzanReceiver::class.java)
        val requestCode = namaSholat.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleDailyMidnightReschedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val intent = Intent(context, AdzanReceiver::class.java).apply {
            action = ACTION_DAILY_RESCHEDULE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrFallback(alarmManager, nextMidnight.timeInMillis, pendingIntent)
    }

    fun ensurePeriodicWork(context: Context) {
        val workRequest = PeriodicWorkRequestBuilder<RescheduleWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun scheduleExactOrFallback(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } catch (_: SecurityException) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
