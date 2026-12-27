package at.gabl.calendar

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GablDatasetParsingTest {

    @Test
    fun `bundled gabl-calendars json parses all 19 municipalities and 38 calendars`() = runTest {
        val repository = TestAssetLoader.createRepository()
        val dataset = repository.getDataset()

        assertEquals("2.0", dataset.schemaVersion)
        assertEquals(19, dataset.municipalities.size)
        assertEquals(38, dataset.calendars.size)

        // Verify every municipality has both 2026 and 2027 calendars with events & addresses
        for (muni in dataset.municipalities) {
            val calendars = dataset.calendars.filter { it.municipalityId == muni.id }
            assertEquals("Expected 2 years for ${muni.id}", listOf(2026, 2027), calendars.map { it.year }.sorted())
            for (cal in calendars) {
                assertTrue("Expected categories in ${cal.id}", cal.categories.isNotEmpty())
                assertTrue("Expected addresses in ${cal.id}", cal.addresses.isNotEmpty())
                assertTrue("Expected events in ${cal.id}", cal.events.isNotEmpty())
            }
        }
    }

    @Test
    fun `resolves Slovak and Hungarian waste category and option translations`() = runTest {
        val repository = TestAssetLoader.createRepository()
        val bruck = repository.getDataset().calendars.first { it.id == "bruck-an-der-leitha-2026" }

        val rm = bruck.categories.first { it.id == "RM" }
        assertEquals("Restmüll", rm.name.resolve("de"))
        assertEquals("Residual waste", rm.name.resolve("en"))
        assertEquals("Zmesový odpad", rm.name.resolve("sk"))
        assertEquals("Kommunális hulladék", rm.name.resolve("hu"))

        val wsz = bruck.categories.first { it.id == "WSZ" }
        assertEquals("Zberný dvor", wsz.name.resolve("sk"))
        assertEquals("Hulladékudvar", wsz.name.resolve("hu"))
    }
}
