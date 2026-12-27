package at.gabl.calendar.data

import android.content.Context
import at.gabl.calendar.data.model.AddressEntry
import at.gabl.calendar.data.model.GablCalendar
import at.gabl.calendar.data.model.GablDataset
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.domain.AddressSearchEngine
import at.gabl.calendar.domain.ResolvedSchedule
import at.gabl.calendar.domain.ScheduleResolver
import at.gabl.calendar.domain.SearchableAddress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import java.io.InputStream

class GablRepository(
    private val openAssetStream: () -> InputStream,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    constructor(context: Context) : this(
        openAssetStream = { context.applicationContext.assets.open(ASSET_FILE_NAME) }
    )

    private val mutex = Mutex()

    @Volatile
    private var cachedIndex: CachedData? = null

    private data class CachedData(
        val dataset: GablDataset,
        val calendarsByMunicipality: Map<String, List<GablCalendar>>,
        val searchableAddresses: List<SearchableAddress>
    )

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun loadIfNeeded(): CachedData {
        cachedIndex?.let { return it }
        return mutex.withLock {
            cachedIndex?.let { return@withLock it }
            withContext(ioDispatcher) {
                val dataset = openAssetStream().use { stream ->
                    jsonParser.decodeFromStream<GablDataset>(stream)
                }
                val byMunicipality = dataset.calendars
                    .groupBy { it.municipalityId }
                    .mapValues { (_, list) -> list.sortedBy { it.year } }
                val searchIndex = AddressSearchEngine.buildIndex(byMunicipality)
                CachedData(
                    dataset = dataset,
                    calendarsByMunicipality = byMunicipality,
                    searchableAddresses = searchIndex
                ).also { cachedIndex = it }
            }
        }
    }

    suspend fun getDataset(): GablDataset = loadIfNeeded().dataset

    suspend fun searchAddresses(query: String, limit: Int = 80): List<SearchableAddress> {
        val data = loadIfNeeded()
        return withContext(Dispatchers.Default) {
            AddressSearchEngine.search(data.searchableAddresses, query, limit)
        }
    }

    suspend fun getReferenceCalendarAndAddress(
        municipalityId: String,
        addressId: String,
        preferredYear: Int? = null
    ): Pair<GablCalendar, AddressEntry>? {
        val calendars = loadIfNeeded().calendarsByMunicipality[municipalityId].orEmpty()
        if (calendars.isEmpty()) return null

        val ordered = if (preferredYear != null) {
            calendars.sortedByDescending { if (it.year == preferredYear) Int.MAX_VALUE else it.year }
        } else {
            calendars.sortedByDescending { it.year }
        }

        for (cal in ordered) {
            val addr = cal.addresses.firstOrNull { it.id == addressId }
            if (addr != null) return cal to addr
        }

        val fallbackCal = ordered.first()
        val fallbackAddr = fallbackCal.addresses.singleOrNull() ?: return null
        return fallbackCal to fallbackAddr
    }

    suspend fun resolveSchedule(config: SavedAddressConfig): ResolvedSchedule {
        val calendars = loadIfNeeded().calendarsByMunicipality[config.municipalityId].orEmpty()
        return withContext(Dispatchers.Default) {
            ScheduleResolver.resolveSchedule(calendars, config)
        }
    }

    companion object {
        const val ASSET_FILE_NAME = "gabl-calendars.json"

        val jsonParser = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
