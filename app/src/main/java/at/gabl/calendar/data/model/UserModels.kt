package at.gabl.calendar.data.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale

@Serializable
enum class AppLanguage {
    SYSTEM,
    DE,
    EN,
    SK,
    HU;

    fun resolveLanguageCode(systemLocale: Locale = Locale.getDefault()): String {
        return when (this) {
            DE -> "de"
            EN -> "en"
            SK -> "sk"
            HU -> "hu"
            SYSTEM -> when (systemLocale.language.lowercase()) {
                "en" -> "en"
                "sk" -> "sk"
                "hu" -> "hu"
                else -> "de"
            }
        }
    }

    fun toLocale(systemLocale: Locale = Locale.getDefault()): Locale {
        return when (resolveLanguageCode(systemLocale)) {
            "de" -> Locale.forLanguageTag("de-AT")
            "sk" -> Locale.forLanguageTag("sk-SK")
            "hu" -> Locale.forLanguageTag("hu-HU")
            else -> Locale.ENGLISH
        }
    }

    companion object {
        val selectableLanguages = listOf(DE, EN, SK, HU)
    }
}

@Serializable
data class CategorySelection(
    val enabled: Boolean = true,
    val selectedServiceOptionId: String? = null,
    val selectedCandidateGroupId: String? = null,
    /** The user could not say which route applies, so setup may finish without one. */
    val isRouteUnknown: Boolean = false
)

@Serializable
data class SavedAddressConfig(
    val id: String,
    val municipalityId: String,
    val municipalityName: String,
    val addressId: String,
    val addressLabel: String,
    val locality: String,
    val categorySelections: Map<String, CategorySelection> = emptyMap(),
    /** Null until reminders are set up for this address. Read it through [reminders]. */
    val reminderConfig: ReminderConfig? = null
) {
    val reminders: ReminderConfig
        get() = reminderConfig ?: ReminderConfig()

    fun displaySubtitle(regionFallback: String = "Bezirk Bruck an der Leitha"): String {
        return when {
            locality != municipalityName && locality != addressLabel ->
                "$locality · $municipalityName"
            municipalityName != addressLabel ->
                municipalityName
            else ->
                regionFallback
        }
    }

    fun compactDisplayName(): String {
        return if (addressLabel.equals(municipalityName, ignoreCase = true)) {
            addressLabel
        } else {
            "$addressLabel, $locality"
        }
    }

    fun enabledCategoryCount(): Int {
        return categorySelections.values.count { it.enabled }
    }
}

@Serializable
data class ReminderConfig(
    val enabled: Boolean = false,
    val perPickupEnabled: Boolean = false,
    val daysBefore: Int = 1, // 0 = same day, 1 = 1 day before, 2 = 2 days before
    val perPickupHour: Int = 18,
    val perPickupMinute: Int = 30,
    val weeklySummaryEnabled: Boolean = false,
    val weeklyDayOfWeekIso: Int = 7, // 1 = Monday .. 7 = Sunday
    val weeklyHour: Int = 18,
    val weeklyMinute: Int = 0
) {
    val perPickupTime: LocalTime
        get() = LocalTime.of(perPickupHour.coerceIn(0, 23), perPickupMinute.coerceIn(0, 59))

    val weeklyTime: LocalTime
        get() = LocalTime.of(weeklyHour.coerceIn(0, 23), weeklyMinute.coerceIn(0, 59))

    val weeklyDayOfWeek: DayOfWeek
        get() = DayOfWeek.of(weeklyDayOfWeekIso.coerceIn(1, 7))

    val isPerPickupActive: Boolean
        get() = enabled && perPickupEnabled

    val isWeeklySummaryActive: Boolean
        get() = enabled && weeklySummaryEnabled

    /** Turns everything off but keeps the chosen days and times. */
    fun disabled(): ReminderConfig =
        copy(enabled = false, perPickupEnabled = false, weeklySummaryEnabled = false)

    /** Same-day reminders are only useful before the bins have to be out. */
    fun normalized(): ReminderConfig {
        if (daysBefore > 0 || perPickupTime.isBefore(BINS_OUT_BY)) return this
        return copy(
            perPickupHour = SAME_DAY_DEFAULT_TIME.hour,
            perPickupMinute = SAME_DAY_DEFAULT_TIME.minute
        )
    }

    /** Changes the lead time, and swaps the default time when moving to or from "same day". */
    fun withDaysBefore(days: Int): ReminderConfig {
        val leavingSameDayDefault =
            daysBefore == 0 && days > 0 && perPickupTime == SAME_DAY_DEFAULT_TIME
        return if (leavingSameDayDefault) {
            copy(
                daysBefore = days,
                perPickupHour = EVENING_DEFAULT_TIME.hour,
                perPickupMinute = EVENING_DEFAULT_TIME.minute
            )
        } else {
            copy(daysBefore = days).normalized()
        }
    }

    companion object {
        val BINS_OUT_BY: LocalTime = LocalTime.of(6, 0)
        val SAME_DAY_DEFAULT_TIME: LocalTime = LocalTime.of(5, 30)
        val EVENING_DEFAULT_TIME: LocalTime = LocalTime.of(18, 30)
    }
}

@Serializable
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class UserPreferencesState(
    val savedAddresses: List<SavedAddressConfig> = emptyList(),
    val activeAddressId: String? = null,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    /** Only read from older versions, where one setting applied to every address. */
    val reminderConfig: ReminderConfig = ReminderConfig()
) {
    val activeAddress: SavedAddressConfig?
        get() = savedAddresses.firstOrNull { it.id == activeAddressId } ?: savedAddresses.firstOrNull()

    /** Copies the old shared reminder setting to every address that has none of its own. */
    fun withRemindersPerAddress(): UserPreferencesState {
        if (reminderConfig == ReminderConfig()) return this
        return copy(
            savedAddresses = savedAddresses.map {
                it.copy(reminderConfig = it.reminderConfig ?: reminderConfig)
            },
            reminderConfig = ReminderConfig()
        )
    }

    /** Adds or replaces an address. Changing its waste types must not drop its reminders. */
    fun withAddress(address: SavedAddressConfig): UserPreferencesState {
        val existing = savedAddresses.firstOrNull { it.id == address.id }
            ?: return copy(savedAddresses = savedAddresses + address)
        val updated = address.copy(
            reminderConfig = address.reminderConfig ?: existing.reminderConfig
        )
        return copy(savedAddresses = savedAddresses.map { if (it.id == address.id) updated else it })
    }

    fun withReminders(addressId: String, config: ReminderConfig): UserPreferencesState = copy(
        savedAddresses = savedAddresses.map {
            if (it.id == addressId) it.copy(reminderConfig = config) else it
        }
    )
}
