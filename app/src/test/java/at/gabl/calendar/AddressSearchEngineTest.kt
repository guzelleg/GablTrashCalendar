package at.gabl.calendar

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressSearchEngineTest {

    private val repository = TestAssetLoader.createRepository()

    @Test
    fun `searches street segments in Bruck an der Leitha`() = runTest {
        val results = repository.searchAddresses("Am Hochfeld")
        assertTrue(results.size >= 2)
        assertTrue(results.any { it.municipalityId == "bruck-an-der-leitha" && it.label.contains("Bahnkreuzung") })
    }

    @Test
    fun `matches German umlauts and eszett whether typed as umlaut, digraph, or plain ASCII`() = runTest {
        val byUmlaut = repository.searchAddresses("Höflein")
        val byDigraph = repository.searchAddresses("Hoeflein")
        val byAscii = repository.searchAddresses("Hoflein")

        assertTrue(byUmlaut.any { it.municipalityId == "hoeflein" })
        assertTrue(byDigraph.any { it.municipalityId == "hoeflein" })
        assertTrue(byAscii.any { it.municipalityId == "hoeflein" })

        val streetSogner = repository.searchAddresses("Sogner Strasse")
        assertTrue(streetSogner.any { it.addressId == "alexander-soegner-strasse" })
    }

    @Test
    fun `empty query returns no pre-populated results`() = runTest {
        assertTrue(repository.searchAddresses("").isEmpty())
        assertTrue(repository.searchAddresses("   ").isEmpty())
    }

    @Test
    fun `finds single-entry municipalities directly`() = runTest {
        val berg = repository.searchAddresses("Berg")
        assertTrue(berg.isNotEmpty())
        assertTrue(berg.first().municipalityId == "berg")
    }
}
