package com.example.jadwal_sholat

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Prayer
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var tvLokasi: TextView
    private lateinit var tvWaktuAktif: TextView
    private lateinit var tvTanggal: TextView
    private lateinit var tvInfoKiblat: TextView
    private lateinit var tvKalibrasiKiblat: TextView
    private lateinit var tvNextPrayer: TextView
    private lateinit var tvLabelImsak: TextView
    private lateinit var tvLabelSubuh: TextView
    private lateinit var tvLabelTerbit: TextView
    private lateinit var tvLabelDhuha: TextView
    private lateinit var tvLabelZuhur: TextView
    private lateinit var tvLabelAshar: TextView
    private lateinit var tvLabelMaghrib: TextView
    private lateinit var tvLabelIsya: TextView
    private lateinit var tvImsak: TextView
    private lateinit var tvSubuh: TextView
    private lateinit var tvTerbit: TextView
    private lateinit var tvDhuha: TextView
    private lateinit var tvZuhur: TextView
    private lateinit var tvAshar: TextView
    private lateinit var tvMaghrib: TextView
    private lateinit var tvIsya: TextView
    private lateinit var imgKompasDial: ImageView
    private lateinit var imgPanahKiblat: ImageView
    private lateinit var btnSettings: ImageView

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var sensorManager: SensorManager
    private lateinit var sharedPreferences: SharedPreferences

    private var accelerometerData = FloatArray(3)
    private var magnetometerData = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false
    private var hasCompassSensor = true

    private var qiblaAngle = 294.5f // Default rata-rata arah kiblat Jawa Tengah
    private var isAlignedWithQibla = false

    private var lokasiLengkap: String = "" // Menyimpan alamat lengkap untuk ditampilkan saat diklik
    private var currentLat: Double? = null
    private var currentLon: Double? = null

    private var nextPrayerName: String = ""
    private var nextPrayerTime: Date? = null
    private var nextPrayerJamStr: String = "--.--"
    private var currentZoneLabel: String = "WIB"

    private val countdownHandler = Handler(Looper.getMainLooper())
    private val countdownRunnable = object : Runnable {
        override fun run() {
            updateCountdownUI()
            countdownHandler.postDelayed(this, 1000L)
        }
    }

    // Launcher untuk perizinan lokasi & notifikasi
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val locGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (locGranted) {
            ambilLokasiDanHitung()
        } else {
            Toast.makeText(this, "Izin lokasi diperlukan untuk jadwal & kiblat", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_main)

        val mainScrollView = findViewById<ScrollView>(R.id.mainScrollView)
        ViewCompat.setOnApplyWindowInsetsListener(mainScrollView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvLokasi = findViewById(R.id.tvLokasi)
        tvWaktuAktif = findViewById(R.id.tvWaktuAktif)
        tvTanggal = findViewById(R.id.tvTanggal)
        tvInfoKiblat = findViewById(R.id.tvInfoKiblat)
        tvKalibrasiKiblat = findViewById(R.id.tvKalibrasiKiblat)
        tvNextPrayer = findViewById(R.id.tvNextPrayer)
        tvLabelImsak = findViewById(R.id.tvLabelImsak)
        tvLabelSubuh = findViewById(R.id.tvLabelSubuh)
        tvLabelTerbit = findViewById(R.id.tvLabelTerbit)
        tvLabelDhuha = findViewById(R.id.tvLabelDhuha)
        tvLabelZuhur = findViewById(R.id.tvLabelZuhur)
        tvLabelAshar = findViewById(R.id.tvLabelAshar)
        tvLabelMaghrib = findViewById(R.id.tvLabelMaghrib)
        tvLabelIsya = findViewById(R.id.tvLabelIsya)
        tvImsak = findViewById(R.id.tvImsak)
        tvSubuh = findViewById(R.id.tvSubuh)
        tvTerbit = findViewById(R.id.tvTerbit)
        tvDhuha = findViewById(R.id.tvDhuha)
        tvZuhur = findViewById(R.id.tvZuhur)
        tvAshar = findViewById(R.id.tvAshar)
        tvMaghrib = findViewById(R.id.tvMaghrib)
        tvIsya = findViewById(R.id.tvIsya)
        imgKompasDial = findViewById(R.id.imgKompasDial)
        imgPanahKiblat = findViewById(R.id.imgPanahKiblat)
        btnSettings = findViewById(R.id.btnSettings)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        sharedPreferences = getSharedPreferences(PrayerAlarmScheduler.PREFS_NAME, MODE_PRIVATE)
        PrayerAlarmScheduler.ensurePeriodicWork(this)

        btnSettings.setOnClickListener {
            tampilkanBottomSheetPengaturan()
        }

        // Tambahan: Agar kotak lokasi bisa diklik dan menampilkan alamat lengkap
        tvLokasi.setOnClickListener {
            if (lokasiLengkap.isNotEmpty()) {
                Toast.makeText(this, "Alamat Lengkap:\n$lokasiLengkap", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Sedang mengambil data lokasi...", Toast.LENGTH_SHORT).show()
            }
        }

        tampilkanTanggal()
        muatJadwalTersimpan()
    }

    private fun muatJadwalTersimpan() {
        val lat = sharedPreferences.getString(PrayerAlarmScheduler.KEY_LAST_LAT, null)?.toDoubleOrNull()
        val lon = sharedPreferences.getString(PrayerAlarmScheduler.KEY_LAST_LON, null)?.toDoubleOrNull()
        val savedCity = sharedPreferences.getString(PrayerAlarmScheduler.KEY_LAST_CITY, null)

        if (lat != null && lon != null && (lat != 0.0 || lon != 0.0)) {
            currentLat = lat
            currentLon = lon
            if (!savedCity.isNullOrEmpty()) {
                tvLokasi.text = savedCity
            }
            hitungJadwalDanKiblat(lat, lon)
        }
    }

    private fun tampilkanTanggal() {
        // Tanggal Masehi
        val localeId = Locale.forLanguageTag("id-ID")
        val dateFormat = SimpleDateFormat("dd MMMM yyyy", localeId)
        val tanggalMasehi = dateFormat.format(Date())

        // Tanggal Hijriah (menggunakan ICU4J bawaan Android N ke atas)
        val islamicCalendar = android.icu.util.IslamicCalendar()
        val hari = islamicCalendar[android.icu.util.Calendar.DATE]
        val bulanInt = islamicCalendar[android.icu.util.Calendar.MONTH]
        val tahun = islamicCalendar[android.icu.util.Calendar.YEAR]

        val namaBulanHijriah = arrayOf(
            "Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir",
            "Jumadil Awal", "Jumadil Akhir", "Rajab", "Sya'ban",
            "Ramadhan", "Syawal", "Dzulqa'dah", "Dzulhijjah"
        )

        val bulanString = if (bulanInt in 0..11) namaBulanHijriah[bulanInt] else ""
        val tanggalHijriah = "$hari $bulanString $tahun H"

        tvTanggal.text = "$tanggalMasehi  |  $tanggalHijriah"
    }

    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private fun tampilkanBottomSheetPengaturan() {
        val bottomSheetDialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_settings, null)
        bottomSheetDialog.setContentView(view)

        // Binding View
        val switchSubuh = view.findViewById<Switch>(R.id.switchSubuh)
        val switchTerbit = view.findViewById<Switch>(R.id.switchTerbit)
        val switchDhuha = view.findViewById<Switch>(R.id.switchDhuha)
        val switchZuhur = view.findViewById<Switch>(R.id.switchZuhur)
        val switchAshar = view.findViewById<Switch>(R.id.switchAshar)
        val switchMaghrib = view.findViewById<Switch>(R.id.switchMaghrib)
        val switchIsya = view.findViewById<Switch>(R.id.switchIsya)

        // Set status saat ini dari SharedPreferences (Default: True/Menyala)
        switchSubuh.isChecked = sharedPreferences.getBoolean("Subuh", true)
        switchTerbit.isChecked = sharedPreferences.getBoolean("Terbit", true)
        switchDhuha.isChecked = sharedPreferences.getBoolean("Dhuha", true)
        switchZuhur.isChecked = sharedPreferences.getBoolean("Zuhur", true)
        switchAshar.isChecked = sharedPreferences.getBoolean("Ashar", true)
        switchMaghrib.isChecked = sharedPreferences.getBoolean("Maghrib", true)
        switchIsya.isChecked = sharedPreferences.getBoolean("Isya", true)

        // Listener jika switch diubah
        val changeListener = { namaSholat: String, isChecked: Boolean ->
            sharedPreferences.edit { putBoolean(namaSholat, isChecked) }
            // Jadwalkan ulang alarm sesuai lokasi tersimpan (atau ambil ulang jika belum ada)
            if (!PrayerAlarmScheduler.scheduleAlarmsForSavedLocation(this)) {
                ambilLokasiDanHitung()
            }
        }

        switchSubuh.setOnCheckedChangeListener { _, isChecked -> changeListener("Subuh", isChecked) }
        switchTerbit.setOnCheckedChangeListener { _, isChecked -> changeListener("Terbit", isChecked) }
        switchDhuha.setOnCheckedChangeListener { _, isChecked -> changeListener("Dhuha", isChecked) }
        switchZuhur.setOnCheckedChangeListener { _, isChecked -> changeListener("Zuhur", isChecked) }
        switchAshar.setOnCheckedChangeListener { _, isChecked -> changeListener("Ashar", isChecked) }
        switchMaghrib.setOnCheckedChangeListener { _, isChecked -> changeListener("Maghrib", isChecked) }
        switchIsya.setOnCheckedChangeListener { _, isChecked -> changeListener("Isya", isChecked) }

        bottomSheetDialog.show()
    }

    private fun cekIzinLokasiDanNotifikasi() {
        val fineGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        val permissionsToRequest = mutableListOf<String>()
        if (!fineGranted && !coarseGranted) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Cek izin jadwal Alarm Tepat Waktu (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms() &&
                !sharedPreferences.getBoolean(PrayerAlarmScheduler.KEY_ASKED_EXACT_ALARM, false)
            ) {
                sharedPreferences.edit {
                    putBoolean(PrayerAlarmScheduler.KEY_ASKED_EXACT_ALARM, true)
                }
                AlertDialog.Builder(this)
                    .setTitle("Izin Alarm Tepat Waktu")
                    .setMessage("Agar adzan berbunyi tepat pada waktunya meskipun HP dalam mode hemat daya, izinkan akses 'Alarm & pengingat' di pengaturan.")
                    .setPositiveButton("Buka Pengaturan") { _, _ ->
                        startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                "package:$packageName".toUri()
                            )
                        )
                    }
                    .setNegativeButton("Nanti", null)
                    .show()
            }
        }

        if (permissionsToRequest.isEmpty()) {
            ambilLokasiDanHitung()
        } else {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    @SuppressLint("MissingPermission")
    private fun ambilLokasiDanHitung() {
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    currentLat = location.latitude
                    currentLon = location.longitude
                    tampilkanNamaKota(location.latitude, location.longitude)
                    hitungJadwalDanKiblat(location.latitude, location.longitude)
                } else if (currentLat == null || currentLon == null) {
                    tvLokasi.text = "Lokasi : GPS Mati"
                    Toast.makeText(this, "Aktifkan GPS terlebih dahulu", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun tampilkanNamaKota(lat: Double, lon: Double) {
        try {
            val geocoder = Geocoder(this, Locale.forLanguageTag("id-ID"))
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)

            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]

                // Menyimpan alamat lengkap ke variabel (untuk ditampilkan saat diklik)
                val alamatLengkap = address.getAddressLine(0) ?: "Alamat tidak tersedia"
                lokasiLengkap = alamatLengkap

                // Mengambil nama kecamatan dan kota
                val kecamatan = address.subLocality ?: ""
                val kota = address.subAdminArea ?: address.locality ?: "Tidak Dikenal"

                // Bersihkan awalan agar ringkas
                val kotaBersih = kota.replace("Kabupaten ", "").replace("Kota ", "")

                // Gabungkan Kecamatan dan Kota
                val namaRingkas = if (kecamatan.isNotEmpty()) {
                    "$kecamatan, $kotaBersih"
                } else {
                    kotaBersih
                }

                val teksLokasi = "Lokasi: $namaRingkas"
                tvLokasi.text = teksLokasi

                // SIMPAN LOKASI UNTUK WIDGET & AUTO-RESCHEDULE
                sharedPreferences.edit {
                    putString(PrayerAlarmScheduler.KEY_LAST_LAT, lat.toString())
                    putString(PrayerAlarmScheduler.KEY_LAST_LON, lon.toString())
                    putString(PrayerAlarmScheduler.KEY_LAST_CITY, teksLokasi)
                }
            } else {
                tvLokasi.text = "Lokasi: Tidak Dikenal"
                lokasiLengkap = "Koordinat: $lat, $lon"
            }
        } catch (_: Exception) {
            tvLokasi.text = "Lokasi: ${"%.2f".format(lat)}, ${"%.2f".format(lon)}"
            lokasiLengkap = "Tidak ada sinyal internet/GPS untuk mengambil nama jalan."
        }
    }

    private fun hitungJadwalDanKiblat(lat: Double, lon: Double) {
        val coordinates = Coordinates(lat, lon)

        // Parameter Kemenag RI (Subuh 20°, Isya 18°, Mazhab Syafi'i + ihtiyat 2 menit)
        val params = PrayerAlarmScheduler.createKemenagParameters()

        val today = DateComponents.from(Date())
        val prayerTimes = PrayerTimes(coordinates, today, params)

        // Hitung arah kiblat
        qiblaAngle = Qibla(coordinates).direction.toFloat()
        if (hasCompassSensor) {
            tvInfoKiblat.text = "Arah Kiblat: ${"%.1f".format(qiblaAngle)}°"
        }

        val localeId = Locale.forLanguageTag("id-ID")
        val timeFormat = SimpleDateFormat("HH.mm", localeId)
        currentZoneLabel = PrayerAlarmScheduler.getTimeZoneLabel()

        // Hitung Imsak (10 menit sebelum Subuh)
        val imsakCal = Calendar.getInstance().apply {
            time = prayerTimes.fajr
            add(Calendar.MINUTE, -10)
        }

        // Hitung Dhuha (Matahari naik setinggi tombak, sekitar 20 menit setelah terbit)
        val dhuhaCal = Calendar.getInstance().apply {
            time = prayerTimes.sunrise
            add(Calendar.MINUTE, 20)
        }

        tvImsak.text = "${timeFormat.format(imsakCal.time)} $currentZoneLabel"
        tvSubuh.text = "${timeFormat.format(prayerTimes.fajr)} $currentZoneLabel"
        tvTerbit.text = "${timeFormat.format(prayerTimes.sunrise)} $currentZoneLabel"
        tvDhuha.text = "${timeFormat.format(dhuhaCal.time)} $currentZoneLabel"
        tvZuhur.text = "${timeFormat.format(prayerTimes.dhuhr)} $currentZoneLabel"
        tvAshar.text = "${timeFormat.format(prayerTimes.asr)} $currentZoneLabel"
        tvMaghrib.text = "${timeFormat.format(prayerTimes.maghrib)} $currentZoneLabel"
        tvIsya.text = "${timeFormat.format(prayerTimes.isha)} $currentZoneLabel"

        // Tentukan waktu sholat saat ini (Badge kanan atas)
        val current = prayerTimes.currentPrayer()
        tvWaktuAktif.text = "Waktu : ${namaSholat(current)}"

        // Tentukan waktu sholat selanjutnya beserta countdown target
        val next = prayerTimes.nextPrayer()
        if (next != Prayer.NONE) {
            val nextTime = prayerTimes.timeForPrayer(next)
            nextPrayerName = namaSholat(next)
            nextPrayerTime = nextTime
            nextPrayerJamStr = if (nextTime != null) timeFormat.format(nextTime) else "--.--"
        } else {
            // Jika sudah lewat Isya, ambil Subuh besok
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
            val besok = PrayerTimes(coordinates, DateComponents.from(cal.time), params)
            nextPrayerName = "Subuh"
            nextPrayerTime = besok.fajr
            nextPrayerJamStr = timeFormat.format(besok.fajr)
        }

        highlightNextPrayerRow(nextPrayerName)
        updateCountdownUI()

        // ============================================
        // Daftarkan Alarm (Notifikasi) & Auto-Reschedule Harian
        // ============================================
        PrayerAlarmScheduler.scheduleAlarms(this, lat, lon)
        JadwalWidgetProvider.updateAllWidgets(this)
    }

    private fun updateCountdownUI() {
        val target = nextPrayerTime ?: return
        val diffMillis = target.time - System.currentTimeMillis()

        if (diffMillis <= 0L) {
            val lat = currentLat
            val lon = currentLon
            if (lat != null && lon != null) {
                tampilkanTanggal()
                hitungJadwalDanKiblat(lat, lon)
            }
            return
        }

        val totalSeconds = diffMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val countdownStr = String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)

        tvNextPrayer.text = "Selanjutnya: $nextPrayerName • $nextPrayerJamStr $currentZoneLabel ($countdownStr)"
    }

    private fun highlightNextPrayerRow(targetName: String) {
        val defaultLabelColor = "#CBD5E1".toColorInt()
        val defaultValueColor = "#FFFFFF".toColorInt()
        val highlightColor = "#FCD34D".toColorInt()

        val rows = listOf(
            Triple("Imsak", tvLabelImsak, tvImsak),
            Triple("Subuh", tvLabelSubuh, tvSubuh),
            Triple("Terbit", tvLabelTerbit, tvTerbit),
            Triple("Dhuha", tvLabelDhuha, tvDhuha),
            Triple("Zuhur", tvLabelZuhur, tvZuhur),
            Triple("Ashar", tvLabelAshar, tvAshar),
            Triple("Maghrib", tvLabelMaghrib, tvMaghrib),
            Triple("Isya", tvLabelIsya, tvIsya)
        )

        for ((name, labelView, valueView) in rows) {
            val isTarget = name == targetName
            labelView.setTextColor(if (isTarget) highlightColor else defaultLabelColor)
            valueView.setTextColor(if (isTarget) highlightColor else defaultValueColor)
        }
    }

    private fun namaSholat(prayer: Prayer): String {
        return when (prayer) {
            Prayer.FAJR -> "Subuh"
            Prayer.SUNRISE -> "Terbit"
            Prayer.DHUHR -> "Zuhur"
            Prayer.ASR -> "Ashar"
            Prayer.MAGHRIB -> "Maghrib"
            Prayer.ISHA -> "Isya"
            Prayer.NONE -> "Isya"
        }
    }

    override fun onResume() {
        super.onResume()
        cekIzinLokasiDanNotifikasi()
        countdownHandler.removeCallbacks(countdownRunnable)
        countdownHandler.post(countdownRunnable)

        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (accel != null && mag != null) {
            hasCompassSensor = true
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
        } else {
            hasCompassSensor = false
            tvKalibrasiKiblat.visibility = View.GONE
            tvInfoKiblat.text = "HP tidak memiliki sensor kompas (Arah: ${"%.1f".format(qiblaAngle)}°)"
        }
    }

    override fun onPause() {
        super.onPause()
        countdownHandler.removeCallbacks(countdownRunnable)
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Low-pass filter sederhana agar jarum kompas tidak bergetar
        val alpha = 0.25f
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            for (i in 0..2) accelerometerData[i] += alpha * (event.values[i] - accelerometerData[i])
            hasAccel = true
        } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            for (i in 0..2) magnetometerData[i] += alpha * (event.values[i] - magnetometerData[i])
            hasMag = true
        }

        if (hasAccel && hasMag) {
            val r = FloatArray(9)
            val i = FloatArray(9)
            if (SensorManager.getRotationMatrix(r, i, accelerometerData, magnetometerData)) {
                val orientation = FloatArray(3)
                SensorManager.getOrientation(r, orientation)
                val azimuth = (Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f

                // Putar lingkaran kompas ke arah Utara, dan jarum hijau ke arah Kiblat
                imgKompasDial.rotation = -azimuth
                imgPanahKiblat.rotation = qiblaAngle - azimuth

                // Cek keselarasan arah Kiblat dengan hysteresis agar tidak bergetar berulang
                val diff = (qiblaAngle - azimuth + 540f) % 360f - 180f
                val absDiff = abs(diff)
                if (!isAlignedWithQibla && absDiff <= 2.5f) {
                    isAlignedWithQibla = true
                    imgPanahKiblat.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                } else if (isAlignedWithQibla && absDiff > 5.0f) {
                    isAlignedWithQibla = false
                }

                if (isAlignedWithQibla) {
                    tvInfoKiblat.text = "Arah Kiblat: ${"%.1f".format(qiblaAngle)}° • Menghadap Kiblat ✓"
                    tvInfoKiblat.setTextColor("#047857".toColorInt())
                } else {
                    val arahPutar = if (diff > 0f) "Putar ke kanan" else "Putar ke kiri"
                    tvInfoKiblat.text = "Arah Kiblat: ${"%.1f".format(qiblaAngle)}° ($arahPutar)"
                    tvInfoKiblat.setTextColor("#065F46".toColorInt())
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            val lowAccuracy = accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
                accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE
            tvKalibrasiKiblat.visibility = if (lowAccuracy) View.VISIBLE else View.GONE
        }
    }
}
