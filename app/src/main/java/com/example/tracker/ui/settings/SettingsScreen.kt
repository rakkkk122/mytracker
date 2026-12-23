package com.example.tracker.ui.settings

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tracker.data.BackupPayload
import com.example.tracker.data.DataBackupManager
import com.example.tracker.data.Plan
import com.example.tracker.data.UserPreferences
import com.example.tracker.reminder.AlarmPermissionUtils
import com.example.tracker.reminder.AlarmTones
import com.example.tracker.reminder.AndroidAlarmScheduler
import com.example.tracker.reminder.InactivityReminderScheduler
import com.example.tracker.reminder.SmartDailyReminderWorker
import com.example.tracker.reminder.SmartReminderScheduler
import com.example.tracker.ui.common.rememberTonePicker
import com.example.tracker.ui.theme.EmeraldPrimary
import com.example.tracker.ui.theme.IndigoPrimary
import com.example.tracker.ui.theme.RosePrimary
import com.example.tracker.updater.AppUpdateManager
import com.example.tracker.updater.ReleaseInfo
import com.example.tracker.updater.UpdateCheckResult
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onThemeChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { UserPreferences(context) }
    val coroutineScope = rememberCoroutineScope()

    var notificationsOn by remember { mutableStateOf(prefs.notificationsEnabled) }
    var defaultTone by remember { mutableStateOf(prefs.defaultAlarmTone) }
    var darkMode by remember { mutableStateOf(prefs.darkMode) }
    var themeColor by remember { mutableStateOf(prefs.themeColor) }
    var workoutUrl by remember { mutableStateOf(prefs.workoutUrl) }
    var adBlockerEnabled by remember { mutableStateOf(prefs.adBlockerEnabled) }
    var showWorkoutUrlDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    // Smart Daily Reminder states from DataStore
    val dailyReminderEnabled by prefs.dailyReminderEnabledFlow.collectAsState(initial = true)
    val dailyReminderHour by prefs.dailyReminderHourFlow.collectAsState(initial = 20)
    val dailyReminderMinute by prefs.dailyReminderMinuteFlow.collectAsState(initial = 30)

    val inactivityReminderEnabled by prefs.inactivityReminderEnabledFlow.collectAsState(initial = true)

    var showTimePickerModal by remember { mutableStateOf(false) }

    var hasNotificationPerm by remember {
        mutableStateOf(AlarmPermissionUtils.hasNotificationPermission(context))
    }
    var canScheduleExact by remember {
        mutableStateOf(AlarmPermissionUtils.canScheduleExactAlarms(context))
    }

    var showDarkModeDialog by remember { mutableStateOf(false) }
    var showThemeColorDialog by remember { mutableStateOf(false) }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var pendingReleaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var showPermissionPromptDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPerm = AlarmPermissionUtils.hasNotificationPermission(context)
                canScheduleExact = AlarmPermissionUtils.canScheduleExactAlarms(context)
                val file = downloadedApkFile
                if (file != null && file.exists() && AppUpdateManager.canInstallPackages(context)) {
                    AppUpdateManager.installApk(context, file)
                    downloadedApkFile = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        hasNotificationPerm = AlarmPermissionUtils.hasNotificationPermission(context)
        canScheduleExact = AlarmPermissionUtils.canScheduleExactAlarms(context)
    }

    var isProcessingBackup by remember { mutableStateOf(false) }
    var pendingBackupPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }

    // Launcher untuk mengekspor data ke file JSON
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    isProcessingBackup = true
                    val jsonString = DataBackupManager.exportToJson(context)
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(jsonString.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "Data berhasil diekspor ke file JSON!", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Gagal mengekspor data: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                } finally {
                    isProcessingBackup = false
                }
            }
        }
    }

    // Launcher untuk memilih file JSON yang akan diimpor
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    isProcessingBackup = true
                    val jsonString = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (jsonString.isNullOrBlank()) {
                        Toast.makeText(context, "File kosong atau tidak dapat dibaca.", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    val payload = DataBackupManager.parseJson(jsonString)
                    if (payload.plans.isEmpty() && payload.expenses.isEmpty() && payload.preferences == null && payload.checkIns.isEmpty() && payload.budgets.isEmpty()) {
                        Toast.makeText(context, "File cadangan tidak memuat data yang valid.", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    pendingBackupPayload = payload
                    showImportConfirmDialog = true
                } catch (e: Exception) {
                    Toast.makeText(context, "Format file JSON tidak valid: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                } finally {
                    isProcessingBackup = false
                }
            }
        }
    }

    val toneTitle = remember(defaultTone) { AlarmTones.title(context, defaultTone) }
    val pickTone = rememberTonePicker(currentTone = defaultTone) { picked ->
        defaultTone = picked
        prefs.defaultAlarmTone = picked
    }

    val darkModeLabel = when (darkMode) {
        1 -> "Terang"
        2 -> "Gelap"
        else -> "Ikuti sistem"
    }

    val themeColorLabel = when (themeColor) {
        1 -> "Emerald"
        2 -> "Rose"
        else -> "Indigo"
    }

    val formattedReminderTime = remember(dailyReminderHour, dailyReminderMinute) {
        String.format(Locale.getDefault(), "%02d:%02d", dailyReminderHour, dailyReminderMinute)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Pengaturan",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
        )

        Spacer(Modifier.height(24.dp))

        // Fitur Baru: Smart Daily Reminder (WorkManager)
        SettingsGroup(title = "Smart Daily Reminder (Pengingat Harian)") {
            SettingRow(
                icon = Icons.Default.NotificationsActive,
                title = "Pengingat Refleksi Harian",
                subtitle = "Ingatkan check-in & No-Spend Day otomatis setiap malam",
                trailing = {
                    Switch(
                        checked = dailyReminderEnabled,
                        onCheckedChange = { isChecked ->
                            coroutineScope.launch {
                                prefs.setDailyReminderEnabled(isChecked)
                                if (isChecked) {
                                    SmartReminderScheduler.scheduleNext(context, dailyReminderHour, dailyReminderMinute)
                                    Toast.makeText(context, "Pengingat harian aktif jam $formattedReminderTime", Toast.LENGTH_SHORT).show()
                                } else {
                                    SmartReminderScheduler.cancel(context)
                                    Toast.makeText(context, "Pengingat harian dinonaktifkan", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                },
                onClick = {
                    val target = !dailyReminderEnabled
                    coroutineScope.launch {
                        prefs.setDailyReminderEnabled(target)
                        if (target) {
                            SmartReminderScheduler.scheduleNext(context, dailyReminderHour, dailyReminderMinute)
                        } else {
                            SmartReminderScheduler.cancel(context)
                        }
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.AccessTime,
                title = "Jam Pengingat",
                subtitle = "$formattedReminderTime WIB (Ketuk untuk ubah dengan TimePicker)",
                enabled = dailyReminderEnabled,
                onClick = {
                    showTimePickerModal = true
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.Shield,
                title = "Aturan Pintar (Smart Skip)",
                subtitle = "Notifikasi otomatis di-skip jika Anda sudah check-in, mencatat pengeluaran, No-Spend Day, atau menyelesaikan habit hari ini.",
                onClick = {}
            )
        }

        Spacer(Modifier.height(24.dp))

        // Fitur Baru: Pengingat Keaktifan (Inactivity Picture Reminder)
        SettingsGroup(title = "Pengingat Keaktifan (Notifikasi Gambar)") {
            SettingRow(
                icon = Icons.Default.NotificationsActive,
                title = "Notifikasi saat Inaktif",
                subtitle = "Notifikasi gambar otomatis jika belum buka app (1, 4, 7, 14, 30, 45, 60, 90 hari)",
                trailing = {
                    Switch(
                        checked = inactivityReminderEnabled,
                        onCheckedChange = { isChecked ->
                            coroutineScope.launch {
                                prefs.setInactivityReminderEnabled(isChecked)
                                if (isChecked) {
                                    InactivityReminderScheduler.schedule(context)
                                    Toast.makeText(context, "Pengingat inaktivitas aktif", Toast.LENGTH_SHORT).show()
                                } else {
                                    InactivityReminderScheduler.cancel(context)
                                    Toast.makeText(context, "Pengingat inaktivitas dinonaktifkan", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                },
                onClick = {
                    val target = !inactivityReminderEnabled
                    coroutineScope.launch {
                        prefs.setInactivityReminderEnabled(target)
                        if (target) {
                            InactivityReminderScheduler.schedule(context)
                        } else {
                            InactivityReminderScheduler.cancel(context)
                        }
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.PlayArrow,
                title = "Uji Coba Notifikasi Gambar Inaktivitas",
                subtitle = "Tampilkan notifikasi bertema gambar (7 hari absen) secara instan",
                enabled = inactivityReminderEnabled,
                onClick = {
                    InactivityReminderScheduler.triggerTestNotification(context, days = 7)
                    Toast.makeText(
                        context,
                        "Notifikasi gambar uji coba dikirimkan ke status bar!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup(title = "Pengingat & Alarm Plan") {
            SettingRow(
                icon = Icons.Default.Notifications,
                title = "Notifikasi plan",
                subtitle = "Tampilkan pengingat saat waktu plan tiba",
                trailing = {
                    Switch(checked = notificationsOn, onCheckedChange = {
                        notificationsOn = it
                        prefs.notificationsEnabled = it
                    })
                },
                onClick = {
                    notificationsOn = !notificationsOn
                    prefs.notificationsEnabled = notificationsOn
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.MusicNote,
                title = "Nada alarm default",
                subtitle = toneTitle,
                enabled = notificationsOn,
                onClick = pickTone
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.NotificationsActive,
                title = "Izin notifikasi sistem",
                subtitle = if (hasNotificationPerm) "Aktif" else "Belum diizinkan (Ketuk untuk membuka setelan)",
                onClick = {
                    AlarmPermissionUtils.openNotificationSettings(context)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.Alarm,
                title = "Izin alarm tepat waktu",
                subtitle = if (canScheduleExact) "Aktif (Alarm berbunyi tepat waktu)" else "Belum diizinkan (Ketuk untuk mengaktifkan)",
                onClick = {
                    AlarmPermissionUtils.openExactAlarmSettings(context)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.PlayArrow,
                title = "Uji coba alarm (5 detik)",
                subtitle = "Tes alarm berdering dan notifikasi di layar belakang",
                onClick = {
                    val scheduler = AndroidAlarmScheduler(context)
                    val testPlan = Plan(
                        id = 999999,
                        title = "Uji Coba Alarm Tracker",
                        description = "Alarm dan notifikasi di layar belakang berfungsi!",
                        location = "Pengaturan",
                        startTime = System.currentTimeMillis() + 5000,
                        durationMinutes = 15,
                        alarmEnabled = true,
                        alarmTone = defaultTone
                    )
                    scheduler.schedule(testPlan)
                    Toast.makeText(
                        context,
                        "Alarm uji coba dijadwalkan dalam 5 detik. Silakan kunci HP atau beralih ke aplikasi lain untuk mengetes!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup(title = "Cadangan Data (Backup & Restore)") {
            SettingRow(
                icon = Icons.Default.FileUpload,
                title = "Ekspor data (Backup JSON)",
                subtitle = "Cadangkan semua plan, pengeluaran, dan pengaturan ke file .json",
                enabled = !isProcessingBackup,
                onClick = {
                    val timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now())
                    exportLauncher.launch("tracker_backup_$timestamp.json")
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.FileDownload,
                title = "Impor data (Restore JSON)",
                subtitle = "Pulihkan plan, pengeluaran, dan pengaturan dari file cadangan .json",
                enabled = !isProcessingBackup,
                onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup(title = "Web Workout") {
            SettingRow(
                icon = Icons.Default.FitnessCenter,
                title = "Link Web Workout",
                subtitle = workoutUrl,
                onClick = { showWorkoutUrlDialog = true }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.Shield,
                title = "Blokir Iklan (AdBlocker)",
                subtitle = "Blokir domain iklan, banner, dan tracker otomatis pada Web Workout",
                trailing = {
                    Switch(
                        checked = adBlockerEnabled,
                        onCheckedChange = { isChecked ->
                            adBlockerEnabled = isChecked
                            prefs.adBlockerEnabled = isChecked
                        }
                    )
                },
                onClick = {
                    val newState = !adBlockerEnabled
                    adBlockerEnabled = newState
                    prefs.adBlockerEnabled = newState
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.Delete,
                title = "Hapus Cache & Cookie Web",
                subtitle = "Bersihkan data cache, cookie, dan penyimpanan lokal WebView",
                onClick = { showClearCacheDialog = true }
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup(title = "Tampilan") {
            SettingRow(
                icon = Icons.Default.Palette,
                title = "Your Theme",
                subtitle = darkModeLabel,
                onClick = { showDarkModeDialog = true }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingRow(
                icon = Icons.Default.Palette,
                title = "Warna Aksen",
                subtitle = themeColorLabel,
                onClick = { showThemeColorDialog = true }
            )
        }

        Spacer(Modifier.height(24.dp))

        SettingsGroup(title = "Pembaruan Aplikasi") {
            SettingRow(
                icon = Icons.Default.SystemUpdate,
                title = "Periksa Pembaruan",
                subtitle = if (isCheckingUpdate) "Memeriksa pembaruan di GitHub..." else "Cek apakah ada versi baru di GitHub Releases",
                enabled = !isCheckingUpdate && !isDownloadingUpdate,
                trailing = {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                },
                onClick = {
                    coroutineScope.launch {
                        isCheckingUpdate = true
                        when (val result = AppUpdateManager.checkForUpdate()) {
                            is UpdateCheckResult.NewUpdateAvailable -> {
                                pendingReleaseInfo = result.releaseInfo
                            }
                            is UpdateCheckResult.NoUpdateAvailable -> {
                                Toast.makeText(context, "Aplikasi Anda sudah menggunakan versi terbaru.", Toast.LENGTH_SHORT).show()
                            }
                            is UpdateCheckResult.Error -> {
                                Toast.makeText(context, "Gagal memeriksa pembaruan: ${result.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                        isCheckingUpdate = false
                    }
                }
            )
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Versi 1.3.0",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = MaterialTheme.colorScheme.outline
        )

        Spacer(Modifier.height(16.dp))
    }

    if (showTimePickerModal) {
        val timePickerState = rememberTimePickerState(
            initialHour = dailyReminderHour,
            initialMinute = dailyReminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePickerModal = false },
            title = { Text("Pilih Jam Pengingat Harian") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val h = timePickerState.hour
                        val m = timePickerState.minute
                        coroutineScope.launch {
                            prefs.setDailyReminderTime(h, m)
                            if (dailyReminderEnabled) {
                                SmartReminderScheduler.scheduleNext(context, h, m)
                            }
                            Toast.makeText(
                                context,
                                "Pengingat dijadwalkan pukul ${String.format(Locale.getDefault(), "%02d:%02d", h, m)}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        showTimePickerModal = false
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerModal = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDarkModeDialog) {
        DarkModeDialog(
            currentMode = darkMode,
            onDismiss = { showDarkModeDialog = false },
            onSelect = { mode ->
                darkMode = mode
                prefs.darkMode = mode
                showDarkModeDialog = false
                onThemeChanged()
            }
        )
    }

    if (showThemeColorDialog) {
        ThemeColorDialog(
            currentTheme = themeColor,
            onDismiss = { showThemeColorDialog = false },
            onSelect = { color ->
                themeColor = color
                prefs.themeColor = color
                showThemeColorDialog = false
                onThemeChanged()
            }
        )
    }

    // Dialog konfirmasi pemulihan backup
    val payloadToImport = pendingBackupPayload
    if (showImportConfirmDialog && payloadToImport != null) {
        ImportConfirmDialog(
            payload = payloadToImport,
            onDismiss = {
                showImportConfirmDialog = false
                pendingBackupPayload = null
            },
            onConfirm = { replaceExisting, restorePreferences ->
                showImportConfirmDialog = false
                coroutineScope.launch {
                    try {
                        isProcessingBackup = true
                        DataBackupManager.importBackup(
                            context = context,
                            payload = payloadToImport,
                            replaceExisting = replaceExisting,
                            restorePreferences = restorePreferences
                        )
                        if (restorePreferences && payloadToImport.preferences != null) {
                            darkMode = prefs.darkMode
                            themeColor = prefs.themeColor
                            notificationsOn = prefs.notificationsEnabled
                            defaultTone = prefs.defaultAlarmTone
                            onThemeChanged()
                        }
                        Toast.makeText(context, "Berhasil mengimpor data!", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Gagal mengimpor data: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    } finally {
                        isProcessingBackup = false
                        pendingBackupPayload = null
                    }
                }
            }
        )
    }

    // Indikator loading saat memproses ekspor/impor
    if (isProcessingBackup) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Memproses Data...") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Text("Mohon tunggu sebentar...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        )
    }

    if (showWorkoutUrlDialog) {
        var inputUrl by remember { mutableStateOf(workoutUrl) }
        AlertDialog(
            onDismissRequest = { showWorkoutUrlDialog = false },
            title = { Text("Ubah Link Web Workout") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Masukkan URL situs workout yang ingin diakses pada menu Workout:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = { inputUrl = it },
                        label = { Text("URL Web Workout") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            inputUrl = UserPreferences.DEFAULT_WORKOUT_URL
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset Default")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        var formattedUrl = inputUrl.trim()
                        if (formattedUrl.isNotBlank() && !formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
                            formattedUrl = "https://$formattedUrl"
                        }
                        if (formattedUrl.isBlank()) {
                            formattedUrl = UserPreferences.DEFAULT_WORKOUT_URL
                        }
                        workoutUrl = formattedUrl
                        prefs.workoutUrl = formattedUrl
                        showWorkoutUrlDialog = false
                        Toast.makeText(context, "Link Web Workout berhasil diperbarui", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWorkoutUrlDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("Hapus Cache & Cookie Web") },
            text = {
                Text("Apakah Anda yakin ingin menghapus semua data cache, cookie, dan penyimpanan lokal yang tersimpan untuk WebView?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        clearWebViewCacheAndCookies(context)
                        showClearCacheDialog = false
                        Toast.makeText(context, "Cache dan cookie WebView berhasil dibersihkan!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog Konfirmasi Pembaruan Aplikasi (Release Updates)
    val releaseInfo = pendingReleaseInfo
    if (releaseInfo != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingUpdate) {
                    pendingReleaseInfo = null
                }
            },
            title = {
                Text("Pembaruan Tersedia (${releaseInfo.tagName})")
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Versi baru telah dirilis di GitHub. Apakah Anda ingin mengunduh dan memasangnya sekarang?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    Text(
                        text = "Catatan Rilis:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = releaseInfo.body.ifBlank { "Tidak ada rincian catatan rilis." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isDownloadingUpdate) {
                        HorizontalDivider()
                        Text(
                            text = "Mengunduh APK... $downloadProgress%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        LinearProgressIndicator(
                            progress = { downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDownloadingUpdate,
                    onClick = {
                        coroutineScope.launch {
                            try {
                                isDownloadingUpdate = true
                                downloadProgress = 0
                                val apkFile = AppUpdateManager.downloadApk(
                                    context = context,
                                    downloadUrl = releaseInfo.downloadUrl,
                                    onProgress = { progress ->
                                        downloadProgress = progress
                                    }
                                )
                                downloadedApkFile = apkFile
                                pendingReleaseInfo = null
                                isDownloadingUpdate = false

                                if (!AppUpdateManager.canInstallPackages(context)) {
                                    showPermissionPromptDialog = true
                                } else {
                                    AppUpdateManager.installApk(context, apkFile)
                                }
                            } catch (e: Exception) {
                                isDownloadingUpdate = false
                                Toast.makeText(
                                    context,
                                    "Gagal mengunduh pembaruan: ${e.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(if (isDownloadingUpdate) "Mengunduh..." else "Unduh & Pasang")
                }
            },
            dismissButton = {
                if (!isDownloadingUpdate) {
                    TextButton(onClick = { pendingReleaseInfo = null }) {
                        Text("Nanti")
                    }
                }
            }
        )
    }

    if (showPermissionPromptDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionPromptDialog = false },
            title = { Text("Izin Pemasangan Diperlukan") },
            text = {
                Text("Untuk memasang pembaruan, izinkan aplikasi ini menginstall aplikasi dari sumber tidak dikenal di Pengaturan Sistem.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionPromptDialog = false
                        AppUpdateManager.openInstallPermissionSettings(context)
                    }
                ) {
                    Text("Buka Pengaturan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionPromptDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

private fun clearWebViewCacheAndCookies(context: android.content.Context) {
    runCatching {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        val tempWebView = WebView(context.applicationContext)
        tempWebView.clearCache(true)
        tempWebView.clearHistory()
        tempWebView.destroy()
    }
}

@Composable
private fun ImportConfirmDialog(
    payload: BackupPayload,
    onDismiss: () -> Unit,
    onConfirm: (replaceExisting: Boolean, restorePreferences: Boolean) -> Unit
) {
    var replaceExisting by remember { mutableStateOf(false) }
    var restorePreferences by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Konfirmasi Impor Data")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val budgetSummary = if (payload.budgets.isNotEmpty()) ", ${payload.budgets.size} budget bulanan" else ""
                val checkInSummary = if (payload.checkIns.isNotEmpty()) ", dan ${payload.checkIns.size} check-in harian" else ""
                Text(
                    text = "Ditemukan ${payload.plans.size} plan, ${payload.expenses.size} pengeluaran$budgetSummary$checkInSummary dalam file cadangan.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                if (payload.exportedDate.isNotBlank()) {
                    Text(
                        text = "Waktu backup: ${payload.exportedDate.replace('T', ' ')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Metode Impor:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                // Opsi 1: Gabungkan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { replaceExisting = false }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = !replaceExisting,
                        onClick = { replaceExisting = false }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Gabungkan (Merge)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Tambahkan plan & pengeluaran tanpa menghapus data saat ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Opsi 2: Gantikan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { replaceExisting = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = replaceExisting,
                        onClick = { replaceExisting = true }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Gantikan Semua (Timpa)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Hapus seluruh plan & pengeluaran lama dan ganti dengan data dari backup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (payload.preferences != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { restorePreferences = !restorePreferences }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = restorePreferences,
                            onCheckedChange = { restorePreferences = it }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Pulihkan juga tema & nada alarm dari backup",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(replaceExisting, restorePreferences) },
                colors = if (replaceExisting) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(if (replaceExisting) "Timpa & Impor" else "Impor Data")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun DarkModeDialog(currentMode: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Tema") },
        text = {
            Column {
                listOf("Ikuti sistem" to 0, "Terang" to 1, "Gelap" to 2).forEach { (label, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = currentMode == value, onClick = null)
                        Text(label, Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun ThemeColorDialog(currentTheme: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    val themes = listOf(
        Triple("Indigo", 0, IndigoPrimary),
        Triple("Emerald", 1, EmeraldPrimary),
        Triple("Rose", 2, RosePrimary)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Warna Aksen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                themes.forEach { (label, value, color) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(value) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    CircleShape
                                )
                        )
                        Text(
                            text = label,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                        )
                        if (currentTheme == value) {
                            RadioButton(selected = true, onClick = null)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(alpha),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}
