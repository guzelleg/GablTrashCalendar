package at.gabl.calendar

import at.gabl.calendar.data.GablRepository
import java.io.File
import java.io.FileInputStream

object TestAssetLoader {

    fun createRepository(): GablRepository {
        val candidates = listOf(
            File("src/main/assets/gabl-calendars.json"),
            File("app/src/main/assets/gabl-calendars.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate gabl-calendars.json in ${File(".").absolutePath}")

        return GablRepository(
            openAssetStream = { FileInputStream(file) }
        )
    }
}
