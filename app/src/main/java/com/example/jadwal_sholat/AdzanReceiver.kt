package com.example.jadwal_sholat

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class AdzanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == PrayerAlarmScheduler.ACTION_DAILY_RESCHEDULE) {
            PrayerAlarmScheduler.scheduleAlarmsForSavedLocation(context)
            JadwalWidgetProvider.updateAllWidgets(context)
            return
        }

        val namaSholat = intent.getStringExtra("NAMA_SHOLAT") ?: "Sholat"
        val pesan = intent.getStringExtra("PESAN") ?: "Telah masuk waktu sholat $namaSholat."

        tampilkanNotifikasi(context, namaSholat, pesan)
        PrayerAlarmScheduler.scheduleAlarmsForSavedLocation(context)
        JadwalWidgetProvider.updateAllWidgets(context)
    }

    private fun tampilkanNotifikasi(context: Context, judul: String, pesan: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "adzan_channel_custom" // Ganti ID agar sistem Android me-reset aturan suaranya

        // Path / Alamat ke file MP3 Adzan kustom di folder res/raw
        val soundUri = Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + context.packageName + "/" + R.raw.suara_adzan)

        // Untuk Android 8.0 (Oreo) ke atas, wajib membuat Notification Channel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Pengingat Waktu Sholat (Suara Adzan)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Channel untuk notifikasi waktu sholat dan imsak dengan suara asli"

                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM) // Pakai ALARM agar tetap bunyi meskipun HP di-silent
                    .build()

                setSound(soundUri, audioAttributes)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Intent agar ketika notifikasi diklik, aplikasi terbuka
        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Membangun tampilan notifikasi
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round) // Menggunakan icon aplikasi
            .setContentTitle(judul)
            .setContentText(pesan)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSound(soundUri) // Pastikan builder juga dipasangkan suara kustom
            .setContentIntent(pendingIntent)

        // Tampilkan notifikasi (gunakan ID unik berdasarkan nama agar tidak menumpuk dengan yang sama)
        notificationManager.notify(judul.hashCode(), builder.build())
    }
}
