package at.gabl.calendar.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.gabl.calendar.R
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.AppThemeMode
import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.notifications.NotificationHelper
import at.gabl.calendar.notifications.ReminderScheduler
import at.gabl.calendar.ui.components.AppSwitch
import at.gabl.calendar.ui.theme.LocalAppLanguageCode
import at.gabl.calendar.ui.theme.LocalAppLocale
import at.gabl.calendar.ui.theme.appString
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val GABL_WEBSITE_HOST = "www.gabl.gv.at"

@Composable
fun SettingsScreen(
    savedAddresses: List<SavedAddressConfig>,
    activeAddress: SavedAddressConfig,
    themeMode: AppThemeMode,
    onSelectAddress: (String) -> Unit,
    onAddAddress: () -> Unit,
    onEditAddressWaste: (String) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSaveReminders: (ReminderConfig) -> Unit,
    onRemoveReminders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val locale = LocalAppLocale.current
    val langCode = LocalAppLanguageCode.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Reminders are set per address: this section edits the selected one
    val reminderConfig = activeAddress.reminders
    val activeAddressName = activeAddress.compactDisplayName()
    var draftReminder by remember(activeAddress.id, reminderConfig) {
        val normalized = if (!reminderConfig.enabled) {
            reminderConfig.disabled()
        } else {
            reminderConfig
        }
        mutableStateOf(normalized.normalized())
    }
    var addressPendingDelete by remember { mutableStateOf<SavedAddressConfig?>(null) }

    val msgSaved = appString(R.string.reminder_saved_confirmation, activeAddressName)
    val msgSavedInexact = appString(R.string.reminder_saved_inexact)
    val msgSameDayTooLate = appString(R.string.reminder_same_day_too_late)
    val msgDisabled = appString(R.string.reminder_disabled_confirmation, activeAddressName)
    val msgRemoved = appString(R.string.reminders_removed_confirmation, activeAddressName)
    val msgSelectMode = appString(R.string.reminder_select_at_least_one_mode)
    val msgPermDenied = appString(R.string.notification_permission_denied)
    val lblOpenSettings = appString(R.string.btn_open_settings)

    val openAppNotificationSettings: () -> Unit = {
        val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(settingsIntent) }
    }

    val openGablWebsite: () -> Unit = {
        // Does nothing on a device without a browser
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://$GABL_WEBSITE_HOST")))
        }
    }

    val openExactAlarmSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val settingsIntent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.fromParts("package", context.packageName, null)
            )
            runCatching { context.startActivity(settingsIntent) }
        }
    }

    val showSavedMessage: () -> Unit = {
        coroutineScope.launch {
            if (ReminderScheduler.canScheduleExactAlarms(context)) {
                snackbarHostState.showSnackbar(msgSaved)
            } else {
                val res = snackbarHostState.showSnackbar(
                    message = msgSavedInexact,
                    actionLabel = lblOpenSettings,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    openExactAlarmSettings()
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val activeDraft = draftReminder.copy(
                enabled = true,
                perPickupEnabled = draftReminder.perPickupEnabled || !draftReminder.weeklySummaryEnabled
            )
            draftReminder = activeDraft
            onSaveReminders(activeDraft)
            showSavedMessage()
        } else {
            coroutineScope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = msgPermDenied,
                    actionLabel = lblOpenSettings,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    openAppNotificationSettings()
                }
            }
        }
    }

    val triggerReminderSetup: () -> Unit = {
        val anyModeEnabled = draftReminder.perPickupEnabled || draftReminder.weeklySummaryEnabled
        val nextConfig = draftReminder.copy(enabled = anyModeEnabled)
        draftReminder = nextConfig

        if (!anyModeEnabled) {
            if (reminderConfig.enabled) {
                onRemoveReminders()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(msgDisabled)
                }
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(msgSelectMode)
                }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!NotificationHelper.hasNotificationPermission(context)) {
            coroutineScope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = msgPermDenied,
                    actionLabel = lblOpenSettings,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    openAppNotificationSettings()
                }
            }
        } else {
            onSaveReminders(nextConfig)
            showSavedMessage()
        }
    }

    val triggerRemoveReminders: () -> Unit = {
        draftReminder = draftReminder.disabled()
        onRemoveReminders()
        coroutineScope.launch {
            snackbarHostState.showSnackbar(msgRemoved)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 24.dp)
        ) {
            Text(
                text = appString(R.string.nav_settings),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 1. Addresses Section
            SectionHeader(appString(R.string.settings_addresses_header))
            Spacer(modifier = Modifier.height(8.dp))

            val regionLabel = appString(R.string.region_bruck)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    savedAddresses.forEachIndexed { index, addr ->
                        val isActive = addr.id == activeAddress.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectAddress(addr.id) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = addr.addressLabel,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isActive) colors.primary else colors.onSurface
                                        )
                                    )
                                    if (isActive) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colors.primaryContainer
                                        ) {
                                            Text(
                                                text = appString(R.string.settings_address_active_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = addr.displaySubtitle(regionLabel),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                ReminderStatusLine(reminders = addr.reminders, locale = locale)
                            }

                            IconButton(
                                onClick = { onEditAddressWaste(addr.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = { addressPendingDelete = addr },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = appString(R.string.settings_delete_address),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (index < savedAddresses.lastIndex) {
                            HorizontalDivider(
                                color = colors.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onAddAddress)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = appString(R.string.settings_add_additional_address),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. Waste Types Section (for Active Address)
            SectionHeader(appString(R.string.settings_waste_header))
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditAddressWaste(activeAddress.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appString(R.string.settings_manage_waste),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                        Text(
                            text = "${activeAddress.addressLabel} · " + appString(
                                R.string.settings_manage_waste_subtitle,
                                activeAddress.enabledCategoryCount()
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Reminders Section
            SectionHeader(appString(R.string.settings_reminders_header))
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = appString(R.string.settings_reminders_for, activeAddressName),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary
                    )
                    if (savedAddresses.size > 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = appString(R.string.settings_reminders_per_address_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    // Mode A: Before each scheduled pickup
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = appString(R.string.settings_per_pickup_title),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                        AppSwitch(
                            checked = draftReminder.perPickupEnabled,
                            onCheckedChange = { checked ->
                                val nextWeekly = draftReminder.weeklySummaryEnabled
                                draftReminder = draftReminder.copy(
                                    enabled = checked || nextWeekly,
                                    perPickupEnabled = checked
                                )
                            }
                        )
                    }

                    if (draftReminder.perPickupEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        DaysBeforeRow(
                            daysBefore = draftReminder.daysBefore,
                            onSelectDaysBefore = { days ->
                                draftReminder = draftReminder.withDaysBefore(days)
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TimeSelectorRow(
                            label = appString(R.string.settings_at_time),
                            hour = draftReminder.perPickupHour,
                            minute = draftReminder.perPickupMinute,
                            onTimeSelected = { h, m ->
                                val picked = draftReminder.copy(
                                    perPickupHour = h,
                                    perPickupMinute = m
                                )
                                draftReminder = picked.normalized()
                                if (draftReminder != picked) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msgSameDayTooLate)
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = colors.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Mode B: Weekly summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = appString(R.string.settings_weekly_title),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                        AppSwitch(
                            checked = draftReminder.weeklySummaryEnabled,
                            onCheckedChange = { checked ->
                                val nextPerPickup = draftReminder.perPickupEnabled
                                draftReminder = draftReminder.copy(
                                    enabled = nextPerPickup || checked,
                                    weeklySummaryEnabled = checked
                                )
                            }
                        )
                    }

                    if (draftReminder.weeklySummaryEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        WeekdaySelectorRow(
                            selectedIsoDay = draftReminder.weeklyDayOfWeekIso,
                            locale = locale,
                            onSelectIsoDay = { iso ->
                                draftReminder = draftReminder.copy(weeklyDayOfWeekIso = iso)
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TimeSelectorRow(
                            label = appString(R.string.settings_at_time),
                            hour = draftReminder.weeklyHour,
                            minute = draftReminder.weeklyMinute,
                            onTimeSelected = { h, m ->
                                draftReminder = draftReminder.copy(
                                    weeklyHour = h,
                                    weeklyMinute = m
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = triggerReminderSetup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Text(
                            text = appString(R.string.btn_setup_reminder),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = triggerRemoveReminders,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = appString(R.string.btn_remove_reminders),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. Appearance (Dark Mode: System / Light / Dark)
            SectionHeader(appString(R.string.settings_appearance_header))
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SelectableChip(
                        label = appString(R.string.theme_system),
                        selected = themeMode == AppThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(AppThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )
                    SelectableChip(
                        label = appString(R.string.theme_light),
                        selected = themeMode == AppThemeMode.LIGHT,
                        onClick = { onSetThemeMode(AppThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    SelectableChip(
                        label = appString(R.string.theme_dark),
                        selected = themeMode == AppThemeMode.DARK,
                        onClick = { onSetThemeMode(AppThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 5. Language Switcher Section
            SectionHeader(appString(R.string.settings_language_header))
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableChip(
                            label = appString(R.string.lang_de),
                            selected = langCode == "de",
                            onClick = { onSetLanguage(AppLanguage.DE) },
                            modifier = Modifier.weight(1f)
                        )
                        SelectableChip(
                            label = appString(R.string.lang_en),
                            selected = langCode == "en",
                            onClick = { onSetLanguage(AppLanguage.EN) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableChip(
                            label = appString(R.string.lang_sk),
                            selected = langCode == "sk",
                            onClick = { onSetLanguage(AppLanguage.SK) },
                            modifier = Modifier.weight(1f)
                        )
                        SelectableChip(
                            label = appString(R.string.lang_hu),
                            selected = langCode == "hu",
                            onClick = { onSetLanguage(AppLanguage.HU) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 6. Unofficial app notice and link to the GABL homepage
            SectionHeader(appString(R.string.settings_more_info_header))
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = appString(R.string.unofficial_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = openGablWebsite)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appString(R.string.settings_gabl_website),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                        Text(
                            text = GABL_WEBSITE_HOST,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant
                    )
                }
            }
        }
    }

    addressPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { addressPendingDelete = null },
            title = { Text(text = appString(R.string.settings_delete_address_confirm_title)) },
            text = {
                Text(
                    text = appString(
                        R.string.settings_delete_address_confirm_body,
                        target.addressLabel
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        addressPendingDelete = null
                        onDeleteAddress(id)
                    }
                ) {
                    Text(
                        text = appString(R.string.btn_remove),
                        color = colors.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { addressPendingDelete = null }) {
                    Text(text = appString(R.string.btn_cancel), color = colors.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
}

/** Shows at a glance whether, and when, an address has reminders. */
@Composable
private fun ReminderStatusLine(reminders: ReminderConfig, locale: Locale) {
    val colors = MaterialTheme.colorScheme
    val parts = mutableListOf<String>()
    if (reminders.isPerPickupActive) {
        val time = reminders.normalized().perPickupTime
        parts += daysBeforeLabel(reminders.daysBefore) + ", " + formatTime(time.hour, time.minute)
    }
    if (reminders.isWeeklySummaryActive) {
        val time = reminders.weeklyTime
        parts += appString(
            R.string.settings_reminder_summary_weekly,
            reminders.weeklyDayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            formatTime(time.hour, time.minute)
        )
    }

    if (parts.isEmpty()) {
        Text(
            text = appString(R.string.settings_no_reminders),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )
    } else {
        Row {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = appString(R.string.settings_reminders_header),
                tint = colors.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = parts.joinToString("\n"),
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary
            )
        }
    }
}

@Composable
private fun daysBeforeLabel(days: Int): String = appString(
    when (days) {
        0 -> R.string.settings_remind_same_day
        2 -> R.string.settings_remind_2_days
        else -> R.string.settings_remind_1_day
    }
)

private fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", hour, minute)

@Composable
private fun DaysBeforeRow(
    daysBefore: Int,
    onSelectDaysBefore: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        0 to appString(R.string.settings_remind_same_day),
        1 to appString(R.string.settings_remind_1_day),
        2 to appString(R.string.settings_remind_2_days)
    )
    val currentLabel = options.firstOrNull { it.first == daysBefore }?.second ?: options[1].second

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = appString(R.string.settings_remind_me),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            DropdownPill(
                text = currentLabel,
                onClick = { expanded = true }
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { (days, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            onSelectDaysBefore(days)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdaySelectorRow(
    selectedIsoDay: Int,
    locale: Locale,
    onSelectIsoDay: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val days = remember(locale) {
        (1..7).map { iso ->
            val dow = DayOfWeek.of(iso)
            val name = dow.getDisplayName(TextStyle.FULL, locale)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            iso to name
        }
    }
    val currentLabel = days.firstOrNull { it.first == selectedIsoDay }?.second ?: days.last().second

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = appString(R.string.settings_weekly_day),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            DropdownPill(
                text = currentLabel,
                onClick = { expanded = true }
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                days.forEach { (iso, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            onSelectIsoDay(iso)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSelectorRow(
    label: String,
    hour: Int,
    minute: Int,
    onTimeSelected: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val formatted = remember(hour, minute) { formatTime(hour, minute) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DropdownPill(
            text = formatted,
            onClick = {
                TimePickerDialog(
                    context,
                    { _, selectedHour, selectedMinute ->
                        onTimeSelected(selectedHour, selectedMinute)
                    },
                    hour,
                    minute,
                    true
                ).show()
            }
        )
    }
}

@Composable
private fun DropdownPill(
    text: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outline),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
            )
        }
    }
}
