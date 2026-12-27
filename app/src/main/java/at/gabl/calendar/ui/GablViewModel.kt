package at.gabl.calendar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.gabl.calendar.GablApplication
import at.gabl.calendar.data.model.AddressEntry
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.AppThemeMode
import at.gabl.calendar.data.model.CategorySelection
import at.gabl.calendar.data.model.GablCalendar
import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.data.model.UserPreferencesState
import at.gabl.calendar.domain.ResolvedSchedule
import at.gabl.calendar.domain.SearchableAddress
import at.gabl.calendar.domain.currentDateFlow
import at.gabl.calendar.notifications.NotificationHelper
import at.gabl.calendar.notifications.ReminderCalculator
import at.gabl.calendar.notifications.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

sealed interface AppUiState {
    data object Loading : AppUiState
    data class Ready(
        val preferences: UserPreferencesState,
        val activeSchedule: ResolvedSchedule?
    ) : AppUiState
}

data class WasteSetupTarget(
    val existingSavedId: String?,
    val calendar: GablCalendar,
    val address: AddressEntry,
    val initialSelections: Map<String, CategorySelection>?
)

class GablViewModel(application: Application) : AndroidViewModel(application) {

    private val gablApp = application as GablApplication
    private val repository = gablApp.repository
    private val preferencesStore = gablApp.preferencesStore

    private val _searchQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<List<SearchableAddress>>(emptyList())
    val searchResults: StateFlow<List<SearchableAddress>> = _searchResults.asStateFlow()

    private val _wasteSetupTarget = MutableStateFlow<WasteSetupTarget?>(null)
    val wasteSetupTarget: StateFlow<WasteSetupTarget?> = _wasteSetupTarget.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AppUiState> = preferencesStore.preferencesFlow
        .flatMapLatest { prefs ->
            flow {
                val active = prefs.activeAddress
                val resolved = if (active != null) {
                    repository.resolveSchedule(active)
                } else {
                    emptySchedule()
                }
                emit(AppUiState.Ready(preferences = prefs, activeSchedule = resolved))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppUiState.Loading
        )

    // Stops as soon as the screen is hidden, so returning to the app always re-reads the date
    val today: StateFlow<LocalDate> = currentDateFlow { LocalDate.now(ReminderCalculator.VIENNA_ZONE) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(),
            initialValue = LocalDate.now(ReminderCalculator.VIENNA_ZONE)
        )

    init {
        // Alarms are gone after a force stop or a restore to a new phone, so set them again
        viewModelScope.launch {
            ReminderScheduler.syncReminders(gablApp, repository, preferencesStore)
        }
        viewModelScope.launch {
            _searchQuery.collect { query ->
                _searchResults.value = repository.searchAddresses(query)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun prepareNewAddressSetup(searchable: SearchableAddress, onPrepared: () -> Unit) {
        viewModelScope.launch {
            val currentYear = LocalDate.now(ReminderCalculator.VIENNA_ZONE).year
            val pair = repository.getReferenceCalendarAndAddress(
                municipalityId = searchable.municipalityId,
                addressId = searchable.addressId,
                preferredYear = currentYear
            ) ?: return@launch

            _wasteSetupTarget.value = WasteSetupTarget(
                existingSavedId = null,
                calendar = pair.first,
                address = pair.second,
                initialSelections = null
            )
            onPrepared()
        }
    }

    fun prepareEditAddressSetup(savedAddressId: String, onPrepared: () -> Unit) {
        viewModelScope.launch {
            val snapshot = preferencesStore.getSnapshot()
            val saved = snapshot.savedAddresses.firstOrNull { it.id == savedAddressId } ?: return@launch
            val currentYear = LocalDate.now(ReminderCalculator.VIENNA_ZONE).year
            val pair = repository.getReferenceCalendarAndAddress(
                municipalityId = saved.municipalityId,
                addressId = saved.addressId,
                preferredYear = currentYear
            ) ?: return@launch

            _wasteSetupTarget.value = WasteSetupTarget(
                existingSavedId = saved.id,
                calendar = pair.first,
                address = pair.second,
                initialSelections = saved.categorySelections
            )
            onPrepared()
        }
    }

    fun saveWasteSetup(
        selections: Map<String, CategorySelection>,
        onCompleted: () -> Unit
    ) {
        val target = _wasteSetupTarget.value ?: return
        viewModelScope.launch {
            val config = SavedAddressConfig(
                id = target.existingSavedId ?: UUID.randomUUID().toString(),
                municipalityId = target.calendar.municipalityId,
                municipalityName = target.calendar.municipality,
                addressId = target.address.id,
                addressLabel = target.address.label,
                locality = target.address.locality,
                categorySelections = selections
            )
            changeWithReminders { preferencesStore.upsertAddress(config, setActive = true) }
            // Wait until uiState has emitted the updated preferences & resolved schedule before navigating
            uiState.first { state ->
                state is AppUiState.Ready &&
                    state.preferences.savedAddresses.any { it.id == config.id } &&
                    state.preferences.activeAddress?.id == config.id
            }
            onCompleted()
        }
    }

    fun selectActiveAddress(addressId: String) {
        viewModelScope.launch {
            preferencesStore.setActiveAddress(addressId)
        }
    }

    fun deleteAddress(addressId: String, onAllAddressesDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            changeWithReminders { preferencesStore.removeAddress(addressId) }
            val updatedState = uiState.first { state ->
                state is AppUiState.Ready &&
                    state.preferences.savedAddresses.none { it.id == addressId }
            } as AppUiState.Ready
            if (updatedState.preferences.savedAddresses.isEmpty()) {
                onAllAddressesDeleted()
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesStore.setLanguage(language)
            NotificationHelper.createChannels(NotificationHelper.localizedContext(gablApp, language))
        }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            preferencesStore.setThemeMode(themeMode)
        }
    }

    fun saveReminders(addressId: String, config: ReminderConfig) {
        viewModelScope.launch {
            changeWithReminders { preferencesStore.updateReminderConfig(addressId, config) }
        }
    }

    fun removeReminders(addressId: String) {
        viewModelScope.launch {
            val current = preferencesStore.getSnapshot().savedAddresses
                .firstOrNull { it.id == addressId } ?: return@launch
            changeWithReminders {
                preferencesStore.updateReminderConfig(addressId, current.reminders.disabled())
            }
            if (preferencesStore.getSnapshot().savedAddresses.none { it.reminders.enabled }) {
                ReminderScheduler.clearAllReminders(gablApp)
            }
        }
    }

    private suspend fun changeWithReminders(change: suspend () -> Unit) {
        ReminderScheduler.applyChange(gablApp, repository, preferencesStore, change)
    }

    private fun emptySchedule(): ResolvedSchedule {
        val nowYm = YearMonth.now()
        return ResolvedSchedule(
            occurrences = emptyList(),
            occurrencesByDate = emptyMap(),
            activeCategories = emptyList(),
            minYearMonth = nowYm,
            maxYearMonth = nowYm
        )
    }
}
