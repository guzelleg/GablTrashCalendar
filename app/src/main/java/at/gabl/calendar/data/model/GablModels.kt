package at.gabl.calendar.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.time.DayOfWeek

@Serializable
data class GablDataset(
    val schemaVersion: String,
    val generatedAt: String? = null,
    val municipalities: List<MunicipalityIndex> = emptyList(),
    val calendars: List<GablCalendar> = emptyList()
)

@Serializable
data class MunicipalityIndex(
    val id: String,
    val name: String,
    val calendars: List<String> = emptyList()
)

@Serializable
data class I18nText(
    val de: String,
    val en: String? = null,
    val sk: String? = null,
    val hu: String? = null
) {
    fun resolve(languageCode: String): String {
        val code = languageCode.lowercase()
        return when {
            code.startsWith("de") -> de
            code.startsWith("sk") -> sk?.takeIf { it.isNotBlank() }
                ?: SK_FALLBACK_TRANSLATIONS[de]
                ?: en?.takeIf { it.isNotBlank() }
                ?: de
            code.startsWith("hu") -> hu?.takeIf { it.isNotBlank() }
                ?: HU_FALLBACK_TRANSLATIONS[de]
                ?: en?.takeIf { it.isNotBlank() }
                ?: de
            code.startsWith("en") -> en?.takeIf { it.isNotBlank() } ?: de
            else -> de
        }
    }

    companion object {
        private val SK_FALLBACK_TRANSLATIONS = mapOf(
            // Categories
            "Restmüll" to "Zmesový odpad",
            "Biotonne" to "Bioodpad",
            "Altpapier" to "Papier",
            "Gelber Sack / Gelbe Tonne" to "Plasty (Žlté vrece / nádoba)",
            "Christbaum-Entsorgung" to "Odvoz vianočných stromčekov",
            "Wertstoffzentrum" to "Zberný dvor",
            // Service options
            "Restmülltonne (laut Straße)" to "Nádoba na zmesový odpad (podľa ulice)",
            "Restmülltonne 14-tägig" to "Nádoba na zmesový odpad (každé 2 týždne)",
            "Keine Biotonne (Eigenkompostierung)" to "Bez nádoby na bioodpad (vlastné kompostovanie)",
            "Papiertonne 8-wöchentlich" to "Nádoba na papier, každých 8 týždňov",
            "Papiertonne 4-wöchentlich (Aufzahlung)" to "Nádoba na papier, každé 4 týždne (príplatok)",
            "Papiertonne 2-wöchentlich (Aufzahlung)" to "Nádoba na papier, každé 2 týždne (príplatok)",
            "Keine Papiertonne" to "Bez nádoby na papier",
            "Gelber Sack" to "Žlté vrece",
            "Gelbe Tonne" to "Žltá nádoba",
            // Interval notes
            "im Winter 14-tägig, im Sommer wöchentlich" to "v zime každé 2 týždne, v lete týždenne"
        )

        private val HU_FALLBACK_TRANSLATIONS = mapOf(
            // Categories
            "Restmüll" to "Kommunális hulladék",
            "Biotonne" to "Biohulladék",
            "Altpapier" to "Papír",
            "Gelber Sack / Gelbe Tonne" to "Műanyag (Sárga zsák / kuka)",
            "Christbaum-Entsorgung" to "Karácsonyfa-elszállítás",
            "Wertstoffzentrum" to "Hulladékudvar",
            // Service options
            "Restmülltonne (laut Straße)" to "Kommunális kuka (utca szerint)",
            "Restmülltonne 14-tägig" to "Kommunális kuka (2 hetente)",
            "Keine Biotonne (Eigenkompostierung)" to "Nincs biokuka (házi komposztálás)",
            "Papiertonne 8-wöchentlich" to "Papírkuka, 8 hetente",
            "Papiertonne 4-wöchentlich (Aufzahlung)" to "Papírkuka, 4 hetente (felárral)",
            "Papiertonne 2-wöchentlich (Aufzahlung)" to "Papírkuka, 2 hetente (felárral)",
            "Keine Papiertonne" to "Nincs papírkuka",
            "Gelber Sack" to "Sárga zsák",
            "Gelbe Tonne" to "Sárga kuka",
            // Interval notes
            "im Winter 14-tägig, im Sommer wöchentlich" to "télen kéthetente, nyáron hetente"
        )
    }
}

@Serializable
data class ContactInfo(
    val name: String? = null,
    val phone: String? = null,
    val altPhone: String? = null,
    val email: String? = null,
    val web: String? = null
)

@Serializable
data class SourceInfo(
    val publisher: String,
    val publisherContact: ContactInfo? = null,
    val document: String? = null,
    val documentDate: String? = null,
    val url: String? = null,
    val timezone: String = "Europe/Vienna"
)

@Serializable
data class GeneralInfo(
    val readyByTime: String = "06:00",
    val notes: List<I18nText> = emptyList()
)

@Serializable
data class GablCalendar(
    val id: String,
    val municipality: String,
    val municipalityId: String,
    val year: Int,
    val localities: List<String> = emptyList(),
    val source: SourceInfo,
    val general: GeneralInfo = GeneralInfo(),
    val categories: List<Category> = emptyList(),
    val addresses: List<AddressEntry> = emptyList(),
    val dayLabels: List<DayLabel> = emptyList(),
    val events: List<CalendarEvent> = emptyList()
)

@Serializable
data class Category(
    val id: String,
    val name: I18nText,
    val color: String? = null,
    val type: String, // "pickup" or "dropOffOpen"
    val contractor: ContactInfo? = null,
    val location: I18nText? = null,
    val notes: List<I18nText> = emptyList(),
    val selection: String, // "exactlyOne" or "all"
    val groups: List<Group> = emptyList(),
    val serviceOptions: List<ServiceOption> = emptyList(),
    val openingHoursText: I18nText? = null
)

@Serializable
data class Group(
    val id: String,
    val label: String,
    val assignment: String,
    val isDefault: Boolean? = null,
    val nominalWeekday: String? = null,
    val intervalWeeks: Int? = null,
    val intervalNote: I18nText? = null,
    val condition: I18nText? = null,
    val description: I18nText? = null
) {
    /** The usual collection day, from two-letter codes such as "MO". Null if missing or unknown. */
    val collectionDay: DayOfWeek?
        get() = nominalWeekday?.let { code ->
            DayOfWeek.entries.firstOrNull { it.name.startsWith(code, ignoreCase = true) && code.length >= 2 }
        }
}

@Serializable
data class ServiceOption(
    val id: String,
    val label: I18nText,
    val group: String? = null, // "@address", explicit groupId, or null
    @SerialName("default")
    val isDefault: Boolean = false
)

@Serializable
data class AddressEntry(
    val id: String,
    val label: String,
    val locality: String,
    val street: String? = null,
    val segment: String? = null,
    val aliases: List<String> = emptyList(),
    val houseNumbers: JsonElement? = null,
    val groups: Map<String, String?> = emptyMap(),
    val candidates: Map<String, List<String>> = emptyMap()
)

@Serializable
data class CalendarEvent(
    val date: String, // YYYY-MM-DD
    val groups: List<String> = emptyList(),
    val markers: List<EventMarker> = emptyList()
)

@Serializable
data class EventMarker(
    val type: String,
    val group: String
)

@Serializable
data class DayLabel(
    val date: String,
    val label: String,
    val isHoliday: Boolean = false
)
