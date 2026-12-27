package at.gabl.calendar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.AppThemeMode
import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.data.model.UserPreferencesState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gabl_user_prefs")

class UserPreferencesStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.dataStore)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val preferencesFlow: Flow<UserPreferencesState> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_STATE_JSON]
        if (raw.isNullOrBlank()) {
            UserPreferencesState()
        } else {
            decode(raw) ?: UserPreferencesState()
        }
    }.distinctUntilChanged()

    suspend fun getSnapshot(): UserPreferencesState = preferencesFlow.first()

    suspend fun upsertAddress(address: SavedAddressConfig, setActive: Boolean = true) {
        updateState { current ->
            val nextActiveId = when {
                setActive -> address.id
                current.activeAddressId != null -> current.activeAddressId
                else -> address.id
            }
            current.withAddress(address).copy(activeAddressId = nextActiveId)
        }
    }

    suspend fun removeAddress(addressId: String) {
        updateState { current ->
            val remaining = current.savedAddresses.filterNot { it.id == addressId }
            val nextActive = if (current.activeAddressId == addressId) {
                remaining.firstOrNull()?.id
            } else {
                current.activeAddressId ?: remaining.firstOrNull()?.id
            }
            current.copy(
                savedAddresses = remaining,
                activeAddressId = nextActive
            )
        }
    }

    suspend fun setActiveAddress(addressId: String) {
        updateState { current ->
            if (current.savedAddresses.any { it.id == addressId }) {
                current.copy(activeAddressId = addressId)
            } else {
                current
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        updateState { current ->
            current.copy(language = language)
        }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        updateState { current ->
            current.copy(themeMode = themeMode)
        }
    }

    suspend fun updateReminderConfig(addressId: String, reminderConfig: ReminderConfig) {
        updateState { current ->
            current.withReminders(addressId, reminderConfig)
        }
    }

    /** Every reminder due up to this moment has already been handled. Null before the first sync. */
    suspend fun getReminderCheckpoint(): Instant? =
        dataStore.data.first()[KEY_REMINDER_CHECKPOINT]?.let(Instant::ofEpochMilli)

    suspend fun setReminderCheckpoint(instant: Instant) {
        dataStore.edit { prefs -> prefs[KEY_REMINDER_CHECKPOINT] = instant.toEpochMilli() }
    }

    private fun decode(raw: String): UserPreferencesState? =
        runCatching { json.decodeFromString<UserPreferencesState>(raw).withRemindersPerAddress() }
            .getOrNull()

    private suspend fun updateState(transform: (UserPreferencesState) -> UserPreferencesState) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_STATE_JSON]?.let(::decode) ?: UserPreferencesState()
            val updated = transform(current)
            prefs[KEY_STATE_JSON] = json.encodeToString(updated)
        }
    }

    companion object {
        private val KEY_STATE_JSON = stringPreferencesKey("user_preferences_json")
        private val KEY_REMINDER_CHECKPOINT = longPreferencesKey("reminder_checkpoint_ms")
    }
}
