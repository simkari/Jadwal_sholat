package com.example.jadwal_sholat

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class RescheduleWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        PrayerAlarmScheduler.scheduleAlarmsForSavedLocation(applicationContext)
        JadwalWidgetProvider.updateAllWidgets(applicationContext)
        return Result.success()
    }
}
