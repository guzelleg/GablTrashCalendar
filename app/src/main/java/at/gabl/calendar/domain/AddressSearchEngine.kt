package at.gabl.calendar.domain

import at.gabl.calendar.data.model.AddressEntry
import at.gabl.calendar.data.model.GablCalendar
import java.text.Normalizer

data class SearchableAddress(
    val municipalityId: String,
    val municipalityName: String,
    val addressId: String,
    val label: String,
    val locality: String,
    val street: String?,
    val segment: String?,
    val aliases: List<String>,
    internal val normalizedPrimary: String,
    internal val normalizedFolded: String,
    internal val normalizedMunicipality: String,
    internal val normalizedFullText: String
) {
    val uniqueKey: String
        get() = "$municipalityId:$addressId"

    fun subtitle(regionFallback: String = "Bezirk Bruck an der Leitha"): String {
        return when {
            locality != municipalityName && locality != label -> "$locality · $municipalityName"
            municipalityName != label -> municipalityName
            else -> regionFallback
        }
    }
}

object AddressSearchEngine {

    fun buildIndex(calendarsByMunicipality: Map<String, List<GablCalendar>>): List<SearchableAddress> {
        val results = mutableListOf<SearchableAddress>()

        for ((_, calendars) in calendarsByMunicipality) {
            val latestCalendar = calendars.maxByOrNull { it.year } ?: continue
            val seenIds = HashSet<String>()

            // Include addresses from the latest calendar first, plus any older-year-only fallback
            for (calendar in calendars.sortedByDescending { it.year }) {
                for (entry in calendar.addresses) {
                    if (seenIds.add(entry.id)) {
                        results.add(toSearchable(latestCalendar.municipalityId, latestCalendar.municipality, entry))
                    }
                }
            }
        }

        return results.sortedWith(
            compareBy<SearchableAddress> { it.municipalityName.lowercase() }
                .thenBy { it.label.lowercase() }
        )
    }

    fun search(
        index: List<SearchableAddress>,
        query: String,
        limit: Int = 80
    ): List<SearchableAddress> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return emptyList()
        }

        val normExpanded = normalizeExpanded(trimmed)
        val normAscii = normalizeAsciiFolded(trimmed)
        val tokensExpanded = normExpanded.split(' ').filter { it.isNotBlank() }
        val tokensAscii = normAscii.split(' ').filter { it.isNotBlank() }

        if (tokensExpanded.isEmpty()) return index.take(limit)

        val scored = mutableListOf<Pair<Int, SearchableAddress>>()

        for (item in index) {
            val matchesExpanded = tokensExpanded.all { token -> item.normalizedFullText.contains(token) }
            val matchesAscii = tokensAscii.all { token -> item.normalizedFolded.contains(token) }

            if (!matchesExpanded && !matchesAscii) continue

            val score = when {
                item.normalizedPrimary == normExpanded || item.normalizedFolded.startsWith("$normAscii ") -> 0
                item.normalizedPrimary.startsWith(normExpanded) -> 1
                item.normalizedMunicipality.startsWith(normExpanded) -> 2
                item.normalizedPrimary.contains(normExpanded) -> 3
                else -> 4
            }
            scored.add(score to item)
        }

        return scored
            .sortedWith(
                compareBy<Pair<Int, SearchableAddress>> { it.first }
                    .thenBy { it.second.label.lowercase() }
                    .thenBy { it.second.municipalityName.lowercase() }
            )
            .take(limit)
            .map { it.second }
    }

    private fun toSearchable(
        municipalityId: String,
        municipalityName: String,
        entry: AddressEntry
    ): SearchableAddress {
        val combinedParts = buildList {
            add(entry.label)
            entry.street?.let { add(it) }
            entry.segment?.let { add(it) }
            add(entry.locality)
            add(municipalityName)
            addAll(entry.aliases)
        }.joinToString(" ")

        return SearchableAddress(
            municipalityId = municipalityId,
            municipalityName = municipalityName,
            addressId = entry.id,
            label = entry.label,
            locality = entry.locality,
            street = entry.street,
            segment = entry.segment,
            aliases = entry.aliases,
            normalizedPrimary = normalizeExpanded(entry.label),
            normalizedFolded = normalizeAsciiFolded(combinedParts),
            normalizedMunicipality = normalizeExpanded(municipalityName),
            normalizedFullText = normalizeExpanded(combinedParts)
        )
    }

    /**
     * Expands German umlauts/eszett (ä->ae, ö->oe, ü->ue, ß->ss) and strips punctuation.
     */
    internal fun normalizeExpanded(input: String): String {
        val lower = input.lowercase()
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
        return stripDiacriticsAndPunctuation(lower)
    }

    /**
     * Folds umlauts directly to base letters (ä->a, ö->o, ü->u, ß->ss) so users typing
     * either "hoflein" or "hoeflein" find "Höflein".
     */
    internal fun normalizeAsciiFolded(input: String): String {
        val lower = input.lowercase().replace("ß", "ss")
        return stripDiacriticsAndPunctuation(lower)
    }

    private fun stripDiacriticsAndPunctuation(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        val withoutMarks = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return withoutMarks
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
