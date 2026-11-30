package com.example.jadwal_sholat

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.batoulapps.adhan.*
import com.batoulapps.adhan.data.DateComponents
import java.text.SimpleDateFormat
import java.util.*

class JadwalWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // Tombol refresh ditekan
        if (intent.action == "UPDATE_WIDGET") {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, JadwalWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            onUpdate(context, appWidgetManager, appWidgetIds)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, JadwalWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (appWidgetIds.isNotEmpty()) {
                for (appWidgetId in appWidgetIds) {
                    updateAppWidget(context, appWidgetManager, appWidgetId)
                }
            }
        }

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_jadwal)

            // Membaca lokasi terakhir
            val prefs = context.getSharedPreferences(PrayerAlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE)
            val latStr = prefs.getString(PrayerAlarmScheduler.KEY_LAST_LAT, "0.0")
            val lonStr = prefs.getString(PrayerAlarmScheduler.KEY_LAST_LON, "0.0")
            val lokasiStr = prefs.getString(PrayerAlarmScheduler.KEY_LAST_CITY, "Lokasi: Buka aplikasi dulu") ?: "Lokasi: -"

            val lat = latStr?.toDoubleOrNull() ?: 0.0
            val lon = lonStr?.toDoubleOrNull() ?: 0.0

            views.setTextViewText(R.id.tvWidgetLokasi, lokasiStr)

            // Hitung Tanggal Hijriah
            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
            val tglMasehi = dateFormat.format(Date())
            var tglHijriah = ""

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && lat != 0.0) {
                val islamicCalendar = android.icu.util.IslamicCalendar()
                val hari = islamicCalendar.get(android.icu.util.Calendar.DATE)
                val bulanInt = islamicCalendar.get(android.icu.util.Calendar.MONTH)
                val tahun = islamicCalendar.get(android.icu.util.Calendar.YEAR)
                val namaBulanHijriah = arrayOf("Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir", "Jumadil Awal", "Jumadil Akhir", "Rajab", "Sya'ban", "Ramadhan", "Syawal", "Dzulqa'dah", "Dzulhijjah")
                val bulanString = if (bulanInt in 0..11) namaBulanHijriah[bulanInt] else ""
                tglHijriah = "$hari $bulanString $tahun H"
            }
            views.setTextViewText(R.id.tvWidgetTanggal, if(tglHijriah.isNotEmpty()) "$tglMasehi | $tglHijriah" else tglMasehi)

            // Hitung Waktu Sholat Jika Ada Koordinat
            if (lat != 0.0 && lon != 0.0) {
                val coordinates = Coordinates(lat, lon)
                val params = PrayerAlarmScheduler.createKemenagParameters()

                val today = DateComponents.from(Date())
                val prayerTimes = PrayerTimes(coordinates, today, params)
                val nextPrayer = prayerTimes.nextPrayer()

                val timeFormat = SimpleDateFormat("HH.mm", Locale("id", "ID"))

                if (nextPrayer != Prayer.NONE) {
                    val nextTime = prayerTimes.timeForPrayer(nextPrayer)
                    val nama = getNamaSholat(nextPrayer)
                    views.setTextViewText(R.id.tvWidgetSholatTitle, "Menuju Waktu $nama")
                    views.setTextViewText(R.id.tvWidgetNextSholat, timeFormat.format(nextTime))

                    // Hitung Countdown
                    val sisaMilis = nextTime.time - Date().time
                    val jam = sisaMilis / (1000 * 60 * 60)
                    val menit = (sisaMilis % (1000 * 60 * 60)) / (1000 * 60)
                    views.setTextViewText(R.id.tvWidgetCountdown, "$jam Jam $menit Menit Lagi")
                } else {
                    // Besok
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                    val besok = PrayerTimes(coordinates, DateComponents.from(cal.time), params)
                    views.setTextViewText(R.id.tvWidgetSholatTitle, "Menuju Waktu Subuh (Besok)")
                    views.setTextViewText(R.id.tvWidgetNextSholat, timeFormat.format(besok.fajr))

                    val sisaMilis = besok.fajr.time - Date().time
                    val jam = sisaMilis / (1000 * 60 * 60)
                    val menit = (sisaMilis % (1000 * 60 * 60)) / (1000 * 60)
                    views.setTextViewText(R.id.tvWidgetCountdown, "$jam Jam $menit Menit Lagi")
                }
            }

            // Tombol Refresh action
            val intentUpdate = Intent(context, JadwalWidgetProvider::class.java)
            intentUpdate.action = "UPDATE_WIDGET"
            val pendingUpdate = PendingIntent.getBroadcast(
                context, 0, intentUpdate, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetRefresh, pendingUpdate)

            // Klik kotak widget untuk buka aplikasi
            val intentApp = Intent(context, MainActivity::class.java)
            val pendingApp = PendingIntent.getActivity(
                context, 1, intentApp, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetHeader, pendingApp)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun getNamaSholat(prayer: Prayer): String {
            return when (prayer) {
                Prayer.FAJR -> "Subuh"; Prayer.SUNRISE -> "Terbit"
                Prayer.DHUHR -> "Zuhur"; Prayer.ASR -> "Ashar"
                Prayer.MAGHRIB -> "Maghrib"; Prayer.ISHA -> "Isya"
                else -> ""
            }
        }
    }
}
